package com.catetin.kt

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun AmountField(value: String, label: String, onChange: (String) -> Unit) {
    // papan ketik teks: isian seperti 25rb atau 1,5jt butuh huruf
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        supportingText = { Text(parseAmount(value)?.let { "Terbaca: ${rp(it)}" } ?: "Contoh: 25rb, 25000, atau 1,5jt") })
}

@Composable
fun TxSheet(screen: Screen, editing: Tx?, close: () -> Unit) {
    val data = screen.data
    val locked = editing != null && data.wishes.any { it.txId == editing.id }
    val prefs = screen.store.prefs
    var type by remember { mutableStateOf(editing?.type ?: "out") }
    var amount by remember { mutableStateOf(editing?.let { grouped(it.amount) } ?: "") }
    var cat by remember { mutableStateOf(editing?.cat ?: prefs.getString("cat.out", "") ?: "") }
    var date by remember { mutableStateOf(editing?.date ?: if (screen.today.startsWith(screen.month)) screen.today else screen.month + "-01") }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var error by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf("") }
    var lastMonth by remember { mutableStateOf<String?>(null) }

    val cats = data.cats.filter { it.type == type }
    val chosen = if (cats.any { it.id == cat }) cat else cats.firstOrNull()?.id ?: "lain"
    fun finish() { lastMonth?.let(screen.setMonth); close() }

    fun save(more: Boolean) {
        saved = ""
        val n = parseAmount(amount) ?: run { error = "Isi jumlah lebih dari 0. Contoh: 25rb, 25000, atau 1,5jt."; return }
        // transaksi contoh yang diubah menjadi catatan asli
        val id = editing?.id?.takeUnless { it.startsWith("s-") } ?: newId()
        val t = Tx(id, date, type, n, chosen, note.trim())
        val i = if (editing == null) -1 else data.tx.indexOfFirst { it.id == editing.id }
        screen.update(data.copy(tx = if (i < 0) data.tx + t else data.tx.toMutableList().also { it[i] = t }))
        prefs.edit().putString("cat.$type", t.cat).apply()
        if (more) {
            lastMonth = date.substring(0, 7); amount = ""; note = ""; error = ""; saved = "${rp(n)} tersimpan."
        } else {
            screen.setMonth(date.substring(0, 7)); close(); screen.toast("${rp(n)} tersimpan.", null)
        }
    }

    ModalBottomSheet(onDismissRequest = { finish() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Title(if (editing == null) "Catat transaksi" else "Ubah transaksi")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("out" to "Pengeluaran", "in" to "Pemasukan").forEachIndexed { i, (id, label) ->
                    SegmentedButton(type == id, { type = id; cat = prefs.getString("cat.$id", "") ?: "" },
                        SegmentedButtonDefaults.itemShape(i, 2), enabled = !(locked && id == "in")) { Text(label) }
                }
            }
            if (locked) Muted("Ini pembelian dari wishlist, jadi jenisnya tetap Pengeluaran. Untuk membatalkan, pakai \"Batalkan pembelian\" di menu Wishlist.")
            AmountField(amount, "Jumlah (Rp)") { amount = it; error = ""; saved = "" }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10_000L, 20_000L, 50_000L, 100_000L).forEach { v -> AssistChip({ amount = grouped(v); error = "" }, { Text(short(v)) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice("Kategori", chosen, cats.map { it.id to it.name }, Modifier.weight(1f)) { cat = it }
                DateField("Tanggal", date, Modifier.weight(1f)) { date = it }
            }
            OutlinedTextField(note, { note = it.take(120) }, Modifier.fillMaxWidth(), label = { Text("Catatan (opsional)") }, singleLine = true)
            if (error.isNotEmpty()) Text(error, color = extra.expense)
            if (saved.isNotEmpty()) Text(saved, color = extra.income)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (editing != null) OutlinedButton({
                    screen.update(data.copy(tx = data.tx.filterNot { it.id == editing.id }))
                    close()
                    screen.toast("Transaksi dihapus.") {
                        val now = screen.store.data
                        if (now.tx.none { it.id == editing.id }) screen.update(now.copy(tx = now.tx + editing))
                    }
                }) { Text("Hapus", color = extra.expense) }
                else OutlinedButton({ save(true) }) { Text("Simpan & lanjut") }
                Button({ save(false) }, Modifier.weight(1f)) { Text("Simpan") }
            }
        }
    }
}
