package com.catetin.kt

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val In = Color(0xFF008300)
private val Out = Color(0xFFE34948)

fun homePage(screen: Screen): LazyListScope.() -> Unit = {
    val data = screen.data
    val s = summarize(data.tx, screen.month)
    val held = reserved(data.wishes, data.tx, screen.month)

    banners(screen)
    item {
        Panel(color = Forest) {
            val soft = Color(0xFFB9D3C8)
            Text("Bisa dipakai (saldo dikurangi tabungan)", color = soft, fontSize = 14.sp)
            Text(rp(s.balance - held), color = Lime, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = Color(0x22FFFFFF))
            Row {
                listOf("Saldo total" to s.balance, "Ditabung untuk wishlist" to held).forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, color = soft, fontSize = 13.sp)
                        Text(rp(value), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.weight(1f)) { Muted("Masuk bulan ini"); Text(rp(s.income), color = extra.income, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Panel(Modifier.weight(1f)) { Muted("Keluar bulan ini"); Text(rp(s.expense), color = extra.expense, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }
    }
    item {
        Panel {
            Row { Box(Modifier.weight(1f)) { Title("Wishlist terdekat") }; TextButton({ screen.goTo(2) }) { Text("Lihat semua") } }
            val open = openWishes(data, screen.today).take(3)
            if (open.isEmpty()) Muted("Belum ada barang impian.")
            open.forEach { w ->
                val i = wishInfo(w, screen.today)
                Row { Text(w.name, Modifier.weight(1f)); Text("${i.pct}%", fontWeight = FontWeight.Bold) }
                Bar(i.pct / 100f)
            }
        }
    }
    item {
        Panel {
            Title("Sorotan")
            highlights(data, screen.month, screen.today).forEach { h ->
                val bg = when (h.tone) { "bad" -> extra.badBg; "warn" -> extra.warnBg; "ok" -> extra.okBg; else -> extra.soft }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(14.dp, 12.dp)) {
                    Text(h.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(h.text, fontSize = 14.sp)
                }
            }
        }
    }
    item {
        Panel {
            Title("Pengeluaran per kategori")
            if (s.byCat.isEmpty()) Muted("Belum ada pengeluaran di bulan ini.")
            s.byCat.forEach { (id, value) ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CategoryBadge(id)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row { Text(data.cats.find { it.id == id }?.name ?: "(tanpa kategori)", Modifier.weight(1f)); Text(rp(value), fontWeight = FontWeight.Bold) }
                        Bar(value.toFloat() / s.byCat.first().second)
                    }
                }
            }
        }
    }
    item { TrendPanel(trend(data.tx, screen.month)) }
    item {
        Panel {
            Title("Transaksi terbaru")
            val recent = filterSort(data.tx, month = screen.month).take(5)
            if (recent.isEmpty()) Muted("Belum ada transaksi di bulan ini.")
            recent.forEach { t -> TxRow(screen.data, t, true) { screen.openTx(t) } }
        }
    }
}

@Composable
private fun TrendPanel(points: List<TrendPoint>) {
    var picked by remember { mutableIntStateOf(-1) }
    var table by remember { mutableStateOf(false) }
    val max = points.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1)
    val grid = extra.soft
    Panel {
        Title("Tren 6 bulan")
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("■ Masuk (kiri)", color = In, fontSize = 13.sp)
            Text("■ Keluar (kanan)", color = Out, fontSize = 13.sp)
        }
        Muted("Skala tertinggi: " + short(max))
        Canvas(
            Modifier.fillMaxWidth().height(160.dp).pointerInput(Unit) {
                detectTapGestures { picked = (it.x / (size.width / 6f)).toInt().coerceIn(0, 5) }
            },
        ) {
            listOf(0f, .5f, 1f).forEach { drawLine(grid, Offset(0f, size.height * (1 - it)), Offset(size.width, size.height * (1 - it)), 2f) }
            val slot = size.width / 6
            val bar = slot * .34f
            points.forEachIndexed { i, p ->
                listOf(p.income to In, p.expense to Out).forEachIndexed { j, (value, color) ->
                    if (value > 0) {
                        val h = (size.height * value / max).coerceAtLeast(4f)
                        drawRoundRect(color, Offset(i * slot + slot * .14f + j * (bar + 4f), size.height - h), Size(bar, h), CornerRadius(8f, 8f))
                    }
                }
            }
        }
        Row { points.forEach { Text(monthShort(it.month), Modifier.weight(1f), color = extra.muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
        val p = points.getOrNull(picked)
        Muted(if (p == null) "Ketuk salah satu bulan untuk melihat angkanya." else "${monthName(p.month)}: masuk ${rp(p.income)}, keluar ${rp(p.expense)}")
        TextButton({ table = !table }) { Text(if (table) "Sembunyikan tabel" else "Lihat angka dalam tabel") }
        if (table) points.forEach {
            Row {
                Text(monthShort(it.month), Modifier.weight(.6f), fontSize = 13.sp)
                Text(rp(it.income), Modifier.weight(1f), fontSize = 13.sp, color = extra.income)
                Text(rp(it.expense), Modifier.weight(1f), fontSize = 13.sp, color = extra.expense)
            }
        }
    }
}
