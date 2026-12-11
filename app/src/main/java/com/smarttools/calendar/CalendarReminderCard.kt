package com.smarttools.calendar

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ReminderPanel = Color(0xFF1B2740)
private val ReminderAccent = Color(0xFFFFB84D)
private val ReminderMuted = Color(0xFF9EABC2)

@Composable
internal fun CalendarReminderCard(selectedDate: LocalDate) {
    val context = LocalContext.current
    val store = remember(context) { CalendarReminderStore(context) }
    val reminders = remember(store) { mutableStateListOf<CalendarReminder>().apply { addAll(store.getAll()) } }
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("09:00") }
    var status by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var pendingTitle by remember { mutableStateOf<String?>(null) }
    var pendingDateTime by remember { mutableStateOf<LocalDateTime?>(null) }

    fun savePendingReminder() {
        val pendingName = pendingTitle ?: return
        val pendingTime = pendingDateTime ?: return
        val saved = store.save(pendingName, pendingTime)
        if (saved != null) {
            reminders.clear()
            reminders.addAll(store.getAll())
            status = if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                appText("reminder_permission_note", Locale.getDefault().language)
            } else {
                appText("reminder_saved_status", Locale.getDefault().language)
            }
            title = ""
        } else {
            status = appText("reminder_failed_status", Locale.getDefault().language)
        }
        pendingTitle = null
        pendingDateTime = null
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { savePendingReminder() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ReminderPanel),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Default.EventNote, contentDescription = null, tint = ReminderAccent)
                Text(appText("calendar_reminders", Locale.getDefault().language), modifier = Modifier.weight(1f).padding(start = 10.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (expanded) "Collapse events" else "Add or view events", tint = ReminderAccent)
                }
            }
            if (expanded) {
            Column(Modifier.fillMaxWidth()) {
                Text(appText("reminder_date_label", Locale.getDefault().language) + " " + selectedDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy")), color = Color.White, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; status = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(appText("reminder_name", Locale.getDefault().language)) }
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it.take(5); status = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(appText("reminder_time", Locale.getDefault().language)) },
                    placeholder = { Text("09:30") }
                )
                Button(
                    onClick = {
                        val parsedTime = runCatching { LocalTime.parse(time.trim(), DateTimeFormatter.ofPattern("HH:mm")) }.getOrNull()
                        when {
                            title.isBlank() -> status = appText("reminder_name_required", Locale.getDefault().language)
                            parsedTime == null -> status = appText("reminder_time_format", Locale.getDefault().language)
                            else -> {
                                val dateTime = LocalDateTime.of(selectedDate, parsedTime)
                                if (!dateTime.isAfter(LocalDateTime.now())) {
                                    status = appText("reminder_future_required", Locale.getDefault().language)
                                } else {
                                    pendingTitle = title.trim()
                                    pendingDateTime = dateTime
                                    if (Build.VERSION.SDK_INT >= 33 &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        savePendingReminder()
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(appText("save_reminder", Locale.getDefault().language)) }
                status?.let { Text(it, color = ReminderAccent, fontSize = 12.sp) }
            }
            if (reminders.isNotEmpty()) {
                Text(appText("saved_reminders", Locale.getDefault().language), color = ReminderAccent, fontWeight = FontWeight.SemiBold)
                reminders.forEach { reminder ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(reminder.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(
                                java.time.Instant.ofEpochMilli(reminder.triggerAtMillis)
                                    .atZone(java.time.ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm")),
                                color = ReminderMuted,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = {
                            store.delete(reminder)
                            reminders.remove(reminder)
                            status = appText("reminder_deleted_status", Locale.getDefault().language)
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = appText("reminder_delete_action", Locale.getDefault().language), tint = ReminderMuted)
                        }
                    }
                }
            }
            }
        }
    }
}
