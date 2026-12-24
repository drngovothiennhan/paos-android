package com.drtamphuc.aiteam.os.data

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tải tệp lớn tải tiếp được (HTTP Range), dùng chung cho gói AI và bản cập nhật PAOS.
 * Mạng ngắt giữa chừng: phần đã tải giữ lại, gọi lại sẽ tải tiếp từ chỗ đó.
 */
object Fetch {
    /** Máy chủ trả mã lỗi (401/403: cần đăng nhập). */
    class HttpError(val code: Int) : IOException("Máy chủ trả mã $code")

    /** Mạng ngắt trước khi đủ dữ liệu; gọi lại để tải tiếp. */
    class Incomplete(val done: Long, val total: Long) : IOException("Mạng ngắt giữa chừng ($done/$total byte)")

    /**
     * Tải [url] vào [file]. [auth] gắn phiên đăng nhập. [onProgress](đã có, tổng) gọi trong lúc tải.
     * [cancelled] trả true thì dừng (giữ phần đã tải). Trả về tổng số byte của tệp.
     */
    fun resumable(
        url: String,
        file: File,
        auth: (HttpURLConnection) -> Unit = {},
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): Long {
        file.parentFile?.mkdirs()
        val have = if (file.isFile) file.length() else 0L
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 60_000
        auth(c)
        c.setRequestProperty("Accept-Encoding", "identity")
        if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
        try {
            val code = c.responseCode
            if (code == 416 && have > 0) {
                // Đã đủ từ trước: máy chủ báo tổng trong Content-Range "bytes */N".
                val total = c.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull()
                if (total == have) return have
                file.delete()
                throw Incomplete(0, total ?: -1)
            }
            if (code != 200 && code != 206) throw HttpError(code)
            val resume = code == 206 && have > 0
            val total = (if (resume) have else 0L) + c.contentLengthLong
            var done = if (resume) have else 0L
            try {
                RandomAccessFile(file, "rw").use { out ->
                    if (resume) out.seek(have) else out.setLength(0)
                    c.inputStream.use { input ->
                        val buf = ByteArray(1 shl 16)
                        var last = 0L
                        while (true) {
                            if (cancelled()) throw IOException("Đã dừng")
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            if (now - last > 300) { last = now; onProgress(done, total) }
                        }
                    }
                }
            } catch (e: IOException) {
                if (e.message == "Đã dừng") throw e
                throw Incomplete(done, total)
            }
            onProgress(done, total)
            if (total > 0 && done < total) throw Incomplete(done, total)
            return done
        } finally {
            c.disconnect()
        }
    }

    fun sha256(f: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i ->
            val b = ByteArray(1 shl 16)
            while (true) {
                val n = i.read(b)
                if (n < 0) break
                md.update(b, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
