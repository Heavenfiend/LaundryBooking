package ru.laundrybooking.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import ru.laundrybooking.BuildConfig

@Composable
internal fun ServerAddressDialog(current: String, dismiss: () -> Unit, save: (String) -> Unit) {
    var address by rememberSaveable(current) { mutableStateOf(current) }
    var showError by rememberSaveable(current) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Адрес сервера") },
        text = {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it; showError = false },
                label = { Text("URL без /api") },
                supportingText = {
                    Text(if (showError) "Проверь URL и укажи допустимый протокол"
                    else if (BuildConfig.DEBUG) "Например, http://192.168.0.101:8000"
                    else "Укажи HTTPS-адрес сервера")
                },
                singleLine = true,
                isError = showError,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = {
                val url = normalizeServerAddress(address, BuildConfig.DEBUG)
                if (url == null) showError = true else save(url)
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } },
    )
}

internal fun normalizeServerAddress(value: String, allowHttp: Boolean): String? {
    val url = value.trim().toHttpUrlOrNull() ?: return null
    if ((!allowHttp && !url.isHttps) || url.username.isNotEmpty() || url.password.isNotEmpty() ||
        url.query != null || url.fragment != null || url.pathSegments.lastOrNull { it.isNotBlank() } == "api"
    ) return null
    return url.toString().trimEnd('/')
}
