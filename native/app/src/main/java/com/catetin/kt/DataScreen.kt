package com.catetin.kt

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.text.DateFormat
import java.time.DayOfWeek
import java.util.Date
import java.util.Locale

fun share(context: Context, name: String, content: String, mime: String): Boolean = runCatching {
    val file = File(context.cacheDir, "ekspor").apply { mkdirs() }.resolve(name).apply { writeText(content) }
    val uri = FileProvider.getUriForFile(context, "com.catetin.kt.files", file)
    val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(name, uri)
    context.startActivity(Intent.createChooser(send, name))
}.isSuccess

fun backup(context: Context, screen: Screen) {
    if (share(context, "cadangan-catetin-${screen.today}.json", Backup.toJson(screen.data), "application/json")) screen.store.markBackup()
    else screen.toast("Ekspor gagal.", null)
}

fun dataPage(screen: Screen): LazyListScope.() -> Unit = {
    item { BackupPanel(screen) }
    item { BigPanel(screen) }
    item { OtherPanel(screen) }
    item { ReminderPanel(screen) }
}

@Composable
private fun BackupPanel(screen: Screen) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<AppData?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            pending = Backup.parse(text)
        } catch (e: Exception) {
            screen.toast(e.message ?: "Berkas tidak bisa dibaca.", null)
        }
    }
    Panel {
        Title("Cadangkan dan pulihkan")
        Muted("Data hanya ada di HP ini. Kalau aplikasi dihapus, catatan bisa ikut hilang. Cadangkan secara berkala.")
        Muted(
            if (screen.store.lastBackup == 0L) "Belum pernah mencadangkan."
            else "Cadangan terakhir: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale("id", "ID")).format(Date(screen.store.lastBackup)),
        )
        Button({ backup(context, screen) }) { Text("Unduh cadangan") }
        OutlinedButton({ picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Pulihkan dari cadangan") }
        OutlinedButton({
            if (!share(context, "transaksi-catetin-${screen.today}.csv", "\uFEFF" + toCsv(screen.data.tx, screen.data.cats), "text/csv"))
                screen.toast("Ekspor gagal.", null)
        }) { Text("Ekspor CSV (Excel)") }
    }
    pending?.let { next ->
        Confirm("Pulihkan cadangan?", "Ganti semua data sekarang dengan isi cadangan (${next.tx.size} transaksi, ${next.wishes.size} wishlist)?", "Ganti", true, { pending = null }) {
            screen.update(next); screen.toast("Data dipulihkan.", null)
        }
    }
}

@Composable
private fun BigPanel(screen: Screen) {
    var editing by remember { mutableStateOf(false) }
    Panel {
        Title("Pengaturan")
        Muted("Tandai \"transaksi besar\" untuk pengeluaran mulai dari ${rp(screen.data.big)}.")
        OutlinedButton({ editing = true }) { Text("Ubah batas") }
    }
    if (editing) TextDialog("Batas transaksi besar", grouped(screen.data.big), "Contoh: 500rb atau 1,5jt", { editing = false }) {
        val n = parseAmount(it)
        if (n != null) { screen.update(screen.data.copy(big = n)); screen.toast("Batas transaksi besar disimpan.", null) }
        else screen.toast("Angka tidak dikenali.", null)
    }
}

@Composable
private fun OtherPanel(screen: Screen) {
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    Panel {
        Title("Lainnya")
        OutlinedButton({
            val d = screen.data
            if (d.tx.any { !it.id.startsWith("s-") } || d.wishes.any { !it.id.startsWith("s-") })
                screen.toast("Data contoh hanya bisa diisi saat belum ada catatan Anda.", null)
            else {
                screen.update(sampleData(d, screen.today)); screen.setMonth(screen.today.substring(0, 7)); screen.goTo(0)
            }
        }) { Text("Isi data contoh") }
        OutlinedButton({ confirm = true }) { Text("Hapus semua data", color = extra.expense) }
    }
    if (confirm) Confirm("Hapus semua data?", "Semua transaksi, wishlist, anggaran, dan kategori akan dihapus. Ini tidak bisa dibatalkan.", "Hapus semua", true, { confirm = false }) {
        screen.update(AppData()); busy = true
    }
    if (busy) {
        // data sudah terhapus; jeda singkat hanya agar prosesnya terlihat
        LaunchedEffect(Unit) { delay(1200); busy = false; screen.toast("Semua data dihapus.", null) }
        Dialog({}, DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
            Surface(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator()
                    Text("Menghapus semua data…")
                }
            }
        }
    }
}

@Composable
private fun ReminderPanel(screen: Screen) {
    val context = LocalContext.current
    var setting by remember { mutableStateOf(Reminders.read(context)) }
    var picking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var after by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun save(next: ReminderSetting) { setting = next; Reminders.write(context, next) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) after?.invoke() else status = "Izin notifikasi ditolak. Aktifkan lewat Setelan HP."
        after = null
    }
    fun withPermission(action: () -> Unit) {
        if (Reminders.allowed(context) || Build.VERSION.SDK_INT < 33) action()
        else { after = action; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }

    Panel {
        Title("Pengingat harian")
        Button({
            if (setting.on) { save(setting.copy(on = false)); status = "Pengingat mati." }
            else withPermission { save(setting.copy(on = true)); status = "" }
        }) { Text(if (setting.on) "Matikan pengingat" else "Aktifkan pengingat") }
        if (setting.on) {
            val time = "%02d.%02d".format(setting.hour, setting.minute)
            OutlinedButton({ picking = true }) { Text("Jam $time") }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val names = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
                DayOfWeek.entries.forEachIndexed { i, day ->
                    FilterChip(day in setting.days, { save(setting.copy(days = if (day in setting.days) setting.days - day else setting.days + day)) }, { Text(names[i]) })
                }
            }
            OutlinedButton({ withPermission { Reminders.show(context, "Ini tes notifikasi."); status = "Tes dikirim." } }) { Text("Tes notifikasi") }
            Muted(if (setting.days.isEmpty()) "Pilih minimal satu hari." else "Aktif sekitar pukul $time, hanya kalau hari itu belum mencatat.")
        }
        if (status.isNotEmpty()) Muted(status)
    }
    if (picking) {
        val state = rememberTimePickerState(setting.hour, setting.minute, true)
        AlertDialog(
            onDismissRequest = { picking = false },
            text = { TimePicker(state) },
            confirmButton = { Button({ save(setting.copy(hour = state.hour, minute = state.minute)); picking = false }) { Text("Simpan") } },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        )
    }
}
