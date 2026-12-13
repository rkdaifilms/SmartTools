package com.smarttools.calendar

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId

data class CalendarReminder(
    val id: Long,
    val title: String,
    val triggerAtMillis: Long
)

private const val REMINDER_PREFS = "smarttools_calendar_reminders"
private const val REMINDER_CHANNEL = "calendar_reminders"

private fun reminderPendingIntent(context: Context, reminder: CalendarReminder): PendingIntent {
    val intent = Intent(context, CalendarReminderReceiver::class.java)
        .putExtra("reminder_id", reminder.id)
        .putExtra("reminder_title", reminder.title)
    return PendingIntent.getBroadcast(
        context,
        reminder.id.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class CalendarReminderStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun getAll(): List<CalendarReminder> {
        val raw = prefs.getString("items", "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (index in 0 until array.length()) {
                val item = runCatching { array.getJSONObject(index) }.getOrNull() ?: continue
                val id = item.optLong("id", -1L)
                val title = item.optString("title").trim()
                val trigger = item.optLong("triggerAtMillis", 0L)
                if (id > 0 && title.isNotBlank() && trigger > 0L) {
                    add(CalendarReminder(id, title, trigger))
                }
            }
        }.sortedBy { it.triggerAtMillis }
    }

    @Synchronized
    fun save(title: String, dateTime: LocalDateTime, timeZone: ZoneId = ZoneId.systemDefault()): CalendarReminder? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        val trigger = dateTime.atZone(timeZone).toInstant().toEpochMilli()
        if (trigger <= System.currentTimeMillis()) return null

        val reminder = CalendarReminder(System.currentTimeMillis(), cleanTitle, trigger)
        val items = getAll().toMutableList().apply { add(reminder) }
        persist(items)
        scheduleCalendarReminder(appContext, reminder)
        return reminder
    }

    @Synchronized
    fun delete(reminder: CalendarReminder) {
        val pending = reminderPendingIntent(appContext, reminder)
        (appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        persist(getAll().filterNot { it.id == reminder.id })
    }

    @Synchronized
    fun deleteAll() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        getAll().forEach { reminder -> alarmManager.cancel(reminderPendingIntent(appContext, reminder)) }
        persist(emptyList())
    }

    @Synchronized
    private fun persist(items: List<CalendarReminder>) {
        val array = JSONArray()
        items.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("triggerAtMillis", it.triggerAtMillis)
            )
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}

private fun scheduleCalendarReminder(context: Context, reminder: CalendarReminder) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pending = reminderPendingIntent(context, reminder)
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pending)
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pending)
        }
    } catch (_: SecurityException) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pending)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pending)
        }
    }
}

private fun postCalendarReminderNotification(
    context: Context,
    reminder: CalendarReminder
): Boolean {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED
    ) return false

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(REMINDER_CHANNEL, "Calendar reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
    val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)
    val contentIntent = openApp?.let {
        PendingIntent.getActivity(
            context, reminder.id.hashCode(), it,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Notification.Builder(context, REMINDER_CHANNEL)
    } else {
        @Suppress("DEPRECATION")
        Notification.Builder(context)
    }
    builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle("SmartTools reminder")
        .setContentText(reminder.title)
        .setAutoCancel(true)
        .setCategory(Notification.CATEGORY_REMINDER)
    if (contentIntent != null) builder.setContentIntent(contentIntent)
    return runCatching {
        manager.notify(reminder.id.hashCode(), builder.build())
        true
    }.getOrDefault(false)
}

/**
 * Reposts overdue reminders if notification permission has since been granted,
 * and schedules future reminders. Failed notification delivery never discards
 * the user's saved reminder.
 */
fun rescheduleCalendarReminders(context: Context) {
    val appContext = context.applicationContext
    val store = CalendarReminderStore(appContext)
    val now = System.currentTimeMillis()
    store.getAll().forEach { reminder ->
        if (reminder.triggerAtMillis > now) {
            scheduleCalendarReminder(appContext, reminder)
        } else if (postCalendarReminderNotification(appContext, reminder)) {
            store.delete(reminder)
        }
    }
}

class CalendarReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getLongExtra("reminder_id", -1L) ?: -1L
        if (id <= 0L) return

        val store = CalendarReminderStore(context)
        val reminder = store.getAll().firstOrNull { it.id == id } ?: return
        if (postCalendarReminderNotification(context, reminder)) {
            store.delete(reminder)
        }
    }
}
