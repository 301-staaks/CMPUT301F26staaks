package com.example.staaks_campsite_app

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.toRoute
import com.example.staaks_campsite_app.Entree.EntreeCampsite
import com.example.staaks_campsite_app.Entree.OwnerCampsitePreview
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.data.Repositories
import com.example.staaks_campsite_app.data.notifiableEntrants
import com.example.staaks_campsite_app.data.getDeviceId
import com.example.staaks_campsite_app.data.model.admin_campsite
import com.example.staaks_campsite_app.data.model.owner_campsite
import com.example.staaks_campsite_app.data.UserRepository
import com.example.staaks_campsite_app.data.LotteryRequestRepository

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun CampsiteApp() {
    /*
    This is where we should initialize variables to be passed to screens in the app
     */

    val navController = rememberNavController()
    val campsiteRepository = remember { CampsiteRepository() }
    val lotteryRepository = remember { LotteryRepository() }
    val userRepository = remember { UserRepository() }
    val lotteryRequestRepository = remember { LotteryRequestRepository(lotteryRepository) }

    val context = LocalContext.current
    val currentUserId = remember(context) { getDeviceId(context) }
    LaunchedEffect(currentUserId) { android.util.Log.d("MyUserId", currentUserId) }

    DisposableEffect(campsiteRepository) {
        onDispose {
            campsiteRepository.close()
        }
    }


    NavHost(navController = navController, startDestination = "start") {
        //Remember to pass needed variables to screens
        composable("start") { StartScreen(navController) }
        composable("admin_main") {
            AdminMain(
                navController = navController,
                campsites = campsiteRepository.campsites,
                campsiteRepository = campsiteRepository,
                isLoading = campsiteRepository.isLoading,
                loadError = campsiteRepository.loadError
            )
        }
        composable("entree_main") {
            EntrantMain(
                navController = navController,
                lotteryRepository = lotteryRepository,
                currentUserId = currentUserId
            )
        }

        composable("entrant_campsite/{campsiteId}") { backStackEntry ->
            val campsiteId =
                backStackEntry.arguments?.getString("campsiteId") ?: ""

            EntrantCampsiteScreen(
                navController = navController,
                campsiteId = campsiteId,
                lotteryRepository = lotteryRepository,
                entrantId = currentUserId
            )
        }

        composable("entrant_campsite_review/{campsiteId}") { backStackEntry ->
            val campsiteId =
                backStackEntry.arguments?.getString("campsiteId") ?: ""

            EntreeCampsite(
                navController = navController,
                campsiteID = campsiteId,
                lotteryRepository = lotteryRepository,
                entrantId = currentUserId
            )
        }
        composable("entree_review_new") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("campsiteId")
            EntreeReviewNew(
                navController = navController,
                campsiteId = id ?: "",
            )
        }
        composable("profile_screen") { ProfileScreen(navController) }
        composable("policy_guidelines_screen") { PolicyGuidelinesPage(navController) }
        composable("entree_res_screen") { EntreeResScreen(navController, lotteryRepository, campsiteRepository) }
        composable("entree_inbox_screen") { EntreeInboxScreen(navController) }
        composable("entrant_messages_screen") { OwnerMessages(navController) }
        composable("qr_scanner_screen") { QRScannerScreen(navController) }
        composable("lottery_win/{lotteryId}") { entry ->
            LotteryWinScreen(
                navController = navController,
                lotteryId = entry.arguments?.getString("lotteryId") ?: "",
                lotteryRepository = lotteryRepository,
                campsiteRepository = campsiteRepository
            )
        }
        composable("entrant_conversation/{conversationId}") { OwnerConversation(navController) }
//        composable<entree_campsite> { backStackEntry ->
//            val campsite = backStackEntry.toRoute<entree_campsite>()
//            EntreeCampsite(navController, campsiteID = campsite.campsiteID)
//        }
        // opens the campsite found by the qr scanner
        composable("entree_campsite/{campsiteId}") { entry ->
            val campsiteId = entry.arguments?.getString("campsiteId") ?: ""

            EntreeCampsite(navController, campsiteId, lotteryRepository, currentUserId)
        }

        //composable("sample_res_page") { SampleResPage(navController) }
        composable("admin_users") { AdminUsersScreen(navController) }
        composable("admin_user/{userId}") { AdminUserProfile(navController) }
        composable("all_notifications") { AllNotifications(navController) }
        composable("all_messages") { AllMessages(navController) }
        composable("images_screen") { ImagesScreen(navController) }
        composable("admin_conversation/{conversationId}") { backStackEntry ->
            val conversationId = backStackEntry.arguments?.getString("conversationId") ?: ""
            AdminConversation(navController, conversationId)
        }
        composable("admin_reviews") { AdminReviews(navController) }

        composable<admin_campsite> { backStackEntry ->
            val campsite = backStackEntry.toRoute<admin_campsite>()
            AdminCampsite(navController, campsiteId = campsite.campsiteID)
        }

        composable("admin_campsite/{campsiteId}") { backStackEntry ->

            val campsiteId =
                backStackEntry.arguments?.getString("campsiteId") ?: ""

            AdminCampsite(
                navController = navController,
                campsiteId = campsiteId
            )
        }

        // Owner screens
        composable("owner_main") {
            OwnerMain(
                navController = navController,
                campsites = campsiteRepository.getCampsitesByOwner(currentUserId),
                onEditCampsite = {
                    navController.navigate("owner_campsite_edit/${it.id}")
                },
                onDeleteCampsite = { campsiteRepository.deleteCampsite(it) }
            )
        }
        composable("owner_campsite_new") {
            OwnerCampsiteEdit(
                navController = navController,
                isNew = true,
                ownerId = currentUserId,
            ) { campsiteRepository.addOrUpdateCampsite(it) }
        }
        composable("owner_campsite_edit/{campsiteId}") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("campsiteId")
            OwnerCampsiteEdit(
                navController = navController,
                isNew = false,
                ownerId = currentUserId,
                existing = campsiteRepository.campsites.find { it.id == id },
            ) { campsiteRepository.addOrUpdateCampsite(it) }
        }
        composable("owner_campsite_calendar/{campsiteId}") { backStackEntry ->
            OwnerCampsiteCalendar(
                navController = navController,
                campsiteId = backStackEntry.arguments?.getString("campsiteId") ?: "",
                campsiteRepository = campsiteRepository
            )
        }
        composable("owner_reservations") { OwnerReservationsScreen(navController) }
        composable("owner_reservations_active") { OwnerReservationsScreen(navController) }
        composable("owner_reservations_past") { OwnerReservationsScreen(navController) }
        composable("owner_reservations_cancelled") { OwnerReservationsScreen(navController) }
        // prepares and displays the owner's active lotteries
        composable("owner_lotteries") {
            val today = todayString()

            val cards = lotteryRepository.lotteries
                .filter {
                    it.ownerId == currentUserId && it.isActive(today)
                }
                .map { lottery ->
                    val ids = (lottery.campsiteIds + lottery.campsiteId)
                        .filter { it.isNotBlank() }
                        .distinct()

                    lottery.toCardUi(
                        campsiteNames = ids.mapNotNull { id ->
                            campsiteRepository.campsites.find { it.id == id }?.name
                        },
                        waitlistCount = lotteryRepository
                            .getWaitlistEntries(lottery.lotteryId)
                            .size,
                        today = today
                    )
                }

            val pending = lotteryRepository.lotteries
                .filter { it.ownerId == currentUserId && it.status == "Pending" }
                .map { lottery ->
                    val ids = (lottery.campsiteIds + lottery.campsiteId).filter { it.isNotBlank() }.distinct()
                    PendingLotteryUi(
                        id = lottery.lotteryId,
                        campsiteNames = ids.mapNotNull { id ->
                            campsiteRepository.campsites.find { it.id == id }?.name
                        },
                        awaiting = lottery.awaitingResponses
                    )
                }

            OwnerLotteries(
                navController = navController,
                lotteries = cards,
                isLoading = lotteryRepository.lotteriesLoading,
                loadError = lotteryRepository.lotteryError,
                pendingLotteries = pending,
                onCancelPending = { id ->
                    lotteryRequestRepository.cancelPendingLottery(id, currentUserId)
                }
            )
        }

        // opens the form and saves a new lottery
        composable("owner_lottery_new") {
            OwnerLotteryEdit(
                navController = navController,
                isNew = true,
                ownerId = currentUserId,
                ownerCampsites = campsiteRepository.getCampsitesByOwner(currentUserId),
                existingLotteries = lotteryRepository.lotteries,
                otherOwnerCampsites = campsiteRepository.campsites
                    .filter { it.ownerId.isNotBlank() && it.ownerId != currentUserId },
                ownerNames = userRepository.users.associate { it.id to it.name },
                onSaveWithRequests = { lottery, campsites, done ->
                    val myName = userRepository.users.find { it.id == currentUserId }?.name ?: "An owner"
                    // 1. save the lottery as Pending, with only the owner's own campsites
                    lotteryRepository.saveLottery(
                        lottery,
                        initialStatus = "Pending",
                        awaitingResponses = campsites.size
                    ).addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            // 2. send one request + one inbox notification per requested campsite
                            lotteryRequestRepository.sendRequests(lottery, campsites, myName) { error ->
                                done(error)
                            }
                        } else {
                            done(task.exception?.localizedMessage ?: "Could not save lottery")
                        }
                    }
                },
                onSave = { lottery, done ->
                    lotteryRepository.saveLottery(lottery)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                done(null)
                            } else {
                                done(
                                    task.exception?.localizedMessage
                                        ?: "Could not save lottery"
                                )
                            }
                        }
                }
            )
        }

        // loads the selected lottery and opens the edit form
        composable("owner_lottery_edit/{lotteryId}") { entry ->
            val lotteryId = entry.arguments?.getString("lotteryId") ?: ""
            val existing = lotteryRepository.getLottery(lotteryId)

            when {
                lotteryRepository.lotteriesLoading -> {
                    androidx.compose.material3.Text("Loading lottery...")
                }

                lotteryRepository.lotteryError != null -> {
                    androidx.compose.material3.Text(
                        lotteryRepository.lotteryError ?: "Could not load lottery"
                    )
                }

                existing == null || existing.ownerId != currentUserId -> {
                    androidx.compose.material3.Text("Lottery not found for this owner")
                }

                else -> {
                    OwnerLotteryEdit(
                        navController = navController,
                        isNew = false,
                        ownerId = currentUserId,
                        ownerCampsites = campsiteRepository
                            .getCampsitesByOwner(currentUserId),
                        existingLotteries = lotteryRepository.lotteries,
                        otherOwnerCampsites = campsiteRepository.campsites
                            .filter { it.ownerId.isNotBlank() && it.ownerId != currentUserId },
                        ownerNames = userRepository.users.associate { it.id to it.name },
                        existing = existing,
                        currentWaitlistCount = lotteryRepository
                            .getWaitlistEntries(lotteryId)
                            .size,
                        onSave = { lottery, done ->
                            lotteryRepository.saveLottery(lottery)
                                .addOnCompleteListener { task ->
                                    if (task.isSuccessful) {
                                        done(null)
                                    } else {
                                        done(
                                            task.exception?.localizedMessage
                                                ?: "Could not save lottery"
                                        )
                                    }
                                }
                        }
                    )
                }
            }
        }
        composable("owner_lotteries_past") { OwnerPastLotteries(navController) }
        // owner Send Notification form (US 02.10.01). lotteryId is optional, so
        // navigate("owner_lottery_notification") still opens it with no lottery picked
        composable(
            "owner_lottery_notification?lotteryId={lotteryId}",
            arguments = listOf(navArgument("lotteryId") {
                type = NavType.StringType
                defaultValue = ""
            })
        ) { entry ->
            val today = todayString()
            val users = Repositories.users.users
            val activeUserIds = users.map { it.id }.toSet()

            val options = lotteryRepository.lotteries
                .filter { it.ownerId == currentUserId && it.isActive(today) }
                .map { lottery ->
                    val ids = (listOf(lottery.campsiteId) + lottery.campsiteIds)
                        .filter { it.isNotBlank() }
                        .distinct()
                    val names = ids
                        .mapNotNull { id -> campsiteRepository.campsites.find { it.id == id }?.name }
                        .joinToString(", ")
                        .ifBlank { "Campsite" }

                    NotifyLotteryOption(
                        lotteryId = lottery.lotteryId,
                        campsiteId = ids.firstOrNull() ?: "",
                        campsiteName = names,
                        label = "$names (${lottery.bookingStartDate} to ${lottery.bookingEndDate})",
                        entrantIds = notifiableEntrants(
                            lotteryRepository.getWaitlistEntries(lottery.lotteryId),
                            activeUserIds
                        )
                    )
                }

            OwnerLotteryNotification(
                navController = navController,
                ownerId = currentUserId,
                lotteries = options,
                entrantNames = users.associate { it.id to it.name },
                initialLotteryId = entry.arguments?.getString("lotteryId") ?: ""
            )
        }
        composable("owner_messages") { OwnerMessages(navController) }
        composable("owner_conversation/{conversationId}") { OwnerConversation(navController) }
        composable("owner_notifications") { OwnerNotifications(navController) }
        composable("owner_lottery_request_notifications") {
            OwnerLotteryRequestNotifications(
                navController = navController,
                ownerId = currentUserId,
                ownerName = userRepository.users.find { it.id == currentUserId }?.name ?: "An owner",
                lotteryRepository = lotteryRepository,
                lotteryRequestRepository = lotteryRequestRepository
            )
        }
        composable(
            route = "owner_campsite_preview/{campsiteId}",
            arguments = listOf(
                navArgument("campsiteId") {
                    type = NavType.StringType
                }
            )
        ) { entry ->
            val campsiteId = entry.arguments?.getString("campsiteId") ?: ""

            OwnerCampsitePreview(navController, campsiteId, lotteryRepository, currentUserId)
        }

        composable<owner_campsite> { backStackEntry ->
            val campsite = backStackEntry.toRoute<owner_campsite>()

            OwnerCampsite(navController, campsiteID = campsite.campsiteID)
        }

        composable("owner_lottery_waitlist/{lotteryId}") { backStackEntry ->
            val lotteryId = backStackEntry.arguments?.getString("lotteryId") ?: ""
            OwnerLotteryWaitlist(
                navController = navController,
                lotteryId = lotteryId,
                ownerId = currentUserId,
                lotteryRepository = lotteryRepository,
                userRepository = userRepository,
                campsiteRepository = campsiteRepository
            )
        }
    }
}