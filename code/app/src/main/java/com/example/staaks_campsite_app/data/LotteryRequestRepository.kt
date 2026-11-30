package com.example.staaks_campsite_app.data

import androidx.compose.runtime.mutableStateListOf
import com.example.staaks_campsite_app.data.model.Campsite
import com.example.staaks_campsite_app.data.model.Lottery
import com.example.staaks_campsite_app.data.model.LotteryRequest
import com.example.staaks_campsite_app.data.model.Notification
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore

/**
 * the notification types used by lottery campsite requests (US 02.04.08)
 *
 * stored as plain strings in the "type" field of a Notification, like the other types
 */
object RequestNotificationType {
    const val REQUEST = "LOTTERY_REQUEST"

    const val ACCEPTED = "LOTTERY_REQUEST_ACCEPTED"

    const val DECLINED = "LOTTERY_REQUEST_DECLINED"
}


/**
 * Lottery campsite requests between owners (US 02.04.08) handled by notifications.
 *
 * A request notification is sent out to all other owners of campsites which you want to add to your lottery.
 * Your lottery is saved as "Pending" and is not visibile or joinable by entrants until all owners
 * accept or decline your request.
 * If all owners accept, automatically create the lottery, if at least one decclines, asks for your
 * confirmation if you still want to create the lottery without that campsite.
 * Once every request is dealt with, the lottery becomes "Open" (or "Closed" if its registration deadline)
 *
 * @param lotteryRepository where the loaded lotteries come from
 * @property requests the requests loaded from firestore
 */
class LotteryRequestRepository(private val lotteryRepository: LotteryRepository) {
    private val db = Firebase.firestore
    private val requestsRef = db.collection("lotteryRequests")
    private val lotteriesRef = db.collection("lotteries")
    private val notificationsRef = db.collection("notifications")

    private val _requests = mutableStateListOf<LotteryRequest>()

    val requests: List<LotteryRequest>
        get() = _requests

    /** the id a request of this lottery and campsite is saved under */
    fun requestIdFor(lotteryId: String, campsiteId: String): String =
        "${lotteryId}_${campsiteId}"

    /**
     * finds a loaded request
     *
     * @return the request for this lottery and campsite, or null if there is none
     */
    fun getRequest(lotteryId: String, campsiteId: String): LotteryRequest? {
        val id = requestIdFor(lotteryId, campsiteId)
        for (request in _requests) {
            if (request.requestId == id) {
                return request
            }
        }
        return null
    }

    /**
     * sends the requests for a lottery that was just saved as "Pending"
     *
     * saves one request and one notification per campsite, all in one batch, so either
     * everything is sent or nothing is. If sending fails, the pending lottery is cancelled
     *
     * @param lottery the saved lottery (it must have its id)
     * @param campsites the other owners' campsites being requested
     * @param requesterName the name shown in the other owners' notifications
     * @param onDone called with null when everything was sent, or with an error message
     */
    fun sendRequests(
        lottery: Lottery,
        campsites: List<Campsite>,
        requesterName: String,
        onDone: (String?) -> Unit
    ) {
        if (lottery.lotteryId.isBlank() || campsites.isEmpty()) {
            onDone("There are no campsites to request")
            return
        }
        for (campsite in campsites) {
            if (campsite.ownerId.isBlank() || campsite.ownerId == lottery.ownerId) {
                onDone("You can only request campsites from other owners")
                return
            }
        }

        val batch = db.batch()
        val now = System.currentTimeMillis()

        for (campsite in campsites) {
            val requestId = requestIdFor(lottery.lotteryId, campsite.id)
            batch.set(
                requestsRef.document(requestId),
                LotteryRequest(
                    requestId = requestId,
                    lotteryId = lottery.lotteryId,
                    campsiteId = campsite.id,
                    requesterId = lottery.ownerId,
                    campsiteOwnerId = campsite.ownerId,
                    status = "Pending",
                    requestedAt = now
                )
            )

            val note = newNotification(
                senderId = lottery.ownerId,
                recipientId = campsite.ownerId,
                campsiteId = campsite.id,
                campsiteName = campsite.name,
                type = RequestNotificationType.REQUEST,
                title = "Lottery request",
                message = "$requesterName asks to include ${campsite.name} in their lottery. " +
                        "Accept to add your campsite to it.",
                lotteryId = lottery.lotteryId
            )
            batch.set(notificationsRef.document(note.notificationId), note)
        }

        batch.commit()
            .addOnSuccessListener { onDone(null) }
            .addOnFailureListener {
                cancelPendingLottery(lottery.lotteryId, lottery.ownerId)
                onDone("Could not send the requests, so the lottery was not created. Please try again.")
            }
    }

    /**
     * the campsite owner's answer to a request, from their inbox
     *
     * Declining marks the request declined and notifies the lottery's owner, who then decides
     * (see [decide]). Accepting adds the campsite to the lottery, notifies the lottery's owner,
     * and opens the lottery if this was the last open request.
     *
     * @param request the request being answered
     * @param accept true to accept, false to decline
     * @param ownerId the id of the owner answering
     * @param ownerName their name, shown in the notification to the lottery's owner
     * @param campsiteName the requested campsite's name
     * @param onDone called with whether it worked and a message to show
     */
    fun respond(
        request: LotteryRequest,
        accept: Boolean,
        ownerId: String,
        ownerName: String,
        campsiteName: String,
        onDone: (Boolean, String) -> Unit
    ) {
        if (request.campsiteOwnerId != ownerId) {
            onDone(false, "Only the owner of the campsite can answer this request")
            return
        }
        if (request.status != "Pending") {
            onDone(false, "This request was already answered")
            return
        }
        val loaded = lotteryRepository.getLottery(request.lotteryId)
        if (loaded == null || loaded.status != "Pending") {
            onDone(false, "This lottery is no longer waiting for responses")
            return
        }
        if (accept && campsiteInOverlappingLottery(request.campsiteId, loaded)) {
            onDone(false, "Your campsite is already in another lottery with an overlapping booking period")
            return
        }

        val requestRef = requestsRef.document(request.requestId)
        val lotteryRef = lotteriesRef.document(request.lotteryId)

        db.runTransaction { transaction ->
            val requestSnap = transaction.get(requestRef)
            val lotterySnap = transaction.get(lotteryRef)

            check(requestSnap.exists() && requestSnap.getString("status") == "Pending") {
                "This request was already answered"
            }
            check(requestSnap.getString("campsiteOwnerId") == ownerId) {
                "Only the owner of the campsite can answer this request"
            }
            check(lotterySnap.exists() && lotterySnap.getString("status") == "Pending") {
                "This lottery is no longer waiting for responses"
            }

            val requesterId = lotterySnap.getString("ownerId") ?: ""
            val awaiting = lotterySnap.getLong("awaitingResponses") ?: 0L
            val closesAt = lotterySnap.getLong("registrationClosesAt") ?: 0L

            if (!accept) {
                // the lottery stays pending until its owner decides what to do
                transaction.update(requestRef, "status", "Declined")
                val note = newNotification(
                    senderId = ownerId,
                    recipientId = requesterId,
                    campsiteId = request.campsiteId,
                    campsiteName = campsiteName,
                    type = RequestNotificationType.DECLINED,
                    title = "Lottery request declined",
                    message = "$ownerName declined to include $campsiteName in your lottery. " +
                            "Do you want to create your lottery without it?",
                    lotteryId = request.lotteryId
                )
                transaction.set(notificationsRef.document(note.notificationId), note)
                return@runTransaction "Request declined."
            }

            val remaining = maxOf(awaiting - 1, 0L)
            val updates = finishUpdates(remaining, closesAt)
            updates["campsiteIds"] = FieldValue.arrayUnion(request.campsiteId)
            transaction.update(requestRef, "status", "Accepted")
            transaction.update(lotteryRef, updates)

            val note = newNotification(
                senderId = ownerId,
                recipientId = requesterId,
                campsiteId = request.campsiteId,
                campsiteName = campsiteName,
                type = RequestNotificationType.ACCEPTED,
                title = "Lottery request accepted",
                message = "$ownerName accepted. $campsiteName is now part of your lottery." +
                        outcomeText(remaining, closesAt),
                lotteryId = request.lotteryId
            )
            transaction.set(notificationsRef.document(note.notificationId), note)
            "Request accepted. $campsiteName was added to the lottery."
        }
            .addOnSuccessListener { text -> onDone(true, text) }
            .addOnFailureListener { error ->
                onDone(false, error.localizedMessage ?: "Could not save your answer. Please try again.")
            }
    }

    /**
     * the lottery owner's decision after a campsite owner declined
     *
     * - create without it: that campsite is dropped. The lottery opens once no other requests
     *   are waiting.
     * - cancel: the whole lottery is cancelled.
     *
     * @param request the declined request
     * @param createWithout true to continue without the campsite, false to cancel the lottery
     * @param ownerId the id of the lottery's owner
     * @param onDone called with whether it worked and a message to show
     */
    fun decide(
        request: LotteryRequest,
        createWithout: Boolean,
        ownerId: String,
        onDone: (Boolean, String) -> Unit
    ) {
        val requestRef = requestsRef.document(request.requestId)
        val lotteryRef = lotteriesRef.document(request.lotteryId)

        db.runTransaction { transaction ->
            val requestSnap = transaction.get(requestRef)
            val lotterySnap = transaction.get(lotteryRef)

            check(requestSnap.exists() && requestSnap.getString("status") == "Declined") {
                "This request is not waiting for your decision"
            }
            check(lotterySnap.exists() && lotterySnap.getString("status") == "Pending") {
                "This lottery is no longer waiting for responses"
            }
            check(lotterySnap.getString("ownerId") == ownerId) {
                "Only the owner of the lottery can decide this"
            }

            transaction.update(requestRef, "status", "Dropped")

            if (!createWithout) {
                transaction.update(
                    lotteryRef,
                    mapOf<String, Any?>("status" to "Closed", "awaitingResponses" to 0L)
                )
                return@runTransaction "The lottery was cancelled."
            }

            val awaiting = lotterySnap.getLong("awaitingResponses") ?: 0L
            val closesAt = lotterySnap.getLong("registrationClosesAt") ?: 0L
            val remaining = maxOf(awaiting - 1, 0L)
            transaction.update(lotteryRef, finishUpdates(remaining, closesAt))
            "Got it, your lottery goes ahead without that campsite." + outcomeText(remaining, closesAt)
        }
            .addOnSuccessListener { text -> onDone(true, text) }
            .addOnFailureListener { error ->
                onDone(false, error.localizedMessage ?: "Could not save your decision. Please try again.")
            }
    }

    /**
     * cancels a lottery that is still waiting for answers
     *
     * @param lotteryId the pending lottery
     * @param ownerId the id of the lottery's owner
     * @param onDone called with whether it worked and a message to show
     */
    fun cancelPendingLottery(
        lotteryId: String,
        ownerId: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val lotteryRef = lotteriesRef.document(lotteryId)

        db.runTransaction { transaction ->
            val lotterySnap = transaction.get(lotteryRef)
            check(lotterySnap.exists() && lotterySnap.getString("ownerId") == ownerId) {
                "Only the owner of the lottery can cancel it"
            }
            check(lotterySnap.getString("status") == "Pending") {
                "This lottery is no longer waiting for responses"
            }
            transaction.update(
                lotteryRef,
                mapOf<String, Any?>("status" to "Closed", "awaitingResponses" to 0L)
            )
            "The lottery was cancelled."
        }
            .addOnSuccessListener { text -> onDone(true, text) }
            .addOnFailureListener { error ->
                onDone(false, error.localizedMessage ?: "Could not cancel the lottery. Please try again.")
            }
    }

    /**
     * the fields to change on a lottery after one of its requests was resolved
     *
     * when none are left waiting the lottery opens, or closes if its registration deadline has
     * already passed
     */
    private fun finishUpdates(remaining: Long, closesAt: Long): MutableMap<String, Any?> {
        val updates = mutableMapOf<String, Any?>("awaitingResponses" to remaining)
        if (remaining == 0L) {
            updates["status"] = if (closesAt > System.currentTimeMillis()) "Open" else "Closed"
        }
        return updates
    }

    /**
     * the sentence added to a message to say what happens to the lottery next
     */
    private fun outcomeText(remaining: Long, closesAt: Long): String = when {
        remaining > 0L ->
            " Waiting for $remaining more ${if (remaining == 1L) "response" else "responses"}."
        closesAt > System.currentTimeMillis() ->
            " Your lottery is now open for registration."
        else ->
            " The registration deadline passed before everyone responded, so the lottery was closed."
    }

    /**
     * true if the campsite is already in another lottery with an overlapping booking period
     */
    private fun campsiteInOverlappingLottery(campsiteId: String, lottery: Lottery): Boolean {
        for (other in lotteryRepository.lotteries) {
            if (other.lotteryId != lottery.lotteryId &&
                other.status != "Closed" &&
                other.includesCampsite(campsiteId) &&
                other.bookingOverlaps(lottery.bookingStartDate, lottery.bookingEndDate)
            ) {
                return true
            }
        }
        return false
    }

    /**
     * builds a notification (not saved yet) with its own id
     */
    private fun newNotification(
        senderId: String,
        recipientId: String,
        campsiteId: String,
        campsiteName: String,
        type: String,
        title: String,
        message: String,
        lotteryId: String
    ): Notification {
        val id = notificationsRef.document().id
        return Notification(
            notificationId = id,
            senderId = senderId,
            recipientId = recipientId,
            campsiteId = campsiteId,
            campsiteName = campsiteName,
            type = type,
            title = title,
            message = message,
            lotteryId = lotteryId,
            batchId = id,
            sentAt = Timestamp.now()
        )
    }

    init {
        requestsRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                return@addSnapshotListener
            }

            _requests.clear()

            snapshot?.documents?.forEach { document ->
                val request = document.toObject(LotteryRequest::class.java)

                if (request != null) {
                    request.requestId = document.id
                    _requests.add(request)
                }
            }
        }
    }
}
