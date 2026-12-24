package com.drtamphuc.aiteam.os.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.drtamphuc.aiteam.os.ui.DinhKem
import com.drtamphuc.aiteam.os.ui.danhSachTep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import org.json.JSONArray
import java.io.File
import java.net.URLEncoder

/**
 * Tệp văn phòng và ảnh PAOS làm ra tự nằm sẵn trên máy: Word, Excel, PowerPoint, PDF vào Download/PAOS, ảnh vào album PAOS.
 * Mỗi tệp chỉ lưu một lần; làm lại ra nội dung khác thì lưu thêm bản mới, không đè. Xoá trên máy rồi thì không tải lại.
 */
object LuuVeMay {
    private const val PREFS = "luu_ve_may"
    private val VAN_PHONG = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "pdf")
    private val khoa = Mutex()
    private fun p(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun bat(c: Context) = p(c).getBoolean("bat", true)
    fun datBat(c: Context, v: Boolean) = p(c).edit().putBoolean("bat", v).apply()
    /** Máy từ Android 10 mới ghi được vào thư mục chung mà không xin quyền. */
    fun hoTro() = Build.VERSION.SDK_INT >= 29
    fun canLuu(duong: String) = DinhKem.laAnh(duong) || duong.substringAfterLast('.', "").lowercase() in VAN_PHONG
    fun daLuu(c: Context, duong: String) = p(c).contains("t:$duong")

    /** Lưu một tệp; trả về false khi tắt, máy cũ, đã có đúng bản này hoặc ghi lỗi. */
    @Synchronized fun luu(c: Context, duong: String, bytes: ByteArray): Boolean {
        if (!bat(c) || !hoTro() || !canLuu(duong) || bytes.isEmpty()) return false
        val dau = bytes.size.toString() + ":" + java.util.Arrays.hashCode(bytes)
        if (p(c).getString("t:$duong", null) == dau) return false
        val ten = duong.substringAfterLast('/').replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val anh = DinhKem.laAnh(ten)
        val kho: Uri = if (anh) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, ten); put(MediaStore.MediaColumns.MIME_TYPE, DinhKem.mime(ten))
            put(MediaStore.MediaColumns.RELATIVE_PATH, (if (anh) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS) + "/PAOS"); put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val r = c.contentResolver
        val u = runCatching { r.insert(kho, v) }.getOrNull() ?: return false
        return runCatching {
            r.openOutputStream(u)!!.use { it.write(bytes) }
            r.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            p(c).edit().putString("t:$duong", dau).apply()
            true
        }.getOrElse { runCatching { r.delete(u, null, null) }; false }
    }

    fun luu(c: Context, f: File) { runCatching { luu(c, "may/" + f.name, f.readBytes()) } }

    /** Tìm việc vừa xong có tệp rồi tải về. Mất mạng giữa chừng thì lần sau làm tiếp từ việc đó. */
    suspend fun quet(c: Context, viec: () -> JSONArray = { Api(c).getArray("/api/jobs?lite=1") },
                     tai: (String) -> ByteArray = { Api(c).getBytes("/api/tep-cuoc-tro-chuyen?path=" + URLEncoder.encode(it, "UTF-8")) }): Int {
        if (!bat(c) || !hoTro() || !khoa.tryLock()) return 0
        try {
            var moc = p(c).getLong("moc", 0L).takeIf { it > 0 } ?: (System.currentTimeMillis() - 3_600_000L).also { p(c).edit().putLong("moc", it).apply() }
            var so = 0
            val a = viec()
            (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("status") == "done" && it.optLong("finishedAt") > moc }.sortedBy { it.optLong("finishedAt") }.forEach { j ->
                DinhKem.gopTepHienThi(j.danhSachTep("files"), j.optString("report")).filter { it.startsWith("ketqua/") && canLuu(it) }.distinct().forEach { d ->
                    val b = try { tai(d) } catch (e: java.io.IOException) { if (Regex("mã 4\\d\\d").containsMatchIn(e.message.orEmpty())) null else throw e }
                    if (b != null && luu(c, d, b)) so++
                }
                moc = j.optLong("finishedAt"); p(c).edit().putLong("moc", moc).apply()
            }
            return so
        } finally { khoa.unlock() }
    }

    @JvmStatic fun quetNen(c: Context) {
        val app = c.applicationContext
        if (!bat(app) || !com.drtamphuc.aiteam.WidgetApiClient.canCall(app)) return
        CoroutineScope(Dispatchers.IO).launch { runCatching { quet(app) } }
    }
}
