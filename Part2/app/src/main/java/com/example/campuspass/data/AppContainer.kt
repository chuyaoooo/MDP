package com.example.campuspass.data

import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.data.repository.InMemoryBookingRepository
import com.example.campuspass.data.repository.InMemoryEventRepository

/**
 * One place that creates the app's repositories (simple manual dependency injection).
 * ViewModels take repositories as constructor parameters and default to these,
 * so tests can pass fakes and the backend can be swapped here in one line.
 */
object AppContainer {
    private val inMemoryEvents by lazy { InMemoryEventRepository() }

    val eventRepository: EventRepository get() = inMemoryEvents
    val bookingRepository: BookingRepository by lazy { InMemoryBookingRepository(inMemoryEvents) }
}
