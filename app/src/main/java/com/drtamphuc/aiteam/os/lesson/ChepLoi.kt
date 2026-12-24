package com.drtamphuc.aiteam.os.lesson

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Base64
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.ai.Providers
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer

/**
 * Chuyển bản ghi âm cuộc họp thành văn bản bằng khóa AI của chính người dùng (OpenAI Whisper hoặc Gemini).
 * Bản ghi dài được cắt thành đoạn 15 phút (cắt trên luồng nén, không mã hoá lại) để vừa giới hạn tệp của hãng.
 */
object ChepLoi {
    const val DOAN_GIAY = 15 * 60

    /** Hãng chép lời được: ưu tiên Whisper (OpenAI), rồi Gemini. null nếu chưa nối hãng nào nghe được âm thanh. */
    fun nhaChep(c: Context): Providers.Nha? =
        listOf(Providers.Nha.OPENAI, Providers.Nha.GEMINI).firstOrNull { KeyVault.khoa(c, it) != null }

    /** Cắt tệp m4a thành các đoạn [giay] giây, trả về danh sách (tệp, giây bắt đầu). */
    fun cat(nguon: File, thuMuc: File, giay: Int = DOAN_GIAY): List<Pair<File, Int>> {
        thuMuc.mkdirs()
        val ex = MediaExtractor(); ex.setDataSource(nguon.absolutePath)
        val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            ?: run { ex.release(); error("Tệp không có âm thanh") }
        ex.selectTrack(track)
        val fmt = ex.getTrackFormat(track)
        val buf = ByteBuffer.allocate(1 shl 20)
        val info = MediaCodec.BufferInfo()
        val kq = mutableListOf<Pair<File, Int>>()
        var muxer: MediaMuxer? = null; var tIdx = 0; var batDau = 0L; var so = 0
        try {
            while (true) {
                val n = ex.readSampleData(buf, 0); if (n < 0) break
                val t = ex.sampleTime
                if (muxer == null || t - batDau >= giay * 1_000_000L) {
                    muxer?.let { it.stop(); it.release() }
                    val f = File(thuMuc, "doan-$so.m4a"); so++
                    muxer = MediaMuxer(f.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                    tIdx = muxer.addTrack(fmt); muxer.start(); batDau = t
                    kq += f to (t / 1_000_000L).toInt()
                }
                info.set(0, n, t - batDau, if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                muxer!!.writeSampleData(tIdx, buf, info)
                ex.advance()
            }
        } finally { runCatching { muxer?.stop(); muxer?.release() }; ex.release() }
        return kq
    }

    /** Nối nhiều đoạn m4a cùng định dạng thành một tệp (chép luồng nén, không mã hoá lại). Đoạn hỏng thì bỏ qua. */
    fun ghep(nguon: List<File>, dich: File): Boolean {
        val muxer = MediaMuxer(dich.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val buf = ByteBuffer.allocate(1 shl 20)
        val info = MediaCodec.BufferInfo()
        var track = -1
        var goc = 0L
        var cuoi = -1L
        try {
            for (f in nguon) {
                val ex = MediaExtractor()
                try {
                    if (runCatching { ex.setDataSource(f.absolutePath) }.isFailure) continue
                    val t = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: continue
                    ex.selectTrack(t)
                    if (track < 0) { track = muxer.addTrack(ex.getTrackFormat(t)); muxer.start() }
                    while (true) {
                        val n = ex.readSampleData(buf, 0); if (n < 0) break
                        val luc = maxOf(goc + ex.sampleTime, cuoi + 1)
                        info.set(0, n, luc, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                        muxer.writeSampleData(track, buf, info)
                        cuoi = luc
                        ex.advance()
                    }
                    goc = cuoi + 23_220 // một khung AAC 1024 mẫu ở 44,1 kHz
                } finally { ex.release() }
            }
        } finally { runCatching { muxer.stop() }; runCatching { muxer.release() } }
        return cuoi >= 0
    }

    private fun goi(url: String, header: Map<String, String>, viet: (java.io.OutputStream) -> Unit): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 15_000; c.readTimeout = 300_000; c.doOutput = true
            header.forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.outputStream.use(viet)
            val code = c.responseCode
            val body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code == 401 || code == 403) error("Khóa API bị từ chối (mã $code)")
            if (code >= 400) error("Hãng AI trả mã $code: " + body.take(200))
            return body
        } finally { c.disconnect() }
    }

    private fun whisper(f: File, khoa: String): String {
        val ranh = "----paos" + System.nanoTime()
        return goi("https://api.openai.com/v1/audio/transcriptions", mapOf("Authorization" to "Bearer $khoa", "Content-Type" to "multipart/form-data; boundary=$ranh")) { o ->
            fun truong(ten: String, gt: String) = o.write("--$ranh\r\nContent-Disposition: form-data; name=\"$ten\"\r\n\r\n$gt\r\n".toByteArray())
            truong("model", "whisper-1"); truong("language", "vi"); truong("response_format", "text")
            truong("prompt", "Bài giảng y khoa tiếng Việt, có thuật ngữ y học cổ truyền và tiếng Anh.")
            o.write("--$ranh\r\nContent-Disposition: form-data; name=\"file\"; filename=\"${f.name}\"\r\nContent-Type: audio/mp4\r\n\r\n".toByteArray())
            f.inputStream().use { it.copyTo(o) }
            o.write("\r\n--$ranh--\r\n".toByteArray())
        }.trim()
    }

    private fun gemini(f: File, khoa: String, model: String): String {
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray()
            .put(JSONObject().put("text", "Chép lại nguyên văn lời nói trong đoạn ghi âm bài giảng tiếng Việt này. Chỉ trả về văn bản chép, chia đoạn hợp lý, giữ thuật ngữ y khoa; không tóm tắt, không thêm lời bình."))
            .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "audio/mp4").put("data", Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)))))))
        val r = goi("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$khoa", mapOf("Content-Type" to "application/json")) { it.write(body.toString().toByteArray()) }
        val parts = JSONObject(r).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }.trim()
    }

    /** Chép cả bản ghi; [tienDo] nhận (đoạn xong, tổng đoạn). Kết quả có mốc [mm:ss] đầu mỗi đoạn để nghe lại. */
    fun chep(c: Context, audio: File, tienDo: (Int, Int) -> Unit): String {
        val nha = nhaChep(c) ?: error("Chưa nối khóa OpenAI hoặc Gemini để chuyển giọng nói thành văn bản.")
        val khoa = KeyVault.khoa(c, nha)!!
        val tam = File(c.cacheDir, "chep-loi-" + System.currentTimeMillis())
        // Đoạn đã chép được giữ lại: mạng rớt ở đoạn cuối thì lần sau chỉ chép tiếp phần còn thiếu, không tốn lượt chép lại từ đầu.
        val nho = File(c.filesDir, "chep-loi/" + "${audio.name}-${audio.length()}-$DOAN_GIAY".replace(Regex("[^A-Za-z0-9._-]"), "_"))
        nho.parentFile?.listFiles()?.filter { it != nho && System.currentTimeMillis() - it.lastModified() > 14 * 86_400_000L }?.forEach { it.deleteRecursively() }
        try {
            val doan = cat(audio, tam)
            tienDo(0, doan.size)
            val chu = tungDoan(doan.size, nho, { tienDo(it, doan.size) }) { i ->
                val goc = doan[i].first
                // Lọc ồn và nâng tiếng nhỏ trước khi gửi; lỗi thì chép bằng tệp gốc như cũ.
                val sach = AmThanh.lamSach(goc, File(tam, "sach-$i.m4a"))
                val f = sach ?: goc
                LocAoGiac.loc(if (nha == Providers.Nha.OPENAI) whisper(f, khoa)
                else gemini(f, khoa, KeyVault.model(c, nha).takeIf { it.startsWith("gemini") } ?: Providers.Nha.GEMINI.modelMacDinh))
            }
            val kq = doan.mapIndexed { i, (_, s) -> "[${LessonStore.moc(s)}] ${chu[i]}" }.joinToString("\n\n")
            nho.deleteRecursively()
            return kq
        } finally { tam.deleteRecursively() }
    }

    /** Chép lần lượt [n] đoạn, mỗi đoạn thử tối đa 3 lần, xong đoạn nào ghi vào [nho] đoạn đó. Lỗi khóa API thì dừng ngay. */
    internal fun tungDoan(n: Int, nho: File, xong: (Int) -> Unit, nghi: (Long) -> Unit = { Thread.sleep(it) }, goi: (Int) -> String): List<String> {
        nho.mkdirs()
        return (0 until n).map { i ->
            val f = File(nho, "$i.txt")
            val chu = if (f.isFile) f.readText() else {
                var lan = 0
                var r: String? = null
                while (r == null) {
                    try { r = goi(i) } catch (e: Exception) {
                        val khoaHong = e.message.orEmpty().contains("bị từ chối")
                        if (khoaHong || ++lan >= 3) throw IllegalStateException(
                            (e.message ?: "mất kết nối") + (if (i > 0) ". Đã giữ $i/$n đoạn, bấm lại để chép tiếp" else ""), e)
                        nghi(2_000L * lan)
                    }
                }
                File(nho, "$i.tmp").let { t -> t.writeText(r); t.renameTo(f) }
                r
            }
            xong(i + 1)
            chu
        }
    }

    /** Lời nhờ AI phân tích ý chính từ lời chép + mốc + ghi chú. */
    fun loiPhanTich(m: LessonStore.Meta, loiChep: String, ghiTrenPdf: String): String = TomTatHoc.loi(m, loiChep, ghiTrenPdf)
}
