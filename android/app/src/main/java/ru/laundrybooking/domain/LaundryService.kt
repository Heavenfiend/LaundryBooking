package ru.laundrybooking.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.DayOfWeek
import java.time.Duration
import java.time.temporal.TemporalAdjusters

internal interface LaundryService {
    suspend fun login(username: String, password: String): Session
    suspend fun register(username: String, name: String, password: String): Session
    suspend fun account(token: String): Account
    suspend fun laundries(token: String): List<Laundry>
    suspend fun laundry(token: String, code: String): Laundry
    suspend fun createLaundry(token: String, draft: LaundryDraft): Laundry
    suspend fun deleteLaundry(token: String, code: String)
    suspend fun join(token: String, code: String): Laundry
    suspend fun members(token: String, code: String): List<LaundryMember>
    suspend fun approve(token: String, code: String, userId: Int)
    suspend fun schedule(token: String, code: String): Schedule
    suspend fun book(token: String, code: String, start: LocalDateTime, minutes: Int, note: String): Booking
    suspend fun cancelBooking(token: String, code: String, bookingId: Int)
    suspend fun exportSchedule(token: String, code: String): ByteArray
    suspend fun previewImport(token: String, code: String, file: ByteArray): ExcelPreview
    suspend fun applyImport(token: String, code: String, rows: List<ExcelRow>): ExcelPreview
}

internal class Session(val token: String, val account: Account)

internal data class Account(val displayName: String)

internal enum class Role { OWNER, ADMIN, MEMBER }

internal enum class Membership { ACTIVE, PENDING, NONE }

internal data class Laundry(
    val code: String,
    val name: String,
    val description: String,
    val capacity: Int,
    val memberCount: Int,
    val membership: Membership,
    val role: Role?,
) {
    val canApprove: Boolean
        get() = membership == Membership.ACTIVE && (role == Role.OWNER || role == Role.ADMIN)

    val canDelete: Boolean
        get() = membership == Membership.ACTIVE && role == Role.OWNER
}

internal data class LaundryDraft(val name: String, val description: String, val capacity: Int)

internal data class LaundryMember(
    val userId: Int,
    val username: String,
    val displayName: String,
    val role: String,
    val pending: Boolean,
)

internal data class ExcelRow(
    val bookingId: Int?,
    val date: String,
    val start: String,
    val end: String,
    val member: String,
    val note: String,
    val skip: Boolean,
)

internal data class ExcelResult(val status: String, val message: String)

internal data class ExcelPreview(
    val rows: List<ExcelRow>,
    val results: List<ExcelResult>,
    val ignored: Int,
    val applied: Boolean,
    val created: Int,
    val updated: Int,
)

internal data class Booking(
    val id: Int,
    val name: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val note: String,
    val mine: Boolean,
) {
    fun canCancel(now: LocalDateTime): Boolean = mine && end > now

    fun statusAt(now: LocalDateTime): BookingTimeStatus = when {
        now >= end -> BookingTimeStatus.Completed
        now >= start -> BookingTimeStatus.Active
        else -> BookingTimeStatus.Upcoming(Duration.between(now, start))
    }
}

internal sealed interface BookingTimeStatus {
    data object Completed : BookingTimeStatus
    data object Active : BookingTimeStatus
    data class Upcoming(val remaining: Duration) : BookingTimeStatus {
        fun label(): String {
            val minutes = remaining.toMinutes().coerceAtLeast(1)
            val days = minutes / (24 * 60)
            val hours = minutes / 60 % 24
            val extraMinutes = minutes % 60
            return "Через " + when {
                days > 0 -> if (hours == 0L) "${days} д" else "${days} д ${hours} ч"
                hours > 0 -> if (extraMinutes == 0L) "${hours} ч" else "${hours} ч ${extraMinutes} мин"
                else -> "${minutes} мин"
            }
        }
    }
}

// Booking timestamps already use the laundry's local time, not the phone's time zone.
internal object LaundryHours {
    private val firstStart = LocalTime.of(7, 0)
    private val quietStart = LocalTime.of(23, 0)

    fun allowsStart(start: LocalDateTime): Boolean =
        start.toLocalTime() >= firstStart && start.toLocalTime() < quietStart

    fun allowsDuration(start: LocalDateTime, minutes: Int): Boolean =
        minutes > 0 && allowsStart(start) &&
            start.plusMinutes(minutes.toLong()) <= start.toLocalDate().atTime(quietStart)
}

internal data class Schedule(
    val firstDay: LocalDate,
    val lastDay: LocalDate,
    val now: LocalDateTime,
    val bookings: List<Booking>,
    val bookingUntil: LocalDateTime = now.plusDays(7),
    val remainingMinutes: Map<LocalDate, Int> = emptyMap(),
    val personalBookings: List<Booking> = bookings.filter { it.mine },
    // Monotonic receipt timestamp; the phone's clock and time zone can differ from the laundry's.
    val receivedAtElapsedMillis: Long? = null,
) {
    fun slots(day: LocalDate): List<BookingSlot> {
        val dayStart = day.atStartOfDay()
        val dayEnd = dayStart.plusDays(1)
        val bookingsOnDay = bookings.filter { it.start < dayEnd && it.end > dayStart }

        return List(48) { index ->
            val start = dayStart.plusMinutes(index * 30L)
            val end = start.plusMinutes(30)
            val overlapping = bookingsOnDay.filter { it.start < end && it.end > start }
            BookingSlot(start, overlapping, canBook = canStartBooking(start) && overlapping.isEmpty())
        }
    }

    fun bookingDurations(start: LocalDateTime, at: LocalDateTime = now): List<Int> {
        if (!canStartBooking(start, at)) return emptyList()
        return listOf(30, 60).filter { minutes ->
            val end = start.plusMinutes(minutes.toLong())
            LaundryHours.allowsDuration(start, minutes) && bookings.none { it.start < end && it.end > start }
        }
    }

    fun currentTime(elapsedMillis: Long): LocalDateTime {
        val received = receivedAtElapsedMillis ?: return now
        return now.plus(Duration.ofMillis((elapsedMillis - received).coerceAtLeast(0)))
    }

    private fun canStartBooking(start: LocalDateTime, at: LocalDateTime = now): Boolean =
        LaundryHours.allowsStart(start) && start >= at && start <= bookingUntil &&
            (start.minute == 0 || start.minute == 30) && start.second == 0 && start.nano == 0

    fun minutesLeft(day: LocalDate): Int? =
        remainingMinutes[day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))]

    fun myBookings(at: LocalDateTime = now): List<Booking> = personalBookings.filter { it.canCancel(at) }.sortedBy { it.start }

    fun history(at: LocalDateTime = now): List<Booking> = personalBookings
        .filter { it.mine && it.end <= at && it.end >= at.minusDays(14) }
        .sortedByDescending { it.end }
}

internal data class BookingSlot(
    val start: LocalDateTime,
    val bookings: List<Booking>,
    val canBook: Boolean,
) {
    val end: LocalDateTime get() = start.plusMinutes(30)
    val quietHours: Boolean get() = !LaundryHours.allowsStart(start)
}

internal class ApiHttpError(val status: Int, message: String) : Exception(message)
internal class ApiUnavailable(cause: Throwable) : Exception(cause)
internal class InvalidApiResponse(cause: Throwable? = null) : Exception(cause)
