package com.ricardofrango.firebook.reports.pdf

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType0Font
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PdfTextTest {
    private val document = PDDocument()
    private val font = PDType0Font.load(document, javaClass.getResourceAsStream("/report/fonts/inter_regular.ttf")!!, true)
    private val bold = PDType0Font.load(document, javaClass.getResourceAsStream("/report/fonts/inter_bold.ttf")!!, true)

    @AfterTest
    fun close() = document.close()

    @Test
    fun wrap_keepsShortTextOnOneLine() {
        assertEquals(listOf("Sem observações."), wrap("Sem observações.", font, 8f, 200f, 2))
    }

    @Test
    fun wrap_breaksAtSpaces() {
        val lines = wrap("Cavilha, selo, mangueira e difusor", font, 8f, 60f, 5)
        assertTrue(lines.size > 1)
        assertEquals("Cavilha, selo, mangueira e difusor", lines.joinToString(" "))
        lines.forEach { assertTrue(textWidth(it, font, 8f) <= 60f, "\"$it\" is wider than the cell") }
    }

    @Test
    fun wrap_cutsWithEllipsis() {
        val text = "palavra ".repeat(60).trim()
        val lines = wrap(text, font, 8f, 100f, 2)
        assertEquals(2, lines.size)
        assertTrue(lines.last().endsWith("…"))
        lines.forEach { assertTrue(textWidth(it, font, 8f) <= 100f, "\"$it\" is wider than the cell") }
    }

    @Test
    fun wrap_breaksAWordWiderThanTheLine() {
        val lines = wrap("SN-0000000000000000000000000000", font, 8f, 40f, 10)
        assertTrue(lines.size > 1)
        assertEquals("SN-0000000000000000000000000000", lines.joinToString(""))
        lines.forEach { assertTrue(textWidth(it, font, 8f) <= 40f) }
    }

    @Test
    fun wrap_noRoomAtAll_givesTheEllipsis() {
        assertEquals(listOf("…"), wrap("Condomínio", font, 8f, -5f, 1))
    }

    @Test
    fun wrap_blankText_noLines() {
        assertEquals(emptyList(), wrap("  ", font, 8f, 100f, 2))
    }

    @Test
    fun printable_replacesLineBreaks_andDropsWhatTheFontCannotDraw() {
        assertEquals("a b c", printable("a\nb\tc\u0007", font))
        assertEquals("ok ", printable("ok \u4E2D", font))
    }

    @Test
    fun boldRuns_splitsAtTheMarkers() {
        assertEquals(
            listOf(Run("Eu ", false), Run("Maria", true), Run(", registada na ", false), Run("ANEPC sob o nº 1", true)),
            boldRuns("Eu **Maria**, registada na **ANEPC sob o nº 1**"),
        )
        assertEquals(listOf(Run("sem marcas", false)), boldRuns("sem marcas"))
    }

    @Test
    fun wrapRuns_keepsPunctuationWithTheBoldWord() {
        val lines = wrapRuns(boldRuns("Eu **Maria Responsável**, contribuinte"), font, bold, 10f, 500f, 3)
        assertEquals(1, lines.size)
        assertEquals(
            listOf(listOf(Run("Eu", false)), listOf(Run("Maria", true)), listOf(Run("Responsável", true), Run(",", false)), listOf(Run("contribuinte", false))),
            lines.single(),
        )
    }

    @Test
    fun wrapRuns_breaksAtSpaces_andCutsWithEllipsis() {
        val text = "**nome** palavra ".repeat(40)
        val lines = wrapRuns(boldRuns(text), font, bold, 10f, 150f, 3)
        assertEquals(3, lines.size)
        lines.forEach { assertTrue(lineWidth(it, font, bold, 10f) <= 150f, "a line is wider than the width") }
        assertTrue(lines.last().last().last().text.endsWith("…"))
        assertEquals(emptyList(), wrapRuns(boldRuns("   "), font, bold, 10f, 150f, 3))
    }
}
