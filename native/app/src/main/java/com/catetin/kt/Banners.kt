package com.catetin.kt

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
private fun Banner(text: String, action: String, onClick: () -> Unit) {
    Panel { Muted(text); OutlinedButton(onClick) { Text(action) } }
}

fun removeSample(d: AppData): AppData = d.copy(
    tx = d.tx.filterNot { it.id.startsWith("s-") },
    wishes = d.wishes.filterNot { it.id.startsWith("s-") },
    // hanya buang anggaran yang nilainya masih sama dengan contoh
    budgets = if (d.sampleBudgets) d.budgets.filterNot { SAMPLE_BUDGETS[it.key] == it.value } else d.budgets,
    sampleBudgets = false,
)

fun LazyListScope.banners(screen: Screen) {
    val data = screen.data
    if (screen.store.broken != null) item {
        val context = LocalContext.current
        Banner("Data tersimpan tidak bisa dibaca. Unduh salinannya dulu agar aman.", "Bagikan data mentah") {
            screen.store.broken?.let { share(context, "data-rusak.txt", it, "text/plain") }
        }
    }
    if (screen.store.saveFailed) item {
        val context = LocalContext.current
        Banner("Penyimpanan gagal. Cadangkan sekarang agar data tidak hilang.", "Cadangkan") { backup(context, screen) }
    }
    if (data.tx.any { it.id.startsWith("s-") } || data.wishes.any { it.id.startsWith("s-") }) item {
        Banner("Ada data contoh (bukan catatan asli Anda).", "Hapus data contoh") { screen.update(removeSample(data)) }
    }
    val real = data.tx.count { !it.id.startsWith("s-") }
    if (real >= 10 && System.currentTimeMillis() - screen.store.lastBackup > 14 * 86_400_000L) item {
        val context = LocalContext.current
        Banner("Sudah waktunya mencadangkan catatan Anda.", "Cadangkan") { backup(context, screen) }
    }
}
