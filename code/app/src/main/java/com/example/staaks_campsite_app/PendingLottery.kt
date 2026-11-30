package com.example.staaks_campsite_app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * a lottery that is waiting for other owners to answer, for lotteries involving campsites owned by
 * other owners (US 02.04.08)
 *
 * @property id the lottery's id
 * @property campsiteNames the campsites already in it (the owner's own)
 * @property awaiting how many requests have not been resolved yet
 */
data class PendingLotteryUi(
    val id: String,
    val campsiteNames: List<String>,
    val awaiting: Int
)

/**
 * The "Waiting for other owners" part of the Lotteries screen. Shows nothing if there are no
 * pending lotteries. Entrants can't see these lotteries until they open. The owner can cancel
 * one (after confirming) if they don't want to keep waiting.
 *
 * @param lotteries the pending lotteries
 * @param onCancel called with the lottery's id once the owner confirms the cancellation
 */
@Composable
fun PendingLotteriesSection(
    lotteries: List<PendingLotteryUi>,
    onCancel: (String) -> Unit
) {
    var lotteryToCancel by remember { mutableStateOf<String?>(null) }

    if (lotteries.isEmpty()) return

    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(text = "Waiting for other owners", fontSize = 20.sp)
        lotteries.forEach { lottery ->
            Spacer(modifier = Modifier.height(8.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = lottery.campsiteNames.joinToString(", "), fontSize = 18.sp)
                    Text(
                        "Waiting for ${lottery.awaiting} " +
                                "${if (lottery.awaiting == 1) "response" else "responses"}. " +
                                "It opens for registration once every request is answered."
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { lotteryToCancel = lottery.id }) { Text("Cancel lottery") }
                }
            }
        }
    }

    lotteryToCancel?.let { id ->
        AlertDialog(
            onDismissRequest = { lotteryToCancel = null },
            title = { Text("Cancel this lottery?") },
            text = { Text("The requests will no longer be available to the other owners.") },
            confirmButton = {
                TextButton(onClick = {
                    lotteryToCancel = null
                    onCancel(id)
                }) { Text("Cancel lottery") }
            },
            dismissButton = {
                TextButton(onClick = { lotteryToCancel = null }) { Text("Keep waiting") }
            }
        )
    }
}