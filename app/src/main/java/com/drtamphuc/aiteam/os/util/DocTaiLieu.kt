package com.drtamphuc.aiteam.os.util

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.SAXException
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/** Đọc Word, Excel, PowerPoint ngay trên máy để xem: chữ đậm nghiêng, tiêu đề, danh sách, bảng, ảnh. Không cần mạng, không cần app khác. */
object DocTaiLieu {
    data class Chu(val chu: String, val dam: Boolean = false, val nghieng: Boolean = false)
    sealed interface Khoi
    /** [cap]: 0 đoạn thường, 1..3 tiêu đề. [dau]: dấu đầu dòng hoặc số thứ tự. */
    data class Doan(val chu: List<Chu>, val cap: Int = 0, val dau: String = "", val giua: Boolean = false) : Khoi { val tron get() = chu.joinToString("") { it.chu } }
    data class Bang(val hang: List<List<String>>, val vien: Boolean = true) : Khoi
    class Anh(val bytes: ByteArray) : Khoi

    val DUOI = setOf("docx", "xlsx", "pptx")
    private const val TOI_DA = 4000

    fun doc(f: File): List<Khoi> = ZipFile(f).use { z ->
        require(z.size() <= 6000) { "Tệp quá lớn" }
        when (f.extension.lowercase()) { "docx" -> word(z); "xlsx" -> excel(z); "pptx" -> chieu(z); else -> error("Chưa xem được loại tệp này") }
    }

    private fun ZipFile.xml(p: String): Element? = getEntry(p)?.let { e ->
        require(e.size <= 16_000_000) { "Tệp quá lớn" }
        val b = getInputStream(e).use { it.readBytes() }
        require(!b.toString(Charsets.UTF_8).contains("<!DOCTYPE", true)) { "Tệp không hợp lệ" }
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true; isExpandEntityReferences = false }.newDocumentBuilder()
            .apply { setEntityResolver { _, _ -> throw SAXException("External reference") } }.parse(b.inputStream()).documentElement
    }
    private fun Element.con(ten: String? = null): List<Element> = generateSequence(firstChild) { it.nextSibling }.filter { it.nodeType == Node.ELEMENT_NODE }.map { it as Element }.filter { ten == null || it.localName == ten }.toList()
    private fun Element.moi(ten: String): List<Element> = getElementsByTagNameNS("*", ten).let { n -> List(n.length) { i -> n.item(i) as Element } }
    /** Thuộc tính theo tên ngắn (w:val, r:embed…), không phụ thuộc tiền tố. */
    private fun Element.tt(ten: String): String = (0 until attributes.length).map { attributes.item(it) }.firstOrNull { it.localName == ten || it.nodeName == ten }?.nodeValue.orEmpty()
    private fun bat(e: Element?) = e != null && e.tt("val") !in setOf("0", "false", "none")
    private fun quanHe(z: ZipFile, p: String) = z.xml(p)?.con("Relationship").orEmpty().associate { it.tt("Id") to it.tt("Target") }

    private fun word(z: ZipFile): List<Khoi> {
        val than = z.xml("word/document.xml")?.con("body")?.firstOrNull() ?: error("Tệp Word lỗi")
        val lk = quanHe(z, "word/_rels/document.xml.rels")
        val so = z.xml("word/numbering.xml")
        val khuon = so?.con("abstractNum").orEmpty().associate { a -> a.tt("abstractNumId") to a.con("lvl").associate { l -> l.tt("ilvl") to (l.con("numFmt").firstOrNull()?.tt("val").orEmpty() to l.con("lvlText").firstOrNull()?.tt("val").orEmpty()) } }
        val kieuSo = so?.con("num").orEmpty().associate { it.tt("numId") to khuon[it.con("abstractNumId").firstOrNull()?.tt("val")] }
        val tenKieu = z.xml("word/styles.xml")?.con("style").orEmpty().associate { it.tt("styleId") to it.con("name").firstOrNull()?.tt("val").orEmpty().lowercase() }
        val dem = HashMap<String, Int>()
        val ra = ArrayList<Khoi>()

        fun chuCua(p: Element): List<Chu> {
            val o = ArrayList<Chu>()
            fun di(e: Element) {
                for (r in e.con()) when (r.localName) {
                    "r" -> {
                        val pr = r.con("rPr").firstOrNull(); val dam = bat(pr?.con("b")?.firstOrNull()); val ng = bat(pr?.con("i")?.firstOrNull())
                        val s = buildString { r.con().forEach { when (it.localName) { "t" -> append(it.textContent); "tab" -> append("  "); "br", "cr" -> append('\n'); "noBreakHyphen" -> append('-') } } }
                        if (s.isNotEmpty()) { val c = o.lastOrNull(); if (c != null && c.dam == dam && c.nghieng == ng) o[o.lastIndex] = c.copy(chu = c.chu + s) else o += Chu(s, dam, ng) }
                    }
                    "hyperlink", "ins", "smartTag", "sdt", "sdtContent", "fldSimple" -> di(r)
                }
            }
            di(p); return o
        }
        fun doan(p: Element) {
            val pr = p.con("pPr").firstOrNull()
            val ma = pr?.con("pStyle")?.firstOrNull()?.tt("val").orEmpty(); val kieu = tenKieu[ma].orEmpty().ifBlank { ma.lowercase() }
            val cap = when { kieu == "title" -> 1; kieu.startsWith("heading") -> (kieu.filter(Char::isDigit).toIntOrNull() ?: 2).coerceIn(1, 3); else -> 0 }
            val np = pr?.con("numPr")?.firstOrNull(); val id = np?.con("numId")?.firstOrNull()?.tt("val").orEmpty(); val muc = np?.con("ilvl")?.firstOrNull()?.tt("val").orEmpty().ifBlank { "0" }
            val dau = when {
                id.isNotBlank() && id != "0" -> {
                    val (f, mau) = kieuSo[id]?.get(muc) ?: ("bullet" to "")
                    if (f == "bullet" || f == "none") "•" else {
                        val n = (dem["$id/$muc"] ?: 0) + 1; dem["$id/$muc"] = n
                        dem.keys.filter { it.startsWith("$id/") && it.substringAfter('/').toInt() > muc.toInt() }.forEach { dem.remove(it) }
                        val c = when (f) { "lowerLetter" -> ('a' + (n - 1) % 26).toString(); "upperLetter" -> ('A' + (n - 1) % 26).toString(); "upperRoman" -> laMa(n); "lowerRoman" -> laMa(n).lowercase(); else -> "$n" }
                        if (Regex("%\\d").findAll(mau).count() == 1) mau.replace(Regex("%\\d"), c) else "$c."
                    }
                }
                kieu.startsWith("list bullet") -> "•"
                kieu.startsWith("list number") -> { val n = (dem["s/$ma"] ?: 0) + 1; dem["s/$ma"] = n; "$n." }
                else -> ""
            }
            val chu = chuCua(p)
            if (chu.any { it.chu.isNotBlank() }) ra += Doan(chu, cap, dau, pr?.con("jc")?.firstOrNull()?.tt("val") == "center")
            p.moi("blip").forEach { b -> lk[b.tt("embed")]?.let { d -> z.getEntry("word/" + d.removePrefix("/word/"))?.takeIf { it.size in 1..12_000_000 }?.let { e -> ra += Anh(z.getInputStream(e).use { it.readBytes() }) } } }
        }
        fun di(e: Element) {
            for (c in e.con()) {
                if (ra.size >= TOI_DA) return
                when (c.localName) {
                    "p" -> doan(c)
                    "tbl" -> {
                        val hang = c.con("tr").map { r -> r.con("tc").flatMap { o ->
                            val rong = o.con("tcPr").firstOrNull()?.con("gridSpan")?.firstOrNull()?.tt("val")?.toIntOrNull()?.coerceIn(1, 60) ?: 1
                            listOf(o.moi("p").joinToString("\n") { p -> chuCua(p).joinToString("") { it.chu } }.trim()) + List(rong - 1) { "" }
                        } }
                        val pr = c.con("tblPr").firstOrNull(); val vien = pr?.con("tblBorders")?.firstOrNull()?.con().orEmpty()
                        if (hang.any { h -> h.any { it.isNotBlank() } }) ra += Bang(hang, vien.any { it.tt("val") !in setOf("none", "nil") } || (vien.isEmpty() && pr?.con("tblStyle")?.isNotEmpty() == true))
                    }
                    "sdt", "sdtContent" -> di(c)
                }
            }
        }
        di(than); return ra
    }

    private fun laMa(n: Int): String { var x = n; return buildString { for ((g, c) in listOf(50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")) while (x >= g) { append(c); x -= g } } }

    private fun excel(z: ZipFile): List<Khoi> {
        val chung = z.xml("xl/sharedStrings.xml")?.con("si").orEmpty().map { s -> s.moi("t").joinToString("") { it.textContent } }
        val st = z.xml("xl/styles.xml")
        val rieng = st?.con("numFmts")?.firstOrNull()?.con("numFmt").orEmpty().associate { it.tt("numFmtId") to it.tt("formatCode") }
        val dang = st?.con("cellXfs")?.firstOrNull()?.con("xf").orEmpty().map { x -> val i = x.tt("numFmtId"); rieng[i] ?: if (i.toIntOrNull() in 14..17 || i == "22") "d/m/y" else if (i == "9" || i == "10") "%" else if (i == "3" || i == "4") "#,##0" else "" }
        val lk = quanHe(z, "xl/_rels/workbook.xml.rels")
        val ra = ArrayList<Khoi>()
        for (s in z.xml("xl/workbook.xml")?.con("sheets")?.firstOrNull()?.con("sheet").orEmpty()) {
            if (s.tt("state").contains("hidden", true)) continue
            val dich = lk[(0 until s.attributes.length).map { s.attributes.item(it) }.firstOrNull { it.namespaceURI?.contains("relationships") == true }?.nodeValue] ?: continue
            val du = z.xml(if (dich.startsWith("/")) dich.drop(1) else "xl/$dich")?.con("sheetData")?.firstOrNull()?.con("row").orEmpty()
            // Tệp do máy tạo thường chỉ ghi công thức, chưa ghi kết quả: gom số trong trang để tự tính, không để ô trống.
            val so = HashMap<String, Double>(); val ct = HashMap<String, String>(); val chuO = HashSet<String>()
            for (r in du.take(5000)) for (c in r.con("c")) {
                val o = c.tt("r"); val v = c.con("v").firstOrNull()?.textContent.orEmpty(); val f = c.con("f").firstOrNull()?.textContent.orEmpty()
                if (v.isEmpty() && f.isNotBlank()) ct[o] = f else if (c.tt("t") in setOf("", "n")) v.toDoubleOrNull()?.let { so[o] = it } else if (v.isNotEmpty() || c.tt("t") == "inlineStr") chuO += o
            }
            val tinh = TinhO(so, ct, chuO)
            val hang = du.take(500).map { r ->
                val o = ArrayList<String>()
                for (c in r.con("c")) {
                    val cot = c.tt("r").takeWhile(Char::isLetter).fold(0) { a, k -> a * 26 + (k - 'A' + 1) } - 1
                    if (cot >= 60) break
                    while (o.size < cot) o += ""
                    val f = ct[c.tt("r")]
                    val v = if (f == null) c.con("v").firstOrNull()?.textContent.orEmpty() else tinh.o(c.tt("r"))?.toString() ?: "=$f"
                    o += when (c.tt("t")) { "s" -> chung.getOrNull(v.toIntOrNull() ?: -1).orEmpty(); "inlineStr" -> c.moi("t").joinToString("") { it.textContent }; "b" -> if (v == "1") "Đúng" else "Sai"; "str", "e" -> if (f != null) so(v, dang.getOrNull(c.tt("s").toIntOrNull() ?: 0).orEmpty()) else v; else -> so(v, dang.getOrNull(c.tt("s").toIntOrNull() ?: 0).orEmpty()) }
                }
                o.toList()
            }.dropLastWhile { h -> h.all { it.isBlank() } }
            ra += Doan(listOf(Chu(s.tt("name"))), 2)
            if (hang.any { it.isNotEmpty() }) ra += Bang(hang) else ra += Doan(listOf(Chu("Trang tính trống")))
            if (du.size > 500) ra += Doan(listOf(Chu("Còn ${du.size - 500} hàng nữa, chạm Sửa hoặc Mở bằng app khác để xem hết.", nghieng = true)))
        }
        return ra
    }

    internal fun so(v: String, dang: String): String {
        val d = v.toDoubleOrNull() ?: return v
        val sach = dang.lowercase().replace(Regex("\\[[^]]*]|\"[^\"]*\""), "")
        if ('y' in sach || ('d' in sach && 'm' in sach)) { val n = LocalDate.of(1899, 12, 30).plusDays(d.toLong()); return "%02d/%02d/%d".format(n.dayOfMonth, n.monthValue, n.year) }
        if ("h" in sach && d in 0.0..1.0) { val p = Math.round(d * 1440); return "%02d:%02d".format(p / 60, p % 60) }
        if ('%' in sach) return so((d * 100).toString(), "") + "%"
        val b = java.math.BigDecimal(d).round(java.math.MathContext(12)).stripTrailingZeros().toPlainString()
        if ("#,##0" !in sach) return b.replace('.', ',')
        val (nguyen, le) = b.removePrefix("-").let { it.substringBefore('.') to it.substringAfter('.', "") }
        return (if (d < 0) "-" else "") + nguyen.reversed().chunked(3).joinToString(".").reversed() + (if (le.isEmpty()) "" else ",$le")
    }

    private fun chieu(z: ZipFile): List<Khoi> {
        val ra = ArrayList<Khoi>()
        val trang = z.entries().asSequence().map { it.name }.filter { Regex("ppt/slides/slide\\d+\\.xml").matches(it) }.sortedBy { it.filter(Char::isDigit).toInt() }.toList()
        trang.forEachIndexed { i, p ->
            val goc = z.xml(p) ?: return@forEachIndexed
            ra += Doan(listOf(Chu("Trang ${i + 1}")), 3)
            goc.moi("sp").forEach { s ->
                val tua = s.moi("ph").firstOrNull()?.tt("type") in setOf("title", "ctrTitle")
                s.moi("p").forEach { d -> val c = d.con("r").map { r -> Chu(r.moi("t").joinToString("") { it.textContent }, bat(r.con("rPr").firstOrNull()?.takeIf { it.tt("b") == "1" })) }; if (c.any { it.chu.isNotBlank() }) ra += Doan(c, if (tua) 1 else 0) }
            }
            goc.moi("tbl").forEach { t -> ra += Bang(t.con("tr").map { r -> r.con("tc").map { o -> o.moi("p").joinToString("\n") { x -> x.moi("t").joinToString("") { it.textContent } } } }) }
            val lk = quanHe(z, "ppt/slides/_rels/" + p.substringAfterLast('/') + ".rels")
            goc.moi("blip").forEach { b -> lk[b.tt("embed")]?.let { d -> z.getEntry("ppt/" + d.removePrefix("../"))?.takeIf { it.size in 1..12_000_000 }?.let { e -> ra += Anh(z.getInputStream(e).use { it.readBytes() }) } } }
        }
        return ra
    }
}
