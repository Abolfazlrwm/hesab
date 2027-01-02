package io.github.abolfazlrwm.hesab.export

import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliDate
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigDecimal
import java.time.ZonedDateTime
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class SpreadsheetTest {
    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()
    private val rows = DemoData.messages(now).mapNotNull { SmsIngestor.toEntity(it) }

    /** Every part of the file by its name. A part that isn't well-formed XML fails here. */
    private fun partsOf(vararg sheets: Sheet): Map<String, Element> {
        val file = ByteArrayOutputStream().also { writeSpreadsheet(sheets.toList(), it) }.toByteArray()
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        return ZipInputStream(file.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.associate { it.name to parser.parse(zip.readBytes().inputStream()).documentElement }
        }
    }

    private fun Element.all(tag: String): List<Element> =
        getElementsByTagName(tag).let { found -> List(found.length) { found.item(it) as Element } }

    @Test
    fun cellsKeepTheirPlaceAndTheirType() {
        val sheet = Sheet(
            name = "خرج & دخل",
            columns = listOf(Column("نام", 10), Column("مبلغ", 12)),
            rows = listOf(listOf("<نان> & \"پنیر\"\u0001", BigDecimal("-34000.5")), listOf(null, 7)),
        )
        val parts = partsOf(sheet)
        val page = parts.getValue("xl/worksheets/sheet1.xml")
        val cells = page.all("c").associate { it.getAttribute("r") to it.textContent }
        val expected = mapOf("A1" to "نام", "B1" to "مبلغ", "A2" to "<نان> & \"پنیر\"", "B2" to "-34000.5", "B3" to "7")
        assertEquals(expected, cells)
        assertEquals(listOf("A1", "B1", "A2"), page.all("c").filter { it.getAttribute("t") == "inlineStr" }.map { it.getAttribute("r") })
        assertEquals("1", page.all("sheetView").single().getAttribute("rightToLeft"))
        assertEquals("A1:B3", page.all("autoFilter").single().getAttribute("ref"))

        val workbook = parts.getValue("xl/workbook.xml")
        assertEquals("خرج & دخل", workbook.all("sheet").single().getAttribute("name"))
        assertEquals("'خرج & دخل'!\$A\$1:\$B\$3", workbook.all("definedName").single().textContent)
    }

    @Test
    fun columnsGoOnAfterZ() {
        val sheet = Sheet("پهن", List(53) { Column("$it", 5) }, rows = emptyList())
        val cells = partsOf(sheet).getValue("xl/worksheets/sheet1.xml").all("c")
        assertEquals(listOf("Z1", "AA1", "AZ1", "BA1"), listOf(25, 26, 51, 52).map { cells[it].getAttribute("r") })
    }

    @Test
    fun everyTransactionIsListedNewestFirst() {
        val (transactions, months) = ledgerSheets(rows, recorded = emptyMap())
        assertEquals(rows.size, transactions.rows.size)
        val newest = listOf(
            "1405/09/16",
            "08:00",
            "برداشت",
            "سایر هزینه‌ها",
            BigDecimal("-1850000.0"),
            BigDecimal("-1850000.0"),
            null,
            "بلو بانک",
            null,
            BigDecimal("59390000.0"),
        )
        assertEquals(newest, transactions.rows.first())
        assertEquals(listOf("1405/09 آذر", "1405/08 آبان"), months.rows.take(2).map { it.first() })
        // Opened by hand in Excel, because a test can't tell whether Excel accepts the file.
        val sample = File("build/outputs/roborazzi/hesab-export.xlsx").apply { parentFile?.mkdirs() }
        writeSpreadsheet(listOf(transactions, months), sample.outputStream())
    }

    @Test
    fun theReportColumnAddsUpToTheReport() {
        val body = "بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-5,000,000\nمانده 215,700,410"
        val withdrawal = requireNotNull(SmsIngestor.toEntity(RawSms("+9820004861", body, now)))
        val ownTransfer = withdrawal.copy(smsHash = "own", category = Category.OWN_TRANSFER_OUT.name)
        val day = JalaliDate(1405, 9, 17).toLocalDate()
        val bread = ManualEntry(1_800_000, isIncome = false, Category.FOOD, day, "نان", withdrawal).toRow()
        val recorded = mapOf(withdrawal.smsHash to 1_800_000L)

        val (transactions, months) = ledgerSheets(listOf(withdrawal, ownTransfer, bread), recorded)
        assertEquals(BigDecimal("-1180000.0"), transactions.rows.sumOf { it[4] as BigDecimal })
        assertEquals(BigDecimal("-500000.0"), transactions.rows.sumOf { it[5] as BigDecimal })
        assertEquals(listOf("1405/09 آذر", "0.0", "500000.0", "-500000.0"), months.rows.single().take(4).map { it.toString() })
        val byCategory = months.columns.map { it.title }.zip(months.rows.single()).drop(4)
        assertEquals(listOf("خوراک و رستوران" to BigDecimal("180000.0"), "برداشت نقدی" to BigDecimal("320000.0")), byCategory)
        assertEquals(JalaliCalendar.fromEpochMillis(now), bread.date)
    }
}
