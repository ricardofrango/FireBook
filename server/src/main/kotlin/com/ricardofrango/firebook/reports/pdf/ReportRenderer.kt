package com.ricardofrango.firebook.reports.pdf

import com.ricardofrango.firebook.reports.domain.ReportRow
import com.ricardofrango.firebook.reports.domain.ReportSnapshot
import org.apache.pdfbox.cos.COSArray
import org.apache.pdfbox.cos.COSString
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDDocumentInformation
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.apache.pdfbox.util.Matrix
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.GregorianCalendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the maintenance report (the company's AL24 template) from a [ReportSnapshot] alone: landscape A4, the
 * "Termo de Responsabilidade" then the equipment pages, the whole set first as ORIGINAL and then as CÓPIA. The same
 * snapshot always gives the same bytes: no clock, no randomness, metadata from the snapshot.
 */
class ReportRenderer(val version: Int = 1) {
    init {
        require(version == 1) { "Unknown report layout version $version" }
    }

    /** The PDF of [snapshot]; [leadSignature] is the technical lead's signature image (PNG or JPEG), if configured. */
    fun render(snapshot: ReportSnapshot, leadSignature: ByteArray?): ByteArray = PDDocument().use { document ->
        val fonts = Fonts(
            regular = PDType0Font.load(document, resource("fonts/inter_regular.ttf").inputStream(), true),
            bold = PDType0Font.load(document, resource("fonts/inter_bold.ttf").inputStream(), true),
        )
        val logo = PDImageXObject.createFromByteArray(document, resource("logo.png"), "logo")
        // An unreadable image leaves the blank line to sign, rather than no report
        val signature = leadSignature?.let { runCatching { PDImageXObject.createFromByteArray(document, it, "lead-signature") }.getOrNull() }
        val pages = snapshot.rows.chunked(ROWS_PER_PAGE).ifEmpty { listOf(emptyList()) }

        for (copy in Copy.entries) {
            draw(document, fonts) { termoPage(snapshot, copy, logo, signature) }
            pages.forEachIndexed { index, rows ->
                draw(document, fonts) { equipmentPage(snapshot, copy, logo, rows, index + 1, pages.size) }
            }
        }

        val issuedAt = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply { timeInMillis = Instant.parse(snapshot.issuedAt).toEpochMilli() }
        document.documentInformation = PDDocumentInformation().apply {
            title = "Relatório ${snapshot.number}"
            author = snapshot.company.name
            creator = "FireBook"
            producer = "FireBook"
            creationDate = issuedAt
            modificationDate = issuedAt
        }
        val id = COSString(MessageDigest.getInstance("MD5").digest("FireBook report ${snapshot.number}".toByteArray()))
        document.document.documentID = COSArray().apply {
            add(id)
            add(id)
        }
        ByteArrayOutputStream().also { document.save(it) }.toByteArray()
    }

    private fun draw(document: PDDocument, fonts: Fonts, block: Page.() -> Unit) {
        val page = PDPage(PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width))
        document.addPage(page)
        PDPageContentStream(document, page).use { Page(it, fonts).block() }
    }

    private fun resource(name: String): ByteArray =
        checkNotNull(ReportRenderer::class.java.getResourceAsStream("/report/$name")) { "Missing report resource $name" }.use { it.readBytes() }

    // Page 1 of each set

    private fun Page.termoPage(snapshot: ReportSnapshot, copy: Copy, logo: PDImageXObject, signature: PDImageXObject?) {
        provisionalMark(snapshot)
        image(logo, MARGIN, MARGIN, LOGO_WIDTH, LOGO_HEIGHT)
        copyBox(snapshot, copy, pageLabel = null)

        val (title, subtitle, body) = termo(snapshot)
        val left = 110f
        val width = PAGE_WIDTH - 2 * left
        centered(title, fonts.bold, 15f, PAGE_WIDTH / 2, 92f)
        var baseline = 108f
        wrap(printable(subtitle, fonts.regular), fonts.regular, 9f, width, 3).forEach {
            centered(it, fonts.regular, 9f, PAGE_WIDTH / 2, baseline)
            baseline += 12f
        }
        provisionalLine(snapshot, PAGE_WIDTH / 2, baseline + 2f)
        baseline += 18f
        for (paragraph in body) {
            if (paragraph.isBlank()) {
                baseline += 8f
                continue
            }
            wrap(printable(paragraph, fonts.regular), fonts.regular, TERMO_SIZE, width, 12).forEach {
                text(it, fonts.regular, TERMO_SIZE, left, baseline)
                baseline += TERMO_LEADING
            }
        }
        // The lead's signature under "O responsável técnico", or a line to sign by hand
        val signatureTop = baseline + 2f
        if (signature != null) {
            val scale = minOf(180f / signature.width, 60f / signature.height)
            image(signature, left, signatureTop, signature.width * scale, signature.height * scale)
        } else {
            line(left, signatureTop + 40f, left + 180f, signatureTop + 40f, 0.6f)
        }
        templateFooter(snapshot)
    }

    /** The title, subtitle and paragraphs of the Termo, with the snapshot's values in place of `{…}`. */
    private fun termo(snapshot: ReportSnapshot): Triple<String, String, List<String>> {
        val values = mapOf(
            "site.name" to snapshot.site.name,
            "site.address" to snapshot.site.address,
            "customer.name" to snapshot.customer.name,
            "customer.nif" to snapshot.customer.nif,
            "lead.name" to snapshot.technicalLead.name,
            "lead.nif" to snapshot.technicalLead.nif,
            "company.name" to snapshot.company.name,
            "company.nif" to snapshot.company.nif,
            "company.headOffice" to snapshot.company.headOffice,
            "company.anepc" to snapshot.company.anepc,
            "visitDate" to snapshot.visitDate,
            "issueDate" to snapshot.issueDate,
        )
        val lines = resource("termo.txt").toString(Charsets.UTF_8).lines().map { line ->
            // A missing value leaves a blank to fill in by hand
            PLACEHOLDER.replace(line) { match ->
                val value = values[match.groupValues[1]] ?: error("Unknown placeholder ${match.value} in termo.txt")
                value.ifBlank { BLANK }
            }
        }
        return Triple(lines[0], lines[1], lines.drop(2).dropLastWhile { it.isBlank() })
    }

    // Equipment pages

    private fun Page.equipmentPage(snapshot: ReportSnapshot, copy: Copy, logo: PDImageXObject, rows: List<ReportRow>, page: Int, pages: Int) {
        provisionalMark(snapshot)
        header(snapshot, logo)
        copyBox(snapshot, copy, pageLabel = "Pág. $page/$pages")
        customerBox(snapshot)
        grid(rows)
        footer(snapshot)
        templateFooter(snapshot)
    }

    private fun Page.header(snapshot: ReportSnapshot, logo: PDImageXObject) {
        image(logo, MARGIN, MARGIN, LOGO_WIDTH, LOGO_HEIGHT)
        val company = snapshot.company
        val left = MARGIN + LOGO_WIDTH + 8f
        val width = TITLE_LEFT - left - 6f
        text(fit(printable(company.name, fonts.bold), fonts.bold, 7.5f, width), fonts.bold, 7.5f, left, 28f)
        listOf(
            "Sede: ${company.headOffice}" + company.headOfficePhone.prefixed(" · Tel. "),
            "Filial: ${company.branch}" + company.branchPhone.prefixed(" · Tel. "),
            "NIF ${company.nif} · Registo ANEPC nº ${company.anepc}",
            "Certificação ${company.standard}",
        ).forEachIndexed { index, line ->
            text(fit(printable(line, fonts.regular), fonts.regular, 5.5f, width), fonts.regular, 5.5f, left, 37f + index * 7f)
        }

        val center = (TITLE_LEFT + COPY_BOX_LEFT) / 2
        centered("RELATÓRIO DE MANUTENÇÃO DE EXTINTORES", fonts.bold, 11f, center, 34f)
        centered(printable("(segundo o ${snapshot.company.standard})", fonts.regular), fonts.regular, 8f, center, 45f)
        provisionalLine(snapshot, center, 57f)
    }

    /** ORIGINAL or CÓPIA, the number and, on equipment pages, the page number. */
    private fun Page.copyBox(snapshot: ReportSnapshot, copy: Copy, pageLabel: String?) {
        val width = PAGE_WIDTH - MARGIN - COPY_BOX_LEFT
        val center = COPY_BOX_LEFT + width / 2
        rect(COPY_BOX_LEFT, MARGIN, width, LOGO_HEIGHT, 0.8f)
        centered(copy.label, fonts.bold, 13f, center, 35f)
        centered(fit(printable("Nº ${snapshot.number}", fonts.bold), fonts.bold, 8.5f, width - 6f), fonts.bold, 8.5f, center, 47f)
        if (pageLabel != null) centered(pageLabel, fonts.regular, 7f, center, 58f)
    }

    private fun Page.customerBox(snapshot: ReportSnapshot) {
        val top = 68f
        rect(MARGIN, top, CONTENT_WIDTH, 24f, 0.5f)
        val first = top + 9f
        field("Cliente:", snapshot.customer.name, MARGIN + 4f, first, 300f)
        field("NIPC:", snapshot.customer.nif, MARGIN + 312f, first, 90f)
        field("Nº cliente:", snapshot.customer.number, MARGIN + 410f, first, 80f)
        field("Data da intervenção:", snapshot.visitDate, MARGIN + 498f, first, 120f)
        field("Registo ANEPC nº", snapshot.company.anepc, MARGIN + 630f, first, CONTENT_WIDTH - 634f)
        val site = listOf(snapshot.site.name, snapshot.site.address).filter { it.isNotBlank() }.joinToString(" — ")
        field("Local da intervenção:", site, MARGIN + 4f, top + 19f, CONTENT_WIDTH - 8f)
    }

    /** A bold label and its value on one line, cut to [width]. */
    private fun Page.field(label: String, value: String, x: Float, baseline: Float, width: Float) {
        text(label, fonts.bold, FIELD_SIZE, x, baseline)
        val labelWidth = textWidth(label, fonts.bold, FIELD_SIZE) + 2.5f
        text(fit(printable(value, fonts.regular), fonts.regular, FIELD_SIZE, width - labelWidth), fonts.regular, FIELD_SIZE, x + labelWidth, baseline)
    }

    private fun Page.grid(rows: List<ReportRow>) {
        // Column headings
        var x = MARGIN
        COLUMNS.forEach { column ->
            rect(x, GRID_TOP, column.width, HEADING_HEIGHT, 0.5f)
            // As large as lets every word of the heading fit whole
            val room = column.width - 2f
            val size = generateSequence(HEADING_SIZE) { it - 0.2f }.takeWhile { it >= MIN_CELL_SIZE }
                .firstOrNull { size -> column.heading.split(' ').all { textWidth(it, fonts.bold, size) <= room } } ?: MIN_CELL_SIZE
            val leading = size * 1.17f
            val lines = wrap(column.heading, fonts.bold, size, room, 3)
            val first = GRID_TOP + (HEADING_HEIGHT - lines.size * leading) / 2 + size
            lines.forEachIndexed { index, line -> centered(line, fonts.bold, size, x + column.width / 2, first + index * leading) }
            x += column.width
        }
        // One block per extinguisher: the row of cells, then its "Localização" and "Observação" lines
        rows.forEachIndexed { index, row ->
            val top = GRID_TOP + HEADING_HEIGHT + index * ROW_BLOCK_HEIGHT
            x = MARGIN
            COLUMNS.forEach { column ->
                rect(x, top, column.width, ROW_HEIGHT, 0.4f)
                cell(column.value(row), x, top, column.width, ROW_HEIGHT)
                x += column.width
            }
            noteLine("Localização:", row.location, top + ROW_HEIGHT)
            noteLine("Observação:", row.observation, top + ROW_HEIGHT + NOTE_HEIGHT)
        }
    }

    /** A cell's value, centred: on one line if it fits, a single long word made smaller, otherwise on two lines. */
    private fun Page.cell(value: String, x: Float, top: Float, width: Float, height: Float) {
        val text = printable(value, fonts.regular).trim()
        if (text.isEmpty()) return
        val room = width - 2 * CELL_PADDING
        val center = x + width / 2
        val middle = top + height / 2
        if (textWidth(text, fonts.regular, CELL_SIZE) <= room || ' ' !in text) {
            val size = generateSequence(CELL_SIZE) { it - 0.25f }.takeWhile { it >= MIN_CELL_SIZE }
                .firstOrNull { textWidth(text, fonts.regular, it) <= room } ?: MIN_CELL_SIZE
            centered(fit(text, fonts.regular, size, room), fonts.regular, size, center, middle + size * 0.35f)
            return
        }
        val lines = wrap(text, fonts.regular, CELL_SIZE, room, 2)
        val first = middle - (lines.size - 1) * CELL_LEADING / 2 + CELL_SIZE * 0.35f
        lines.forEachIndexed { index, line -> centered(line, fonts.regular, CELL_SIZE, center, first + index * CELL_LEADING) }
    }

    private fun Page.noteLine(label: String, value: String, top: Float) {
        rect(MARGIN, top, CONTENT_WIDTH, NOTE_HEIGHT, 0.3f)
        val baseline = top + NOTE_HEIGHT / 2 + NOTE_SIZE * 0.35f
        text(label, fonts.bold, NOTE_SIZE, MARGIN + CELL_PADDING, baseline)
        val left = MARGIN + CELL_PADDING + textWidth(label, fonts.bold, NOTE_SIZE) + 3f
        text(fit(printable(value, fonts.regular), fonts.regular, NOTE_SIZE, MARGIN + CONTENT_WIDTH - CELL_PADDING - left), fonts.regular, NOTE_SIZE, left, baseline)
    }

    private fun Page.footer(snapshot: ReportSnapshot) {
        // The legend of every code in the grid
        rect(MARGIN, LEGEND_TOP, CONTENT_WIDTH, LEGEND_HEIGHT, 0.5f)
        text("Legenda", fonts.bold, LEGEND_SIZE, MARGIN + 3f, LEGEND_TOP + 7f)
        var baseline = LEGEND_TOP + 7f
        LEGEND.forEach { (heading, entries) ->
            val left = MARGIN + 40f
            text(heading, fonts.bold, LEGEND_SIZE, left, baseline)
            val textLeft = left + 66f
            wrap(entries, fonts.regular, LEGEND_SIZE, MARGIN + CONTENT_WIDTH - 3f - textLeft, 2).forEach {
                text(it, fonts.regular, LEGEND_SIZE, textLeft, baseline)
                baseline += LEGEND_LEADING
            }
        }

        // General remarks and the workshop
        val boxTop = LEGEND_TOP + LEGEND_HEIGHT + 3f
        val remarksWidth = CONTENT_WIDTH * 0.62f
        labelledBox("Observações", snapshot.generalObservations, MARGIN, boxTop, remarksWidth, REMARKS_HEIGHT)
        labelledBox("Oficina", snapshot.workshop, MARGIN + remarksWidth + 3f, boxTop, CONTENT_WIDTH - remarksWidth - 3f, REMARKS_HEIGHT)

        // The three signatures
        val signaturesTop = boxTop + REMARKS_HEIGHT + 3f
        val gap = 3f
        val width = (CONTENT_WIDTH - 2 * gap) / 3
        val signatures = snapshot.signatures
        listOf(
            Triple("Cliente", signatures.customer, signatures.customerName),
            Triple("Técnico de Manutenção", signatures.technician, signatures.technicianName),
            Triple("Técnico Coordenador de Manutenção", signatures.coordinator.orEmpty(), signatures.coordinatorName.orEmpty()),
        ).forEachIndexed { index, (title, path, name) ->
            val left = MARGIN + index * (width + gap)
            rect(left, signaturesTop, width, SIGNATURE_CELL_HEIGHT, 0.5f)
            text(title, fonts.bold, 6f, left + 3f, signaturesTop + 7.5f)
            val drawTop = signaturesTop + 10f
            val drawHeight = SIGNATURE_CELL_HEIGHT - 20f
            stream.drawSignature(path, left + 3f, PAGE_HEIGHT - drawTop - drawHeight, width - 6f, drawHeight)
            val nameBaseline = signaturesTop + SIGNATURE_CELL_HEIGHT - 3.5f
            line(left + 3f, nameBaseline - 6.5f, left + width - 3f, nameBaseline - 6.5f, 0.3f)
            text(fit(printable(name, fonts.regular), fonts.regular, 6f, width - 6f), fonts.regular, 6f, left + 3f, nameBaseline)
        }
    }

    /** A box with a bold label, then [value] wrapped in the lines that fit; empty values leave the box empty. */
    private fun Page.labelledBox(label: String, value: String, x: Float, top: Float, width: Float, height: Float) {
        rect(x, top, width, height, 0.5f)
        text(label, fonts.bold, 6f, x + 3f, top + 7.5f)
        val maxLines = ((height - 10f) / 7f).toInt()
        wrap(printable(value, fonts.regular), fonts.regular, 6f, width - 6f, maxLines).forEachIndexed { index, line ->
            text(line, fonts.regular, 6f, x + 3f, top + 15f + index * 7f)
        }
    }

    private fun Page.templateFooter(snapshot: ReportSnapshot) {
        text(printable(snapshot.templateCode, fonts.regular), fonts.regular, 5.5f, MARGIN, PAGE_HEIGHT - 10f)
        rightAligned(printable(snapshot.company.name, fonts.regular), fonts.regular, 5.5f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 10f)
    }

    /** The light diagonal "PROVISÓRIO" across a page of the non-official series, under everything else. */
    private fun Page.provisionalMark(snapshot: ReportSnapshot) {
        if (snapshot.official) return
        val size = 110f
        val angle = Math.toRadians(28.0)
        val width = textWidth(WATERMARK, fonts.bold, size)
        val capHeight = size * 0.7f
        // Start so that the word's centre is the page's centre
        val startX = PAGE_WIDTH / 2 - (cos(angle) * width / 2 - sin(angle) * capHeight / 2).toFloat()
        val startY = PAGE_HEIGHT / 2 - (sin(angle) * width / 2 + cos(angle) * capHeight / 2).toFloat()
        stream.saveGraphicsState()
        stream.setNonStrokingColor(0.88f)
        stream.beginText()
        stream.setFont(fonts.bold, size)
        stream.setTextMatrix(Matrix.getRotateInstance(angle, startX, startY))
        stream.showText(WATERMARK)
        stream.endText()
        stream.restoreGraphicsState()
    }

    private fun Page.provisionalLine(snapshot: ReportSnapshot, center: Float, baseline: Float) {
        if (!snapshot.official) centered(PROVISIONAL_LINE, fonts.bold, 6.5f, center, baseline)
    }

    private enum class Copy(val label: String) { ORIGINAL("ORIGINAL"), COPY("CÓPIA") }

    private class Fonts(val regular: PDFont, val bold: PDFont)

    /** Drawing on one page, with y measured from the top of the page. Text must already be [printable]. */
    private class Page(val stream: PDPageContentStream, val fonts: Fonts) {
        fun text(text: String, font: PDFont, size: Float, x: Float, baseline: Float) {
            if (text.isEmpty()) return
            stream.beginText()
            stream.setFont(font, size)
            stream.newLineAtOffset(x, PAGE_HEIGHT - baseline)
            stream.showText(text)
            stream.endText()
        }

        fun centered(text: String, font: PDFont, size: Float, center: Float, baseline: Float) =
            text(text, font, size, center - textWidth(text, font, size) / 2, baseline)

        fun rightAligned(text: String, font: PDFont, size: Float, right: Float, baseline: Float) =
            text(text, font, size, right - textWidth(text, font, size), baseline)

        fun rect(x: Float, top: Float, width: Float, height: Float, lineWidth: Float) {
            stream.setLineWidth(lineWidth)
            stream.addRect(x, PAGE_HEIGHT - top - height, width, height)
            stream.stroke()
        }

        fun line(x1: Float, top1: Float, x2: Float, top2: Float, lineWidth: Float) {
            stream.setLineWidth(lineWidth)
            stream.moveTo(x1, PAGE_HEIGHT - top1)
            stream.lineTo(x2, PAGE_HEIGHT - top2)
            stream.stroke()
        }

        fun image(image: PDImageXObject, x: Float, top: Float, width: Float, height: Float) =
            stream.drawImage(image, x, PAGE_HEIGHT - top - height, width, height)
    }

    /** A grid column: its heading, its width in points and the row's value. */
    private class Column(val heading: String, val width: Float, val value: (ReportRow) -> String)

    private companion object {
        const val ROWS_PER_PAGE = 11

        val PAGE_WIDTH = PDRectangle.A4.height
        val PAGE_HEIGHT = PDRectangle.A4.width
        const val MARGIN = 20f
        val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

        const val LOGO_WIDTH = 66f
        const val LOGO_HEIGHT = 44f
        const val TITLE_LEFT = 380f
        val COPY_BOX_LEFT = PAGE_WIDTH - MARGIN - 150f
        const val FIELD_SIZE = 6.5f

        const val TERMO_SIZE = 10f
        const val TERMO_LEADING = 14f
        const val BLANK = "____________________"
        val PLACEHOLDER = Regex("\\{([A-Za-z.]+)}")

        const val GRID_TOP = 96f
        const val HEADING_HEIGHT = 22f
        const val HEADING_SIZE = 4.8f
        const val ROW_HEIGHT = 14f
        const val NOTE_HEIGHT = 7.5f
        const val ROW_BLOCK_HEIGHT = ROW_HEIGHT + 2 * NOTE_HEIGHT
        const val CELL_SIZE = 5.5f
        const val MIN_CELL_SIZE = 4.25f
        const val CELL_LEADING = 6.2f
        const val CELL_PADDING = 1.5f
        const val NOTE_SIZE = 5f

        val LEGEND_TOP = GRID_TOP + HEADING_HEIGHT + ROWS_PER_PAGE * ROW_BLOCK_HEIGHT + 4f
        const val LEGEND_HEIGHT = 30f
        const val LEGEND_SIZE = 5f
        const val LEGEND_LEADING = 6f
        const val REMARKS_HEIGHT = 25f
        const val SIGNATURE_CELL_HEIGHT = 60f

        const val WATERMARK = "PROVISÓRIO"
        const val PROVISIONAL_LINE = "Numeração provisória: documento sem validade legal"

        val LEGEND = listOf(
            "Verificações" to listOf(
                "CV – Conformidade da cavilha", "MD – Conformidade da mangueira", "PQ – Conformidade do pó químico",
                "VM – Conformidade dos manípulos", "TP – Conformidade do tubo de pesca", "SU – Conformidade do suporte do extintor",
                "IF – Conformidade de funcionamento", "BA – Conformidade da base", "ES – Conformidade da estanquidade do extintor",
                "SE – Confirmação de segurança do extintor", "TC – Conformidade da tolerância de carga",
                "CE – Conformidade da marca CE do extintor", "ME – Conformidade do manómetro do extintor",
            ).joinToString("; "),
            "Respostas" to "S – Sim; N – Não; N/A – Não aplicável",
            "Resultado final" to listOf(
                "APV – Aprovado", "REJ – Rejeitado", "NE – Não encontrado", "IN – Inacessível",
                "RO – Retirado para oficina", "SB – Substituído",
            ).joinToString("; "),
        )

        val COLUMNS: List<Column> = run {
            val checks = listOf<Pair<String, (ReportRow) -> String>>(
                "CV" to { it.cv }, "MD" to { it.md }, "PQ" to { it.pq }, "VM" to { it.vm }, "TP" to { it.tp },
                "SU" to { it.su }, "IF" to { it.`if` }, "BA" to { it.ba }, "ES" to { it.es }, "SE" to { it.se },
                "TC" to { it.tc }, "CE" to { it.ce }, "ME" to { it.me },
            ).map { (code, value) -> Column(code, 14f, value) }
            val before = listOf(
                Column("Nº identificação", 30f) { it.identification },
                Column("Nº cadastro", 30f) { it.registry },
                Column("Data de fabrico", 34f) { it.manufacturedOn },
                Column("Nº série", 46f) { it.serial },
                Column("Marca", 40f) { it.brand },
                Column("Tipo", 40f) { it.type },
                Column("Cap.", 20f) { it.capacity },
                Column("Última P. hidráulica", 34f) { it.lastHydraulicTest },
                Column("Último carregamento", 34f) { it.lastCharge },
                Column("Lote pó químico", 36f) { it.powderBatch },
                Column("Estado", 28f) { it.status },
                Column("Pres. ench. (bar)", 22f) { it.pressure },
            )
            val weight = Column("Peso final (kg)", 22f) { it.finalWeight }
            val parts = Column("Peças subst.", 64f) { it.replacedParts }
            val result = Column("Resultado final", 26f) { it.result }
            val used = (before + checks + listOf(weight, parts, result)).sumOf { it.width.toDouble() }.toFloat()
            val operation = Column("Operação efetuada", CONTENT_WIDTH - used) { it.operation }
            before + checks + listOf(weight, parts, operation, result)
        }
    }
}

/** [prefix] and this, or nothing when this is blank. */
private fun String.prefixed(prefix: String) = if (isBlank()) "" else prefix + this
