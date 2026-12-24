package com.drtamphuc.aiteam.os.ui

import java.io.File
import java.util.zip.*
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.w3c.dom.Element
import org.w3c.dom.Document
import org.xml.sax.SAXException

internal data class OfficeLine(val key: String, val label: String, val text: String, val locked: Boolean)
internal data class LocalBook(val stamp: String, val lines: List<OfficeLine>)

internal object LocalOffice {
    private fun stamp(file: File) = file.lastModified().toString() + ":" + file.length()
    private fun Element.all(tag: String): List<Element> {
        val nodes = getElementsByTagNameNS("*",tag)
        return List(nodes.length) { nodes.item(it) as Element }
    }
    private fun ZipFile.doc(path: String): Document {
        val entry = getEntry(path) ?: error("Thiếu thành phần tài liệu")
        require(entry.size in 1..8_000_000) { "Trang quá lớn để sửa trên thiết bị" }
        val bytes = getInputStream(entry).use { it.readBytes() }
        require(!bytes.toString(Charsets.UTF_8).contains("<!DOCTYPE",true) && !bytes.contains(0.toByte())) { "XML không hỗ trợ" }
        val parser = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
        }.newDocumentBuilder()
        parser.setEntityResolver { _, _ -> throw SAXException("External reference") }
        return parser.parse(bytes.inputStream())
    }
    private fun setText(t: Element, value: String) {
        t.textContent = value
        t.setAttributeNS("http://www.w3.org/XML/1998/namespace","xml:space","preserve")
    }
    private fun scan(file: File, changes: Map<String,String>, out: ZipOutputStream?): LocalBook {
        val lines = mutableListOf<OfficeLine>()
        val written = mutableSetOf<String>()
        val ext = file.extension.lowercase()
        val before = stamp(file)
        ZipFile(file).use { z ->
            val entries = z.entries().asSequence().toList()
            require(entries.size <= 6000 && entries.sumOf { it.size } <= 120_000_000L) { "Tài liệu quá lớn" }
            val shared = if (ext == "xlsx" && z.getEntry("xl/sharedStrings.xml") != null)
                z.doc("xl/sharedStrings.xml").documentElement.all("si").map { it.all("t").joinToString("") { n -> n.textContent } }
                else emptyList()
            val paths = when (ext) {
                "docx" -> listOf("word/document.xml")
                "pptx" -> entries.map { it.name }.filter { it.matches(Regex("ppt/slides/slide[0-9]+\\.xml")) }
                    .sortedBy { it.substringAfterLast("slide").substringBefore(".").toInt() }
                "xlsx" -> entries.map { it.name }.filter { it.matches(Regex("xl/worksheets/sheet[0-9]+\\.xml")) }
                    .sortedBy { it.substringAfterLast("sheet").substringBefore(".").toInt() }
                else -> error("Chỉ hỗ trợ DOCX, XLSX và PPTX")
            }
            val names = if (ext == "xlsx") z.doc("xl/workbook.xml").documentElement.all("sheet").map { it.getAttribute("name") } else emptyList()
            for ((index,path) in paths.withIndex()) {
                val xml = z.doc(path)
                val sheet = ext == "xlsx"
                val blocks = xml.documentElement.all(if (sheet) "c" else "p")
                require(blocks.size + lines.size <= 20000) { "Tài liệu vượt 20.000 mục" }
                blocks.forEachIndexed { i, el ->
                    val key = "$path#$i"
                    val ts = el.all("t")
                    val formula = sheet && el.all("f").isNotEmpty()
                    val raw = if (sheet) el.all("v").firstOrNull()?.textContent.orEmpty() else ""
                    val type = el.getAttribute("t")
                    val text = when {
                        !sheet || type=="inlineStr" -> ts.joinToString("") { it.textContent }
                        type=="s" -> shared.getOrNull(raw.toIntOrNull() ?: -1).orEmpty()
                        formula -> "=" + el.all("f").first().textContent
                        else -> raw
                    }
                    val label = when(ext) {
                        "xlsx" -> (names.getOrNull(index) ?: "Trang "+(index+1)) + " · " + el.getAttribute("r")
                        "pptx" -> "Trang chiếu " + (index+1)
                        else -> ""
                    }
                    val locked = formula || (!sheet && (el.all("fldChar").isNotEmpty() || el.all("p").isNotEmpty()))
                    if (sheet || ts.isNotEmpty() || el.all("drawing").isEmpty()) lines.add(OfficeLine(key,label,text,locked))
                    val value = changes[key] ?: return@forEachIndexed
                    require(!locked && value.length <= 32767)
                    if (sheet) {
                        val numeric = type in listOf("","n") && value.toDoubleOrNull()?.isFinite()==true && !value.matches(Regex("0[0-9]+"))
                        for (tag in listOf("v","is")) el.all(tag).forEach { el.removeChild(it) }
                        fun node(tag:String) = xml.createElementNS(el.namespaceURI,tag)
                        if (numeric) {
                            el.setAttribute("t","n")
                            el.appendChild(node("v").apply { textContent = value })
                        } else {
                            el.setAttribute("t","inlineStr")
                            el.appendChild(node("is").apply { appendChild(node("t").also { setText(it,value) }) })
                        }
                    } else if (ts.isEmpty()) {
                        val prefix = if (ext=="docx") "w" else "a"
                        val r = xml.createElementNS(el.namespaceURI,"$prefix:r")
                        r.appendChild(xml.createElementNS(el.namespaceURI,"$prefix:t").also { setText(it,value) })
                        el.insertBefore(r, el.all("endParaRPr").firstOrNull())
                    } else {
                        var at = 0
                        ts.forEachIndexed { k,t ->
                            var end = if (k==ts.lastIndex) value.length else minOf(value.length,at+t.textContent.length)
                            if (end in 1 until value.length && value[end-1].isHighSurrogate()) end--
                            setText(t,value.substring(at,end))
                            at=end
                        }
                    }
                    written.add(key)
                }
                if (out != null && changes.keys.any { it.startsWith("$path#") }) {
                    out.putNextEntry(ZipEntry(path))
                    TransformerFactory.newInstance().newTransformer().transform(DOMSource(xml),StreamResult(out))
                    out.closeEntry()
                }
            }
            require(written == changes.keys) { "Không còn tìm thấy đoạn cần sửa" }
            if (out != null) for (e in entries) {
                if (changes.keys.any { it.startsWith(e.name+"#") }) continue
                out.putNextEntry(ZipEntry(e.name))
                z.getInputStream(e).use { it.copyTo(out) }
                out.closeEntry()
            }
        }
        check(stamp(file)==before) { "Tệp vừa thay đổi, hãy mở lại" }
        return LocalBook(before,lines)
    }

    fun open(file: File) = scan(file,emptyMap(),null)
    @Synchronized fun save(file:File, stampBefore:String, changes:Map<String,String>):LocalBook {
        check(stamp(file)==stampBefore) { "Tệp đã thay đổi, chưa ghi đè" }
        val tmp=File.createTempFile(".paos-", "."+file.extension,file.parentFile)
        try {
            ZipOutputStream(tmp.outputStream().buffered()).use { scan(file,changes,it) }
            val result=open(tmp)
            val actual=result.lines.associate { it.key to it.text }
            check(changes.all { actual[it.key]==it.value }) { "Kiểm tra bản lưu thất bại" }
            check(stamp(file)==stampBefore)
            if (File.separatorChar == '\\') {
                java.nio.file.Files.move(tmp.toPath(),file.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            } else check(tmp.renameTo(file)) { "Không thay thế được tệp, bản cũ được giữ nguyên" }
            return result.copy(stamp=stamp(file))
        } finally { tmp.delete() }
    }
    fun copy(source: File, dir: File): File =
        importCopy(dir, source.name, source.length()) { source.inputStream() }

    /** Nguồn có thể là luồng Drive rất chậm. Chỉ khóa khi chọn tên và đưa bản đã kiểm vào danh sách. */
    fun importCopy(dir: File, name: String, expected: Long?, stream: () -> java.io.InputStream): File =
        createCopy(dir, name) { temp ->
            val size = stream().use { input -> temp.outputStream().use { input.copyTo(it) } }
            check((expected == null || expected < 0 || size == expected) && temp.length() == size) {
                "Chưa nhận đủ tệp. Hãy kiểm tra kết nối rồi chọn lại."
            }
            check(size > 0 || !suaDuocTrongPaos(name)) { "Tệp Office đang trống. Hãy chọn lại." }
        }

    fun createCopy(dir: File, name: String, write: (File) -> Unit): File {
        require(name.isNotBlank() && name !in listOf(".", "..") && !name.startsWith(".paos-", true)
            && name.none { it == '/' || it == '\\' || it.isISOControl() }) { "Tên tệp không hợp lệ" }
        val temp = File.createTempFile(".paos-", ".tmp", dir)
        try {
            write(temp)
            return synchronized(this) {
                val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
                var target = File(dir, name)
                var n = 1
                while (target.exists()) {
                    target = File(dir, name.take(dot) + " (" + n++ + ")" + name.drop(dot))
                }
                check(temp.renameTo(target)) { "Không lưu được bản riêng trên thiết bị" }
                target
            }
        } finally { temp.delete() }
    }
}
