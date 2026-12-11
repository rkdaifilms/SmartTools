package com.smarttools.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BirthdayPanel = Color(0xFF1B2740)
private val BirthdayAccent = Color(0xFFFFB84D)
private val BirthdayMuted = Color(0xFF9EABC2)

private data class SavedBirthday(val id: Long, val name: String, val date: LocalDate)

@Composable
internal fun BirthdayEventsCard() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("smarttools_birthdays", android.content.Context.MODE_PRIVATE) }
    val birthdays = remember {
        mutableStateListOf<SavedBirthday>().apply {
            val raw = prefs.getString("items", "[]") ?: "[]"
            runCatching {
                val array = JSONArray(raw)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(SavedBirthday(item.getLong("id"), item.getString("name"), LocalDate.parse(item.getString("date"))))
                }
            }
        }
    }
    var name by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    fun persist() {
        val array = JSONArray()
        birthdays.forEach { b ->
            array.put(JSONObject().put("id", b.id).put("name", b.name).put("date", b.date.toString()))
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
    fun nextDate(birthday: SavedBirthday): LocalDate {
        val monthDay = MonthDay.from(birthday.date)
        fun forYear(year: Int): LocalDate =
            if (birthday.date.monthValue == 2 && birthday.date.dayOfMonth == 29 && !java.time.Year.isLeap(year.toLong())) {
                LocalDate.of(year, 2, 28)
            } else monthDay.atYear(year)
        var candidate = forYear(today.year)
        if (candidate.isBefore(today)) candidate = forYear(today.year + 1)
        return candidate
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = BirthdayPanel), shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Default.Cake, contentDescription = null, tint = BirthdayAccent)
                Text(appText("birthday_events", Locale.getDefault().language), modifier = Modifier.weight(1f).padding(start = 10.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (expanded) "Collapse birthdays" else "Add or view birthdays", tint = BirthdayAccent)
                }
            }
            if (expanded) {
            OutlinedTextField(value = name, onValueChange = { name = it; error = null }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(appText("person_name", Locale.getDefault().language)) })
            OutlinedTextField(value = dateText, onValueChange = { dateText = it; error = null }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(appText("birth_date_format", Locale.getDefault().language)) }, placeholder = { Text("2000-04-15") })
            Button(onClick = {
                val parsed = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
                when {
                    name.isBlank() -> error = appText("birthday_name_required", Locale.getDefault().language)
                    parsed == null || parsed.isAfter(today) -> error = appText("birthday_date_invalid", Locale.getDefault().language)
                    birthdays.any { it.name.equals(name.trim(), true) && it.date == parsed } -> error = appText("birthday_duplicate", Locale.getDefault().language)
                    else -> {
                        birthdays.add(SavedBirthday(System.currentTimeMillis(), name.trim(), parsed))
                        persist(); name = ""; dateText = ""; error = null
                    }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(appText("save_birthday", Locale.getDefault().language)) }
            error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp) }
            if (birthdays.isEmpty()) {
                Text(appText("no_birthdays", Locale.getDefault().language), color = BirthdayMuted, fontSize = 13.sp)
            } else {
                val ordered = birthdays.sortedBy { ChronoUnit.DAYS.between(today, nextDate(it)) }
                ordered.forEach { birthday ->
                    val next = nextDate(birthday)
                    val days = ChronoUnit.DAYS.between(today, next)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(birthday.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("${appText("birthday_born", Locale.getDefault().language)} ${birthday.date.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault()))} · ${appText("birthday_next", Locale.getDefault().language)} ${next.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault()))}", color = BirthdayMuted, fontSize = 11.sp)
                            Text(if (days == 0L) appText("birthday_today", Locale.getDefault().language) else appText("birthday_in_days", Locale.getDefault().language).replace("{days}", days.toString()), color = BirthdayAccent, fontSize = 12.sp)
                        }
                        IconButton(onClick = { birthdays.remove(birthday); persist() }) {
                            Icon(Icons.Default.Delete, contentDescription = appText("birthday_delete", Locale.getDefault().language), tint = BirthdayMuted)
                        }
                    }
                    HorizontalDivider(color = BirthdayMuted.copy(alpha = 0.18f))
                }
            }
            }
        }
    }
}
