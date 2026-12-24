package com.drtamphuc.aiteam.os.lesson

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Đọc chữ trong PDF bài giảng ngay trên máy (kể cả slide chỉ là ảnh): vẽ từng trang rồi nhận dạng chữ.
 * Đọc một lần, lưu cạnh tệp PDF để tóm tắt, trợ giảng và ô tìm kiếm dùng lại.
 */
object DocPdf {
    private const val TOI_DA_TRANG = 300

    private fun tep(context: Context, pdfFile: String) = File(LessonStore.pdf(context, pdfFile).path + ".chu.txt")

    fun daDoc(context: Context, pdfFile: String?): String? = pdfFile?.let { tep(context, it) }?.takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() }

    /** Ghép chữ các trang, ghi số trang để AI dẫn được "(tr. N)"; trang trống thì bỏ. */
    fun ghep(trang: List<String>): String = trang.mapIndexedNotNull { i, t -> t.trim().takeIf { it.isNotEmpty() }?.let { "[Trang ${i + 1}]\n$it" } }.joinToString("\n\n")

    suspend fun doc(
        context: Context, pdfFile: String, tienDo: (Int, Int) -> Unit,
        nhanDang: suspend (File, (Int, Int) -> Unit) -> List<String> = { f, cb -> trenMay(f, cb) },
    ): String {
        daDoc(context, pdfFile)?.let { return it }
        val chu = ghep(nhanDang(LessonStore.pdf(context, pdfFile), tienDo))
        check(chu.isNotBlank()) { "Không đọc được chữ nào trong PDF này." }
        tep(context, pdfFile).writeText(chu)
        return chu
    }

    suspend fun trich(pdf: File) = ghep(trenMay(pdf, { _, _ -> }, 4000)).take(4000)

    private suspend fun trenMay(pdf: File, tienDo: (Int, Int) -> Unit, limit: Int = Int.MAX_VALUE): List<String> = withContext(Dispatchers.IO) {
        val may = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r ->
                    val so = minOf(r.pageCount, TOI_DA_TRANG)
                    val pages = mutableListOf<String>()
                    var total = 0
                    for (i in 0 until so) {
                        if (total >= limit) break
                        tienDo(i + 1, so)
                        val anh = r.openPage(i).use { p ->
                            val rong = 1600
                            val cao = (rong.toLong() * p.height / p.width).toInt().coerceIn(1, 3200)
                            Bitmap.createBitmap(rong, cao, Bitmap.Config.ARGB_8888).also {
                                it.eraseColor(android.graphics.Color.WHITE)
                                p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                        pages += suspendCancellableCoroutine<String> { c ->
                            may.process(InputImage.fromBitmap(anh, 0))
                                .addOnSuccessListener { if (c.isActive) c.resume(it.text) }
                                .addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
                        }.also { total += it.length; anh.recycle() }
                    }
                    pages
                }
            }
        } finally { may.close() }
    }
}
