package com.example.staaks_campsite_app

import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.firestore
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
/*
 AI usage, Anthropic, Claude, "Generate me a test for the OwnerCalendarTest class with a fakeFirestore", 2026-11-28
 */

/** a recorded write: op is "set" or "update", path is like "campsites/c1" */
data class FakeWrite(val op: String, val path: String, val data: Any?)

/** a document the fake sends to a repository's snapshot listener */
class FakeDoc(
    val id: String,
    val fields: Map<String, Any?> = emptyMap(),
    val obj: Any? = null
)

/**
 * a stand-in for Firestore, so tests never touch the network or real Firebase.
 *
 * call install() before building a repository and uninstall() afterwards.
 */
class FakeFirestore {
    val db: FirebaseFirestore = mockk(relaxed = true)

    /** every write that was committed, in order */
    val writes = mutableListOf<FakeWrite>()

    /** when true, every commit fails */
    var failCommits = false

    private val listeners = mutableMapOf<String, MutableList<EventListener<QuerySnapshot>>>()
    private val lastSnapshots = mutableMapOf<String, QuerySnapshot>()
    private val collections = mutableMapOf<String, CollectionReference>()
    private val documents = mutableMapOf<String, DocumentReference>()
    private var autoId = 0

    init {
        every { db.collection(any()) } answers { collection(firstArg()) }
        every { db.batch() } answers { newBatch() }
    }

    companion object {
        /** one fake for the whole test process, because Repositories.notifications keeps its first db */
        val shared = FakeFirestore()
    }

    /** forgets every write and listener, and makes commits succeed again */
    fun reset() {
        writes.clear()
        listeners.clear()
        lastSnapshots.clear()
        failCommits = false
    }

    fun install() {
        mockkStatic("com.google.firebase.firestore.FirestoreKt")
        every { Firebase.firestore } returns db
        mockkStatic(FirebaseFirestore::class)
        every { FirebaseFirestore.getInstance() } returns db
    }

    fun uninstall() {
        unmockkStatic("com.google.firebase.firestore.FirestoreKt")
        unmockkStatic(FirebaseFirestore::class)
    }

    /** the writes whose path starts with the given collection name */
    fun writesTo(collection: String): List<FakeWrite> =
        writes.filter { it.path.startsWith("$collection/") }

    /** sends these documents to the listener of a collection, on the main thread */
    fun emit(collection: String, vararg docs: FakeDoc) {
        val snapshot = mockk<QuerySnapshot>(relaxed = true)
        every { snapshot.documents } returns docs.map { doc ->
            val mock = mockk<DocumentSnapshot>(relaxed = true)
            every { mock.id } returns doc.id
            every { mock.getString(any()) } answers { doc.fields[firstArg<String>()] as? String }
            every { mock.getLong(any()) } answers { (doc.fields[firstArg<String>()] as? Number)?.toLong() }
            every { mock.getDouble(any()) } answers { (doc.fields[firstArg<String>()] as? Number)?.toDouble() }
            every { mock.get(any<String>()) } answers { doc.fields[firstArg<String>()] }
            every { mock.toObject(any<Class<Any>>()) } answers { doc.obj }
            mock
        }
        lastSnapshots[collection] = snapshot
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            listeners[collection]?.toList()?.forEach { it.onEvent(snapshot, null) }
        }
    }

    /** sends an error to the listeners of a collection, as when Firestore cannot be reached */
    fun emitError(collection: String) {
        val error = mockk<FirebaseFirestoreException>(relaxed = true)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            listeners[collection]?.toList()?.forEach { it.onEvent(null, error) }
        }
    }

    private fun collection(name: String): CollectionReference =
        collections.getOrPut(name) {
            val ref = mockk<CollectionReference>(relaxed = true)
            every { ref.addSnapshotListener(any<EventListener<QuerySnapshot>>()) } answers {
                val listener = firstArg<EventListener<QuerySnapshot>>()
                listeners.getOrPut(name) { mutableListOf() }.add(listener)
                lastSnapshots[name]?.let { listener.onEvent(it, null) }
                mockk<ListenerRegistration>(relaxed = true)
            }
            every { ref.document() } answers { document(name, "auto${autoId++}") }
            every { ref.document(any()) } answers { document(name, firstArg()) }
            ref
        }

    private fun document(collection: String, id: String): DocumentReference =
        documents.getOrPut("$collection/$id") {
            val path = "$collection/$id"
            val ref = mockk<DocumentReference>(relaxed = true)
            every { ref.id } returns id
            every { ref.path } returns path
            every { ref.set(any()) } answers {
                writes.add(FakeWrite("set", path, firstArg()))
                Tasks.forResult<Void>(null)
            }
            every { ref.update(any<Map<String, Any>>()) } answers {
                writes.add(FakeWrite("update", path, firstArg()))
                Tasks.forResult<Void>(null)
            }
            every { ref.update(any<String>(), any(), *anyVararg<Any>()) } answers {
                writes.add(FakeWrite("update", path, mapOf(firstArg<String>() to describe(secondArg()))))
                Tasks.forResult<Void>(null)
            }
            ref
        }

    private fun newBatch(): WriteBatch {
        val pending = mutableListOf<FakeWrite>()
        val batch = mockk<WriteBatch>(relaxed = true)
        every { batch.set(any<DocumentReference>(), any()) } answers {
            pending.add(FakeWrite("set", firstArg<DocumentReference>().path, secondArg()))
            batch
        }
        every { batch.update(any<DocumentReference>(), any<Map<String, Any>>()) } answers {
            pending.add(FakeWrite("update", firstArg<DocumentReference>().path, secondArg()))
            batch
        }
        every {
            batch.update(any<DocumentReference>(), any<String>(), any(), *anyVararg<Any>())
        } answers {
            pending.add(
                FakeWrite(
                    "update",
                    firstArg<DocumentReference>().path,
                    mapOf(secondArg<String>() to describe(thirdArg()))
                )
            )
            batch
        }
        every { batch.commit() } answers {
            if (failCommits) {
                Tasks.forException(RuntimeException("The fake commit failed."))
            } else {
                writes.addAll(pending)
                Tasks.forResult<Void>(null)
            }
        }
        return batch
    }

    /** turns an arrayUnion/arrayRemove into text such as "ArrayUnionFieldValue[2030-07-10]" */
    private fun describe(value: Any?): String {
        if (value !is FieldValue) return value.toString()
        var type: Class<*>? = value.javaClass
        while (type != null) {
            val field = type.declaredFields.firstOrNull { it.name == "elements" }
            if (field != null) {
                field.isAccessible = true
                return "${value.javaClass.simpleName}${field.get(value)}"
            }
            type = type.superclass
        }
        return value.javaClass.simpleName
    }
}
