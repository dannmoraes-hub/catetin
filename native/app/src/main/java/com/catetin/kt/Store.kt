package com.catetin.kt

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.time.LocalDate
import java.util.UUID

fun todayString(): String = LocalDate.now().toString()
fun newId(): String = UUID.randomUUID().toString().take(18)

class Store private constructor(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "catetin.json"))
    val prefs = context.getSharedPreferences("catetin", Context.MODE_PRIVATE)

    /** Isi berkas yang tidak bisa dibaca, disimpan agar tidak hilang tertimpa. */
    var broken by mutableStateOf<String?>(null)
        private set
    var saveFailed by mutableStateOf(false)
        private set
    var data by mutableStateOf(load())
        private set
    var dark by mutableStateOf(if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null)
        private set
    var lastBackup by mutableStateOf(prefs.getLong("backup", 0))
        private set

    private fun load(): AppData {
        if (!file.baseFile.exists()) return AppData()
        var raw = ""
        return runCatching {
            raw = file.readFully().decodeToString()
            Backup.parse(raw)
        }.getOrElse {
            broken = raw
            runCatching { File(context.filesDir, "catetin.rusak.json").writeText(raw) }
            AppData()
        }
    }

    fun update(next: AppData) {
        data = next
        saveFailed = runCatching {
            val out = file.startWrite()
            try {
                out.write(Backup.toJson(next).toByteArray())
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        }.isFailure
        broken = null
    }

    fun setTheme(value: Boolean) { dark = value; prefs.edit().putBoolean("dark", value).apply() }
    fun markBackup() { lastBackup = System.currentTimeMillis(); prefs.edit().putLong("backup", lastBackup).apply() }

    fun recordedToday(): Boolean = data.tx.any { !it.id.startsWith("s-") && it.date == todayString() }

    companion object {
        @Volatile private var instance: Store? = null
        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext).also { instance = it }
        }
    }
}
