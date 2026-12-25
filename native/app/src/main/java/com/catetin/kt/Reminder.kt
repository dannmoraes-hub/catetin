package com.catetin.kt

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class ReminderSetting(val on: Boolean, val hour: Int, val minute: Int, val days: Set<DayOfWeek>)

object Reminders {
    private const val CHANNEL = "pengingat"
    const val EXTRA_CATAT = "catat"

    fun read(context: Context): ReminderSetting {
        val p = Store.get(context).prefs
        val days = p.getString("remDays", "1,2,3,4,5,6,7")!!.split(",").filter { it.isNotEmpty() }.map { DayOfWeek.of(it.toInt()) }.toSet()
        return ReminderSetting(p.getBoolean("remOn", false), p.getInt("remHour", 20), p.getInt("remMinute", 0), days)
    }

    fun write(context: Context, s: ReminderSetting) {
        Store.get(context).prefs.edit().putBoolean("remOn", s.on).putInt("remHour", s.hour).putInt("remMinute", s.minute)
            .putString("remDays", s.days.joinToString(",") { it.value.toString() }).apply()
        schedule(context)
    }

    private fun alarm(context: Context) = PendingIntent.getBroadcast(
        context, 1, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    // Hanya satu alarm berikutnya; dipasang lagi setiap kali berbunyi.
    fun schedule(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java)
        manager.cancel(alarm(context))
        val s = read(context)
        if (!s.on) return
        val next = nextReminder(LocalDateTime.now(), s.hour, s.minute, s.days) ?: return
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarm(context))
    }

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(context: Context, text: String) {
        if (!allowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Pengingat harian", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_CATAT, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            1,
            NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_catetin).setColor(0xFF0F6B4F.toInt())
                .setContentTitle("Catetin").setContentText(text).setContentIntent(open).setAutoCancel(true).build(),
        )
    }

    fun todaysText() = REMINDER_TEXTS[(LocalDate.now().toEpochDay() % REMINDER_TEXTS.size).toInt()]
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // data diperiksa saat berbunyi: kalau sudah mencatat, diam saja
        if (!Store.get(context).recordedToday()) Reminders.show(context, Reminders.todaysText())
        Reminders.schedule(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminders.schedule(context)
}
