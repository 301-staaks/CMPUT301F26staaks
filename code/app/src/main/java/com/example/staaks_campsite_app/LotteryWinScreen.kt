package com.example.staaks_campsite_app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import com.example.staaks_campsite_app.data.UserRepository
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import com.example.staaks_campsite_app.data.Repositories
import com.example.staaks_campsite_app.data.ReservationRepository
import com.example.staaks_campsite_app.data.model.Reservation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.data.getDeviceId
import com.example.staaks_campsite_app.data.todayDate
import com.example.staaks_campsite_app.data.winAvailableDates
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/*
  AI assistance: Anthrobic, Claude, "show me each change (file, before and after) and wait for my
  "yes" before applying it. Built me the Lottery Win page.", 2026-11-28
 */
/**
 * Lottery Win page. Only entrants who won the lottery can see its contents.
 *
 * @param navController controls navigation to other screens.
 * @param lotteryId the lottery the entrant won.
 * @param lotteryRepository the loaded lotteries.
 * @param campsiteRepository the loaded campsites.
 */
@Composable
fun LotteryWinScreen(
    navController: NavController,
    lotteryId: String,
    lotteryRepository: LotteryRepository,
    campsiteRepository: CampsiteRepository
) {
    val context = LocalContext.current
    val entrantId = remember(context) { getDeviceId(context) }

    // not remembered on purpose: the repository lists fill in after loading
    val lottery = lotteryRepository.getLottery(lotteryId)

    var pickedCampsiteId by remember(lotteryId) { mutableStateOf<String?>(null) }
    var arrival by remember(lotteryId) { mutableStateOf<String?>(null) }
    var departure by remember(lotteryId) { mutableStateOf<String?>(null) }
    var dateError by remember(lotteryId) { mutableStateOf<String?>(null) }
    val reservationRepository = remember { ReservationRepository() }
    val alreadyReserved = lottery != null && reservationRepository.reservations.any {
        it.lotteryId == lottery.lotteryId &&
                it.entrantId == entrantId &&
                !it.status.equals("Cancelled", ignoreCase = true)
    }
    var agreed by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    val userRepository = remember { UserRepository() }
    var showDecline by remember { mutableStateOf(false) }
    var declineReason by remember { mutableStateOf("") }
    var declining by remember { mutableStateOf(false) }
    var declineError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = { UiTopRow(navController = navController, title = "Lottery Win", homeRoute = "entree_main") },
        bottomBar = { UiBottomRow(navController = navController, tabs = entrantTabs) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                lottery == null -> Text("Lottery not found.")
                !lottery.winnerIds.contains(entrantId) ->
                    Text("Only winners of this lottery can open this page.")
                alreadyReserved ->
                    Text("You have already reserved a campsite with this win.")
                else -> {
                    Text("You won!", style = MaterialTheme.typography.headlineMedium)
                    Text("Booking period: ${lottery.bookingStartDate} to ${lottery.bookingEndDate}")

                    val campsiteIds = (lottery.campsiteIds + lottery.campsiteId)
                        .filter { it.isNotBlank() }
                        .distinct()
                    val selectedId = pickedCampsiteId ?: campsiteIds.singleOrNull()

                    Text(
                        if (campsiteIds.size > 1) "Choose a campsite" else "Your campsite",
                        style = MaterialTheme.typography.titleMedium
                    )
                    campsiteIds.forEach { id ->
                        val name = campsiteRepository.getCampsiteById(id)?.name ?: "Loading..."
                        Button(
                            onClick = {
                                pickedCampsiteId = id
                                arrival = null
                                departure = null
                                dateError = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (id == selectedId) Color(0xFF009E60) else Color.Gray
                            )
                        ) { Text(name) }
                    }

                    val selectedCampsite = selectedId?.let { campsiteRepository.getCampsiteById(it) }
                    if (selectedCampsite != null) {
                        // campsites made in the app have no date list, so the booking
                        // period is used when the list is empty (see winAvailableDates)
                        val availableDates = winAvailableDates(
                            campsiteDates = selectedCampsite.date,
                            booked = selectedCampsite.booked,
                            bookingStart = lottery.bookingStartDate,
                            bookingEnd = lottery.bookingEndDate,
                            today = todayDate()
                        )
                        if (availableDates.isEmpty()) {
                            Text("This campsite has no available dates.")
                        } else {
                            SelectableCalendar(
                                availableDates = availableDates,
                                bookedDates = selectedCampsite.booked
                                    .filter { lottery.isDateInBookingPeriod(it) }
                                    .toSet(),
                                arrival = arrival,
                                departure = departure,
                                onDateClick = { date ->
                                    val first = arrival
                                    if (first == null || departure != null) {
                                        arrival = date
                                        departure = null
                                        dateError = null
                                    } else if (date < first) {
                                        dateError = "The departure date cannot be before the arrival date."
                                    } else if (datesBetween(first, date).any { it !in availableDates }) {
                                        dateError = "The selected dates include an unavailable date."
                                    } else {
                                        departure = date
                                        dateError = null
                                    }
                                }
                            )
                            Text("Arrival: ${arrival ?: "-"}   Departure: ${departure ?: "-"}")
                            dateError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = agreed,
                            onCheckedChange = {
                                agreed = it
                                if (it) confirmError = null
                            }
                        )
                        Text(
                            "I have read the campsite rules and policies",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showRules = true }) { Text("View Rules") }
                    }

                    confirmError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                        onClick = {
                            val start = arrival
                            val end = departure
                            when {
                                selectedCampsite == null || start == null || end == null ->
                                    confirmError = "Select a campsite, an arrival date and a departure date."
                                !agreed ->
                                    confirmError = "You must confirm you have read the campsite rules and policies."
                                else -> {
                                    saving = true
                                    confirmError = null
                                    val reservation = Reservation(
                                        campsiteId = selectedCampsite.id,
                                        entrantId = entrantId,
                                        startDate = start,
                                        endDate = end,
                                        campsiteName = selectedCampsite.name,
                                        lotteryId = lottery.lotteryId
                                    )
                                    reservationRepository.createReservation(reservation)
                                        .addOnSuccessListener {
                                            Repositories.notifications.sendReservationConfirmed(
                                                entrantId = entrantId,
                                                campsiteId = selectedCampsite.id,
                                                campsiteName = selectedCampsite.name,
                                                startDate = start,
                                                endDate = end,
                                                lotteryId = lottery.lotteryId,
                                                reservationId = reservation.reservationId
                                            )
                                            navController.popBackStack()
                                        }
                                        .addOnFailureListener {
                                            saving = false
                                            confirmError = "Could not create the reservation. Please try again."
                                        }
                                }
                            }
                        }
                    ) { Text("Confirm Reservation") }

                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            declineReason = ""
                            declineError = null
                            showDecline = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) { Text("Decline") }

                    if (showDecline) {
                        AlertDialog(
                            onDismissRequest = { if (!declining) showDecline = false },
                            title = { Text("Decline this reservation?") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Your win will be released and drawn again among the remaining entrants.")
                                    OutlinedTextField(
                                        value = declineReason,
                                        onValueChange = { declineReason = it },
                                        label = { Text("Reason (optional)") },
                                        placeholder = { Text("Changed my mind, no dates work, other") }
                                    )
                                    declineError?.let {
                                        Text(it, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    enabled = !declining,
                                    onClick = {
                                        declining = true
                                        declineError = null
                                        val noticeCampsiteId = (lottery.campsiteIds + lottery.campsiteId)
                                            .firstOrNull { it.isNotBlank() } ?: ""
                                        val noticeCampsiteName =
                                            campsiteRepository.getCampsiteById(noticeCampsiteId)?.name
                                                ?: "your campsite"
                                        lotteryRepository.declineWin(
                                            lotteryId = lottery.lotteryId,
                                            entrantId = entrantId,
                                            reason = declineReason,
                                            existingEntrantIds = userRepository.users.map { it.id }.toSet(),
                                            onReplacement = { replacement ->
                                                Repositories.notifications.sendLotteryWin(
                                                    entrantIds = listOf(replacement.entrantId),
                                                    campsiteId = noticeCampsiteId,
                                                    campsiteName = noticeCampsiteName,
                                                    lotteryId = lottery.lotteryId
                                                )
                                            }
                                        )
                                            .addOnSuccessListener {
                                                declining = false
                                                showDecline = false
                                                navController.popBackStack()
                                            }
                                            .addOnFailureListener {
                                                declining = false
                                                declineError = "Could not decline. You still have your win."
                                            }
                                    }
                                ) { Text("Decline") }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = !declining,
                                    onClick = { showDecline = false }
                                ) { Text("Cancel") }
                            }
                        )
                    }

                    if (showRules) {
                        AlertDialog(
                            onDismissRequest = { showRules = false },
                            title = { Text("${selectedCampsite?.name ?: "Campsite"} Rules") },
                            text = {
                                Text(
                                    when {
                                        selectedCampsite == null -> "Select a campsite first."
                                        selectedCampsite.rules.isBlank() -> "No rules provided."
                                        else -> selectedCampsite.rules
                                    },
                                    modifier = Modifier.verticalScroll(rememberScrollState())
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = { showRules = false }) { Text("Close") }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** every date (YYYY-MM-DD) from start to end, both included */
private fun datesBetween(start: String, end: String): List<String> {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val first = format.parse(start) ?: return emptyList()
    val last = format.parse(end) ?: return emptyList()
    val calendar = Calendar.getInstance().apply { time = first }
    val dates = mutableListOf<String>()
    while (!calendar.time.after(last)) {
        dates.add(format.format(calendar.time))
        calendar.add(Calendar.DAY_OF_MONTH, 1)
    }
    return dates
}