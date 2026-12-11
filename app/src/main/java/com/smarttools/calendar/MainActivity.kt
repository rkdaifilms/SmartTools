package com.smarttools.calendar

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import io.github.sanamhub.nepdate.NepaliDate
import io.github.sanamhub.nepdate.Lang
import io.github.sanamhub.nepdate.patro.Patro

private val Ink = Color(0xFF10172A)
private val Panel = Color(0xFF1B2740)
private val Accent = Color(0xFFFFB84D)
private val Muted = Color(0xFF9EABC2)

class MainActivity : ComponentActivity() {
    private var speaker: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speaker = TextToSpeech(this) { }
        setContent { SmartToolsApp(onSpeak = { speaker?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "smarttools-clock") }) }
    }
    override fun onDestroy() {
        speaker?.stop()
        speaker?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun SmartToolsApp(onSpeak: (String) -> Unit) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Calendar", "Calculator", "Smart Clock", "Tools")
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, background = Ink, surface = Panel,
        onPrimary = Ink, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Ink, bottomBar = {
            NavigationBar(containerColor = Panel) {
                val icons = listOf(Icons.Default.CalendarMonth, Icons.Default.Calculate, Icons.Default.AccessTime, Icons.Default.Apps)
                tabs.forEachIndexed { i, label ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icons[i], contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Accent, indicatorColor = Ink, selectedTextColor = Accent, unselectedTextColor = Muted))
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Brush.verticalGradient(listOf(Color(0xFF17233B), Ink))).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("SMART TOOLS", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text(tabs[tab], color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Default.AutoAwesome, null, tint = Accent, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(18.dp))
                when (tab) {
                    0 -> CalendarScreen()
                    1 -> CalculatorScreen()
                    2 -> ClockScreen(onSpeak)
                    else -> ToolsScreen()
                }
            }
        }
    }
}

@Composable
private fun CalendarScreen() {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    val bsToday = runCatching { NepaliDate.ofGregorian(today.year, today.monthValue, today.dayOfMonth) }.getOrNull()
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value % 7
    val days = (List(offset) { null } + (1..month.lengthOfMonth()).map { it })
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Default.ChevronLeft, "Previous month", tint = Color.White) }
                Text(month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.year,
                    Modifier.weight(1f), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Default.ChevronRight, "Next month", tint = Color.White) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat").forEach { Text(it, color = Muted, modifier = Modifier.weight(1f), fontSize = 11.sp) }
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(columns = GridCells.Fixed(7), modifier = Modifier.height(300.dp), userScrollEnabled = false) {
                items(days) { day ->
                    Box(Modifier.padding(3.dp).aspectRatio(1f).background(
                        if (day != null && month.atDay(day) == today) Accent else Color.Transparent, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val gregorianDate = month.atDay(day)
                            val nepaliDay = runCatching {
                                NepaliDate.ofGregorian(gregorianDate.year, gregorianDate.monthValue, gregorianDate.dayOfMonth).dayOfMonth
                            }.getOrNull()
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$day", color = if (gregorianDate == today) Ink else Color.White,
                                    fontWeight = if (gregorianDate == today) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp)
                                if (nepaliDay != null) Text("$nepaliDay", color = if (gregorianDate == today) Ink else Muted, fontSize = 8.sp)
                            }
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("TODAY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(today.format(java.time.format.DateTimeFormatter.ofPattern("dd MMMM yyyy")), color = Muted)
            Spacer(Modifier.height(8.dp))
            if (bsToday != null) {
                Text("विक्रम संवत", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(bsToday.toLongString(lang = Lang.NEPALI), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                val patroInfo = Patro.info(bsToday)
                patroInfo.tithi?.nepali?.let { Text("तिथि: $it", color = Muted, fontSize = 12.sp) }
                if (patroInfo.isPublicHoliday) Text("आज सार्वजनिक बिदा हो", color = Accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                patroInfo.events.map { it.nepali }.take(2).forEach { Text("• $it", color = Muted, fontSize = 12.sp) }
            } else {
                Text("Bikram Sambat date is outside the supported conversion range.", color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text("BS conversion is offline. Holiday information is informational and may not cover every local observance.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CalculatorScreen() {
    var expression by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("0") }
    val history = remember { mutableStateListOf<Pair<String, String>>() }
    val keys = listOf("sin","cos","tan","÷","7","8","9","×","4","5","6","−","1","2","3","+","C","0",".","=","(",")","√","%","^")
    fun calculate() {
        try {
            val entered = expression
            val normalized = entered.replace('−', '-').replace("√", "sqrt")
            val answer = ExpressionEvaluator(normalized).evaluate()
            val formatted = if (answer == answer.toLong().toDouble()) answer.toLong().toString() else answer.toString()
            result = formatted
            if (entered.isNotBlank()) {
                history.add(0, entered to formatted)
                while (history.size > 10) history.removeAt(history.lastIndex)
            }
        } catch (_: Exception) {
            result = "Invalid expression"
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(expression.ifBlank { " " }, color = Muted, fontSize = 20.sp)
            Text(result, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            keys.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { key ->
                        Button(onClick = {
                            when (key) {
                                "C" -> { expression = ""; result = "0" }
                                "=" -> calculate()
                                "√" -> expression += "sqrt("
                                "sin", "cos", "tan" -> expression += "$key("
                                else -> expression += key
                            }
                        }, modifier = Modifier.weight(1f).height(52.dp), contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (key in listOf("=", "C")) Accent else Color(0xFF293854))) {
                            Text(key, color = if (key in listOf("=", "C")) Ink else Color.White, fontSize = 17.sp)
                        }
                    }
                    repeat(4-row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(7.dp))
            }
        }
    }
    if (history.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Calculation History", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { history.clear() }) { Text("Clear", color = Muted) }
                }
                history.forEach { (input, output) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(input, color = Muted, modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Text("= $output", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
    Text("Scientific calculator: +, −, ×, ÷, powers, brackets, percent, square root, sin, cos and tan (degrees). History keeps the last 10 calculations during this session.", color = Muted, fontSize = 12.sp)
}

@Composable
private fun ClockScreen(onSpeak: (String) -> Unit) {
    val formatter = remember { java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.getDefault()) }
    var currentTime by remember { mutableStateOf(java.time.LocalTime.now().format(formatter)) }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    var announced by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = java.time.LocalDateTime.now()
            currentTime = now.toLocalTime().format(formatter)
            currentDate = now.toLocalDate()
            kotlinx.coroutines.delay(1000)
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Schedule, null, tint = Accent, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(14.dp))
            Text(currentTime, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text(currentDate.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy")), color = Muted)
            Spacer(Modifier.height(20.dp))
            Button(onClick = {
                onSpeak("The time is $currentTime")
                announced = true
            }) { Icon(Icons.Default.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text("Speak current time") }
            if (announced) Text("Announcement sent to Android speech engine", color = Accent, fontSize = 12.sp)
        }
    }
}

private data class FxQuote(val rate: Double, val date: String)
private data class CachedFxRates(val fetchedAt: Long, val json: JSONObject)
private val fxRatesCache = mutableMapOf<String, CachedFxRates>()

private suspend fun fetchFxQuote(from: String, to: String): FxQuote = withContext(Dispatchers.IO) {
    val base = from.uppercase(Locale.ROOT)
    val target = to.uppercase(Locale.ROOT)
    val now = System.currentTimeMillis()
    val cached = synchronized(fxRatesCache) { fxRatesCache[base]?.takeIf { now - it.fetchedAt < 24L * 60L * 60L * 1000L } }
    val json = cached?.json ?: run {
        val connection = URL("https://open.er-api.com/v6/latest/$base")
            .openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (status !in 200..299) throw IllegalStateException("Rate provider returned HTTP $status")
            val response = JSONObject(body)
            if (response.optString("result") != "success") throw IllegalStateException("Unsupported base currency")
            synchronized(fxRatesCache) { fxRatesCache[base] = CachedFxRates(now, response) }
            response
        } finally {
            connection.disconnect()
        }
    }
    val rates = json.getJSONObject("rates")
    if (!rates.has(target)) throw IllegalArgumentException("Unsupported target currency")
    FxQuote(rates.getDouble(target), json.optString("time_last_update_utc", "Latest available"))
}

@Composable
private fun ToolsScreen() {
    var amount by remember { mutableStateOf("1") }
    var from by remember { mutableStateOf("USD") }
    var to by remember { mutableStateOf("NPR") }
    var result by remember { mutableStateOf<String?>(null) }
    var rateDate by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Currency Converter", color = Accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Daily reference rates · No API key · Cached for 24 hours", color = Muted, fontSize = 12.sp)
                Text("Rates by ExchangeRate-API · https://www.exchangerate-api.com", color = Muted, fontSize = 10.sp)
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it; result = null },
                    label = { Text("Amount") }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = from, onValueChange = { from = it.uppercase().take(3); result = null },
                        label = { Text("From (ISO code)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = to, onValueChange = { to = it.uppercase().take(3); result = null },
                        label = { Text("To (ISO code)") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Button(
                    onClick = {
                        val parsedAmount = amount.toDoubleOrNull()
                        if (parsedAmount == null || parsedAmount < 0.0 || from.length != 3 || to.length != 3) {
                            error = "Enter a valid amount and 3-letter currency codes."
                            result = null
                        } else {
                            loading = true
                            error = null
                            result = null
                            scope.launch {
                                try {
                                    val quote = fetchFxQuote(from, to)
                                    result = "%.2f %s = %.2f %s".format(Locale.US, parsedAmount, from, parsedAmount * quote.rate, to)
                                    rateDate = "Rate date: ${quote.date} · 1 ${from} = ${quote.rate} ${to}"
                                } catch (_: Exception) {
                                    error = "Could not load this currency pair. Check internet and currency codes."
                                } finally {
                                    loading = false
                                }
                            }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Convert")
                }
                result?.let { Text(it, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                if (rateDate.isNotBlank() && result != null) Text(rateDate, color = Muted, fontSize = 11.sp)
                error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp) }
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Translator", color = Accent, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Translation provider is not connected yet.", color = Muted, fontSize = 13.sp)
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Regional Calendar", color = Accent, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Nepal holiday and tithi data is available through the current Nepali calendar dataset. India, Pakistan and Bangladesh holiday packs still need verified regional sources.", color = Muted, fontSize = 13.sp)
            }
        }
    }
}
