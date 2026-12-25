package ir.mali.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import java.time.ZonedDateTime
import java.time.LocalDate

object Reminders {
    const val CHANNEL = "installments_alarm_v2"
    fun fullScreen(c: Context, id: Int): PendingIntent = PendingIntent.getActivity(c, id, Intent(c, AlarmActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun ensureChannel(c: Context) {
        val channel = NotificationChannel(CHANNEL, "زنگ سررسید اقساط", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "یادآوری صوتی اقساط در زمان تعیین‌شده"
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM), android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        }
        c.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
    fun schedule(c: Context) {
        Store.load(c)
        Installments.extendRecurring(c)
        val prefs = c.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val now = ZonedDateTime.now(ZONE)
        val date = now.toLocalDate().toEpochDay()
        val alarm = c.getSystemService(AlarmManager::class.java)
        val times = Store.items.value.filter { it.paidAt == null && it.due <= date + 1 }.map { item ->
            val h = prefs.getInt("hour_${item.id}", prefs.getInt("hour", 9))
            val m = prefs.getInt("minute_${item.id}", prefs.getInt("minute", 0))
            var next = now.withHour(h).withMinute(m).withSecond(0).withNano(0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            next
        }
        var daily = now.withHour(prefs.getInt("hour", 9)).withMinute(prefs.getInt("minute", 0)).withSecond(0).withNano(0)
        if (!daily.isAfter(now)) daily = daily.plusDays(1)
        val next = (times + daily).minOrNull() ?: daily
        val pi = PendingIntent.getBroadcast(c, 1, Intent(c, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            if (alarm.canScheduleExactAlarms()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pi)
            else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pi)
        } catch (_: SecurityException) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pi)
        }
    }
    fun setItemTime(c: Context, id: Long, hour: Int, minute: Int) {
        require(hour in 0..23 && minute in 0..59)
        c.getSharedPreferences("reminders", Context.MODE_PRIVATE).edit().putInt("hour_$id", hour).putInt("minute_$id", minute).apply()
        schedule(c)
    }
    fun setTime(c: Context, hour: Int, minute: Int) {
        require(hour in 0..23 && minute in 0..59)
        c.getSharedPreferences("reminders", Context.MODE_PRIVATE).edit().putInt("hour", hour).putInt("minute", minute).apply()
        schedule(c)
    }
    fun notifyDue(c: Context) {
        Store.load(c)
        val manager = c.getSystemService(NotificationManager::class.java)
        ensureChannel(c)
        if (c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val date = LocalDate.now(ZONE).toEpochDay()
        val prefs = c.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val now = ZonedDateTime.now(ZONE)
        Store.items.value.filter { it.paidAt == null && it.due <= date }.forEach { item ->
            val h = prefs.getInt("hour_${item.id}", prefs.getInt("hour", 9))
            val m = prefs.getInt("minute_${item.id}", prefs.getInt("minute", 0))
            if (now.hour * 60 + now.minute < h * 60 + m || prefs.getLong("notified_${item.id}", -1) == date) return@forEach
            prefs.edit().putLong("notified_${item.id}", date).apply()
            val id = item.id.hashCode()
            val open = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val action = Intent(c, ReminderReceiver::class.java).setAction("ir.mali.app.PAID").putExtra("id", item.id).setData(android.net.Uri.parse("mali://paid/${item.id}"))
            val paid = PendingIntent.getBroadcast(c, id, action, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            manager.notify(item.id.toString(), id, Notification.Builder(c, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(item.title)
                .setContentText(money(item.amount)).setContentIntent(open).setAutoCancel(true)
                .setFullScreenIntent(fullScreen(c, id), true).setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(Notification.Builder(c, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("یادآوری مالی").setContentText("یک قسط سررسید شده است").build())
                .addAction(Notification.Action.Builder(null, "پرداخت شد", paid).setAuthenticationRequired(true).build()).build())
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "ir.mali.app.TEST") {
            Reminders.ensureChannel(context)
            context.getSystemService(NotificationManager::class.java).notify(999, Notification.Builder(context, Reminders.CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setFullScreenIntent(Reminders.fullScreen(context, 999), true).setCategory(Notification.CATEGORY_ALARM).setContentTitle("آزمایش آلارم مالی").setContentText("یادآوری آزمایشی ۱۵ ثانیه‌ای").setVisibility(Notification.VISIBILITY_PUBLIC).setAutoCancel(true).build())
            return
        }
        if (intent.action == "ir.mali.app.PAID") {
            val id = intent.getLongExtra("id", -1)
            if (id != -1L) {
                Installments.setPaid(context, id, true)
                context.getSystemService(NotificationManager::class.java).cancel(id.toString(), id.hashCode())
            }
        } else Reminders.notifyDue(context)
        Reminders.schedule(context)
    }
}
