package com.ricardofrango.firebook.reports.pdf

import kotlin.test.Test
import kotlin.test.assertEquals

class SignatureDrawingTest {
    @Test
    fun signatureStrokes_parsesMoveAndLine() {
        assertEquals(
            listOf(listOf(10f to 20f, 12f to 22f, 15.5f to 30f), listOf(300f to 100f, 310f to 90f)),
            signatureStrokes("M10 20 L12 22 L15.5 30 M300 100 L310 90"),
        )
    }

    @Test
    fun signatureStrokes_lineWithoutMove_startsAStroke() {
        assertEquals(listOf(listOf(1f to 2f, 3f to 4f)), signatureStrokes("L1 2 L3 4"))
    }

    @Test
    fun signatureStrokes_ignoresGarbage() {
        assertEquals(emptyList(), signatureStrokes(""))
        assertEquals(emptyList(), signatureStrokes("not a signature"))
        assertEquals(emptyList(), signatureStrokes("M 1"))
        assertEquals(listOf(listOf(5f to 6f)), signatureStrokes("Z M5 6 Q"))
    }
}
