package com.example.campuspass.data

import com.example.campuspass.data.model.Account
import com.example.campuspass.data.model.Role
import com.example.campuspass.data.repository.UserRecords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The role always comes from the university record, never from what the user types (A-03). */
class UserRecordsTest {

    @Test
    fun studentRecord_givesTheStudentRole() {
        assertEquals(
            Account("alex.morgan@nottingham.edu.my", Role.STUDENT),
            UserRecords.toAccount("alex.morgan@nottingham.edu.my", mapOf("role" to "student"))
        )
    }

    @Test
    fun clubRecord_givesTheClubRoleForThatClubOnly() {
        assertEquals(
            Account("club.skills@nottingham.edu.my", Role.CLUB, "skills"),
            UserRecords.toAccount("club.skills@nottingham.edu.my", mapOf("role" to "Club", "clubId" to " skills "))
        )
    }

    @Test
    fun clubRecordWithoutAClub_isRejected() {
        assertNull(UserRecords.toAccount("club.x@nottingham.edu.my", mapOf("role" to "club")))
        assertNull(UserRecords.toAccount("club.x@nottingham.edu.my", mapOf("role" to "club", "clubId" to "")))
    }

    @Test
    fun missingOrUnknownRecord_isRejected() {
        assertNull(UserRecords.toAccount("someone@nottingham.edu.my", null))
        assertNull(UserRecords.toAccount("someone@nottingham.edu.my", emptyMap()))
        assertNull(UserRecords.toAccount("someone@nottingham.edu.my", mapOf("role" to "admin")))
    }

    @Test
    fun officeAccount_isRecognisedButCannotUseTheApp() {
        val record = mapOf("role" to "admin")
        assertEquals(true, UserRecords.isAdmin(record))
        assertNull(UserRecords.toAccount("scpd.office@nottingham.edu.my", record))
        assertEquals(false, UserRecords.isAdmin(mapOf("role" to "club", "clubId" to "skills")))
    }
}
