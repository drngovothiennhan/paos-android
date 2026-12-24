package com.drtamphuc.aiteam.os.util

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.drtamphuc.aiteam.os.ui.*
import com.drtamphuc.aiteam.os.util.DocTaiLieu.Bang
import com.drtamphuc.aiteam.os.util.DocTaiLieu.Doan
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class DocTaiLieuTest {
    @get:Rule val compose = createComposeRule()
    private fun zip(ten: String, vararg e: Pair<String, String>) = File(File(RuntimeEnvironment.getApplication().cacheDir, "xem").apply { mkdirs() }, ten).also { f -> ZipOutputStream(f.outputStream()).use { z -> e.forEach { (n, s) -> z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray()); z.closeEntry() } } }
    private val W = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
    private val word get() = zip("Ke_hoach.docx",
        "word/document.xml" to """<w:document $W><w:body><w:p><w:pPr><w:pStyle w:val="H1"/></w:pPr><w:r><w:t>Kế hoạch ôn Nội</w:t></w:r></w:p>
        <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="3"/></w:numPr></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>Ngày 1</w:t></w:r><w:r><w:rPr><w:b w:val="0"/></w:rPr><w:t>: tim mạch</w:t></w:r></w:p>
        <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="3"/></w:numPr></w:pPr><w:r><w:t>hô hấp</w:t></w:r></w:p>
        <w:tbl><w:tblPr><w:tblStyle w:val="G"/></w:tblPr><w:tr><w:tc><w:p><w:r><w:t>Giờ</w:t></w:r></w:p></w:tc><w:tc><w:tcPr><w:gridSpan w:val="2"/></w:tcPr><w:p><w:r><w:t>Việc</w:t></w:r></w:p></w:tc></w:tr></w:tbl></w:body></w:document>""",
        "word/styles.xml" to """<w:styles $W><w:style w:styleId="H1"><w:name w:val="heading 1"/></w:style></w:styles>""",
        "word/numbering.xml" to """<w:numbering $W><w:abstractNum w:abstractNumId="0"><w:lvl w:ilvl="0"><w:numFmt w:val="decimal"/><w:lvlText w:val="%1)"/></w:lvl></w:abstractNum><w:num w:numId="3"><w:abstractNumId w:val="0"/></w:num></w:numbering>""")

    @Test fun wordGiuTieuDeDanhSachBang() {
        val k = DocTaiLieu.doc(word)
        assertEquals(1, (k[0] as Doan).cap)
        assertEquals("1)", (k[1] as Doan).dau); assertEquals("2)", (k[2] as Doan).dau)
        assertEquals(listOf("Ngày 1" to true, ": tim mạch" to false), (k[1] as Doan).chu.map { it.chu to it.dam })
        assertEquals(Bang(listOf(listOf("Giờ", "Việc", ""))), k[3])
    }

    @Test fun excelHienNgayVaSoDung() {
        val M = "xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\""
        val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        val f = zip("a.xlsx", "xl/workbook.xml" to """<workbook $M xmlns:r="$R"><sheets><sheet name="Lịch" sheetId="1" r:id="rId1"/></sheets></workbook>""",
            "xl/_rels/workbook.xml.rels" to """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Target="worksheets/sheet1.xml"/></Relationships>""",
            "xl/sharedStrings.xml" to """<sst $M><si><t>Môn</t></si></sst>""", "xl/styles.xml" to """<styleSheet $M><cellXfs><xf numFmtId="0"/><xf numFmtId="14"/></cellXfs></styleSheet>""",
            "xl/worksheets/sheet1.xml" to """<worksheet $M><sheetData><row r="1"><c r="A1" t="s"><v>0</v></c><c r="C1" s="1"><v>46378</v></c><c r="D1"><f>1+1</f><v>2.5</v></c></row></sheetData></worksheet>""")
        assertEquals(listOf(listOf("Môn", "", "22/12/2026", "2,5")), (DocTaiLieu.doc(f)[1] as Bang).hang)
    }

    @Test fun manXemHienNoiDungVaNutPhu() {
        val f = word
        compose.setContent { OsTheme { XemTepTrongMay(f.name, f, null, {}, {}) } }
        compose.waitUntil(8000) { compose.onAllNodesWithText("Kế hoạch ôn Nội").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Sửa").assertIsDisplayed(); compose.onNodeWithText("Chia sẻ").assertIsDisplayed(); compose.onNodeWithText("Đóng").assertIsDisplayed()
    }

    @Test fun tepHongKhongVang() {
        val f = zip("hong.docx", "x" to "y")
        compose.setContent { OsTheme { XemTepTrongMay(f.name, f, null, {}, {}) } }
        compose.waitUntil(8000) { compose.onAllNodesWithText("Chưa đọc được tệp này", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }
}
