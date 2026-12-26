package com.smarttools.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WorldPanel = Color(0xFF1B2740)
private val WorldGold = Color(0xFFFFB84D)
private val WorldMuted = Color(0xFF9EABC2)

@Composable
fun WorldClockCard(language: String = Locale.getDefault().language, selectedCountryCode: String = "NP") {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var search by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var visibleCount by remember { mutableIntStateOf(12) }
    val context = LocalContext.current
    var cities by remember { mutableStateOf(emptyList<OfflineCity>()) }
    val displayLocale = remember(language) { Locale.forLanguageTag(language) }
    val datePattern = remember(displayLocale) { DateTimeFormatter.ofPattern("EEE, dd MMM", displayLocale) }
    val timePattern = remember(displayLocale) { DateTimeFormatter.ofPattern("HH:mm:ss", displayLocale) }

    LaunchedEffect(context, selectedCountryCode) {
        cities = withContext(Dispatchers.IO) { OfflineCityDatabase.load(context, selectedCountryCode) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            tick = System.currentTimeMillis()
            delay(1000)
        }
    }
    LaunchedEffect(search) { visibleCount = 12 }

    val matchingCities = remember(cities, search, language, expanded, selectedCountryCode) {
        val term = search.trim()
        val countryCities = cities.filter { it.countryCode.equals(selectedCountryCode, ignoreCase = true) }
        if (term.isBlank()) {
            if (expanded) countryCities.take(40) else countryCities.take(12)
        } else {
            countryCities.asSequence().filter { city ->
                city.name.contains(term, true) ||
                    city.asciiName.contains(term, true) ||
                    city.countryCode.contains(term, true) ||
                    city.countryName(language).contains(term, true) ||
                    city.timeZoneId.contains(term, true)
            }.sortedWith(compareBy<OfflineCity>(
                { if (it.name.equals(term, true) || it.asciiName.equals(term, true)) 0 else 1 },
                { if (it.name.startsWith(term, true) || it.asciiName.startsWith(term, true)) 0 else 1 },
                { it.name }
            )).take(250).toList()
        }
    }
    val shownCities = matchingCities.take(visibleCount)

    Card(colors = CardDefaults.cardColors(containerColor = WorldPanel), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(appText("world", language), color = WorldGold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text(appText("world_sub", language), color = WorldMuted, fontSize = 12.sp)
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(when (language) { "hi" -> "शहर या देश खोजें"; "ne" -> "सहर वा देश खोज्नुहोस्"; "bn" -> "শহর বা দেশ খুঁজুন"; "ur" -> "شہر یا ملک تلاش کریں"; else -> "Search city or country" }) },
                placeholder = { Text(when (language) { "hi" -> "जैसे Kathmandu, Tokyo, Nepal"; "ne" -> "जस्तै Kathmandu, Tokyo, Nepal"; "bn" -> "যেমন Kathmandu, Tokyo, Nepal"; "ur" -> "مثلاً Kathmandu, Tokyo, Nepal"; else -> "e.g. Kathmandu, Tokyo, Nepal" }) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = WorldGold, unfocusedBorderColor = WorldMuted,
                    focusedLabelColor = WorldGold, unfocusedLabelColor = WorldMuted,
                    cursorColor = WorldGold
                )
            )
            if (cities.isEmpty()) {
                Text(if (language == "hi") "ऑफ़लाइन शहर सूची लोड हो रही है…" else "Loading offline city list…", color = WorldMuted, fontSize = 12.sp)
            } else if (shownCities.isEmpty()) {
                Text(if (language == "hi") "कोई शहर नहीं मिला। दूसरा नाम खोजें।" else "No city found. Try another name.", color = WorldMuted, fontSize = 12.sp)
            }
            shownCities.forEach { city ->
                val time = remember(tick, city.timeZoneId) {
                    runCatching { ZonedDateTime.now(ZoneId.of(city.timeZoneId)) }.getOrNull()
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(city.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(city.countryName(language) + " · " + city.timeZoneId, color = WorldMuted, fontSize = 10.sp, softWrap = true)
                        if (time != null) Text(time.format(datePattern), color = WorldMuted, fontSize = 10.sp)
                    }
                    Text(time?.format(timePattern) ?: "--:--", color = WorldGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (city != shownCities.lastOrNull()) HorizontalDivider(color = Color(0xFF293750), thickness = 1.dp)
            }
            if (matchingCities.size > shownCities.size) {
                TextButton(onClick = { visibleCount = (visibleCount + 20).coerceAtMost(matchingCities.size) }, modifier = Modifier.align(Alignment.End)) {
                    Text(if (language == "hi") "और शहर दिखाएँ" else "Show more cities", color = WorldGold)
                }
            }
            if (search.isBlank()) {
                TextButton(onClick = { expanded = !expanded; visibleCount = 40 }, modifier = Modifier.align(Alignment.End)) {
                    Text(if (expanded) {
                        if (language == "hi") "मुख्य शहर दिखाएँ" else "Show popular cities"
                    } else {
                        if (language == "hi") "और शहर ब्राउज़ करें" else "Browse more cities"
                    }, color = WorldGold)
                }
            }
            Text(
                if (language == "hi") "ऑफ़लाइन शहर डेटाबेस · GeoNames · ${cities.size} शहर" else "Offline city database · GeoNames · ${cities.size} cities",
                color = WorldMuted, fontSize = 10.sp
            )
        }
    }
}
