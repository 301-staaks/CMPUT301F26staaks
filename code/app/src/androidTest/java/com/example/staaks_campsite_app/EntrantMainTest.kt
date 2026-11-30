package com.example.staaks_campsite_app

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.staaks_campsite_app.data.CampsiteRepository
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for the entrant's Home screen, run against a fake Firestore (no real Firebase).
 *
 * US 01.01.01 search for campsites
 * US 01.01.02 filter campsites by location, date and number of guests
 * US 01.01.03 see the list of campsites that match the filters
 */
@RunWith(AndroidJUnit4::class)
class EntrantMainUiTest {

    @get:Rule
    val rule = createComposeRule()

    private val fake = FakeFirestore()
    private lateinit var campsites: CampsiteRepository

    private val lake = FakeDoc(
        "c1",
        mapOf(
            "name" to "Lake View", "location" to "Banff, AB", "capacity" to 4,
            "date" to listOf("2030-07-01", "2030-07-02", "2030-07-03"),
            "booked" to emptyList<String>(), "ownerId" to "o1"
        )
    )
    private val dunes = FakeDoc(
        "c2",
        mapOf(
            "name" to "Desert Dunes", "location" to "Drumheller, AB", "capacity" to 8,
            "date" to listOf("2030-07-01", "2030-07-02", "2030-07-03"),
            "booked" to listOf("2030-07-02"), "ownerId" to "o1"
        )
    )

    @Before
    fun setUp() {
        fake.install()
        campsites = CampsiteRepository(fake.db)
    }

    @After
    fun tearDown() {
        fake.uninstall()
    }

    private fun showHome() {
        rule.setContent {
            val nav = rememberNavController()
            NavHost(navController = nav, startDestination = "home") {
                composable("home") { Home(navController = nav, campsites = campsites) }
                composable("entrant_campsite/{campsiteId}") { Text("Campsite details page") }
            }
        }
        fake.emit("campsites", lake, dunes)
        rule.waitForIdle()
    }

    private fun search(term: String) {
        rule.onNodeWithText("Keyword").performTextInput(term)
        rule.onNodeWithContentDescription("Search").performClick()
        rule.waitForIdle()
    }

    private fun openFilters() {
        rule.onNodeWithContentDescription("Filter").performClick()
        rule.waitForIdle()
    }

    // US 01.01.01
    @Test
    fun searchBarIsShownAtTheTopOfHome() {
        showHome()
        rule.onNodeWithText("Keyword").assertIsDisplayed()
    }

    // US 01.01.01
    @Test
    fun searchByNameShowsOnlyMatchingCampsites() {
        showHome()
        search("Lake")
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText("Desert Dunes").assertDoesNotExist()
    }

    // US 01.01.01
    @Test
    fun searchWithNoMatchShowsNoCampsitesFound() {
        showHome()
        search("zzz")
        rule.onNodeWithText("No campsites found").assertIsDisplayed()
    }

    // US 01.01.01
    @Test
    fun clearingTheSearchBoxShowsAllCampsitesAgain() {
        showHome()
        search("Lake")
        rule.onNodeWithText("Desert Dunes").assertDoesNotExist()
        rule.onNodeWithText("Lake").performTextClearance()
        rule.waitForIdle()
        rule.onNodeWithText("Desert Dunes").assertIsDisplayed()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
    }

    // US 01.01.02
    @Test
    fun filtersPanelOffersLocationDateAndGuests() {
        showHome()
        openFilters()
        rule.onNodeWithText("Location").assertIsDisplayed()
        rule.onNodeWithText("Start Date").assertIsDisplayed()
        rule.onNodeWithText("End Date").assertIsDisplayed()
        rule.onNodeWithText("Number of Guests").assertIsDisplayed()
        rule.onNodeWithText("Apply Filter").assertIsDisplayed()
        rule.onNodeWithText("Clear Filter").assertIsDisplayed()
    }

    // US 01.01.02, US 01.01.03
    @Test
    fun filterByLocationShowsOnlyMatchingCampsites() {
        showHome()
        openFilters()
        rule.onNodeWithText("Location").performTextInput("Banff")
        rule.onNodeWithText("Apply Filter").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText("Desert Dunes").assertDoesNotExist()
    }

    // US 01.01.02
    @Test
    fun filterByGuestsShowsOnlyCampsitesThatFitEveryone() {
        showHome()
        openFilters()
        rule.onNodeWithText("Number of Guests").performTextInput("6")
        rule.onNodeWithText("Apply Filter").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Desert Dunes").assertIsDisplayed()
        rule.onNodeWithText("Lake View").assertDoesNotExist()
    }

    // US 01.01.02: a campsite with a booked night in the range is not available
    @Test
    fun filterByDatesLeavesOutCampsitesWithABookedNight() {
        showHome()
        openFilters()
        rule.onNodeWithText("Start Date").performTextInput("2030-07-01")
        rule.onNodeWithText("End Date").performTextInput("2030-07-03")
        rule.onNodeWithText("Apply Filter").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText("Desert Dunes").assertDoesNotExist()
    }

    // US 01.01.03
    @Test
    fun clearFilterShowsTheFullListAgain() {
        showHome()
        openFilters()
        rule.onNodeWithText("Location").performTextInput("Banff")
        rule.onNodeWithText("Apply Filter").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Desert Dunes").assertDoesNotExist()

        openFilters()
        rule.onNodeWithText("Clear Filter").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Desert Dunes").assertIsDisplayed()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
    }

    // US 01.01.03
    @Test
    fun tappingACampsiteOpensItsDetailsPage() {
        showHome()
        rule.onNodeWithText("Lake View").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Campsite details page").assertIsDisplayed()
    }
}
