package ru.laundrybooking.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

internal interface LaundryService {
    suspend fun login(username: String, password: String): Session
    suspend fun register(username: String, name: String, password: String): Session
    suspend fun account(token: String): Account
    suspend fun laundries(token: String): List<Laundry>
    suspend fun laundry(token: String, code: String): Laundry
    suspend fun createLaundry(token: String, draft: LaundryDraft): Laundry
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
}

internal data class Schedule(
    val firstDay: LocalDate,
    val lastDay: LocalDate,
    val now: LocalDateTime,
    val bookings: List<Booking>,
    val bookingUntil: LocalDateTime = now.plusDays(7),
    val remainingMinutes: Map<LocalDate, Int> = emptyMap(),
    val personalBookings: List<Booking> = bookings.filter { it.mine },
) {
    fun slots(day: LocalDate): List<BookingSlot> {
        val dayStart = day.atStartOfDay()
        val dayEnd = dayStart.plusDays(1)
        val bookingsOnDay = bookings.filter { it.start < dayEnd && it.end > dayStart }

        return List(48) { index ->
            val start = dayStart.plusMinutes(index * 30L)
            val end = start.plusMinutes(30)
            val overlapping = bookingsOnDay.filter { it.start < end && it.end > start }
            BookingSlot(start, overlapping, canBook = overlapping.isEmpty() && start >= now && start <= bookingUntil)
        }
    }

    fun bookingDurations(start: LocalDateTime): List<Int> {
        if (start < now || start > bookingUntil || start.minute !in listOf(0, 30) ||
            start.second != 0 || start.nano != 0
        ) return emptyList()
        return listOf(30, 60).filter { minutes ->
            val end = start.plusMinutes(minutes.toLong())
            bookings.none { it.start < end && it.end > start }
        }
    }

    fun minutesLeft(day: LocalDate): Int? =
        remainingMinutes[day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))]

    fun myBookings(): List<Booking> = personalBookings.filter { it.canCancel(now) }.sortedBy { it.start }

    fun history(): List<Booking> = personalBookings
        .filter { it.mine && it.end <= now && it.end >= now.minusDays(14) }
        .sortedByDescending { it.end }
}

internal data class BookingSlot(
    val start: LocalDateTime,
    val bookings: List<Booking>,
    val canBook: Boolean,
) {
    val end: LocalDateTime get() = start.plusMinutes(30)
}

internal class ApiHttpError(val status: Int, message: String) : Exception(message)
internal class ApiUnavailable(cause: Throwable) : Exception(cause)
internal class InvalidApiResponse(cause: Throwable? = null) : Exception(cause)
