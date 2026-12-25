package com.catetin.kt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

class CoreTest {
    private fun out(date: String, amount: Long) = Tx(date + amount, date, "out", amount, "makan", "")

    @Test fun nominal() {
        assertEquals(25_000L, parseAmount("25rb"))
        assertEquals(1_500_000L, parseAmount("1,5jt"))
        assertEquals(1_500_000L, parseAmount("1.5 juta"))
        assertEquals(25_000L, parseAmount("Rp25.000"))
        assertNull(parseAmount("25k"))
        assertNull(parseAmount("0"))
    }

    @Test fun rataRataTidakMenghitungMasaDepan() =
        assertEquals(10_000L, dailyAverage(listOf(out("2026-12-05", 100_000), out("2026-12-30", 900_000)), "2026-12-10"))

    @Test fun tahunFooter() {
        assertEquals("© 2026 Catetin", copyright(2026))
        assertEquals("© 2026–2027 Catetin", copyright(2027))
    }

    @Test fun pengingatBerikutnya() {
        val now = LocalDateTime.of(2026, 12, 25, 21, 0) // Jumat
        assertEquals(LocalDateTime.of(2026, 12, 28, 20, 0), nextReminder(now, 20, 0, setOf(DayOfWeek.MONDAY)))
        assertEquals(LocalDateTime.of(2027, 1, 1, 20, 0), nextReminder(now, 20, 0, setOf(DayOfWeek.FRIDAY)))
        assertNull(nextReminder(now, 20, 0, emptySet()))
    }

    @Test fun cicilanWishlist() {
        val i = wishInfo(Wish("w", "HP", 1_000_000, "2027-03-01", 1, "", listOf(Deposit("2026-12-01", 100_000))), "2026-12-10")
        assertEquals(300_000L, i.perMonth)
        assertEquals(10, i.pct)
    }

    @Test fun cadanganBolakBalik() {
        val data = sampleData(AppData(), "2026-12-26")
        assertEquals(data, Backup.parse(Backup.toJson(data)))
        assertThrows(IllegalArgumentException::class.java) { Backup.parse("""{"app":"lain","v":1}""") }
    }
}
