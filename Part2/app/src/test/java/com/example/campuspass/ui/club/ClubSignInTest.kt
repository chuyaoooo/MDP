package com.example.campuspass.ui.club

import com.example.campuspass.data.repository.InMemoryClubRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClubSignInTest {

    private val directory = InMemoryClubRepository()

    @Test
    fun clubEmail_isFoundInTheDirectory() = runBlocking {
        assertEquals("Careers Service", directory.clubForEmail("Club.Careers@nottingham.edu.my ")?.name)
    }

    @Test
    fun studentEmail_hasNoClubRole() = runBlocking {
        assertNull(directory.clubForEmail("alex.morgan@nottingham.edu.my"))
    }
}
