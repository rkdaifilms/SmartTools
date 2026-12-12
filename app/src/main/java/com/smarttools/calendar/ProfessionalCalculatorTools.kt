package com.smarttools.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.sqrt

private val ProPanel = Color(0xFF1B2740)
private val ProAccent = Color(0xFFFFB84D)
private val ProMuted = Color(0xFF9EABC2)

private val unitSets = mapOf(
    "Length" to listOf("m", "km", "cm", "mm", "ft", "in", "mi"),
    "Mass" to listOf("kg", "g", "mg", "lb"),
    "Temperature" to listOf("°C", "°F", "K"),
    "Pressure" to listOf("Pa", "kPa", "bar", "psi"),
    "Energy" to listOf("J", "kJ", "cal", "kWh"),
    "Power" to listOf("W", "kW", "hp"),
    "Angle" to listOf("deg", "rad")
)

private fun convertEngineering(value: Double, category: String, from: String, to: String): Double {
    if (category == "Temperature") {
        val kelvin = when (from) {
            "°C" -> value + 273.15
            "°F" -> (value - 32.0) * 5.0 / 9.0 + 273.15
            "K" -> value
            else -> error("Unknown temperature unit")
        }
        return when (to) {
            "°C" -> kelvin - 273.15
            "°F" -> (kelvin - 273.15) * 9.0 / 5.0 + 32.0
            "K" -> kelvin
            else -> error("Unknown temperature unit")
        }
    }
    val factors = when (category) {
        "Length" -> mapOf("m" to 1.0, "km" to 1000.0, "cm" to .01, "mm" to .001, "ft" to .3048, "in" to .0254, "mi" to 1609.344)
        "Mass" -> mapOf("kg" to 1.0, "g" to .001, "mg" to .000001, "lb" to .45359237)
        "Pressure" -> mapOf("Pa" to 1.0, "kPa" to 1000.0, "bar" to 100000.0, "psi" to 6894.757293)
        "Energy" -> mapOf("J" to 1.0, "kJ" to 1000.0, "cal" to 4.184, "kWh" to 3600000.0)
        "Power" -> mapOf("W" to 1.0, "kW" to 1000.0, "hp" to 745.699872)
        "Angle" -> mapOf("deg" to Math.PI / 180.0, "rad" to 1.0)
        else -> error("Unsupported unit category")
    }
    val converted = value * (factors[from] ?: error("Unknown source unit")) / (factors[to] ?: error("Unknown target unit"))
    require(converted.isFinite()) { "Result is outside the supported numeric range" }
    return converted
}

@Composable
internal fun ProfessionalCalculatorTools() {
    var selectedTool by remember { mutableStateOf("Scientific") }
    var scientificInput by remember { mutableStateOf("log(100)+sqrt(81)") }
    var scientificResult by remember { mutableStateOf("") }
    var statsInput by remember { mutableStateOf("12, 18, 24, 30, 36") }
    var statsResult by remember { mutableStateOf("") }
    var birthInput by remember { mutableStateOf("2000-01-01") }
    var birthResult by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Length") }
    var amount by remember { mutableStateOf("1") }
    var fromUnit by remember { mutableStateOf("m") }
    var toUnit by remember { mutableStateOf("km") }
    var unitResult by remember { mutableStateOf("") }

    Spacer(Modifier.height(16.dp))
    Text(appText("calculator_lab", Locale.getDefault().language), color = ProAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    Text(appText("calculator_sub", Locale.getDefault().language), color = ProMuted, fontSize = 12.sp)
    Spacer(Modifier.height(8.dp))
    val uiLanguage = Locale.getDefault().language
    val toolLabels = when (uiLanguage) {
        "hi" -> listOf("विज्ञान", "इंजीनियरिंग", "आँकड़े", "तारीख")
        "ne" -> listOf("विज्ञान", "इन्जिनियरिङ", "तथ्याङ्क", "मिति")
        "bn" -> listOf("বিজ্ঞান", "ইঞ্জিনিয়ারিং", "পরিসংখ্যান", "তারিখ")
        "ur" -> listOf("سائنس", "انجینئرنگ", "اعداد", "تاریخ")
        else -> listOf("Scientific", "Eng", "Stats", "Date")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf("Scientific", "Engineering", "Statistics", "Date").forEachIndexed { index, tool ->
            TextButton(
                onClick = { selectedTool = tool },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
            ) {
                Text(
                    toolLabels[index],
                    color = if (selectedTool == tool) ProAccent else Color.White,
                    fontSize = 10.sp,
                    fontWeight = if (selectedTool == tool) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = ProPanel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (selectedTool) {
                "Scientific" -> {
                    Text(appText("scientific", Locale.getDefault().language), color = ProAccent, fontWeight = FontWeight.Bold)
                    Text(appText("functions_note", Locale.getDefault().language), color = ProMuted, fontSize = 12.sp)
                    OutlinedTextField(value = scientificInput, onValueChange = { scientificInput = it }, label = { Text(appText("expression", Locale.getDefault().language)) }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        scientificResult = runCatching {
                            val answer = ExpressionEvaluator(scientificInput).evaluate()
                            String.format(Locale.US, "%.12g", answer)
                        }.getOrElse { "Invalid expression — check syntax and domain." }
                    }, modifier = Modifier.fillMaxWidth()) { Text(appText("calculate", Locale.getDefault().language)) }
                    if (scientificResult.isNotBlank()) Text(scientificResult, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                "Engineering" -> {
                    Text(appText("unit_converter", Locale.getDefault().language), color = ProAccent, fontWeight = FontWeight.Bold)
                    UnitDropdown(appText("category", Locale.getDefault().language), category, unitSets.keys.toList()) {
                        category = it
                        val choices = unitSets.getValue(it)
                        fromUnit = choices.first()
                        toUnit = choices.last()
                        unitResult = ""
                    }
                    OutlinedTextField(value = amount, onValueChange = { amount = it; unitResult = "" }, label = { Text(appText("value", Locale.getDefault().language)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    UnitDropdown(appText("from", Locale.getDefault().language), fromUnit, unitSets.getValue(category)) { fromUnit = it; unitResult = "" }
                    UnitDropdown(appText("to", Locale.getDefault().language), toUnit, unitSets.getValue(category)) { toUnit = it; unitResult = "" }
                    Button(onClick = {
                        unitResult = runCatching {
                            val value = amount.toDoubleOrNull() ?: error("Enter a valid number")
                            String.format(Locale.US, "%.10g", convertEngineering(value, category, fromUnit, toUnit)) + " " + toUnit
                        }.getOrElse { it.message ?: "Conversion failed" }
                    }, modifier = Modifier.fillMaxWidth()) { Text(appText("convert_units", Locale.getDefault().language)) }
                    if (unitResult.isNotBlank()) Text(unitResult, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Length · mass · temperature · pressure · energy · power · angle", color = ProMuted, fontSize = 11.sp)
                }
                "Statistics" -> {
                    Text(appText("statistics", Locale.getDefault().language), color = ProAccent, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = statsInput, onValueChange = { statsInput = it }, label = { Text(appText("numbers_hint", Locale.getDefault().language)) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Button(onClick = {
                        statsResult = runCatching {
                            val values = statsInput.split(Regex("[,;\\s]+")).filter { it.isNotBlank() }.map {
                                it.toDoubleOrNull()?.takeIf { n -> n.isFinite() } ?: error("Invalid number")
                            }.sorted()
                            require(values.isNotEmpty()) { "Enter at least one number" }
                            val mean = values.average()
                            val median = if (values.size % 2 == 1) values[values.size / 2] else (values[values.size / 2 - 1] + values[values.size / 2]) / 2.0
                            val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
                            "Count: ${values.size}\nMean: ${mean}\nMedian: ${median}\nPopulation SD: ${sqrt(variance)}\nMin: ${values.first()}\nMax: ${values.last()}"
                        }.getOrElse { it.message ?: "Could not calculate statistics" }
                    }, modifier = Modifier.fillMaxWidth()) { Text(appText("analyze", Locale.getDefault().language)) }
                    if (statsResult.isNotBlank()) Text(statsResult, color = Color.White, fontSize = 14.sp)
                }
                else -> {
                    Text(appText("birthday_calc", Locale.getDefault().language), color = ProAccent, fontWeight = FontWeight.Bold)
                    Text(appText("birth_format_note", Locale.getDefault().language), color = ProMuted, fontSize = 12.sp)
                    OutlinedTextField(value = birthInput, onValueChange = { birthInput = it }, label = { Text(appText("birth_date", Locale.getDefault().language)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        birthResult = runCatching {
                            val birth = LocalDate.parse(birthInput.trim())
                            val today = LocalDate.now()
                            require(!birth.isAfter(today)) { "Date cannot be in the future" }
                            val age = Period.between(birth, today)
                            var next = runCatching { birth.withYear(today.year) }.getOrElse { LocalDate.of(today.year, 2, 28) }
                            if (next.isBefore(today)) next = runCatching { birth.withYear(today.year + 1) }.getOrElse { LocalDate.of(today.year + 1, 2, 28) }
                            "Born on: ${birth.dayOfWeek}\nAge: ${age.years} years, ${age.months} months, ${age.days} days\nNext birthday: ${next}\nWeekday: ${next.dayOfWeek}\nDays remaining: ${ChronoUnit.DAYS.between(today, next)}"
                        }.getOrElse { it.message ?: "Enter a valid date" }
                    }, modifier = Modifier.fillMaxWidth()) { Text(appText("calculate_age", Locale.getDefault().language)) }
                    if (birthResult.isNotBlank()) Text(birthResult, color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
    Text("General-purpose calculations · verify critical results.", color = ProMuted, fontSize = 11.sp)
}

@Composable
private fun UnitDropdown(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember(label) { mutableStateOf(false) }
    Column {
        Text(label, color = ProMuted, fontSize = 11.sp)
        androidx.compose.foundation.layout.Box {
            Button(onClick = { expanded = true }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF293854)), modifier = Modifier.fillMaxWidth()) {
                Text(value, color = Color.White)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
                }
            }
        }
    }
}
