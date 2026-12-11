package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Account
import com.example.campuspass.data.model.Role
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Real sign-in (R6, stories S-01, C-01, A-03).
 *
 * Firebase Auth checks the university email and password. The role then comes from the
 * `users/{uid}` record in Firestore, which only the s-CPD office can write (see firestore.rules),
 * so nobody can give themselves the club role from the app.
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    /** Run when the s-CPD office account signs in: loads the demo data and says what it loaded. */
    private val onAdminSignIn: suspend () -> String = { "" }
) : AuthRepository {

    private val account = MutableStateFlow<Account?>(null)

    init {
        // The app always opens on the sign-in screen, so start every launch signed out
        auth.signOut()
    }

    override fun currentAccount(): Flow<Account?> = account

    /** The signed-in account right now, or null. */
    fun current(): Account? = account.value

    override suspend fun signIn(email: String, password: String): Result<Account> = try {
        val user = auth.signInWithEmailAndPassword(email.trim(), password).await().user
            ?: throw IllegalStateException(UserRecords.GENERIC_ERROR)
        val record = db.collection(UserRecords.COLLECTION).document(user.uid).get().await()
        val signedIn = UserRecords.toAccount(user.email ?: email.trim(), record.data)
        if (UserRecords.isAdmin(record.data)) {
            // The office has no app screens (it works in the Firebase console); in the app it only loads demo data
            val loaded = onAdminSignIn()
            auth.signOut()
            Result.failure(IllegalStateException("$loaded ${UserRecords.ADMIN_MESSAGE}".trim()))
        } else if (signedIn == null) {
            auth.signOut()
            Result.failure(IllegalStateException(UserRecords.NO_RECORD_ERROR))
        } else {
            account.value = signedIn
            Result.success(signedIn)
        }
    } catch (e: Exception) {
        auth.signOut()
        Result.failure(IllegalStateException(friendlyMessage(e)))
    }

    override fun signOut() {
        auth.signOut()
        account.value = null
    }

    private fun friendlyMessage(e: Exception): String = when (e) {
        is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException -> "Email or password is incorrect."
        is FirebaseNetworkException -> UserRecords.OFFLINE_ERROR
        is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE -> UserRecords.OFFLINE_ERROR
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> UserRecords.NO_RECORD_ERROR
            else -> UserRecords.GENERIC_ERROR
        }
        else -> e.message?.takeIf { it in UserRecords.KNOWN_ERRORS } ?: UserRecords.GENERIC_ERROR
    }
}

/**
 * Reads a `users/{uid}` record. Kept free of Firebase classes so it can be unit tested.
 *
 * Record fields: `role` = "student" or "club", and `clubId` for club officers (for example "skills").
 */
object UserRecords {
    const val COLLECTION = "users"
    const val NO_RECORD_ERROR = "No university record for this account. Contact the s-CPD office."
    const val OFFLINE_ERROR = "No connection. Check your internet and try again."
    const val GENERIC_ERROR = "Sign-in failed. Try again."
    const val ADMIN_MESSAGE = "The s-CPD office works in the Firebase console, not the app."
    val KNOWN_ERRORS = setOf(NO_RECORD_ERROR, OFFLINE_ERROR, GENERIC_ERROR)

    /** True for the s-CPD office account, which approves events in the console and can load demo data. */
    fun isAdmin(data: Map<String, Any?>?): Boolean = (data?.get("role") as? String)?.trim()?.lowercase() == "admin"

    /** The account for this record, or null when the record is missing or does not give a valid role. */
    fun toAccount(email: String, data: Map<String, Any?>?): Account? {
        if (data == null) return null
        return when ((data["role"] as? String)?.trim()?.lowercase()) {
            "student" -> Account(
                email, Role.STUDENT,
                name = (data["name"] as? String)?.trim().orEmpty(),
                studentId = (data["studentId"] as? String)?.trim().orEmpty()
            )
            "club" -> (data["clubId"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { Account(email, Role.CLUB, it) }
            else -> null
        }
    }
}
