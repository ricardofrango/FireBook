package com.ricardofrango.firebook.reports.pdf

import com.ricardofrango.firebook.reports.domain.CustomerSnapshot
import com.ricardofrango.firebook.reports.domain.ReportRow
import com.ricardofrango.firebook.reports.domain.ReportSnapshot
import com.ricardofrango.firebook.reports.domain.SignaturesSnapshot
import com.ricardofrango.firebook.reports.domain.SiteSnapshot
import com.ricardofrango.firebook.reports.domain.TechnicianInChargeSnapshot
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.apache.pdfbox.text.PDFTextStripper
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReportRendererTest {
    private val renderer = ReportRenderer()

    /** The text of each page, whitespace collapsed to single spaces so wrapped lines read as one. */
    private fun pages(pdf: ByteArray): List<String> = Loader.loadPDF(pdf).use { document ->
        (1..document.numberOfPages).map { page ->
            val stripper = PDFTextStripper().apply {
                startPage = page
                endPage = page
            }
            stripper.getText(document).replace(Regex("\\s+"), " ")
        }
    }

    private fun render(snapshot: ReportSnapshot) = pages(renderer.render(snapshot))

    @Test
    fun render_pageCount() {
        mapOf(1 to 4, 11 to 4, 12 to 6, 23 to 8).forEach { (rows, expected) ->
            val count = Loader.loadPDF(renderer.render(sampleSnapshot(rows = rows))).use { it.numberOfPages }
            assertEquals(expected, count, "$rows extinguishers")
        }
    }

    @Test
    fun render_marksOriginalThenCopy_withOwnPageNumbers() {
        val pages = render(sampleSnapshot(rows = 12))
        // ORIGINAL: Termo, equipment 1/2, equipment 2/2; CÓPIA: Termo, equipment 1/2, equipment 2/2
        assertTrue("ORIGINAL" in pages[0] && "Termo de Responsabilidade" in pages[0])
        assertTrue("ORIGINAL" in pages[1] && "Pág. 1/2" in pages[1], pages[1])
        assertTrue("ORIGINAL" in pages[2] && "Pág. 2/2" in pages[2])
        assertTrue("CÓPIA" in pages[3] && "Termo de Responsabilidade" in pages[3])
        assertTrue("CÓPIA" in pages[4] && "Pág. 1/2" in pages[4], pages[4])
        assertTrue("CÓPIA" in pages[5] && "Pág. 2/2" in pages[5])
        pages.take(3).forEach { assertFalse("CÓPIA" in it) }
        pages.drop(3).forEach { assertFalse("ORIGINAL" in it) }
    }

    @Test
    fun render_headerOnEveryEquipmentPage() {
        val pages = render(sampleSnapshot(rows = 23))
        val equipment = pages.filterIndexed { index, _ -> index != 0 && index != 4 }
        assertEquals(6, equipment.size)
        equipment.forEach { page ->
            assertTrue("PROV 2026/0001" in page, page)
            assertTrue("Condomínio Edifício Conceição" in page, page)
            assertFalse("RELATÓRIO DE MANUTENÇÃO DE EXTINTORES" in page, "the template has no title strip")
            assertTrue("17/12/2026" in page)
        }
    }

    @Test
    fun render_elevenRowsPerPage_withLocationAndObservationLines() {
        val pages = render(sampleSnapshot(rows = 12))
        assertEquals(11, Regex("Localização:").findAll(pages[1]).count())
        assertEquals(11, Regex("Observação:").findAll(pages[1]).count())
        assertEquals(11, Regex("Localização:").findAll(pages[2]).count(), "the last page is filled with empty rows")
    }

    @Test
    fun render_lastPage_fillsWithEmptyNumberedRows() {
        val pdf = renderer.render(sampleSnapshot(rows = 12))
        val pages = pages(pdf)
        listOf(pages[2], pages[5]).forEach { page ->
            assertEquals(11, Regex("Localização:").findAll(page).count())
            assertEquals(11, Regex("Observação:").findAll(page).count())
            // Row 12 is filled, 13 to 22 are empty and numbered
            assertTrue("SN-20190407" in page, page)
            (13..22).forEach { assertTrue(" $it " in page, "row $it is not numbered") }
            assertFalse(" 23 " in page)
            assertFalse("null" in page.lowercase())
        }
        // A full page has no empty rows
        assertFalse(" 12 " in pages[1])
    }

    @Test
    fun render_provisionalMark_onlyWhenNotOfficial() {
        render(sampleSnapshot(official = false)).forEach { page ->
            assertTrue("PROVISÓRIO" in page, page)
        }
        render(sampleSnapshot(official = false)).forEach { page ->
            assertTrue("Numeração provisória: documento sem validade legal" in page, page)
        }
        render(sampleSnapshot(official = true)).forEach { page ->
            assertFalse("PROVISÓRIO" in page)
            assertFalse("Numeração provisória" in page)
        }
    }

    @Test
    fun render_isDeterministic() {
        val snapshot = sampleSnapshot(rows = 23)
        assertContentEquals(renderer.render(snapshot), ReportRenderer().render(snapshot))
        assertContentEquals(renderer.render(snapshot), renderer.render(snapshot))
    }

    @Test
    fun render_metadataFromTheSnapshot() {
        Loader.loadPDF(renderer.render(sampleSnapshot())).use { document ->
            assertEquals(Instant.parse("2026-12-18T15:30:00Z"), document.documentInformation.creationDate.toInstant())
            assertEquals(Instant.parse("2026-12-18T15:30:00Z"), document.documentInformation.modificationDate.toInstant())
            assertTrue(document.document.documentID != null)
        }
        val idOf = { snapshot: ReportSnapshot -> Loader.loadPDF(renderer.render(snapshot)).use { it.document.documentID.toList().toString() } }
        assertFalse(idOf(sampleSnapshot(official = false)) == idOf(sampleSnapshot(official = true)))
    }

    @Test
    fun render_blankCells_neverNull() {
        val empty = ReportRow(
            "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "",
        )
        val snapshot = sampleSnapshot(rows = 2).copy(
            technicianInCharge = TechnicianInChargeSnapshot("", ""),
            customer = CustomerSnapshot("Cliente", "", "7"),
            site = SiteSnapshot("Loja", ""),
            workshop = "",
            rows = listOf(empty, empty.copy(identification = "2")),
            signatures = SignaturesSnapshot("", "", null, null, "", ""),
        )
        val pages = render(snapshot)
        pages.forEach { page ->
            assertFalse("null" in page.lowercase(), page)
            assertFalse("{" in page, page)
        }
    }

    @Test
    fun render_portugueseCharacters() {
        val pages = render(sampleSnapshot())
        assertTrue("Rua da Conceição, nº 3 — 2.º, 6000-140 Castelo Branco" in pages[0], pages[0])
        assertTrue("Rua da Conceição, nº 3 — 2.º, 6000-140 Castelo Branco" in pages[1], pages[1])
    }

    @Test
    fun render_termo_filledFromTheSnapshot() {
        val termo = render(sampleSnapshot())[0]
        assertTrue("Identificação do edifício/recinto: Edifício Conceição" in termo)
        assertTrue("Contribuinte: 501234567" in termo)
        assertTrue("Eu Maria Responsável, contribuinte n.º 123456789" in termo)
        assertTrue("registada na ANEPC sob o nº 3452651" in termo)
        assertTrue("foi concluída no dia 17/12/2026" in termo)
        assertTrue("Castelo Branco, 18/12/2026" in termo)
        assertTrue("O responsável técnico" in termo)
        assertFalse("{" in termo)
    }

    @Test
    fun render_longObservation_cutWithEllipsis() {
        val page = render(sampleSnapshot(rows = 1))[1]
        assertTrue("Extintor encontrado fora do suporte" in page)
        assertFalse("Fim." in page, "the 300-character observation is cut")
        assertTrue("…" in page)
    }

    @Test
    fun render_legendExplainsEveryResultCode() {
        val page = render(sampleSnapshot(rows = 1))[1]
        listOf(
            "APV – Aprovado", "REJ – Rejeitado", "NE – Não encontrado", "IN – Inacessível", "RO – Retirado para oficina",
            "SB – Substituído", "S – Sim", "N – Não", "N/A – Não aplicável",
            "CV – Conformidade da cavilha", "MD – Conformidade da mangueira", "PQ – Conformidade do pó químico",
            "VM – Conformidade dos manípulos", "TP – Conformidade do tubo de pesca", "SU – Conformidade do suporte do extintor",
            "IF – Conformidade de funcionamento", "BA – Conformidade da base", "ES – Conformidade da estanquidade do extintor",
            "SE – Confirmação de segurança do extintor", "TC – Conformidade da tolerância de carga",
            "CE – Conformidade da marca CE do extintor", "ME – Conformidade do manómetro do extintor",
        ).forEach { assertTrue(it in page, "legend misses \"$it\"") }
    }

    @Test
    fun render_footer_signatureNames_andWorkshop() {
        val page = render(sampleSnapshot(rows = 1))[1]
        listOf("Cliente", "Técnico de Manutenção", "Técnico Coordenador de Manutenção", "Ana Cliente", "João Técnico", "Carla Coordenadora",
            "Oficina móvel 12-AB-34", "Observações", "MOD. RIME rev.0").forEach { assertTrue(it in page, "footer misses \"$it\"") }
    }

    @Test
    fun render_withoutCoordinator_leavesItsLineBlank() {
        val pages = render(sampleSnapshot(coordinator = false))
        assertFalse("Carla Coordenadora" in pages[1])
    }

    @Test
    fun render_termo_drawsTheTechnicianInChargesSignature() {
        val signed = renderer.render(sampleSnapshot())
        val unsigned = renderer.render(sampleSnapshot().let { it.copy(technicianInCharge = it.technicianInCharge.copy(signature = "")) })
        // Strokes on the Termo (ORIGINAL and CÓPIA) only; drawn as lines, not as an image
        listOf(0, 3).forEach { page ->
            assertTrue(contentOf(signed, page).length > contentOf(unsigned, page).length, "page ${page + 1}")
            assertEquals(2, Loader.loadPDF(signed).use { it.getPage(page).resources.xObjectNames.count() })
        }
        assertEquals(contentOf(signed, 1), contentOf(unsigned, 1))
    }

    @Test
    fun render_termoPageIsPortrait_equipmentPagesLandscape() {
        Loader.loadPDF(renderer.render(sampleSnapshot(rows = 12))).use { document ->
            document.pages.forEachIndexed { index, page ->
                val box = page.mediaBox
                val termo = index == 0 || index == 3
                assertEquals(if (termo) 595f else 842f, box.width, 1f, "page ${index + 1} width")
                assertEquals(if (termo) 842f else 595f, box.height, 1f, "page ${index + 1} height")
            }
        }
    }

    @Test
    fun render_usesTheClientImages() {
        Loader.loadPDF(renderer.render(sampleSnapshot(rows = 12))).use { document ->
            val sizes = { index: Int ->
                val resources = document.getPage(index).resources
                resources.xObjectNames.map { resources.getXObject(it) }.filterIsInstance<PDImageXObject>().map { it.width to it.height }.toSet()
            }
            // The header and the footer on the Termo; the header and the certification on the equipment pages
            assertEquals(setOf(1920 to 350), sizes(0))
            assertEquals(2, document.getPage(0).resources.xObjectNames.count(), "the Termo draws the header and the footer")
            listOf(1, 2, 4, 5).forEach { assertEquals(setOf(1920 to 350, 118 to 116), sizes(it), "page ${it + 1}") }
        }
    }

    @Test
    fun render_equipmentTable_labelledLikeTheTemplate() {
        val page = render(sampleSnapshot(rows = 3))[1]
        listOf(
            "Nome do Cliente:", "Morada Intervenção", "Identificação", "Verificou", "Nº identificação", "Nº Cadastro", "Data de fab.",
            "Nº Série", "Marca Extintor", "Tipo Extintor", "Cap. Kg", "Última P.Hidráulica", "Último Carregamento", "Lote Pó Químico",
            "Estado Extintor", "Pres. Ench.", "Peso Final", "Peças Subst.", "Operação Efectuada", "Resultado Final",
            "N.º ANEPC: 3452651", "DATA: 18/12/2026", "Nº cliente: 1042", "NIPC: 501234567",
        ).forEach { assertTrue(it in page, "the equipment page misses \"$it\"") }
        assertTrue("6,0 L" in page, "litres keep their unit")
    }

    @Test
    fun render_termo_withoutTechnicianInCharge_leavesBlanks() {
        val termo = render(sampleSnapshot().copy(technicianInCharge = TechnicianInChargeSnapshot("", "")))[0]
        assertTrue("O responsável técnico" in termo)
        assertFalse("Maria Responsável" in termo)
        assertFalse("123456789" in termo)
    }

    /** The drawing operators of a page, to see whether a signature was drawn on it. */
    private fun contentOf(pdf: ByteArray, page: Int) = Loader.loadPDF(pdf).use { it.getPage(page).contents.readAllBytes().decodeToString() }
}
