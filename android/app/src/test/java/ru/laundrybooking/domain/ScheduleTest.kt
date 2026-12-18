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
    fun onlyStartsFromSevenUpToButNotIncludingTwentyThreeAreAllowed() {
        val tomorrow = today.plusDays(1)
        val schedule = schedule()
        for ((hour, minute) in listOf(0 to 0, 6 to 30, 23 to 0, 23 to 30)) {
            val start = tomorrow.atTime(hour, minute)
            assertFalse(schedule.slots(tomorrow).single { it.start == start }.canBook)
            assertTrue(schedule.bookingDurations(start).isEmpty())
        }
        for ((hour, minute) in listOf(7 to 0, 22 to 0)) {
            val start = tomorrow.atTime(hour, minute)
            assertTrue(schedule.slots(tomorrow).single { it.start == start }.canBook)
            assertEquals(listOf(30, 60), schedule.bookingDurations(start))
        }
    }

    @Test
    fun sixtyMinutesAtTwentyTwoThirtyIsBlockedButEndingAtTwentyThreeIsAllowed() {
        val tomorrow = today.plusDays(1)
        val schedule = schedule()
        val lastSlot = tomorrow.atTime(22, 30)
        assertEquals(listOf(30), schedule.bookingDurations(lastSlot))
        assertTrue(schedule.slots(tomorrow).single { it.start == lastSlot }.canBook)
        assertFalse(LaundryHours.allowsDuration(lastSlot, 60))
        assertTrue(LaundryHours.allowsDuration(tomorrow.atTime(22, 0), 60))
    }

    @Test
    fun myBookingMovesFromUpcomingToActiveToHistoryAtExactBoundaries() {
        val booking = booking(1, now.plusMinutes(30), now.plusMinutes(60), mine = true)
        val schedule = schedule(booking).copy(receivedAtElapsedMillis = 1_000L)
        assertEquals("Через 30 мин", (booking.statusAt(now) as BookingTimeStatus.Upcoming).label())
        val start = schedule.currentTime(1_801_000L)
        assertEquals(booking.start, start)
        assertEquals(BookingTimeStatus.Active, booking.statusAt(start))
        assertEquals(listOf(booking), schedule.myBookings(start))
        val end = schedule.currentTime(3_601_000L)
        assertEquals(BookingTimeStatus.Completed, booking.statusAt(end))
        assertTrue(schedule.myBookings(end).isEmpty())
        assertEquals(listOf(booking), schedule.history(end))
    }

    @Test
    fun countdownUsesDaysAndHoursOrHoursAndMinutesOrJustMinutes() {
        fun label(start: LocalDateTime): String {
            val booking = booking(1, start, start.plusMinutes(30), mine = true)
            return (booking.statusAt(now) as BookingTimeStatus.Upcoming).label()
        }
        assertEquals("Через 1 д 23 ч", label(now.plusDays(1).plusHours(23).plusMinutes(9)))
        assertEquals("Через 2 ч 15 мин", label(now.plusHours(2).plusMinutes(15)))
        assertEquals("Через 5 мин", label(now.plusMinutes(5)))
        assertEquals("Через 1 мин", label(now.plusSeconds(1)))
    }

    @Test
    fun existingNightBookingRemainsVisibleAndCancellable() {
        val start = today.plusDays(1).atTime(23, 0)
        val booking = booking(1, start, start.plusMinutes(30), mine = true)
        val schedule = schedule(booking)
        val slot = schedule.slots(start.toLocalDate()).single { it.start == start }

        assertTrue(slot.quietHours)
        assertFalse(slot.canBook)
        assertEquals(listOf(booking), slot.bookings)
        assertEquals(listOf(booking), schedule.myBookings())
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
