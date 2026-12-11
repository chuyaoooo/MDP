package com.example.campuspass.data.remote

import com.example.campuspass.data.model.CheckInCodes

/**
 * The private part of an event, kept in `eventKeys/{eventId}` where students cannot read it:
 * the check-in secret and the list of valid check-in codes, one per 10-second slot.
 *
 * Firestore security rules cannot compute the HMAC, so when the club opens attendance its phone
 * writes every code for the rest of the event. The rules then accept a check-in only if its code
 * matches the code for its slot. Codes from before attendance closes stay valid, so a check-in
 * saved offline at the venue can still be verified when it syncs later (story S-07).
 */
object EventKeys {
    const val COLLECTION = "eventKeys"
    const val CLUB_ID = "clubId"
    const val SECRET = "secret"
    const val CODES = "codes"

    /** Every code from [fromSlot] to [toSlot], keyed by the slot number as text. */
    fun codes(secret: String, eventId: String, fromSlot: Long, toSlot: Long): Map<String, String> =
        (fromSlot..toSlot).associate { it.toString() to CheckInCodes.code(secret, eventId, it) }

    /** After closing: only codes already shown stay valid, so nobody can check in later. */
    fun afterClosing(codes: Map<String, String>, nowSlot: Long): Map<String, String> =
        codes.filterKeys { slot -> slot.toLongOrNull()?.let { it <= nowSlot } == true }

    fun toMap(clubId: String, secret: String, codes: Map<String, String>): Map<String, Any> =
        mapOf(CLUB_ID to clubId, SECRET to secret, CODES to codes)
}
