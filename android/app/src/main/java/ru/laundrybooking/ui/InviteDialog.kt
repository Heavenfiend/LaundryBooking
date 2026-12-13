package ru.laundrybooking.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.laundrybooking.domain.Invitation

@Composable
internal fun InviteDialog(code: String, dismiss: () -> Unit) {
    val context = LocalContext.current
    val link = Invitation.link(code)
    val qr by produceState<ImageBitmap?>(null, link) {
        value = withContext(Dispatchers.Default) { qrBitmap(link).asImageBitmap() }
    }
    var copied by remember(link) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Приглашение", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(192.dp), contentAlignment = Alignment.Center) {
                    val bitmap = qr
                    if (bitmap == null) CircularProgressIndicator()
                    else Image(bitmap, contentDescription = "QR-код приглашения", modifier = Modifier.size(192.dp))
                }
                SelectionContainer { Text("ID $code", style = MaterialTheme.typography.titleMedium) }
                Text("Отсканируйте QR-код или введите ID в приложении.", textAlign = TextAlign.Center)
                TextButton(onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText("Приглашение LaundryBooking", link))
                    copied = true
                }) { Text(if (copied) "Ссылка скопирована" else "Копировать ссылку") }
            }
        },
        confirmButton = {
            Button(onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Прачечная $code в LaundryBooking\n$link")
                }
                context.startActivity(Intent.createChooser(share, null))
            }) { Text("Отправить") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Закрыть") } },
    )
}

private fun qrBitmap(link: String): Bitmap {
    val size = 240
    val encoded = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size) { offset ->
        if (encoded[offset % size, offset / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
