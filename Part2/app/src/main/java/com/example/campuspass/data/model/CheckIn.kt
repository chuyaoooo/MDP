package com.example.campuspass.data.model

import java.time.LocalDateTime
import java.time.ZoneId
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Rotating check-in codes (R3).
 *
 * The club's screen shows a QR code that changes every [SLOT_SECONDS] seconds. Each code is an
 * HMAC of the event id and the current time slot, signed with the event's secret, so:
 *  - a code cannot be guessed or made up without the secret,
 *  - a screenshot sent to a friend stops working within about a minute,
 *  - the same code cannot be used for a different event.
 * The 6-character [code] is also shown as text under the QR, for phones whose camera
 * cannot scan (and for the emulator).
 */
object CheckInCodes {
    const val SLOT_SECONDS = 30L
    private const val PREFIX = "SCPD"

    /** Which 30-second slot a moment falls in. */
    fun slotAt(time: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Long =
        time.atZone(zone).toEpochSecond() / SLOT_SECONDS

    /** 6 uppercase hex characters, e.g. "3FA91C". */
    fun code(secret: String, eventId: String, slot: Long): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(), "HmacSHA256"))
        val digest = mac.doFinal("$eventId:$slot".toByteArray())
        return digest.take(3).joinToString("") { "%02X".format(it) }
    }

    /** Text stored in the QR code: SCPD|eventId|slot|code */
    fun qrPayload(secret: String, eventId: String, slot: Long): String =
        listOf(PREFIX, eventId, slot.toString(), code(secret, eventId, slot)).joinToString("|")

    /** Reads a scanned QR code, or returns null if it is not a CampusPass check-in code. */
    fun parse(text: String): ScannedCode? {
        val parts = text.trim().split("|")
        if (parts.size != 4 || parts[0] != PREFIX) return null
        val slot = parts[2].toLongOrNull() ?: return null
        return ScannedCode(eventId = parts[1], slot = slot, code = parts[3].uppercase())
    }
}

data class ScannedCode(val eventId: String, val slot: Long, val code: String)

/** Outcome of a check-in attempt. */
sealed interface CheckInResult {
    data class Success(val eventTitle: String, val points: Int) : CheckInResult
    data object NotBooked : CheckInResult
    data object AlreadyCheckedIn : CheckInResult
    data class TooEarly(val opensAt: LocalDateTime) : CheckInResult
    data object Ended : CheckInResult
    /** Right event and signature, but the code is from an old slot (e.g. a screenshot). */
    data object Expired : CheckInResult
    data object InvalidCode : CheckInResult
    /** The QR code is not a CampusPass code at all. */
    data object NotACheckInCode : CheckInResult
}

/** The checks run on every check-in, kept free of Android code so they can be unit tested. */
object AttendanceRules {
    /** Students can check in from 15 minutes before the start until the event ends. */
    const val EARLY_MINUTES = 15L

    /** A code stays valid for its own slot and the next one (30 to 60 seconds), to allow for slow scanning. */
    private const val ALLOWED_SLOT_DELAY = 1L

    fun opensAt(event: Event): LocalDateTime = event.start.minusMinutes(EARLY_MINUTES)

    fun validate(
        event: Event,
        booking: Booking?,
        scannedSlot: Long,
        scannedCode: String,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault()
    ): CheckInResult {
        if (booking == null || booking.status == BookingStatus.CANCELLED) return CheckInResult.NotBooked
        if (booking.status == BookingStatus.ATTENDED) return CheckInResult.AlreadyCheckedIn
        if (now.isBefore(opensAt(event))) return CheckInResult.TooEarly(opensAt(event))
        if (now.isAfter(event.end)) return CheckInResult.Ended

        val currentSlot = CheckInCodes.slotAt(now, zone)
        // Reject codes from the future as well as old ones, so a changed phone clock does not help
        if (scannedSlot > currentSlot || scannedSlot < currentSlot - ALLOWED_SLOT_DELAY) {
            // Only call it "expired" if the signature is genuine, otherwise it is simply invalid
            return if (scannedCode.uppercase() == CheckInCodes.code(event.checkInSecret, event.id, scannedSlot)) {
                CheckInResult.Expired
            } else {
                CheckInResult.InvalidCode
            }
        }
        if (scannedCode.uppercase() != CheckInCodes.code(event.checkInSecret, event.id, scannedSlot)) {
            return CheckInResult.InvalidCode
        }
        return CheckInResult.Success(event.title, event.cpdPoints)
    }

    /** A typed code has no slot, so try the current slot and the previous one. */
    fun validateManualCode(
        event: Event,
        booking: Booking?,
        typedCode: String,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault()
    ): CheckInResult {
        val current = CheckInCodes.slotAt(now, zone)
        val first = validate(event, booking, current, typedCode, now, zone)
        if (first !is CheckInResult.InvalidCode) return first
        return validate(event, booking, current - ALLOWED_SLOT_DELAY, typedCode, now, zone)
    }
}
