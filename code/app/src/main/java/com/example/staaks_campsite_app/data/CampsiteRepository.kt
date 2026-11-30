package com.example.staaks_campsite_app.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import com.example.staaks_campsite_app.data.model.Campsite
import com.example.staaks_campsite_app.data.model.Owner
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.collections.filter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume


/**
 * Represents a list of campsite listings available in the system.
 * @property campsites List of campsite listings.
 * @property db Firebase Firestore instance for database operations.
 * @constructor Creates an empty campsite list.
 */
class CampsiteRepository(
    private val db: FirebaseFirestore? = try {
        FirebaseFirestore.getInstance()
    } catch (_: IllegalStateException) {
        null
    }
) {
    private val campsitesRef = db?.collection("campsites")

    private val _campsites = mutableStateListOf<Campsite>()

    val campsites: List<Campsite>
        get() = _campsites

    var isLoading by mutableStateOf(true)

    var loadError by mutableStateOf<String?>(null)

    private val listener = campsitesRef?.addSnapshotListener { snapshot, error ->

        isLoading = false

        if (error != null) {

            loadError = "Could not load campsites."

        } else if (snapshot == null) {

            loadError = "No campsite data was received."

        } else {

            loadError = null
            _campsites.clear()

            for (document in snapshot.documents) {

                val owner = Owner()

                owner.name = document.getString("owner.name") ?: ""
                owner.email = document.getString("owner.email") ?: ""
                owner.phone = document.getString("owner.phone") ?: ""

                val ownerId = document.getString("ownerId") ?: document.getString("owner.id") ?: ""

                val dates = mutableListOf<String>()
                val savedDates = document.get("date")

                if (savedDates is List<*>) {
                    for (date in savedDates) {
                        if (date is String) {
                            dates.add(date)
                        }
                    }
                }

                val images = mutableListOf<String>()
                val savedImages = document.get("images")

                if (savedImages is List<*>) {
                    for (image in savedImages) {
                        if (image is String) {
                            images.add(image)
                        }
                    }
                }

                val booked = mutableListOf<String>()
                val savedBooked = document.get("booked")

                if (savedBooked is List<*>) {
                    for (night in savedBooked) {
                        if (night is String) {
                            booked.add(night)
                        }
                    }
                }

                val tags = mutableListOf<String>()
                val savedTags = document.get("tags")

                if (savedTags is List<*>) {
                    for (tag in savedTags) {
                        if (tag is String) {
                            tags.add(tag)
                        }
                    }
                }

                val campsite = Campsite(
                    id = document.id,
                    ownerId = ownerId,
                    name = document.getString("name") ?: "",
                    location = document.getString("location") ?: "",
                    address = document.getString("address") ?: "",
                    coords = document.getGeoPoint("coords") ?: GeoPoint(0.0, 0.0),
                    capacity = document.getLong("capacity")?.toInt() ?: 0,
                    date = dates,
                    price = document.getDouble("price") ?: 0.0,
                    images = images,
                    description = document.getString("description") ?: "",
                    rules = document.getString("rules") ?: "",
                    rating = document.getDouble("rating") ?: 0.0,
                    ratingCount = document.getLong("ratingCount")?.toInt() ?: 0,
                    booked = booked,
                    tags = tags
                )

                _campsites.add(campsite)
            }
        }
    }
    /**
     * stops listening when the repository is no longer needed.
     */
    fun close() {
        listener?.remove()
    }


    /**
     * generate a unique ID for a new campsite listing.
     * @return A unique ID generated by Firestore.
     */
    fun generateUniqueID(): String {
        return campsitesRef?.document()?.id ?: ""
    }

    /**
     * Retrieves a campsite by its unique ID.
     * @param owner the owner of the campsite.
     * @return The campsite with the specified ID, or null if not found.
     */
    fun getCampsitesByOwner(ownerId: String): List<Campsite> {
        return campsites.filter { it.ownerId == ownerId }
    }

    fun getCampsiteById(campsiteId: String): Campsite? {
        return campsites.find { it.id == campsiteId }
    }

    /**
     * Retrieves the total counts of the campsites
     * @return The total counts of the campsites
     */
    fun count(): Int {
        return campsites.size
    }

    /**
     * Creates a new campsite listing and adds it to the system.
     * @param owner The owner of the campsite.
     * @param name The name of the campsite.
     * @param location The location of the campsite.
     * @param capacity The maximum capacity of the campsite.
     * @param price The nightly price of the campsite.
     * @param date The available dates for booking.
     * @param images Optional list of images associated with the campsite.
     * @param description Optional description of the campsite.
     * @param rating Optional rating of the campsite.
     */
    fun createAndAddCampsite(
        ownerId: String = "",
        name: String = "",
        location: String = "",
        address: String = "",
        coords: GeoPoint = GeoPoint(0.0, 0.0),
        capacity: Int = 0,
        price: Double = 0.0,
        date: MutableList<String> = mutableListOf(),
        images: MutableList<String>? = null,
        description: String = "",
        rating: Double = 0.0
    ) {
        val autoId = campsitesRef?.document()?.id ?: ""

        val campsite = Campsite(
            id = autoId,
            ownerId = ownerId,
            name = name,
            location = location,
            address = address,
            coords = coords,
            capacity = capacity,
            price = price,
            date = date,
            images = images ?: mutableListOf(),
            description = description,
            rating = rating
        )

        campsitesRef?.document(campsite.id)?.set(campsite)
    }

    /**
     * Adds a new campsite listing to the system if the ID does not exist in the database.
     * Update if ID exist in the database.
     * @param campsite The campsite listing to be added.
     */
    fun addOrUpdateCampsite(campsite: Campsite) {
        val docId = campsite.id.ifBlank { campsitesRef?.document()?.id ?: "" }
        campsitesRef?.document(docId)?.set(campsite)
    }

    /**
     * Deletes an existing campsite listing in the system.
     * @param campsite The campsite listing to be deleted.
     * @throws IllegalArgumentException if the campsite with the specified ID does not exist.
     */
    fun deleteCampsite(campsite: Campsite) {
        if (campsite.id.isNotBlank()) {
            campsitesRef?.document(campsite.id)?.delete()
        }
    }

    /**
     * starts the admin campsite removal process
     *
     * loads document ids from lotteries, reservations and images
     * before preparing the related updates and deletions
     *
     * @param campsiteId the id of the campsite to remove
     * @param onSuccess the action called after the removal is good
     * @param onError the action that receives an error message
     */
    fun removeCampsiteByAdmin(
        campsiteId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (campsiteId.isBlank()) {
            onError("Select a campsite first.")
            return
        }

        loadDocumentIds("lotteries", onError) { lotteryIds ->

            loadDocumentIds("reservations", onError) { reservationIds ->

                loadDocumentIds("images", onError) { imageIds ->

                    deleteCampsiteRecords(
                        campsiteId,
                        lotteryIds,
                        reservationIds,
                        imageIds,
                        onSuccess,
                        onError
                    )
                }
            }
        }
    }
    /**
     * loads the document ids from a firestore collection
     *
     * reports an error if the read fails or the result comes from cache.
     *
     * @param collectionName the name of the collection to read
     * @param onError the action that receives an error message
     * @param onLoaded the action that receives the loaded document ids
     */
    private fun loadDocumentIds(
        collectionName: String,
        onError: (String) -> Unit,
        onLoaded: (List<String>) -> Unit
    ) {
        db?.collection(collectionName)?.get()?.addOnCompleteListener { task ->

            if (!task.isSuccessful) {

                onError("Could not load $collectionName.")

            } else {

                val ids = mutableListOf<String>()

                for (document in task.result.documents) {
                    ids.add(document.id)
                }

                onLoaded(ids)
            }
        }
    }


    /**
     * removes a campsite and updates its related records in one transaction.
     *
     * closes matching lotteries and clears their campsite references
     * cancels matching active reservations and saves the campsite name
     * deletes matching image records and the campsite document
     *
     * @param campsiteId the id of the campsite to remove
     * @param lotteryIds the lottery document ids to check
     * @param reservationIds the reservation document ids to check
     * @param imageIds the image document ids to check
     * @param onSuccess the action called after the transaction succeeds
     * @param onError the action that receives an error message
     */
    private fun deleteCampsiteRecords(
        campsiteId: String,
        lotteryIds: List<String>,
        reservationIds: List<String>,
        imageIds: List<String>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        db?.runTransaction { transaction ->

            val campsiteReference = campsitesRef?.document(campsiteId)
            val campsite = campsiteReference?.let { transaction.get(it) }

            campsite?.let {
                if (it.exists()) {

                    val lotteriesToClose = mutableListOf<String>()
                    val reservationsToCancel = mutableListOf<String>()
                    val imagesToDelete = mutableListOf<String>()

                    // finds the lotteries linked to this campsite
                    for (id in lotteryIds) {

                        val reference = db.collection("lotteries").document(id)
                        val lottery = transaction.get(reference)

                        if (
                            lottery.exists() &&
                            lottery.getString("campsiteId") == campsiteId
                        ) {
                            lotteriesToClose.add(id)
                        }
                    }

                    // finds the active reservations linked to this campsite
                    for (id in reservationIds) {

                        val reference = db.collection("reservations").document(id)
                        val reservation = transaction.get(reference)

                        if (
                            reservation.exists() &&
                            reservation.getString("campsiteId") == campsiteId &&
                            reservation.getString("status") == "Active"
                        ) {
                            reservationsToCancel.add(id)
                        }
                    }

                    // finds the image records linked to this campsite
                    for (id in imageIds) {

                        val reference = db.collection("images").document(id)
                        val image = transaction.get(reference)

                        if (
                            image.exists() &&
                            image.getString("campsiteId") == campsiteId
                        ) {
                            imagesToDelete.add(id)
                        }
                    }

                    // closes the lotteries and removes their campsite references.
                    for (id in lotteriesToClose) {

                        val reference = db.collection("lotteries").document(id)

                        transaction.update(
                            reference,
                            "campsiteId",
                            "",
                            "status",
                            "Closed"
                        )
                    }

                    // keeps the reservations for booking history
                    for (id in reservationsToCancel) {

                        val reference = db.collection("reservations").document(id)

                        transaction.update(
                            reference,
                            "status",
                            "Cancelled",
                            "campsiteName",
                            campsite.getString("name") ?: ""
                        )
                    }

                    // deletes the campsite's image records
                    for (id in imagesToDelete) {

                        val reference = db.collection("images").document(id)

                        transaction.delete(reference)
                    }

                    // deletes the campsite
                    transaction.delete(campsiteReference)

                    true

                } else {

                    false
                }
            }

        }?.addOnCompleteListener { task ->

            if (task.isSuccessful) {

                if (task.result == true) {
                    onSuccess()
                } else {
                    onError("This campsite no longer exists.")
                }

            } else {

                onError(
                    task.exception?.localizedMessage
                        ?: "Could not delete the campsite."
                )
            }
        }
    }

    /**
     * Filters campsites based on specified criteria.
     * @param location Optional location filter.
     * @param date Optional date filter.
     * @param capacity Optional capacity filter.
     * @return A list of filtered campsites.
     */
    fun filterCampsites(
        keyword: String = "",
        location: String = "",
        date: List<String> = emptyList(),
        capacity: Int = 0,
    ): List<Campsite> {
        return campsites.filter { campsite ->
            val matchesKeyword = keyword == "" ||
                    campsite.name.contains(keyword, ignoreCase = true) ||
                    campsite.location.contains(keyword, ignoreCase = true)
            val matchesLocation = location == "" ||
                    campsite.location.contains(location, ignoreCase = true)

            val matchesGuests = capacity == 0 ||
                    campsite.capacity >= capacity

            val matchesDates = date.isEmpty() ||
                    (campsite.date.containsAll(date) && date.none { it in campsite.booked })

            matchesKeyword && matchesLocation && matchesGuests && matchesDates
        }
    }
}


