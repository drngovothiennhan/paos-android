package com.drtamphuc.aiteam.os.ai

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Kênh cập nhật AI local, độc lập với bản app: máy chủ ghi danh mục ở /api/mo-hinh/danh-muc
 * (id, kích thước, SHA-256, ghi chú). App hỏi mỗi giờ (SyncWorker) và mỗi lần mở; gói đã cài có bản mới
 * thì báo bằng thông báo của Android, mở app trên Wi-Fi sẽ tự tải và thay an toàn (ModelDownloads).
 * Danh mục cuối cùng được nhớ lại để kích thước/mã băm đúng cả khi app chưa kịp phát hành lại.
 */
object ModelUpdates {
    private const val CHANNEL = "ai_local_update"

    private fun prefs(c: Context) = c.getSharedPreferences("ai_catalog", Context.MODE_PRIVATE)

    /** Nạp danh mục đã nhớ vào ModelPack (gọi khi mở app, trước khi ai đọc kích thước/mã băm). */
    fun load(context: Context) {
        val p = prefs(context)
        ModelPack.entries.forEach { pk ->
            pk.catBytes = p.getLong("bytes_${pk.id}", 0)
            pk.catSha = p.getString("sha_${pk.id}", "").orEmpty()
            pk.catNote = p.getString("note_${pk.id}", "").orEmpty()
            pk.catVer = p.getInt("ver_${pk.id}", 0)
        }
    }

    /** Hỏi máy chủ, nhớ danh mục, báo nếu gói đã cài có bản mới. Lỗi mạng thì bỏ qua (thử lại lần sau). */
    suspend fun check(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val cat = runCatching { Api(app).getObject("/api/cong-dong/mo-hinh") }.getOrNull() ?: return@withContext
        val arr = cat.optJSONArray("mo") ?: return@withContext
        val e = prefs(app).edit()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            val pk = ModelPack.entries.firstOrNull { it.id == m.optString("id") } ?: continue
            val sha = m.optString("sha256"); val bytes = m.optLong("kichThuoc")
            if (sha.length != 64 || bytes <= 0) continue // danh mục hỏng thì giữ giá trị cũ
            e.putLong("bytes_${pk.id}", bytes).putString("sha_${pk.id}", sha).putString("note_${pk.id}", m.optString("ghiChu")).putInt("ver_${pk.id}", m.optInt("phienNao", 0))
        }
        e.apply()
        load(app)
        ModelPack.entries.filter { ModelPack.updateAvailable(app, it) }.forEach { notifyUpdate(app, it) }
    }

    private fun notifyUpdate(app: Context, pk: ModelPack) {
        if (pk == ModelPack.PAOS) return
        val p = prefs(app)
        if (p.getString("told_${pk.id}", "") == pk.catSha) return // mỗi bản chỉ báo 1 lần
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= 26) {
            app.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Cập nhật AI local", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            app, 2, Intent(app, OsActivity::class.java).setData(Uri.parse("aiteam://os/ai-local")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        NotificationManagerCompat.from(app).notify(
            4400 + pk.ordinal,
            NotificationCompat.Builder(app, CHANNEL).setSmallIcon(R.drawable.lu_download)
                .setContentTitle("Có bản AI local mới: ${pk.label}" + if (pk.catVer > 0) " v${pk.catVer}" else "")
                .setContentText("PAOS tự tải khi có Wi-Fi và thay an toàn, bạn không cần bấm gì.")
                .setStyle(NotificationCompat.BigTextStyle().bigText(pk.catNote.take(300).ifBlank { "Bản AI local đã được huấn luyện thêm." }))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
        p.edit().putString("told_${pk.id}", pk.catSha).apply()
    }

    private fun kenh(app: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (Build.VERSION.SDK_INT >= 26) app.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Cập nhật AI local", NotificationManager.IMPORTANCE_DEFAULT))
        return true
    }

    private fun bao(app: Context, id: Int, tieu: String, noi: String) {
        if (!kenh(app)) return
        val open = PendingIntent.getActivity(
            app, 2, Intent(app, OsActivity::class.java).setData(Uri.parse("aiteam://os/ai-local")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        NotificationManagerCompat.from(app).notify(id, NotificationCompat.Builder(app, CHANNEL).setSmallIcon(R.drawable.lu_download)
            .setContentTitle(tieu).setContentText(noi).setStyle(NotificationCompat.BigTextStyle().bigText(noi))
            .setContentIntent(open).setAutoCancel(true).build())
    }

    /** Gói chờ cài lần đầu mà đang dùng dữ liệu di động: báo một lần là sẽ tự tải khi có Wi-Fi. */
    fun baoChoWifi(app: Context, pk: ModelPack) {
        if (pk == ModelPack.PAOS) return
        val p = prefs(app)
        if (p.getBoolean("cho_wifi_${pk.id}", false)) return
        bao(app, 4400 + pk.ordinal, "Sắp cài ${pk.label}", "Bộ não AI chạy trên máy (${ModelDownloads.mb(pk.modelBytes)}) sẽ tự tải khi điện thoại có Wi-Fi. Bạn không cần bấm gì.")
        p.edit().putBoolean("cho_wifi_${pk.id}", true).apply()
    }

    /** Tải và cài xong (chạy nền hay mở app đều báo). */
    fun baoXong(app: Context, pk: ModelPack, laCapNhat: Boolean) {
        if (pk == ModelPack.PAOS) return // một phần của app: không báo
        val ban = ModelPack.tenBan(app, pk)
        bao(app, 4400 + pk.ordinal, if (laCapNhat) "Đã cập nhật $ban" else "Đã cài $ban",
            if (laCapNhat) "Bản mới đã thay xong, dùng ngay." else loiDaCai(pk))
    }

    /** Mỗi gói một câu riêng, để hai gói cài cùng lúc không trông như báo trùng. */
    fun loiDaCai(pk: ModelPack): String = when (pk) {
        ModelPack.PAOS -> "Bộ chọn việc: PAOS tự chọn đúng trợ lý cho từng lệnh, không cần mạng."
        ModelPack.BRAIN -> "Mất mạng thì PAOS vẫn trả lời ngắn và làm việc trên máy."
        else -> "Mất mạng thì PAOS vẫn giải thích, soạn văn bản và đọc chữ trong ảnh."
    }
}
