package com.ricardofrango.firebook.reports.pdf

import org.apache.pdfbox.pdmodel.font.PDFont

private const val ELLIPSIS = "…"

/** The width of [text] in [font] at [size], in points. */
fun textWidth(text: String, font: PDFont, size: Float): Float = font.getStringWidth(text) / 1000f * size

/**
 * [text] in at most [maxLines] lines no wider than [width]: broken at spaces, and inside a word only when the word alone
 * is too wide. When it does not fit, the last line ends with "…". Line breaks and other whitespace count as spaces.
 */
fun wrap(text: String, font: PDFont, size: Float, width: Float, maxLines: Int): List<String> {
    require(maxLines >= 1) { "maxLines must be at least 1" }
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    val fits = { line: String -> textWidth(line, font, size) <= width }

    val lines = mutableListOf<String>()
    var current = ""
    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (fits(candidate)) {
            current = candidate
            continue
        }
        if (current.isNotEmpty()) lines.add(current)
        // A word wider than the line is broken where it stops fitting
        var rest = word
        while (rest.isNotEmpty() && !fits(rest)) {
            val cut = (1..rest.length).last { fits(rest.substring(0, it)) || it == 1 }
            lines.add(rest.substring(0, cut))
            rest = rest.substring(cut)
        }
        current = rest
    }
    if (current.isNotEmpty()) lines.add(current)

    if (lines.size <= maxLines) return lines
    val kept = lines.take(maxLines).toMutableList()
    var last = kept.last()
    while (last.isNotEmpty() && !fits(last.trimEnd() + ELLIPSIS)) last = last.dropLast(1)
    kept[kept.lastIndex] = last.trimEnd() + ELLIPSIS
    return kept
}

/** [text] on one line no wider than [width], ending with "…" when cut. */
fun fit(text: String, font: PDFont, size: Float, width: Float): String = wrap(text, font, size, width, 1).firstOrNull().orEmpty()

/** [text] with line breaks and tabs as spaces, and without the characters [font] cannot draw, so drawing it never fails. */
fun printable(text: String, font: PDFont): String {
    val out = StringBuilder()
    text.codePoints().forEach { codePoint ->
        val char = String(Character.toChars(codePoint))
        when {
            Character.isWhitespace(codePoint) -> out.append(' ')
            Character.isISOControl(codePoint) -> Unit
            runCatching { font.encode(char) }.isSuccess -> out.append(char)
        }
    }
    return out.toString()
}

/** A piece of text, bold or regular. */
data class Run(val text: String, val bold: Boolean)

/** [text] cut into runs at its `**` markers: what is between a pair of them is bold. */
fun boldRuns(text: String): List<Run> =
    text.split("**").mapIndexedNotNull { index, part -> if (part.isEmpty()) null else Run(part, bold = index % 2 == 1) }

/** The width of a line of words, one space between them, in points. */
fun lineWidth(words: List<List<Run>>, regular: PDFont, bold: PDFont, size: Float): Float =
    words.sumOf { wordWidth(it, regular, bold, size).toDouble() }.toFloat() +
        (words.size - 1).coerceAtLeast(0) * textWidth(" ", regular, size)

/** The width of one word made of runs. */
fun wordWidth(word: List<Run>, regular: PDFont, bold: PDFont, size: Float): Float =
    word.sumOf { textWidth(it.text, if (it.bold) bold else regular, size).toDouble() }.toFloat()

/**
 * [runs] in at most [maxLines] lines no wider than [width], broken at spaces. Each line is a list of words, and each word
 * a list of runs, so a bold name keeps the comma after it. When the text does not fit, the last line ends with "…". The
 * runs' text must already be [printable] in its font.
 */
fun wrapRuns(runs: List<Run>, regular: PDFont, bold: PDFont, size: Float, width: Float, maxLines: Int): List<List<List<Run>>> {
    require(maxLines >= 1) { "maxLines must be at least 1" }
    // Words: runs split at whitespace, the pieces between two spaces kept together
    val words = mutableListOf<MutableList<Run>>()
    var open = false
    for (run in runs) {
        run.text.split(Regex("(?<=\\s)|(?=\\s)")).filter { it.isNotEmpty() }.forEach { piece ->
            if (piece.isBlank()) {
                open = false
            } else {
                if (!open) words.add(mutableListOf())
                words.last().add(Run(piece, run.bold))
                open = true
            }
        }
    }
    val fits = { line: List<List<Run>> -> lineWidth(line, regular, bold, size) <= width }

    val lines = mutableListOf<MutableList<List<Run>>>()
    for (word in words) {
        val current = lines.lastOrNull()
        if (current != null && fits(current + listOf(word))) current.add(word) else lines.add(mutableListOf(word))
    }
    if (lines.size <= maxLines) return lines

    val kept = lines.take(maxLines).toMutableList()
    val last = kept.last()
    val ellipsis = { line: List<List<Run>> ->
        line.dropLast(1) + listOf(line.last().dropLast(1) + Run(line.last().last().text + ELLIPSIS, line.last().last().bold))
    }
    while (last.size > 1 && !fits(ellipsis(last))) last.removeAt(last.lastIndex)
    kept[kept.lastIndex] = ellipsis(last).toMutableList()
    return kept
}
