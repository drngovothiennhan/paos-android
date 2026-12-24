package com.drtamphuc.aiteam.os.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Chữ → Excel (.xlsx) tối giản, chạy trên máy: mỗi bảng Markdown (hoặc bảng chép có dấu tab) thành một trang tính;
 * không có bảng thì mỗi dòng một hàng. Ô chữ ghi dạng chuỗi nên không bao giờ thành công thức.
 */
object Xlsx {
    private val VACH = Regex("^\\s*\\|?\\s*:?-+:?\\s*(\\|\\s*:?-*:?\\s*)*$")
    private val SO = Regex("^-?(0|[1-9]\\d{0,14})(\\.\\d+)?$")

    /** Dòng "| a | b |" → ô; dòng ngăn |---| trả danh sách rỗng; không phải dòng bảng → null. */
    internal fun oBang(dong: String): List<String>? {
        val l = dong.trim()
        if (!l.startsWith("|")) return null
        if (VACH.matches(l)) return emptyList()
        return l.removePrefix("|").removeSuffix("|").split(Regex("(?<!\\\\)\\|")).map { it.replace("\\|", "|").trim() }
    }

    private fun sach(s: String) = s.replace("**", "").replace("__", "").replace("`", "").replace("<br>", "\n").trim()

    fun bang(md: String): List<List<List<String>>> {
        val kq = mutableListOf<List<List<String>>>()
        var dang = mutableListOf<List<String>>()
        fun chot() { if (dang.isNotEmpty()) kq.add(dang); dang = mutableListOf() }
        val dong = md.replace("\r", "").lines()
        dong.forEach { l ->
            val o = oBang(l) ?: if ('\t' in l.trim()) l.trim().split('\t') else null
            if (o == null) chot() else if (o.isNotEmpty()) dang.add(o.map(::sach))
        }
        chot()
        if (kq.isNotEmpty()) return kq
        val hang = dong.map { sach(it.trim().replace(Regex("^(#{1,6}|[-*+])\\s+"), "")) }.filter { it.isNotBlank() }
        return listOf(hang.map { listOf(it) }.ifEmpty { listOf(listOf("")) })
    }

    private fun cot(i: Int): String = if (i < 26) ('A' + i).toString() else cot(i / 26 - 1) + ('A' + i % 26)

    /** Cột tiền, số lượng thì số có dấu ngăn hàng nghìn; năm, mã số, số thứ tự để nguyên. */
    internal fun laTien(tua: String, coDauBang: Boolean): Boolean = coDauBang &&
        Regex("tiền|giá|vnđ|vnd|đồng|chi phí|doanh thu|thu nhập|lương|tổng|số lượng|\\bthu\\b|\\bchi\\b", RegexOption.IGNORE_CASE).containsMatchIn(tua) &&
        !Regex("khoản|ngày|tháng|năm|mã", RegexOption.IGNORE_CASE).containsMatchIn(tua)

    private fun trang(b: List<List<String>>, coDauBang: Boolean): String = buildString {
        val soCot = b.maxOf { it.size }
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (coDauBang) append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("<cols>")
        for (c in 0 until soCot) {
            val rong = (b.maxOf { it.getOrElse(c) { "" }.length } + 3).coerceIn(8, if (soCot == 1) 100 else 50)
            append("<col min=\"${c + 1}\" max=\"${c + 1}\" width=\"$rong\" customWidth=\"1\"/>")
        }
        append("</cols><sheetData>")
        b.forEachIndexed { r, hang ->
            append("<row r=\"${r + 1}\">")
            hang.forEachIndexed { c, v ->
                val laSo = SO.matches(v) && v.length <= 15
                val kieu = if (coDauBang && r == 0) 2 else if (laSo && laTien(b[0].getOrElse(c) { "" }, coDauBang)) 3 else 1
                val o = "r=\"${cot(c)}${r + 1}\" s=\"$kieu\""
                if (laSo) append("<c $o><v>$v</v></c>")
                else append("<c $o t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(Docx.esc(v.take(32000))).append("</t></is></c>")
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="12"/><name val="Times New Roman"/></font><font><b/><sz val="12"/><name val="Times New Roman"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFD9E2F3"/></patternFill></fill></fills><borders count="2"><border/><border><left style="thin"/><right style="thin"/><top style="thin"/><bottom style="thin"/></border></borders><cellStyleXfs count="1"><xf/></cellStyleXfs><cellXfs count="4"><xf/><xf borderId="1" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf><xf fontId="1" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf><xf numFmtId="3" borderId="1" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment vertical="top"/></xf></cellXfs></styleSheet>"""

    fun ghi(md: String, out: File): File {
        val ds = bang(md)
        val laBang = md.lineSequence().any { oBang(it) != null || '\t' in it.trim() }
        out.parentFile?.mkdirs()
        ZipOutputStream(out.outputStream()).use { z ->
            fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            val so = ds.indices.map { it + 1 }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
                so.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet$it.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" } + "</Types>")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""" +
                so.joinToString("") { "<sheet name=\"Bảng $it\" sheetId=\"$it\" r:id=\"rId$it\"/>" } + "</sheets></workbook>")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                so.joinToString("") { "<Relationship Id=\"rId$it\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$it.xml\"/>" } +
                "<Relationship Id=\"rId${ds.size + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>")
            put("xl/styles.xml", STYLES)
            ds.forEachIndexed { i, b -> put("xl/worksheets/sheet${i + 1}.xml", trang(b, laBang && b.size > 1)) }
        }
        return out
    }

    fun chiaSe(c: Context, ten: String, md: String) {
        val f = ghi(md, File(File(c.cacheDir, "van-phong"), Docx.tenTep(ten) + ".xlsx"))
        com.drtamphuc.aiteam.os.data.LuuVeMay.luu(c, f)
        val uri = FileProvider.getUriForFile(c, "com.drtamphuc.aiteam.fileprovider", f)
        val gui = Intent(Intent.ACTION_SEND).setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, ten).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        c.startActivity(Intent.createChooser(gui, "Gửi hoặc mở bản Excel").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
