package com.drtamphuc.aiteam.os.ai

import android.content.Context
import android.os.Build
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.ota.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.lastOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Bộ test AI local trên máy: chạy cùng một bộ câu mẫu (tải từ máy chủ, /api/mo-hinh/bo-test) qua từng mô hình
 * đang có (Gemini Nano, Qwen3 0.6B gốc, bộ não PAOS, Gemma 4), chấm đúng/sai, đo thời gian và gửi kết quả về máy chủ
 * (/api/mo-hinh/ket-qua-thu) để so sánh và cải tiến huấn luyện. Bộ câu có thể đổi trên máy chủ mà không cần cập nhật app.
 */
object ModelBench {
    val LABELS = listOf("chu_noi_bo", "claude", "codex", "copilot", "antigravity")
    const val DEFAULT_SYSTEM = "Chọn một nhãn định tuyến cho lệnh: chu_noi_bo, claude, codex, copilot, antigravity."
    /** Các bộ câu có trên máy chủ (bo-test/<khoa>.jsonl). */
    enum class TestSet(val key: String, val label: String) {
        THAT("dinh-tuyen", "38 câu thật"),
        NHANH("dinh-tuyen-v2-nhanh", "100 câu nhanh"),
        DAY_DU("dinh-tuyen-v2", "521 câu đầy đủ"),
    }
    @Volatile var set = TestSet.THAT
    /** Lời nhắc dài có định nghĩa nhãn, dùng cho mô hình chưa huấn luyện (Nano, Qwen3 gốc, Gemma). */
    const val LONG_SYSTEM = "Bạn là bộ định tuyến của đội AI. Đọc lệnh và chọn đúng MỘT nhãn. Chỉ trả về nhãn (một từ), không giải thích.\nNhãn:\n" +
        "chu_noi_bo = việc chữ thuần, không cần công cụ, không cần mạng: dịch, tóm tắt đoạn ngắn, viết lại, sửa chính tả, viết nháp ngắn, hỏi kiến thức chung.\n" +
        "claude = cần đọc/gửi mail, lịch, Drive, tài khoản, điện thoại; y khoa, YHCT, công văn, tờ trình, kế hoạch; việc nhiều bước, lớn, cần suy luận sâu.\n" +
        "codex = viết/chạy code, script Python, tạo hoặc sửa file Word, Excel, PowerPoint, PDF, bảng tính.\n" +
        "copilot = rà soát code, sửa lỗi, kiểm tra website, log, hệ thống kỹ thuật.\n" +
        "antigravity = phân tích ảnh, giao diện/web/frontend, tra cứu web sâu."
    /** Chờ luồng native của LiteRT-LM trả xong trước khi đóng cuộc hội thoại / mô hình (đóng sớm làm app sập). */
    private const val SETTLE_MS = 300L
    // Chỉ giữ chỗ cho một đợt đo. LocalAi tuần tự hoá mọi thao tác JNI.
    private val measuring = AtomicBoolean()
    val running get() = measuring.get()
    private fun prefs(c: Context) = c.getSharedPreferences("ai_bench", Context.MODE_PRIVATE)

    /** Lần chạy trước bị sập giữa chừng (tiến trình chết): báo về máy chủ biết sập ở mô hình/câu nào. */
    fun reportCrashIfAny(context: Context) {
        if (running) return
        val m = prefs(context).getString("dang_chay", null) ?: return
        prefs(context).edit().remove("dang_chay").apply()
        com.drtamphuc.aiteam.os.Report.send(context, "bo-test-sap", "Ứng dụng bị sập khi chạy bộ test: $m")
    }

    data class Item(val id: String, val system: String, val systemDai: String, val user: String, val nhan: String, val dang: String = "")
    data class Row(val id: String, val nhan: String, val doan: String, val ms: Long, val tho: String, val dang: String = "")
    /** [pack] null = Gemini Nano của Android. */
    data class Eng(val key: String, val ten: String, val pack: ModelPack?)
    data class Result(val eng: Eng, val backend: String, val rows: List<Row>) {
        val dung get() = rows.count { it.nhan == it.doan }
        val msTB get() = if (rows.isEmpty()) 0L else rows.sumOf { it.ms } / rows.size
    }

    suspend fun engines(context: Context): List<Eng> {
        val list = mutableListOf<Eng>()
        if (SystemAi.status() == SystemAi.Status.AVAILABLE) list += Eng("nano", "Gemini Nano (Android)", null)
        ModelPack.entries.filter { ModelPack.installed(context, it) }.forEach { list += Eng(it.id, ModelPack.tenBan(context, it), it) }
        return list
    }

    /** Bộ câu: lấy từ máy chủ khi đã ghép (bản mới nhất); chưa ghép hoặc lỗi mạng thì dùng bộ đóng sẵn trong app
     *  (bộ 38 câu thật là lệnh thật của chủ nên không đóng sẵn, thay bằng bộ 100 câu). */
    suspend fun loadSet(context: Context): List<Item> = withContext(Dispatchers.IO) {
        val tuMay = runCatching {
            if (!com.drtamphuc.aiteam.WidgetApiClient.canCall(context.applicationContext)) error("chưa ghép")
            Api(context).get("/api/mo-hinh/bo-test?bo=${set.key}")
        }.getOrNull()
        val text = tuMay ?: run {
            val ten = if (set == TestSet.THAT) TestSet.NHANH.key else set.key
            context.assets.open("bo-test/$ten.jsonl").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
        text.lineSequence().filter { it.isNotBlank() }.map {
            val j = JSONObject(it)
            Item(j.getString("id"), j.optString("system", DEFAULT_SYSTEM), j.optString("systemDai", LONG_SYSTEM), j.getString("user"), j.getString("nhan"), j.optString("dang"))
        }.toList()
    }

    fun ketQuaThuDinhTuyen(out: String): String = when (val nhan = predict(out)) {
        "codex" -> "Đạt · chọn Codex cho yêu cầu viết mã Python."
        "?" -> "Chưa đạt · không nhận được nhãn định tuyến."
        else -> "Chưa đạt · chọn $nhan cho yêu cầu viết mã Python, cần Codex."
    }

    /** Nhãn đầu tiên xuất hiện trong câu trả lời; "?" nếu không có nhãn nào. */
    fun predict(text: String): String {
        val t = text.lowercase()
        return LABELS.map { it to t.indexOf(it) }.filter { it.second >= 0 }.minByOrNull { it.second }?.first ?: "?"
    }

    /** Một lượt hỏi độc lập (không giữ ngữ cảnh). Trả về câu trả lời đã bỏ phần suy nghĩ. */
    suspend fun ask(context: Context, eng: Eng, system: String, user: String): String = withTimeout(120_000) { askLocked(context, eng, system, user) }

    internal suspend fun askLocked(context: Context, eng: Eng, system: String, user: String): String {
        val app = context.applicationContext
        if (eng.pack == null) return Prompt.clean(SystemAi.ask(user, system).lastOrNull().orEmpty())
        LocalAi.newConversation()
        try { return Prompt.clean(LocalAi.ask(app, eng.pack, user, system, noThink = true).lastOrNull().orEmpty()) }
        finally { delay(SETTLE_MS); LocalAi.newConversation(); delay(SETTLE_MS) }
    }

    suspend fun run(context: Context, eng: Eng, items: List<Item>, onProgress: (Int, Int) -> Unit): Result {
        val rows = mutableListOf<Row>()
        check(measuring.compareAndSet(false,true)) { "Đang đo mô hình" }
        try {
            items.forEachIndexed { i, it ->
                onProgress(i, items.size)
                prefs(context).edit().putString("dang_chay", "${eng.key} câu ${i + 1}/${items.size} (${it.id}) '${it.user.take(40)}'").commit()
                val t0 = System.currentTimeMillis()
                val sys = if (eng.pack == ModelPack.PAOS) it.system else it.systemDai
                val raw = runCatching { ask(context, eng, sys, it.user) }.getOrElse { e -> "LỖI: ${e.message}" }
                rows += Row(it.id, it.nhan, predict(raw), System.currentTimeMillis() - t0, raw.take(80), it.dang)
            }
            onProgress(items.size, items.size)
            val backend = if (eng.pack == null) "NPU" else (LocalAi.backend ?: "?")
            if (eng.pack != null) { delay(SETTLE_MS); LocalAi.release(); delay(SETTLE_MS) }
            return Result(eng, backend, rows)
        } finally {
            prefs(context).edit().remove("dang_chay").commit()
            measuring.set(false)
        }
    }

    /** Lưu trên máy rồi gửi về máy chủ. Trả true nếu đã gửi. */
    suspend fun save(context: Context, results: List<Result>): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("may", Build.MODEL).put("hang", Build.MANUFACTURER).put("soc", Build.HARDWARE)
            .put("app", runCatching { Updater.installedVersion(context) }.getOrDefault("?"))
            .put("bo", set.key).put("cpuEp", LocalAi.preferCpu).put("suyNghi", false)
            .put("ket", JSONArray(results.map { r ->
                JSONObject().put("mo", r.eng.key).put("ten", r.eng.ten).put("backend", r.backend)
                    .put("dung", r.dung).put("tong", r.rows.size).put("msTB", r.msTB)
                    .put("chiTiet", JSONArray(r.rows.map { w ->
                        JSONObject().put("id", w.id).put("nhan", w.nhan).put("doan", w.doan).put("ms", w.ms).put("tho", w.tho).put("dang", w.dang)
                    }))
            }))
        runCatching {
            val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "PersonalAIOS/Tests").apply { mkdirs() }
            File(dir, "thu-${System.currentTimeMillis()}.json").writeText(body.toString(1))
        }
        // Chỉ gửi kết quả khi đã ghép máy chủ riêng; bản chuẩn giữ kết quả trong máy (thư mục PersonalAIOS/Tests).
        if (!com.drtamphuc.aiteam.WidgetApiClient.canCall(context.applicationContext)) return@withContext false
        runCatching { Api(context).post("/api/mo-hinh/ket-qua-thu", body).optBoolean("ok") }.getOrDefault(false)
    }

    fun report(r: Result): String {
        val tong = r.rows.size
        val head = "${r.eng.ten} (${r.backend}): ${r.dung}/$tong = ${if (tong > 0) "%.1f".format(r.dung * 100.0 / tong) else "0"}% · ${r.msTB} ms/lệnh"
        val doan = r.rows.groupingBy { it.doan }.eachCount().entries.sortedByDescending { it.value }.joinToString(", ") { "${it.key} ${it.value}" }
        val sai = r.rows.filter { it.nhan != it.doan }.take(6)
            .joinToString("\n") { "  ${it.id}: đúng ${it.nhan}, đoán ${it.doan}" }
        return "$head\n  Đoán: $doan" + if (sai.isEmpty()) "" else "\n$sai"
    }
}
