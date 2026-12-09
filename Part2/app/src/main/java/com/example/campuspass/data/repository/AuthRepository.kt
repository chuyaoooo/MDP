package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Account
import com.example.campuspass.data.model.Role
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Signing in and out (R6). The role comes from the backend, never from the user (story A-03).
 */
interface AuthRepository {
    fun currentAccount(): Flow<Account?>
    suspend fun signIn(email: String, password: String): Result<Account>
    fun signOut()
}

/**
 * Demo sign-in: club emails listed in [SampleData.clubs] get the club role, any other
 * university email is a student. TODO: replace with Firebase Auth and a users collection.
 */
class InMemoryAuthRepository : AuthRepository {
    private val account = MutableStateFlow<Account?>(null)

    override fun currentAccount(): Flow<Account?> = account

    override suspend fun signIn(email: String, password: String): Result<Account> {
        val club = SampleData.clubs.firstOrNull { it.email.equals(email, ignoreCase = true) }
        val signedIn = if (club != null) Account(email, Role.CLUB, club.id) else Account(email, Role.STUDENT)
        account.value = signedIn
        return Result.success(signedIn)
    }

    override fun signOut() {
        account.value = null
    }
}

/** Details of a club. */
interface ClubRepository {
    fun club(id: String): Flow<com.example.campuspass.data.model.Club?>

    /** Looks an email up in the university's club directory (Figma club 01). Null if it has no club role. */
    suspend fun clubForEmail(email: String): com.example.campuspass.data.model.Club?
}

/** Demo clubs. TODO: read from the clubs collection in Firebase. */
class InMemoryClubRepository : ClubRepository {
    override fun club(id: String): Flow<com.example.campuspass.data.model.Club?> =
        kotlinx.coroutines.flow.flowOf(SampleData.clubs.firstOrNull { it.id == id })

    override suspend fun clubForEmail(email: String): com.example.campuspass.data.model.Club? =
        SampleData.clubs.firstOrNull { it.email.equals(email.trim(), ignoreCase = true) }
}
