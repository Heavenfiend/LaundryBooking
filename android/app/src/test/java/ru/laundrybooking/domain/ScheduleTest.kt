package ru.laundrybooking.domain

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {
    private val today = LocalDate.of(2026, 11, 20)
    private val now = today.atTime(8, 30)

    @Test
    fun nonHourlyBookingOccupiesEveryOverlappingSlotAcrossMidnight() {
        val end = today.atTime(1, 10)
        val booking = booking(1, today.minusDays(1).atTime(23, 40), end)
        val schedule = schedule(booking)
        val previousDay = schedule.slots(today.minusDays(1))
        val currentDay = schedule.slots(today)

        assertEquals(listOf(booking), previousDay[47].bookings)
        assertEquals(listOf(booking), currentDay[0].bookings)
        assertEquals(listOf(booking), currentDay[1].bookings)
        assertEquals(listOf(booking), currentDay[2].bookings)
        assertTrue(currentDay[3].bookings.isEmpty())
    }

    @Test
    fun adjacentHalfHoursStayFreeAndSixtyMinutesNeedTwoFreeSlots() {
        val booking = booking(1, today.atTime(9, 0), today.atTime(10, 0))
        val slots = schedule(booking).slots(today)

        assertFalse(slots[16].canBook)
        assertTrue(slots[17].canBook)
        assertFalse(slots[18].canBook)
        assertTrue(slots[20].canBook)
        assertEquals(listOf(30), schedule(booking).bookingDurations(today.atTime(8, 30)))
        assertEquals(listOf(30, 60), schedule(booking).bookingDurations(today.atTime(10, 0)))
    }

    @Test
    fun historyOnlyContainsCompletedPersonalBookingsWithinFourteenDays() {
        val cutoff = now.minusDays(14)
        val recent = booking(1, cutoff.minusMinutes(30), cutoff, mine = true)
        val old = booking(2, cutoff.minusMinutes(60), cutoff.minusMinutes(1), mine = true)
        val foreign = booking(3, now.minusHours(1), now)
        val active = booking(4, now.minusMinutes(30), now.plusMinutes(30), mine = true)
        assertEquals(listOf(recent), schedule(old, foreign, active, recent).history())
        assertTrue(schedule().bookingDurations(now.plusDays(7).plusMinutes(30)).isEmpty())
    }

    @Test
    fun myBookingsIncludeOnlyOwnOngoingAndFutureBookings() {
        val finished = booking(1, now.minusHours(1), now, mine = true)
        val ongoing = booking(2, now.minusMinutes(30), now.plusMinutes(30), mine = true)
        val someoneElses = booking(3, now.plusHours(1), now.plusHours(2))
        val future = booking(4, now.plusDays(1), now.plusDays(1).plusHours(1), mine = true)

        assertEquals(listOf(ongoing, future), schedule(future, finished, ongoing, someoneElses).myBookings())
        assertFalse(someoneElses.canCancel(now))
    }

    private fun schedule(vararg bookings: Booking) =
        Schedule(today.minusDays(14), today.plusDays(7), now, bookings.toList())

    private fun booking(id: Int, start: LocalDateTime, end: LocalDateTime, mine: Boolean = false) =
        Booking(id, "Участник", start, end, note = "", mine = mine)
}
