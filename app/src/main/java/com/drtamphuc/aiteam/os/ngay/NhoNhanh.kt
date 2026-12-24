package com.drtamphuc.aiteam.os.ngay

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.OsApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Một chạm là nhớ: lưu ảnh xong vẫn ở nguyên app đang xem, PAOS đọc chữ ngay trên máy, nhặt việc có ngày giờ
 * rồi báo một thẻ nhỏ kèm nút Thêm. Không việc gì thì im lặng.
 */
object NhoNhanh {
    data class Viec(val ten: String, val han: String)

    /** Dòng chỉ có giờ hay "Hôm nay": đồng hồ máy và mốc giờ của khung chat, không phải hạn. */
    private val NHAN_GIO = Regex("""(?iu)(?:(?:hôm nay|hôm qua|today|yesterday)[\s,]*)?(?:\d{1,2}:\d{2}(?:\s*[ap]m)?)?""")
    private val DAU = Regex("""(?iu)^(?:(?:các bạn|các em|mọi người|cả lớp|anh chị|cả nhà|em|bạn)\s+)?(?:(?:nhớ|lưu ý|chú ý|nhắc|thông báo|vui lòng|cần|phải)\b[\s:,]*)+|^(?:các bạn|các em|mọi người|cả lớp|anh chị|cả nhà)\s+(?=\S)|^(?:sáng|trưa|chiều|tối|đêm|ngày|lúc|vào|hạn)\s+(?=\S)""")
    private val DUOI = Regex("""(?iu)[\s,;:(-]+(?:trước|vào|lúc|ngày|hạn|sáng|trưa|chiều|tối|chậm nhất|muộn nhất|từ|đến)$""")

    /** Chữ đọc từ ảnh hay xuống dòng giữa câu: nối lại, chỉ cắt ở dấu hết câu, dòng trống hoặc gạch đầu dòng. */
    internal fun cau(chu: String): List<String> = chu.lines().filterNot { NHAN_GIO.matches(it.trim()) }.joinToString("\n")
        // Tên nhóm, tên người gửi là dòng ngắn đứng riêng phía trên tin nhắn.
        .replace(Regex("""(?m)^([^\n]{1,20}[^\n.,;:!?])\n(?=\p{Lu})"""), "$1¶").replace(Regex("""[ \t]*\n[ \t]*\n+|\n(?=\s*[-•*+]\s)"""), "¶")
        .replace(Regex("""\s*\n\s*"""), " ").split(Regex("""¶|(?<=[!?;])\s+|(?<=\.)\s+(?=\p{Lu}|\d+[.)])""")).map { it.trim(' ', '-', '•', '*', '+') }.filter { it.length >= 6 }

    internal fun gonTen(s: String): String {
        var t = s.replace(Regex("""\s+"""), " ").trim(' ', '.', ',', ';', ':')
        repeat(4) { t = t.replace(DAU, "").replace(DUOI, "").trim(' ', '.', ',', ';', ':') }
        return t.replaceFirstChar { it.uppercase() }.let { if (it.length > 80) it.take(77).trimEnd() + "…" else it }
    }

    /** Việc có ngày, chưa qua, có dấu hiệu cần làm (nộp, họp, thi, đăng ký…). Quảng cáo và mã xác minh bị loại sẵn. */
    fun viec(chu: String, luc: LocalDateTime = LocalDateTime.now()): List<Viec> = cau(chu).mapNotNull { c ->
        // Phải ghi rõ ngày; chỉ có giờ thì dễ nhầm với đồng hồ ở mép ảnh.
        if (!CO_NGAY.containsMatchIn(c) || GoiYViec.diem(GoiYViec.Tin("", "", "", c, 0)) < 2) return@mapNotNull null
        val (con, han) = NoiNhanh.han(c, luc)
        val ten = gonTen(con)
        if (han.isEmpty() || ten.length < 4 || (if (han.length > 10) han <= luc.toString().replace('T', ' ').take(16) else han < luc.toLocalDate().toString())) null else Viec(ten, han)
    }.distinctBy { KhongGian.gon(it.ten) to it.han }.sortedBy { it.han }.take(5)

    private val CO_NGAY = Regex("""(?iu)\b\d{1,2}/\d{1,2}\b|\b(?:thứ|thu)\s+(?:hai|ba|tư|năm|sáu|bảy|[2-7])\b|\bchủ nhật\b|\b(?:ngày|sáng|trưa|chiều|tối) mai\b|\b(?:hôm|chiều|tối) nay\b""")

    /** "2026-12-25 17:00" → "17:00 thứ Sáu 25/12". */
    fun ngayDoc(han: String, nay: LocalDate = LocalDate.now()): String = runCatching {
        val d = LocalDate.parse(han.take(10))
        val thu = when (d) { nay -> "hôm nay"; nay.plusDays(1) -> "mai"
            else -> listOf("thứ Hai", "thứ Ba", "thứ Tư", "thứ Năm", "thứ Sáu", "thứ Bảy", "Chủ nhật")[d.dayOfWeek.value - 1] + " ${d.dayOfMonth}/${d.monthValue}" }
        (han.drop(11).let { if (it.isBlank()) "" else "$it " } + thu)
    }.getOrDefault(han)

    // ── Báo và thêm ──
    private const val MA = 4650
    private fun em(c: Context) = if (Edition.chuan(c)) "PAOS" else "Em"

    /** Báo việc nhặt được. Trả false khi máy đang chặn thông báo của PAOS. */
    internal fun bao(c: Context, id: String, ds: List<Viec>): Boolean {
        if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) return false
        val ma = MA + (id.hashCode() and 0x3f)
        val goi = Intent(c, NhoNhanhReceiver::class.java).setAction("them:$id").putExtra("ma", ma)
            .putExtra("viec", JSONArray(ds.map { JSONObject().put("ten", it.ten).put("han", it.han) }).toString())
        val nut = PendingIntent.getBroadcast(c, ma, goi, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        Nhac.bao(c, ma, if (ds.size == 1) ds[0].ten else "${em(c)} thấy ${ds.size} việc", ds.joinToString("\n") { if (ds.size == 1) ngayDoc(it.han) else ngayDoc(it.han) + ": " + it.ten }, "khong-gian",
            nutNhan = (if (ds.size == 1) "Thêm vào Việc" else "Thêm cả ${ds.size}") to nut)
        return true
    }

    /** Đọc chữ của một ảnh vừa lưu rồi báo. Gọi ở luồng nền. Trả số việc thấy. */
    fun docVaBao(c: Context, id: String): Int {
        HieuAnh.docHet(c, id)
        val ds = viec(KhongGian.lay(c, id)?.chinh.orEmpty())
        if (ds.isNotEmpty()) bao(c, id, ds)
        return ds.size
    }

    /** Nộp bài mà nhắc đúng giờ hết hạn thì đã muộn: nhắc trước. */
    internal fun nhacTruoc(ten: String): Long = if (Regex("\\b(nop|gui|han|dang ky|thanh toan|dong)\\b").containsMatchIn(KhongGian.gon(ten))) 120 else 30

    internal suspend fun them(c: Context, ds: List<Viec>): Int {
        val kho = (c.applicationContext as OsApp).repository
        return ds.count { v ->
            kho.addTaskFromMail(v.ten, v.han).also { moi -> if (moi) {
                Nhac.henViec(c, v.ten, v.han); Nhac.henViec(c, v.ten, v.han, truoc = nhacTruoc(v.ten))
                if (!Edition.chuan(c)) runCatching { com.drtamphuc.aiteam.os.data.SyncWorker.soon(c) }
            } }
        }
    }

    // ── Chụp màn hình là nhớ (người dùng tự bật, cần quyền Ảnh) ──
    private fun prefs(c: Context) = c.getSharedPreferences("paos_nho_nhanh", Context.MODE_PRIVATE)
    fun bat(c: Context) = prefs(c).getBoolean("bat", false) && KhongGian.coQuyenAnh(c)
    fun datBat(c: Context, b: Boolean) {
        prefs(c).edit().putBoolean("bat", b).putLong("cuoi", maCuoi(c)).apply()
        if (b) cho(c) else runCatching { WorkManager.getInstance(c.applicationContext).cancelUniqueWork("nho-anh") }
    }

    /** Hệ thống tự đánh thức PAOS khi có ảnh mới: không cần dịch vụ chạy nền, không tốn pin khi không chụp. */
    fun cho(c: Context, sauLuotNay: Boolean = false) {
        if (!bat(c)) return
        runCatching {
            WorkManager.getInstance(c.applicationContext).enqueueUniqueWork("nho-anh", if (sauLuotNay) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<NhoAnhWorker>().setConstraints(Constraints.Builder().addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
                    .setTriggerContentUpdateDelay(1, TimeUnit.SECONDS).setTriggerContentMaxDelay(4, TimeUnit.SECONDS).build()).build())
        }
    }

    private fun maCuoi(c: Context): Long = runCatching {
        c.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf("MAX(_id)"), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else 0 }
    }.getOrNull() ?: runCatching {
        c.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media._ID), null, null, "_id DESC")?.use { if (it.moveToFirst()) it.getLong(0) else 0 }
    }.getOrNull() ?: 0

    /** Mặc định giữ mọi ảnh chụp; người dùng có thể chọn chỉ giữ ảnh có việc. */
    fun giuHet(c: Context) = prefs(c).getBoolean("giu_het", true)
    fun datGiuHet(c: Context, b: Boolean) = prefs(c).edit().putBoolean("giu_het", b).apply()

    /** Chữ nước ngoài đủ dài thì mời dịch luôn. */
    internal fun nenDich(chu: String) = chu.count { it.isLetter() } >= 40 && com.drtamphuc.aiteam.os.ai.DichMay.doan(chu) != "vi"

    /** Chụp xong phải có lời đáp ngay, kể cả khi ảnh không có việc nào. */
    private fun baoDaNho(c: Context, id: String) {
        if (nenDich(KhongGian.lay(c, id)?.chu.orEmpty())) {
            val ma = MA + 0x40 + (id.hashCode() and 0x3f)
            Nhac.bao(c, ma, "${em(c)} nhớ rồi", "Ảnh có chữ nước ngoài. Muốn đọc tiếng Việt thì chạm Dịch.", "khong-gian",
                nut = "Dịch" to Intent(c, com.drtamphuc.aiteam.os.ui.DichManActivity::class.java).putExtra("muc", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(c.applicationContext, "${em(c)} nhớ rồi" + (KhongGian.lay(c, id)?.the?.tieu?.takeIf { it.isNotBlank() }?.let { ": " + ViecCat.cat(it, 48) } ?: ""), android.widget.Toast.LENGTH_SHORT).show() }
    }

    /** Ảnh chụp màn hình mới: đọc chữ, có việc thì báo kèm nút Thêm. Lùi một ngày để ảnh chụp sát nửa đêm không bị sót. */
    internal fun quetMoi(c: Context) {
        val cu = prefs(c).getLong("cuoi", 0)
        val moi = KhongGian.anhMoi(c, LocalDate.now().minusDays(1)).filter { (u, _) -> android.content.ContentUris.parseId(u) > cu }.sortedBy { (u, _) -> android.content.ContentUris.parseId(u) }.takeLast(5)
        for ((uri, ten) in moi) {
            prefs(c).edit().putLong("cuoi", android.content.ContentUris.parseId(uri)).apply()
            if (!KhongGian.laAnhChup(ten)) continue
            val id = KhongGian.chepAnh(c, uri, ten) ?: continue
            if (docVaBao(c, id) == 0) { if (giuHet(c)) baoDaNho(c, id) else { KhongGian.xoa(c, id); continue } }
            HieuAnh.tuDong(c, id)
        }
    }
}

class NhoAnhWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { NhoNhanh.quetMoi(applicationContext) }
        NhoNhanh.cho(applicationContext, sauLuotNay = true)
        return Result.success()
    }
}

/** Nút "Thêm" trên thông báo: thêm tại chỗ, không mở app. */
class NhoNhanhReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val a = runCatching { JSONArray(intent.getStringExtra("viec")) }.getOrNull() ?: return
        val ds = (0 until a.length()).map { a.getJSONObject(it).let { o -> NhoNhanh.Viec(o.getString("ten"), o.getString("han")) } }
        val ma = intent.getIntExtra("ma", 0)
        val xong = com.drtamphuc.aiteam.os.util.TraSom.hen(goAsync())
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val n = NhoNhanh.them(c, ds)
                Nhac.bao(c, ma, if (n == 0) "Việc này đã có sẵn" else if (n == 1) "Đã thêm: " + ds.first().ten else "Đã thêm $n việc", "Tới lúc PAOS nhắc. Chạm để xem.", "tasks", yen = true)
            } catch (_: Exception) {
                c.getSystemService(NotificationManager::class.java)?.cancel(ma)
                Nhac.bao(c, ma, "Chưa thêm được việc", "Chạm để mở và thêm lại.", "khong-gian")
            } finally { xong.run() }
        }
    }
}
