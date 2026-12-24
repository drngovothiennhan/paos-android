package com.drtamphuc.aiteam.os

import android.content.Context
import android.os.Build
import com.drtamphuc.aiteam.WidgetApiClient
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Gửi lỗi của app và góp ý của người dùng về máy chủ để sửa từ xa (xem ở trang quản trị /quan-tri).
 * Chỉ gửi chữ lỗi, số bản, tên máy; không gửi nội dung ghi chú hay dữ liệu cá nhân.
 */
object Report {
    private val pool = Executors.newSingleThreadExecutor()

    fun send(context: Context, where: String, error: Throwable) =
        // Rời màn giữa chừng không phải lỗi, không làm bẩn nhật ký.
        if (error is java.util.concurrent.CancellationException) Unit else send(context, where, error.javaClass.simpleName + ": " + (error.message ?: "") + " @ " +
            error.stackTrace.take(4).joinToString(" < ") { "${it.fileName}:${it.lineNumber}" } +
            (error.cause?.let { " | cause " + it.javaClass.simpleName + ": " + it.message } ?: ""))

    fun send(context: Context, where: String, message: String) {
        val app = context.applicationContext
        // Chỉ gửi khi máy đã ghép với máy chủ của chủ, hoặc người dùng tự bật "Gửi báo lỗi ẩn danh".
        if (!WidgetApiClient.canCall(app) && !com.drtamphuc.aiteam.os.congdong.CongDong.choPhepBaoLoi(app)) return
        pool.execute {
            runCatching { gui(app, JSONObject().put("cho", where).put("loi", message)) }
        }
    }

    /** Góp ý người dùng tự viết và tự bấm gửi (không phụ thuộc công tắc báo lỗi). Gọi từ luồng nền. */
    fun gopY(context: Context, noiDung: String, lienHe: String): Boolean = runCatching {
        gui(context.applicationContext, JSONObject().put("loai", "gop-y").put("cho", "gop-y").put("loi", noiDung).put("lienHe", lienHe))
    }.getOrDefault(false)

    private fun gui(app: Context, body: JSONObject): Boolean {
        // Máy đã ghép với máy chủ của chủ dùng đường riêng; máy của khách không có mã ghép nên dùng đường công khai.
        val ghep = WidgetApiClient.canCall(app) && body.optString("loai") != "gop-y"
        val c = URL(WidgetApiClient.getOrigin(app) + if (ghep) "/api/app/loi" else "/api/cong-dong/bao-loi").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 8_000
            c.readTimeout = 8_000
            c.doOutput = true
            if (ghep) WidgetApiClient.auth(app, c)
            c.setRequestProperty("X-AI-Team", "1")
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            body.put("ban", version(app)).put("may", "${Build.MODEL} A${Build.VERSION.SDK_INT}")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            return c.responseCode == 200
        } finally { c.disconnect() }
    }

    private fun version(context: Context) = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"

    /** Bắt lỗi văng app: lưu lại, lần mở sau gửi về máy chủ. */
    fun installCrashCatcher(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("report", Context.MODE_PRIVATE)
        prefs.getString("crash", null)?.let {
            send(app, "vang-app", it)
            prefs.edit().remove("crash").apply()
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val text = e.javaClass.name + ": " + e.message + " @ " + e.stackTrace.take(8).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" } +
                    (e.cause?.let { c -> " | cause " + c.javaClass.name + ": " + c.message + " @ " + c.stackTrace.take(4).joinToString(" < ") { "${it.className.substringAfterLast('.')}:${it.lineNumber}" } } ?: "")
                prefs.edit().putString("crash", text.take(1800)).commit()
            }
            // Đang làm launcher mà văng liên tục: tự trả máy về launcher gốc, không để kẹt.
            com.drtamphuc.aiteam.os.launcher.PaosLauncher.onCrash(app)
            previous?.uncaughtException(t, e)
        }
    }
}
