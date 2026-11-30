package com.example.staaks_campsite_app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * which days a lottery winner can pick on the Lottery Win page (US 01.05.01).
 * no firestore here, so it can be unit tested
 */

/**
 * the days (YYYY-MM-DD) a winner can pick for a campsite
 *
 * campsites made in the app have no list of available dates, so when the list is
 * empty every day of the lottery's booking period counts as offered. when the
 * campsite does have a list (demo data, or dates added by hand), only those days
 * inside the booking period are offered. either way, booked days and days before
 * today are left out
 *
 * @param campsiteDates the campsite's own available dates, often empty
 * @param booked the campsite's booked days
 * @param bookingStart the lottery's first booking day
 * @param bookingEnd the lottery's last booking day
 * @param today today as YYYY-MM-DD
 * @return the days that can be picked
 */
fun winAvailableDates(
    campsiteDates: Collection<String>,
    booked: Collection<String>,
    bookingStart: String,
    bookingEnd: String,
    today: String
): Set<String> {
    val bookingDays = datesBetween(bookingStart, bookingEnd)
    val offered = if (campsiteDates.isEmpty()) {
        bookingDays
    } else {
        bookingDays.filter { it in campsiteDates }
    }
    return offered
        .filter { it !in booked && it >= today }
        .toSet()
}

/** today as YYYY-MM-DD, in the phone's time zone */
fun todayDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
