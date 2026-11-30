package com.example.staaks_campsite_app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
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
 * UI tests for the admin Home screen, run against a fake Firestore.
 *
 * US 03.04.01 the admin browses all registered campsites
 */
@RunWith(AndroidJUnit4::class)
class AdminMainTest {

    @get:Rule
    val rule = createComposeRule()

    private val fake = FakeFirestore.shared
    private lateinit var campsites: CampsiteRepository
    private lateinit var nav: NavHostController

    private val lake = FakeDoc(
        "c1",
        mapOf(
            "name" to "Lake View", "ownerId" to "owner-one", "location" to "Banff, AB",
            "capacity" to 4, "price" to 25.0, "date" to emptyList<String>(), "booked" to emptyList<String>()
        )
    )
    private val dunes = FakeDoc(
        "c2",
        mapOf(
            "name" to "Desert Dunes", "ownerId" to "owner-two", "location" to "Drumheller, AB",
            "capacity" to 8, "price" to 40.0, "date" to emptyList<String>(), "booked" to emptyList<String>()
        )
    )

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

    private fun openAdmin() {
        rule.setContent {
            nav = rememberNavController()
            NavHost(navController = nav, startDestination = "admin_main") {
                composable("admin_main") {
                    AdminMain(
                        navController = nav,
                        campsites = campsites.campsites,
                        campsiteRepository = campsites,
                        isLoading = campsites.isLoading,
                        loadError = campsites.loadError
                    )
                }
                composable("admin_campsite/{campsiteId}") { entry ->
                    AdminCampsite(nav, entry.arguments?.getString("campsiteId") ?: "")
                }
            }
        }
        rule.waitForIdle()
    }

    private fun search(term: String) {
        rule.onNodeWithText("Keyword").performTextInput(term)
        rule.onNodeWithContentDescription("Search").performClick()
        rule.waitForIdle()
    }

    @Test
    fun adminSeesEveryOwnersCampsitesAsSummaryCards() {
        fake.emit("campsites", lake, dunes)
        openAdmin()
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText("Desert Dunes").assertIsDisplayed()
        rule.onNodeWithText("📍 Banff, AB").assertIsDisplayed()
        rule.onNodeWithText("👥 4").assertIsDisplayed()
        rule.onNodeWithText("💰 \$${String.format("%.2f", 25.0)}").assertIsDisplayed()
    }

    @Test
    fun searchNarrowsTheList() {
        fake.emit("campsites", lake, dunes)
        openAdmin()
        search("Lake")
        rule.onNodeWithText("Lake View").assertIsDisplayed()
        rule.onNodeWithText("Desert Dunes").assertDoesNotExist()
    }

    @Test
    fun filteringByLocationNarrowsTheList() {
        fake.emit("campsites", lake, dunes)
        openAdmin()
        rule.onNodeWithContentDescription("Filter").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Location").performTextInput("Drumheller")
        rule.onNodeWithText("Apply Filter").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Desert Dunes").assertIsDisplayed()
        rule.onNodeWithText("Lake View").assertDoesNotExist()
    }

    @Test
    fun aSearchWithNoMatchShowsNoCampsitesFound() {
        fake.emit("campsites", lake, dunes)
        openAdmin()
        search("zzz")
        rule.onNodeWithText("No campsites found").assertIsDisplayed()
    }

    @Test
    fun noRegisteredCampsitesShowsNoCampsitesFound() {
        fake.emit("campsites")
        openAdmin()
        rule.onNodeWithText("No campsites found").assertIsDisplayed()
    }

    @Test
    fun viewCampsiteOpensThatCampsitesPage() {
        fake.emit("campsites", lake, dunes)
        openAdmin()
        rule.onAllNodesWithText("View Campsite")[1].performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Delete Campsite").assertIsDisplayed()
    }

    @Test
    fun theCampsitePageShowsItsDetailsAndADeleteButton() {
        fake.emit("campsites", lake)
        openAdmin()
        rule.onNodeWithText("View Campsite").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Description").assertIsDisplayed()
        rule.onNodeWithText("Delete Campsite").assertIsDisplayed()
    }

    @Test
    fun theHomeIconReturnsTheAdminToTheAdminHome() {
        fake.emit("campsites", lake)
        openAdmin()
        rule.onNodeWithText("View Campsite").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Delete Campsite").assertIsDisplayed()
        rule.onNodeWithContentDescription("Home").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("View Campsite").assertIsDisplayed()
    }
}
