package com.example.campuspass.data.repository

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/** Another student in the same course and batch, with their credited points only. */
data class Classmate(val uid: String, val name: String, val creditedPoints: Int)

/** Data for the points leaderboard (feature F-03, story S-14). */
interface LeaderboardRepository {
    /** Classmates who have not opted out, excluding the signed-in student. */
    fun classmates(course: String, yearOfStudy: Int): Flow<List<Classmate>>

    /** Whether the signed-in student appears on other students' leaderboards. */
    fun isVisible(): Flow<Boolean>
    fun setVisible(visible: Boolean)
}

/**
 * Demo classmates plus the opt-out choice saved on the phone.
 * TODO: the Firebase version reads other students' credited totals from the backend.
 */
class SampleLeaderboardRepository(context: Context?) : LeaderboardRepository {

    private val prefs = context?.getSharedPreferences("leaderboard", Context.MODE_PRIVATE)
    private val visible = MutableStateFlow(prefs?.getBoolean(KEY_VISIBLE, true) ?: true)

    override fun classmates(course: String, yearOfStudy: Int): Flow<List<Classmate>> = flowOf(SampleData.classmates)

    override fun isVisible(): Flow<Boolean> = visible

    override fun setVisible(visible: Boolean) {
        prefs?.edit()?.putBoolean(KEY_VISIBLE, visible)?.apply()
        this.visible.value = visible
    }

    private companion object {
        const val KEY_VISIBLE = "show_me"
    }
}
