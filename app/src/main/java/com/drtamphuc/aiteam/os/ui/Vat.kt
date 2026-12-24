package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/** Tệp hình và âm thanh gắn vào trang: chép vào thư mục riêng của app để không phụ thuộc nơi sếp chọn. */
object Vat {
    fun thuMuc(c: Context) = File(c.filesDir, "vat").also { it.mkdirs() }
    fun tep(c: Context, ten: String) = File(thuMuc(c), ten)

    /** Chép hình vào máy, thu nhỏ còn tối đa 1600 điểm cho nhẹ. Trả về tên tệp, hoặc null nếu không đọc được. */
    fun chepAnh(c: Context, uri: Uri): String? = runCatching {
        val gioiHan = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, gioiHan) }
        var mau = 1; while (maxOf(gioiHan.outWidth, gioiHan.outHeight) / mau > 3200) mau *= 2
        val bmp = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = mau }) } ?: return null
        val ti = 1600f / maxOf(bmp.width, bmp.height)
        val ra = if (ti < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * ti).toInt().coerceAtLeast(1), (bmp.height * ti).toInt().coerceAtLeast(1), true) else bmp
        val ten = "anh-${System.currentTimeMillis()}.jpg"
        tep(c, ten).outputStream().use { ra.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        ten
    }.getOrNull()

    /** Chép đoạn âm thanh; trả về (tên tệp, nhãn hiển thị). */
    fun chepAm(c: Context, uri: Uri): Pair<String, String>? = runCatching {
        val nhan = c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?.substringBeforeLast('.').orEmpty().ifBlank { "Âm thanh" }
        val ten = "am-${System.currentTimeMillis()}.dat"
        c.contentResolver.openInputStream(uri)?.use { i -> tep(c, ten).outputStream().use { o -> i.copyTo(o) } } ?: return null
        ten to nhan.take(40)
    }.getOrNull()

    private var may: MediaPlayer? = null
    /** Phát (hoặc dừng nếu đang phát đúng tệp đó). Trả true nếu đang phát. */
    fun phat(c: Context, ten: String): Boolean {
        may?.let { runCatching { it.stop() }; runCatching { it.release() }; may = null; if (dangPhat == ten) { dangPhat = null; return false } }
        return runCatching {
            may = MediaPlayer().apply {
                setDataSource(tep(c, ten).absolutePath); prepare(); start()
                setOnCompletionListener { runCatching { it.release() }; may = null; dangPhat = null }
            }
            dangPhat = ten; true
        }.getOrDefault(false)
    }
    @Volatile var dangPhat: String? = null
        private set
}

/** Giấy trắng để ghi từ đầu, không cần PDF: A4 dọc, chấm lưới mờ cho dễ viết thẳng hàng. */
object GiayTrang {
    enum class Kieu(val nhan: String) { TRON("Trắng"), CHAM("Chấm"), KE("Kẻ") }

    const val KHO_RONG = 595; const val KHO_CAO = 842
    /** Giấy kẻ: dòng đầu cách đáy 60, mỗi dòng cách nhau 28 (đơn vị PDF). */
    const val BUOC_DONG = 28; private const val DONG_DAU = 60

    /**
     * Chạm vào chỗ có tung độ [yChuan] (0..1 từ đầu trang) thì hàng chữ nằm TRÊN dòng kẻ ngay bên dưới chỗ chạm.
     * Trả về tung độ đỉnh hàng chữ (0..1). Giấy không kẻ thì lấy chỗ chạm làm giữa hàng.
     */
    fun dinhHangChu(yChuan: Float, kieu: Kieu?): Float {
        val buoc = BUOC_DONG.toFloat() / KHO_CAO
        if (kieu != Kieu.KE) return (yChuan - buoc / 2).coerceIn(0f, 1f - buoc)
        val yTrangTrenXuong = yChuan * KHO_CAO // điểm chạm tính từ đỉnh trang, đơn vị PDF
        val dongDauTuDinh = KHO_CAO - DONG_DAU // 782: dòng kẻ thấp nhất, tính từ đỉnh trang
        val k = kotlin.math.floor((dongDauTuDinh - yTrangTrenXuong) / BUOC_DONG).toInt().coerceIn(0, (dongDauTuDinh - BUOC_DONG) / BUOC_DONG)
        val dong = dongDauTuDinh - k * BUOC_DONG
        return ((dong - BUOC_DONG).toFloat() / KHO_CAO).coerceIn(0f, 1f - buoc)
    }

    /**
     * Cỡ chữ và chiều cao dòng (theo pixel) chuẩn GoodNotes / Samsung Notes:
     * - Giấy kẻ: chữ 72% bước dòng, cao dòng đúng bằng bước dòng (chân chữ sát đường kẻ).
     * - Giấy trắng / chấm: chữ 68% bước dòng, giãn dòng chặt 1.32× (hết cách xa giữa các dòng).
     */
    fun thongSoChu(dongPx: Float, kieu: Kieu?): Pair<Float, Float> =
        if (kieu == Kieu.KE) (dongPx * 0.72f) to dongPx
        else {
            val co = dongPx * 0.68f
            co to (co * 1.32f)
        }

    /** Nội dung PDF thuần (không cần PdfDocument): mặt giấy vẽ một lần trong một khối dùng chung, mỗi trang chỉ gọi lại. */
    fun noiDungPdf(soTrang: Int, kieu: Kieu): ByteArray {
        val n = soTrang.coerceIn(1, 200)
        val mat = StringBuilder()
        when (kieu) {
            Kieu.CHAM -> { mat.append("0.70 0.74 0.72 rg\n"); var y = 40; while (y < KHO_CAO - 20) { var x = 30; while (x < KHO_RONG - 20) { mat.append("$x $y 1.4 1.4 re f\n"); x += 20 }; y += 20 } }
            Kieu.KE -> { mat.append("0.79 0.82 0.80 RG 0.6 w\n"); var y = 60; while (y < KHO_CAO - 30) { mat.append("36 $y m ${KHO_RONG - 36} $y l S\n"); y += 28 } }
            Kieu.TRON -> mat.append(" ")
        }
        val vat = mutableListOf<String>()
        // 1 Catalog, 2 Pages, 3 khối mặt giấy, 4.. các trang rồi nội dung từng trang.
        val kids = (0 until n).joinToString(" ") { "${4 + it} 0 R" }
        vat += "<< /Type /Catalog /Pages 2 0 R >>"
        vat += "<< /Type /Pages /Kids [$kids] /Count $n >>"
        vat += "<< /Type /XObject /Subtype /Form /BBox [0 0 $KHO_RONG $KHO_CAO] /Length ${mat.length} >>\nstream\n$mat\nendstream"
        for (i in 0 until n) vat += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $KHO_RONG $KHO_CAO] /Resources << /XObject << /Fm1 3 0 R >> >> /Contents ${4 + n + i} 0 R >>"
        for (i in 0 until n) { val c = "/Fm1 Do"; vat += "<< /Length ${c.length} >>\nstream\n$c\nendstream" }
        val out = java.io.ByteArrayOutputStream()
        fun ghi(t: String) = out.write(t.toByteArray(Charsets.ISO_8859_1))
        ghi("%PDF-1.4\n")
        val vi = IntArray(vat.size)
        vat.forEachIndexed { k, o -> vi[k] = out.size(); ghi("${k + 1} 0 obj\n$o\nendobj\n") }
        val xref = out.size()
        ghi("xref\n0 ${vat.size + 1}\n0000000000 65535 f \n")
        vi.forEach { ghi("%010d 00000 n \n".format(it)) }
        ghi("trailer\n<< /Size ${vat.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return out.toByteArray()
    }

    /** Tạo tệp PDF [soTrang] trang. */
    fun tao(dich: File, soTrang: Int, kieu: Kieu): Int {
        dich.writeBytes(noiDungPdf(soTrang, kieu))
        return soTrang.coerceIn(1, 200)
    }
}
