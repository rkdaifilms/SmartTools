package com.smarttools.calendar

/**
 * Encodes calculator history using real separators and reads the escaped
 * representation written by earlier app versions for backward compatibility.
 */
internal object CalculatorHistoryCodec {
    private const val HISTORY_LIMIT = 100

    fun decode(saved: String): List<Pair<String, String>> {
        if (saved.isEmpty()) return emptyList()
        val separator = '\u001F'
        val legacySeparator = "\\u001F"
        val lines = if (saved.contains(separator)) {
            saved.split('\n')
        } else if (saved.contains(legacySeparator)) {
            saved.split("\\n")
        } else {
            return emptyList()
        }
        val activeSeparator = if (saved.contains(separator)) separator.toString() else legacySeparator
        return lines.mapNotNull { line ->
            val splitAt = line.indexOf(activeSeparator)
            if (splitAt < 0) null
            else line.substring(0, splitAt) to line.substring(splitAt + activeSeparator.length)
        }.take(HISTORY_LIMIT)
    }

    fun encode(history: List<Pair<String, String>>): String =
        history.take(HISTORY_LIMIT).joinToString("\n") { (input, output) ->
            "$input\u001F$output"
        }
}
