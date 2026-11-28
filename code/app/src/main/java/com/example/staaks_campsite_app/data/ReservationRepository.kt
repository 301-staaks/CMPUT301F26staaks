package com.example.staaks_campsite_app.data

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.mutableStateListOf
import com.example.staaks_campsite_app.data.model.Reservation
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale

/**
 * saves reservations in firestore
 *
 * we still need: check dates as well as status when showing
 * active and past reservations
 *
 * @property reservations the reservations loaded from firestore
 */

class ReservationRepository {
    private val db = Firebase.firestore
    private val reservationsRef = db.collection("reservations")

    private val _reservations = mutableStateListOf<Reservation>()

    val reservations: List<Reservation>
        get() = _reservations

    /**
     * saves a reservation in firestore
     *
     * creates an id if the reservation does not have one
     *
     * @param reservation the reservation we want to save
     */

    fun saveReservation(reservation: Reservation) {
        if (reservation.reservationId.isBlank()) {
            reservation.reservationId = reservationsRef.document().id
        }

        reservationsRef.document(reservation.reservationId)
            .set(reservation)
    }

    /**
     * finds the loaded reservations for an entrant
     *
     * @param entrantId the id of the entrant
     * @return their reservations or an empty list if none are loaded
     */

    fun getReservationsForEntrant(entrantId: String): List<Reservation> {
        val result = mutableListOf<Reservation>()

        for (reservation in _reservations) {
            if (reservation.entrantId == entrantId) {
                result.add(reservation)
            }
        }

        return result
    }

    /**
     * finds the loaded reservations for a campsite
     *
     * includes reservations with any status
     *
     * @param campsiteId the id of the campsite
     * @return its reservations or an empty list if none are loaded
     */

    fun getReservationsForCampsite(campsiteId: String): List<Reservation> {
        val result = mutableListOf<Reservation>()

        for (reservation in _reservations) {
            if (reservation.campsiteId == campsiteId) {
                result.add(reservation)
            }
        }

        return result
    }

    /**
     * finds the campsite's loaded reservations with an active status
     *
     * only checks the status
     *
     * @param campsiteId the id of the campsite
     * @return its active reservations, or an empty list if none are loaded
     */

    fun getActiveReservationsForCampsite(campsiteId: String): List<Reservation> {
        val result = mutableListOf<Reservation>()

        for (reservation in _reservations) {
            if (reservation.campsiteId == campsiteId &&
                reservation.status == "Active"
            ) {
                result.add(reservation)
            }
        }

        return result
    }

    /**
     * updates a reservation's status in firestore without replacing its other fields
     *
     * the reservation does not need to be loaded in the local list
     * the update fails if the document does not exist.
     *
     * @param reservationId the id of the reservation to update
     * @param status the new status, such as Active or Canceled
     */
    fun updateReservationStatus(
        reservationId: String,
        status: String
    ) {
        reservationsRef.document(reservationId)
            .update("status", status)
    }

    /**
     * cancels a reservation and frees its dates in one batch (US 01.07.01, US 02.08.01)
     *
     * the status change and the campsite's booked dates are saved together, so a
     * failure leaves both unchanged
     *
     * @param reservation the reservation to cancel
     * @return a task that fails if the cancellation could not be saved
     */
    @RequiresApi(Build.VERSION_CODES.O)
    fun cancelReservation(reservation: Reservation): Task<Void> {
        if (reservation.reservationId.isBlank()) {
            return Tasks.forException(IllegalArgumentException("The reservation has no id."))
        }

        val nights = nightsOf(reservation)

        val batch = db.batch()
        batch.update(
            reservationsRef.document(reservation.reservationId),
            mapOf("status" to "Cancelled", "cancelledAt" to System.currentTimeMillis())
        )
        if (reservation.campsiteId.isNotBlank() && nights.isNotEmpty()) {
            batch.update(
                db.collection("campsites").document(reservation.campsiteId),
                "booked", FieldValue.arrayRemove(*nights.toTypedArray())
            )
        }
        return batch.commit()
    }

    /** every night (YYYY-MM-DD) from the start date to the end date, both included */
    private fun nightsOf(reservation: Reservation): List<String> {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val first = runCatching { format.parse(reservation.startDate) }.getOrNull() ?: return emptyList()
        val last = runCatching { format.parse(reservation.endDate) }.getOrNull() ?: return emptyList()
        val calendar = Calendar.getInstance().apply { time = first }
        val nights = mutableListOf<String>()
        while (!calendar.time.after(last)) {
            nights.add(format.format(calendar.time))
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
        return nights
    }

    /**
     * saves a new reservation and marks its dates as booked in one batch (US 01.04.02)
     *
     * @param reservation the reservation to save; gets an id if it has none
     * @return a task that fails if the reservation could not be saved
     */
    fun createReservation(reservation: Reservation): Task<Void> {
        if (reservation.reservationId.isBlank()) {
            reservation.reservationId = reservationsRef.document().id
        }
        val nights = nightsOf(reservation)

        val batch = db.batch()
        batch.set(reservationsRef.document(reservation.reservationId), reservation)
        if (reservation.campsiteId.isNotBlank() && nights.isNotEmpty()) {
            batch.update(
                db.collection("campsites").document(reservation.campsiteId),
                "booked", FieldValue.arrayUnion(*nights.toTypedArray())
            )
        }
        return batch.commit()
    }

    /**
     * checks if the last day of a reservation has passed
     * and updates its status accordingly
     */
    @RequiresApi(Build.VERSION_CODES.O)
    fun checkReservationPast() {
        for (reservation in _reservations) {
            if (reservation.status == "Active" && reservation.isPast(LocalDate.now().toString())) {
                updateReservationStatus(reservation.reservationId, "Past")
            }
        }
    }

    init {
        reservationsRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                return@addSnapshotListener
            }

            _reservations.clear()

            snapshot?.documents?.forEach { document ->
                val reservation = document.toObject(
                    Reservation::class.java
                )

                if (reservation != null) {
                    reservation.reservationId = document.id
                    _reservations.add(reservation)
                }
            }
        }
    }
}