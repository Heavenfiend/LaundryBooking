package ru.laundrybooking.data

import android.os.SystemClock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ru.laundrybooking.domain.Account
import ru.laundrybooking.domain.Booking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import ru.laundrybooking.domain.ExcelPreview
import ru.laundrybooking.domain.ExcelResult
import ru.laundrybooking.domain.ExcelRow
import ru.laundrybooking.domain.Laundry
import ru.laundrybooking.domain.InvalidApiResponse
import ru.laundrybooking.domain.LaundryDraft
import ru.laundrybooking.domain.LaundryMember
import ru.laundrybooking.domain.LaundryService
import ru.laundrybooking.domain.Membership
import ru.laundrybooking.domain.Role
import ru.laundrybooking.domain.Schedule
import ru.laundrybooking.domain.Session

internal class LaundryApiAdapter(
    private val http: FastApiTransport,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) : LaundryService {
    override suspend fun login(username: String, password: String): Session =
        post<AuthResponse>(listOf("auth", "login")) { encodeToString(LoginBody(username, password)) }
            .toSession()

    override suspend fun register(username: String, name: String, password: String): Session =
        post<AuthResponse>(listOf("auth", "register")) {
            encodeToString(RegisterBody(username, name, password))
        }.toSession()

    override suspend fun account(token: String): Account =
        http.json<UserResponse>(listOf("auth", "me"), token).toAccount()

    override suspend fun laundries(token: String): List<Laundry> =
        http.json<List<LaundryResponse>>(listOf("laundries"), token).map { it.toLaundry() }

    override suspend fun laundry(token: String, code: String): Laundry =
        http.json<LaundryResponse>(laundryPath(code), token).toLaundry()

    override suspend fun createLaundry(token: String, draft: LaundryDraft): Laundry =
        post<LaundryResponse>(listOf("laundries"), token) {
            encodeToString(CreateLaundryBody(draft.name, draft.description, draft.capacity))
        }.toLaundry()

    override suspend fun deleteLaundry(token: String, code: String) {
        val result = http.json<DeleteLaundryResponse>(laundryPath(code), token, "DELETE")
        if (!result.ok) throw InvalidApiResponse()
    }

    override suspend fun join(token: String, code: String): Laundry =
        http.json<LaundryResponse>(laundryPath(code, "join"), token, "POST").toLaundry()

    override suspend fun members(token: String, code: String): List<LaundryMember> =
        http.json<List<MemberResponse>>(laundryPath(code, "members"), token)
            .map { LaundryMember(it.userId, it.username, it.displayName, it.role, it.status == "pending") }

    override suspend fun approve(token: String, code: String, userId: Int) {
        http.request(laundryPath(code, "members", userId.toString(), "approve"), token, "POST") { }
    }

    override suspend fun schedule(token: String, code: String): Schedule =
        http.json<ScheduleResponse>(laundryPath(code, "bookings"), token).toSchedule(elapsedRealtime())

    override suspend fun book(token: String, code: String, start: LocalDateTime, minutes: Int, note: String): Booking {
        // FastAPI передаёт местное время прачечной без смещения часового пояса.
        val format = DateTimeFormatter.ISO_LOCAL_DATE_TIME
        val body = BookingBody(start.format(format), start.plusMinutes(minutes.toLong()).format(format), note)
        return post<BookingResponse>(laundryPath(code, "bookings"), token) {
            encodeToString(body)
        }.toBooking()
    }

    override suspend fun cancelBooking(token: String, code: String, bookingId: Int) {
        http.request(laundryPath(code, "bookings", bookingId.toString()), token, "DELETE") { }
    }

    override suspend fun exportSchedule(token: String, code: String): ByteArray =
        http.request(laundryPath(code, "export"), token) { it.bytes() }

    override suspend fun previewImport(token: String, code: String, file: ByteArray): ExcelPreview {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "schedule.xlsx", file.toRequestBody(XLSX.toMediaType()))
            .build()
        return http.upload<ExcelResponse>(laundryPath(code, "import", "parse"), token, body).toPreview()
    }

    override suspend fun applyImport(token: String, code: String, rows: List<ExcelRow>): ExcelPreview =
        post<ExcelResponse>(laundryPath(code, "import", "apply"), token) {
            encodeToString(ExcelApplyBody(rows.map { row ->
                ExcelRowDto(row.bookingId, row.date, row.start, row.end, row.member, row.note, row.skip)
            }, dryRun = false))
        }.toPreview()

    private fun laundryPath(code: String, vararg suffix: String) = listOf("laundries", code) + suffix

    private suspend inline fun <reified Response> post(
        path: List<String>,
        token: String? = null,
        encode: Json.() -> String,
    ): Response = http.json(path, token, method = "POST", payload = http.format.encode())
}

@Serializable
private class LoginBody(val username: String, val password: String)

@Serializable
private class RegisterBody(
    val username: String,
    @SerialName("display_name") val displayName: String,
    val password: String,
)

@Serializable
private class CreateLaundryBody(val name: String, val description: String, val capacity: Int)

@Serializable
private class DeleteLaundryResponse(val ok: Boolean)

@Serializable
private class BookingBody(val start: String, val end: String, val note: String)

@Serializable
private class AuthResponse(val token: String, val user: UserResponse) {
    fun toSession() = Session(token, user.toAccount())
}

@Serializable
private class UserResponse(@SerialName("display_name") val displayName: String) {
    fun toAccount() = Account(displayName)
}

@Serializable
private class LaundryResponse(
    val code: String,
    val name: String,
    val description: String,
    val capacity: Int,
    @SerialName("member_count") val memberCount: Int,
    @SerialName("my_role") val myRole: String?,
    @SerialName("my_status") val myStatus: String?,
) {
    fun toLaundry() = Laundry(
        code, name, description, capacity, memberCount,
        membership = when (myStatus) {
            "active" -> Membership.ACTIVE
            "pending" -> Membership.PENDING
            else -> Membership.NONE
        },
        role = when (myRole) {
            "owner" -> Role.OWNER
            "admin" -> Role.ADMIN
            "member" -> Role.MEMBER
            else -> null
        },
    )
}

@Serializable
private class MemberResponse(
    @SerialName("user_id") val userId: Int,
    val username: String,
    @SerialName("display_name") val displayName: String,
    val status: String,
    val role: String,
)

@Serializable
private class BookingResponse(
    val id: Int,
    val name: String,
    val start: String,
    val end: String,
    val note: String,
    val mine: Boolean,
) {
    fun toBooking() = Booking(id, name, LocalDateTime.parse(start), LocalDateTime.parse(end), note, mine)
}

@Serializable
private class ScheduleResponse(
    @SerialName("date_from") val dateFrom: String,
    @SerialName("date_to") val dateTo: String,
    val now: String,
    val bookings: List<BookingResponse>,
    @SerialName("booking_until") val bookingUntil: String? = null,
    @SerialName("weekly_remaining_minutes") val remaining: Map<String, Int> = emptyMap(),
    @SerialName("my_bookings") val mine: List<BookingResponse>? = null,
) {
    fun toSchedule(receivedAtElapsedMillis: Long): Schedule {
        val serverNow = LocalDateTime.parse(now)
        val firstDay = LocalDate.parse(dateFrom)
        val lastDay = LocalDate.parse(dateTo)
        val lastStart = bookingUntil?.let(LocalDateTime::parse) ?: serverNow.plusDays(7)
        if (firstDay > lastDay || lastDay < serverNow.toLocalDate() || lastStart < serverNow) {
            throw InvalidApiResponse()
        }
        val entries = bookings.map { it.toBooking() }
        return Schedule(
            firstDay,
            lastDay,
            serverNow,
            entries,
            lastStart,
            remaining.mapKeys { LocalDate.parse(it.key) },
            mine?.map { it.toBooking() } ?: entries.filter { it.mine },
            receivedAtElapsedMillis = receivedAtElapsedMillis,
        )
    }
}

internal const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

@Serializable
private class ExcelRowDto(
    @SerialName("booking_id") val bookingId: Int? = null,
    val date: String,
    val start: String,
    val end: String,
    val member: String,
    val note: String = "",
    val skip: Boolean = false,
) {
    fun toRow() = ExcelRow(bookingId, date, start, end, member, note, skip)
}

@Serializable
private class ExcelApplyBody(val rows: List<ExcelRowDto>, @SerialName("dry_run") val dryRun: Boolean)

@Serializable
private class ExcelRowResultDto(val status: String, val message: String)

@Serializable
private class ExcelResponse(
    val rows: List<ExcelRowDto>,
    val results: List<ExcelRowResultDto>,
    val ignored: Int = 0,
    val applied: Boolean = false,
    val created: Int = 0,
    val updated: Int = 0,
) {
    fun toPreview(): ExcelPreview {
        if (rows.size != results.size) throw InvalidApiResponse()
        return ExcelPreview(
            rows.map { it.toRow() }, results.map { ExcelResult(it.status, it.message) }, ignored, applied, created, updated,
        )
    }
}
