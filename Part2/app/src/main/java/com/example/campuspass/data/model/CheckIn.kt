package com.example.campuspass.data.model

import java.time.LocalDateTime
import java.time.ZoneId
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Rotating check-in codes (R3).
 *
 * The club's screen shows a QR code that changes every [SLOT_SECONDS] seconds (story C-05). Each code
 * is an HMAC of the event id and the current time slot, signed with the event's secret, so:
 *  - a code cannot be guessed or made up without the secret,
 *  - a screenshot sent to a friend stops working after about 10 seconds (story S-06),
 *  - the same code cannot be used for a different event.
 * The 6-character [code] is also shown as text under the QR, for phones whose camera
 * cannot scan (and for the emulator).
 */
object CheckInCodes {
    const val SLOT_SECONDS = 10L
    private const val PREFIX = "SCPD"

    /** Which 10-second slot a moment falls in. */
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
    /** No connection: saved on the phone, verified by the server once it syncs (story S-07). */
    data class SavedOffline(val eventTitle: String, val points: Int) : CheckInResult
    data object NotBooked : CheckInResult
    data object AlreadyCheckedIn : CheckInResult
    data class TooEarly(val opensAt: LocalDateTime) : CheckInResult
    data object Ended : CheckInResult
    /** The club has not started attendance yet, or has closed it (story C-05). */
    data object NotOpen : CheckInResult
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

    /**
     * A scanned QR code must be from the current 10-second slot. The previous code is still accepted
     * for the first 2 seconds of a new slot, so a scan that starts just as the code flips is not unfair.
     * So the oldest code accepted is about 12 seconds old.
     */
    const val SCAN_GRACE_SECONDS = 2L

    fun opensAt(event: Event): LocalDateTime = event.start.minusMinutes(EARLY_MINUTES)

    /** Clubs can start attendance from 15 minutes before the start until the event ends. */
    fun canStartAttendance(event: Event, now: LocalDateTime): Boolean =
        event.status == EventStatus.APPROVED && !now.isBefore(opensAt(event)) && !now.isAfter(event.end)

    /**
     * The checks the phone can make before sending a check-in to the server. The code itself is
     * verified by the server (firestore.rules), because the phone does not have the event's secret.
     * [scannedSlot] is the slot in a scanned QR code, or null for a typed code. Returns the reason
     * the check-in cannot succeed, or null when it should be sent.
     */
    fun precheck(
        event: Event,
        booking: Booking?,
        scannedSlot: Long?,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault()
    ): CheckInResult? {
        if (booking == null || booking.status == BookingStatus.CANCELLED) return CheckInResult.NotBooked
        if (booking.status == BookingStatus.ATTENDED) return CheckInResult.AlreadyCheckedIn
        if (booking.status != BookingStatus.BOOKED) return CheckInResult.NotBooked
        if (now.isBefore(opensAt(event))) return CheckInResult.TooEarly(opensAt(event))
        if (now.isAfter(event.end)) return CheckInResult.Ended
        if (event.attendance != AttendanceState.OPEN) return CheckInResult.NotOpen
        if (scannedSlot != null) {
            val epochSecond = now.atZone(zone).toEpochSecond()
            val currentSlot = epochSecond / CheckInCodes.SLOT_SECONDS
            val acceptPrevious = epochSecond % CheckInCodes.SLOT_SECONDS < SCAN_GRACE_SECONDS
            val oldestAccepted = if (acceptPrevious) currentSlot - 1 else currentSlot
            if (scannedSlot > currentSlot || scannedSlot < oldestAccepted) return CheckInResult.Expired
        }
        return null
    }

    fun validate(
        event: Event,
        booking: Booking?,
        scannedSlot: Long,
        scannedCode: String,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
        allowPreviousSlot: Boolean = false
    ): CheckInResult {
        if (booking == null || booking.status == BookingStatus.CANCELLED) return CheckInResult.NotBooked
        if (booking.status == BookingStatus.ATTENDED) return CheckInResult.AlreadyCheckedIn
        if (now.isBefore(opensAt(event))) return CheckInResult.TooEarly(opensAt(event))
        if (now.isAfter(event.end)) return CheckInResult.Ended
        if (event.attendance != AttendanceState.OPEN) return CheckInResult.NotOpen

        val epochSecond = now.atZone(zone).toEpochSecond()
        val currentSlot = epochSecond / CheckInCodes.SLOT_SECONDS
        val secondsIntoSlot = epochSecond % CheckInCodes.SLOT_SECONDS
        val acceptPrevious = allowPreviousSlot || secondsIntoSlot < SCAN_GRACE_SECONDS
        val oldestAccepted = if (acceptPrevious) currentSlot - 1 else currentSlot
        // Reject codes from the future as well as old ones, so a changed phone clock does not help
        if (scannedSlot > currentSlot || scannedSlot < oldestAccepted) {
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

    /**
     * A typed code has no slot, so the current and previous slots are tried. Typing 6 characters
     * takes a few seconds, so typed codes get up to 20 seconds instead of about 12. This is a known
     * trade-off: the manual code is the fallback for phones that cannot scan.
     */
    fun validateManualCode(
        event: Event,
        booking: Booking?,
        typedCode: String,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault()
    ): CheckInResult {
        val current = CheckInCodes.slotAt(now, zone)
        val first = validate(event, booking, current, typedCode, now, zone, allowPreviousSlot = true)
        if (first !is CheckInResult.InvalidCode) return first
        return validate(event, booking, current - 1, typedCode, now, zone, allowPreviousSlot = true)
    }
}
