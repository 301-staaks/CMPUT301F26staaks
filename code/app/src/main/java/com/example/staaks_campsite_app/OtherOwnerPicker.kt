package com.example.staaks_campsite_app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.staaks_campsite_app.data.model.Campsite
import com.example.staaks_campsite_app.data.model.Lottery

const val ERR_REQUESTED = "requested"

/**
 * The "Campsites from Other Owners" card on the Create Lottery form (US 02.04.08).
 *
 * @param canRequest true when creating a lottery (requests can only be made then); false on the
 * edit form, where the card only lists campsites that already joined
 * @param includedCampsites other owners' campsites that already joined this lottery
 * @param requestedCampsites the campsites ticked in the picker, requested when the lottery is created
 * @param error an error message for this card, or null
 * @param onChooseClick called when the owner wants to open the picker
 */
@Composable
fun OtherOwnersCard(
    canRequest: Boolean,
    includedCampsites: List<Campsite>,
    requestedCampsites: List<Campsite>,
    error: String?,
    onChooseClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Campsites from Other Owners", fontSize = 20.sp)
            if (canRequest) {
                Text(
                    "If you want to request campsites from other owners, the lottery will be marked "
                    + "as pending until all owners have either accepted or declined the request."
                )
            }
            if (includedCampsites.isNotEmpty()) {
                Text("Already included: ${includedCampsites.joinToString(", ") { it.name }}")
            }
            if (requestedCampsites.isNotEmpty()) {
                Text("Requests to send: ${requestedCampsites.joinToString(", ") { it.name }}")
            }
            if (canRequest) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onChooseClick, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (requestedCampsites.isEmpty()) "Request campsites from other owners"
                        else "Change requested campsites (${requestedCampsites.size})"
                    )
                }
            }
            if (error != null) {
                Text(text = error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        }
    }
}

/**
 * A full screen list of every campsite that belongs to another owner (US 02.04.08). The owner
 * ticks the ones they want to request. No request notification is sent until the lottery is created.
 *
 * @param campsites the campsites of all other owners
 * @param ownerNames owner id to owner name
 * @param selectedIds the campsites ticked so far
 * @param onToggle called when a campsite is ticked or unticked
 * @param onDone called when the owner is finished (the ticks are kept)
 */
@Composable
fun OtherOwnersCampsitesDialog(
    campsites: List<Campsite>,
    ownerNames: Map<String, String>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    onDone: () -> Unit
) {
    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Campsites from Other Owners", fontSize = 20.sp)
                Text("Tick the campsites you want to ask to join your lottery.")
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (campsites.isEmpty()) {
                        Text("There are no campsites from other owners yet.")
                    }
                    campsites.forEach { campsite ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(campsite.id) }
                        ) {
                            Checkbox(
                                checked = campsite.id in selectedIds,
                                onCheckedChange = { onToggle(campsite.id) }
                            )
                            Column {
                                Text(campsite.name)
                                Text(
                                    text = "${campsite.location} - Owner: " +
                                            (ownerNames[campsite.ownerId] ?: "Unknown owner"),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        }
    }
}

/**
 * checks that the requested campsites are free for the lottery's booking dates
 *
 * a campsite is not free if it is already in another lottery (also one that is still waiting for
 * answers) whose booking period overlaps. Use it like
 * `validateLottery(...) + requestedClashErrors(...)`.
 *
 * @return a map with an [ERR_REQUESTED] message, or an empty map if there is no clash
 */
fun requestedClashErrors(
    requestedIds: Set<String>,
    otherOwnerCampsites: List<Campsite>,
    existingLotteries: List<Lottery>,
    bookStart: String,
    bookEnd: String
): Map<String, String> {
    if (requestedIds.isEmpty() || bookStart.isBlank() || bookEnd.isBlank() || bookStart >= bookEnd) {
        return emptyMap()
    }

    val clashing = otherOwnerCampsites
        .filter { it.id in requestedIds }
        .filter { campsite ->
            existingLotteries.any { lottery ->
                lottery.status != "Closed" &&
                        lottery.includesCampsite(campsite.id) &&
                        lottery.bookingOverlaps(bookStart, bookEnd)
            }
        }
        .map { it.name }

    if (clashing.isEmpty()) {
        return emptyMap()
    }
    return mapOf(
        ERR_REQUESTED to clashing.joinToString(", ") +
                " already ${if (clashing.size == 1) "has" else "have"} a lottery with an " +
                "overlapping booking period, so ${if (clashing.size == 1) "it" else "they"} " +
                "can't be requested."
    )
}