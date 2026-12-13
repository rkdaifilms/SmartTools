package com.smarttools.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

private val puzzleGemColors = listOf(
    Color(0xFFFF557A), Color(0xFF47D7FF), Color(0xFFFFC857),
    Color(0xFF9B83FF), Color(0xFF52E0A2)
)

@Composable
internal fun ClockPuzzleArcade(appLanguage: String) {
    var mode by remember { mutableStateOf("MAZE") }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111D30)),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (appLanguage == "hi" || appLanguage == "ne") "3D भूलभुलैया • जेम मैच" else "3D MAZE • GEM MATCH", color = Color(0xFFFFD778), fontSize = 17.sp)
            Text(if (appLanguage == "hi" || appLanguage == "ne") "रास्ता खोजो, या तीन एक जैसे रत्न मिलाओ।" else "Find the path, or match three gems.", color = Color(0xFF9EADC2), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "MAZE", onClick = { mode = "MAZE" }, label = { Text(if (appLanguage == "hi" || appLanguage == "ne") "भूलभुलैया" else "Maze") })
                FilterChip(selected = mode == "MATCH", onClick = { mode = "MATCH" }, label = { Text(if (appLanguage == "hi" || appLanguage == "ne") "जेम मैच" else "Gem match") })
            }
            if (mode == "MAZE") MazePuzzleBoard(appLanguage) else GemMatchBoard(appLanguage)
        }
    }
}

@Composable
private fun MazePuzzleBoard(appLanguage: String) {
    val maze = remember { listOf("0011111", "1000001", "1111101", "1000101", "1010101", "1010001", "1111100") }
    var player by remember { mutableStateOf(0) }
    var moves by remember { mutableStateOf(0) }
    var complete by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFF080F1D))) {
        Canvas(
            Modifier.fillMaxWidth().padding(10.dp).pointerInput(player, complete) {
                detectTapGestures { point ->
                    if (complete) return@detectTapGestures
                    val cell = (this.size.width / 7f).coerceAtLeast(1f)
                    val col = (point.x / cell).toInt().coerceIn(0, 6)
                    val row = (point.y / cell).toInt().coerceIn(0, 6)
                    val target = row * 7 + col
                    val oldRow = player / 7
                    val oldCol = player % 7
                    if (kotlin.math.abs(row - oldRow) + kotlin.math.abs(col - oldCol) == 1 && maze[row][col] == '0') {
                        player = target
                        moves++
                        if (target == 48) complete = true
                    }
                }
            }
        ) {
            val cell = size.minDimension / 7f
            val ox = (size.width - cell * 7f) / 2f
            val oy = (size.height - cell * 7f) / 2f
            for (row in 0 until 7) for (col in 0 until 7) {
                val x = ox + col * cell
                val y = oy + row * cell
                val wall = maze[row][col] == '1'
                drawRoundRect(Color(0xFF030812), Offset(x + 2.dp.toPx(), y + 4.dp.toPx()), Size(cell - 3.dp.toPx(), cell - 3.dp.toPx()), CornerRadius(cell * .18f))
                drawRoundRect(
                    if (wall) Brush.verticalGradient(listOf(Color(0xFF526B8A), Color(0xFF1C2D47))) else Brush.verticalGradient(listOf(Color(0xFF17364C), Color(0xFF0D1A2B))),
                    Offset(x, y), Size(cell - 4.dp.toPx(), cell - 4.dp.toPx()), CornerRadius(cell * .18f)
                )
                if (wall) drawRoundRect(Color(0xFF9DB5D0).copy(alpha = .22f), Offset(x + cell * .12f, y + cell * .10f), Size(cell * .58f, cell * .045f), CornerRadius(cell * .04f))
            }
            val px = ox + (player % 7) * cell + cell * .5f
            val py = oy + (player / 7) * cell + cell * .5f
            drawCircle(Color(0xFFFFD778).copy(alpha = .28f), cell * .38f, Offset(px, py))
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFFFD778), Color(0xFFFF8C42)), Offset(px - cell * .1f, py - cell * .12f), cell * .28f), cell * .24f, Offset(px, py))
            drawCircle(Color(0xFF52E0A2), cell * .18f, Offset(ox + 6 * cell + cell * .5f, oy + 6 * cell + cell * .5f), style = Stroke(width = cell * .06f))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Text(if (complete) { if (appLanguage == "hi" || appLanguage == "ne") "रास्ता मिल गया! 🎉" else "Maze solved! 🎉" } else (if (appLanguage == "hi" || appLanguage == "ne") "चालें: " else "Moves: ") + moves, color = Color.White, modifier = Modifier.weight(1f))
        Button(onClick = { player = 0; moves = 0; complete = false }) { Text(if (appLanguage == "hi" || appLanguage == "ne") "फिर से" else "Reset") }
    }
    Text(if (appLanguage == "hi" || appLanguage == "ne") "सुनहरे गोले को हरे लक्ष्य तक ले जाने के लिए पास वाले खुले खाने पर टैप करें।" else "Tap an adjacent open tile to guide the golden orb to the green exit.", color = Color(0xFF9EADC2), fontSize = 11.sp)
}

@Composable
private fun GemMatchBoard(appLanguage: String) {
    val gems = remember { mutableStateListOf<Int>().apply { repeat(25) { add((it * 7 + it / 2 + 1) % puzzleGemColors.size) } } }
    var selected by remember { mutableStateOf(-1) }
    var score by remember { mutableStateOf(0) }
    var moves by remember { mutableStateOf(0) }
    fun matchingCells(): Set<Int> {
        val found = mutableSetOf<Int>()
        for (row in 0 until 5) {
            var col = 0
            while (col < 5) {
                val start = col
                val value = gems[row * 5 + col]
                while (col < 5 && gems[row * 5 + col] == value) col++
                if (col - start >= 3) for (c in start until col) found.add(row * 5 + c)
            }
        }
        for (col in 0 until 5) {
            var row = 0
            while (row < 5) {
                val start = row
                val value = gems[row * 5 + col]
                while (row < 5 && gems[row * 5 + col] == value) row++
                if (row - start >= 3) for (r in start until row) found.add(r * 5 + col)
            }
        }
        return found
    }
    fun tapCell(index: Int) {
        if (selected < 0) { selected = index; return }
        if (selected == index) { selected = -1; return }
        val adjacent = kotlin.math.abs(selected / 5 - index / 5) + kotlin.math.abs(selected % 5 - index % 5) == 1
        if (!adjacent) { selected = index; return }
        val first = selected
        val temp = gems[first]
        gems[first] = gems[index]
        gems[index] = temp
        val matched = matchingCells()
        if (matched.isEmpty()) {
            val undo = gems[first]
            gems[first] = gems[index]
            gems[index] = undo
        } else {
            score += matched.size * 10
            moves++
            matched.forEach { gems[it] = Random.nextInt(puzzleGemColors.size) }
        }
        selected = -1
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Text("⭐ $score", color = Color(0xFFFFD778), modifier = Modifier.weight(1f))
            Text((if (appLanguage == "hi" || appLanguage == "ne") "चालें: " else "Moves: ") + moves, color = Color.White)
            Spacer(Modifier.size(8.dp))
            Button(onClick = { repeat(25) { gems[it] = Random.nextInt(puzzleGemColors.size) }; selected = -1; score = 0; moves = 0 }) { Text(if (appLanguage == "hi" || appLanguage == "ne") "फिर से" else "Reset") }
        }
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFF080F1D)).padding(8.dp)
            .pointerInput(gems.toList(), selected) {
                detectTapGestures { point ->
                    val minSide = minOf(size.width, size.height).toFloat()
                    val gap = minSide * .025f
                    val cell = (minSide - gap * 6f) / 5f
                    val ox = (size.width.toFloat() - (cell * 5f + gap * 4f)) / 2f
                    val oy = (size.height.toFloat() - (cell * 5f + gap * 4f)) / 2f
                    val col = ((point.x - ox) / (cell + gap)).toInt()
                    val row = ((point.y - oy) / (cell + gap)).toInt()
                    if (row in 0..4 && col in 0..4) tapCell(row * 5 + col)
                }
            }) {
            val gap = size.minDimension * .025f
            val cell = (size.minDimension - gap * 6f) / 5f
            val ox = (size.width - (cell * 5f + gap * 4f)) / 2f
            val oy = (size.height - (cell * 5f + gap * 4f)) / 2f
            for (index in 0 until 25) {
                val x = ox + (index % 5) * (cell + gap)
                val y = oy + (index / 5) * (cell + gap)
                drawRoundRect(Color(0xFF020711), Offset(x + 2f, y + 4f), Size(cell, cell), CornerRadius(cell * .22f))
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF30445F), Color(0xFF142238))), Offset(x, y), Size(cell, cell), CornerRadius(cell * .22f))
                val gem = puzzleGemColors[gems[index]]
                drawCircle(gem.copy(alpha = .22f), cell * .37f, Offset(x + cell * .5f, y + cell * .48f))
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .95f), gem, gem.copy(alpha = .45f)), Offset(x + cell * .36f, y + cell * .32f), cell * .34f), cell * .27f, Offset(x + cell * .5f, y + cell * .48f))
                if (index == selected) drawRoundRect(Color(0xFFFFD778), Offset(x - 1f, y - 1f), Size(cell + 2f, cell + 2f), CornerRadius(cell * .22f), style = Stroke(width = 3f))
            }
        }
        Text(if (appLanguage == "hi" || appLanguage == "ne") "दो पास-पास के रत्न चुनें। तीन या अधिक एक जैसे रत्न मिलाएँ।" else "Select two adjacent gems. Match three or more of the same color.", color = Color(0xFF9EADC2), fontSize = 11.sp)
    }
}
