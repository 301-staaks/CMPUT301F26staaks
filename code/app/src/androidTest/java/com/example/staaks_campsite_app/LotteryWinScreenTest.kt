package com.example.staaks_campsite_app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.data.getDeviceId
import com.example.staaks_campsite_app.data.model.Entrant
import com.example.staaks_campsite_app.data.model.Lottery
import com.example.staaks_campsite_app.data.model.Notification
import com.example.staaks_campsite_app.data.model.NotificationType
import com.example.staaks_campsite_app.data.model.Reservation
import com.example.staaks_campsite_app.data.model.WaitlistEntry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
/*
 AI usage, Anthropic, Claude, "Generate me a test for the Lottery Win page with a fakeFirestore", 2026-11-28
 */
/**
 * UI tests for the Lottery Win page, run against a fake Firestore (no real Firebase).
 *
 * US 01.04.01 see available dates, only winners can open the page
 * US 01.04.02 choose a campsite and dates in a multiple campsite lottery
 * US 01.04.03 decline a win
 * plus the rules and policies checkbox before Confirm Reservation
 */
@RunWith(AndroidJUnit4::class)
class LotteryWinScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val fake = FakeFirestore.shared
    private lateinit var lotteries: LotteryRepository
    private lateinit var campsites: CampsiteRepository
    private val me = getDeviceId(ApplicationProvider.getApplicationContext())

    private val july = listOf("2030-07-10", "2030-07-11", "2030-07-12")

    @Before
    fun setUp() {
        fake.reset()
        fake.install()
        lotteries = LotteryRepository()
        campsites = CampsiteRepository(fake.db)
    }

    @After
    fun tearDown() {
        fake.uninstall()
    }

    private fun campsiteDoc(
        id: String,
        name: String,
        dates: List<String> = july,
        booked: List<String> = emptyList(),
        rules: String = "No campfires after 10pm"
    ) = FakeDoc(
        id,
        mapOf(
            "name" to name, "ownerId" to "o1", "capacity" to 4,
            "date" to dates, "booked" to booked, "rules" to rules
        )
    )

    private fun lotteryDoc(
        winners: List<String> = listOf(me),
        campsiteIds: List<String> = listOf("c1")
    ) = FakeDoc(
        "l1",
        obj = Lottery(
            lotteryId = "l1",
            campsiteId = campsiteIds.first(),
            campsiteIds = campsiteIds.toMutableList(),
            bookingStartDate = "2030-07-01",
            bookingEndDate = "2030-07-31",
            status = "Drawn",
            drawCompleted = true,
            winnerIds = winners.toMutableList()
        )
    )

    /** opens the page; the repositories created by the page itself get their data afterwards */
    private fun showPage(
        lottery: FakeDoc = lotteryDoc(),
        vararg campsiteDocs: FakeDoc = arrayOf(campsiteDoc("c1", "Lake View"))
    ) {
        rule.setContent {
            val nav = rememberNavController()
            NavHost(navController = nav, startDestination = "win") {
                composable("win") {
                    LotteryWinScreen(nav, "l1", lotteries, campsites)
                }
            }
        }
        fake.emit("lotteries", lottery)
        fake.emit("campsites", *campsiteDocs)
        rule.waitForIdle()
    }

    private fun tapDay(day: String) {
        rule.onNodeWithText(day).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun tapConfirm() {
        rule.onNodeWithText("Confirm Reservation").performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun tickRules() {
        rule.onNode(isToggleable()).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun chooseJuly10To12() {
        tapDay("10")
        tapDay("12")
    }

    /** how many nodes show this text */
    private fun count(text: String): Int =
        rule.onAllNodes(hasText(text)).fetchSemanticsNodes().size

    // ---------- US 01.04.01 ----------

    @Test
    fun winnerSeesTheWinPageAndCampsite() {
        showPage()
        rule.onNodeWithText("You won!").assertIsDisplayed()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
    }

    @Test
    fun entrantWhoDidNotWinSeesTheWinnersOnlyMessage() {
        showPage(lottery = lotteryDoc(winners = listOf("someone-else")))
        rule.onNodeWithText("Only winners of this lottery can open this page.").assertIsDisplayed()
    }

    @Test
    fun bookedDatesCannotBeSelected() {
        showPage(campsiteDocs = arrayOf(campsiteDoc("c1", "Lake View", booked = listOf("2030-07-11"))))
        tapDay("11")
        rule.onNodeWithText("Arrival: -   Departure: -").assertIsDisplayed()
        tapDay("10")
        rule.onNodeWithText("Arrival: 2030-07-10   Departure: -").assertIsDisplayed()
    }

    // an empty date list now means "the whole booking period" (winAvailableDates),
    // so "no available dates" needs every offered day to be booked
    @Test
    fun campsiteWithNoAvailableDatesShowsAMessage() {
        showPage(campsiteDocs = arrayOf(campsiteDoc("c1", "Lake View", booked = july)))
        rule.onNodeWithText("This campsite has no available dates.").assertIsDisplayed()
    }

    @Test
    fun campsiteWithNoDateListOffersTheWholeBookingPeriod() {
        showPage(campsiteDocs = arrayOf(campsiteDoc("c1", "Lake View", dates = emptyList())))
        rule.onNodeWithText("This campsite has no available dates.").assertDoesNotExist()
        tapDay("20")
        rule.onNodeWithText("Arrival: 2030-07-20   Departure: -").assertIsDisplayed()
    }

    // ---------- US 01.04.02 ----------

    @Test
    fun multipleCampsiteLotteryListsEveryCampsiteAndSwitchingClearsTheDates() {
        showPage(
            lottery = lotteryDoc(campsiteIds = listOf("c1", "c2")),
            campsiteDocs = arrayOf(campsiteDoc("c1", "Lake View"), campsiteDoc("c2", "Pine Hollow"))
        )
        rule.onNodeWithText("Choose a campsite").assertIsDisplayed()
        rule.onNodeWithText("Lake View").performClick()
        rule.waitForIdle()
        chooseJuly10To12()
        rule.onNodeWithText("Arrival: 2030-07-10   Departure: 2030-07-12").performScrollTo().assertIsDisplayed()

        rule.onNodeWithText("Pine Hollow").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Arrival: -   Departure: -").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun departureBeforeArrivalShowsAnError() {
        showPage()
        tapDay("12")
        tapDay("10")
        rule.onNodeWithText("The departure date cannot be before the arrival date.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun rangeWithAnUnavailableDateShowsAnError() {
        showPage(campsiteDocs = arrayOf(campsiteDoc("c1", "Lake View", booked = listOf("2030-07-11"))))
        tapDay("10")
        tapDay("12")
        rule.onNodeWithText("The selected dates include an unavailable date.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun confirmingWithNoCampsiteOrDatesShowsAnError() {
        showPage(
            lottery = lotteryDoc(campsiteIds = listOf("c1", "c2")),
            campsiteDocs = arrayOf(campsiteDoc("c1", "Lake View"), campsiteDoc("c2", "Pine Hollow"))
        )
        tickRules()
        tapConfirm()
        rule.onNodeWithText("Select a campsite, an arrival date and a departure date.").assertIsDisplayed()
        assertTrue(fake.writes.isEmpty())
    }

    @Test
    fun confirmingCreatesTheReservationForTheChosenCampsiteAndBlocksItsDates() {
        showPage(
            lottery = lotteryDoc(campsiteIds = listOf("c1", "c2")),
            campsiteDocs = arrayOf(campsiteDoc("c1", "Lake View"), campsiteDoc("c2", "Pine Hollow"))
        )
        rule.onNodeWithText("Pine Hollow").performClick()
        rule.waitForIdle()
        chooseJuly10To12()
        tickRules()
        tapConfirm()
        rule.waitUntil(5_000) { fake.writesTo("notifications").isNotEmpty() }

        val reservation = fake.writesTo("reservations").single().data as Reservation
        assertEquals("c2", reservation.campsiteId)
        assertEquals(me, reservation.entrantId)
        assertEquals("2030-07-10", reservation.startDate)
        assertEquals("2030-07-12", reservation.endDate)
        assertEquals("l1", reservation.lotteryId)

        val booked = fake.writes.single { it.path == "campsites/c2" }.data as Map<*, *>
        assertTrue(booked["booked"].toString().contains("2030-07-11"))

        val notification = fake.writesTo("notifications").single().data as Notification
        assertEquals(NotificationType.CONFIRMATION, notification.type)
        assertEquals(me, notification.recipientId)
    }

    // ---------- rules and policies checkbox ----------

    @Test
    fun rulesCheckboxStartsUnchecked() {
        showPage()
        rule.onNode(isToggleable()).performScrollTo().assertIsOff()
    }

    @Test
    fun viewRulesShowsTheCampsitesRules() {
        showPage()
        rule.onNodeWithText("View Rules").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("No campfires after 10pm").assertIsDisplayed()
    }

    @Test
    fun confirmingWithoutTheCheckboxShowsAnErrorAndSavesNothing() {
        showPage()
        chooseJuly10To12()
        tapConfirm()
        rule.onNodeWithText("You must confirm you have read the campsite rules and policies.")
            .assertIsDisplayed()
        assertTrue(fake.writes.isEmpty())
    }

    @Test
    fun checkingTheBoxClearsTheError() {
        showPage()
        chooseJuly10To12()
        tapConfirm()
        tickRules()
        rule.onNode(isToggleable()).assertIsOn()
        rule.onNodeWithText("You must confirm you have read the campsite rules and policies.")
            .assertDoesNotExist()
    }

    @Test
    fun aFailedSaveShowsAnErrorAndSavesNothing() {
        showPage()
        chooseJuly10To12()
        tickRules()
        fake.failCommits = true
        tapConfirm()
        rule.waitUntil(5_000) {
            count("Could not create the reservation. Please try again.") > 0
        }
        assertTrue(fake.writes.isEmpty())
    }

    @Test
    fun anEntrantWhoAlreadyReservedSeesAMessageInsteadOfTheForm() {
        showPage()
        fake.emit(
            "reservations",
            FakeDoc(
                "r1",
                obj = Reservation(
                    reservationId = "r1", campsiteId = "c1", entrantId = me,
                    lotteryId = "l1", status = "Active"
                )
            )
        )
        rule.waitForIdle()
        rule.onNodeWithText("You have already reserved a campsite with this win.").assertIsDisplayed()
        rule.onNodeWithText("Confirm Reservation").assertDoesNotExist()
    }

    // ---------- US 01.04.03 ----------

    private fun openDeclineDialog() {
        rule.onNodeWithText("Decline").performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun confirmDecline() {
        rule.onNode(hasText("Decline") and hasAnyAncestor(isDialog())).performClick()
    }

    @Test
    fun declineAsksForConfirmationWithAnOptionalReason() {
        showPage()
        openDeclineDialog()
        rule.onNodeWithText("Decline this reservation?").assertIsDisplayed()
        rule.onNodeWithText("Reason (optional)").assertIsDisplayed()
    }

    @Test
    fun cancellingTheDeclineChangesNothing() {
        showPage()
        openDeclineDialog()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Decline this reservation?").assertDoesNotExist()
        rule.onNodeWithText("You won!").performScrollTo().assertIsDisplayed()
        assertTrue(fake.writes.isEmpty())
    }

    @Test
    fun decliningReleasesTheWinSavesTheReasonAndDrawsAReplacement() {
        showPage()
        fake.emit(
            "waitlist",
            FakeDoc("w1", obj = WaitlistEntry("w1", "l1", me, "2030-01-01", "Selected", 1L)),
            FakeDoc("w2", obj = WaitlistEntry("w2", "l1", "other1", "2030-01-02", "Waiting", 0L))
        )
        fake.emit(
            "users",
            FakeDoc("other1", mapOf("type" to "ENTRANT"), obj = Entrant().apply { id = "other1" })
        )
        rule.waitForIdle()

        openDeclineDialog()
        rule.onNodeWithText("Reason (optional)").performTextInput("changed my mind")
        confirmDecline()
        rule.waitUntil(5_000) { fake.writesTo("notifications").isNotEmpty() }

        val declined = fake.writes.single { it.path == "waitlist/w1" }.data as Map<*, *>
        assertEquals("Declined", declined["status"])
        assertEquals("changed my mind", declined["declineReason"])

        val selected = fake.writes.single { it.path == "waitlist/w2" }.data as Map<*, *>
        assertEquals("Selected", selected["status"])

        val winnerUpdates = fake.writes.filter { it.path == "lotteries/l1" }.map { it.data.toString() }
        assertTrue(winnerUpdates.any { it.contains("ArrayRemove") && it.contains(me) })
        assertTrue(winnerUpdates.any { it.contains("ArrayUnion") && it.contains("other1") })

        val notification = fake.writesTo("notifications").single().data as Notification
        assertEquals(NotificationType.WIN, notification.type)
        assertEquals("other1", notification.recipientId)
    }

    @Test
    fun aFailedDeclineShowsAnErrorAndKeepsTheWin() {
        showPage()
        fake.emit(
            "waitlist",
            FakeDoc("w1", obj = WaitlistEntry("w1", "l1", me, "2030-01-01", "Selected", 1L))
        )
        rule.waitForIdle()

        fake.failCommits = true
        openDeclineDialog()
        confirmDecline()
        rule.waitUntil(5_000) {
            count("Could not decline. You still have your win.") > 0
        }
        assertTrue(fake.writes.isEmpty())
        rule.onNodeWithText("Decline this reservation?").assertIsDisplayed()
    }
}
