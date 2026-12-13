package com.example.campuspass.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.campuspass.ui.components.CampusBottomBar
import com.example.campuspass.ui.navigation.Routes
import com.example.campuspass.ui.navigation.studentTabs
import com.example.campuspass.ui.theme.CampusPassTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BottomBarTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun allSixStudentTabsAreShown_andTappingOneSelectsIt() {
        var selected: String? = null
        rule.setContent {
            CampusPassTheme { CampusBottomBar(items = studentTabs, selectedRoute = Routes.HOME, onSelect = { selected = it.route }) }
        }
        listOf("Home", "Bookings", "Scan", "Points", "Leaderboard", "Profile").forEach {
            rule.onNodeWithText(it).assertIsDisplayed()
        }
        rule.onNodeWithText("Leaderboard").performClick()
        assertEquals(Routes.LEADERBOARD, selected)
    }
}
