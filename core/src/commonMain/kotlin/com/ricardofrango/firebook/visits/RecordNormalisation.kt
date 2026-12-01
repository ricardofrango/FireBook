package com.ricardofrango.firebook.visits

import com.ricardofrango.firebook.visits.api.VisitRecordDto

/*
 * How the server stores a visit record. The server and the device both use these, so a record the device thinks
 * unchanged is one the server also takes as unchanged (and keeps its version).
 */

/** Trimmed text, or null when nothing is left. */
fun cleanText(text: String?): String? = text?.trim()?.takeIf { it.isNotEmpty() }

/** Only a rejection says whether the extinguisher stayed operational on site; otherwise it is not kept. */
fun keptOperationalOnSite(result: VisitResult?, operationalOnSite: Boolean?): Boolean? =
    operationalOnSite.takeIf { result == VisitResult.REJECTED }

/**
 * A measure as the database keeps it: two decimals, half rounded away from zero, from the value's shortest decimal
 * form (the same as `BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()`).
 */
fun storedMeasure(value: Double): Double {
    if (value.isNaN() || value.isInfinite()) return value
    var text = value.toString()
    val negative = text.startsWith("-")
    if (negative) text = text.substring(1)
    val exponentAt = text.indexOfFirst { it == 'e' || it == 'E' }
    val mantissa = if (exponentAt < 0) text else text.substring(0, exponentAt)
    val exponent = if (exponentAt < 0) 0 else text.substring(exponentAt + 1).removePrefix("+").toInt()
    val intPart = mantissa.substringBefore('.')
    val fracPart = mantissa.substringAfter('.', "")
    var digits = intPart + fracPart
    var point = intPart.length + exponent
    if (point < 0) {
        digits = "0".repeat(-point) + digits
        point = 0
    }
    val keep = point + 2
    if (digits.length <= keep) return value + 0.0
    var head = digits.substring(0, keep)
    if (digits[keep] >= '5') head = incremented(head)
    val integer = head.substring(0, head.length - 2).ifEmpty { "0" }
    val result = "$integer.${head.takeLast(2)}".toDouble()
    // + 0.0 turns -0.0 into 0.0, as BigDecimal has no negative zero
    return (if (negative) -result else result) + 0.0
}

/** [digits] plus one, as a decimal number. */
private fun incremented(digits: String): String {
    val chars = digits.toCharArray()
    var i = chars.size - 1
    while (i >= 0) {
        if (chars[i] == '9') {
            chars[i] = '0'
            i--
        } else {
            chars[i] = chars[i] + 1
            return chars.concatToString()
        }
    }
    return "1" + chars.concatToString()
}

/** The record as the server stores it and reads it back: text trimmed, measures to two decimals. */
fun VisitRecordDto.normalised(): VisitRecordDto = copy(
    pressureBar = pressureBar?.let(::storedMeasure),
    finalWeightKg = finalWeightKg?.let(::storedMeasure),
    powderBatch = cleanText(powderBatch),
    conditionsNote = cleanText(conditionsNote),
    replacedParts = cleanText(replacedParts),
    observations = cleanText(observations),
    rejections = rejections.map { it.copy(component = cleanText(it.component), description = cleanText(it.description)) },
    operationalOnSite = keptOperationalOnSite(result, operationalOnSite),
)
