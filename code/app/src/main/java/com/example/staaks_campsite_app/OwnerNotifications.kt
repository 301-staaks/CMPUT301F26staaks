package com.example.staaks_campsite_app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Textsms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.staaks_campsite_app.session.SessionManager
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.example.staaks_campsite_app.data.Repositories
import com.example.staaks_campsite_app.data.formatSentAt
import com.example.staaks_campsite_app.data.getDeviceId
import com.example.staaks_campsite_app.data.groupIntoSends
import com.example.staaks_campsite_app.data.logName
import com.example.staaks_campsite_app.data.recipientSummary
import com.example.staaks_campsite_app.data.model.Notification
import com.example.staaks_campsite_app.data.inboxNotifications
import com.example.staaks_campsite_app.data.RequestNotificationType
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.data.LotteryRequestRepository


/**
 * The owner's notifications screen.
 *
 * Has the Send Notification button (US 02.10.01) and the list of notifications this
 * owner sent, newest first (US 02.10.02). Tapping one shows the full message and
 * every recipient.
 *
 * Also now navigates to and from sent and received notifications, received notifications is a result
 * of US US 02.04.08
 *
 * @param navController controls navigation to other screens.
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
    var selectedTab by remember { mutableStateOf("Sent") }
    val session by SessionManager.state.collectAsState()

    Scaffold(
        topBar = { UiTopRow(navController = navController, title = "Notifications", homeRoute = "owner_main") },
        bottomBar = { UiBottomRow(navController = navController, tabs = ownerTabs) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            /*
            -------------------------------------------------------------------------------------------------------------------------------------
            Main Content of Page
            -------------------------------------------------------------------------------------------------------------------------------------
             */
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedTab == "Sent") {
                    Button(
                        onClick = { selectedTab = "Sent" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sent")
                    }
                } else {
                    OutlinedButton(
                        onClick = { selectedTab = "Sent" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sent")
                    }
                }

                if (selectedTab == "Received") {
                    Button(
                        onClick = { selectedTab = "Received" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Received")
                    }
                } else {
                    OutlinedButton(
                        onClick = { selectedTab = "Received" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Received")
                    }
                }
            }

            when (selectedTab) {
                "Sent" -> SentNotifications(navController)
                "Received" -> ReceivedNotifications(ownerId, ownerName, lotteryRepository, lotteryRequestRepository)
            }
        }
    }
}


/**
 * The owner's sent notifications screen.
 *
 * @param navController controls navigation to other screens.
 */
@Composable
private fun SentNotifications(navController: NavController) {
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


// The following function is from Anthropic, Claude, "How do I handle lottery requests for campsites
// from other owners using the notification system? [attached code: Notification.kt, NotificationLog.kt
// NotificationLogic.kt, and NotificationRepository.kt, OwnerNotifications.kt](US 02.04.08)", 2026-11-29
/**
 * The owner's received notifications screen.
 *
 * @param ownerId the id of the owner whose inbox this is
 * @param ownerName this owner's name, shown to other owners in the notifications they receive
 * @param lotteryRepository where the lotteries the requests are about are loaded
 * @param lotteryRequestRepository where requests are loaded and answered
 */
@Composable
private fun ReceivedNotifications(
    ownerId: String,
    ownerName: String,
    lotteryRepository: LotteryRepository,
    lotteryRequestRepository: LotteryRequestRepository
){
    val receivedFlow = remember(ownerId) { Repositories.notifications.observeReceived(ownerId) }
    val receivedResult by receivedFlow.collectAsState(initial = null)
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val notifications: List<Notification> = receivedResult?.getOrNull()?.let { inboxNotifications(it) } ?: emptyList()
    val result = receivedResult

    fun report(ok: Boolean, text: String) {
        busy = false
        messageIsError = !ok
        message = text
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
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