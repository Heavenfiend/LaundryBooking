package ru.laundrybooking.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import ru.laundrybooking.R
import ru.laundrybooking.data.XLSX
import ru.laundrybooking.domain.Booking
import ru.laundrybooking.domain.Laundry
import ru.laundrybooking.domain.Membership

private val LightColors = lightColorScheme(
    primary = Color(0xFFA23C00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAC5),
    onPrimaryContainer = Color(0xFF391500),
    secondary = Color(0xFF64574E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1E8E1),
    onSecondaryContainer = Color(0xFF322821),
    tertiary = Color(0xFF6C5A3D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF4E7CE),
    onTertiaryContainer = Color(0xFF342713),
    background = Color(0xFFFAF8F5),
    surface = Color(0xFFFAF8F5),
    surfaceTint = Color(0xFFA23C00),
    surfaceBright = Color(0xFFFAF8F5),
    surfaceDim = Color(0xFFDCD7D2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F0EC),
    surfaceContainer = Color(0xFFEEEAE5),
    surfaceContainerHigh = Color(0xFFE8E3DE),
    surfaceContainerHighest = Color(0xFFE2DDD8),
    onBackground = Color(0xFF211D1B),
    onSurface = Color(0xFF211D1B),
    onSurfaceVariant = Color(0xFF534A44),
    outline = Color(0xFF786C64),
    outlineVariant = Color(0xFFD3C9C1),
    surfaceVariant = Color(0xFFEEE5DD),
    inverseSurface = Color(0xFF332E2A),
    inverseOnSurface = Color(0xFFF7F1EC),
    inversePrimary = Color(0xFFFFB487),
    primaryFixed = Color(0xFFFFDAC5),
    primaryFixedDim = Color(0xFFFFB487),
    onPrimaryFixed = Color(0xFF391500),
    onPrimaryFixedVariant = Color(0xFF783100),
    secondaryFixed = Color(0xFFF1E8E1),
    secondaryFixedDim = Color(0xFFD4C1B5),
    onSecondaryFixed = Color(0xFF322821),
    onSecondaryFixedVariant = Color(0xFF4A3D34),
    tertiaryFixed = Color(0xFFF4E7CE),
    tertiaryFixedDim = Color(0xFFEBD0A5),
    onTertiaryFixed = Color(0xFF342713),
    onTertiaryFixedVariant = Color(0xFF514228),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF9D59),
    onPrimary = Color(0xFF291300),
    primaryContainer = Color(0xFF593018),
    onPrimaryContainer = Color(0xFFFFDDC7),
    secondary = Color(0xFFD4C1B5),
    onSecondary = Color(0xFF352A23),
    secondaryContainer = Color(0xFF36302C),
    onSecondaryContainer = Color(0xFFF5E9E0),
    tertiary = Color(0xFFEBD0A5),
    onTertiary = Color(0xFF382B17),
    tertiaryContainer = Color(0xFF463826),
    onTertiaryContainer = Color(0xFFFFE5BF),
    background = Color(0xFF131312),
    surface = Color(0xFF131312),
    surfaceTint = Color(0xFFFF9D59),
    surfaceBright = Color(0xFF393531),
    surfaceDim = Color(0xFF131312),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1C1B19),
    surfaceContainer = Color(0xFF24221F),
    surfaceContainerHigh = Color(0xFF2B2825),
    surfaceContainerHighest = Color(0xFF36322E),
    onBackground = Color(0xFFF6EFE8),
    onSurface = Color(0xFFF6EFE8),
    onSurfaceVariant = Color(0xFFD3C8BF),
    outline = Color(0xFF998C82),
    outlineVariant = Color(0xFF544B44),
    surfaceVariant = Color(0xFF423A34),
    inverseSurface = Color(0xFFF2E9E2),
    inverseOnSurface = Color(0xFF332E2A),
    inversePrimary = Color(0xFFA23C00),
    primaryFixed = Color(0xFFFFDAC5),
    primaryFixedDim = Color(0xFFFFB487),
    onPrimaryFixed = Color(0xFF391500),
    onPrimaryFixedVariant = Color(0xFF783100),
    secondaryFixed = Color(0xFFF1E8E1),
    secondaryFixedDim = Color(0xFFD4C1B5),
    onSecondaryFixed = Color(0xFF322821),
    onSecondaryFixedVariant = Color(0xFF4A3D34),
    tertiaryFixed = Color(0xFFF4E7CE),
    tertiaryFixedDim = Color(0xFFEBD0A5),
    onTertiaryFixed = Color(0xFF342713),
    onTertiaryFixedVariant = Color(0xFF514228),
)

@Composable
internal fun LaundryTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

@Composable
internal fun LaundryApp(
    model: LaundryViewModel,
    theme: ThemeMode,
    bookingConfirmed: (Booking) -> Unit,
    selectTheme: (ThemeMode) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var inviteCode by rememberSaveable { mutableStateOf<String?>(null) }
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(XLSX),
    ) { uri ->
        model.finishExcel(uri?.let { destination ->
            { bytes ->
                val output = context.contentResolver.openOutputStream(destination, "wt")
                    ?: throw IOException("Document provider did not open an output stream")
                output.use { it.write(bytes) }
            }
        })
    }
    LaunchedEffect(state.bookingConfirmation) {
        state.bookingConfirmation?.let {
            model.bookingConfirmationShown()
            bookingConfirmed(it)
        }
    }
    LaunchedEffect(state.exportFilename, state.busy) {
        val filename = state.exportFilename
        if (filename != null && !state.busy) {
            model.excelPickerOpened()
            exportPicker.launch(filename)
        }
    }
    BackHandler(enabled = state.auth is AuthState.SignedIn && state.page != Page.Home) {
        if (!state.busy) model.backToHome()
    }

    Scaffold(topBar = {
        if (state.auth is AuthState.SignedIn) {
            LaundryTopBar(
                page = state.page,
                busy = state.busy,
                back = model::backToHome,
                refresh = model::refresh,
                openSettings = model::openSettings,
                share = { code -> inviteCode = code },
                deleteLaundry = model::deleteLaundry,
            )
        }
    }) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                Column(Modifier.fillMaxWidth().animateContentSize(tween(180))) {
                    state.error?.let { Feedback(it, isError = true, dismiss = model::clearFeedback) }
                    state.notice?.let { Feedback(it, isError = false, dismiss = model::clearFeedback) }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (val auth = state.auth) {
                        AuthState.Restoring -> Loading()
                        AuthState.RetryRestore -> if (state.busy) Loading() else RestoreSession(model)
                        AuthState.SignedOut -> AuthScreen(state.busy, model, theme, selectTheme)
                        is AuthState.SignedIn -> when (val page = state.page) {
                            Page.Home -> HomeScreen(auth.account, state.laundries, state.busy, model)
                            Page.Settings -> SettingsScreen(
                                auth.account, theme, selectTheme, state.busy, model::logout,
                            )
                            Page.Create -> CreateLaundryScreen(state.busy, model::create)
                            Page.Find -> FindLaundryScreen(state.busy, model::find)
                            is Page.Details -> key(page.laundry.code) {
                                LaundryDetailsScreen(page, state.busy, model)
                            }
                        }
                    }
                }
            }
            if (state.busy && state.auth is AuthState.SignedIn) {
                LinearProgressIndicator(Modifier.widthIn(max = 620.dp).fillMaxWidth())
            }
        }
    }
    inviteCode?.let { code -> InviteDialog(code) { inviteCode = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LaundryTopBar(
    page: Page,
    busy: Boolean,
    back: () -> Unit,
    refresh: () -> Unit,
    openSettings: () -> Unit,
    share: (String) -> Unit,
    deleteLaundry: (String) -> Unit,
) {
    TopAppBar(
        title = {
            when (page) {
                Page.Home -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LaundryLogo(Modifier.size(32.dp))
                    Text("LaundryBooking", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Page.Settings -> Text("Настройки")
                Page.Create -> Text("Новая прачечная")
                Page.Find -> Text("Поиск прачечной")
                is Page.Details -> Text("Прачечная")
            }
        },
        navigationIcon = {
            if (page != Page.Home) {
                IconButton(onClick = back, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
            }
        },
        actions = {
            if (page is Page.Details) {
                IconButton(onClick = { share(page.laundry.code) }, enabled = !busy) {
                    Icon(Icons.Default.Share, contentDescription = "Поделиться прачечной")
                }
            }
            if (page == Page.Home || (page is Page.Details && page.laundry.membership == Membership.ACTIVE)) {
                IconButton(onClick = refresh, enabled = !busy) {
                    Icon(Icons.Default.Refresh, contentDescription = "Обновить")
                }
            }
            if (page is Page.Details && page.laundry.canDelete) {
                key(page.laundry.code) {
                    LaundryOwnerMenu(page.laundry, busy) { deleteLaundry(page.laundry.code) }
                }
            }
            if (page == Page.Home) {
                IconButton(onClick = openSettings, enabled = !busy) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки")
                }
            }
        },
    )
}

@Composable
private fun LaundryOwnerMenu(laundry: Laundry, busy: Boolean, delete: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        IconButton(onClick = { expanded = true }, enabled = !busy) {
            Icon(Icons.Default.MoreVert, contentDescription = "Управление стиралкой")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Удалить стиралку", color = colors.error) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = colors.error) },
                enabled = !busy,
                onClick = {
                    expanded = false
                    confirmDelete = true
                },
            )
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить стиралку?") },
            text = {
                Text("«${laundry.name}» исчезнет у всех участников вместе со всеми бронями. Отменить удаление нельзя.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        delete()
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError),
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
internal fun LaundryLogo(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.ic_laundry), contentDescription = null, modifier = modifier)
}

@Composable
internal fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun RestoreSession(model: LaundryViewModel) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Восстановление сеанса", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = model::restoreSession) { Text("Повторить") }
        TextButton(onClick = model::logout) { Text("Войти заново") }
    }
}

@Composable
private fun Feedback(message: String, isError: Boolean, dismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (isError) colors.errorContainer else colors.primaryContainer,
        contentColor = if (isError) colors.onErrorContainer else colors.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(message, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            IconButton(onClick = dismiss) {
                Icon(Icons.Default.Close, contentDescription = "Закрыть сообщение")
            }
        }
    }
}
