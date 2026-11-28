package com.example.staaks_campsite_app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.staaks_campsite_app.data.CampsiteRepository

/**
 * The owner's calendar for one campsite. Booked dates are marked in orange.
 *
 * @param navController controls navigation to other screens.
 * @param campsiteId the campsite to show.
 * @param campsiteRepository the loaded campsites.
 */
@Composable
fun OwnerCampsiteCalendar(
    navController: NavController,
    campsiteId: String,
    campsiteRepository: CampsiteRepository
) {
    // not remembered on purpose, so new bookings and cancellations show up
    val campsite = campsiteRepository.getCampsiteById(campsiteId)
    val loadError = campsiteRepository.loadError

    Scaffold(
        topBar = { UiTopRow(navController = navController, title = "Calendar", homeRoute = "owner_main") },
        bottomBar = { UiBottomRow(navController = navController, tabs = ownerTabs) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(onClick = { navController.popBackStack() }) { Text("< Back") }

            when {
                loadError != null -> Text(
                    "Could not load the calendar: $loadError",
                    color = MaterialTheme.colorScheme.error
                )
                campsite == null -> Text(
                    if (campsiteRepository.isLoading) "Loading calendar..."
                    else "Could not load the calendar for this campsite.",
                    color = MaterialTheme.colorScheme.error
                )
                else -> {
                    Text(campsite.name, style = MaterialTheme.typography.titleLarge)
                    SelectableCalendar(
                        availableDates = campsite.date.filter { it !in campsite.booked }.toSet(),
                        arrival = null,
                        departure = null,
                        onDateClick = {},
                        bookedDates = campsite.booked.toSet()
                    )
                    Text("Orange: booked    White: available    Grey: not offered")
                }
            }
        }
    }
}
