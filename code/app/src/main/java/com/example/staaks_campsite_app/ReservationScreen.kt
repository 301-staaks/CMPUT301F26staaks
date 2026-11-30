package com.example.staaks_campsite_app

import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.ConversationRepository
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.data.Repositories
import com.example.staaks_campsite_app.data.ReservationRepository
import com.example.staaks_campsite_app.data.UserRepository
import com.example.staaks_campsite_app.data.getDeviceId
import com.example.staaks_campsite_app.data.model.Campsite
import com.example.staaks_campsite_app.data.model.Lottery
import com.example.staaks_campsite_app.data.model.Reservation
import com.example.staaks_campsite_app.data.model.UserType
import com.example.staaks_campsite_app.data.model.WaitlistEntry
import com.example.staaks_campsite_app.session.SessionManager

const val CANCEL_DEADLINE_DAYS = 3

/** true once it is too late for an entrant to cancel a reservation starting on startDate */
fun cancelDeadlinePassed(startDate: String): Boolean {
    val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    val start = runCatching { format.parse(startDate) }.getOrNull() ?: return false
    val deadline = start.time - CANCEL_DEADLINE_DAYS * 24L * 60 * 60 * 1000
    return System.currentTimeMillis() >= deadline
}


/**
 * displays the reservation screen
 * @param userId the id of the user
 * @param userType the type of user
 * @param showScreen the type of reservation to show
 * @param onClicked the function to call when the campsite is clicked
 * @param onMessage the function to call when the message button is pressed
 * @param onReservation the function to call when the reservation button is pressed
 */
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun ReservationScreen(
    navController: NavController,
    userType: UserType = SessionManager.state.collectAsState().value?.type ?: UserType.ENTRANT
) {
    val reservationRepository = remember { ReservationRepository() }
    val campsites = remember { CampsiteRepository().campsites }
    val lotteryRepository = remember { LotteryRepository() }
    val userRepository = remember { UserRepository() }
    var showScreen by remember { mutableStateOf(if (userType == UserType.ENTRANT) "lotteries" else "active") }

    val context = LocalContext.current
    val session by SessionManager.state.collectAsState()
    val userId = session?.userId ?: getDeviceId(context)

    val onClicked: (reservation: Reservation) -> Unit = {
        if (userType == UserType.OWNER) {
            navController.navigate("owner_campsite_preview/${it.campsiteId}")
        } else {
            navController.navigate("entrant_campsite/${it.campsiteId}")
        }
    }

    val onMessage: (reservation: Reservation) -> Unit = { reservation ->
        if (userType == UserType.OWNER) {
            ConversationRepository().createConversation(
                userId,
                reservation.entrantId,
                campsiteId = reservation.campsiteId
            ) { id ->
                navController.navigate("owner_conversation/$id")
            }
        }
        else if (userType == UserType.ENTRANT) {
            val campsite = campsites.find { it.id == reservation.campsiteId }
            val ownerId = campsite?.ownerId ?: ""
            ConversationRepository().createConversation(userId, ownerId, campsiteId = reservation.campsiteId) { id ->
                navController.navigate("owner_conversation/$id")
            }

        }
    }

    var pendingReservation by remember { mutableStateOf<Reservation?>(null) }
    var reason by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val onReservation: (reservation: Reservation) -> Unit = { reservation ->
        reason = ""
        errorMessage = null
        pendingReservation = reservation
    }

    pendingReservation?.let { res ->
        val isOwner = userType == UserType.OWNER
        AlertDialog(
            onDismissRequest = { pendingReservation = null },
            title = { Text(if (isOwner) "Reject reservation?" else "Cancel reservation?") },
            text = {
                Column {
                    Text("${res.campsiteName}: ${res.startDate} to ${res.endDate}")
                    if (isOwner) {
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Reason (optional)") }
                        )
                    }
                    errorMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    reservationRepository.cancelReservation(res)
                        .addOnSuccessListener {
                            if (isOwner) {
                                Repositories.notifications.sendReservationRejected(
                                    entrantId = res.entrantId,
                                    campsiteId = res.campsiteId,
                                    campsiteName = res.campsiteName,
                                    startDate = res.startDate,
                                    endDate = res.endDate,
                                    reason = reason,
                                    lotteryId = res.lotteryId,
                                    reservationId = res.reservationId
                                )

                                val lottery = lotteryRepository.getLottery(res.lotteryId)
                                if (lottery != null && lottery.isActive(todayString())) {
                                    lotteryRepository.declineWin(
                                        lotteryId = lottery.lotteryId,
                                        entrantId = res.entrantId,
                                        reason = reason,
                                        existingEntrantIds = userRepository.users.map { it.id }.toSet(),
                                        onReplacement = { replacement ->
                                            Repositories.notifications.sendLotteryWin(
                                                entrantIds = listOf(replacement.entrantId),
                                                campsiteId = res.campsiteId,
                                                campsiteName = res.campsiteName,
                                                lotteryId = lottery.lotteryId
                                            )
                                        },
                                        newStatus = "Rejected"
                                    )
                                }
                            }
                            pendingReservation = null
                        }
                        .addOnFailureListener {
                            errorMessage = "Could not complete this. The reservation was kept."
                        }
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { pendingReservation = null }) { Text("Keep") }
            }
        )
    }
    // check if the reservations are past
    reservationRepository.checkReservationPast()

    Column(modifier = Modifier.fillMaxWidth()) {

        // switch between active, past, and cancelled reservations
        if (userType == UserType.OWNER) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    modifier = Modifier.width(120.dp),
                    onClick = { showScreen = "active" },
                    colors = ButtonDefaults.buttonColors(containerColor = if (showScreen == "active") {Color(0xFF009E60)} else {Color.Gray})
                ) {
                    Text("Active")
                }
                Button(
                    modifier = Modifier.width(120.dp),
                    onClick = { showScreen = "past" },
                    colors = ButtonDefaults.buttonColors(containerColor = if (showScreen == "past") {Color(0xFF009E60)} else {Color.Gray})
                ) {
                    Text("Past")
                }
                Button(
                    modifier = Modifier.width(120.dp),
                    onClick = { showScreen = "cancelled" },
                    colors = ButtonDefaults.buttonColors(containerColor = if (showScreen == "cancelled") {Color(0xFF009E60)} else {Color.Gray})
                ) {
                    Text("Cancelled")
                }
            }
        } else if (userType == UserType.ENTRANT) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    modifier = Modifier.width(110.dp),
                    onClick = { showScreen = "lotteries" },
                    colors = ButtonDefaults.buttonColors(containerColor = if (showScreen == "lotteries") Color(0xFF009E60) else Color.Gray)
                ) {
                    Text("Lotteries")
                }
                Button(
                    modifier = Modifier.width(110.dp),
                    onClick = { showScreen = "active" },
                    colors = ButtonDefaults.buttonColors(containerColor = if (showScreen == "active") Color(0xFF009E60) else Color.Gray)
                ) {
                    Text("Active")
                }
                Button(
                    modifier = Modifier.width(110.dp),
                    onClick = { showScreen = "past" },
                    colors = ButtonDefaults.buttonColors(containerColor = if (showScreen == "past") Color(0xFF009E60) else Color.Gray)
                ) {
                    Text("Past")
                }
            }
        }

        val filteredReservations = run {
            val today = java.time.LocalDate.now().toString()
            val list = mutableListOf<Reservation>()
            if (userType == UserType.OWNER) {
                val ownerCampsiteIds = campsites.filter { it.ownerId == userId }.map { it.id }
                for (res in reservationRepository.reservations) {
                    if (res.campsiteId in ownerCampsiteIds) {
                        when (showScreen) {
                            "active" -> if (res.status == "Active" && !res.isPast(today)) list.add(res)
                            "past" -> if (res.status != "Cancelled" && res.isPast(today)) list.add(res)
                            "cancelled" -> if (res.status == "Cancelled") list.add(res)
                        }
                    }
                }
            } else if (userType == UserType.ENTRANT) {
                for (res in reservationRepository.reservations) {
                    if (res.entrantId == userId) {
                        when (showScreen) {
                            "active" -> if (res.status == "Active" && !res.isPast(today)) list.add(res)
                            "past" -> if (res.status == "Cancelled" || res.isPast(today)) list.add(res)
                        }
                    }
                }
            }
            when (showScreen) {
                "past" -> list.sortedByDescending { it.endDate }
                "cancelled" -> list.sortedByDescending { it.cancelledAt }
                else -> list
            }
        }

        val joinedLotteries = lotteryRepository.lotteries.filter { lottery ->
            lotteryRepository.hasEntrantAlreadyJoined(lottery.lotteryId, userId)
        }

        val imageFor: (Reservation) -> String = { reservation ->
            campsites.find { it.id == reservation.campsiteId }?.images?.firstOrNull() ?: ""
        }

        when (showScreen) {
            "active" -> activeReservationScreen(userType, filteredReservations, imageFor, onClicked, onMessage, onReservation)

            "past" -> pastReservationScreen(
                userType = userType,
                reservations = filteredReservations,
                imageFor = imageFor,
                onClicked = onClicked,
                onMessage = onMessage,
                onReservation = onReservation,
                reviewActionFor = { reservation ->
                    if (campsites.any { it.id == reservation.campsiteId }) {
                        {
                            val campsiteId = Uri.encode(reservation.campsiteId)
                            navController.navigate("entree_review_new/$campsiteId")
                        }
                    } else {
                        null
                    }
                }
            )

            "cancelled" -> cancelledReservationScreen(userType, filteredReservations, imageFor, onClicked, onMessage, onReservation)
            "lotteries" -> lotteryScreen(
                userType = userType,
                lotteries = joinedLotteries,
                campsites = campsites,
                entrantId = userId,
                lotteryRepository = lotteryRepository,
                onClicked = { lottery ->
                    if (lottery.winnerIds.contains(userId)) {
                        navController.navigate("lottery_win/${lottery.lotteryId}")
                    }
                }
            )
        }
    }
}

@Composable
fun activeReservationScreen(
    userType: UserType,
    reservations: List<Reservation>,
    imageFor: (Reservation) -> String = { "" },
    onClicked: (reservation: Reservation) -> Unit = {},
    onMessage: (reservation: Reservation) -> Unit = {},
    onReservation: (reservation: Reservation) -> Unit = {}
) {
    Column() {
        Row(){
            //TODO("add a calendar view")
        }

        if (reservations.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No active reservations")
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(
                items = reservations,
                key = { reservation -> reservation.reservationId }
            ) { reservation ->
                reservationCard(
                    userType = userType,
                    reservation = reservation,
                    isActive = true,
                    imageId = imageFor(reservation),
                    onMessage = { onMessage(reservation) },
                    onReservation = { onReservation(reservation) },
                    onClicked = { onClicked(reservation) }
                )
            }
        }
    }
}

@Composable
fun pastReservationScreen(
    userType: UserType,
    reservations: List<Reservation>,
    imageFor: (Reservation) -> String = { "" },
    onClicked: (reservation: Reservation) -> Unit = {},
    onMessage: (reservation: Reservation) -> Unit = {},
    onReservation: (reservation: Reservation) -> Unit = {},
    reviewActionFor: (Reservation) -> (() -> Unit)? = { null }
) {
    if (reservations.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No past reservations")
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(
            items = reservations,
            key = { reservation -> reservation.reservationId }
        ) { reservation ->
            reservationCard(
                userType = userType,
                reservation = reservation,
                isActive = false,
                imageId = imageFor(reservation),
                onMessage = { onMessage(reservation) },
                onReservation = { onReservation(reservation) },
                onClicked = { onClicked(reservation) },
                onWriteReview = reviewActionFor(reservation)
            )
        }
    }
}

@Composable
fun cancelledReservationScreen(
    userType: UserType,
    reservations: List<Reservation>,
    imageFor: (Reservation) -> String = { "" },
    onClicked: (reservation: Reservation) -> Unit = {},
    onMessage: (reservation: Reservation) -> Unit = {},
    onReservation: (reservation: Reservation) -> Unit = {}
) {
    if (reservations.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No cancelled reservations.")
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(
            items = reservations,
            key = { reservation -> reservation.reservationId }
        ) { reservation ->
            reservationCard(
                userType = userType,
                reservation = reservation,
                isActive = false,
                imageId = imageFor(reservation),
                onMessage = { onMessage(reservation) },
                onReservation = { onReservation(reservation) },
                onClicked = { onClicked(reservation) }
            )
        }
    }
}

@Composable
fun reservationCard(
    userType: UserType,
    reservation: Reservation,
    isActive: Boolean,
    imageId: String = "",
    onMessage: () -> Unit = {},
    onReservation: () -> Unit = {},
    onClicked: () -> Unit = {},
    onWriteReview: (() -> Unit)? = null
) {
    val isActiveStatus = reservation.status.equals("Active", ignoreCase = true)
    val badgeContainerColor = if (isActiveStatus) Color(0xFFD8F3DC) else Color(0xFFE0E0E0)
    val badgeTextColor = if (isActiveStatus) Color(0xFF1B5E20) else Color(0xFF424242)

    val isCancelled = reservation.status.equals("Cancelled", ignoreCase = true)
    val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        .format(java.util.Date())
    val isCompleted = !isCancelled && reservation.isPast(today)

    val statusLabel = when {
        isCancelled -> "Cancelled"
        isCompleted -> "Completed"
        userType == UserType.ENTRANT -> "Confirmed"
        else -> reservation.status
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        onClick = onClicked,
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(105.dp)
                    .height(130.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                StoredImage(
                    imageId = imageId,
                    contentDescription = reservation.campsiteName,
                    modifier = Modifier.matchParentSize(),
                    placeholder = {
                        Icon(
                            imageVector = Icons.Default.ImageNotSupported,
                            contentDescription = "Image not found",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = reservation.campsiteName.ifBlank { "Campsite" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Box(
                        modifier = Modifier
                            .background(badgeContainerColor, shape = RoundedCornerShape(50.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor
                        )
                    }
                }

                val location = reservation.getCampsiteLocation()
                Text(
                    text = "📍 $location",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )


                if (userType == UserType.OWNER) {
                    val entrantName = reservation.getEntrantName().ifBlank { "Deleted user" }
                    Text(
                        text = "Entrant: $entrantName",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                } else if (userType == UserType.ENTRANT) {
                    val ownerName = reservation.getOwnerName()
                    Text(
                        text = "Owner: $ownerName",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "📅 ${reservation.startDate}  →  ${reservation.endDate}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (reservation.status.equals("Cancelled", ignoreCase = true) && reservation.cancelledAt > 0L) {
                    Text(
                        text = "Cancelled on ${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(reservation.cancelledAt))}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                if (userType == UserType.ENTRANT && isCompleted && onWriteReview != null) {
                    Button(onClick = onWriteReview) {
                        Text("Write Review")
                    }
                }
                if (isActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = onMessage,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f).height(32.dp)
                        ) {
                            Text("Message", fontSize = 11.sp, maxLines = 1)
                        }

                        Button(
                            onClick = onReservation,
                            enabled = reservation.isActive() &&
                                !(userType == UserType.ENTRANT && cancelDeadlinePassed(reservation.startDate)),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f).height(32.dp)
                        ) {
                            val actionText = if (userType == UserType.OWNER) "Reject" else "Cancel"
                            Text(actionText, fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    if (userType == UserType.ENTRANT && cancelDeadlinePassed(reservation.startDate)) {
                        Text(
                            text = "Cancellation deadline has passed",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun lotteryScreen(
    userType: UserType,
    lotteries: List<Lottery>,
    campsites: List<Campsite> = emptyList(),
    entrantId: String = "",
    lotteryRepository: LotteryRepository? = null,
    onClicked: (lottery: Lottery) -> Unit = {}
) {
    if (lotteries.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No joined lotteries.")
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(
            items = lotteries,
            key = { lottery -> lottery.lotteryId }
        ) { lottery ->
            val entry = lotteryRepository?.waitlistEntries?.find {
                it.lotteryId == lottery.lotteryId && it.entrantId == entrantId
            }

            lotteryScreenCard(
                lottery = lottery,
                campsites = campsites,
                entry = entry,
                onLeaveWaitlist = {
                    if (entrantId.isNotBlank() && lotteryRepository != null) {
                        lotteryRepository.removeEntrantFromWaitlist(lottery.lotteryId, entrantId)
                    }
                },
                onClicked = { onClicked(lottery) }
            )
        }
    }
}

@Composable
fun lotteryScreenCard(
    lottery: Lottery,
    campsites: List<Campsite> = emptyList(),
    entry: WaitlistEntry? = null,
    onLeaveWaitlist: () -> Unit = {},
    onClicked: () -> Unit = {}
) {
    val campsiteIds = (lottery.campsiteIds + lottery.campsiteId).filter { it.isNotBlank() }.distinct()
    val campsiteNames = campsiteIds.mapNotNull { id -> campsites.find { it.id == id }?.name }.ifEmpty {
        listOf("Campsite Lottery")
    }
    val namesText = if (campsiteIds.size > 1) "Multiple Campsites" else campsiteNames.joinToString(", ")

    val isWinner = lottery.winnerIds.contains(entry?.entrantId) ||
            entry?.status.equals("Selected", ignoreCase = true) ||
            entry?.status.equals("Accepted", ignoreCase = true)
    val isDrawn = lottery.drawCompleted || lottery.status.equals("Drawn", ignoreCase = true)

    val (badgeText, badgeBgColor, badgeTextColor) = when {
        entry?.status.equals("Declined", ignoreCase = true) ->
            Triple("Declined", Color(0xFFE0E0E0), Color(0xFF424242))
        entry?.status.equals("Rejected", ignoreCase = true) ->
            Triple("Rejected", Color(0xFFFFCDD2), Color(0xFFB71C1C))
        isWinner -> Triple("Selected 🎉", Color(0xFFD8F3DC), Color(0xFF1B5E20))
        isDrawn -> Triple("Not Selected", Color(0xFFFFCDD2), Color(0xFFB71C1C))
        lottery.status.equals("Open", ignoreCase = true) -> Triple("Joined", Color(0xFFE3F2FD), Color(0xFF0D47A1))
        else -> Triple(lottery.status, Color(0xFFE0E0E0), Color(0xFF424242))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        onClick = onClicked,
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = namesText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Box(
                    modifier = Modifier
                        .background(badgeBgColor, shape = RoundedCornerShape(50.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor
                    )
                }
            }

            Text(
                text = "📅 Registration: ${lottery.registrationStartDate} → ${lottery.registrationEndDate}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "🏕️ Booking: ${lottery.bookingStartDate} → ${lottery.bookingEndDate}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "👥 ${lottery.waitlistLabel(lottery.waitlistCount)} | 🏆 ${lottery.numberOfWinners} winner(s)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (lottery.status.equals("Open", ignoreCase = true) && !isDrawn) {
                    Button(
                        onClick = onLeaveWaitlist,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Leave Waitlist", fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}