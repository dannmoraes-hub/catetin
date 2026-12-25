package com.catetin.kt

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PRIORITY = listOf("Prioritas tinggi", "Prioritas sedang", "Prioritas rendah")

fun wishlistPage(screen: Screen): LazyListScope.() -> Unit = {
    val data = screen.data
    val active = openWishes(data, screen.today)
    val done = data.wishes.filter { bought(it, data.tx) != null }
    item {
        var adding by remember { mutableStateOf(false) }
        Panel(color = Forest) {
            Text("Total tabungan wishlist", color = Color(0xFFB9D3C8), fontSize = 14.sp)
            Text(rp(active.sumOf { wishInfo(it, screen.today).saved }), color = Lime, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            val need = active.sumOf { wishInfo(it, screen.today).remaining }
            Text(if (active.isEmpty()) "Belum ada target." else "${active.size} barang, kurang ${rp(need)} lagi", color = Color(0xFFB9D3C8))
        }
        Muted("Menabung di sini hanya menyisihkan saldo. Pengeluaran baru tercatat saat barang dibeli.", Modifier.padding(vertical = 10.dp))
        Button({ adding = true }) { Text("Tambah barang impian") }
        if (adding) WishDialog(screen, null) { adding = false }
    }
    if (data.wishes.isEmpty()) item { Muted("Tambahkan barang yang ingin dibeli, lalu cicil tabungannya.") }
    items((active + done), key = { it.id }) { WishCard(screen, it) }
}

@Composable
private fun WishCard(screen: Screen, w: Wish) {
    val data = screen.data
    val buy = bought(w, data.tx)
    val info = wishInfo(w, screen.today)
    val pct = if (buy != null) 100 else info.pct
    var money by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }

    fun remove() {
        screen.update(screen.data.copy(wishes = screen.data.wishes.filterNot { it.id == w.id }))
        screen.toast("Dihapus dari wishlist.") { screen.update(screen.store.data.copy(wishes = screen.store.data.wishes + w)) }
    }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { pct / 100f }, modifier = Modifier.size(68.dp), strokeWidth = 7.dp, trackColor = extra.soft, gapSize = 0.dp)
                Text("$pct%", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(w.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Muted(PRIORITY[w.prio - 1])
                Muted(if (buy != null) "Harga ${rp(w.price)}" else "${rp(info.saved)} dari ${rp(w.price)}")
            }
        }
        Muted(
            when {
                buy != null -> "Sudah dibeli ${dayName(buy.date)} seharga ${rp(buy.amount)}."
                info.remaining == 0L -> "Dana cukup, siap dibeli."
                info.overdue -> "Target terlewat. Kurang ${rp(info.remaining)}."
                info.perMonth > 0 -> "Sisihkan ${rp(info.perMonth)} per bulan sampai ${monthName(w.due.substring(0, 7))}."
                else -> "Kurang ${rp(info.remaining)} lagi."
            },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (buy != null) {
                OutlinedButton({
                    screen.update(data.copy(tx = data.tx.filterNot { it.id == w.txId }, wishes = data.wishes.map { if (it.id == w.id) it.copy(txId = "") else it }))
                    screen.toast("Pembelian dibatalkan, tabungan kembali.", null)
                }) { Text("Batalkan pembelian") }
                TextButton({ remove() }) { Text("Hapus", color = extra.expense) }
            } else {
                if (info.remaining > 0) Button({ money = "save" }) { Text("Nabung") } else Button({ money = "buy" }) { Text("Beli") }
                if (info.saved > 0) OutlinedButton({ money = "take" }) { Text("Ambil") }
                if (info.remaining > 0) OutlinedButton({ money = "buy" }) { Text("Beli") }
                TextButton({ editing = true }) { Text("Ubah") }
            }
        }
    }
    money?.let { mode -> MoneyDialog(screen, w, mode) { money = null } }
    if (editing) WishDialog(screen, w, onRemove = { editing = false; remove() }) { editing = false }
}

@Composable
private fun MoneyDialog(screen: Screen, w: Wish, mode: String, close: () -> Unit) {
    val info = wishInfo(w, screen.today)
    var amount by remember { mutableStateOf(if (mode == "buy") grouped(w.price) else "") }
    var error by remember { mutableStateOf("") }
    var celebrate by remember { mutableStateOf<Long?>(null) }

    celebrate?.let { Party(w.name, it, close); return }

    val title = mapOf("save" to "Nabung: ", "take" to "Ambil tabungan: ", "buy" to "Beli: ").getValue(mode) + w.name
    val text = when (mode) {
        "save" -> "Kurang ${rp(info.remaining)} lagi."
        "take" -> "Terkumpul ${rp(info.saved)}."
        else -> "Harga sebenarnya akan dicatat sebagai pengeluaran hari ini. Terkumpul ${rp(info.saved)}."
    }

    fun submit() {
        val n = parseAmount(amount) ?: run { error = "Isi jumlah lebih dari 0, misalnya 100rb."; return }
        if (mode == "save" && n > info.remaining) { error = "Melebihi kekurangan (${rp(info.remaining)})."; return }
        if (mode == "take" && n > info.saved) { error = "Melebihi tabungan (${rp(info.saved)})."; return }
        val data = screen.data
        val id = if (w.id.startsWith("s-")) newId() else w.id
        if (mode == "buy") {
            val outs = data.cats.filter { it.type == "out" }
            val cat = (outs.find { it.id == "belanja" } ?: outs.firstOrNull())?.id ?: "lain"
            val t = Tx(newId(), screen.today, "out", n, cat, "Wishlist: " + w.name.take(100))
            // kartu lama tetap dipakai sampai perayaan ditutup, jadi id tidak diganti di sini
            screen.update(data.copy(tx = data.tx + t, wishes = data.wishes.map { if (it.id == w.id) it.copy(txId = t.id) else it }))
            screen.setMonth(screen.today.substring(0, 7))
            celebrate = n
        } else {
            val next = w.copy(id = id, deposits = w.deposits + Deposit(screen.today, if (mode == "save") n else -n))
            screen.update(data.copy(wishes = data.wishes.map { if (it.id == w.id) next else it }))
            close()
            screen.toast(rp(n) + if (mode == "save") " ditabung." else " diambil.", null)
        }
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Muted(text)
                AmountField(amount, "Jumlah (Rp)") { amount = it; error = "" }
                if (error.isNotEmpty()) Text(error, color = extra.expense)
            }
        },
        confirmButton = { Button({ submit() }) { Text(mapOf("save" to "Simpan tabungan", "take" to "Ambil", "buy" to "Catat pembelian").getValue(mode)) } },
        dismissButton = { TextButton(close) { Text("Batal") } },
    )
}

@Composable
private fun WishDialog(screen: Screen, wish: Wish?, onRemove: (() -> Unit)? = null, close: () -> Unit) {
    var name by remember { mutableStateOf(wish?.name ?: "") }
    var price by remember { mutableStateOf(wish?.let { grouped(it.price) } ?: "") }
    var due by remember { mutableStateOf(wish?.due ?: "") }
    var prio by remember { mutableStateOf((wish?.prio ?: 2).toString()) }
    var error by remember { mutableStateOf("") }

    fun submit() {
        if (name.isBlank()) { error = "Isi nama barang."; return }
        val p = parseAmount(price) ?: run { error = "Isi harga, misalnya 3jt."; return }
        if (wish != null && p < wishInfo(wish, screen.today).saved) { error = "Harga di bawah tabungan yang sudah ada. Ambil sebagian dulu."; return }
        val data = screen.data
        val next = if (wish == null) Wish(newId(), name.trim(), p, due, prio.toInt())
        else wish.copy(id = if (wish.id.startsWith("s-")) newId() else wish.id, name = name.trim(), price = p, due = due, prio = prio.toInt())
        screen.update(data.copy(wishes = if (wish == null) data.wishes + next else data.wishes.map { if (it.id == wish.id) next else it }))
        close()
        screen.toast("Wishlist disimpan.", null)
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (wish == null) "Barang impian baru" else "Ubah barang") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(60); error = "" }, Modifier.fillMaxWidth(), label = { Text("Nama barang") }, singleLine = true)
                AmountField(price, "Harga (Rp)") { price = it; error = "" }
                DateField("Target beli (opsional)", due, clearable = true) { due = it }
                Choice("Prioritas", prio, listOf("1" to "Tinggi", "2" to "Sedang", "3" to "Rendah")) { prio = it }
                if (error.isNotEmpty()) Text(error, color = extra.expense)
                if (onRemove != null) TextButton(onRemove) { Text("Hapus barang", color = extra.expense) }
            }
        },
        confirmButton = { Button({ submit() }) { Text("Simpan") } },
        dismissButton = { TextButton(close) { Text("Batal") } },
    )
}
