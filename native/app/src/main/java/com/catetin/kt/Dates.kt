package com.catetin.kt

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun DateField(label: String, value: String, modifier: Modifier = Modifier, clearable: Boolean = false, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Column(modifier) {
        Muted(label)
        OutlinedButton({ open = true }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Text(if (value.isEmpty()) "Pilih tanggal" else value.split("-").reversed().joinToString("/"), Modifier.weight(1f))
            Icon(Icons.Default.DateRange, null)
        }
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(value.ifEmpty { todayString() }).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            yearRange = 2000..2100,
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                if (clearable) TextButton({ onPick(""); open = false }) { Text("Kosongkan") }
                else TextButton({ open = false }) { Text("Batal") }
            },
        ) { DatePicker(state) }
    }
}
