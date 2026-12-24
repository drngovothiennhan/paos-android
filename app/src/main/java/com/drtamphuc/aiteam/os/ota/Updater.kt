package com.drtamphuc.aiteam.os.ota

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
import androidx.core.content.FileProvider
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.Fetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Cập nhật qua mạng (OTA) dùng chung kênh phát hành với bản web/EXE:
 * máy chủ AI Team báo bản mới ở /api/app/version (apkCode, apkVersion, changelog),
 * tệp ở /downloads/PAOS-pro.apk (bản công khai: PAOS.apk). Gói AI trên máy đi theo cùng kênh /downloads/mo-hinh/.
 */
object Updater {
    data class Release(val code: Long, val version: String, val notes: String, val size: Long, val url: String, val sha256: String = "")

    sealed interface State {
        data object Idle : State
        data class Available(val release: Release) : State
        data class Downloading(val release: Release, val percent: Int) : State
        data class Installing(val release: Release) : State
        data class Failed(val release: Release, val reason: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    fun installedCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    }

    fun installedVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    /** Hỏi máy chủ; có bản mới hơn bản đang cài thì trả về. Lỗi mạng thì null (thử lại sau). */
    suspend fun check(context: Context): Release? = withContext(Dispatchers.IO) {
        runCatching {
            if (context.resources.getBoolean(com.drtamphuc.aiteam.R.bool.paos_play)) return@withContext null
            if (com.drtamphuc.aiteam.os.Edition.congKhai(context)) {
                val b = com.drtamphuc.aiteam.os.congdong.CongDong.banMoi(context.applicationContext) ?: return@withContext null
                Release(b.optLong("code"), b.optString("version"), b.optString("notes"), b.optLong("size"), "/downloads/PAOS.apk", b.optString("sha256"))
            } else banPro(context) ?: return@withContext null
        }.getOrNull()?.takeIf { it.code > installedCode(context) }?.also {
            if (_state.value !is State.Downloading) _state.value = State.Available(it)
        }
    }

    suspend fun banPro(context: Context): Release? = withContext(Dispatchers.IO) {
        if (com.drtamphuc.aiteam.os.Edition.chuan(context) ||
            context.resources.getBoolean(com.drtamphuc.aiteam.R.bool.paos_play)) return@withContext null
        runCatching {
            val j = Api(context.applicationContext).getObject("/api/app/version")
            Release(j.getLong("apkCode"), j.getString("apkVersion"), j.optString("changelog"),
                j.getLong("apkSize"), "/downloads/PAOS-pro.apk", j.getString("apkSha256"))
        }.getOrNull()
    }

    /** Tải bản Pro rồi mở trình cài. Xoá gói công khai cùng mã trước, để không lẫn hai tệp khác nhau. */
    suspend fun nangLenPro(context: Context, release: Release) {
        val app = context.applicationContext
        File(File(app.cacheDir, "updates"), "PAOS-${release.code}.apk").delete()
        downloadAndInstall(context, release)
    }

    /** Tải bản mới (tải tiếp được khi rớt mạng), kiểm SHA-256 và đúng gói, rồi mở trình cài của Android. */
    suspend fun downloadAndInstall(context: Context, release: Release) {
        if (context.resources.getBoolean(com.drtamphuc.aiteam.R.bool.paos_play)) return
        val app = context.applicationContext
        if (_state.value is State.Downloading) { installWanted = true; return }
        _state.value = State.Downloading(release, 0)
        nhoGhiChu(app, release.code, release.notes) // bấm tay cũng nhớ đúng ghi chú của bản sắp cài
        app.getSharedPreferences("ota", Context.MODE_PRIVATE).edit().putString("sha_${release.code}", release.sha256).apply() // để quét gói trước khi cài, kể cả khi cài tiếp sau khi cấp quyền
        try {
            val file: File = withContext(Dispatchers.IO) {
                var attempt = 0
                var got: File? = readyFile(app, release.code)?.let { f -> runCatching { verify(app, f, release) }.getOrNull() }
                while (got == null) {
                    try { got = download(app, release) } catch (e: RetryableIo) {
                        if (++attempt >= 6) throw IOException(e.message + ". Đã thử $attempt lần")
                        kotlinx.coroutines.delay(3_000L * attempt)
                    }
                }
                got
            }
            _state.value = State.Installing(release)
            install(context, file)
        } catch (e: Exception) {
            com.drtamphuc.aiteam.os.Report.send(app, "cap-nhat", e)
            _state.value = State.Failed(release, e.message ?: "Lỗi khi tải")
        }
    }

    /** Gọi từ phần Java cũ (màn web): dùng chung một đường cập nhật. */
    @JvmStatic
    fun startFromJava(context: Context) {
        val app = context.applicationContext
        kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
            val r = check(app) ?: (state.value as? State.Available)?.release
            if (r == null) {
                android.widget.Toast.makeText(app, "Máy đã có bản mới nhất", android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            android.widget.Toast.makeText(app, "Đang tải PAOS ${r.version}…", android.widget.Toast.LENGTH_SHORT).show()
            downloadAndInstall(context, r)
            (state.value as? State.Failed)?.let { android.widget.Toast.makeText(app, "Chưa cập nhật được: ${it.reason}", android.widget.Toast.LENGTH_LONG).show() }
        }
    }

    private class RetryableIo(message: String) : IOException(message)

    private fun download(context: Context, release: Release): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "PAOS-${release.code}.apk")
        dir.listFiles()?.filter { it != out }?.forEach { it.delete() }
        if (release.size > 0 && out.length() > release.size) out.delete()
        if (!(release.size > 0 && out.length() == release.size)) {
            try {
                Fetch.resumable(
                    WidgetApiClient.getOrigin(context) + release.url, out,
                    auth = { WidgetApiClient.auth(context, it) },
                    onProgress = { done, total -> _state.value = State.Downloading(release, if (total > 0) (done * 100 / total).toInt() else 0) },
                )
            } catch (e: Fetch.HttpError) {
                if (e.code == 401 || e.code == 403) throw IOException("Cần đăng nhập lại để tải bản cập nhật")
                throw RetryableIo(e.message ?: "Lỗi máy chủ")
            } catch (e: Fetch.Incomplete) {
                throw RetryableIo(e.message ?: "Mạng ngắt")
            } catch (e: IOException) {
                throw RetryableIo("Không kết nối được máy chủ")
            }
        }
        if (release.sha256.isNotEmpty() && Fetch.sha256(out) != release.sha256) {
            out.delete()
            throw RetryableIo("Gói tải về không khớp mã kiểm tra")
        }
        return verify(context, out, release)
    }

    private fun verify(context: Context, out: File, release: Release): File {
        val pi = context.packageManager.getPackageArchiveInfo(out.path, 0)
        @Suppress("DEPRECATION")
        val code = if (pi == null) -1 else if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
        if (pi?.packageName != context.packageName || code < release.code) {
            out.delete()
            throw IOException("Tệp cập nhật không đúng, đã xoá")
        }
        return out
    }

    /** Tệp đã tải trọn vẹn đúng gói công bố chưa. Không xoá tệp dở, để còn tải tiếp được. */
    internal fun duGoi(file: File, release: Release): Boolean =
        file.length() > 0 && (release.size <= 0 || file.length() == release.size) &&
            release.sha256.isNotEmpty() && Fetch.sha256(file).equals(release.sha256, ignoreCase = true)

    /** Gói đã tải (có thể còn dở, phải qua [duGoi] hoặc verify) của bản [code] (nếu có) — để cài ngay, không tải lại. */
    fun readyFile(context: Context, code: Long): File? =
        File(File(context.cacheDir, "updates"), "PAOS-$code.apk").takeIf { it.exists() && it.length() > 0 }

    /** Cờ "đang chờ quyền cài": người dùng bật quyền xong quay lại thì cài tiếp, không phải bấm lại. */
    fun resumePending(context: Context) {
        if (context.resources.getBoolean(com.drtamphuc.aiteam.R.bool.paos_play)) return
        val prefs = context.getSharedPreferences("ota", Context.MODE_PRIVATE)
        val code = prefs.getLong("pending_install", 0)
        if (code <= 0) return
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) return
        prefs.edit().remove("pending_install").apply()
        val f = readyFile(context, code) ?: return
        runCatching { install(context, f) }.onFailure { com.drtamphuc.aiteam.os.Report.send(context.applicationContext, "cap-nhat-tiep", it) }
    }

    private fun install(context: Context, file: File) {
        // Quét bắt buộc trước khi cài: gói không đạt thì xoá, không mở trình cài của Android.
        val maGoi = Regex("PAOS-(\\d+)\\.apk").find(file.name)?.groupValues?.get(1)?.toLongOrNull() ?: 0
        val shaCongBo = context.getSharedPreferences("ota", Context.MODE_PRIVATE).getString("sha_$maGoi", "").orEmpty()
        val quet = QuetGoi.quet(context, file, shaCongBo, maGoi)
        if (!quet.ok) {
            file.delete()
            throw IOException("Gói không qua quét nên chưa cài: ${quet.lyDo}")
        }
        // Android 8+: phải cho phép PAOS cài ứng dụng; chưa cho thì mở đúng màn đó, quay lại là cài tiếp.
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val code = Regex("PAOS-(\\d+)\\.apk").find(file.name)?.groupValues?.get(1)?.toLongOrNull() ?: 0
            context.getSharedPreferences("ota", Context.MODE_PRIVATE).edit().putLong("pending_install", code).apply()
            context.startActivity(
                Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        if (Build.VERSION.SDK_INT >= 24) {
            try { sessionInstall(context, file); return } catch (e: Exception) {
                com.drtamphuc.aiteam.os.Report.send(context.applicationContext, "cai-phien", e)
            }
        }
        val uri = FileProvider.getUriForFile(context, "com.drtamphuc.aiteam.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /**
     * Cài bằng PackageInstaller: Android 12+ cho app tự cập nhật không cần hỏi lại
     * (từ lần thứ hai, khi PAOS đã là "trình cài" của chính nó). Lần đầu: một hộp xác nhận.
     */
    private fun sessionInstall(context: Context, file: File) {
        val pi = context.packageManager.packageInstaller
        val params = android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(android.content.pm.PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = pi.createSession(params)
        pi.openSession(id).use { session ->
            file.inputStream().use { input ->
                session.openWrite("paos.apk", 0, file.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val status = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallReceiver::class.java).setPackage(context.packageName), flags,
            )
            session.commit(status.intentSender)
        }
    }

    /**
     * Chạy nền: có bản mới thì TỰ TẢI (Wi-Fi, hoặc bất kỳ mạng nếu gói nhỏ hơn 60 MB),
     * xong mới báo "Chạm để cài" — chạm là cài ngay, không phải mở app rồi bấm tiếp.
     */
    suspend fun notifyIfNew(context: Context) {
        val app = context.applicationContext
        val r = check(app) ?: return
        val prefs = app.getSharedPreferences("ota", Context.MODE_PRIVATE)
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
        val metered = cm?.isActiveNetworkMetered ?: true
        // Tệp tải dở cũng "có mặt": phải đủ kích thước và đúng SHA-256 mới được tự cài, chưa đủ thì tải tiếp phần còn lại.
        var ready = withContext(Dispatchers.IO) { readyFile(app, r.code)?.takeIf { duGoi(it, r) } }
        if (ready == null && (!metered || (r.size in 1..60_000_000L))) {
            ready = runCatching { withContext(Dispatchers.IO) { download(app, r) } }.getOrNull()
            _state.value = State.Available(r)
        }
        // Android 12+ và PAOS đã có quyền cài ứng dụng: TỰ CÀI luôn trong nền (không hỏi lại),
        // app mới mở lên sẽ báo "Đã cập nhật". Lần cài thất bại thì không thử tự cài lại bản đó, chuyển sang báo "Chạm để cài".
        if (ready != null && tuCaiDuoc(app) && prefs.getLong("tu_cai", 0) < r.code) {
            prefs.edit().putLong("tu_cai", r.code).apply()
            nhoGhiChu(app, r.code, r.notes)
            if (runCatching { sessionInstall(app, ready) }.isSuccess) return
        }
        val key = if (ready != null) r.code * 10 + 1 else r.code * 10
        if (prefs.getLong("notified2", 0) >= key) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= 26) {
            app.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Bản cập nhật", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            app, 1, Intent(app, OsActivity::class.java).setData(Uri.parse("aiteam://os/update")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        NotificationManagerCompat.from(app).notify(
            NOTIFY_ID,
            NotificationCompat.Builder(app, CHANNEL).setSmallIcon(R.drawable.lu_download)
                .setContentTitle(if (ready != null) "PAOS ${r.version} đã tải xong" else "Có PAOS ${r.version}")
                .setContentText(if (ready != null) "Chạm để cài ngay" else "Chạm để tải và cài")
                .setStyle(NotificationCompat.BigTextStyle().bigText(r.notes.take(400)))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
        prefs.edit().putLong("notified2", key).apply()
    }

    /** Mở app trên Wi-Fi: tải sẵn gói trong nền để nút thành "Cài ngay". */
    suspend fun prefetch(context: Context) {
        val app = context.applicationContext
        val r = check(app) ?: return
        if (readyFile(app, r.code) != null || _state.value !is State.Available) return
        val metered = app.getSystemService(android.net.ConnectivityManager::class.java)?.isActiveNetworkMetered ?: true
        if (metered) return
        _state.value = State.Downloading(r, 0)
        val f = runCatching { withContext(Dispatchers.IO) { download(app, r) } }.getOrNull()
        _state.value = State.Available(r)
        if (installWanted) { installWanted = false; downloadAndInstall(context, r) }
        else if (f == null) Unit
    }

    /** Phạm vi sống cùng tiến trình: bấm Cập nhật rồi thẻ đổi trạng thái/biến mất cũng không làm đứt việc tải. */
    private val bg = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)

    /** Nút Cập nhật trên màn hình gọi hàm này (không dùng scope của giao diện). */
    fun start(context: Context, r: Release) { bg.launch { downloadAndInstall(context, r) } }

    /** Mở từ thông báo: tải (nếu chưa) rồi cài luôn, một chạm. */
    fun updateNow(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFY_ID)
        bg.launch {
            val r = check(context.applicationContext) ?: (state.value as? State.Available)?.release ?: return@launch
            downloadAndInstall(context, r)
        }
    }

    const val NOTIFY_ID = 4210
    @Volatile private var installWanted = false

    internal fun markFailed(msg: String) {
        val r = when (val v = _state.value) { is State.Installing -> v.release; is State.Available -> v.release; else -> return }
        _state.value = State.Failed(r, if (msg.contains("abort", true)) "Đã huỷ cài. Bấm Cập nhật để cài lại" else "Chưa cài được: $msg")
    }
    private const val CHANNEL = "app_update"

    /** Có thể cài không cần người dùng chạm: Android 12+ (USER_ACTION_NOT_REQUIRED) và đã cho phép PAOS cài ứng dụng. */
    fun tuCaiDuoc(c: Context): Boolean = Build.VERSION.SDK_INT >= 31 && c.packageManager.canRequestPackageInstalls()

    private fun kenh(app: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (Build.VERSION.SDK_INT >= 26) app.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Bản cập nhật", NotificationManager.IMPORTANCE_DEFAULT))
        return true
    }

    fun nhoGhiChu(context: Context, code: Long, notes: String) {
        context.applicationContext.getSharedPreferences("ota", Context.MODE_PRIVATE).edit().putLong("ghi_ma", code).putString("tu_cai_ghi", notes.take(400)).apply()
    }

    /** Mở app: gỡ thông báo cập nhật đã xong việc; còn bản mới hơn đang chờ cài thì giữ lại. */
    fun donThongBao(context: Context) {
        val app = context.applicationContext
        val dangCho = app.getSharedPreferences("ota", Context.MODE_PRIVATE).getLong("notified2", 0) / 10
        if (dangCho <= installedCode(app)) runCatching { NotificationManagerCompat.from(app).cancel(NOTIFY_ID) }
    }

    /** App vừa được thay bằng bản mới (MY_PACKAGE_REPLACED): báo đã cập nhật xong, kèm tóm tắt thay đổi. */
    fun baoDaCapNhat(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("ota", Context.MODE_PRIVATE)
        val code = installedCode(app)
        if (prefs.getLong("bao_xong", 0) >= code || !kenh(app)) return
        prefs.edit().putLong("bao_xong", code).apply()
        // Ghi chú chỉ dùng khi đúng của bản vừa cài, không thì đừng nhắc lại chuyện bản cũ.
        val ghi = prefs.getString("tu_cai_ghi", "").orEmpty().takeIf { it.isNotBlank() && prefs.getLong("ghi_ma", 0) == code } ?: "Bản mới đã sẵn sàng."
        val open = PendingIntent.getActivity(
            app, 3, Intent(app, OsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        NotificationManagerCompat.from(app).notify(
            NOTIFY_ID,
            NotificationCompat.Builder(app, CHANNEL).setSmallIcon(R.drawable.lu_download)
                .setContentTitle("Đã cập nhật PAOS ${installedVersion(app)}")
                .setContentText(ghi).setStyle(NotificationCompat.BigTextStyle().bigText(ghi))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
    }

    /** Hệ thống vẫn đòi xác nhận (lần cài đầu bằng PackageInstaller, hoặc máy cũ): báo một chạm để hoàn tất thay vì bật hộp giữa chừng. */
    fun baoCanXacNhan(context: Context, confirm: Intent) {
        val app = context.applicationContext
        if (!kenh(app)) return
        val pi = PendingIntent.getActivity(app, 4, confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        NotificationManagerCompat.from(app).notify(
            NOTIFY_ID,
            NotificationCompat.Builder(app, CHANNEL).setSmallIcon(R.drawable.lu_download)
                .setContentTitle("Bản PAOS mới đã tải xong")
                .setContentText("Chạm một lần để Android cho phép cài. Các lần sau PAOS tự cài.")
                .setContentIntent(pi).setAutoCancel(true).build(),
        )
    }
}
