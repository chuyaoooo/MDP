package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.Club
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.model.Student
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

    /** The demo student shown on Profile, Points and the leaderboard. */
    val student = Student(
        uid = "demo-student",
        name = "Alex Morgan",
        studentId = "2401836",
        email = "alex.morgan@nottingham.edu.my",
        course = "BA Business Management",
        yearOfStudy = 2,
        school = "School of Business",
        academicYear = "2026–27"
    )

    /** Demo classmates on the same course and batch, for the leaderboard (credited points only). */
    val classmates: List<Classmate> = listOf(
        Classmate("s1", "Priya Shah", 65),
        Classmate("s2", "Aisha Rahman", 55),
        Classmate("s3", "Daniel Lee", 50),
        Classmate("s4", "Wei Jie Lim", 45),
        Classmate("s5", "Sofia Tan", 40),
        Classmate("s6", "Jamie Wong", 30),
        Classmate("s7", "Hannah Ong", 25),
        Classmate("s8", "Sam Taylor", 20),
        Classmate("s9", "Omar Farouk", 15),
        Classmate("s10", "Mei Ling Chua", 10),
        Classmate("s11", "Ravi Kumar", 5)
    )

    /** Demo club accounts. Sign in with one of these emails to see the club side. */
    val clubs: List<Club> = listOf(
        Club("careers", "Careers Service", "club.careers@nottingham.edu.my", "Maya Tan"),
        Club("leaders", "Student Leaders Club", "club.leaders@nottingham.edu.my", "Arif Hassan"),
        Club("green", "Green Society", "club.green@nottingham.edu.my", "Chloe Ng"),
        Club("cssoc", "Computer Science Society", "club.cssoc@nottingham.edu.my", "Ravi Menon"),
        Club("debate", "Debate Society", "club.debate@nottingham.edu.my", "Nadia Yusof"),
        Club("skills", "Academic Skills Club", "club.skills@nottingham.edu.my", "Ben Lau")
    )

    /** Each demo event gets its own check-in secret and is linked to the club that organises it. */
    private fun withSecret(event: Event) = event.copy(
        checkInSecret = "demo-secret-${event.id}",
        clubId = clubs.firstOrNull { it.name == event.organiser }?.id ?: "",
        // Approved demo events were approved by Dr Lim a few days before they start
        approverName = event.approverName ?: if (event.status == EventStatus.APPROVED) "Dr Lim" else null,
        approvedAt = event.approvedAt ?: if (event.status == EventStatus.APPROVED) event.start.minusDays(5).withHour(10).withMinute(15) else null,
        approvalNote = event.approvalNote ?: if (event.status == EventStatus.APPROVED) "Venue and capacity verified." else null,
        // Sent to the office earlier that morning by the club's officer
        submittedAt = event.submittedAt ?: if (event.status == EventStatus.APPROVED) event.start.minusDays(5).withHour(9).withMinute(40) else null,
        submittedBy = event.submittedBy ?: clubs.firstOrNull { it.name == event.organiser }?.officerName
    )

    /** Starts 30 minutes ago and runs for 2 hours, so the QR check-in can be tried at any time. */
    private val happeningNow: Event = run {
        val start = LocalDateTime.now().withSecond(0).withNano(0).minusMinutes(30)
        Event(
            id = "study-skills",
            title = "Study Skills Clinic",
            category = EventCategory.SKILLS,
            start = start, end = start.plusHours(2),
            cpdPoints = 5, capacity = 30, bookedCount = 18,
            location = "Library · Group Room 3",
            organiser = "Academic Skills Club",
            description = "Drop-in help with note taking, revision plans and exam technique.",
            // Already open so the check-in can be tried; sign in as club.skills to see its QR code
            attendance = AttendanceState.OPEN
        )
    }

    /** Upcoming events shown in the marketplace. */
    val events: List<Event> = (listOf(happeningNow) + listOf(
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
    )).map(::withSecret)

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
    ).map(::withSecret)

    /** Club requests that are not public yet, to show the approval workflow on the club dashboard. */
    val clubRequests: List<Event> = listOf(
        Event(
            id = "linkedin-clinic",
            title = "LinkedIn Profile Clinic",
            category = EventCategory.CAREERS,
            start = at(14, 13), end = at(14, 14),
            cpdPoints = 5, capacity = 30, bookedCount = 0,
            location = "Block F1 · Room F1A23",
            organiser = "Careers Service",
            description = "Get feedback on your LinkedIn profile from the careers team.",
            status = EventStatus.PENDING,
            submittedAt = at(-2, 9, 40),
            submittedBy = "Maya Tan",
            approverName = "Dr Lim"
        ),
        Event(
            id = "networking-night",
            title = "Networking Night",
            category = EventCategory.CAREERS,
            start = at(9, 18), end = at(9, 18, 30),
            cpdPoints = 20, capacity = 80, bookedCount = 0,
            location = "Great Hall",
            organiser = "Careers Service",
            description = "Meet alumni working in industry.",
            status = EventStatus.REJECTED,
            rejectionReason = "20 points is too high for a 30-minute session. Resubmit with 5 points.",
            submittedAt = at(-4, 16, 5),
            submittedBy = "Maya Tan",
            approverName = "Dr Lim"
        )
    ).map(::withSecret)

    val allEvents: List<Event> = events + pastEvents + clubRequests

    /**
     * Other students who checked in to the live Study Skills Clinic: one synced, one still offline
     * on their phone and one the server rejected (club Figma 06 and 08).
     */
    val otherCheckIns: Map<String, List<Attendee>> = run {
        val start = happeningNow.start
        mapOf(
            happeningNow.id to listOf(
                Attendee("Aisha Rahman", start.plusMinutes(6), "2401842", "SCPD-2042"),
                Attendee("Ben Lee", start.plusMinutes(7), "2401843", "SCPD-2043", offlinePending = true),
                Attendee("Chen Wong", start.plusMinutes(8), "2401844", "SCPD-2044", invalidReason = "Invalid venue signature")
            )
        )
    }

    /** The demo student has already attended the three past events. */
    val bookings: List<Booking> = listOf(
        Booking("SCPD-1001", "mock-interviews", at(-25, 9), BookingStatus.ATTENDED),
        Booking("SCPD-1002", "public-speaking", at(-15, 9), BookingStatus.ATTENDED),
        Booking("SCPD-1003", "hackathon-briefing", at(-8, 9), BookingStatus.ATTENDED),
        // Booked but not checked in yet: ready for the QR check-in demo
        Booking("SCPD-1004", "study-skills", at(-1, 9), BookingStatus.BOOKED)
    )
}
