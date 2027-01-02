package io.github.abolfazlrwm.hesab.export

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
private const val RELATIONS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val PACKAGE = "http://schemas.openxmlformats.org/package/2006"
private const val CONTENT = "application/vnd.openxmlformats-officedocument.spreadsheetml"

// Places in the cellXfs list below. Everything starts on the right, so that no value touches the next column.
private const val HEADER_STYLE = 1
private const val NUMBER_STYLE = 2

private const val STYLES = """<styleSheet xmlns="$MAIN">
<numFmts count="1"><numFmt numFmtId="164" formatCode="#,##0;[Red]-#,##0"/></numFmts>
<fonts count="2">
<font><sz val="11"/><name val="Tahoma"/></font>
<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Tahoma"/></font>
</fonts>
<fills count="3">
<fill><patternFill patternType="none"/></fill>
<fill><patternFill patternType="gray125"/></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF0F766E"/></patternFill></fill>
</fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="3">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment horizontal="right"/></xf>
<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="right"/></xf>
<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="right"/></xf>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""

/** A column and its width in characters. */
data class Column(val title: String, val width: Int)

/** A table with its first row frozen and filters on it. Numbers can be calculated with, everything else is text. */
data class Sheet(val name: String, val columns: List<Column>, val rows: List<List<Any?>>) {
    /** All cells, as in "A1:J20", or "$A$1:$J$20" with a dollar as the [mark]. */
    fun range(mark: String = ""): String = cellName(0, 0, mark) + ":" + cellName(columns.lastIndex, rows.size, mark)
}

/** Writes an .xlsx file, which is a zip of a few XML parts, and closes the stream. */
fun writeSpreadsheet(sheets: List<Sheet>, output: OutputStream) {
    val zip = ZipOutputStream(output)
    val writer = zip.bufferedWriter()
    fun part(name: String, content: Appendable.() -> Unit) {
        zip.putNextEntry(ZipEntry(name))
        writer.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""").append('\n')
        writer.content()
        writer.flush()
        zip.closeEntry()
    }
    writer.use {
        part("[Content_Types].xml") { appendContentTypes(sheets.size) }
        part("_rels/.rels") { appendRelations(listOf("officeDocument" to "xl/workbook.xml")) }
        part("xl/workbook.xml") { appendWorkbook(sheets) }
        part("xl/_rels/workbook.xml.rels") {
            appendRelations(sheets.indices.map { "worksheet" to "worksheets/sheet${it + 1}.xml" } + ("styles" to "styles.xml"))
        }
        part("xl/styles.xml") { append(STYLES) }
        sheets.forEachIndexed { index, sheet -> part("xl/worksheets/sheet${index + 1}.xml") { appendSheet(sheet) } }
    }
}

private fun Appendable.appendContentTypes(sheetCount: Int) {
    append("""<Types xmlns="$PACKAGE/content-types">""")
    append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
    append("""<Default Extension="xml" ContentType="application/xml"/>""")
    append("""<Override PartName="/xl/workbook.xml" ContentType="$CONTENT.sheet.main+xml"/>""")
    append("""<Override PartName="/xl/styles.xml" ContentType="$CONTENT.styles+xml"/>""")
    for (number in 1..sheetCount) {
        append("""<Override PartName="/xl/worksheets/sheet$number.xml" ContentType="$CONTENT.worksheet+xml"/>""")
    }
    append("</Types>")
}

private fun Appendable.appendRelations(targets: List<Pair<String, String>>) {
    append("""<Relationships xmlns="$PACKAGE/relationships">""")
    targets.forEachIndexed { index, (type, target) ->
        append("""<Relationship Id="rId${index + 1}" Type="$RELATIONS/$type" Target="$target"/>""")
    }
    append("</Relationships>")
}

private fun Appendable.appendWorkbook(sheets: List<Sheet>) {
    append("""<workbook xmlns="$MAIN" xmlns:r="$RELATIONS"><sheets>""")
    sheets.forEachIndexed { index, sheet ->
        append("""<sheet name="${sheet.name.xml()}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
    }
    append("</sheets><definedNames>")
    // Excel keeps the range of a filter under this name as well.
    sheets.forEachIndexed { index, sheet ->
        append("""<definedName name="_xlnm._FilterDatabase" localSheetId="$index" hidden="1">""")
        append("'${sheet.name.xml()}'!${sheet.range(mark = "$")}</definedName>")
    }
    append("</definedNames></workbook>")
}

private fun Appendable.appendSheet(sheet: Sheet) {
    append("""<worksheet xmlns="$MAIN"><sheetViews><sheetView rightToLeft="1" workbookViewId="0">""")
    append("""<pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>""")
    sheet.columns.forEachIndexed { index, column ->
        append("""<col min="${index + 1}" max="${index + 1}" width="${column.width}" customWidth="1"/>""")
    }
    append("</cols><sheetData>")
    appendRow(0, sheet.columns.map { it.title }, textStyle = HEADER_STYLE)
    sheet.rows.forEachIndexed { index, cells -> appendRow(index + 1, cells) }
    append("""</sheetData><autoFilter ref="${sheet.range()}"/></worksheet>""")
}

private fun Appendable.appendRow(row: Int, cells: List<Any?>, textStyle: Int = 0) {
    append("""<row r="${row + 1}">""")
    cells.forEachIndexed { column, value ->
        val name = cellName(column, row)
        when (value) {
            null -> Unit
            is Number -> append("""<c r="$name" s="$NUMBER_STYLE"><v>$value</v></c>""")
            else -> {
                append("""<c r="$name" s="$textStyle" t="inlineStr"><is><t xml:space="preserve">""")
                append(value.toString().xml()).append("</t></is></c>")
            }
        }
    }
    append("</row>")
}

/** "A1" for the first cell and "AB3" for column 27 in row 2. */
private fun cellName(column: Int, row: Int, mark: String = ""): String {
    val letters = generateSequence(column) { (it / 26 - 1).takeIf { rest -> rest >= 0 } }.map { 'A' + it % 26 }
    return mark + letters.joinToString("").reversed() + mark + (row + 1)
}

private fun String.xml(): String = buildString(length) {
    for (ch in this@xml) {
        when {
            ch == '&' -> append("&amp;")
            ch == '<' -> append("&lt;")
            ch == '>' -> append("&gt;")
            ch == '"' -> append("&quot;")
            // XML has no way to write the other control characters.
            ch in ' '..'\uFFFD' || ch == '\n' || ch == '\t' -> append(ch)
        }
    }
}
