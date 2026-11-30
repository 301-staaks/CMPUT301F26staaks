package com.example.staaks_campsite_app

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.staaks_campsite_app.data.getDeviceId
import com.example.staaks_campsite_app.data.model.Entrant
import com.example.staaks_campsite_app.data.model.Lottery
import com.example.staaks_campsite_app.data.model.Notification
import com.example.staaks_campsite_app.data.model.NotificationType
import com.example.staaks_campsite_app.data.model.Reservation
import com.example.staaks_campsite_app.data.model.UserType
import com.example.staaks_campsite_app.data.model.WaitlistEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
/*
 AI usage, Anthropic, Claude, "Generate me a test for the ReservationScreen with a fakeFirestore", 2026-11-28

 */
/**
 * UI tests for the Reservations screen, run against a fake Firestore (no real Firebase).
 *
 * US 01.06.01 / 01.06.02 entrant active reservations and booking history
 * US 01.07.01 entrant cancels a reservation
 * US 02.07.01 / 02.07.02 / 02.07.03 owner active, past and cancelled lists
 * US 02.08.01 owner rejects a reservation
 * and opening a won lottery from the Lotteries tab (US 01.04.01 to 01.04.03)
 */
@RunWith(AndroidJUnit4::class)
class ReservationScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val fake = FakeFirestore.shared
    private val me = getDeviceId(ApplicationProvider.getApplicationContext())

    @Before
    fun setUp() {
        fake.reset()
        fake.install()
    }

    @After
    fun tearDown() {
        fake.uninstall()
    }

    // ---------- test data ----------

    private fun campsiteDoc(
        id: String,
        name: String,
        owner: String = me,
        location: String = "Banff, AB"
    ) = FakeDoc(
        id,
        mapOf(
            "name" to name, "ownerId" to owner, "location" to location,
            "capacity" to 4, "date" to emptyList<String>(), "booked" to emptyList<String>()
        )
    )

    private fun reservationDoc(
        id: String,
        campsiteId: String = "c1",
        campsiteName: String = "Lake View",
        entrantId: String = me,
        start: String = "2030-08-01",
        end: String = "2030-08-05",
        status: String = "Active",
        lotteryId: String = "",
        cancelledAt: Long = 0L
    ) = FakeDoc(
        id,
        obj = Reservation(
            reservationId = id, campsiteId = campsiteId, entrantId = entrantId,
            startDate = start, endDate = end, status = status, campsiteName = campsiteName,
            lotteryId = lotteryId, cancelledAt = cancelledAt
        )
    )

    private fun userDoc(id: String, name: String) = FakeDoc(
        id,
        mapOf("type" to "ENTRANT"),
        obj = Entrant().also { it.id = id; it.name = name }
    )

    private fun lotteryDoc(
        winners: List<String> = emptyList(),
        campsiteIds: List<String> = listOf("c1"),
        bookingEnd: String = "2030-12-31"
    ) = FakeDoc(
        "l1",
        obj = Lottery(
            lotteryId = "l1", campsiteId = campsiteIds.first(),
            campsiteIds = campsiteIds.toMutableList(),
            bookingStartDate = "2030-01-01", bookingEndDate = bookingEnd,
            status = "Drawn", drawCompleted = true, winnerIds = winners.toMutableList()
        )
    )

    private fun waitlistDoc(id: String, entrant: String, status: String, selectedAt: Long = 0L) =
        FakeDoc(id, obj = WaitlistEntry(id, "l1", entrant, "2030-01-01", status, selectedAt))

    private fun dayFromToday(offset: Int): String {
        val calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, offset) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }

    // ---------- helpers ----------

    private fun open(type: UserType) {
        rule.setContent {
            val nav = rememberNavController()
            NavHost(navController = nav, startDestination = "res") {
                composable("res") { ReservationScreen(navController = nav, userType = type) }
                composable("lottery_win/{lotteryId}") { entry ->
                    Text("Lottery Win page ${entry.arguments?.getString("lotteryId")}")
                }
            }
        }
        rule.waitForIdle()
    }

    /** the tab button; the first match is the tab because it is above every card */
    private fun tab(label: String) {
        rule.onAllNodes(hasText(label) and hasClickAction()).onFirst().performClick()
        rule.waitForIdle()
    }

    private fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun notifications(): List<Notification> =
        fake.writesTo("notifications").map { it.data as Notification }

    // ---------- US 01.06.01 entrant: active reservations ----------

    @Test
    fun entrantActiveTabShowsCampsiteLocationDatesAndConfirmed() {
        fake.emit("campsites", campsiteDoc("c1", "Lake View", owner = "o1"))
        fake.emit("reservations", reservationDoc("r1"))
        open(UserType.ENTRANT)
        tab("Active")
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText("📍 Banff, AB").assertIsDisplayed()
        rule.onNodeWithText("📅 2030-08-01  →  2030-08-05").assertIsDisplayed()
        rule.onNodeWithText("Confirmed").assertIsDisplayed()
    }

    @Test
    fun entrantWithNoActiveReservationsSeesAMessage() {
        open(UserType.ENTRANT)
        tab("Active")
        rule.onNodeWithText("No active reservations").assertIsDisplayed()
    }

    @Test
    fun aFinishedStayLeavesActiveAndShowsAsCompletedInHistory() {
        fake.emit("reservations", reservationDoc("r1", start = "2020-01-01", end = "2020-01-05"))
        open(UserType.ENTRANT)
        tab("Active")
        rule.onNodeWithText("No active reservations").assertIsDisplayed()
        tab("Past")
        rule.onNodeWithText("Completed").assertIsDisplayed()
    }

    // ---------- US 01.06.02 entrant: booking history ----------

    @Test
    fun historyShowsPastAndCancelledStaysNewestFirst() {
        fake.emit(
            "reservations",
            reservationDoc("r1", campsiteName = "Alpha", start = "2020-01-01", end = "2020-01-05", status = "Past"),
            reservationDoc("r2", campsiteName = "Bravo", start = "2021-03-01", end = "2021-03-05", status = "Cancelled"),
            reservationDoc("r3", campsiteName = "Charlie", start = "2019-05-01", end = "2019-05-05", status = "Past")
        )
        open(UserType.ENTRANT)
        tab("Past")
        rule.onNodeWithText("Cancelled").assertIsDisplayed()
        assertTrue(top("Bravo") < top("Alpha"))
        assertTrue(top("Alpha") < top("Charlie"))
    }

    @Test
    fun entrantWithNoHistorySeesAMessage() {
        open(UserType.ENTRANT)
        tab("Past")
        rule.onNodeWithText("No past reservations").assertIsDisplayed()
    }

    // ---------- lotteries tab: opening a won lottery ----------

    @Test
    fun aWonLotteryOpensTheLotteryWinPage() {
        fake.emit("campsites", campsiteDoc("c1", "Lake View", owner = "o1"))
        fake.emit("lotteries", lotteryDoc(winners = listOf(me)))
        fake.emit("waitlist", waitlistDoc("w1", me, "Selected", 1L))
        open(UserType.ENTRANT)
        rule.onNodeWithText("Lake View").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Lottery Win page l1").assertIsDisplayed()
    }

    @Test
    fun aLotteryThatWasNotWonDoesNotOpenTheWinPage() {
        fake.emit("campsites", campsiteDoc("c1", "Lake View", owner = "o1"))
        fake.emit("lotteries", lotteryDoc(winners = listOf("someone-else")))
        fake.emit("waitlist", waitlistDoc("w1", me, "Waiting"))
        open(UserType.ENTRANT)
        rule.onNodeWithText("Lake View").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Lottery Win page l1").assertDoesNotExist()
    }

    @Test
    fun aLotteryWithSeveralCampsitesIsTitledMultipleCampsites() {
        fake.emit(
            "campsites",
            campsiteDoc("c1", "Lake View", owner = "o1"),
            campsiteDoc("c2", "Pine Hollow", owner = "o1")
        )
        fake.emit("lotteries", lotteryDoc(winners = listOf(me), campsiteIds = listOf("c1", "c2")))
        fake.emit("waitlist", waitlistDoc("w1", me, "Selected", 1L))
        open(UserType.ENTRANT)
        rule.onNodeWithText("Multiple Campsites").assertIsDisplayed()
    }

    @Test
    fun aDeclinedLotteryShowsDeclined() {
        fake.emit("campsites", campsiteDoc("c1", "Lake View", owner = "o1"))
        fake.emit("lotteries", lotteryDoc(winners = emptyList()))
        fake.emit("waitlist", waitlistDoc("w1", me, "Declined", 1L))
        open(UserType.ENTRANT)
        rule.onNodeWithText("Declined").assertIsDisplayed()
    }

    // ---------- US 01.07.01 entrant cancels ----------

    private fun entrantWithOneActiveReservation(start: String = "2030-08-01", end: String = "2030-08-05") {
        fake.emit("campsites", campsiteDoc("c1", "Lake View", owner = "o1"))
        fake.emit("reservations", reservationDoc("r1", start = start, end = end))
        open(UserType.ENTRANT)
        tab("Active")
    }

    @Test
    fun cancelAsksForConfirmationAndKeepChangesNothing() {
        entrantWithOneActiveReservation()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Cancel reservation?").assertIsDisplayed()
        rule.onNodeWithText("Keep").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Cancel reservation?").assertDoesNotExist()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        assertTrue(fake.writes.none { it.path == "reservations/r1" })
    }

    @Test
    fun confirmingCancelCancelsTheReservationAndFreesItsDates() {
        entrantWithOneActiveReservation()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Confirm").performClick()
        rule.waitUntil(5_000) { fake.writes.any { it.path == "campsites/c1" } }

        val status = fake.writes.single { it.path == "reservations/r1" }.data as Map<*, *>
        assertEquals("Cancelled", status["status"])
        val freed = fake.writes.single { it.path == "campsites/c1" }.data.toString()
        assertTrue(freed.contains("ArrayRemove") && freed.contains("2030-08-03"))
    }

    @Test
    fun aFailedCancelShowsAnErrorAndKeepsTheReservation() {
        entrantWithOneActiveReservation()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        fake.failCommits = true
        rule.onNodeWithText("Confirm").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Could not complete this. The reservation was kept."))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(fake.writes.isEmpty())
    }

    @Test
    fun insideTheDeadlineCancelIsDisabledWithAMessage() {
        entrantWithOneActiveReservation(start = dayFromToday(1), end = dayFromToday(3))
        rule.onNodeWithText("Cancel").assertIsNotEnabled()
        rule.onNodeWithText("Cancellation deadline has passed").assertIsDisplayed()
    }

    @Test
    fun outsideTheDeadlineCancelIsEnabled() {
        entrantWithOneActiveReservation()
        rule.onNodeWithText("Cancel").assertIsEnabled()
    }

    @Test
    fun aPastStayHasNoCancelButton() {
        fake.emit("reservations", reservationDoc("r1", start = "2020-01-01", end = "2020-01-05"))
        open(UserType.ENTRANT)
        tab("Past")
        rule.onNodeWithText("Cancel").assertDoesNotExist()
    }

    // ---------- US 02.07.01 owner: active ----------

    private fun ownerData() {
        fake.emit(
            "campsites",
            campsiteDoc("c1", "Lake View", owner = me),
            campsiteDoc("c9", "Other Camp", owner = "another-owner")
        )
        fake.emit("users", userDoc("e1", "Eve Entrant"), userDoc("other1", "Otto Other"))
    }

    @Test
    fun ownerActiveShowsOnlyTheOwnersCampsitesWithEntrantAndButtons() {
        ownerData()
        fake.emit(
            "reservations",
            reservationDoc("r1", entrantId = "e1"),
            reservationDoc("r2", campsiteId = "c9", campsiteName = "Other Camp", entrantId = "e1")
        )
        open(UserType.OWNER)
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText("Entrant: Eve Entrant").assertIsDisplayed()
        rule.onNodeWithText("📅 2030-08-01  →  2030-08-05").assertIsDisplayed()
        rule.onNodeWithText("Message").assertIsDisplayed()
        rule.onNodeWithText("Reject").assertIsDisplayed()
        rule.onNodeWithText("Other Camp").assertDoesNotExist()
    }

    @Test
    fun ownerWithNoActiveReservationsSeesAMessage() {
        ownerData()
        open(UserType.OWNER)
        rule.onNodeWithText("No active reservations").assertIsDisplayed()
    }

    // ---------- US 02.07.02 owner: past ----------

    @Test
    fun ownerPastShowsFinishedStaysAsCompletedNewestFirst() {
        ownerData()
        fake.emit(
            "reservations",
            reservationDoc("r1", campsiteName = "Lake View", entrantId = "e1", start = "2020-01-01", end = "2020-01-05"),
            reservationDoc("r2", campsiteName = "Lake View", entrantId = "other1", start = "2021-03-01", end = "2021-03-05"),
            reservationDoc("r3", campsiteName = "Lake View", entrantId = "e1", start = "2022-01-01", end = "2022-01-05", status = "Cancelled")
        )
        open(UserType.OWNER)
        tab("Past")
        rule.onNodeWithText("Entrant: Otto Other").assertIsDisplayed()
        rule.onNodeWithText("Entrant: Eve Entrant").assertIsDisplayed()
        assertTrue(top("Entrant: Otto Other") < top("Entrant: Eve Entrant"))
        assertEquals(2, rule.onAllNodes(hasText("Completed")).fetchSemanticsNodes().size)
        rule.onNodeWithText("📅 2022-01-01  →  2022-01-05").assertDoesNotExist()
    }

    @Test
    fun ownerWithNoPastReservationsSeesAMessage() {
        ownerData()
        open(UserType.OWNER)
        tab("Past")
        rule.onNodeWithText("No past reservations").assertIsDisplayed()
    }

    // ---------- US 02.07.03 owner: cancelled ----------

    @Test
    fun ownerCancelledShowsDeletedUserCancellationDateAndNewestCancelledFirst() {
        ownerData()
        val older = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse("2030-05-01")!!.time
        val newer = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse("2030-06-15")!!.time
        fake.emit(
            "reservations",
            reservationDoc("r1", entrantId = "e1", status = "Cancelled", cancelledAt = older),
            reservationDoc("r2", entrantId = "gone", status = "Cancelled", cancelledAt = newer),
            reservationDoc("r3", entrantId = "e1", status = "Active")
        )
        open(UserType.OWNER)
        tab("Cancelled")
        rule.onNodeWithText("Entrant: Deleted user").assertIsDisplayed()
        rule.onNodeWithText("Cancelled on 2030-06-15").assertIsDisplayed()
        rule.onNodeWithText("Cancelled on 2030-05-01").assertIsDisplayed()
        assertTrue(top("Entrant: Deleted user") < top("Entrant: Eve Entrant"))
    }

    // ---------- US 02.08.01 owner rejects ----------

    private fun ownerWithOneActiveReservation(lotteryEnds: String = "2030-12-31") {
        ownerData()
        fake.emit("lotteries", lotteryDoc(winners = listOf("e1"), bookingEnd = lotteryEnds))
        fake.emit(
            "waitlist",
            waitlistDoc("w1", "e1", "Selected", 1L),
            waitlistDoc("w2", "other1", "Waiting")
        )
        fake.emit("reservations", reservationDoc("r1", entrantId = "e1", lotteryId = "l1"))
        open(UserType.OWNER)
    }

    @Test
    fun rejectAsksForAnOptionalReasonAndKeepChangesNothing() {
        ownerWithOneActiveReservation()
        rule.onNodeWithText("Reject").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Reject reservation?").assertIsDisplayed()
        rule.onNodeWithText("Reason (optional)").assertIsDisplayed()
        rule.onNodeWithText("Keep").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        assertTrue(fake.writes.none { it.path.startsWith("waitlist/") || it.path == "campsites/c1" })
    }

    @Test
    fun confirmingRejectCancelsFreesDatesNotifiesWithTheReasonAndDrawsAReplacement() {
        ownerWithOneActiveReservation()
        rule.onNodeWithText("Reject").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Reason (optional)").performTextInput("double booked")
        rule.onNodeWithText("Confirm").performClick()
        rule.waitUntil(5_000) { notifications().any { it.type == NotificationType.WIN } }

        val cancelled = fake.writes.single { it.path == "reservations/r1" }.data as Map<*, *>
        assertEquals("Cancelled", cancelled["status"])
        assertTrue(fake.writes.single { it.path == "campsites/c1" }.data.toString().contains("2030-08-03"))

        val rejection = notifications().single { it.type == NotificationType.REJECTION }
        assertEquals("e1", rejection.recipientId)
        assertTrue(rejection.message.contains("Lake View"))
        assertTrue(rejection.message.contains("double booked"))

        assertEquals("Rejected", (fake.writes.single { it.path == "waitlist/w1" }.data as Map<*, *>)["status"])
        assertEquals("Selected", (fake.writes.single { it.path == "waitlist/w2" }.data as Map<*, *>)["status"])
        assertEquals("other1", notifications().single { it.type == NotificationType.WIN }.recipientId)
    }

    @Test
    fun rejectingAfterTheLotteryEndedOnlyFreesTheDates() {
        ownerWithOneActiveReservation(lotteryEnds = "2020-12-31")
        rule.onNodeWithText("Reject").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Confirm").performClick()
        rule.waitUntil(5_000) { notifications().any { it.type == NotificationType.REJECTION } }

        assertTrue(fake.writes.any { it.path == "campsites/c1" })
        assertTrue(fake.writes.none { it.path.startsWith("waitlist/") })
        assertTrue(notifications().none { it.type == NotificationType.WIN })
    }

    @Test
    fun aFailedRejectShowsAnErrorAndKeepsTheReservation() {
        ownerWithOneActiveReservation()
        rule.onNodeWithText("Reject").performClick()
        rule.waitForIdle()
        fake.failCommits = true
        rule.onNodeWithText("Confirm").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Could not complete this. The reservation was kept."))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(fake.writes.isEmpty())
    }
}
