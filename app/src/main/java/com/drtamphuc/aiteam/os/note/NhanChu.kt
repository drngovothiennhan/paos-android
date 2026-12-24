package com.drtamphuc.aiteam.os.note

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Rect
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.ai.AiCuaToi
import com.drtamphuc.aiteam.os.ai.Providers
import com.drtamphuc.aiteam.os.data.Api
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/** Đọc nét viết tay, giải toán, giải thích vùng khoanh. Chỉ gửi đúng vùng người dùng chọn, và chỉ khi người dùng bấm. */
object NhanChu {
    enum class Viec(val ten: String, val lenh: String) {
        CHU("Thành chữ", "Đây là ảnh chữ viết tay, phần lớn là tiếng Việt. Chép lại đúng nguyên văn, đủ dấu, giữ xuống dòng. Chỉ trả về phần chữ, không giải thích, không thêm ký hiệu định dạng. Chữ nào không đọc được thì ghi [?]."),
        TOAN("Giải toán", "Ảnh là phép tính hoặc bài toán viết tay. Chép lại đề ở dòng đầu, rồi giải ngắn gọn từng bước, dòng cuối ghi đáp số. Viết bằng chữ thường, không dùng ký hiệu LaTeX. Không đọc rõ thì nói không đọc rõ."),
        GIAI_THICH("Giải thích", "Giải thích ngắn gọn 3 đến 5 dòng nội dung trong ảnh bằng tiếng Việt. Thuật ngữ y khoa ghi kèm tên tiếng Anh. Không chắc thì nói không chắc, không bịa số liệu, liều lượng.");
    }
    fun anhVung(t: Trang, vat: List<Vat>, k: Rect, nen: Bitmap?, anh: (String) -> Bitmap?, chiNet: Boolean): Bitmap {
        val r = k.inflate(24f); val ti = (1400f / maxOf(r.width, r.height)).coerceIn(0.5f, 3f)
        val b = Bitmap.createBitmap((r.width * ti).toInt().coerceAtLeast(8), (r.height * ti).toInt().coerceAtLeast(8), Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(TRANG_NEN); c.scale(ti, ti); c.translate(-r.left, -r.top)
        // Đọc chữ: nét đen trên nền trắng, bỏ dòng kẻ và màu nhạt cho dễ đọc.
        if (chiNet) VeTrang.trang(c, Trang("", vat.filter { it !is Net || !it.but.sang }.map { if (it is Net) it.thay(mau = 0xFF000000.toInt()) else it }), null, anh) else VeTrang.trang(c, t, nen, anh)
        return b
    }
    suspend fun hoi(c: Context, b: Bitmap, v: Viec): Pair<String, String>? = withContext(Dispatchers.IO) {
        val jpeg = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
        if (AiCuaToi.daNoi(c).isNotEmpty()) runCatching { AiCuaToi.hoi(c, AiCuaToi.Viec.ANH, v.lenh, "Đọc ảnh này.", anh = Providers.Anh("image/jpeg", jpeg)) }.getOrNull()?.takeIf { it.chu.isNotBlank() }?.let { return@withContext gon(it.chu) to AiCuaToi.tenNgan(it.nha) }
        if (!Edition.chuan(c)) runCatching { Api(c).post("/api/hieu-anh", JSONObject().put("lenh", v.lenh).put("anh", android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP))).optString("text") }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return@withContext gon(it) to "AI Team" }
        if (v == Viec.CHU) mayDoc(b)?.let { return@withContext it to "Máy đọc" }
        null
    }
    private fun gon(s: String) = s.trim().removePrefix("```text").removePrefix("```").removeSuffix("```").trim()
    /** Không có mạng: bộ đọc chữ in trên máy, chữ viết tay rõ mới đọc được. */
    private fun mayDoc(b: Bitmap): String? { val m = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS); return try { Tasks.await(m.process(InputImage.fromBitmap(b, 0)), 20, TimeUnit.SECONDS).text.trim().ifBlank { null } } catch (_: Exception) { null } finally { m.close() } }
}
