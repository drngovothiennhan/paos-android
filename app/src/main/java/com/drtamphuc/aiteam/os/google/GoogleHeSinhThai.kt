package com.drtamphuc.aiteam.os.google

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.congdong.CongDong
import com.drtamphuc.aiteam.os.device.GoogleMay
import com.drtamphuc.aiteam.os.device.LichMay
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Hệ sinh thái Google hợp nhất — "1 tài khoản Google cho tất cả" (dùng chung cho cả PAOS Chuẩn và PAOS Pro).
 * - Một phiên đăng nhập Google duy nhất lưu email, tên, token OAuth2 và các phạm vi dịch vụ (Gmail, Lịch, Drive, Docs/Sheets, Meet).
 * - Khi máy chủ bật OAuth Workspace (googleClientId + googleClientSecret), app nhận token trực tiếp qua deep-link
 *   `aiteam://cong-dong?token=...&g_code=...` hoặc làm mới qua `/api/cong-dong/google-lam-moi`.
 * - Khi chưa có token OAuth Workspace (hoặc mất mạng), tự động dự phòng sang Lịch trên máy (`LichMay`) và app Google (`GoogleMay`),
 *   không giả vờ trạng thái kết nối.
 */
object GoogleHeSinhThai {
    private const val PREFS = "paos_google_eco"

    enum class DichVu(val id: String, val ten: String, val scope: String, val goiApp: String, val moTa: String) {
        GMAIL("gmail", "Gmail", "https://www.googleapis.com/auth/gmail.readonly", "com.google.android.gm", "Đọc thư mới, lọc thư quan trọng, soạn nháp"),
        LICH("calendar", "Lịch Google", "https://www.googleapis.com/auth/calendar.readonly", "com.google.android.calendar", "Lịch họp, link Meet/Zoom, đồng bộ Hôm nay"),
        DRIVE("drive", "Google Drive", "https://www.googleapis.com/auth/drive.readonly", "com.google.android.apps.docs", "Tìm tệp gần đây, đọc tài liệu làm việc"),
        DOCS("docs", "Docs & Sheets", "https://www.googleapis.com/auth/drive.readonly", "com.google.android.apps.docs.editors.docs", "Đọc văn bản, bảng tính Google"),
        MEET("meet", "Google Meet", "https://www.googleapis.com/auth/calendar.readonly", "com.google.android.apps.tachyon", "Lịch họp trực tuyến & vào phòng nhanh"),
    }

    data class TrangThai(
        val email: String,
        val ten: String,
        val coTokenOAuth: Boolean,
        val hanToken: Long,
        val scopes: Set<String>,
        val coLichMay: Boolean,
        val coMayChuPro: Boolean,
    ) {
        val daKetNoi: Boolean get() = email.isNotBlank() || coTokenOAuth || coLichMay
        val tokenConHan: Boolean get() = coTokenOAuth && (hanToken == 0L || System.currentTimeMillis() < hanToken - 60_000L)
        fun coDichVu(dv: DichVu): Boolean = when (dv) {
            DichVu.LICH, DichVu.MEET -> coLichMay || scopes.any { it.contains("calendar") }
            DichVu.GMAIL -> scopes.any { it.contains("gmail") } || coMayChuPro
            DichVu.DRIVE, DichVu.DOCS -> scopes.any { it.contains("drive") }
        }
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun trangThai(c: Context): TrangThai {
        val p = prefs(c)
        val congDong = CongDong.nguoi(c)
        val email = p.getString("email", "").orEmpty().ifBlank { if (congDong?.google == true) congDong.email else "" }
        val ten = p.getString("ten", "").orEmpty().ifBlank { if (congDong?.google == true) congDong.ten else "" }
        val access = p.getString("access_token", "").orEmpty()
        val exp = p.getLong("expires_at", 0L)
        val scopes = p.getString("scopes", "").orEmpty().split(" ").filter { it.isNotBlank() }.toSet()
        return TrangThai(
            email = email,
            ten = ten,
            coTokenOAuth = access.isNotBlank(),
            hanToken = exp,
            scopes = scopes,
            coLichMay = LichMay.coQuyen(c),
            coMayChuPro = WidgetApiClient.canCall(c),
        )
    }

    fun accessToken(c: Context): String = prefs(c).getString("access_token", "").orEmpty()
    fun refreshToken(c: Context): String = prefs(c).getString("refresh_token", "").orEmpty()

    fun luuPhienGoogle(
        c: Context,
        email: String,
        ten: String,
        accessToken: String,
        refreshToken: String = "",
        expiresInSec: Long = 3500L,
        scopeStr: String = "",
    ) {
        val e = prefs(c).edit()
            .putString("email", email.trim())
            .putString("ten", ten.trim())
            .putString("access_token", accessToken.trim())
            .putLong("expires_at", if (expiresInSec > 0) System.currentTimeMillis() + expiresInSec * 1000L else 0L)
            .putString("scopes", scopeStr.trim())
        if (refreshToken.isNotBlank()) e.putString("refresh_token", refreshToken.trim())
        e.apply()
    }

    fun ngatKetNoi(c: Context) {
        prefs(c).edit().clear().apply()
    }

    /** Google chưa duyệt quyền đọc thư và tệp cho người ngoài: bản phổ thông mà xin thì ai cũng gặp màn cảnh báo. */
    fun xinDuocThu(c: Context) = !com.drtamphuc.aiteam.os.Edition.congKhai(c)

    /** Mở trình duyệt ngoài để đăng nhập 1 tài khoản Google duy nhất cho PAOS + Hệ sinh thái Google Workspace. */
    /** [dayDu]: xin thêm quyền đọc Gmail, Lịch, Drive. Đăng nhập thường chỉ hỏi tên và thư, nếu không Google chặn người dùng mới (23/12). */
    fun moDangNhapMotTaiKhoan(c: Context, dayDu: Boolean = false): Boolean {
        val url = WidgetApiClient.getOrigin(c) + "/cong-dong/google-workspace?may=" + CongDong.batDauGoogle(c) + if (dayDu && xinDuocThu(c)) "&quyen=day-du&chu=1" else ""
        val trang = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        trang.selector = Intent(Intent.ACTION_VIEW, Uri.parse("http://")).addCategory(Intent.CATEGORY_BROWSABLE)
        return runCatching { c.startActivity(trang); true }.getOrDefault(false)
    }

    /** Đổi mã một lần (`g_code`) sau khi quay về từ trình duyệt để lấy accessToken + refreshToken + phiên PAOS. Chạy trên luồng nền. */
    fun doiMaTuLienKet(c: Context, ma: String): TrangThai {
        val con = URL(WidgetApiClient.getOrigin(c) + "/api/cong-dong/google-doi-ma").openConnection() as HttpURLConnection
        try {
            con.requestMethod = "POST"
            con.connectTimeout = 10_000
            con.readTimeout = 20_000
            con.doOutput = true
            con.setRequestProperty("X-AI-Team", "1")
            con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val body = JSONObject().put("code", ma)
            con.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = con.responseCode
            val text = (if (code < 400) con.inputStream else con.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val j = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
            if (code >= 400 || !j.optBoolean("ok", false)) {
                throw IOException(j.optString("error").ifBlank { "Không đổi được mã Google ($code)" })
            }
            CongDong.xongGoogle(c)
            return nhanGoi(c, j)
        } finally {
            con.disconnect()
        }
    }

    /** Lưu gói quyền Google máy chủ trả về, từ liên kết hoặc từ mã 6 số. */
    internal fun nhanGoi(c: Context, j: JSONObject): TrangThai {
            val g = j.optJSONObject("google") ?: JSONObject()
            val u = j.optJSONObject("nguoiDung") ?: JSONObject()
            luuPhienGoogle(
                c = c,
                email = u.optString("email"),
                ten = u.optString("ten"),
                accessToken = g.optString("accessToken"),
                refreshToken = g.optString("refreshToken"),
                expiresInSec = g.optLong("expiresIn", 3500L),
                scopeStr = g.optString("scope"),
            )
            return trangThai(c)
    }

    /** Tự làm mới accessToken nếu sắp hết hạn (trả về token hợp lệ hoặc rỗng). Chạy trên luồng nền. */
    fun layTokenHopLe(c: Context): String {
        val st = trangThai(c)
        if (st.tokenConHan) return accessToken(c)
        val rt = refreshToken(c)
        if (rt.isBlank()) return ""
        val con = URL(WidgetApiClient.getOrigin(c) + "/api/cong-dong/google-lam-moi").openConnection() as HttpURLConnection
        return try {
            con.requestMethod = "POST"
            con.connectTimeout = 10_000
            con.readTimeout = 15_000
            con.doOutput = true
            con.setRequestProperty("X-AI-Team", "1")
            con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            con.outputStream.use { it.write(JSONObject().put("refreshToken", rt).toString().toByteArray(Charsets.UTF_8)) }
            if (con.responseCode != 200) return ""
            val j = JSONObject(con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val moi = j.optString("accessToken")
            if (moi.isNotBlank()) {
                luuPhienGoogle(c, st.email, st.ten, moi, rt, j.optLong("expiresIn", 3500L), j.optString("scope").ifBlank { st.scopes.joinToString(" ") })
            }
            moi
        } catch (_: Exception) {
            ""
        } finally {
            con.disconnect()
        }
    }

    /** Mở nhanh ứng dụng Google tương ứng trên máy khi người dùng muốn thao tác trực tiếp. */
    fun moDichVu(c: Context, dv: DichVu) = GoogleMay.mo(c, dv.goiApp)
}
