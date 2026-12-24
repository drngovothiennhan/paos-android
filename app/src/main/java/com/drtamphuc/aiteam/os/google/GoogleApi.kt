package com.drtamphuc.aiteam.os.google

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Client REST gọn nhẹ gọi trực tiếp Google API (Gmail, Calendar, Drive) bằng access token từ GoogleHeSinhThai.
 * - Chỉ đọc (Gmail/Calendar/Drive) và chỉ tạo NHÁP (Draft) — tuyệt đối không tự gửi thư thay người dùng.
 * - Có thể truyền `fetcher` giả lập trong kiểm thử đơn vị mà không cần mạng.
 */
object GoogleApi {
    data class ThuGmail(val id: String, val nguoiGui: String, val tieuDe: String, val trichDoan: String, val ngay: String)
    data class SuKienGoogle(val id: String, val tieuDe: String, val batDau: String, val linkHop: String)
    data class TepDrive(val id: String, val ten: String, val loai: String, val suaLuc: String, val linkXem: String)

    typealias GetJson = (url: String, token: String) -> JSONObject

    private val defaultGet: GetJson = { url, token ->
        val con = URL(url).openConnection() as HttpURLConnection
        try {
            con.requestMethod = "GET"
            con.connectTimeout = 10_000
            con.readTimeout = 15_000
            con.setRequestProperty("Authorization", "Bearer $token")
            con.setRequestProperty("Accept", "application/json")
            val code = con.responseCode
            val text = (if (code < 400) con.inputStream else con.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code >= 400) throw IOException("Google API lỗi $code")
            JSONObject(text.ifBlank { "{}" })
        } finally {
            con.disconnect()
        }
    }

    /** Đọc danh sách thư chưa đọc gần nhất trong Gmail (chỉ đọc). */
    fun docThuMoi(token: String, gioiHan: Int = 8, fetcher: GetJson = defaultGet): List<ThuGmail> {
        if (token.isBlank()) return emptyList()
        val listUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages?q=is:unread&maxResults=${gioiHan.coerceIn(1, 20)}"
        val arr = fetcher(listUrl, token).optJSONArray("messages") ?: return emptyList()
        val out = mutableListOf<ThuGmail>()
        for (i in 0 until arr.length()) {
            val id = arr.optJSONObject(i)?.optString("id").orEmpty()
            if (id.isBlank()) continue
            val detailUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages/$id?format=metadata&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date"
            val m = runCatching { fetcher(detailUrl, token) }.getOrNull() ?: continue
            val headers = m.optJSONObject("payload")?.optJSONArray("headers")
            var from = ""; var subj = ""; var date = ""
            if (headers != null) {
                for (h in 0 until headers.length()) {
                    val o = headers.optJSONObject(h) ?: continue
                    when (o.optString("name").lowercase()) {
                        "from" -> from = o.optString("value")
                        "subject" -> subj = o.optString("value")
                        "date" -> date = o.optString("value")
                    }
                }
            }
            out.add(ThuGmail(id, from.ifBlank { "Không rõ người gửi" }, subj.ifBlank { "(Không tiêu đề)" }, m.optString("snippet"), date))
        }
        return out
    }

    /** Đọc sự kiện sắp tới trên Google Calendar (kèm link Meet nếu có). */
    fun docLichSapToi(token: String, timeMinIso: String, gioiHan: Int = 10, fetcher: GetJson = defaultGet): List<SuKienGoogle> {
        if (token.isBlank()) return emptyList()
        val qMin = URLEncoder.encode(timeMinIso, "UTF-8")
        val url = "https://www.googleapis.com/calendar/v3/calendars/primary/events?singleEvents=true&orderBy=startTime&timeMin=$qMin&maxResults=${gioiHan.coerceIn(1, 25)}"
        val items = fetcher(url, token).optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<SuKienGoogle>()
        for (i in 0 until items.length()) {
            val e = items.optJSONObject(i) ?: continue
            if (e.optString("status") == "cancelled") continue
            val startObj = e.optJSONObject("start")
            val batDau = startObj?.optString("dateTime").orEmpty().ifBlank { startObj?.optString("date").orEmpty() }
            val meet = e.optString("hangoutLink").ifBlank {
                val ep = e.optJSONObject("conferenceData")?.optJSONArray("entryPoints")
                var uri = ""
                if (ep != null) {
                    for (k in 0 until ep.length()) {
                        val u = ep.optJSONObject(k)?.optString("uri").orEmpty()
                        if (u.startsWith("https://")) { uri = u; break }
                    }
                }
                uri
            }
            out.add(SuKienGoogle(e.optString("id"), e.optString("summary").ifBlank { "(Không tên)" }, batDau, meet))
        }
        return out
    }

    /** Tìm hoặc liệt kê tệp Google Drive gần đây (Docs, Sheets, Slides, PDF…). */
    fun timTepDrive(token: String, tuKhoa: String = "", gioiHan: Int = 10, fetcher: GetJson = defaultGet): List<TepDrive> {
        if (token.isBlank()) return emptyList()
        val clean = tuKhoa.replace("'", "").trim()
        val q = if (clean.isBlank()) "trashed=false" else "trashed=false and name contains '$clean'"
        val fields = "files(id,name,mimeType,modifiedTime,webViewLink)"
        val url = "https://www.googleapis.com/drive/v3/files?pageSize=${gioiHan.coerceIn(1, 25)}&orderBy=modifiedTime%20desc&q=${URLEncoder.encode(q, "UTF-8")}&fields=${URLEncoder.encode(fields, "UTF-8")}"
        val files = fetcher(url, token).optJSONArray("files") ?: return emptyList()
        val out = mutableListOf<TepDrive>()
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            val mime = f.optString("mimeType")
            val loai = when {
                mime.contains("document") -> "Google Docs"
                mime.contains("spreadsheet") -> "Google Sheets"
                mime.contains("presentation") -> "Google Slides"
                mime.contains("pdf") -> "PDF"
                mime.contains("folder") -> "Thư mục"
                else -> "Tệp Drive"
            }
            out.add(TepDrive(f.optString("id"), f.optString("name"), loai, f.optString("modifiedTime"), f.optString("webViewLink")))
        }
        return out
    }

    typealias PostJson = (url: String, token: String, body: JSONObject) -> JSONObject

    private val defaultPost: PostJson = { url, token, body ->
        val con = URL(url).openConnection() as HttpURLConnection
        try {
            con.requestMethod = "POST"
            con.connectTimeout = 10_000
            con.readTimeout = 15_000
            con.doOutput = true
            con.setRequestProperty("Authorization", "Bearer $token")
            con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            con.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = con.responseCode
            val text = (if (code < 400) con.inputStream else con.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code >= 400) throw IOException("Google API POST lỗi $code")
            JSONObject(text.ifBlank { "{}" })
        } finally {
            con.disconnect()
        }
    }

    /**
     * Tạo THƯ NHÁP (Draft) trong Gmail — tuyệt đối KHÔNG tự gửi thư thay người dùng.
     * Trả về draftId nếu tạo thành công.
     */
    fun soanNhapThu(
        token: String,
        den: String,
        tieuDe: String,
        noiDung: String,
        poster: PostJson = defaultPost,
    ): String {
        require(token.isNotBlank()) { "Thiếu token Google" }
        val rfc = buildString {
            if (den.isNotBlank()) append("To: ").append(den.trim()).append("\r\n")
            append("Subject: =?UTF-8?B?")
            append(java.util.Base64.getEncoder().encodeToString(tieuDe.trim().toByteArray(Charsets.UTF_8)))
            append("?=\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n")
            append(noiDung)
        }
        val raw = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(rfc.toByteArray(Charsets.UTF_8))
        val body = JSONObject().put("message", JSONObject().put("raw", raw))
        val res = poster("https://gmail.googleapis.com/gmail/v1/users/me/drafts", token, body)
        return res.optString("id")
    }
}
