package ru.laundrybooking.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import ru.laundrybooking.data.XLSX
import ru.laundrybooking.domain.ExcelPreview

@Composable
internal fun ExcelImportScreen(preview: ExcelPreview?, busy: Boolean, model: LaundryViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            model.previewImport {
                val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Missing file")
                stream.use { it.readImportFile() }
            }
        }
    }

    val (blocked, canApply) = remember(preview) {
        val selected = preview?.results.orEmpty().filterIndexed { index, _ ->
            preview?.rows?.get(index)?.skip == false
        }
        val hasErrors = selected.any { it.status == "error" || it.status == "conflict" }
        hasErrors to (!hasErrors && selected.any { it.status != "unchanged" })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { picker.launch(arrayOf(XLSX)) }, enabled = !busy) {
                    Text(if (preview == null) "Выбрать файл .xlsx" else "Выбрать другой файл")
                }
                if (preview == null) {
                    Text("Перед импортом можно проверить строки и выбрать, какие из них добавить.")
                } else {
                    Text("Предпросмотр · строк в файле: ${preview.rows.size}")
                    if (preview.ignored > 0) Text("Вне окна расписания: ${preview.ignored}")
                    if (blocked) {
                        Text(
                            "Сними отметки со строк с ошибками и конфликтами или исправь файл.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(onClick = model::applyImport, enabled = !busy && canApply) {
                        Text("Применить импорт")
                    }
                }
            }
        }
        if (preview != null) {
            itemsIndexed(preview.rows) { index, row ->
                val result = preview.results[index]
                val colors = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = colors.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .toggleable(
                                value = !row.skip,
                                enabled = !busy,
                                role = Role.Checkbox,
                                onValueChange = { model.setImportRowSkipped(index, !it) },
                            )
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = !row.skip, onCheckedChange = null, enabled = !busy)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(row.member, style = MaterialTheme.typography.titleSmall)
                            Text("${row.date} · ${row.start}–${row.end}")
                            val label = when {
                                row.skip -> "Пропущена"
                                result.status == "skipped" -> "Будет перепроверена"
                                else -> result.message
                            }
                            Text(
                                label,
                                color = if (!row.skip && result.status in listOf("error", "conflict")) {
                                    colors.error
                                } else colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun InputStream.readImportFile(): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (output.size() <= MAX_EXCEL_BYTES) {
        val count = read(buffer, 0, minOf(buffer.size, MAX_EXCEL_BYTES + 1 - output.size()))
        if (count < 0) break
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
