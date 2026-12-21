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
import java.awt.Color
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.GregorianCalendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the maintenance report like the company's template, from a [ReportSnapshot] alone: the "Termo de
 * Responsabilidade" on a portrait A4 page, then the equipment pages on landscape A4, the whole set first as ORIGINAL and
 * then as CÓPIA. The header, footer and certification are the client's images in `resources/report/`. The same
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
        val images = Images(
            header = PDImageXObject.createFromByteArray(document, resource("header.png"), "header"),
            footer = PDImageXObject.createFromByteArray(document, resource("footer.png"), "footer"),
            certification = PDImageXObject.createFromByteArray(document, resource("certification.jpg"), "certification"),
        )
        // An unreadable image leaves the space to sign by hand, rather than no report
        val signature = leadSignature?.let { runCatching { PDImageXObject.createFromByteArray(document, it, "lead-signature") }.getOrNull() }
        val pages = snapshot.rows.chunked(ROWS_PER_PAGE).ifEmpty { listOf(emptyList()) }

        for (copy in Copy.entries) {
            draw(document, fonts, PORTRAIT) { termoPage(snapshot, copy, images, signature) }
            pages.forEachIndexed { index, rows ->
                draw(document, fonts, LANDSCAPE) { equipmentPage(snapshot, copy, images, rows, index + 1, pages.size) }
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

    private fun draw(document: PDDocument, fonts: Fonts, size: PDRectangle, block: Page.() -> Unit) {
        val page = PDPage(size)
        document.addPage(page)
        PDPageContentStream(document, page).use { Page(it, fonts, size.width, size.height).block() }
    }

    private fun resource(name: String): ByteArray =
        checkNotNull(ReportRenderer::class.java.getResourceAsStream("/report/$name")) { "Missing report resource $name" }.use { it.readBytes() }

    // Page 1 of each set: the Termo, portrait

    private fun Page.termoPage(snapshot: ReportSnapshot, copy: Copy, images: Images, signature: PDImageXObject?) {
        provisionalMark(snapshot)
        val imageWidth = width - 2 * TERMO_IMAGE_MARGIN
        val imageHeight = imageWidth * images.header.height / images.header.width
        image(images.header, TERMO_IMAGE_MARGIN, 8f, imageWidth, imageHeight)
        val footerHeight = imageWidth * images.footer.height / images.footer.width
        val footerTop = height - footerHeight - 6f
        image(images.footer, TERMO_IMAGE_MARGIN, footerTop, imageWidth, footerHeight)

        // ORIGINAL or CÓPIA and the number, in a small box under the header's right end
        val boxRight = width - TERMO_IMAGE_MARGIN
        val boxWidth = 190f
        val boxTop = 8f + imageHeight + 4f
        val boxHeight = if (snapshot.official) 26f else 34f
        rect(boxRight - boxWidth, boxTop, boxWidth, boxHeight, 0.6f)
        val boxCenter = boxRight - boxWidth / 2
        centered(copy.label, fonts.bold, 10f, boxCenter, boxTop + 11f)
        centered(fit(printable("Nº ${snapshot.number}", fonts.bold), fonts.bold, 8f, boxWidth - 6f), fonts.bold, 8f, boxCenter, boxTop + 21f)
        provisionalLine(snapshot, boxCenter, boxTop + 30f, boxWidth - 6f)

        val (title, subtitle, body) = termo(snapshot)
        val left = TERMO_LEFT
        val textWidth = width - TERMO_LEFT - TERMO_RIGHT
        var baseline = boxTop + boxHeight + 22f
        centered(fit(printable(title, fonts.bold), fonts.bold, 22f, textWidth), fonts.bold, 22f, width / 2, baseline)
        baseline += 26f
        wrap(printable(subtitle, fonts.bold), fonts.bold, 8.6f, textWidth, 2).forEach {
            centered(it, fonts.bold, 8.6f, width / 2, baseline)
            baseline += 11f
        }
        baseline += 26f

        val caption = body.last()
        var previousBlank = false
        for (paragraph in body.dropLast(1)) {
            if (paragraph.isBlank()) {
                baseline += if (previousBlank) 0f else 18f
                previousBlank = true
                continue
            }
            previousBlank = false
            val runs = printable(boldRuns(paragraph))
            when {
                // "• Meios de 1ª Intervenção (Extintores);"
                paragraph.startsWith("• ") -> {
                    baseline += 4f
                    text("•", fonts.regular, TERMO_SIZE, left + 18f, baseline)
                    wrapRuns(printable(boldRuns(paragraph.removePrefix("• "))), fonts.regular, fonts.bold, TERMO_SIZE, textWidth - 44f, 2).forEach {
                        words(it, left + 44f, baseline, TERMO_SIZE, justifyTo = null)
                        baseline += TERMO_LEADING
                    }
                    baseline += 6f
                }
                // "Identificação do edifício/recinto: …", a bold label and its value
                runs.first().bold -> {
                    wrapRuns(runs, fonts.regular, fonts.bold, FIELD_LINE_SIZE, textWidth, 2).forEach {
                        words(it, left, baseline, FIELD_LINE_SIZE, justifyTo = null)
                        baseline += 15f
                    }
                    baseline += 7f
                }
                else -> {
                    val lines = wrapRuns(runs, fonts.regular, fonts.bold, TERMO_SIZE, textWidth, 14)
                    lines.forEachIndexed { index, line ->
                        words(line, left, baseline, TERMO_SIZE, justifyTo = if (index < lines.lastIndex) textWidth else null)
                        baseline += TERMO_LEADING
                    }
                    baseline += 6f
                }
            }
        }

        // "O responsável técnico" on the right, the lead's signature under it, or room to sign by hand
        val captionLeft = left + textWidth * 0.55f
        // Lower when there is room, as the template; beside "Castelo Branco, …" when the text is long, to keep room to sign
        baseline = minOf(maxOf(baseline + 18f, footerTop - 110f), footerTop - 78f)
        text(fit(printable(caption, fonts.regular), fonts.regular, TERMO_SIZE, textWidth * 0.45f), fonts.regular, TERMO_SIZE, captionLeft, baseline)
        if (signature != null) {
            val room = footerTop - baseline - 10f
            val scale = minOf(170f / signature.width, minOf(70f, room) / signature.height)
            image(signature, captionLeft, baseline + 6f, signature.width * scale, signature.height * scale)
        }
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
            // A missing value leaves a blank to fill in by hand; `**` in a value would not read as bold
            PLACEHOLDER.replace(line) { match ->
                val value = values[match.groupValues[1]] ?: error("Unknown placeholder ${match.value} in termo.txt")
                value.replace("**", "* *").ifBlank { BLANK }
            }
        }
        return Triple(lines[0], lines[1], lines.drop(2).dropLastWhile { it.isBlank() })
    }

    private fun Page.printable(runs: List<Run>) = runs.map { it.copy(text = printable(it.text, if (it.bold) fonts.bold else fonts.regular)) }

    /** One line of words from [x]; spread to [justifyTo] points when given, otherwise one space apart. */
    private fun Page.words(line: List<List<Run>>, x: Float, baseline: Float, size: Float, justifyTo: Float?) {
        val space = textWidth(" ", fonts.regular, size)
        val gap = if (justifyTo == null || line.size < 2) space else {
            val natural = line.sumOf { wordWidth(it, fonts.regular, fonts.bold, size).toDouble() }.toFloat()
            maxOf(space, (justifyTo - natural) / (line.size - 1))
        }
        var left = x
        line.forEach { word ->
            word.forEach { run ->
                val font = if (run.bold) fonts.bold else fonts.regular
                text(run.text, font, size, left, baseline)
                left += textWidth(run.text, font, size)
            }
            left += gap
        }
    }

    // Equipment pages, landscape

    private fun Page.equipmentPage(snapshot: ReportSnapshot, copy: Copy, images: Images, rows: List<ReportRow>, page: Int, pages: Int) {
        provisionalMark(snapshot)
        header(snapshot, copy, images)
        grid(rows, firstNumber = (page - 1) * ROWS_PER_PAGE + 1)
        footer(snapshot, images, page, pages)
    }

    private fun Page.header(snapshot: ReportSnapshot, copy: Copy, images: Images) {
        val headerWidth = HEADER_HEIGHT * images.header.width / images.header.height
        image(images.header, MARGIN, HEADER_TOP, headerWidth, HEADER_HEIGHT)

        // "Nome do Cliente" and "Morada Intervenção", as the template
        val boxLeft = MARGIN + headerWidth + 10f
        val boxWidth = width - MARGIN - boxLeft
        val site = listOf(snapshot.site.name, snapshot.site.address).filter { it.isNotBlank() }.joinToString(" — ")
        listOf("Nome do Cliente:" to snapshot.customer.name, "Morada Intervenção" to site).forEachIndexed { index, (label, value) ->
            val top = HEADER_TOP + index * CLIENT_ROW_HEIGHT
            rect(boxLeft, top, CLIENT_LABEL_WIDTH, CLIENT_ROW_HEIGHT, 0.6f)
            rect(boxLeft + CLIENT_LABEL_WIDTH, top, boxWidth - CLIENT_LABEL_WIDTH, CLIENT_ROW_HEIGHT, 0.6f)
            text(label, fonts.bold, 8f, boxLeft + 4f, top + CLIENT_ROW_HEIGHT / 2 + 2.8f)
            val lines = wrap(printable(value, fonts.regular), fonts.regular, 7.5f, boxWidth - CLIENT_LABEL_WIDTH - 8f, 2)
            val first = top + CLIENT_ROW_HEIGHT / 2 + 2.6f - (lines.size - 1) * 4.5f
            lines.forEachIndexed { line, it -> text(it, fonts.regular, 7.5f, boxLeft + CLIENT_LABEL_WIDTH + 4f, first + line * 9f) }
        }
        // What the template has no place for, read as part of the header
        val infoBaseline = HEADER_TOP + 2 * CLIENT_ROW_HEIGHT + 10f
        val fields = listOf(
            Triple("Nº cliente:", snapshot.customer.number, 70f),
            Triple("NIPC:", snapshot.customer.nif, 72f),
            Triple("Data da intervenção:", snapshot.visitDate, 112f),
        )
        var x = boxLeft
        fields.forEach { (label, value, fieldWidth) ->
            field(label, value, x, infoBaseline, fieldWidth)
            x += fieldWidth + 6f
        }
        field("Oficina:", snapshot.workshop, x, infoBaseline, width - MARGIN - x)

        // The number, the provisional line and ORIGINAL or CÓPIA between the header and the table
        val strip = HEADER_TOP + HEADER_HEIGHT + 12f
        text(fit(printable("Relatório Nº ${snapshot.number}", fonts.bold), fonts.bold, 10f, 300f), fonts.bold, 10f, MARGIN, strip)
        rightAligned(copy.label, fonts.bold, 11f, width - MARGIN, strip + 0.5f)
        provisionalLine(snapshot, width / 2, strip, 260f)
    }

    /** A bold label and its value on one line, cut to [width]. */
    private fun Page.field(label: String, value: String, x: Float, baseline: Float, width: Float) {
        text(label, fonts.bold, FIELD_SIZE, x, baseline)
        val labelWidth = textWidth(label, fonts.bold, FIELD_SIZE) + 2.5f
        text(fit(printable(value, fonts.regular), fonts.regular, FIELD_SIZE, width - labelWidth), fonts.regular, FIELD_SIZE, x + labelWidth, baseline)
    }

    /** The table of [rows]; the rows a page does not fill are drawn empty, numbered on from [firstNumber], as the template. */
    private fun Page.grid(rows: List<ReportRow>, firstNumber: Int) {
        // The two group headings over the identification and the check columns
        var x = MARGIN
        GROUPS.forEach { (heading, columns) ->
            val groupWidth = columns.sumOf { it.width.toDouble() }.toFloat()
            if (heading != null) {
                rect(x, GRID_TOP, groupWidth, GROUP_HEIGHT, 1f)
                centered(heading, fonts.bold, 9f, x + groupWidth / 2, GRID_TOP + GROUP_HEIGHT / 2 + 3.2f)
            }
            x += groupWidth
        }
        // Column headings
        val headingsTop = GRID_TOP + GROUP_HEIGHT
        x = MARGIN
        COLUMNS.forEach { column ->
            rect(x, headingsTop, column.width, HEADING_HEIGHT, 0.5f)
            // As large as lets every word of the heading fit whole
            val room = column.width - 2f
            val size = generateSequence(HEADING_SIZE) { it - 0.2f }.takeWhile { it >= MIN_CELL_SIZE }
                .firstOrNull { size -> column.heading.split(' ').all { textWidth(it, fonts.bold, size) <= room } } ?: MIN_CELL_SIZE
            val leading = size * 1.15f
            val lines = wrap(column.heading, fonts.bold, size, room, 3)
            val first = headingsTop + (HEADING_HEIGHT - lines.size * leading) / 2 + size * 0.85f
            lines.forEachIndexed { index, line -> centered(line, fonts.bold, size, x + column.width / 2, first + index * leading) }
            x += column.width
        }
        // One block per extinguisher: the row of cells, then its "Localização" and "Observação" line
        val rowsTop = headingsTop + HEADING_HEIGHT
        repeat(ROWS_PER_PAGE) { index ->
            val row = rows.getOrNull(index)
            val top = rowsTop + index * ROW_BLOCK_HEIGHT
            x = MARGIN
            COLUMNS.forEachIndexed { columnIndex, column ->
                rect(x, top, column.width, ROW_HEIGHT, 0.4f)
                val value = when {
                    row != null -> column.value(row)
                    columnIndex == 0 -> "${firstNumber + index}"
                    else -> ""
                }
                cell(value, x, top, column.width, ROW_HEIGHT)
                x += column.width
            }
            val noteTop = top + ROW_HEIGHT
            rect(MARGIN, noteTop, CONTENT_WIDTH, NOTE_HEIGHT, 0.4f)
            note("Localização:", row?.location.orEmpty(), MARGIN, noteTop, LOCATION_WIDTH)
            note("Observação:", row?.observation.orEmpty(), MARGIN + LOCATION_WIDTH, noteTop, CONTENT_WIDTH - LOCATION_WIDTH)
        }
        // The table's outline, as the template draws it
        rect(MARGIN, headingsTop, CONTENT_WIDTH, HEADING_HEIGHT + ROWS_PER_PAGE * ROW_BLOCK_HEIGHT, 1f)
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

    /** A bold label and its value in up to two lines, inside [width] from [x]. */
    private fun Page.note(label: String, value: String, x: Float, top: Float, width: Float) {
        val first = top + NOTE_HEIGHT / 2 - NOTE_LEADING / 2 + NOTE_SIZE * 0.35f
        text(label, fonts.bold, NOTE_SIZE, x + CELL_PADDING + 1f, first)
        val left = x + CELL_PADDING + 1f + textWidth(label, fonts.bold, NOTE_SIZE) + 3f
        wrap(printable(value, fonts.regular), fonts.regular, NOTE_SIZE, x + width - CELL_PADDING - left, 2).forEachIndexed { index, line ->
            text(line, fonts.regular, NOTE_SIZE, left, first + index * NOTE_LEADING)
        }
    }

    private fun Page.footer(snapshot: ReportSnapshot, images: Images, page: Int, pages: Int) {
        // "Legenda: …", every code in the grid
        val legendTop = GRID_TOP + GROUP_HEIGHT + HEADING_HEIGHT + ROWS_PER_PAGE * ROW_BLOCK_HEIGHT
        val legend = listOf(Run("Legenda:", true)) + LEGEND.map { (heading, entries) -> Run(" $heading: $entries.", false) }
        var baseline = legendTop + 8f
        wrapRuns(legend, fonts.regular, fonts.bold, LEGEND_SIZE, CONTENT_WIDTH - 6f, 4).forEach {
            words(it, MARGIN + 3f, baseline, LEGEND_SIZE, justifyTo = null)
            baseline += LEGEND_LEADING
        }

        // General remarks on yellow, as the template, and the certification under them
        val remarksTop = BOTTOM_TOP
        val remarksWidth = CONTENT_WIDTH * 2 / 3
        stream.saveGraphicsState()
        stream.setNonStrokingColor(REMARKS_FILL)
        stream.addRect(MARGIN, height - remarksTop - REMARKS_HEIGHT, remarksWidth, REMARKS_HEIGHT)
        stream.fill()
        stream.restoreGraphicsState()
        rect(MARGIN, remarksTop, remarksWidth, REMARKS_HEIGHT, 0.5f)
        text("Observações:", fonts.bold, 9f, MARGIN + 6f, remarksTop + 11f)
        wrap(printable(snapshot.generalObservations, fonts.regular), fonts.regular, 6.5f, remarksWidth - 12f, 3).forEachIndexed { index, line ->
            text(line, fonts.regular, 6.5f, MARGIN + 6f, remarksTop + 20f + index * 7.5f)
        }
        val certificationHeight = 40f
        image(images.certification, MARGIN, remarksTop + REMARKS_HEIGHT + 3f, certificationHeight * images.certification.width / images.certification.height, certificationHeight)

        // The three signatures, stacked over their rules as the template: the drawing on the left, the name and the title
        // on the right
        val left = MARGIN + remarksWidth + 16f
        val signatures = snapshot.signatures
        listOf(
            Triple("Cliente", signatures.customer, signatures.customerName),
            Triple("Técnico de Manutenção", signatures.technician, signatures.technicianName),
            Triple("Técnico Coordenador de Manutenção", signatures.coordinator.orEmpty(), signatures.coordinatorName.orEmpty()),
        ).forEachIndexed { index, (title, path, name) ->
            val rule = BOTTOM_TOP + (index + 1) * SIGNATURE_SLOT
            val drawHeight = SIGNATURE_SLOT - 4f
            val textLeft = left + drawHeight * 3 + 6f
            rightAligned(title, fonts.bold, 7f, width - MARGIN, rule - 3f)
            rightAligned(fit(printable(name, fonts.regular), fonts.regular, 6.5f, width - MARGIN - textLeft), fonts.regular, 6.5f, width - MARGIN, rule - 12f)
            stream.drawSignature(path, left, height - (rule - 1.5f), drawHeight * 3, drawHeight)
            line(left, rule, width - MARGIN, rule, if (index == 2) 1.2f else 0.8f)
        }

        // "N.º ANEPC", the issue date and the page, as the template's last line
        val last = height - 12f
        text(printable(snapshot.templateCode, fonts.regular), fonts.regular, 6f, MARGIN, last)
        rightAligned("Pág. $page/$pages", fonts.bold, 8f, width - MARGIN, last)
        rightAligned("DATA: ${snapshot.issueDate}", fonts.regular, 8f, width - MARGIN - 70f, last)
        rightAligned(printable("N.º ANEPC: ${snapshot.company.anepc}", fonts.regular), fonts.regular, 8f, width - MARGIN - 180f, last)
    }

    /** The light diagonal "PROVISÓRIO" across a page of the non-official series, under everything else. */
    private fun Page.provisionalMark(snapshot: ReportSnapshot) {
        if (snapshot.official) return
        val angle = Math.toRadians(WATERMARK_ANGLE)
        // As large as fits across the page at that angle, at most 110 pt
        val size = minOf(110f, 0.9f * width / (textWidth(WATERMARK, fonts.bold, 1f) * cos(angle).toFloat()))
        val textWidth = textWidth(WATERMARK, fonts.bold, size)
        val capHeight = size * 0.7f
        // Start so that the word's centre is the page's centre
        val startX = width / 2 - (cos(angle) * textWidth / 2 - sin(angle) * capHeight / 2).toFloat()
        val startY = height / 2 - (sin(angle) * textWidth / 2 + cos(angle) * capHeight / 2).toFloat()
        stream.saveGraphicsState()
        stream.setNonStrokingColor(0.88f)
        stream.beginText()
        stream.setFont(fonts.bold, size)
        stream.setTextMatrix(Matrix.getRotateInstance(angle, startX, startY))
        stream.showText(WATERMARK)
        stream.endText()
        stream.restoreGraphicsState()
    }

    private fun Page.provisionalLine(snapshot: ReportSnapshot, center: Float, baseline: Float, room: Float) {
        if (!snapshot.official) centered(fit(PROVISIONAL_LINE, fonts.bold, 6.5f, room), fonts.bold, 6.5f, center, baseline)
    }

    private enum class Copy(val label: String) { ORIGINAL("ORIGINAL"), COPY("CÓPIA") }

    private class Fonts(val regular: PDFont, val bold: PDFont)

    /** The client's images, each embedded once and drawn on every page that shows it. */
    private class Images(val header: PDImageXObject, val footer: PDImageXObject, val certification: PDImageXObject)

    /** Drawing on one page of [width] × [height], with y measured from the top of the page. Text must already be [printable]. */
    private class Page(val stream: PDPageContentStream, val fonts: Fonts, val width: Float, val height: Float) {
        fun text(text: String, font: PDFont, size: Float, x: Float, baseline: Float) {
            if (text.isEmpty()) return
            stream.beginText()
            stream.setFont(font, size)
            stream.newLineAtOffset(x, height - baseline)
            stream.showText(text)
            stream.endText()
        }

        fun centered(text: String, font: PDFont, size: Float, center: Float, baseline: Float) =
            text(text, font, size, center - textWidth(text, font, size) / 2, baseline)

        fun rightAligned(text: String, font: PDFont, size: Float, right: Float, baseline: Float) =
            text(text, font, size, right - textWidth(text, font, size), baseline)

        fun rect(x: Float, top: Float, width: Float, height: Float, lineWidth: Float) {
            stream.setLineWidth(lineWidth)
            stream.addRect(x, this.height - top - height, width, height)
            stream.stroke()
        }

        fun line(x1: Float, top1: Float, x2: Float, top2: Float, lineWidth: Float) {
            stream.setLineWidth(lineWidth)
            stream.moveTo(x1, height - top1)
            stream.lineTo(x2, height - top2)
            stream.stroke()
        }

        fun image(image: PDImageXObject, x: Float, top: Float, width: Float, height: Float) =
            stream.drawImage(image, x, this.height - top - height, width, height)
    }

    /** A grid column: its heading, its width in points and the row's value. */
    private class Column(val heading: String, val width: Float, val value: (ReportRow) -> String)

    private companion object {
        const val ROWS_PER_PAGE = 11

        val PORTRAIT = PDRectangle.A4
        val LANDSCAPE = PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)

        // The Termo
        const val TERMO_IMAGE_MARGIN = 36f
        const val TERMO_LEFT = 64f
        const val TERMO_RIGHT = 50f
        const val TERMO_SIZE = 10.5f
        const val TERMO_LEADING = 15f
        const val FIELD_LINE_SIZE = 11.5f
        const val BLANK = "____________________"
        val PLACEHOLDER = Regex("\\{([A-Za-z.]+)}")

        // Equipment pages
        const val MARGIN = 20f
        val CONTENT_WIDTH = LANDSCAPE.width - 2 * MARGIN
        const val HEADER_TOP = 10f
        const val HEADER_HEIGHT = 64f
        const val CLIENT_ROW_HEIGHT = 22f
        const val CLIENT_LABEL_WIDTH = 88f
        const val FIELD_SIZE = 6.8f

        const val GRID_TOP = 94f
        const val GROUP_HEIGHT = 14f
        const val HEADING_HEIGHT = 24f
        const val HEADING_SIZE = 5.6f
        const val ROW_HEIGHT = 14f
        const val NOTE_HEIGHT = 16f
        const val ROW_BLOCK_HEIGHT = ROW_HEIGHT + NOTE_HEIGHT
        const val CELL_SIZE = 5.5f
        const val MIN_CELL_SIZE = 4.25f
        const val CELL_LEADING = 6.2f
        const val CELL_PADDING = 1.5f
        const val NOTE_SIZE = 6f
        const val NOTE_LEADING = 6.8f
        val LOCATION_WIDTH = CONTENT_WIDTH * 0.4f

        const val LEGEND_SIZE = 5.2f
        const val LEGEND_LEADING = 6.2f
        val BOTTOM_TOP = GRID_TOP + GROUP_HEIGHT + HEADING_HEIGHT + ROWS_PER_PAGE * ROW_BLOCK_HEIGHT + 4 * LEGEND_LEADING + 6f
        const val REMARKS_HEIGHT = 40f
        val SIGNATURE_SLOT = (LANDSCAPE.height - 22f - BOTTOM_TOP) / 3
        /** The template's light yellow, ≈ #F9E4A2. */
        val REMARKS_FILL = Color(0xF9, 0xE4, 0xA2)

        const val WATERMARK = "PROVISÓRIO"
        const val WATERMARK_ANGLE = 28.0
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

        /** The columns by group: "Identificação", "Verificou", and the last ones, which have no group heading. */
        val GROUPS: List<Pair<String?, List<Column>>> = run {
            val identification = listOf(
                Column("Nº identificação", 34f) { it.identification },
                Column("Nº Cadastro", 34f) { it.registry },
                Column("Data de fab.", 36f) { it.manufacturedOn },
                Column("Nº Série", 46f) { it.serial },
                Column("Marca Extintor", 42f) { it.brand },
                Column("Tipo Extintor", 42f) { it.type },
                Column("Cap. Kg", 22f) { it.capacity },
                Column("Última P.Hidráulica", 38f) { it.lastHydraulicTest },
                Column("Último Carregamento", 38f) { it.lastCharge },
                Column("Lote Pó Químico", 38f) { it.powderBatch },
                Column("Estado Extintor", 30f) { it.status },
                Column("Pres. Ench.", 22f) { it.pressure },
            )
            val checks = listOf<Pair<String, (ReportRow) -> String>>(
                "CV" to { it.cv }, "MD" to { it.md }, "PQ" to { it.pq }, "VM" to { it.vm }, "TP" to { it.tp },
                "SU" to { it.su }, "IF" to { it.`if` }, "BA" to { it.ba }, "ES" to { it.es }, "SE" to { it.se },
                "TC" to { it.tc }, "CE" to { it.ce }, "ME" to { it.me },
            ).map { (code, value) -> Column(code, 14f, value) }
            val weight = Column("Peso Final", 24f) { it.finalWeight }
            val parts = Column("Peças Subst.", 64f) { it.replacedParts }
            val result = Column("Resultado Final", 28f) { it.result }
            val used = (identification + checks + listOf(weight, parts, result)).sumOf { it.width.toDouble() }.toFloat()
            val operation = Column("Operação Efectuada", CONTENT_WIDTH - used) { it.operation }
            listOf("Identificação" to identification, "Verificou" to checks, null to listOf(weight, parts, operation, result))
        }
        val COLUMNS: List<Column> = GROUPS.flatMap { it.second }
    }
}
