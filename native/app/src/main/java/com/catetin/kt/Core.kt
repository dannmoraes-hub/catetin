package com.catetin.kt

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

// Logika murni (tanpa Android) supaya bisa diuji. Format data sama dengan cadangan versi web.

const val MAX_AMOUNT = 1_000_000_000_000L

data class Cat(val id: String, val name: String, val type: String)
data class Tx(val id: String, val date: String, val type: String, val amount: Long, val cat: String, val note: String)
data class Deposit(val date: String, val amount: Long)
data class Wish(
    val id: String, val name: String, val price: Long, val due: String, val prio: Int,
    val txId: String = "", val deposits: List<Deposit> = emptyList(),
)
data class AppData(
    val tx: List<Tx> = emptyList(),
    val cats: List<Cat> = defaultCats(),
    val budgets: Map<String, Long> = emptyMap(),
    val big: Long = 500_000,
    val wishes: List<Wish> = emptyList(),
    val sampleBudgets: Boolean = false,
)

fun defaultCats(): List<Cat> =
    listOf(
        "makan" to "Makan & minum", "transport" to "Transportasi", "belanja" to "Belanja", "tagihan" to "Tagihan",
        "hiburan" to "Hiburan", "sehat" to "Kesehatan", "didik" to "Pendidikan", "tabung" to "Tabungan", "lain" to "Lainnya",
    ).map { Cat(it.first, it.second, "out") } +
        listOf("gaji" to "Gaji", "saku" to "Uang saku", "bonus" to "Bonus", "masuklain" to "Pemasukan lain")
            .map { Cat(it.first, it.second, "in") }

fun parseAmount(input: String): Long? {
    var s = input.trim().lowercase().replace(Regex("^rp\\.?\\s*"), "")
    s = s.replace(Regex("^(\\d+)\\.(\\d{1,2})(?=\\s*(?:rb|ribu|jt|juta)$)"), "$1,$2")
    val m = Regex("^(\\d{1,3}(?:\\.\\d{3})+|\\d+)(?:,(\\d+))?\\s*(rb|ribu|jt|juta)?$").matchEntire(s) ?: return null
    val (whole, frac, unit) = m.destructured
    if (frac.isNotEmpty() && unit.isEmpty()) return null
    val mul = when { unit.isEmpty() -> 1.0; unit.startsWith("r") -> 1e3; else -> 1e6 }
    val n = ((whole.replace(".", "") + if (frac.isEmpty()) "" else ".$frac").toDouble() * mul).roundToLong()
    return n.takeIf { it in 1..MAX_AMOUNT }
}

fun grouped(n: Long): String = abs(n).toString().reversed().chunked(3).joinToString(".").reversed()
fun rp(n: Long): String = (if (n < 0) "-" else "") + "Rp " + grouped(n)
fun short(n: Long): String {
    fun one(v: Double) = ((v * 10).roundToLong() / 10.0).toString().removeSuffix(".0")
    return when {
        n >= 1_000_000_000 -> one(n / 1e9) + " M"
        n >= 1_000_000 -> one(n / 1e6) + " jt"
        n >= 1_000 -> "${(n / 1e3).roundToLong()} rb"
        else -> n.toString()
    }
}

private val MONTHS = listOf("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember")
private val DAYS = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
fun monthName(m: String) = MONTHS[m.substring(5, 7).toInt() - 1] + " " + m.substring(0, 4)
fun monthShort(m: String) = MONTHS[m.substring(5, 7).toInt() - 1].take(3)
fun dayName(d: String): String {
    val x = LocalDate.parse(d)
    return "${DAYS[x.dayOfWeek.value - 1]}, ${x.dayOfMonth} ${MONTHS[x.monthValue - 1]} ${x.year}"
}

fun validDate(d: String): Boolean =
    Regex("^\\d{4}-\\d\\d-\\d\\d$").matches(d) && runCatching { LocalDate.parse(d) }.isSuccess

fun shift(month: String, n: Int): String = YearMonth.parse(month).plusMonths(n.toLong()).toString()

private fun List<Tx>.total() = sumOf { it.amount }
private fun inMonth(tx: List<Tx>, m: String) = tx.filter { it.date.startsWith(m) }

data class Summary(val income: Long, val expense: Long, val balance: Long, val byCat: List<Pair<String, Long>>)

fun summarize(tx: List<Tx>, month: String): Summary {
    val cur = inMonth(tx, month)
    val upto = tx.filter { it.date.substring(0, 7) <= month }
    val by = cur.filter { it.type == "out" }.groupBy { it.cat }.map { it.key to it.value.total() }.sortedByDescending { it.second }
    return Summary(
        cur.filter { it.type == "in" }.total(), cur.filter { it.type == "out" }.total(),
        upto.filter { it.type == "in" }.total() - upto.filter { it.type == "out" }.total(), by,
    )
}

fun budgetStatus(spent: Long, limit: Long) = when {
    spent > limit -> "lewat"
    spent * 100 >= limit * 80 -> "hampir"
    else -> "aman"
}

fun filterSort(
    tx: List<Tx>, month: String = "", type: String = "", cat: String = "", q: String = "",
    sort: String = "date-desc", names: Map<String, String> = emptyMap(),
): List<Tx> {
    val needle = q.trim().lowercase()
    val (key, dir) = sort.split("-")
    var order: Comparator<Tx> = if (key == "amount") compareBy { it.amount } else compareBy { it.date }
    if (dir == "desc") order = order.reversed()
    return tx.filter {
        (month.isEmpty() || it.date.startsWith(month)) && (type.isEmpty() || it.type == type) &&
            (cat.isEmpty() || it.cat == cat) &&
            (needle.isEmpty() || (it.note + " " + (names[it.cat] ?: it.cat)).lowercase().contains(needle))
    }.sortedWith(order.thenByDescending { it.id })
}

data class Compare(val now: Long, val prev: Long, val partial: Boolean)

fun compareExpense(tx: List<Tx>, month: String, today: String): Compare {
    val partial = today.startsWith(month)
    val day = if (partial) today.substring(8) else "31"
    fun f(m: String) = inMonth(tx, m).filter { it.type == "out" && it.date.substring(8) <= day }.total()
    return Compare(f(month), f(shift(month, -1)), partial)
}

// hanya pengeluaran sampai hari ini; yang bertanggal ke depan tidak ikut
fun dailyAverage(tx: List<Tx>, today: String): Long =
    (inMonth(tx, today.substring(0, 7)).filter { it.type == "out" && it.date <= today }.total().toDouble() /
        today.substring(8).toInt()).roundToLong()

data class TrendPoint(val month: String, val income: Long, val expense: Long)

fun trend(tx: List<Tx>, month: String, n: Int = 6): List<TrendPoint> = (0 until n).map {
    val m = shift(month, it - n + 1)
    val s = summarize(tx, m)
    TrendPoint(m, s.income, s.expense)
}

fun toCsv(tx: List<Tx>, cats: List<Cat>): String {
    val names = cats.associate { it.id to it.name }
    fun quote(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    // awalan petik mencegah teks dijalankan Excel sebagai rumus
    fun text(s: String) = quote(if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s)
    val head = listOf("Tanggal", "Jenis", "Kategori", "Jumlah", "Catatan").joinToString(";") { quote(it) }
    val rows = filterSort(tx, sort = "date-asc").map {
        listOf(text(it.date), text(if (it.type == "in") "Masuk" else "Keluar"), text(names[it.cat] ?: it.cat),
            quote(it.amount.toString()), text(it.note)).joinToString(";")
    }
    return (listOf(head) + rows).joinToString("\r\n")
}

data class WishInfo(val saved: Long, val remaining: Long, val pct: Int, val perMonth: Long, val overdue: Boolean)

fun wishInfo(w: Wish, today: String): WishInfo {
    val saved = w.deposits.sumOf { it.amount }
    val remaining = max(0, w.price - saved)
    var perMonth = 0L
    if (w.due.isNotEmpty() && remaining > 0) {
        val months = ChronoUnit.MONTHS.between(YearMonth.parse(today.substring(0, 7)), YearMonth.parse(w.due.substring(0, 7)))
        val div = max(1, months)
        perMonth = (remaining + div - 1) / div
    }
    return WishInfo(saved, remaining, min(100, (saved * 100 / w.price).toInt()), perMonth,
        w.due.isNotEmpty() && w.due < today && remaining > 0)
}

fun bought(w: Wish, tx: List<Tx>): Tx? = if (w.txId.isEmpty()) null else tx.find { it.id == w.txId }

fun reserved(wishes: List<Wish>, tx: List<Tx>, month: String): Long = wishes.sumOf { w ->
    val buy = bought(w, tx)
    if (buy != null && buy.date.substring(0, 7) <= month) 0L
    else w.deposits.filter { it.date.substring(0, 7) <= month }.sumOf { it.amount }
}

fun openWishes(d: AppData, today: String): List<Wish> = d.wishes.filter { bought(it, d.tx) == null }
    .sortedWith(compareBy<Wish> { it.prio }.thenByDescending { wishInfo(it, today).pct })

data class Highlight(val tone: String, val title: String, val text: String)

fun highlights(d: AppData, month: String, today: String): List<Highlight> {
    val s = summarize(d.tx, month)
    val out = mutableListOf<Highlight>()
    fun add(tone: String, title: String, text: String) { out.add(Highlight(tone, title, text)) }
    fun name(id: String) = d.cats.find { it.id == id }?.name ?: "(tanpa kategori)"
    fun pct(a: Long, b: Long) = (a * 100.0 / b).roundToLong()
    val spent = s.byCat.toMap()
    val budgets = d.budgets.map { Triple(it.key, it.value, spent[it.key] ?: 0L) }
        .sortedByDescending { it.third.toDouble() / it.second }
    budgets.filter { budgetStatus(it.third, it.second) == "lewat" }.forEach { (id, lim, v) ->
        add("bad", "Lewat anggaran: ${name(id)}", "Kelebihan ${rp(v - lim)} dari batas ${rp(lim)}.")
    }
    budgets.filter { budgetStatus(it.third, it.second) == "hampir" }.forEach { (id, lim, v) ->
        add("warn", "Hampir habis: ${name(id)}", "Terpakai ${pct(v, lim)}%, sisa ${rp(lim - v)}.")
    }
    if (s.expense > s.income && s.income > 0)
        add("bad", "Besar pasak daripada tiang", "Pengeluaran melebihi pemasukan bulan ini sebesar ${rp(s.expense - s.income)}.")
    else if (s.income > 0 && s.expense > 0)
        add("ok", "Masih surplus", "Sisa bulan ini ${rp(s.income - s.expense)} (${(s.income - s.expense) * 100 / s.income}% dari pemasukan).")
    s.byCat.firstOrNull()?.let { add("", "Paling boros: ${name(it.first)}", "${rp(it.second)}, ${pct(it.second, s.expense)}% dari pengeluaran.") }
    val c = compareExpense(d.tx, month, today)
    if (c.prev > 0) {
        val diff = c.now - c.prev
        val scope = if (c.partial) " dibanding tanggal yang sama bulan lalu." else " dibanding bulan sebelumnya."
        add(if (diff > 0) "warn" else "ok",
            if (diff > 0) "Pengeluaran naik" else if (diff < 0) "Pengeluaran turun" else "Pengeluaran sama",
            "${rp(abs(diff))} (${pct(abs(diff), c.prev)}%)$scope")
    }
    val avg = if (today.startsWith(month)) dailyAverage(d.tx, today) else 0
    if (avg > 0) add("", "Rata-rata per hari", "${rp(avg)} selama ${today.substring(8).toInt()} hari berjalan.")
    openWishes(d, today).forEach { w ->
        val i = wishInfo(w, today)
        when {
            i.remaining == 0L -> add("ok", "Siap dibeli: ${w.name}", "Tabungan sudah mencukupi.")
            i.overdue -> add("warn", "Target terlewat: ${w.name}", "Masih kurang ${rp(i.remaining)}.")
            i.pct >= 75 -> add("ok", "Sedikit lagi: ${w.name}", "${i.pct}% terkumpul.")
        }
    }
    val free = s.balance - reserved(d.wishes, d.tx, month)
    if (free < 0 && s.balance - free > 0)
        add("bad", "Tabungan melebihi saldo", "Kurang ${rp(-free)}. Catat pemasukan atau ambil sebagian tabungan.")
    if (out.isEmpty()) add("", "Belum ada yang perlu disorot", "Tekan tombol Catat untuk memasukkan transaksi pertama.")
    return out
}

fun copyright(year: Int) = "© 2026" + (if (year > 2026) "–$year" else "") + " Catetin"

val REMINDER_TEXTS = listOf(
    "Hari ini belum ada catatan. Cukup 10 detik.",
    "Jajan apa hari ini? Catat mumpung masih ingat.",
    "Sebelum lupa: ada uang keluar atau masuk hari ini?",
    "Recehan juga dihitung. Yuk catat.",
    "Tutup hari dengan satu catatan kecil.",
    "Dompet sudah bicara? Tulis di sini.",
    "Sedikit demi sedikit, catatanmu jadi peta.",
)

// Jadwal berikutnya pada hari terpilih, selalu setelah `now`.
fun nextReminder(now: LocalDateTime, hour: Int, minute: Int, days: Set<DayOfWeek>): LocalDateTime? =
    (0L..7L).asSequence().map { now.toLocalDate().plusDays(it).atTime(hour, minute) }
        .firstOrNull { it.isAfter(now) && it.dayOfWeek in days }

val SAMPLE_BUDGETS = mapOf("makan" to 900_000L, "transport" to 200_000L, "hiburan" to 100_000L, "belanja" to 400_000L)

fun sampleData(current: AppData, today: String): AppData {
    val m0 = today.substring(0, 7)
    val rows = mutableListOf<Tx>()
    fun add(back: Int, day: Int, type: String, amount: Long, cat: String, note: String) {
        val date = shift(m0, -back) + "-" + day.toString().padStart(2, '0')
        if (date <= today) rows.add(Tx("s-${rows.size}", date, type, amount, cat, note))
    }
    for (b in 5 downTo 0) {
        add(b, 1, "in", 4_500_000, "gaji", "Gaji bulanan"); add(b, 2, "out", 900_000, "tagihan", "Kos dan listrik")
        listOf(3, 7, 11, 15, 19, 23, 27).forEachIndexed { i, d -> add(b, d, "out", 85_000L + ((i + b) % 4) * 20_000, "makan", "Makan di warung") }
        listOf(4, 12, 20).forEach { add(b, it, "out", 50_000, "transport", "Bensin") }
        add(b, 9, "out", 220_000L + b * 25_000, "belanja", "Belanja bulanan"); add(b, 17, "out", 125_000, "hiburan", "Nonton")
        add(b, 5, "out", 500_000, "tabung", "Menabung")
    }
    fun wish(n: Int, name: String, price: Long, ahead: Int, prio: Int, saved: Long) =
        Wish("s-w$n", name, price, if (ahead > 0) shift(m0, ahead) + "-01" else "", prio, "", listOf(Deposit(today, saved)))
    val useSample = current.budgets.isEmpty()
    return current.copy(
        tx = rows,
        wishes = listOf(wish(1, "HP baru", 3_500_000, 4, 1, 1_500_000), wish(2, "Sepatu lari", 800_000, 2, 2, 650_000),
            wish(3, "Headphone", 600_000, 0, 3, 600_000)),
        budgets = if (useSample) SAMPLE_BUDGETS else current.budgets,
        sampleBudgets = useSample || current.sampleBudgets,
    )
}
