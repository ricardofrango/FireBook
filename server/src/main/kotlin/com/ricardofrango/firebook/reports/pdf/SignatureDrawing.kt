package com.ricardofrango.firebook.reports.pdf

import org.apache.pdfbox.pdmodel.PDPageContentStream

/** The box the apps' signature pad records in (the app's `VisitSignatures.SIGNATURE_WIDTH` and `SIGNATURE_HEIGHT`). */
const val SIGNATURE_BOX_WIDTH = 600f
const val SIGNATURE_BOX_HEIGHT = 200f

private val TOKENS = Regex("[ML]|-?\\d+(?:\\.\\d+)?")

/**
 * The strokes of signature path data made of `M x y` and `L x y` commands, by the same rules as the app's
 * `SignaturePad`: `M` starts a stroke, `L` adds to the last one (or starts one if there is none), anything else is
 * skipped. Points are in the 600×200 box, y downwards.
 */
fun signatureStrokes(path: String): List<List<Pair<Float, Float>>> {
    val strokes = mutableListOf<MutableList<Pair<Float, Float>>>()
    val tokens = TOKENS.findAll(path).map { it.value }.toList()
    var i = 0
    while (i < tokens.size) {
        val command = tokens[i]
        if ((command == "M" || command == "L") && i + 2 < tokens.size) {
            val x = tokens[i + 1].toFloatOrNull()
            val y = tokens[i + 2].toFloatOrNull()
            if (x != null && y != null) {
                if (command == "M" || strokes.isEmpty()) strokes.add(mutableListOf())
                strokes.last().add(x to y)
            }
            i += 3
        } else {
            i++
        }
    }
    return strokes
}

/**
 * Draws signature [path] as lines inside the cell whose bottom-left corner is ([x], [y]), keeping the 600×200 box's
 * proportions and centred in the cell. Strokes of a single point are left out, as the app draws nothing for them.
 */
fun PDPageContentStream.drawSignature(path: String, x: Float, y: Float, width: Float, height: Float) {
    val strokes = signatureStrokes(path).filter { it.size > 1 }
    if (strokes.isEmpty()) return
    val scale = minOf(width / SIGNATURE_BOX_WIDTH, height / SIGNATURE_BOX_HEIGHT)
    val left = x + (width - SIGNATURE_BOX_WIDTH * scale) / 2
    val top = y + height - (height - SIGNATURE_BOX_HEIGHT * scale) / 2
    saveGraphicsState()
    setLineWidth(0.8f)
    setLineCapStyle(1)
    setLineJoinStyle(1)
    strokes.forEach { points ->
        points.forEachIndexed { index, (px, py) ->
            val pdfX = left + px * scale
            val pdfY = top - py * scale
            if (index == 0) moveTo(pdfX, pdfY) else lineTo(pdfX, pdfY)
        }
    }
    stroke()
    restoreGraphicsState()
}
