package com.drtamphuc.aiteam.os.record

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.OsApp
import com.drtamphuc.aiteam.os.data.Recording
import com.drtamphuc.aiteam.os.data.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Ghi âm chạy như dịch vụ tiền cảnh nên không dừng khi tắt màn hình; không cần mạng. */
class RecorderService : Service() {
    /**
     * [file]: tên tệp ghi âm; [pausedMs]: tổng thời gian đã tạm dừng; [pausedAt]: lúc bắt đầu tạm dừng (0 = đang ghi).
     * Giây ghi âm = thời gian thật trừ phần tạm dừng, để mốc đánh dấu khớp đúng vị trí trong tệp.
     */
    data class State(val startedElapsed: Long, val marks: List<Int>, val file: String = "", val pausedMs: Long = 0, val pausedAt: Long = 0) {
        val paused get() = pausedAt != 0L
        fun giay(now: Long = SystemClock.elapsedRealtime()): Int =
            ((now - startedElapsed - pausedMs - (if (pausedAt != 0L) now - pausedAt else 0)) / 1000).toInt().coerceAtLeast(0)
    }

    private var recorder: MediaRecorder? = null
    private var proRecorder: ProAudioRecorder? = null
    private var doMic = DoMic()
    private var ampJob: kotlinx.coroutines.Job? = null
    private var file = ""
    private var title = ""
    private var startedAt = 0L
    /** Mã cuộc họp đang ghi (null = ghi âm thường, một tệp như cũ). */
    private var buoi: String? = null
    private var soDoan = 0
    private var dauDoan = 0
    /** Mã phiên gửi cuốn chiếu lên máy chủ (null = không gửi từng đoạn: ghi âm thường, ghi tiếp buổi cũ, chưa ghép máy chủ). */
    private var phien: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            START -> start(intent.getStringExtra(TITLE).orEmpty())
            MARK -> mutable.value?.let { s -> mutable.value = s.copy(marks = s.marks + seconds(s)) }
            PAUSE -> pauseResume(true)
            RESUME -> pauseResume(false)
            STOP -> finish()
        }
        return START_NOT_STICKY
    }

    private fun seconds(s: State) = s.giay()

    /** Tạm dừng/tiếp tục (Android 7+). Giờ nghỉ giữa buổi không bị ghi vào tệp. */
    private fun pauseResume(dung: Boolean) {
        val pr = proRecorder
        val r = recorder
        if (pr == null && r == null) return
        val s = mutable.value ?: return
        if (Build.VERSION.SDK_INT < 24 || dung == s.paused) return
        val now = SystemClock.elapsedRealtime()
        if (pr != null) {
            if (dung) pr.pause() else pr.resume()
        } else if (r != null) {
            runCatching { if (dung) r.pause() else r.resume() }.onFailure { failure.value = "Không tạm dừng được: ${it.message}"; return }
        }
        mutable.value = if (dung) s.copy(pausedAt = now) else s.copy(pausedMs = s.pausedMs + (now - s.pausedAt), pausedAt = 0)
        getSystemService(NotificationManager::class.java).notify(ID, notification())
    }

    private fun start(name: String) {
        if (recorder != null || proRecorder != null) return
        title = name.ifBlank { "Cuộc họp" }
        startedAt = System.currentTimeMillis()
        val st = com.drtamphuc.aiteam.os.lesson.LessonStore
        val m = runCatching { st.dangHoc(this) }.getOrNull()?.takeIf { it.title == title }
        buoi = m?.token
        soDoan = 0
        // Ghi tiếp một buổi: đồng hồ chạy nối từ phần đã ghi để mốc vẫn khớp.
        val daGhi = m?.dur ?: 0
        dauDoan = daGhi
        // Gửi cuốn chiếu chỉ khi buổi ghi từ đầu (ghi tiếp thì âm thanh trải nhiều lần ghi → gửi cả tệp như cũ).
        phien = null
        if (m != null) {
            val moi = if (daGhi == 0 && m.audio == null && m.doan.isEmpty() && com.drtamphuc.aiteam.WidgetApiClient.canCall(this))
                "${m.token}-$startedAt".replace(Regex("[^A-Za-z0-9_-]"), "-").take(80) else null
            m.phien?.takeIf { it != moi }?.let { GuiDoan.quen(this, it) }
            moi?.let { GuiDoan.batDau(this, it, title) }
            phien = moi
            ghiVaoBuoi { it.copy(phien = moi, tongDoan = 0) }
        }
        ServiceCompat.startForeground(
            this, ID, notification(),
            if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
        )
        if (!moMay()) { stopSelf(); return }
        failure.value = null
        mutable.value = State(SystemClock.elapsedRealtime() - daGhi * 1000L, emptyList(), file)
        ampJob?.cancel()
        doMic = DoMic(); canh.value = null
        ampJob = CoroutineScope(Dispatchers.Default).launch {
            while (recorder != null || proRecorder != null) {
                val amp = proRecorder?.maxAmplitude ?: runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                level.value = (amp / 16000f).coerceIn(0.08f, 1f)
                val st = mutable.value
                if (st != null && !st.paused) canh.value = doMic.them(amp, SystemClock.elapsedRealtime())
                val s = mutable.value
                if (buoi != null && s != null && !s.paused && s.giay() - dauDoan >= DOAN_GIAY) withContext(Dispatchers.Main) { sangDoan() }
                kotlinx.coroutines.delay(120)
            }
            level.value = 0f
        }
    }

    /** Mở máy ghi vào tệp mới: ưu tiên ProAudioRecorder (Hardware NS/AGC/AEC + DSP lọc ồn 85Hz + AGC xa/gần), fallback MediaRecorder. */
    private fun moMay(): Boolean {
        soDoan++
        file = if (buoi == null) "hop-$startedAt.m4a" else "hop-$startedAt.phan$soDoan.m4a"
        val duongDan = (application as OsApp).repository.recordingFile(file).absolutePath
        val cheDo = CheDoThu.dang(this)
        var loiCuoi: Exception? = null
        // 1) Ưu tiên ProAudioRecorder (AudioRecord + Hardware DSP + Software DSP lọc ồn/AGC xa-gần + AAC-LC)
        for (c in CheDoThu.cacLanThu(cheDo.nguon)) {
            val pr = ProAudioRecorder(duongDan, c.nguon, c.tanSo, c.bitRate, cheDo.uuTienXa)
            try {
                pr.start()
                proRecorder = pr
                recorder = null
                ghiVaoBuoi { it.copy(doan = if (file in it.doan) it.doan else it.doan + file) }
                phien?.let { GuiDoan.moDoan(this, it, soDoan, dauDoan, file) }
                return true
            } catch (e: Exception) {
                loiCuoi = e
                runCatching { pr.stopAndRelease() }
            }
        }
        // 2) Fallback an toàn bằng MediaRecorder chuẩn nếu máy OEM chặn AudioRecord/MediaCodec
        for (c in CheDoThu.cacLanThu(cheDo.nguon)) {
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            try {
                r.setAudioSource(c.nguon)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioChannels(1)
                r.setAudioSamplingRate(c.tanSo)
                r.setAudioEncodingBitRate(c.bitRate)
                r.setOutputFile(duongDan)
                r.prepare()
                r.start()
                recorder = r
                proRecorder = null
                ghiVaoBuoi { it.copy(doan = if (file in it.doan) it.doan else it.doan + file) }
                phien?.let { GuiDoan.moDoan(this, it, soDoan, dauDoan, file) }
                return true
            } catch (e: Exception) {
                loiCuoi = e
                runCatching { r.release() }
            }
        }
        failure.value = "Không mở được micro: ${loiCuoi?.message ?: "máy từ chối"}. Kiểm tra app khác đang dùng micro (gọi điện, ghi âm, trợ lý giọng nói) hoặc quyền Micro của PAOS."
        loiCuoi?.let { com.drtamphuc.aiteam.os.Report.send(applicationContext, "ghi-am-mo-mic", it) }
        return false
    }

    private fun ghiVaoBuoi(f: (com.drtamphuc.aiteam.os.lesson.LessonStore.Meta) -> com.drtamphuc.aiteam.os.lesson.LessonStore.Meta) {
        val tk = buoi ?: return
        val st = com.drtamphuc.aiteam.os.lesson.LessonStore
        runCatching { st.get(this, tk)?.let { st.save(this, f(it)) } }
    }

    /** Đóng đoạn đang ghi (đoạn đã đóng thì an toàn) rồi ghi tiếp sang đoạn mới. */
    private fun sangDoan() {
        val pr = proRecorder
        val cu = recorder
        if (pr == null && cu == null) return
        val s = mutable.value ?: return
        if (s.paused) return
        val dong = SystemClock.elapsedRealtime()
        val dongTron = if (pr != null) {
            proRecorder = null
            runCatching { pr.stopAndRelease() }.getOrDefault(false)
        } else {
            recorder = null
            val ok = runCatching { cu!!.stop() }.isSuccess
            runCatching { cu?.release() }
            ok
        }
        if (dongTron) phien?.let { GuiDoan.dongDoan(this, it, soDoan, (application as OsApp).repository.recordingFile(file)) }
        ghiVaoBuoi { it.copy(dur = s.giay(dong)) }
        dauDoan = s.giay(dong)
        if (!moMay()) { recorder = null; proRecorder = null; finish(); return }
        // Khoảng hở lúc đổi đoạn không có trong tệp nên không tính vào đồng hồ.
        mutable.value = (mutable.value ?: s).copy(pausedMs = s.pausedMs + (SystemClock.elapsedRealtime() - dong), file = file)
    }

    private fun finish() {
        ampJob?.cancel()
        ampJob = null
        level.value = 0f
        val pr = proRecorder
        val r = recorder
        val s = mutable.value
        proRecorder = null
        recorder = null
        mutable.value = null
        val hadRec = pr != null || r != null
        val ok = if (pr != null) {
            runCatching { pr.stopAndRelease() }.getOrDefault(false)
        } else {
            val stopped = r != null && runCatching { r.stop() }.isSuccess
            runCatching { r?.release() }
            stopped
        }
        if (ok && buoi != null) phien?.let { GuiDoan.dongDoan(this, it, soDoan, (application as OsApp).repository.recordingFile(file)) }
        phien = null
        val tk = buoi
        buoi = null
        if (tk != null && s != null) chotBuoi(tk, seconds(s), JSONArray(s.marks).toString(), file)
        else if (hadRec) {
            if (ok && s != null) {
                val row = Recording(file, title, startedAt, seconds(s), JSONArray(s.marks).toString())
                val app = application as OsApp
                CoroutineScope(Dispatchers.IO).launch {
                    app.repository.dao.put(row)
                    SyncWorker.soon(app)
                }
            } else failure.value = "Bản ghi quá ngắn, không lưu được."
        }
        if (hadRec || tk != null) stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Cuộc họp kết thúc (kể cả bấm Kết thúc trên thông báo): ghép các đoạn, lưu vào Đã lưu rồi xếp lượt gửi. */
    private fun chotBuoi(tk: String, giay: Int, danhDau: String, doanCuoi: String) {
        val st = com.drtamphuc.aiteam.os.lesson.LessonStore
        val m = runCatching { st.get(this, tk) }.getOrNull() ?: return
        val dangLuu = m.copy(ketThuc = true, dur = giay)
        st.save(this, dangLuu)
        st.datDangHoc(this, null)
        val app = application as OsApp
        CoroutineScope(Dispatchers.IO).launch { luuBuoi(app, dangLuu, danhDau) }
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Đang ghi âm", NotificationManager.IMPORTANCE_LOW))
        }
        // Cuộc họp mở lại đúng màn Cuộc họp (PDF, ghi chú đang làm dở được khôi phục ở đó).
        val buoiHoc = title.startsWith("Cuộc họp") || title.startsWith("Buổi học")
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, OsActivity::class.java).setData(Uri.parse(if (buoiHoc) "aiteam://os/buoi-hoc" else "aiteam://os/record")),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val s = mutable.value
        fun action(a: String, code: Int) = PendingIntent.getService(
            this, code, Intent(this, RecorderService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.lu_mic)
            .setOngoing(true).setContentIntent(open).setOnlyAlertOnce(true)
        if (s?.paused == true) b.setContentTitle("Tạm dừng: $title").setContentText("Chạm Tiếp tục để ghi tiếp").setUsesChronometer(false)
        else b.setContentTitle("Đang ghi âm: $title").setUsesChronometer(true)
            .setWhen(System.currentTimeMillis() - (s?.giay() ?: 0) * 1000L)
        b.addAction(0, "Đánh dấu", action(MARK, 2))
        if (Build.VERSION.SDK_INT >= 24) b.addAction(0, if (s?.paused == true) "Tiếp tục" else "Tạm dừng", action(if (s?.paused == true) RESUME else PAUSE, 4))
        return b.addAction(0, "Kết thúc", action(STOP, 3)).build()
    }

    companion object {
        private const val CHANNEL = "recording"
        private const val ID = 4202
        private const val START = "start"
        private const val MARK = "mark"
        private const val STOP = "stop"
        private const val PAUSE = "pause"
        private const val RESUME = "resume"
        private const val TITLE = "title"
        /** Mỗi đoạn ghi 3 phút: app bị tắt đột ngột thì chỉ mất tối đa ngần ấy. */
        private const val DOAN_GIAY = 180

        private val mutable = MutableStateFlow<State?>(null)
        val state = mutable.asStateFlow()
        val level = MutableStateFlow(0f)
        val failure = MutableStateFlow<String?>(null)
        /** Cảnh báo chất lượng thu đang có (tiếng nhỏ, phòng ồn); null = ổn. */
        val canh = MutableStateFlow<DoMic.Canh?>(null)

        /** Ghép bản ghi của buổi đã đóng và đưa vào danh sách ghi âm để còn nghe, gửi đi. */
        suspend fun luuBuoi(app: OsApp, m: com.drtamphuc.aiteam.os.lesson.LessonStore.Meta, danhDau: String) {
            val st = com.drtamphuc.aiteam.os.lesson.LessonStore
            val thuMuc = app.repository.recordingFile("x").parentFile!!
            val xong = st.chot(st.get(app, m.token) ?: m, thuMuc, com.drtamphuc.aiteam.os.lesson.ChepLoi::ghep)
            val cu = st.get(app, m.token) ?: return
            // Gửi cuốn chiếu: chốt tổng số đoạn để máy chủ biết đã đủ chưa (thiếu thì app tự gửi cả tệp).
            val tong = cu.phien?.let { GuiDoan.tong(app, it) } ?: 0
            val moi = cu.copy(audio = xong.audio, doan = emptyList(), done = false, noteId = null, ketThuc = true, tongDoan = tong)
            st.save(app, moi)
            m.audio?.takeIf { it != moi.audio }?.let { app.repository.dao.dropRecording(it) }
            moi.audio?.let { app.repository.dao.put(Recording(it, moi.title, moi.t0, moi.dur, danhDau)) }
            SyncWorker.soon(app)
            runCatching { com.drtamphuc.aiteam.os.util.SaoLuu.tuDong(app) }
        }

        fun start(context: Context, title: String) = ContextCompat.startForegroundService(
            context, Intent(context, RecorderService::class.java).setAction(START).putExtra(TITLE, title),
        )

        fun mark(context: Context) {
            context.startService(Intent(context, RecorderService::class.java).setAction(MARK))
        }

        fun pause(context: Context, dung: Boolean) {
            context.startService(Intent(context, RecorderService::class.java).setAction(if (dung) PAUSE else RESUME))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RecorderService::class.java).setAction(STOP))
        }
    }
}
