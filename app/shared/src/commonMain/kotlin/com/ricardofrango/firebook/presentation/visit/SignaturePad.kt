package com.ricardofrango.firebook.presentation.visit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import kotlin.math.roundToInt

/**
 * A box to sign with a finger or the mouse. [path] is SVG path data ("M10 20 L12 22 …") in a
 * [VisitSignatures.SIGNATURE_WIDTH]×[VisitSignatures.SIGNATURE_HEIGHT] box, whatever the size on screen; each finished
 * stroke is added to it through [onChange].
 */
@Composable
fun SignaturePad(path: String, onChange: (String) -> Unit, description: String, state: String, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val current = remember { mutableStateListOf<Offset>() }
    val latestPath = rememberUpdatedState(path)
    val latestOnChange = rememberUpdatedState(onChange)
    val shape = MaterialTheme.shapes.medium
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(VisitSignatures.SIGNATURE_WIDTH / VisitSignatures.SIGNATURE_HEIGHT)
            .background(colors.surface, shape)
            .border(1.dp, colors.outline, shape)
            .semantics {
                contentDescription = description
                stateDescription = state
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val scale = VisitSignatures.SIGNATURE_WIDTH / size.width
                // From the first touch, not after a drag threshold, and consumed so the page does not scroll while signing
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    current.clear()
                    current.add(down.position * scale)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        current.add(change.position * scale)
                        change.consume()
                    }
                    if (current.size > 1) latestOnChange.value(appendStroke(latestPath.value, current))
                    current.clear()
                }
            },
    ) {
        val scale = size.width / VisitSignatures.SIGNATURE_WIDTH
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val drawn = Path()
        parseStrokes(path).forEach { points -> addStroke(drawn, points, scale) }
        addStroke(drawn, current, scale)
        drawPath(drawn, colors.onSurface, style = stroke)
    }
}

private fun addStroke(path: Path, points: List<Offset>, scale: Float) {
    points.forEachIndexed { index, p -> if (index == 0) path.moveTo(p.x * scale, p.y * scale) else path.lineTo(p.x * scale, p.y * scale) }
}

/** [path] with [points] added as one more stroke, rounded to whole units of the signature box. */
internal fun appendStroke(path: String, points: List<Offset>): String {
    val stroke = points.mapIndexed { index, p ->
        val x = p.x.coerceIn(0f, VisitSignatures.SIGNATURE_WIDTH).roundToInt()
        val y = p.y.coerceIn(0f, VisitSignatures.SIGNATURE_HEIGHT).roundToInt()
        (if (index == 0) "M" else "L") + "$x $y"
    }.joinToString(" ")
    return if (path.isBlank()) stroke else "$path $stroke"
}

/** The strokes of SVG path data made of "M x y" and "L x y" commands. */
internal fun parseStrokes(path: String): List<List<Offset>> {
    val strokes = mutableListOf<MutableList<Offset>>()
    val tokens = Regex("[ML]|-?\\d+(?:\\.\\d+)?").findAll(path).map { it.value }.toList()
    var i = 0
    while (i < tokens.size) {
        val command = tokens[i]
        if ((command == "M" || command == "L") && i + 2 < tokens.size) {
            val x = tokens[i + 1].toFloatOrNull()
            val y = tokens[i + 2].toFloatOrNull()
            if (x != null && y != null) {
                if (command == "M" || strokes.isEmpty()) strokes.add(mutableListOf())
                strokes.last().add(Offset(x, y))
            }
            i += 3
        } else {
            i++
        }
    }
    return strokes
}
