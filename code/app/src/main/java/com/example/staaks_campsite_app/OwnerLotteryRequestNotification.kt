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
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.data.LotteryRequestRepository
import com.example.staaks_campsite_app.data.Repositories
import com.example.staaks_campsite_app.data.RequestNotificationType
import com.example.staaks_campsite_app.data.formatSentAt
import com.example.staaks_campsite_app.data.inboxNotifications
import com.example.staaks_campsite_app.data.model.Notification

// The following function is from Anthropic, Claude, "How do I handle lottery requests for campsites
// from other owners using the notification system? [attached code: Notification.kt, NotificationLog.kt
// NotificationLogic.kt, and NotificationRepository.kt](US 02.04.08)", 2026-11-29

/**
 * The owner's notifications screen.
 *
 * Shows the notifications sent to this owner, newest first, loaded live from firestore. Tapping a
 * notification marks it as read. Shows notifications for requests for other owners' campsites, as
 * well as accepted or declined requests.
 *
 * @param navController controls navigation to other screens
 * @param ownerId the id of the owner whose inbox this is
 * @param ownerName this owner's name, shown to other owners in the notifications they receive
 * @param lotteryRepository where the lotteries the requests are about are loaded
 * @param lotteryRequestRepository where requests are loaded and answered
 */
@Composable
fun OwnerLotteryRequestNotifications(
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

            if (result == null) {
                item { Text("Loading notifications...") }
            } else if (result.isFailure) {
                item {
                    Text(
                        text = "Could not load your notifications.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else if (notifications.isEmpty()) {
                item { Text("You have no notifications.") }
            }

            items(items = notifications, key = { it.notificationId }) { note ->
                val request = lotteryRequestRepository.getRequest(note.lotteryId, note.campsiteId)
                val lottery = lotteryRepository.getLottery(note.lotteryId)
                val lotteryWaiting = lottery?.status == "Pending"

                // does this notification still need an answer from the owner?
                val needsAnswer = when (note.type) {
                    RequestNotificationType.REQUEST ->
                        request?.status == "Pending" && lotteryWaiting
                    RequestNotificationType.DECLINED ->
                        request?.status == "Declined" && lotteryWaiting
                    else -> false
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!note.isRead) {
                                Repositories.notifications.markAsRead(note.notificationId)
                            }
                        }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row {
                            Text(
                                text = note.title,
                                fontSize = 18.sp,
                                fontWeight = if (note.isRead) FontWeight.Normal else FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (!note.isRead) {
                                Text(text = "New", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(note.message)
                        Text(
                            text = "Campsite: ${note.campsiteName.ifBlank { "-" }} | " +
                                    formatSentAt(note.sentAt),
                            color = Color.Gray,
                            fontSize = 12.sp
                        )

                        // the lottery a request is about
                        if (lottery != null &&
                            (note.type == RequestNotificationType.REQUEST ||
                                    note.type == RequestNotificationType.DECLINED)
                        ) {
                            Text("Registration: ${lottery.registrationStartDate} to ${lottery.registrationEndDate}")
                            Text("Booking: ${lottery.bookingStartDate} to ${lottery.bookingEndDate}")
                        }

                        // ---------- actions ----------
                        if (note.type == RequestNotificationType.REQUEST) {
                            if (needsAnswer && request != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Button(
                                        enabled = !busy,
                                        onClick = {
                                            busy = true
                                            message = null
                                            lotteryRequestRepository.respond(
                                                request, true, ownerId, ownerName, note.campsiteName
                                            ) { ok, text -> report(ok, text) }
                                        }
                                    ) { Text("Accept") }
                                    OutlinedButton(
                                        enabled = !busy,
                                        onClick = {
                                            busy = true
                                            message = null
                                            lotteryRequestRepository.respond(
                                                request, false, ownerId, ownerName, note.campsiteName
                                            ) { ok, text -> report(ok, text) }
                                        }
                                    ) { Text("Deny") }
                                }
                            } else {
                                Text(
                                    text = when (request?.status) {
                                        "Accepted" -> "You accepted this request."
                                        "Declined" -> "You declined this request."
                                        else -> "This request is no longer available."
                                    },
                                    color = Color.Gray,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }

                        if (note.type == RequestNotificationType.DECLINED) {
                            if (needsAnswer && request != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Button(
                                        enabled = !busy,
                                        onClick = {
                                            busy = true
                                            message = null
                                            lotteryRequestRepository.decide(
                                                request, true, ownerId
                                            ) { ok, text -> report(ok, text) }
                                        }
                                    ) { Text("Create without it") }
                                    OutlinedButton(
                                        enabled = !busy,
                                        onClick = {
                                            busy = true
                                            message = null
                                            lotteryRequestRepository.decide(
                                                request, false, ownerId
                                            ) { ok, text -> report(ok, text) }
                                        }
                                    ) { Text("Cancel lottery") }
                                }
                            } else {
                                Text(
                                    text = when {
                                        request?.status == "Dropped" && lottery?.status == "Closed" ->
                                            "You cancelled this lottery."
                                        request?.status == "Dropped" ->
                                            "You chose to create the lottery without this campsite."
                                        else -> "This request is no longer available."
                                    },
                                    color = Color.Gray,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }

                        // finished notifications can be removed from the inbox
                        if (!needsAnswer) {
                            TextButton(onClick = {
                                Repositories.notifications.clearAll(listOf(note.notificationId))
                            }) { Text("Clear") }
                        }
                    }
                }
            }
        }
    }
}
