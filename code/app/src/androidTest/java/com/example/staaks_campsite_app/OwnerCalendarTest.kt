package com.example.staaks_campsite_app

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.model.Campsite
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 AI usage, Anthropic, Claude, "Generate me a test for the OwnerCalendarTest class with a fakeFirestore", 2026-11-28
 */
/**
 * UI tests for the owner's campsite calendar, run against a fake Firestore.
 *
 * US 02.06.01 the owner views the booked dates of their campsite
 */
@RunWith(AndroidJUnit4::class)
class OwnerCalendarTest {

    @get:Rule
    val rule = createComposeRule()

    private val fake = FakeFirestore.shared
    private lateinit var campsites: CampsiteRepository
    private lateinit var nav: NavHostController

    @Before
    fun setUp() {
        fake.reset()
        fake.install()
        campsites = CampsiteRepository(fake.db)
    }

    @After
    fun tearDown() {
        fake.uninstall()
    }

    private fun campsiteDoc(booked: List<String> = listOf("2030-07-11")) = FakeDoc(
        "c1",
        mapOf(
            "name" to "Lake View", "ownerId" to "o1", "location" to "Banff, AB", "capacity" to 4,
            "date" to listOf("2030-07-10", "2030-07-11", "2030-07-12", "2030-08-05"),
            "booked" to booked
        )
    )

    private fun monthTitle(year: Int, month: Int): String {
        val calendar = Calendar.getInstance().apply { clear(); set(year, month - 1, 1) }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(calendar.time)
    }

    /** opens the calendar page on top of a stand-in owner main page */
    private fun openCalendar() {
        rule.setContent {
            nav = rememberNavController()
            NavHost(navController = nav, startDestination = "owner_main") {
                composable("owner_main") { Text("Owner main page") }
                composable("owner_campsite_calendar/{campsiteId}") { entry ->
                    OwnerCampsiteCalendar(
                        navController = nav,
                        campsiteId = entry.arguments?.getString("campsiteId") ?: "",
                        campsiteRepository = campsites
                    )
                }
            }
        }
        rule.runOnUiThread { nav.navigate("owner_campsite_calendar/c1") }
        rule.waitForIdle()
    }

    @Test
    fun theCalendarButtonOnACampsiteCardOpensThatCampsitesCalendar() {
        val sites = listOf(
            Campsite(id = "c1", ownerId = "o1", name = "Lake Site", location = "Banff, AB", capacity = 4)
        )
        rule.setContent {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "owner_main") {
                composable("owner_main") {
                    OwnerMain(navController = navController, campsites = sites, onEditCampsite = {})
                }
                composable("owner_campsite_calendar/{campsiteId}") { entry ->
                    Text("Calendar page for ${entry.arguments?.getString("campsiteId")}")
                }
            }
        }
        rule.onNodeWithText("Lake Site").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Calendar").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Calendar page for c1").assertIsDisplayed()
    }

    @Test
    fun bookedDatesCannotBeTappedAndAvailableDatesCanBe() {
        fake.emit("campsites", campsiteDoc())
        openCalendar()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText(monthTitle(2030, 7)).assertIsDisplayed()
        rule.onNodeWithText("10").assertHasClickAction()
        rule.onNodeWithText("11").assertHasNoClickAction()
        rule.onNodeWithText("Orange: booked    White: available    Grey: not offered").assertIsDisplayed()
    }

    @Test
    fun theOwnerCanMoveBetweenMonths() {
        fake.emit("campsites", campsiteDoc())
        openCalendar()
        rule.onNodeWithText(">").performClick()
        rule.waitForIdle()
        rule.onNodeWithText(monthTitle(2030, 8)).assertIsDisplayed()
        rule.onNodeWithText("5").assertHasClickAction()
        rule.onNodeWithText("<").performClick()
        rule.waitForIdle()
        rule.onNodeWithText(monthTitle(2030, 7)).assertIsDisplayed()
    }

    @Test
    fun theCalendarShowsADateThatWasJustBooked() {
        fake.emit("campsites", campsiteDoc(booked = listOf("2030-07-11")))
        openCalendar()
        rule.onNodeWithText("10").assertHasClickAction()

        fake.emit("campsites", campsiteDoc(booked = listOf("2030-07-10", "2030-07-11")))
        rule.waitForIdle()
        rule.onNodeWithText("10").assertHasNoClickAction()
    }

    @Test
    fun theBackButtonReturnsToTheOwnersMainPage() {
        fake.emit("campsites", campsiteDoc())
        openCalendar()
        rule.onNodeWithText("< Back").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Owner main page").assertIsDisplayed()
    }

    @Test
    fun aCampsiteThatCannotBeFoundShowsAnErrorMessage() {
        fake.emit("campsites")
        openCalendar()
        rule.onNodeWithText("Could not load the calendar for this campsite.").assertIsDisplayed()
    }

    @Test
    fun aLoadErrorShowsAnErrorMessage() {
        fake.emitError("campsites")
        openCalendar()
        rule.onNodeWithText("Could not load the calendar: Could not load campsites.").assertIsDisplayed()
    }
}
