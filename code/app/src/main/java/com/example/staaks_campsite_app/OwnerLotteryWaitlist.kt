package com.example.staaks_campsite_app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Textsms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.data.UserRepository
import com.example.staaks_campsite_app.data.model.WaitlistEntry
import com.example.staaks_campsite_app.session.SessionManager

private val waitlistTabs = listOf(
    Tab("owner_main", "Main", Icons.Default.Home),
    Tab("owner_reservations_active", "Reservations", Icons.Default.CalendarMonth),
    Tab("owner_notifications", "Notifications", Icons.Default.Notifications),
    Tab("owner_messages", "Messages", Icons.Default.Textsms),
    Tab("owner_lotteries", "Lotteries", Icons.Default.ConfirmationNumber)
)

/**
 * The owner's view of who is on one lottery's waitlist (US 02.09).
 *
 * - lists the entrants in the order they joined, each with their name and join date
 * - shows the waitlist count against the capacity if one is set, e.g. "Waitlist: 15/30"
 * - shows "No entrants on the waitlist" when it is empty
 *
 * @param navController controls navigation to other screens
 * @param lotteryId the id of the lottery whose waitlist is shown
 * @param ownerId the id of the owner looking at the screen
 * @param lotteryRepository where the lottery and its waitlist entries are loaded
 * @param userRepository where entrant names are looked up
 * @param campsiteRepository where the campsite names are looked up
 */
@Composable
fun OwnerLotteryWaitlist(
    navController: NavController,
    lotteryId: String,
    ownerId: String,
    lotteryRepository: LotteryRepository,
    userRepository: UserRepository,
    campsiteRepository: CampsiteRepository
) {
    val session by SessionManager.state.collectAsState()
    val lottery = lotteryRepository.getLottery(lotteryId)

    val blockedMessage: String? = when {
        lottery == null -> "This lottery could not be found."
        lottery.ownerId != ownerId -> "Only the owner of this lottery can view its waitlist."
        else -> null
    }

    Scaffold(
        topBar = {
            UiTopRow(
                navController = navController,
                title = "Waitlist",
                homeRoute = "owner_main",
                isAdmin = session?.isAdmin == true
            )
        },
        bottomBar = { UiBottomRow(navController = navController, tabs = waitlistTabs) }
    ) { innerPadding ->
        if (blockedMessage != null || lottery == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = blockedMessage ?: "This lottery could not be found.",
                    color = MaterialTheme.colorScheme.error
                )
                Button(onClick = { navController.popBackStack() }) { Text("Back") }
            }
        } else {
            // get the waitlist entries for this lottery, sorted by join date
            val entries = lotteryRepository.getWaitlistEntries(lotteryId)
                .sortedWith(compareBy({ it.selectedAt }, { it.joinedDate }))

            val ids = if (lottery.campsiteIds.isNotEmpty()) lottery.campsiteIds
            else listOf(lottery.campsiteId)
            val campsiteNames = ids
                .mapNotNull { id -> campsiteRepository.campsites.find { it.id == id }?.name }
                .joinToString(", ")

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text(text = campsiteNames, fontSize = 20.sp)
                        Text(lottery.waitlistLabel(entries.size))
                    }
                }

                if (entries.isEmpty()) {
                    item {
                        Text(
                            text = "No entrants on the waitlist",
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                } else {
                    itemsIndexed(items = entries, key = { _, entry -> entry.entryId }) { index, entry ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${index + 1}. ${entrantName(userRepository, entry)}",
                                    fontSize = 18.sp
                                )
                                Text("Joined: ${entry.joinedDate}")
                            }
                        }
                    }
                }
            }
        }
    }
}


/**
 * gets the name of the entrant by looking up their id in the user repository
 *
 * @param userRepository where the usernames are looked up
 * @param entry the waitlist entry to get the name of
 */
private fun entrantName(userRepository: UserRepository, entry: WaitlistEntry): String {
    val user = userRepository.users.find { it.id == entry.entrantId }
    val name = user?.name ?: ""
    return if (name.isBlank()) "Unknown entrant" else name
}