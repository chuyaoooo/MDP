package com.example.campuspass.ui.student.leaderboard

import com.example.campuspass.data.repository.Classmate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaderboardRankingTest {

    private val me = Classmate("me", "Alex Morgan", 35)

    @Test
    fun ranksByPoints_highestFirst() {
        val ranked = LeaderboardViewModel.rank(
            listOf(Classmate("a", "Priya", 65), Classmate("b", "Sam", 20), Classmate("c", "Daniel", 50)), me, "me"
        )
        assertEquals(listOf("Priya", "Daniel", "Alex Morgan", "Sam"), ranked.map { it.name })
        assertEquals(3, ranked.first { it.isYou }.rank)
    }

    @Test
    fun equalPoints_shareARank() {
        val ranked = LeaderboardViewModel.rank(
            listOf(Classmate("a", "Priya", 50), Classmate("b", "Daniel", 50), Classmate("c", "Sam", 10)), me, "me"
        )
        assertEquals(listOf(1, 1, 3, 4), ranked.map { it.rank })
    }

    @Test
    fun onlyTop10Shown_plusYourOwnRowIfOutside() {
        val others = (1..12).map { Classmate("s$it", "Student $it", 100 - it) }
        val ranked = LeaderboardViewModel.rank(others, Classmate("me", "Alex Morgan", 1), "me")
        val rows = LeaderboardViewModel.topRows(ranked)
        assertEquals(11, rows.size)
        assertTrue(rows.last().isYou)
        assertEquals(13, rows.last().rank)
    }

    @Test
    fun youInsideTop10_areNotListedTwice() {
        val ranked = LeaderboardViewModel.rank(listOf(Classmate("a", "Priya", 65)), me, "me")
        assertEquals(2, LeaderboardViewModel.topRows(ranked).size)
    }
}
