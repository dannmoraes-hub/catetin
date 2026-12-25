package com.catetin.kt

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun budgetsPage(screen: Screen): LazyListScope.() -> Unit = {
    val data = screen.data
    val spent = summarize(data.tx, screen.month).byCat.toMap()
    item {
        Panel {
            Title("Anggaran bulanan")
            Muted("Batas berlaku untuk setiap bulan. Ketuk tombol di kanan untuk mengisi atau mengubahnya.")
            data.cats.filter { it.type == "out" }.forEach { BudgetRow(screen, it, spent[it.id] ?: 0) }
        }
    }
    item { Categories(screen) }
}

@Composable
private fun BudgetRow(screen: Screen, c: Cat, used: Long) {
    val limit = screen.data.budgets[c.id]
    var editing by remember { mutableStateOf(false) }
    val status = limit?.let { budgetStatus(used, it) }
    val color = when (status) { "lewat" -> extra.expense; "hampir" -> androidx.compose.ui.graphics.Color(0xFFB57200); "aman" -> extra.income; else -> extra.muted }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(c.name, fontWeight = FontWeight.Bold)
            val label = mapOf("aman" to "Aman", "hampir" to "Hampir habis", "lewat" to "Lewat batas")[status]
            Text(if (limit == null) "Terpakai ${rp(used)}" else "$label: ${rp(used)} dari ${rp(limit)}", color = color, fontSize = 13.sp)
        }
        TextButton({ editing = true }) { Text(if (limit == null) "Atur" else "Ubah") }
    }
    if (limit != null) Bar(used.toFloat() / limit, color)
    if (editing) TextDialog("Batas anggaran " + c.name, limit?.let(::grouped) ?: "", "Kosongkan untuk tanpa batas", { editing = false }) { raw ->
        val n = parseAmount(raw)
        val budgets = screen.data.budgets
        when {
            raw.isBlank() || raw == "0" -> screen.update(screen.data.copy(budgets = budgets - c.id))
            n != null -> screen.update(screen.data.copy(budgets = budgets + (c.id to n)))
            else -> { screen.toast("Angka tidak dikenali. Contoh: 500rb atau 1,5jt.", null); return@TextDialog }
        }
        screen.toast("Anggaran ${c.name} disimpan.", null)
    }
}

@Composable
fun TextDialog(title: String, initial: String, hint: String, close: () -> Unit, save: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    fun submit() { close(); save(value.trim()) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            OutlinedTextField(value, { value = it.take(24) }, singleLine = true, supportingText = { Text(hint) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }))
        },
        confirmButton = { Button({ submit() }) { Text("Simpan") } },
        dismissButton = { TextButton(close) { Text("Batal") } },
    )
}

@Composable
private fun Categories(screen: Screen) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("out") }
    var renaming by remember { mutableStateOf<Cat?>(null) }
    Panel {
        Title("Kategori")
        screen.data.cats.forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(c.name); Muted(if (c.type == "in") "Masuk" else "Keluar") }
                IconButton({ renaming = c }) { Icon(Icons.Default.Edit, "Ubah nama " + c.name) }
                IconButton({
                    val d = screen.data
                    when {
                        d.tx.any { it.cat == c.id } -> screen.toast("Kategori ini masih dipakai transaksi, jadi tidak bisa dihapus.", null)
                        d.cats.count { it.type == c.type } < 2 -> screen.toast("Sisakan minimal satu kategori per jenis.", null)
                        else -> screen.update(d.copy(cats = d.cats - c, budgets = d.budgets - c.id))
                    }
                }) { Icon(Icons.Default.Delete, "Hapus kategori " + c.name, tint = extra.expense) }
            }
        }
        OutlinedTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), label = { Text("Nama kategori baru") }, singleLine = true)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Choice("Jenis", type, listOf("out" to "Keluar", "in" to "Masuk"), Modifier.weight(1f)) { type = it }
            Button({
                val d = screen.data
                val n = name.trim()
                if (n.isEmpty()) return@Button
                if (d.cats.any { it.type == type && it.name.equals(n, true) }) screen.toast("Kategori itu sudah ada.", null)
                else { screen.update(d.copy(cats = d.cats + Cat(newId(), n, type))); name = "" }
            }) { Text("Tambah") }
        }
    }
    renaming?.let { c ->
        TextDialog("Ubah nama kategori", c.name, "Maksimal 24 huruf", { renaming = null }) { n ->
            if (n.isNotEmpty()) screen.update(screen.data.copy(cats = screen.data.cats.map { if (it.id == c.id) it.copy(name = n) else it }))
        }
    }
}
