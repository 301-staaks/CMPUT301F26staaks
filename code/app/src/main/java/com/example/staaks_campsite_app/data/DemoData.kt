package com.example.staaks_campsite_app.data

import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * TEMPORARY demo data for showing the lottery and reservation screens.
 * delete this file when it is no longer needed.
 *
 * every document id starts with "demo_", so remove() deletes exactly what load() wrote.
 * nothing is written until load() is called. every date is based on today.
 */
object DemoData {

    private const val OWNER = "demo_owner"
    private const val E1 = "demo_entrant_1"

    private class Doc(val collection: String, val id: String, val data: Map<String, Any>)

    private fun day(offset: Int): String {
        val calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, offset) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }

    private fun days(from: Int, to: Int): List<String> = (from..to).map { day(it) }

    private fun millisFromNow(offsetDays: Int): Long =
        System.currentTimeMillis() + offsetDays * 24L * 60 * 60 * 1000

    private fun campsite(
        id: String, owner: String, name: String, location: String, capacity: Int, price: Double,
        available: List<String>, booked: List<String>, rules: String
    ) = Doc(
        "campsites", id,
        mapOf(
            "ownerId" to owner, "name" to name, "location" to location,
            "capacity" to capacity, "price" to price,
            "date" to available, "booked" to booked, "images" to emptyList<String>(),
            "description" to "$name is a demo campsite with fire pits, picnic tables and lake access.",
            "rules" to rules, "rating" to 4.5, "ratingCount" to 12
        )
    )

    private fun user(id: String, type: String, name: String) = Doc(
        "users", id,
        mapOf(
            "type" to type, "name" to name, "email" to "$id@example.com",
            "phone" to "555-0100", "profileImageId" to ""
        )
    )

    private fun lottery(
        id: String, owner: String, campsiteIds: List<String>, status: String, drawn: Boolean,
        regStart: Int, regEnd: Int, bookStart: Int, bookEnd: Int,
        winners: List<String>, waitlistCount: Int,
        closesAt: Long = millisFromNow(regEnd)
    ) = Doc(
        "lotteries", id,
        mapOf(
            "ownerId" to owner, "campsiteId" to campsiteIds.first(), "campsiteIds" to campsiteIds,
            "status" to status, "drawCompleted" to drawn, "numberOfWinners" to 1,
            "registrationStartDate" to day(regStart), "registrationEndDate" to day(regEnd),
            "registrationClosesAt" to closesAt,
            "bookingStartDate" to day(bookStart), "bookingEndDate" to day(bookEnd),
            "drawnAt" to if (drawn) System.currentTimeMillis() else 0L,
            "winnerIds" to winners, "waitlistCount" to waitlistCount, "membershipVersion" to 0
        )
    )

    private fun waitlist(id: String, lottery: String, entrant: String, status: String) = Doc(
        "waitlist", id,
        mapOf(
            "lotteryId" to lottery, "entrantId" to entrant, "joinedDate" to day(-20),
            "status" to status,
            "selectedAt" to if (status == "Selected") System.currentTimeMillis() else 0L,
            "replacementProcessed" to false, "declineReason" to ""
        )
    )

    private fun reservation(
        id: String, campsiteId: String, campsiteName: String, entrant: String,
        start: Int, end: Int, status: String, lotteryId: String = "", cancelledDaysAgo: Int = 0
    ) = Doc(
        "reservations", id,
        mapOf(
            "campsiteId" to campsiteId, "campsiteName" to campsiteName, "entrantId" to entrant,
            "startDate" to day(start), "endDate" to day(end), "status" to status,
            "lotteryId" to lotteryId,
            "cancelledAt" to if (cancelledDaysAgo > 0) millisFromNow(-cancelledDaysAgo) else 0L
        )
    )

    /**
     * every demo document. "me" is this device's id: the campsites it owns, the lotteries it
     * joined and the reservations it made, so the owner and entrant screens both have data.
     */
    private fun documents(me: String): List<Doc> = listOf(
        // people
        user(OWNER, "OWNER", "Demo Owner"),
        user(E1, "ENTRANT", "Alex Demo"),

        // campsites owned by this device
        campsite(
            "demo_c1", me, "Lakeside Retreat", "Banff, AB", 6, 45.0,
            days(10, 70), days(20, 23), "No campfires after 10pm. Quiet hours 10pm to 7am."
        ),
        campsite(
            "demo_c2", me, "Pine Hollow", "Canmore, AB", 4, 30.0,
            days(5, 60), emptyList(), "Pets must be on a leash. Pack out all garbage."
        ),
        campsite(
            "demo_c3", me, "Coyote Flats", "Drumheller, AB", 8, 55.0,
            days(15, 75), days(25, 28), "Fires only in the provided pits. No fireworks."
        ),
        // campsites owned by the demo owner
        campsite(
            "demo_c4", OWNER, "Mountain View", "Jasper, AB", 5, 40.0,
            days(30, 90), days(40, 43), "Respect wildlife. Store food in the bear lockers."
        ),
        campsite(
            "demo_c5", OWNER, "Prairie Sky", "Medicine Hat, AB", 10, 35.0,
            days(30, 90), emptyList(), "Check out by 11am. No generators after 9pm."
        ),

        // lotteries this device joined or won (owned by the demo owner)
        lottery("demo_lottery_won", OWNER, listOf("demo_c4", "demo_c5"), "Drawn", true,
            -30, -10, 30, 90, listOf(me), 2),
        lottery("demo_lottery_open", OWNER, listOf("demo_c5"), "Open", false,
            -5, 14, 60, 90, emptyList(), 1),
        lottery("demo_lottery_lost", OWNER, listOf("demo_c5"), "Drawn", true,
            -30, -10, 45, 75, listOf(E1), 2),
        // open, sign-up already closed, not drawn yet: the draw checker draws this one
        lottery("demo_lottery_draw", OWNER, listOf("demo_c5"), "Open", false,
            -10, -1, 40, 60, emptyList(), 2,
            closesAt = System.currentTimeMillis() - 60_000L),
        // lotteries owned by this device
        lottery("demo_lottery_mine_open", me, listOf("demo_c1"), "Open", false,
            -3, 10, 25, 55, emptyList(), 1),
        lottery("demo_lottery_mine_drawn", me, listOf("demo_c3"), "Drawn", true,
            -20, -5, 20, 50, listOf(E1), 1),

        // waiting lists
        waitlist("demo_w_won_me", "demo_lottery_won", me, "Selected"),
        waitlist("demo_w_won_e1", "demo_lottery_won", E1, "Waiting"),
        waitlist("demo_w_open_e1", "demo_lottery_open", E1, "Waiting"),
        waitlist("demo_w_lost_me", "demo_lottery_lost", me, "Waiting"),
        waitlist("demo_w_lost_e1", "demo_lottery_lost", E1, "Selected"),
        waitlist("demo_w_draw_me", "demo_lottery_draw", me, "Waiting"),
        waitlist("demo_w_draw_e1", "demo_lottery_draw", E1, "Waiting"),
        waitlist("demo_w_mine_open_e1", "demo_lottery_mine_open", E1, "Waiting"),
        waitlist("demo_w_mine_drawn_e1", "demo_lottery_mine_drawn", E1, "Selected"),

        // reservations this device made as an entrant
        reservation("demo_res_me_active", "demo_c4", "Mountain View", me, 40, 43, "Active"),
        reservation("demo_res_me_past", "demo_c5", "Prairie Sky", me, -40, -37, "Past"),
        reservation("demo_res_me_cancelled", "demo_c4", "Mountain View", me, 50, 52,
            "Cancelled", cancelledDaysAgo = 5),
        // reservations demo entrants made at this device's campsites (owner screens)
        reservation("demo_res_own_active_1", "demo_c1", "Lakeside Retreat", E1, 20, 23, "Active"),
        reservation("demo_res_own_active_2", "demo_c3", "Coyote Flats", E1, 25, 28, "Active",
            lotteryId = "demo_lottery_mine_drawn"),
        reservation("demo_res_own_past", "demo_c1", "Lakeside Retreat", E1, -30, -27, "Past"),
        reservation("demo_res_own_cancelled", "demo_c2", "Pine Hollow", E1, 12, 14,
            "Cancelled", cancelledDaysAgo = 2)
    )

    /** writes every demo document in one batch; nothing else is touched */
    fun load(deviceId: String): Task<Void> {
        val db = Firebase.firestore
        val batch = db.batch()
        for (doc in documents(deviceId)) {
            batch.set(db.collection(doc.collection).document(doc.id), doc.data)
        }
        return batch.commit()
    }

    /** deletes only the documents load() wrote (ids starting with demo_) */
    fun remove(): Task<Void> {
        val db = Firebase.firestore
        val batch = db.batch()
        for (doc in documents("")) {
            batch.delete(db.collection(doc.collection).document(doc.id))
        }
        return batch.commit()
    }
}
