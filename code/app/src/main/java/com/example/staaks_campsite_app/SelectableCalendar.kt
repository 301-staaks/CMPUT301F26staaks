package com.example.staaks_campsite_app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * A month calendar where entrants can pick an arrival and a departure date.
 *
 * Dates that are not in availableDates are greyed out and cannot be tapped.
 *
 * @param availableDates the dates (YYYY-MM-DD) that can be picked
 * @param arrival the chosen arrival date, or null
 * @param departure the chosen departure date, or null
 * @param onDateClick called with the date (YYYY-MM-DD) that was tapped
 * @param modifier modifier for the calendar
 * @param bookedDates dates (YYYY-MM-DD) shown in orange as already booked
 */
@Composable
fun SelectableCalendar(
    availableDates: Set<String>,
    arrival: String?,
    departure: String?,
    onDateClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    bookedDates: Set<String> = emptySet()
) {
    val format = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val startCalendar = remember(availableDates) {
        Calendar.getInstance().apply {
            availableDates.minOrNull()
                ?.let { runCatching { format.parse(it) }.getOrNull() }
                ?.let { time = it }
        }
    }
    var year by remember(availableDates) { mutableIntStateOf(startCalendar.get(Calendar.YEAR)) }
    var monthIndex by remember(availableDates) { mutableIntStateOf(startCalendar.get(Calendar.MONTH)) }

    val firstOfMonth = Calendar.getInstance().apply { clear(); set(year, monthIndex, 1) }
    val offset = firstOfMonth.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    val monthTitle = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(firstOfMonth.time)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = {
                if (monthIndex == 0) { monthIndex = 11; year -= 1 } else monthIndex -= 1
            }) { Text("<") }
            Text(monthTitle, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = {
                if (monthIndex == 11) { monthIndex = 0; year += 1 } else monthIndex += 1
            }) { Text(">") }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        val weeks = (offset + daysInMonth + 6) / 7
        for (week in 0 until weeks) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (column in 0..6) {
                    val day = week * 7 + column - offset + 1
                    if (day < 1 || day > daysInMonth) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val date = String.format(Locale.US, "%04d-%02d-%02d", year, monthIndex + 1, day)
                        val available = date in availableDates
                        val isEnd = date == arrival || date == departure
                        val inRange = arrival != null && departure != null &&
                            date >= arrival && date <= departure
                        val background = when {
                            isEnd -> Color(0xFF009E60)
                            inRange -> Color(0xFFD8F3DC)
                            date in bookedDates -> Color(0xFFFFCC80)
                            available -> Color.White
                            else -> Color(0xFFE0E0E0)
                        }
                        val textColor = when {
                            isEnd -> Color.White
                            date in bookedDates || available -> Color.Black
                            else -> Color.Gray
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .background(background, RoundedCornerShape(8.dp))
                                .then(
                                    if (available) Modifier.clickable { onDateClick(date) }
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "$day", color = textColor)
                        }
                    }
                }
            }
        }
    }
}
