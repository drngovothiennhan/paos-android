package com.drtamphuc.aiteam.os.ai

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.Report
import com.drtamphuc.aiteam.os.device.Hardware
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.drtamphuc.aiteam.os.data.Fetch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tải gói AI ngay trong app (không qua dịch vụ nền của Android, vốn bị hệ điều hành tắt ngay
 * trên máy sếp ở bản 2.0/2.1). Tải tiếp được khi rớt mạng hoặc mở lại app, tự bung, kiểm SHA-256.
 * Mọi lỗi hiện rõ trên màn hình và gửi về máy chủ.
 */
object ModelDownloads {
    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class NeedNetwork(val text: String) : State
        data class Running(val step: String, val done: Long, val total: Long, val bytesGiay: Long = 0) : State
        data class Failed(val text: String, val login: Boolean = false) : State
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = mutableMapOf<ModelPack, Job>()
    private val _state = MutableStateFlow<Map<ModelPack, State>>(emptyMap())
    val state: StateFlow<Map<ModelPack, State>> = _state

    private fun set(pack: ModelPack, s: State) = _state.update { it + (pack to s) }

    private class NeedLogin : IOException("Máy chủ yêu cầu đăng nhập trước khi tải")

    private fun prefs(c: Context) = c.getSharedPreferences("local_ai", Context.MODE_PRIVATE)

    fun onWifi(c: Context): Boolean = !(c.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: true)
    fun online(c: Context): Boolean = c.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null

    fun running(pack: ModelPack) = jobs[pack]?.isActive == true

    /** Bắt đầu (hoặc tải tiếp) gói. [mobileData]: người dùng đồng ý dùng dữ liệu di động. */
    fun start(context: Context, pack: ModelPack, mobileData: Boolean) {
        val app = context.applicationContext
        if (running(pack)) return
        prefs(app).edit().putBoolean("want_${pack.id}", true).putBoolean("mobile_${pack.id}", mobileData).apply()
        if (!online(app)) { set(pack, State.NeedNetwork("Máy đang mất mạng. Có mạng lại, mở app sẽ tự tải tiếp.")); return }
        if (!mobileData && !onWifi(app)) { set(pack, State.NeedNetwork("Đang chờ Wi-Fi. Có thể chọn tải bằng dữ liệu di động.")); return }
        set(pack, State.Checking)
        jobs[pack] = scope.launch { run(app, pack) }
    }

    fun cancel(context: Context, pack: ModelPack) {
        jobs.remove(pack)?.cancel()
        prefs(context).edit().putBoolean("want_${pack.id}", false).apply()
        NotificationManagerCompat.from(context).cancel(4300 + pack.ordinal)
        set(pack, State.Idle)
    }

    fun mobileAllowed(context: Context, pack: ModelPack) = prefs(context).getBoolean("mobile_${pack.id}", false)

    /** Mở app: tải tiếp gói đang dở; lần đầu cài thì tự tải Bộ não PAOS (định tuyến, ~350 MB) nếu máy đạt chuẩn và có Wi-Fi.
     *  PAOS Brain lite và PAOS Brain Pro là tùy chọn, người dùng tự bấm tải. */
    fun resume(context: Context) {
        val app = context.applicationContext
        val p = prefs(app)
        ModelUpdates.load(app)
        runCatching { ModelBench.reportCrashIfAny(app) }
        // Hỏi danh mục cập nhật AI local; gói đã cài có bản mới thì tự cập nhật khi đang dùng Wi-Fi.
        scope.launch {
            ModelUpdates.check(app)
            ModelPack.entries.forEach { pk ->
                if (ModelPack.updateAvailable(app, pk) && !running(pk) && online(app) && onWifi(app)) {
                    withContext(Dispatchers.Main) { start(app, pk, false) }
                }
            }
        }
        // Bộ định tuyến là một phần của app: thiếu thì tự tải ngầm khi có Wi-Fi, không hỏi, không thông báo.
        if (Hardware.paosGate(app).ok && !ModelPack.installed(app, ModelPack.PAOS)) p.edit().putBoolean("want_${ModelPack.PAOS.id}", true).apply()
        ModelPack.entries.forEach { pack ->
            if (p.getBoolean("want_${pack.id}", false) && !ModelPack.installed(app, pack) && !running(pack)) {
                val mobile = mobileAllowed(app, pack)
                if (online(app) && (mobile || onWifi(app))) start(app, pack, mobile)
            }
        }
    }

    /**
     * Chạy nền định kỳ (SyncWorker), không cần mở app: gói đã cài có bản mới, hoặc PAOS Brain đang chờ cài lần đầu,
     * thì tự tải trên Wi-Fi và đợi xong. Xong báo bằng thông báo (trừ bộ định tuyến); người dùng không phải bấm gì.
     */
    suspend fun nen(context: Context) {
        val app = context.applicationContext
        val p = prefs(app)
        val can = ModelPack.entries.filter { pk ->
            !running(pk) && (ModelPack.updateAvailable(app, pk) || (p.getBoolean("want_${pk.id}", false) && !ModelPack.installed(app, pk)))
        }
        if (can.isEmpty() || !online(app)) return
        if (!onWifi(app)) {
            can.filter { !ModelPack.installed(app, it) && !mobileAllowed(app, it) }.forEach { ModelUpdates.baoChoWifi(app, it) }
            can.filter { mobileAllowed(app, it) && !ModelPack.installed(app, it) }.forEach { withContext(Dispatchers.Main) { start(app, it, true) } }
        } else can.forEach { withContext(Dispatchers.Main) { start(app, it, false) } }
        can.forEach { jobs[it]?.join() }
    }

    fun markRemoved(context: Context, pack: ModelPack) {
        prefs(context).edit().putBoolean("want_${pack.id}", false).apply()
        set(pack, State.Idle)
    }

    /** Đo tốc độ tải (byte/giây, làm mượt) cho từng gói. */
    class TocDo {
        private val moc = HashMap<ModelPack, Pair<Long, Long>>(); private val muot = HashMap<ModelPack, Long>()
        fun cap(pack: ModelPack, done: Long, now: Long = System.currentTimeMillis()): Long {
            val cu = moc[pack]
            if (cu == null || done < cu.second || now - cu.first > 30_000) { moc[pack] = now to done; muot.remove(pack); return 0 }
            val dt = now - cu.first
            if (dt < 1000) return muot[pack] ?: 0
            val v = (done - cu.second) * 1000 / dt
            val m = muot[pack]?.let { (it * 7 + v * 3) / 10 } ?: v
            moc[pack] = now to done; muot[pack] = m
            return m
        }
    }
    private val tocDo = TocDo()

    fun mb(bytes: Long) = if (bytes >= 1_000_000_000) "%.2f GB".format(bytes / 1e9) else "%.0f MB".format(bytes / 1e6)

    private suspend fun run(app: Context, pack: ModelPack) {
        var attempt = 0
        while (true) {
            try {
                ModelPack.root(app).mkdirs()
                val free = StatFs(ModelPack.root(app).path).availableBytes
                val zip = ModelPack.partial(app, pack).apply { parentFile?.mkdirs() }
                val extra = if (ModelPack.installed(app, pack)) pack.modelBytes else 0L // cập nhật: bản cũ vẫn nằm đó
                if (free + zip.length() < pack.modelBytes * 2 + extra + ModelPack.HEADROOM) {
                    throw IOException("Máy còn trống ${mb(free)}, cần khoảng ${mb(pack.modelBytes * 2 + ModelPack.HEADROOM)} để tải và bung ${pack.label}")
                }
                download(app, pack, zip)
                set(pack, State.Running("bung", 0, 0)); notify(app, pack, "Đang bung gói", -1)
                // Bung sang thư mục tạm, kiểm xong mới thay: lỗi giữa chừng thì bản đang dùng vẫn còn nguyên.
                val dir = ModelPack.dir(app, pack)
                val nd = ModelPack.newDir(app, pack)
                nd.deleteRecursively()
                zip.inputStream().use { ModelPack.unzip(it, nd) }
                set(pack, State.Running("kiem", 0, 0)); notify(app, pack, "Đang kiểm tra toàn vẹn", -1)
                val model = File(nd, ModelPack.MODEL_FILE)
                if (model.length() != pack.modelBytes || ModelPack.sha256(model) != pack.sha256) {
                    nd.deleteRecursively()
                    zip.delete()
                    throw IOException("Gói tải về không khớp mã kiểm tra, đã xoá. Bấm Tải lại")
                }
                val laCapNhat = ModelPack.installed(app, pack)
                File(nd, ".ok").writeText(pack.sha256 + "\n" + pack.modelBytes + "\n" + pack.catVer)
                if (LocalAi.dangGiu(pack)) LocalAi.release()
                val od = ModelPack.oldDir(app, pack)
                od.deleteRecursively()
                if (dir.exists() && !dir.renameTo(od)) { nd.deleteRecursively(); throw IOException("Không thay được bản cũ") }
                if (!nd.renameTo(dir)) { od.renameTo(dir); throw IOException("Không đặt được bản mới, đã giữ bản cũ") }
                od.deleteRecursively()
                zip.delete()
                prefs(app).edit().putBoolean("want_${pack.id}", false).apply()
                NotificationManagerCompat.from(app).cancel(4300 + pack.ordinal)
                set(pack, State.Idle)
                ModelUpdates.baoXong(app, pack, laCapNhat)
                return
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: NeedLogin) {
                set(pack, State.Failed(e.message!!, login = true))
                Report.send(app, "tai-ai-${pack.id}", "can dang nhap")
                NotificationManagerCompat.from(app).cancel(4300 + pack.ordinal)
                return
            } catch (e: Throwable) {
                // Người dùng bấm Dừng: bộ tải ném IOException("Đã dừng"); không được coi là lỗi mạng rồi tự thử lại.
                if (!kotlin.coroutines.coroutineContext.isActive) throw kotlinx.coroutines.CancellationException("Đã dừng")
                attempt++
                Report.send(app, "tai-ai-${pack.id}-lan-$attempt", e)
                val transient = e is IOException && e.message?.startsWith("Máy còn trống") != true && e.message?.startsWith("Gói tải về") != true
                if (!transient || attempt >= 6) {
                    set(pack, State.Failed((e.message ?: e.javaClass.simpleName) + if (transient) ". Đã thử $attempt lần." else ""))
                    NotificationManagerCompat.from(app).cancel(4300 + pack.ordinal)
                    return
                }
                val had = ModelPack.partial(app, pack).length()
                set(pack, State.Running("cho", had, 0))
                delay(5_000L * attempt)
            }
        }
    }

    private suspend fun download(app: Context, pack: ModelPack, zip: File) = withContext(Dispatchers.IO) {
        try {
            Fetch.resumable(
                WidgetApiClient.getOrigin(app) + pack.zipPath, zip,
                auth = { WidgetApiClient.auth(app, it) },
                onProgress = { done, total ->
                    if (!isActive) return@resumable // vừa bấm Dừng: không đăng lại thông báo
                    val toc = tocDo.cap(pack, done)
                    set(pack, State.Running("tai", done, total, toc))
                    notify(app, pack, "${mb(done)} / ${mb(total)}" + if (toc > 0) " · ${mb(toc)}/giây" else "", if (total > 0) (done * 100 / total).toInt() else -1, pack)
                },
                cancelled = { !isActive },
            )
        } catch (e: Fetch.HttpError) {
            when (e.code) {
                401, 403 -> throw NeedLogin()
                404 -> throw IOException("Máy chủ chưa có gói ${pack.label}")
                else -> throw e
            }
        }
    }

    private fun notify(app: Context, pack: ModelPack, text: String, pct: Int, coNutDung: ModelPack? = null) {
        if (pack == ModelPack.PAOS) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = app.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("model_download", "Tải AI trên máy", NotificationManager.IMPORTANCE_LOW))
        val n = NotificationCompat.Builder(app, "model_download")
            .setSmallIcon(R.drawable.lu_download)
            .setContentTitle("Đang tải ${pack.label}")
            .setContentText(text)
            .setProgress(100, pct.coerceAtLeast(0), pct < 0)
            .setOngoing(true).setOnlyAlertOnce(true)
            .addAction(0, "Dừng tải", PendingIntent.getBroadcast(app, 4300 + pack.ordinal,
                Intent(app, DungTaiReceiver::class.java).setPackage(app.packageName).putExtra("pack", pack.name),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .build()
        runCatching { NotificationManagerCompat.from(app).notify(4300 + pack.ordinal, n) }
    }

    /** Kết quả hỏi máy chủ trước khi tải. */
    sealed class Probe {
        data class Ready(val bytes: Long) : Probe()
        data object NeedLogin : Probe()
        data class Problem(val text: String) : Probe()
    }

    suspend fun probe(context: Context, pack: ModelPack): Probe = withContext(Dispatchers.IO) {
        try {
            val c = URL(WidgetApiClient.getOrigin(context) + pack.zipPath).openConnection() as HttpURLConnection
            c.requestMethod = "HEAD"
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            WidgetApiClient.auth(context, c)
            when (val code = c.responseCode) {
                200, 206 -> Probe.Ready(c.contentLengthLong)
                401, 403 -> Probe.NeedLogin
                404 -> Probe.Problem("Máy chủ chưa có gói này")
                else -> Probe.Problem("Máy chủ trả mã $code")
            }
        } catch (e: IOException) {
            Probe.Problem("Không kết nối được máy chủ (${e.javaClass.simpleName})")
        }
    }
}
