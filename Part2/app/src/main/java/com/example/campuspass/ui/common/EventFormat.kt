package com.example.campuspass.ui.common

import com.example.campuspass.data.model.Event
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Shared text formats so every screen writes dates and points the same way as the Figma. */
object EventFormat {
    private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val longDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** "14:00–15:30" */
    fun timeRange(event: Event): String = "${event.start.format(time)}–${event.end.format(time)}"

    /** "27 Oct 2026 · 14:00–15:30" (cards) */
    fun shortDateTime(event: Event): String = "${event.start.format(shortDate)} · ${timeRange(event)}"

    /** "Tue 27 Oct 2026 · 14:00–15:30" (detail screens) */
    fun longDateTime(event: Event): String = "${event.start.format(longDate)} · ${timeRange(event)}"

    /** "27 Oct" */
    fun dayAndMonth(event: Event): String = event.start.format(dayMonth)

    /** "10 s-CPD points" */
    fun points(points: Int): String = "$points s-CPD ${if (points == 1) "point" else "points"}"

    /** "12 places left" or "Event full" */
    fun places(event: Event): String = when {
        event.isFull -> "Event full"
        event.placesLeft == 1 -> "1 place left"
        else -> "${event.placesLeft} places left"
    }

    /** HH:mm for any time, e.g. overlap windows. */
    fun clock(dateTime: java.time.LocalDateTime): String = dateTime.format(time)
}
