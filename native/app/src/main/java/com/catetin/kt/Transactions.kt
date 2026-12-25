package com.catetin.kt

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class Filters {
    var q by mutableStateOf("")
    var period by mutableStateOf("month")
    var type by mutableStateOf("")
    var cat by mutableStateOf("")
    var sort by mutableStateOf("date-desc")
}

private val filters = Filters()

fun transactionsPage(screen: Screen): LazyListScope.() -> Unit = {
    val data = screen.data
    val rows = filterSort(
        data.tx, month = if (filters.period == "month") screen.month else "", type = filters.type,
        cat = if (data.cats.any { it.id == filters.cat }) filters.cat else "", q = filters.q, sort = filters.sort,
        names = data.cats.associate { it.id to it.name },
    )
    item {
        Panel {
            Title("Sortir transaksi")
            OutlinedTextField(filters.q, { filters.q = it }, Modifier.fillMaxWidth(), label = { Text("Cari catatan atau kategori") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice("Periode", filters.period, listOf("month" to "Bulan terpilih", "all" to "Semua waktu"), Modifier.weight(1f)) { filters.period = it }
                Choice("Jenis", filters.type, listOf("" to "Semua", "out" to "Keluar", "in" to "Masuk"), Modifier.weight(1f)) { filters.type = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice("Kategori", filters.cat, listOf("" to "Semua") + data.cats.map { it.id to it.name }, Modifier.weight(1f)) { filters.cat = it }
                Choice("Urutkan", filters.sort, listOf("date-desc" to "Terbaru", "date-asc" to "Terlama", "amount-desc" to "Terbesar", "amount-asc" to "Terkecil"), Modifier.weight(1f)) { filters.sort = it }
            }
        }
    }
    item {
        Column {
            Text("${rows.size} transaksi", fontWeight = FontWeight.Bold)
            Muted("+${rp(rows.filter { it.type == "in" }.sumOf { it.amount })}  /  -${rp(rows.filter { it.type == "out" }.sumOf { it.amount })}")
        }
    }
    if (rows.isEmpty()) item { Muted("Tidak ada transaksi yang cocok.") }
    val byDate = filters.sort.startsWith("date")
    items(rows.size, key = { rows[it].id + "#" + it }) { i ->
        val t = rows[i]
        Column {
            if (byDate && (i == 0 || rows[i - 1].date != t.date))
                Text(dayName(t.date), color = extra.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
            TxRow(data, t, !byDate) { screen.openTx(t) }
        }
    }
}
