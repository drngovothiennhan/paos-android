package com.drtamphuc.aiteam.os.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Bộ chạy gói mô hình riêng của app (LiteRT-LM). Máy cao cấp thử GPU trước, không được thì CPU; máy khác chạy CPU. */
/**
 * Việc đóng mô hình/cuộc trò chuyện chỉ được làm khi không có lượt sinh chữ nào đang chạy:
 * đóng giữa chừng là dùng bộ nhớ đã giải phóng trong thư viện gốc (liblitertlm_jni) và làm app sập.
 * Yêu cầu đến lúc đang bận thì được nhớ lại và làm ngay khi lượt cuối kết thúc.
 */
internal class DongHoan {
    private var dang = 0
    private val cho = LinkedHashMap<String, () -> Unit>()

    @Synchronized fun bat() { dang++ }

    fun xong() {
        val viec = synchronized(this) {
            if (dang > 0) dang--
            if (dang == 0) cho.values.toList().also { cho.clear() } else emptyList()
        }
        viec.forEach { it() }
    }

    /** Làm ngay nếu rảnh; bận thì để dành (cùng [ten] chỉ giữ một việc). */
    fun yeuCau(ten: String, viec: () -> Unit) {
        val ngay = synchronized(this) { if (dang == 0) true else { cho[ten] = viec; false } }
        if (ngay) viec()
    }

    @get:Synchronized val ban: Boolean get() = dang > 0
}

object LocalAi {
    private val cleanup = kotlinx.coroutines.CoroutineScope(Dispatchers.Default + kotlinx.coroutines.SupervisorJob())
    private val lock = Mutex()
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    /** Mô hình thứ hai để sẵn trong RAM (máy đủ bộ nhớ): đổi Brain ↔ Gemma không phải nạp lại. */
    private class May(val engine: Engine, val pack: ModelPack, val backend: String?)
    private var cho: May? = null
    @Volatile private var khongGiuHai = false

    /** Cuộc đã đọc trước lời nhắc, chưa ai dùng. Chỉ dùng khi lời nhắc trùng từng chữ, nên không lẫn ngữ cảnh giữa các nguồn gọi. */
    private data class Khoa(val pack: ModelPack, val system: String, val noThink: Boolean)
    private var am: Khoa? = null
    private var amNgay: java.time.LocalDate? = null
    private var henNha: kotlinx.coroutines.Job? = null

    /** Bộ định tuyến ở ngăn riêng: hỏi nó không làm mất lời nhắc đã đọc sẵn của lite/Pro. */
    @Volatile private var dt: Engine? = null

    private fun dongDt() { runCatching { dt?.close() }; dt = null }

    /** Nạp bộ định tuyến ở nền nếu máy còn đủ bộ nhớ. */
    fun napDinhTuyen(context: Context) {
        val app = context.applicationContext
        if (dt != null || !ModelPack.installed(app, ModelPack.PAOS)) return
        cleanup.launch {
            lock.withLock {
                val m = GiuMoHinh.boNho(app)
                if (dt != null || !GiuMoHinh.giuDinhTuyen(m.availMem, m.lowMemory, engine != null)) return@withLock
                val t0 = android.os.SystemClock.elapsedRealtime()
                var e: Engine? = null
                try {
                    e = Engine(EngineConfig(modelPath = ModelPack.model(app, ModelPack.PAOS).absolutePath, backend = Backend.CPU(), cacheDir = app.cacheDir.absolutePath))
                    e.initialize(); dt = e
                    android.util.Log.i("PaosLocalAi", "dinhTuyen nap ${android.os.SystemClock.elapsedRealtime() - t0}ms")
                } catch (t: Throwable) {
                    runCatching { e?.close() }
                    android.util.Log.w("PaosLocalAi", "dinhTuyen loi: ${t.message}")
                }
            }
            henTraNeuNen()
        }
    }

    /**
     * Hỏi bộ định tuyến, chờ tối đa [hanMs]. Quá hạn thì trả null nhưng vẫn để lượt đó chạy hết ở nền:
     * đóng giữa chừng là dùng bộ nhớ đã giải phóng trong thư viện gốc và làm app sập.
     */
    suspend fun dinhTuyen(text: String, hanMs: Long): String? {
        if (dt == null) return null
        val kq = kotlinx.coroutines.CompletableDeferred<String?>()
        cleanup.launch {
            if (!lock.tryLock()) { kq.complete(null); return@launch }
            try {
                val e = dt ?: return@launch
                val t0 = android.os.SystemClock.elapsedRealtime()
                val c = moCuoc(e, ModelBench.DEFAULT_SYSTEM, noThink = true, docTruoc = false)
                val sb = StringBuilder()
                try { c.sendMessageAsync(text).collect { sb.append(it.toString()) } } finally { runCatching { c.close() } }
                android.util.Log.i("PaosLocalAi", "dinhTuyen ${android.os.SystemClock.elapsedRealtime() - t0}ms")
                kq.complete(Prompt.clean(sb.toString()))
            } catch (t: Throwable) {
                android.util.Log.w("PaosLocalAi", "dinhTuyen hoi loi: ${t.message}")
            } finally { lock.unlock(); kq.complete(null) }
        }
        return kotlinx.coroutines.withTimeoutOrNull(hanMs) { kq.await() }
    }

    private val gpuFailedPacks = ConcurrentHashMap.newKeySet<String>()

    /** "GPU" hoặc "CPU" sau khi nạp; null khi chưa nạp. */
    @Volatile var backend: String? = null
        private set

    val loaded: Boolean get() = engine != null

    /** Tương thích với báo cáo kiểm mô hình cũ; backend thực tế được chọn theo từng gói. */
    val preferCpu: Boolean get() = backend != "GPU"

    /** Gói đang nạp trong RAM. */
    @Volatile var pack: ModelPack? = null
        private set

    private suspend fun ensureLocked(context: Context, want: ModelPack): Engine {
        val dang = engine?.let { e -> pack?.let { May(e, it, backend) } }
        if (dang != null && dang.pack != want) {
            dongCuocNgay()
            val san = cho
            if (san?.pack == want) {
                engine = san.engine; pack = san.pack; backend = san.backend; cho = dang
                return san.engine
            }
            val m = GiuMoHinh.boNho(context)
            if (!khongGiuHai && GiuMoHinh.giuHai(want.modelBytes, m.availMem, m.totalMem, m.lowMemory)) {
                dongCho(); cho = dang; engine = null; pack = null; backend = null
            } else closeAll()
        }
        engine?.let { return it }
        return withContext(Dispatchers.Default) {
            val path = ModelPack.model(context, want).absolutePath
            val cache = context.cacheDir.absolutePath
            val yeu = !com.drtamphuc.aiteam.os.device.Hardware.aiGate(context).ok
            val attempts = backendPlan(want.id, !yeu, want.id in gpuFailedPacks || context.getSharedPreferences("paos_backend",0).getBoolean(want.id,false))
            var last: Throwable? = null
            val hang = ArrayDeque(attempts)
            while (hang.isNotEmpty()) {
                val name = hang.removeFirst()
                var e: Engine? = null
                try {
                    val b = if (name == "GPU") Backend.GPU() else Backend.CPU()
                    e = Engine(EngineConfig(modelPath = path, backend = b, cacheDir = cache))
                    e.initialize()
                    engine = e
                    pack = want
                    backend = name
                    return@withContext e
                } catch (t: Throwable) {
                    runCatching { e?.close() }
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    // Có thể chỉ vì hai mô hình chật bộ nhớ: trả mô hình để sẵn rồi thử lại, đừng vội kết luận GPU hỏng.
                    if (dt != null) { dongDt(); hang.addFirst(name); last = t; continue }
                    if (cho != null) { khongGiuHai = true; dongCho(); hang.addFirst(name); last = t; continue }
                    if (name == "GPU") {
                        gpuFailedPacks += want.id
                        context.getSharedPreferences("paos_backend",0).edit().putBoolean(want.id,true).apply()
                    }
                    last = t
                }
            }
            throw IllegalStateException("Không nạp được mô hình: ${last?.message}", last)
        }
    }

    /**
     * Gửi một câu; trả về dòng chữ tăng dần. [system] chỉ dùng khi mở cuộc mới.
     * Toàn bộ lượt suy luận được tuần tự hoá trong [lock] để không bao giờ đụng JNI khi gọi song song hoặc đóng cuộc.
     */
    suspend fun ask(context: Context, want: ModelPack, text: String, system: String, noThink: Boolean = false): Flow<String> = flow {
        try { lock.withLock {
                // Mỗi yêu cầu nhận lịch sử tường minh. Chỉ dùng lại cuộc đã đọc trước đúng lời nhắc này và chưa ai hỏi.
                henNha?.cancel()
                val t0 = android.os.SystemClock.elapsedRealtime()
                val nong = conversation != null && pack == want && am == Khoa(want, system, noThink)
                if (!nong) dongCuocNgay()
                am = null
                val nap = pack != want && cho?.pack != want
                var e = ensureLocked(context, want)
                suspend fun runOnce() {
                    val c = conversation ?: moCuoc(e, system, noThink, docTruoc = false).also { conversation = it }
                    val sb = StringBuilder()
                    var vong = false
                    try { c.sendMessageAsync(text).collect {
                        if (vong) return@collect
                        if (sb.isEmpty()) android.util.Log.i("PaosLocalAi", "${want.id} ${backend} nong=$nong nap=$nap chuDau=${android.os.SystemClock.elapsedRealtime() - t0}ms")
                        sb.append(it.toString())
                        val gon = LocTrung.catVong(sb.toString())
                        emit(gon ?: sb.toString())
                        // Chỉ xin dừng rồi đợi thư viện tự kết thúc; đóng cuộc giữa chừng làm app sập.
                        if (gon != null) { vong = true; android.util.Log.i("PaosLocalAi", "${want.id} dung vi lap"); c.cancelProcess() }
                    } } catch (t: Throwable) {
                        if (!vong) throw t
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    }
                }
                try {
                    runOnce()
                } catch (t: Throwable) {
                    val msg = t.message.orEmpty()
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    if (backend == "GPU") {
                        if (cho != null) khongGiuHai = true else {
                            gpuFailedPacks += want.id
                            context.getSharedPreferences("paos_backend",0).edit().putBoolean(want.id,true).apply()
                        }
                        closeAll()
                        e = ensureLocked(context,want)
                        runOnce()
                    } else if ((msg.contains("not prefilled", ignoreCase = true) || msg.contains("Status Code: 13"))) {
                        dongCuocNgay()
                        runOnce()
                    } else throw t
                }
        } } finally { henTraNeuNen() }
    }.flowOn(Dispatchers.Default)

    /**
     * Việc chạy khi không có màn PAOS nào mở (tự học lúc sạc, sửa chữ từ app khác): Android không báo "vào nền" nên phải tự hẹn trả.
     * Đo 24/12: thiếu chỗ này, máy khoá màn vẫn mất 2,5 GB tới lần mở app sau.
     */
    private fun henTraNeuNen(sau: Long = GiuMoHinh.GIU_NEN_MS) {
        if (!GiuMoHinh.phaiHen(com.drtamphuc.aiteam.os.ThongBaoDedup.appDangMo, engine != null || cho != null || dt != null)) return
        henNha?.cancel()
        henNha = cleanup.launch { kotlinx.coroutines.delay(sau); if (!com.drtamphuc.aiteam.os.ThongBaoDedup.appDangMo) release() }
    }
    /** Xong hẳn việc nền: trả bộ nhớ ngay, trừ khi người dùng vừa mở app. */
    fun xongViecNen() = henTraNeuNen(0)
    /** Màn PAOS vừa khuất. Không dựa vào Android báo, vì bóng chat còn trên màn thì Android không báo. */
    fun roiApp() = henTraNeuNen()

    private fun moCuoc(e: Engine, system: String, noThink: Boolean, docTruoc: Boolean): Conversation = e.createConversation(
        // Qwen3 mặc định bật "suy nghĩ" (chậm gấp ~10 lần, đổi kết quả định tuyến); bản huấn luyện PAOS cần tắt.
        ConversationConfig(
            systemInstruction = Contents.of(system),
            extraContext = if (noThink) mapOf("enable_thinking" to false) else emptyMap(),
            prefillPrefaceOnInit = docTruoc,
        ),
    )

    /**
     * Đọc trước lời nhắc [system] lúc máy rảnh để câu hỏi sau chỉ còn phải đọc chính câu hỏi.
     * Đoán trật thì câu sau chạy như thường. Không đẩy mô hình đang dùng ra khỏi bộ nhớ, không chen khi đang trả lời.
     */
    fun amSan(context: Context, system: String, want: ModelPack = ModelPack.BRAIN, noThink: Boolean = true) {
        val app = context.applicationContext
        if (!napSanBat(app) || !ModelPack.installed(app, want)) return
        cleanup.launch {
            if (!lock.tryLock()) return@launch
            try {
                val k = Khoa(want, system, noThink)
                if (am == k && conversation != null) return@launch
                if (engine != null && pack != want && cho?.pack != want) return@launch
                dongCuocNgay()
                val e = ensureLocked(app, want)
                val t0 = android.os.SystemClock.elapsedRealtime()
                conversation = moCuoc(e, system, noThink, docTruoc = true)
                am = k; amNgay = java.time.LocalDate.now()
                android.util.Log.i("PaosLocalAi", "docTruoc ${want.id} ${android.os.SystemClock.elapsedRealtime() - t0}ms")
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                android.util.Log.w("PaosLocalAi", "docTruoc loi: ${t.message}")
            } finally { lock.unlock(); henTraNeuNen() }
        }
    }

    fun stop() {
        runCatching { conversation?.cancelProcess() }
    }

    /**
     * Đọc chữ tiếng Việt trong ảnh trực tiếp trên máy bằng Gemma 4 E2B Vision (LiteRT-LM multimodal).
     * Trả về Pair(text, elapsedMs) hoặc ném lỗi nếu mô hình/vision backend không chạy được.
     */
    suspend fun ocrGemmaVision(context: Context, jpegBytes: ByteArray): Pair<String, Long> = hinhGemma(context, jpegBytes, "Bạn là bộ OCR chính xác. Chỉ chép nguyên văn toàn bộ chữ tiếng Việt có dấu nhìn thấy trong ảnh, giữ nguyên xuống dòng, không giải thích thêm.", "Đọc nguyên văn toàn bộ chữ tiếng Việt trong ảnh này.")

    /** Xem một ảnh ngay trên máy theo lời dặn [system] và câu [hoi]. */
    suspend fun hinhGemma(context: Context, jpegBytes: ByteArray, system: String, hoi: String): Pair<String, Long> = withContext(Dispatchers.Default) {
        val t0 = System.currentTimeMillis()
        lock.withLock {
            dongCuocNgay()
            closeAll()
            dongDt()
            val want = ModelPack.PRO
            require(ModelPack.installed(context, want)) { "Chưa tải PAOS Brain Pro trên máy" }
            val path = ModelPack.model(context, want).absolutePath
            val cache = context.cacheDir.absolutePath
            var visEngine: Engine? = null
            var lastErr: Throwable? = null
            for (useGpu in listOf(true, false)) {
                try {
                    val b = if (useGpu) Backend.GPU() else Backend.CPU()
                    val e = Engine(
                        EngineConfig(
                            modelPath = path,
                            backend = b,
                            visionBackend = b,
                            maxNumImages = 1,
                            cacheDir = cache,
                        ),
                    )
                    e.initialize()
                    visEngine = e
                    break
                } catch (t: Throwable) {
                    lastErr = t
                }
            }
            val e = visEngine ?: throw IllegalStateException("PAOS Brain Pro chưa đọc được ảnh: ${lastErr?.message}", lastErr)
            try {
                val c = e.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(system),
                    ),
                )
                try {
                    val sb = StringBuilder()
                    val contents = Contents.of(
                        listOf(
                            com.google.ai.edge.litertlm.Content.ImageBytes(jpegBytes),
                            com.google.ai.edge.litertlm.Content.Text(hoi),
                        ),
                    )
                    c.sendMessageAsync(contents).collect { sb.append(it.toString()) }
                    sb.toString().trim() to (System.currentTimeMillis() - t0)
                } finally {
                    runCatching { c.close() }
                }
            } finally {
                runCatching { e.close() }
            }
        }
    }

    private fun serialized(action: () -> Unit) {
        cleanup.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { lock.withLock { action() } }
    }

    /** Bỏ cuộc đã dùng; cuộc mới chỉ đọc trước lời nhắc thì giữ, vì chưa có câu hỏi nào trong đó. */
    fun newConversation() = serialized { if (am == null) dongCuocNgay() }

    private fun dongCuocNgay() {
        runCatching { conversation?.close() }
        conversation = null
        am = null
    }

    private fun dongCho() {
        runCatching { cho?.engine?.close() }
        cho = null
    }

    /** Gói này đang nằm trong RAM (đang dùng hoặc để sẵn): phải nhả trước khi xoá hay thay tệp. */
    fun dangGiu(p: ModelPack): Boolean = pack == p || cho?.pack == p || (p == ModelPack.PAOS && dt != null)

    /** Tuỳ chọn "Nạp sẵn AI khi mở app": mặc định bật trên máy đủ mạnh. */
    fun napSanBat(context: Context): Boolean = context.getSharedPreferences("paos_backend", 0)
        .getBoolean("nap_san", com.drtamphuc.aiteam.os.device.Hardware.aiGate(context).ok)
    fun datNapSan(context: Context, bat: Boolean) {
        context.getSharedPreferences("paos_backend", 0).edit().putBoolean("nap_san", bat).apply()
        if (bat) napSan(context) else release()
    }

    /** Nạp PAOS Brain lite vào RAM ở nền để câu hỏi đầu không phải chờ. Không làm gì khi đã nạp hay chưa cài. */
    fun napSan(context: Context, want: ModelPack = ModelPack.naoLenh(context)) {
        henNha?.cancel()
        val nay = java.time.LocalDate.now()
        if (am != null && amNgay == nay) return
        amSan(context, com.drtamphuc.aiteam.os.brain.TroLyBrain.heThong(nay, ai = want == ModelPack.PRO), want)
    }

    /** App vào nền: giữ, hẹn giờ trả, hay trả ngay tuỳ bộ nhớ máy (xem [GiuMoHinh]). */
    fun vaoNen(context: Context, muc: Int) {
        val m = GiuMoHinh.boNho(context)
        when (GiuMoHinh.vaoNen(napSanBat(context), muc, m.availMem, m.totalMem, m.lowMemory)) {
            GiuMoHinh.Nen.GIU -> Unit
            GiuMoHinh.Nen.NHA -> { henNha?.cancel(); release() }
            GiuMoHinh.Nen.HEN -> henTraNeuNen()
        }
    }

    /** Trả RAM/GPU cho máy khi app vào nền lâu hoặc khi xoá mô hình. */
    fun release() = serialized { closeAll(); dongDt() }

    private fun closeAll() {
        dongCuocNgay()
        dongCho()
        runCatching { engine?.close() }
        engine = null
        backend = null
        pack = null

    }

    private fun backendPlan(modelId: String, hardwareOk: Boolean, gpuFailed: Boolean): List<String> =
        if (modelId == ModelPack.PRO.id && hardwareOk && !gpuFailed) listOf("GPU", "CPU") else listOf("CPU")

    internal fun backendPlanForTest(modelId: String, hardwareOk: Boolean, gpuFailed: Boolean): List<String> =
        backendPlan(modelId, hardwareOk, gpuFailed)
}
