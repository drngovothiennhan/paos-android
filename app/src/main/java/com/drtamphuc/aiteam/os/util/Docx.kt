package com.drtamphuc.aiteam.os.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Markdown → Word (.docx) tối giản, chạy trên máy không cần mạng: tiêu đề #/##/###, gạch đầu dòng, danh sách số,
 * **đậm**, *nghiêng*. Font Times New Roman 13 theo thói quen văn bản hành chính.
 */
object Docx {
    internal fun esc(s: String) = s.replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]"), "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun runs(text: String): String {
        val sb = StringBuilder()
        // tách **đậm** và *nghiêng*
        Regex("(\\*\\*[^*]+\\*\\*|\\*[^*\\s][^*]*\\*|[^*]+|\\*)").findAll(text).forEach { m ->
            val t = m.value
            val (chu, rpr) = when {
                t.length > 4 && t.startsWith("**") && t.endsWith("**") -> t.substring(2, t.length - 2) to "<w:b/>"
                t.length > 2 && t.startsWith("*") && t.endsWith("*") -> t.substring(1, t.length - 1) to "<w:i/>"
                else -> t to ""
            }
            sb.append("<w:r>").append(if (rpr.isNotEmpty()) "<w:rPr>$rpr</w:rPr>" else "")
                .append("<w:t xml:space=\"preserve\">").append(esc(chu.replace("`", ""))).append("</w:t></w:r>")
        }
        return sb.toString()
    }

    private fun para(text: String, style: String? = null, indent: Int = 0) =
        "<w:p><w:pPr>" + (style?.let { "<w:pStyle w:val=\"$it\"/>" } ?: "") +
            (if (indent > 0) "<w:ind w:left=\"$indent\" w:hanging=\"280\"/>" else "") + "</w:pPr>" + runs(text) + "</w:p>"

    private fun bang(hang: List<List<String>>): String {
        val soCot = hang.maxOf { it.size }
        val vien = listOf("top", "left", "bottom", "right", "insideH", "insideV").joinToString("") { "<w:$it w:val=\"single\" w:sz=\"4\" w:color=\"808080\"/>" }
        return "<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\"/><w:tblBorders>$vien</w:tblBorders></w:tblPr><w:tblGrid>" +
            "<w:gridCol/>".repeat(soCot) + "</w:tblGrid>" +
            hang.mapIndexed { r, o ->
                "<w:tr>" + (0 until soCot).joinToString("") { c ->
                    val chu = o.getOrElse(c) { "" }
                    "<w:tc><w:p><w:pPr><w:spacing w:after=\"0\"/><w:jc w:val=\"left\"/></w:pPr>" + runs(if (r == 0 && chu.isNotBlank()) "**" + chu.replace("**", "") + "**" else chu) + "</w:p></w:tc>"
                } + "</w:tr>"
            }.joinToString("") + "</w:tbl><w:p/>"
    }

    fun body(md: String): String = buildString {
        val dangBang = mutableListOf<List<String>>()
        fun chotBang() { if (dangBang.isNotEmpty()) append(bang(dangBang)); dangBang.clear() }
        md.replace("\r", "").lines().forEach { raw ->
            val l = raw.trimEnd()
            val o = Xlsx.oBang(l)
            if (o != null) { if (o.isNotEmpty()) dangBang.add(o); return@forEach }
            chotBang()
            when {
                l.isBlank() -> {}
                l.startsWith("### ") -> append(para(l.drop(4), "Heading3"))
                l.startsWith("## ") -> append(para(l.drop(3), "Heading2"))
                l.startsWith("# ") -> append(para(l.drop(2), "Title"))
                Regex("^\\s*[-*+] ").containsMatchIn(l) -> append(para("• " + l.trimStart().drop(2), indent = 360 + (l.length - l.trimStart().length) * 120))
                Regex("^\\s*\\d+[.)] ").containsMatchIn(l) -> append(para(l.trim(), indent = 360))
                else -> append(para(l))
            }
        }
        chotBang()
    }

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/><w:sz w:val="26"/><w:lang w:val="vi-VN"/></w:rPr></w:rPrDefault>
<w:pPrDefault><w:pPr><w:spacing w:after="80" w:line="300" w:lineRule="auto"/><w:jc w:val="both"/></w:pPr></w:pPrDefault></w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
<w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:pPr><w:jc w:val="center"/><w:spacing w:after="120"/></w:pPr><w:rPr><w:b/><w:caps/><w:sz w:val="32"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="200" w:after="80"/><w:outlineLvl w:val="1"/></w:pPr><w:rPr><w:b/><w:color w:val="1F4E79"/><w:sz w:val="28"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:basedOn w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="120"/><w:outlineLvl w:val="2"/></w:pPr><w:rPr><w:b/><w:i/></w:rPr></w:style>
</w:styles>"""

    /** Ghi tệp .docx từ Markdown. */
    fun ghi(md: String, out: File): File {
        out.parentFile?.mkdirs()
        ZipOutputStream(out.outputStream()).use { z ->
            fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""")
            put("word/_rels/document.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("word/styles.xml", STYLES)
            put("word/document.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>${body(md)}<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1701" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>""")
        }
        return out
    }

    fun tenTep(ten: String): String = java.text.Normalizer.normalize(ten, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D')
        .replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').take(50).ifBlank { "ghi-chu" }

    /** Tạo Word trong bộ nhớ tạm (thư mục đã khai báo FileProvider) rồi mở hộp Chia sẻ/Mở bằng. */
    fun chiaSe(c: Context, ten: String, md: String) {
        val f = ghi(md, File(File(c.cacheDir, "van-phong"), tenTep(ten) + ".docx"))
        com.drtamphuc.aiteam.os.data.LuuVeMay.luu(c, f)
        val uri = FileProvider.getUriForFile(c, "com.drtamphuc.aiteam.fileprovider", f)
        val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        val gui = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, ten)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        c.startActivity(Intent.createChooser(gui, "Gửi hoặc mở bản Word").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
