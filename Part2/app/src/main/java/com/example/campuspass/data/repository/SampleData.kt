package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Demo data matching the Figma wireframes, used until the Firebase backend is connected
 * and in previews and tests. Dates are relative to today so the demo always looks current.
 */
object SampleData {

    private fun at(daysFromToday: Long, hour: Int, minute: Int = 0): LocalDateTime =
        LocalDateTime.of(LocalDate.now().plusDays(daysFromToday), LocalTime.of(hour, minute))

    /** Upcoming events shown in the marketplace. */
    val events: List<Event> = listOf(
        Event(
            id = "career-ready",
            title = "Career Ready Workshop",
            category = EventCategory.CAREERS,
            start = at(2, 14), end = at(2, 15, 30),
            cpdPoints = 10, capacity = 40, bookedCount = 28,
            location = "Block F1 · Room F1A23",
            organiser = "Careers Service",
            description = "Build a CV that stands out and practise interview answers with recruiters.",
            eligibleCourses = listOf("BA Business Management", "BA Marketing", "BSc Accounting and Finance")
        ),
        Event(
            id = "leadership-lab",
            title = "Leadership Lab",
            category = EventCategory.SKILLS,
            start = at(2, 15), end = at(2, 16),
            cpdPoints = 15, capacity = 20, bookedCount = 12,
            location = "Trent Building · Room TB102",
            organiser = "Student Leaders Club",
            description = "Hands-on activities on leading a team, giving feedback and running meetings.",
            eligibleCourses = listOf("BA Business Management", "BSc Computer Science", "BEng Electrical Engineering")
        ),
        Event(
            id = "sustainable-futures",
            title = "Sustainable Futures Talk",
            category = EventCategory.COMMUNITY,
            start = at(4, 11), end = at(4, 12),
            cpdPoints = 5, capacity = 60, bookedCount = 36,
            location = "Great Hall",
            organiser = "Green Society",
            description = "A guest talk on sustainability careers and how students can get involved.",
            eligibleCourses = listOf("BSc Computer Science", "BEng Electrical Engineering")
        ),
        Event(
            id = "data-viz",
            title = "Data Visualisation Bootcamp",
            category = EventCategory.SKILLS,
            start = at(10, 10), end = at(10, 13),
            cpdPoints = 20, capacity = 25, bookedCount = 25,
            location = "Block B · Computer Lab 2",
            organiser = "Computer Science Society",
            description = "Turn raw data into clear charts using Python.",
            eligibleCourses = listOf("BSc Computer Science", "BSc Software Engineering")
        )
    )

    /** Events that already happened, so My Bookings, Points and the leaderboard have history. */
    val pastEvents: List<Event> = listOf(
        Event(
            id = "mock-interviews",
            title = "Mock Interview Day",
            category = EventCategory.CAREERS,
            start = at(-20, 10), end = at(-20, 13),
            cpdPoints = 10, capacity = 30, bookedCount = 30,
            location = "Block F1 · Room F1A23",
            organiser = "Careers Service",
            description = "One-to-one practice interviews with feedback."
        ),
        Event(
            id = "public-speaking",
            title = "Public Speaking Basics",
            category = EventCategory.SKILLS,
            start = at(-12, 16), end = at(-12, 17),
            cpdPoints = 5, capacity = 25, bookedCount = 22,
            location = "Trent Building · Room TB102",
            organiser = "Debate Society",
            description = "Simple techniques to present with confidence."
        ),
        Event(
            id = "hackathon-briefing",
            title = "Hackathon Volunteer Briefing",
            category = EventCategory.COMMUNITY,
            start = at(-5, 18), end = at(-5, 19),
            cpdPoints = 15, capacity = 40, bookedCount = 35,
            location = "Block B · Computer Lab 2",
            organiser = "Computer Science Society",
            description = "Briefing for students volunteering at the campus hackathon."
        )
    )

    val allEvents: List<Event> = events + pastEvents

    /** The demo student has already attended the three past events. */
    val bookings: List<Booking> = listOf(
        Booking("SCPD-1001", "mock-interviews", at(-25, 9), BookingStatus.ATTENDED),
        Booking("SCPD-1002", "public-speaking", at(-15, 9), BookingStatus.ATTENDED),
        Booking("SCPD-1003", "hackathon-briefing", at(-8, 9), BookingStatus.ATTENDED)
    )
}
