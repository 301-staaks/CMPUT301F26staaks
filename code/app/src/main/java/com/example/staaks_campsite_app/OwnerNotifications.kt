package com.example.staaks_campsite_app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.staaks_campsite_app.session.SessionManager
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.staaks_campsite_app.data.Repositories
import com.example.staaks_campsite_app.data.formatSentAt
import com.example.staaks_campsite_app.data.getDeviceId
import com.example.staaks_campsite_app.data.groupIntoSends
import com.example.staaks_campsite_app.data.logName
import com.example.staaks_campsite_app.data.recipientSummary

// The following function is from Anthropic, Claude, "How do I handle lottery requests for campsites
// from other owners using the notification system? [attached code: Notification.kt, NotificationLog.kt
// NotificationLogic.kt, and NotificationRepository.kt](US 02.04.08)", 2026-11-29

/**
 * The owner's notifications screen.
 *
 * Has the Send Notification button (US 02.10.01) and the list of notifications this
 * owner sent, newest first (US 02.10.02). Tapping one shows the full message and
 * every recipient.
 *
 * @param navController controls navigation to other screens
 * @param ownerId the id of the owner whose inbox this is
 * @param ownerName this owner's name, shown to other owners in the notifications they receive
 * @param lotteryRepository where the lotteries the requests are about are loaded
 * @param lotteryRequestRepository where requests are loaded and answered
 */
@Composable
fun OwnerNotifications(
    navController: NavController,
    ownerId: String,
    ownerName: String,
    lotteryRepository: LotteryRepository,
    lotteryRequestRepository: LotteryRequestRepository
) {
    val received by remember(ownerId) {
        Repositories.notifications.observeReceived(ownerId)
    }.collectAsState(initial = null)

    // the result of the last answer, and whether an answer is being saved right now
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun report(ok: Boolean, text: String) {
        busy = false
        messageIsError = !ok
        message = text
    }

    Scaffold(
        topBar = {
            UiTopRow(
                navController = navController,
                title = "Notifications",
                homeRoute = "owner_main"
            )
        },
        bottomBar = { UiBottomRow(navController = navController, tabs = ownerTabs) }
    ) { innerPadding ->
        val result = received
        val notifications: List<Notification> = result?.getOrNull()?.let { inboxNotifications(it) }
            ?: emptyList()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            message?.let { text ->
                item {
                    Text(
                        text = text,
                        color = if (messageIsError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }
            }

            val context = LocalContext.current
            val ownerId = remember(context) { getDeviceId(context) }
            val sentFlow = remember(ownerId) { Repositories.notifications.observeSent(ownerId) }
            val sentResult by sentFlow.collectAsState(initial = null)
            val sends = groupIntoSends(sentResult?.getOrNull() ?: emptyList())
            val namesById = Repositories.users.users.associate { it.id to it.name }
            var expanded by remember { mutableStateOf("") }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // opens the owner's Send Notification form (US 02.10.01)
                item {
                    Button(
                        onClick = { navController.navigate("owner_lottery_notification") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                    ) {
                        Text("Send Notification", fontSize = 20.sp)
                    }
                }

                item {
                    when {
                        sentResult == null -> Text("Loading sent notifications...")
                        sentResult?.isFailure == true -> Text("Could not load sent notifications.", color = Color.Red)
                        sends.isEmpty() -> Text("No notifications sent")
                    }
                }

                items(sends, key = { it.batchId }) { send ->
                    val names = send.recipientIds.map { logName(it, namesById) }
                    val open = expanded == send.batchId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = if (open) "" else send.batchId }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(send.campsiteName.ifBlank { "Campsite" }, fontSize = 18.sp)
                            Text("To: " + if (open) names.joinToString(", ") else recipientSummary(names))
                            Text(if (open) send.message else send.message.take(60) + if (send.message.length > 60) "..." else "")
                            Text(formatSentAt(send.sentAt), color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}
