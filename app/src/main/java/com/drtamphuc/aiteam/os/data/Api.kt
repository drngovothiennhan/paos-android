package com.drtamphuc.aiteam.os.data

import android.content.Context
import com.drtamphuc.aiteam.WidgetApiClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Chưa đăng nhập (401/403). */
class NotSignedIn : IOException("Chưa đăng nhập máy chủ PAOS")

/** Máy chủ nhận được nhưng từ chối (khác lỗi mạng): thử lại y nguyên sẽ không khá hơn. */
class Rejected(message: String) : IOException(message)

/** Lời gọi tới lõi AI Team. Chạy trên luồng nền; dùng chung phiên đăng nhập với phần web. */
class Api(private val context: Context) {
    private fun open(path: String, method: String, readTimeoutMs: Int): HttpURLConnection {
        val c = URL(WidgetApiClient.getOrigin(context) + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 8_000
        c.readTimeout = readTimeoutMs
        c.instanceFollowRedirects = false
        WidgetApiClient.auth(context, c)
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("x-ai-team", "1")
        // Dấu app gốc: máy chủ nhận thao tác của sếp (duyệt lệnh) khi kèm phiên đăng nhập hoặc mã ghép đôi.
        c.setRequestProperty("X-Paos-App", "1")
        return c
    }

    private fun so(path: String, byte: Long) { NhatKyGui.viecCua(path)?.let { NhatKyGui.ghi("Máy chủ của bạn", it, byte) } }

    private fun read(c: HttpURLConnection): String {
        try {
            val code = c.responseCode
            if (code == 401 || code in 300..399) throw NotSignedIn()
            val stream = if (code < 400) c.inputStream else c.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code == 403) {
                // Máy chủ từ chối kèm lý do thì báo đúng lý do, không nói nhầm là chưa đăng nhập.
                val why = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
                throw if (why.isNotBlank()) Rejected(why) else NotSignedIn()
            }
            if (code >= 400) {
                val reason = runCatching { JSONObject(body).optString("error") }.getOrNull()
                val message = reason?.ifBlank { null } ?: body.take(160).ifBlank { "Máy chủ trả mã $code" }
                throw if (code < 500) Rejected(message) else IOException(message)
            }
            return body
        } finally {
            c.disconnect()
        }
    }

    fun get(path: String): String = read(open(path, "GET", 20_000))

    /** Tải tệp nhị phân (ảnh trong tài liệu). */
    fun getBytes(path: String): ByteArray {
        val c = open(path, "GET", 30_000)
        try {
            val code = c.responseCode
            if (code == 401 || code == 403 || code in 300..399) throw NotSignedIn()
            if (code >= 400) throw IOException("Máy chủ trả mã $code")
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }

    /** Gửi nguyên khối nhị phân (thay ảnh trong tài liệu). */
    fun postBytes(path: String, data: ByteArray): JSONObject {
        val c = open(path, "POST", 60_000)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/octet-stream")
        c.setFixedLengthStreamingMode(data.size)
        c.outputStream.use { it.write(data) }
        so(path, data.size.toLong())
        return JSONObject(read(c))
    }

    /** Tải tệp lên theo dòng (không nạp cả tệp vào bộ nhớ). */
    fun upload(path: String, input: java.io.InputStream): JSONObject {
        val c = open(path, "POST", 300_000)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/octet-stream")
        c.setChunkedStreamingMode(64 * 1024)
        val n = c.outputStream.use { out -> input.use { it.copyTo(out) } }
        so(path, n)
        return JSONObject(read(c))
    }

    fun getObject(path: String) = JSONObject(get(path))
    fun getArray(path: String) = JSONArray(get(path))

    fun post(path: String, body: JSONObject): JSONObject {
        val c = open(path, "POST", 60_000)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        val b = body.toString().toByteArray(Charsets.UTF_8)
        c.outputStream.use { it.write(b) }
        so(path, b.size.toLong())
        return JSONObject(read(c))
    }

    fun uploadMeeting(file: File, title: String, marks: String): JSONObject {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        val c = open("/api/ghi-chu/hop?dongY=1&duoi=m4a&ten=${enc(title)}&danhDau=${enc(marks)}", "POST", 300_000)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/octet-stream")
        c.setFixedLengthStreamingMode(file.length())
        c.outputStream.use { out -> file.inputStream().use { it.copyTo(out) } }
        so("/api/ghi-chu/hop", file.length())
        return JSONObject(read(c))
    }

    /**
     * Gửi tệp ghi âm lớn từng phần 512 KB, nối tiếp từ vị trí máy chủ đã có (mạng 4G yếu, đứt giữa chừng không phải gửi lại từ đầu).
     * Máy chủ cũ chưa hỗ trợ (404) thì gửi nguyên tệp như trước. Trả về ghi chú máy chủ tạo.
     */
    fun uploadMeetingTungPhan(file: File, ma: String, title: String, marks: String, phan: Int = 512 * 1024): JSONObject {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        val dau = try { getObject("/api/ghi-chu/phan?ma=${enc(ma)}") } catch (_: Rejected) { return uploadMeeting(file, title, marks) }
        if (dau.optBoolean("xong")) return JSONObject().put("id", dau.getString("id"))
        var co = dau.optLong("co", 0L)
        val tong = file.length()
        java.io.RandomAccessFile(file, "r").use { raf ->
            val b = ByteArray(phan)
            while (co < tong) {
                val n = minOf(phan.toLong(), tong - co).toInt()
                raf.seek(co); raf.readFully(b, 0, n)
                val c = open("/api/ghi-chu/phan?ma=${enc(ma)}&vt=$co", "POST", 120_000)
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/octet-stream")
                c.setFixedLengthStreamingMode(n)
                try {
                    c.outputStream.use { it.write(b, 0, n) }
                    co = JSONObject(read(c)).optLong("co", co + n)
                } catch (e: Rejected) {
                    // 409: lệch vị trí (lần trước đứt sau khi máy chủ đã nhận) → hỏi lại chỗ đang có rồi gửi tiếp.
                    val lai = getObject("/api/ghi-chu/phan?ma=${enc(ma)}")
                    if (lai.optBoolean("xong")) return JSONObject().put("id", lai.getString("id"))
                    val moi = lai.optLong("co", -1L)
                    if (moi < 0 || moi == co) throw e
                    co = moi
                }
            }
        }
        return post("/api/ghi-chu/hop-tu-phan", JSONObject().put("ma", ma).put("ten", title).put("dongY", true).put("duoi", "m4a")
            .put("danhDau", runCatching { JSONArray(marks) }.getOrDefault(JSONArray())))
    }

    /** Gửi một đoạn 3 phút vừa ghi xong (cuộc họp/buổi học đang diễn ra). Gửi lại đoạn đã có: máy chủ bỏ qua. */
    fun uploadDoan(file: File, phien: String, stt: Int, bd: Int, ten: String): JSONObject {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        val c = open("/api/ghi-chu/doan?phien=${enc(phien)}&stt=$stt&bd=$bd&duoi=m4a&ten=${enc(ten)}", "POST", 120_000)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/octet-stream")
        c.setFixedLengthStreamingMode(file.length())
        c.outputStream.use { out -> file.inputStream().use { it.copyTo(out) } }
        so("/api/ghi-chu/hop", file.length())
        return JSONObject(read(c))
    }

    /** Bấm Dừng: báo tổng số đoạn để máy chủ ghép biên bản từ các đoạn đã nhận. Trả mã ghi chú. */
    fun hopTuDoan(phien: String, tong: Int, ten: String, marks: String): String =
        post(
            "/api/ghi-chu/hop-tu-doan",
            JSONObject().put("phien", phien).put("tong", tong).put("ten", ten).put("dongY", true)
                .put("danhDau", runCatching { org.json.JSONArray(marks) }.getOrDefault(org.json.JSONArray())),
        ).getString("id")

    fun uploadPdf(file: File): JSONObject {
        val c = open("/api/buoi-hoc/pdf", "POST", 300_000)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/pdf")
        c.setFixedLengthStreamingMode(file.length())
        c.outputStream.use { out -> file.inputStream().use { it.copyTo(out) } }
        so("/api/ghi-chu/hop", file.length())
        return JSONObject(read(c))
    }

    /**
     * Kết nối SSE thật tới /api/events để nhận luồng chữ trực tiếp (job.live) thay cho polling chậm.
     * Dừng ngay khi [shouldStop] trả true hoặc khi luồng bị ngắt.
     */
    fun streamEvents(shouldStop: () -> Boolean, onEvent: (event: String, data: String) -> Unit) {
        val c = open("/api/events", "GET", 0)
        c.setRequestProperty("Accept", "text/event-stream")
        try {
            val code = c.responseCode
            if (code == 401 || code == 403 || code in 300..399) throw NotSignedIn()
            if (code >= 400) throw IOException("SSE mã $code")
            c.inputStream.bufferedReader(Charsets.UTF_8).use { br ->
                var ev = "message"
                val data = StringBuilder()
                while (!shouldStop() && !Thread.currentThread().isInterrupted) {
                    val line = br.readLine() ?: break
                    when {
                        line.startsWith("event:") -> ev = line.substring(6).trim()
                        line.startsWith("data:") -> {
                            if (data.isNotEmpty()) data.append('\n')
                            data.append(line.substring(5).trimStart())
                        }
                        line.isEmpty() -> {
                            if (data.isNotEmpty()) {
                                onEvent(ev, data.toString())
                                data.setLength(0)
                            }
                            ev = "message"
                        }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
    }

    fun noteQuery(id: String) = "/api/ghi-chu/xem?id=" + URLEncoder.encode(id, "UTF-8")
}
