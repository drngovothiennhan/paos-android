package com.drtamphuc.aiteam.os.ai

import android.content.Context
import android.net.Uri
import com.drtamphuc.aiteam.os.lesson.DocPdf
import com.drtamphuc.aiteam.os.ui.DinhKem
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.io.*
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

object DocTepCucBo {
    internal fun docVanBan(bytes: ByteArray) = bytes.inputStream().reader(Charsets.UTF_8).use { it.readTextBounded() }
    internal fun docx(bytes: ByteArray) = docx(bytes.inputStream())
    private fun docx(input: InputStream): String = ZipInputStream(input).use { zip ->
        val buf = ByteArray(8192)
        var remaining = 24 * 1024 * 1024
        while (true) {
            val entry = zip.nextEntry ?: error("DOCX thiếu nội dung")
            val xml = if (entry.name == "word/document.xml") ByteArrayOutputStream() else null
            while (true) {
                val n = zip.read(buf)
                if (n < 0) break
                remaining -= n
                require(remaining >= 0) { "DOCX quá lớn" }
                xml?.write(buf, 0, n)
            }
            if (xml != null) {
                val out = StringBuilder()
                val data = xml.toByteArray().toString(Charsets.UTF_8)
                require("<!DOCTYPE" !in data && "<!ENTITY" !in data)
                SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
                    .parse(org.xml.sax.InputSource(data.reader()), object : DefaultHandler() {
                        var text = false
                        override fun startElement(u:String,l:String,q:String,a:Attributes) { text = l == "t" }
                        override fun characters(c:CharArray,i:Int,n:Int) {
                            if (text && out.length < 4000) out.append(c,i,minOf(n,4000-out.length))
                        }
                        override fun endElement(u:String,l:String,q:String) {
                            text = false
                            if (l == "p" && out.length < 4000) out.append('\n')
                        }
                    })
                return@use out.toString()
            }
        }
        error("DOCX lỗi")
    }

    suspend fun doc(c:Context, uri:Uri): DinhKem.Tep = withContext(Dispatchers.IO) {
        val r = c.contentResolver
        val name = r.query(uri,arrayOf("_display_name"),null,null,null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()
        val content = requireNotNull(r.openInputStream(uri)).use { stream ->
            when (name.substringAfterLast('.').lowercase()) {
                "txt","md" -> stream.bufferedReader().use { it.readTextBounded() }
                "docx" -> docx(stream)
                "pdf" -> {
                    val tmp = File.createTempFile("doc-", ".pdf", c.cacheDir)
                    try {
                        tmp.outputStream().use { out ->
                            val b = ByteArray(8192)
                            var size = 0
                            while (true) {
                                val n = stream.read(b)
                                if (n < 0) break
                                size += n
                                require(size <= DinhKem.GIOI_HAN_BYTE) { "PDF quá lớn" }
                                out.write(b,0,n)
                            }
                        }
                        DocPdf.trich(tmp)
                    } finally { tmp.delete() }
                }
                "jpg","jpeg","png","webp" -> {
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeStream(stream,null,opts)
                    opts.inSampleSize = DinhKem.tinhSampleSize(opts.outWidth,opts.outHeight,1800)
                    opts.inJustDecodeBounds = false
                    val bitmap = requireNotNull(r.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it,null,opts) })
                    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    try {
                        com.google.android.gms.tasks.Tasks.await(reader.process(InputImage.fromBitmap(bitmap,0))).text
                    } finally { reader.close(); bitmap.recycle() }
                }
                else -> error("Chọn ảnh JPG, PNG, WebP, PDF, DOCX, TXT hoặc MD")
            }
        }
        require(content.isNotBlank()) { "Không đọc được chữ trong $name" }
        DinhKem.Tep(name,uri.toString(),chu=content.take(4000))
    }
    private fun Reader.readTextBounded(): String {
        val buf = CharArray(4000)
        var size = 0
        while (size < buf.size) {
            val n = read(buf,size,buf.size-size)
            if (n < 0) break
            size += n
        }
        return String(buf,0,size)
    }
}
