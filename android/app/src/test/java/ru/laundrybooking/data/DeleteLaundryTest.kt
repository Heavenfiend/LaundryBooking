package ru.laundrybooking.data

import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.laundrybooking.domain.ApiHttpError
import ru.laundrybooking.domain.Laundry
import ru.laundrybooking.domain.InvalidApiResponse
import ru.laundrybooking.domain.Membership
import ru.laundrybooking.domain.Role

class DeleteLaundryTest {
    @Test
    fun onlyActiveOwnerCanSeeDeleteAction() {
        val own = Laundry("ABC234", "Стиралка", "", 10, 3, Membership.ACTIVE, Role.OWNER)
        assertTrue(own.canDelete)
        assertFalse(own.copy(role = Role.ADMIN).canDelete)
        assertFalse(own.copy(role = Role.MEMBER).canDelete)
        assertFalse(own.copy(membership = Membership.PENDING).canDelete)
        assertFalse(own.copy(membership = Membership.NONE, role = null).canDelete)
    }

    @Test
    fun sendsAuthenticatedDeleteToExistingRoute() {
        val request = AtomicReference<List<String>>()
        withServer(200, """{"ok":true}""", request) { api ->
            runBlocking { api.deleteLaundry("local-test-token", "ABC234") }
        }
        assertEquals(listOf("DELETE", "/api/laundries/ABC234", "Bearer local-test-token"), request.get())
    }

    @Test
    fun keepsServerDenialAsAnError() {
        withServer(403, """{"detail":"Только создатель"}""") { api ->
            val error = runCatching {
                runBlocking { api.deleteLaundry("local-test-token", "ABC234") }
            }.exceptionOrNull() as ApiHttpError
            assertEquals(403, error.status)
            assertEquals("Только создатель", error.message)
        }
    }

    @Test
    fun unsuccessfulBodyCannotBeTreatedAsDeletion() {
        withServer(200, """{"ok":false}""") { api ->
            val result = runCatching { runBlocking { api.deleteLaundry("local-test-token", "ABC234") } }
            assertTrue(result.exceptionOrNull() is InvalidApiResponse)
        }
    }

    @Test
    fun rejectsScheduleThatWouldCreateAnInvertedVisibleDateRange() {
        withServer(200, """{"date_from":"2026-12-19","date_to":"2026-12-18","now":"2026-12-19T12:00:00","bookings":[]}""") { api ->
            val result = runCatching { runBlocking { api.schedule("local-test-token", "ABC234") } }
            assertTrue(result.exceptionOrNull() is InvalidApiResponse)
        }
    }

    @Test
    fun acceptsValidEmptyScheduleAndAnchorsTimeAtReceipt() {
        withServer(200, """{"date_from":"2026-12-17","date_to":"2026-12-26","now":"2026-12-19T12:00:00","bookings":[]}""") { api ->
            val schedule = runBlocking { api.schedule("local-test-token", "ABC234") }
            assertTrue(schedule.personalBookings.isEmpty())
            assertEquals(schedule.now.plusMinutes(1), schedule.currentTime(61_000L))
        }
    }

    private fun withServer(
        status: Int,
        json: String,
        request: AtomicReference<List<String>> = AtomicReference(),
        block: (LaundryApiAdapter) -> Unit,
    ) {
        val executor = Executors.newSingleThreadExecutor()
        try {
            ServerSocket().use { server ->
                server.bind(InetSocketAddress("127.0.0.1", 0))
                server.soTimeout = 5_000
                val handled = executor.submit {
                    server.accept().use { socket ->
                        socket.soTimeout = 5_000
                        val input = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
                        val (method, path) = input.readLine().split(" ", limit = 3)
                        val headers = generateSequence(input::readLine).takeWhile { it.isNotEmpty() }.toList()
                        val auth = headers.firstOrNull { it.startsWith("Authorization:", ignoreCase = true) }
                            ?.substringAfter(':')?.trim().orEmpty()
                        request.set(listOf(method, path, auth))
                        val payload = json.toByteArray(Charsets.UTF_8)
                        val reason = if (status == 200) "OK" else "Forbidden"
                        val response = "HTTP/1.1 $status $reason\r\n" +
                            "Content-Type: application/json; charset=UTF-8\r\n" +
                            "Content-Length: ${payload.size}\r\nConnection: close\r\n\r\n"
                        socket.getOutputStream().apply {
                            write(response.toByteArray(Charsets.US_ASCII))
                            write(payload)
                            flush()
                        }
                    }
                }
                block(LaundryApiAdapter(FastApiTransport("http://127.0.0.1:${server.localPort}"), elapsedRealtime = { 1_000L }))
                handled.get(5, TimeUnit.SECONDS)
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
