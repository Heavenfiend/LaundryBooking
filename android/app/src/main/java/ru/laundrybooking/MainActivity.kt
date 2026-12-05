package ru.laundrybooking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.laundrybooking.data.FastApiTransport
import ru.laundrybooking.data.LaundryApiAdapter
import ru.laundrybooking.data.SessionStore
import ru.laundrybooking.domain.Booking
import ru.laundrybooking.ui.LaundryApp
import ru.laundrybooking.ui.LaundryTheme
import ru.laundrybooking.ui.LaundryViewModel
import ru.laundrybooking.ui.ThemeMode
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val connectionPreferences by lazy { getSharedPreferences("laundry_connection", MODE_PRIVATE) }

    private fun savedServer(): String = connectionPreferences.getString("server", null) ?: BuildConfig.API_URL

    private var pendingNotification: Booking? = null
    private val requestNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        pendingNotification?.let { if (allowed) notifyBooking(it) }
        pendingNotification = null
    }

    private val model: LaundryViewModel by viewModels {
        viewModelFactory {
            initializer {
                val url = savedServer()
                LaundryViewModel(
                    LaundryApiAdapter(FastApiTransport(url)),
                    SessionStore(applicationContext, url),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openInvite(intent)
        enableEdgeToEdge()
        val preferences = getSharedPreferences("laundry_appearance", MODE_PRIVATE)
        setContent {
            var server by remember { mutableStateOf(savedServer()) }
            var theme by remember {
                val saved = preferences.getString("theme", null)
                mutableStateOf(ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM)
            }
            val dark = when (theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            LaundryTheme(dark) {
                LaundryApp(
                    model,
                    theme,
                    server,
                    bookingConfirmed = ::onBookingConfirmed,
                    changeServer = { url ->
                        if (url != server && !model.state.value.busy) {
                            model.changeServer(LaundryApiAdapter(FastApiTransport(url)), SessionStore(applicationContext, url))
                            server = url
                            connectionPreferences.edit().putString("server", url).apply()
                        }
                    },
                ) { selected ->
                    theme = selected
                    preferences.edit().putString("theme", selected.name).apply()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openInvite(intent)
    }

    private fun openInvite(intent: Intent) {
        val uri = intent.data ?: return
        if (intent.action != Intent.ACTION_VIEW || uri.scheme != "laundrybooking" || uri.host != "join") return
        uri.pathSegments.singleOrNull()?.let(model::receiveInvitation)
    }

    private fun onBookingConfirmed(booking: Booking) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            notifyBooking(booking)
            return
        }

        val preferences = getSharedPreferences("laundry_appearance", MODE_PRIVATE)
        if (!preferences.getBoolean("asked_booking_notifications", false)) {
            pendingNotification = booking
            preferences.edit().putBoolean("asked_booking_notifications", true).apply()
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun notifyBooking(booking: Booking) {
        val manager = getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val channel = "confirmed_bookings"
        manager.createNotificationChannel(NotificationChannel(channel, "Подтверждения броней", NotificationManager.IMPORTANCE_DEFAULT))
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val whenBooked = booking.start.format(DateTimeFormatter.ofPattern("d MMMM, HH:mm", Locale.forLanguageTag("ru")))
        val notification = Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_booking_notification)
            .setContentTitle("Бронь подтверждена")
            .setContentText(whenBooked)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        manager.notify(booking.id, notification)
    }
}
