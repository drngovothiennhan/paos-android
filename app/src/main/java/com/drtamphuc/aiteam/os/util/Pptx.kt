package com.drtamphuc.aiteam.os.util

import com.drtamphuc.aiteam.os.util.Docx.esc
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Ghi bài trình chiếu 16:9 từ Markdown ngay trên máy: "# " là trang bìa, mỗi "## " là một trang, gạch đầu dòng là ý. */
object Pptx {
    class Trang(val tua: String, val y: List<Pair<Int, String>>, val bia: Boolean = false)

    private fun sach(s: String) = s.replace("**", "").replace("__", "").replace("`", "").replace(Regex("\\[([^\\]]*)]\\([^)]*\\)"), "$1").trim()

    /** Tách trang; trang quá nhiều ý thì chia tiếp để chữ không tràn khung. */
    fun trang(md: String): List<Trang> {
        val ra = mutableListOf<Trang>()
        var tua = ""; var bia = false; var y = mutableListOf<Pair<Int, String>>()
        fun chot() {
            if (tua.isBlank() && y.isEmpty()) return
            if (bia) ra += Trang(tua, y.take(3), true)
            else {
                // Tính theo số dòng thật (khoảng 62 chữ một dòng), không chỉ theo số ý.
                var goi = mutableListOf<Pair<Int, String>>(); var dong = 0; var lan = 0
                fun day() { if (goi.isNotEmpty() || lan == 0) ra += Trang(if (lan == 0) tua else "$tua (tiếp)", goi); lan++; goi = mutableListOf(); dong = 0 }
                y.forEach { val d = (it.second.length + 61) / 62; if (goi.isNotEmpty() && dong + d > 9) day(); goi += it; dong += d }
                if (goi.isNotEmpty() || lan == 0) day()
            }
            tua = ""; bia = false; y = mutableListOf()
        }
        md.lines().forEach { dong ->
            val t = dong.trim()
            when {
                t.isEmpty() || t.matches(Regex("[-*_]{3,}")) || t.startsWith("```") || t.matches(Regex("\\|?[\\s:|-]+\\|?")) -> Unit
                t.startsWith("# ") -> { chot(); tua = sach(t.drop(2)); bia = ra.isEmpty() }
                t.startsWith("### ") -> y += 0 to sach(t.drop(4))
                t.startsWith("## ") -> { chot(); tua = sach(t.drop(3)) }
                t.startsWith("|") -> y += 0 to t.trim('|').split('|').joinToString(" · ") { sach(it) }
                else -> { val thut = dong.takeWhile { it == ' ' || it == '\t' }.length; y += (if (thut >= 2) 1 else 0) to sach(t.replace(Regex("^([-*+•]|\\d+[.)])\\s+"), "")) }
            }
        }
        chot()
        return ra.ifEmpty { listOf(Trang("Bài trình chiếu", emptyList(), true)) }
    }

    private const val NS = """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main""""
    private const val DAU = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val GOC = """<p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>"""

    private fun khung(x: Int, y: Int, w: Int, h: Int) = """<a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$w" cy="$h"/></a:xfrm>"""
    private fun mau(m: String) = """<a:solidFill><a:schemeClr val="$m"/></a:solidFill>"""
    private fun vet(id: Int, x: Int, y: Int, w: Int, h: Int, m: String) =
        """<p:sp><p:nvSpPr><p:cNvPr id="$id" name="Vệt màu $id"/><p:cNvSpPr/><p:nvPr userDrawn="1"/></p:nvSpPr><p:spPr>${khung(x, y, w, h)}<a:prstGeom prst="rect"><a:avLst/></a:prstGeom>${mau(m)}<a:ln><a:noFill/></a:ln></p:spPr><p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:endParaRPr lang="vi-VN"/></a:p></p:txBody></p:sp>"""
    private fun o(id: Int, ten: String, ph: String, hinh: String, neo: String, doan: String) =
        """<p:sp><p:nvSpPr><p:cNvPr id="$id" name="$ten"/><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr><p:ph $ph/></p:nvPr></p:nvSpPr><p:spPr>$hinh</p:spPr><p:txBody><a:bodyPr anchor="$neo"><a:normAutofit/></a:bodyPr><a:lstStyle/>$doan</p:txBody></p:sp>"""

    private fun slide(t: Trang): String {
        val hinh: String
        if (t.bia) {
            hinh = vet(4, 0, 0, 12192000, 6858000, "tx2") + vet(5, 914400, 4000500, 1371600, 63500, "accent1") +
                o(2, "Tiêu đề", """type="title"""", khung(914400, 1600200, 10363200, 2286000), "b",
                    """<a:p><a:r><a:rPr lang="vi-VN" sz="${if (t.tua.length > 70) 3200 else 4000}" b="1">${mau("bg1")}</a:rPr><a:t>${esc(t.tua)}</a:t></a:r></a:p>""") +
                if (t.y.isEmpty()) "" else o(3, "Phụ đề", """type="body" idx="1"""", khung(914400, 4229100, 10363200, 1371600), "t",
                    t.y.joinToString("") { """<a:p><a:pPr marL="0" indent="0"><a:buNone/></a:pPr><a:r><a:rPr lang="vi-VN" sz="2000">${mau("bg2")}</a:rPr><a:t>${esc(it.second)}</a:t></a:r></a:p>""" })
        } else {
            val co = when { t.y.sumOf { (it.second.length + 61) / 62 } <= 5 -> 2400; else -> 2000 }
            hinh = vet(4, 0, 0, 152400, 6858000, "accent1") +
                o(2, "Tiêu đề", """type="title"""", khung(609600, 381000, 10972800, 990600), "ctr",
                    """<a:p><a:r><a:rPr lang="vi-VN" sz="${if (t.tua.length > 60) 2600 else 3200}" b="1">${mau("tx2")}</a:rPr><a:t>${esc(t.tua)}</a:t></a:r></a:p>""") +
                if (t.y.isEmpty()) "" else o(3, "Nội dung", """type="body" idx="1"""", khung(609600, 1524000, 10972800, 4876800), "t",
                    t.y.joinToString("") { (cap, chu) ->
                        """<a:p><a:pPr marL="${342900 + cap * 457200}" indent="-342900"><a:spcBef><a:spcPts val="900"/></a:spcBef><a:buClr><a:schemeClr val="accent1"/></a:buClr><a:buFont typeface="Arial"/><a:buChar char="${if (cap == 0) "•" else "–"}"/></a:pPr><a:r><a:rPr lang="vi-VN" sz="${co - cap * 200}">${mau("tx1")}</a:rPr><a:t>${esc(chu)}</a:t></a:r></a:p>"""
                    })
        }
        return """$DAU<p:sld $NS><p:cSld><p:spTree>$GOC$hinh</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>"""
    }

    private val CHU_DE = run {
        val m = listOf("dk1" to "1B2430", "lt1" to "FFFFFF", "dk2" to "123B5D", "lt2" to "DCE8F2", "accent1" to "1F8A8A", "accent2" to "E08E45", "accent3" to "5B7DB1", "accent4" to "7A9E5F", "accent5" to "B45C6A", "accent6" to "8A73A8", "hlink" to "1F6FB2", "folHlink" to "6B5B95")
            .joinToString("") { (t, c) -> """<a:$t><a:srgbClr val="$c"/></a:$t>""" }
        val f = """<a:latin typeface="Arial"/><a:ea typeface=""/><a:cs typeface=""/>"""
        val to = """<a:solidFill><a:schemeClr val="phClr"/></a:solidFill>"""; val vien = """<a:ln w="9525">$to</a:ln>"""; val hu = "<a:effectStyle><a:effectLst/></a:effectStyle>"
        """$DAU<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="PAOS"><a:themeElements><a:clrScheme name="PAOS">$m</a:clrScheme><a:fontScheme name="PAOS"><a:majorFont>$f</a:majorFont><a:minorFont>$f</a:minorFont></a:fontScheme><a:fmtScheme name="PAOS"><a:fillStyleLst>${to.repeat(3)}</a:fillStyleLst><a:lnStyleLst>${vien.repeat(3)}</a:lnStyleLst><a:effectStyleLst>${hu.repeat(3)}</a:effectStyleLst><a:bgFillStyleLst>${to.repeat(3)}</a:bgFillStyleLst></a:fmtScheme></a:themeElements></a:theme>"""
    }

    fun ghi(md: String, out: File): File {
        val ds = trang(md); out.parentFile?.mkdirs()
        val chinh = o(2, "Tiêu đề", """type="title"""", khung(609600, 381000, 10972800, 990600), "ctr", """<a:p><a:r><a:rPr lang="vi-VN"/><a:t>Tiêu đề</a:t></a:r></a:p>""") +
            o(3, "Nội dung", """type="body" idx="1"""", khung(609600, 1524000, 10972800, 4876800), "t", """<a:p><a:r><a:rPr lang="vi-VN"/><a:t>Nội dung</a:t></a:r></a:p>""")
        ZipOutputStream(out.outputStream()).use { z ->
            fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            fun rel(vararg r: Pair<String, String>) = """$DAU<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" + r.withIndex().joinToString("") { (i, x) -> """<Relationship Id="rId${i + 1}" Type="$REL/${x.first}" Target="${x.second}"/>""" } + "</Relationships>"
            val P = "application/vnd.openxmlformats-officedocument.presentationml"
            put("[Content_Types].xml", """$DAU<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/ppt/presentation.xml" ContentType="$P.presentation.main+xml"/><Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="$P.slideMaster+xml"/><Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="$P.slideLayout+xml"/><Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>""" +
                ds.indices.joinToString("") { """<Override PartName="/ppt/slides/slide${it + 1}.xml" ContentType="$P.slide+xml"/>""" } + "</Types>")
            put("_rels/.rels", rel("officeDocument" to "ppt/presentation.xml"))
            put("ppt/presentation.xml", """$DAU<p:presentation $NS><p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst><p:sldIdLst>""" +
                ds.indices.joinToString("") { """<p:sldId id="${256 + it}" r:id="rId${it + 3}"/>""" } + """</p:sldIdLst><p:sldSz cx="12192000" cy="6858000"/><p:notesSz cx="6858000" cy="9144000"/></p:presentation>""")
            put("ppt/_rels/presentation.xml.rels", rel("slideMaster" to "slideMasters/slideMaster1.xml", "theme" to "theme/theme1.xml", *ds.indices.map { "slide" to "slides/slide${it + 1}.xml" }.toTypedArray()))
            put("ppt/theme/theme1.xml", CHU_DE)
            put("ppt/slideMasters/slideMaster1.xml", """$DAU<p:sldMaster $NS><p:cSld><p:bg><p:bgPr>${mau("bg1")}<a:effectLst/></p:bgPr></p:bg><p:spTree>$GOC$chinh</p:spTree></p:cSld><p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/><p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst></p:sldMaster>""")
            put("ppt/slideMasters/_rels/slideMaster1.xml.rels", rel("slideLayout" to "../slideLayouts/slideLayout1.xml", "theme" to "../theme/theme1.xml"))
            put("ppt/slideLayouts/slideLayout1.xml", """$DAU<p:sldLayout $NS type="obj"><p:cSld name="Tiêu đề và nội dung"><p:spTree>$GOC$chinh</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>""")
            put("ppt/slideLayouts/_rels/slideLayout1.xml.rels", rel("slideMaster" to "../slideMasters/slideMaster1.xml"))
            ds.forEachIndexed { i, t ->
                put("ppt/slides/slide${i + 1}.xml", slide(t))
                put("ppt/slides/_rels/slide${i + 1}.xml.rels", rel("slideLayout" to "../slideLayouts/slideLayout1.xml"))
            }
        }
        return out
    }
}
