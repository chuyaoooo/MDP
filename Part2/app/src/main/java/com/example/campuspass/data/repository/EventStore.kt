package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Event

/**
 * The parts of the event store the booking and check-in code needs: a quick look at the events
 * it already has, and changing an event's place and waitlist counts.
 */
interface EventStore {
    /** The events loaded so far. */
    fun snapshot(): List<Event>

    /** Adjusts how many places are taken, e.g. +1 on booking and -1 on cancelling. */
    fun changeBookedCount(eventId: String, delta: Int)

    /** Adjusts how many students are on the waitlist. */
    fun changeWaitlistCount(eventId: String, delta: Int)
}
