package com.drtamphuc.aiteam.os.congdong

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.OsActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tài khoản PAOS (cộng đồng): chỉ để nhận cập nhật và thông báo của PAOS. KHÔNG cần để dùng app.
 * Máy chủ chỉ giữ thư, tên hiển thị và băm mật khẩu (hoặc mã Google). Mã phiên lưu riêng trong máy.
 * Các đường dưới /api/cong-dong/ tách hẳn khỏi quyền của chủ máy chủ (xem core/cong-dong.js).
 */
object CongDong {
    class Nguoi(val email: String, val ten: String, val google: Boolean, val hiu: String = "") {
        /** Thư kỹ thuật theo MSSV của HIU TMC không phải hộp thư thật: không hiện ra. */
        val thu get() = if (email.endsWith("@members.yhct-hiu.app")) "" else email
    }
    class ThongBao(val id: Long, val ngay: String, val tieu: String, val noi: String, val url: String)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_cong_dong", Context.MODE_PRIVATE)
    private fun token(c: Context) = prefs(c).getString("token", "").orEmpty()

    fun daDangNhap(c: Context) = token(c).isNotEmpty()
    fun nguoi(c: Context): Nguoi? = prefs(c).takeIf { it.getString("email", "").orEmpty().isNotEmpty() }
        ?.let { Nguoi(it.getString("email", "")!!, it.getString("ten", "").orEmpty(), it.getBoolean("google", false), it.getString("hiu", "").orEmpty()) }

    /** Báo lỗi ẩn danh (chữ lỗi, số bản, tên máy) về máy chủ PAOS: mặc định TẮT, người dùng tự bật. */
    fun choPhepBaoLoi(c: Context) = prefs(c).getBoolean("bao_loi", false)
    fun datBaoLoi(c: Context, on: Boolean) = prefs(c).edit().putBoolean("bao_loi", on).apply()

    // ---- mạng (chạy trên luồng nền)
    private fun goi(c: Context, method: String, path: String, body: JSONObject? = null, dungToken: Boolean = false): JSONObject {
        val con = URL(WidgetApiClient.getOrigin(c) + "/api/cong-dong/" + path).openConnection() as HttpURLConnection
        try {
            con.requestMethod = method; con.connectTimeout = 10_000; con.readTimeout = 20_000
            con.setRequestProperty("X-AI-Team", "1"); con.setRequestProperty("Accept", "application/json")
            // Số bản đang cài, để chủ app biết người dùng còn ở bản nào.
            runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull()?.let { con.setRequestProperty("X-PAOS-Ban", it) }
            if (dungToken) con.setRequestProperty("X-Cong-Dong", token(c))
            if (body != null) {
                con.doOutput = true; con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                con.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = con.responseCode
            val text = (if (code < 400) con.inputStream else con.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val j = runCatching { JSONObject(text) }.getOrNull()
            if (code >= 400 || j?.optBoolean("ok", true) == false) {
                if (code == 401 && dungToken) dangXuatMay(c) // mã hết hạn hoặc bị thu hồi
                throw IOException(j?.optString("error").orEmpty().ifBlank { "Máy chủ trả mã $code" })
            }
            return j ?: JSONObject()
        } finally { con.disconnect() }
    }

    private fun luuPhien(c: Context, j: JSONObject): Nguoi {
        val n = j.getJSONObject("nguoiDung")
        prefs(c).edit().putString("token", j.getString("token")).apply()
        return luuNguoi(c, n)
    }

    private fun luuNguoi(c: Context, n: JSONObject): Nguoi {
        prefs(c).edit().putString("email", n.optString("email")).putString("ten", n.optString("ten")).putBoolean("google", n.optBoolean("google"))
            .putString("hiu", n.optJSONObject("hiu")?.let { it.optString("ma").ifBlank { "HIU TMC" } }.orEmpty()).apply()
        return nguoi(c)!!
    }

    // ---- Tài khoản dùng chung với hiutmc.com
    private const val TRANG_HIU = "https://hiutmc.com/paos/"

    /** Trang nối tài khoản trên hiutmc.com đã mở chưa. Chưa mở mà vẫn hiện nút thì người dùng bấm vào chỉ gặp trang lỗi (22/12). Gọi từ luồng nền. */
    fun hiuMo(): Boolean = runCatching {
        (java.net.URL(TRANG_HIU).openConnection() as java.net.HttpURLConnection).run {
            requestMethod = "HEAD"; connectTimeout = 6000; readTimeout = 6000
            try { responseCode == 200 } finally { disconnect() }
        }
    }.getOrDefault(false)

    /** Trang hiutmc.com để dùng tài khoản HIU TMC trong PAOS. Khoá ngẫu nhiên ở lại máy, trang chỉ nhận băm: máy khác bắt được mã cũng không đổi được. */
    fun trangNoiHiu(c: Context): String {
        val khoa = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }.let { b64(it) }
        prefs(c).edit().putString("hiu_khoa", khoa).apply()
        return "$TRANG_HIU#may=" + thach(khoa)
    }

    internal fun thach(khoa: String) = b64(java.security.MessageDigest.getInstance("SHA-256").digest(khoa.toByteArray(Charsets.US_ASCII)))
    private fun b64(b: ByteArray) = android.util.Base64.encodeToString(b, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)

    /** Đổi mã một lần từ hiutmc.com. Đang đăng nhập PAOS thì nối vào tài khoản đó, chưa thì đăng nhập luôn. */
    fun nhanTuHiu(c: Context, ma: String): Nguoi {
        val khoa = prefs(c).getString("hiu_khoa", "").orEmpty()
        prefs(c).edit().remove("hiu_khoa").apply()
        if (khoa.isEmpty()) throw IOException("Hãy bấm nối HIU TMC trong PAOS rồi làm lại.")
        return luuPhien(c, goi(c, "POST", "hiutmc-doi-ma", JSONObject().put("ma", ma).put("khoa", khoa), daDangNhap(c)))
    }

    /** Địa chỉ vào hiutmc.com đã đăng nhập sẵn (vé 60 giây, dùng một lần): lấy ngay trước khi mở. */
    fun veHiu(c: Context): String = goi(c, "POST", "hiutmc-ve", JSONObject(), true).getString("url").also {
        if (!it.startsWith(TRANG_HIU)) throw IOException("Địa chỉ HIU TMC không đúng.")
    }

    fun ngatHiu(c: Context) = luuNguoi(c, goi(c, "POST", "hiutmc-ngat", JSONObject(), true).getJSONObject("nguoiDung"))

    /** Mã phiên để máy chủ AI chạy nền nhận ra cùng một người, khỏi tạo tài khoản thứ hai. */
    internal fun maPhien(c: Context) = token(c)

    /** Một nút cho cả hai việc: thư mới thì tạo tài khoản, thư đã có thì đăng nhập. Trả true khi vừa tạo mới. */
    fun vaoHoacTao(c: Context, email: String, matKhau: String): Boolean {
        loiThu(email)?.let { throw IOException(it) }
        if (matKhau.length < 8) throw IOException("Mật khẩu cần từ 8 ký tự, bạn mới gõ ${matKhau.length}.")
        try { dangKy(c, email, matKhau, ""); return true } catch (e: IOException) { if ("đã có tài khoản" !in e.message.orEmpty()) throw e }
        dangNhap(c, email, matKhau); return false
    }

    /** Bàn phím tiếng Việt hay tự bỏ dấu trong địa chỉ thư ("example" thành "ẽample"): chỉ rõ chỗ sai thay vì để máy chủ từ chối chung chung. */
    fun loiThu(email: String): String? = when {
        email.any { it.code > 127 } -> "Địa chỉ thư đang có chữ có dấu (${email.filter { it.code > 127 }.toSet().joinToString(" ")}). Chuyển bàn phím sang tiếng Anh rồi gõ lại nhé."
        !Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}").matches(email) -> "Địa chỉ thư chưa đúng, ví dụ: ten@gmail.com."
        else -> null
    }

    fun dangKy(c: Context, email: String, matKhau: String, ten: String) =
        luuPhien(c, goi(c, "POST", "dang-ky", JSONObject().put("email", email).put("matKhau", matKhau).put("ten", ten)))

    fun dangNhap(c: Context, email: String, matKhau: String) =
        luuPhien(c, goi(c, "POST", "dang-nhap", JSONObject().put("email", email).put("matKhau", matKhau)))

    // ---- Trình duyệt chặn tự quay về PAOS: người dùng nhập mã 6 số đang hiện trên trang. Khoá ở lại máy này, mã lấy trộm được cũng không dùng ở máy khác.
    internal fun batDauGoogle(c: Context): String {
        val khoa = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }.let { b64(it) }
        prefs(c).edit().putString("gg_khoa", khoa).putLong("gg_luc", System.currentTimeMillis()).apply()
        return thach(khoa)
    }
    fun dangChoGoogle(c: Context) = prefs(c).getString("gg_khoa", "").orEmpty().isNotEmpty() && System.currentTimeMillis() - prefs(c).getLong("gg_luc", 0) < 10 * 60_000L
    fun xongGoogle(c: Context) = prefs(c).edit().remove("gg_khoa").remove("gg_luc").apply()
    fun nhanMaGoogle(c: Context, ma: String) {
        val j = goi(c, "POST", "google-ma", JSONObject().put("khoa", prefs(c).getString("gg_khoa", "").orEmpty()).put("ma", ma))
        luuPhien(c, j); if (j.has("google")) com.drtamphuc.aiteam.os.google.GoogleHeSinhThai.nhanGoi(c, j); xongGoogle(c)
    }

    /** Trang đăng nhập Google chạy trên máy chủ rồi quay về app bằng aiteam://cong-dong?token=… */
    fun nhanTuLienKet(c: Context, token: String): Nguoi {
        prefs(c).edit().putString("token", token).apply()
        val j = runCatching { goi(c, "GET", "toi", dungToken = true) }.onFailure { dangXuatMay(c) }.getOrThrow()
        val n = j.getJSONObject("nguoiDung")
        xongGoogle(c)
        return luuNguoi(c, n)
    }

    /** Bản app mới nhất (công khai, không cần đăng nhập): version, code, size, sha256, url, notes. Gọi từ luồng nền. */
    fun banMoi(c: Context): JSONObject? = runCatching { goi(c, "GET", "cau-hinh").optJSONObject("banMoi") }.getOrNull()
    fun googleBat(c: Context): Boolean? = runCatching {
        goi(c, "GET", "cau-hinh").opt("google") as? Boolean
    }.getOrNull()

    fun dangXuat(c: Context) { runCatching { goi(c, "POST", "dang-xuat", JSONObject(), true) }; dangXuatMay(c) }
    fun xoaTaiKhoan(c: Context) { goi(c, "POST", "xoa-tai-khoan", JSONObject(), true); dangXuatMay(c) }
    private fun dangXuatMay(c: Context) { MayChuChung.quenMay(c); prefs(c).edit().remove("token").remove("email").remove("ten").remove("google").remove("hiu").remove("tb_cuoi").remove("tb_ds").apply() }

    // ---- Kho tri thức phát hành (gói .paos). Gọi từ luồng nền; chưa đăng nhập hoặc lỗi mạng thì trả null.
    fun khoDanhMuc(c: Context): JSONObject? = if (!daDangNhap(c)) null else runCatching { goi(c, "GET", "kho-tri-thuc", dungToken = true) }.getOrNull()

    fun khoTai(c: Context, id: String): ByteArray? = runCatching {
        val con = URL(WidgetApiClient.getOrigin(c) + "/api/cong-dong/kho-tri-thuc/" + id).openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 10_000; con.readTimeout = 60_000
            con.setRequestProperty("X-Cong-Dong", token(c))
            if (con.responseCode != 200) null else con.inputStream.use { it.readBytes() }
        } finally { con.disconnect() }
    }.getOrNull()

    /** Báo trên máy bằng kênh "Tin từ PAOS". */
    fun baoTin(c: Context, tieu: String, noi: String) = bao(c.applicationContext, tieu, noi)

    // ---- thông báo của PAOS
    fun thongBaoDaLuu(c: Context): List<ThongBao> = runCatching {
        val a = JSONArray(prefs(c).getString("tb_ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> ThongBao(o.optLong("id"), o.optString("ngay"), o.optString("tieu"), o.optString("noi"), o.optString("url")) } }.sortedByDescending { it.id }
    }.getOrDefault(emptyList())

    /** Hỏi thông báo mới; mỗi thông báo chỉ báo một lần. Không đăng nhập thì không làm gì. Gọi từ luồng nền. */
    fun kiemTraThongBao(c: Context) {
        val app = c.applicationContext
        if (!daDangNhap(app)) return
        val p = prefs(app)
        val j = runCatching { goi(app, "GET", "thong-bao?sau=" + p.getLong("tb_cuoi", 0), dungToken = true) }.getOrNull() ?: return
        val moi = j.optJSONArray("thongBao") ?: return
        if (moi.length() == 0) return
        val cu = runCatching { JSONArray(p.getString("tb_ds", "[]")) }.getOrDefault(JSONArray())
        var cuoi = p.getLong("tb_cuoi", 0)
        for (i in 0 until moi.length()) {
            val o = moi.getJSONObject(i); cu.put(o); cuoi = maxOf(cuoi, o.optLong("id")); bao(app, o.optString("tieu"), o.optString("noi"))
        }
        val gon = JSONArray(); for (i in maxOf(0, cu.length() - 20) until cu.length()) gon.put(cu.get(i))
        p.edit().putLong("tb_cuoi", cuoi).putString("tb_ds", gon.toString()).apply()
    }

    private fun bao(app: Context, tieu: String, noi: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = app.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("cong_dong", "Tin từ PAOS", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(app, 7311, Intent(app, OsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .setData(android.net.Uri.parse("https://x/tai-khoan")), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(("cd" + tieu).hashCode(), NotificationCompat.Builder(app, "cong_dong").setSmallIcon(R.drawable.lu_bell).setContentTitle(tieu.ifBlank { "Tin từ PAOS" })
            .setContentText(noi.take(120)).setStyle(NotificationCompat.BigTextStyle().bigText(noi.take(600))).setContentIntent(open).setAutoCancel(true).build())
    }
}
