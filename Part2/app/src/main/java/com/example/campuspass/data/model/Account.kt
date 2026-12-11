package com.example.campuspass.data.model

/** The two roles that use the app (R6). The s-CPD office (admin) works in the backend only. */
enum class Role { STUDENT, CLUB }

/** A club or society that runs events, with the officer who manages it in the app. */
data class Club(val id: String, val name: String, val email: String, val officerName: String = "")

/**
 * Who is signed in. [clubId] is set only for club accounts. [name] and [studentId] come from the
 * university record when it has them, and are shown to clubs on their roster.
 */
data class Account(
    val email: String,
    val role: Role,
    val clubId: String? = null,
    val name: String = "",
    val studentId: String = ""
)
