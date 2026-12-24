package com.drtamphuc.aiteam.os.congdong

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Máy chủ AI cho người dùng phổ thông (may-chu-pho-thong/): hỏi hướng dẫn, giao việc chạy nền bằng khoá của chính họ.
 * Tách hẳn máy chủ của chủ app và tài khoản PAOS: tài khoản riêng, mã phiên riêng, chỉ gọi khi người dùng tự bấm.
 */
object MayChuChung {
    private const val GOC = "https://paos-pho-thong.dr-ngovothiennhan.workers.dev"
    class CanCamKet(val noiDung: String) : IOException("Bạn cần cam kết đã đủ 18 tuổi trước khi dùng AI.")
    class TraLoi(val chu: String, val coAi: Boolean)
    class Viec(val id: String, val cau: String, val tt: String, val kq: String) {
        val dangChay get() = tt == "cho" || tt == "dang"
        val nhan get() = when (tt) { "cho" -> "Đang chờ"; "dang" -> "Đang làm"; "xong" -> "Xong"; "dung" -> "Đã dừng"; else -> "Chưa làm được" }
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_may_chu_chung", Context.MODE_PRIVATE)
    fun thu(c: Context): String = prefs(c).getString("thu", "").orEmpty()
    fun daVao(c: Context) = prefs(c).getString("token", "").orEmpty().isNotEmpty()
    /** Vào bằng tài khoản PAOS đang đăng nhập: không có tài khoản hay mật khẩu thứ hai. */
    fun laPaos(c: Context) = prefs(c).getBoolean("paos", false)
    fun vaoBangPaos(c: Context) {
        val j = goi(c, "POST", "cong-dong/vao-paos", JSONObject().put("token", CongDong.maPhien(c)))
        prefs(c).edit().putString("token", j.getString("token")).putString("thu", CongDong.nguoi(c)?.let { it.thu.ifBlank { it.ten } }.orEmpty()).putBoolean("paos", true).apply()
    }
    internal fun quenMay(c: Context) { if (laPaos(c)) roi(c) }
    private fun roi(c: Context) = prefs(c).edit().clear().apply()

    /** Chạy trên luồng nền. */
    private fun goi(c: Context, method: String, path: String, body: JSONObject? = null): JSONObject {
        val con = URL("$GOC/api/$path").openConnection() as HttpURLConnection
        try {
            con.requestMethod = method; con.connectTimeout = 10_000; con.readTimeout = 60_000
            con.setRequestProperty("X-AI-Team", "1"); con.setRequestProperty("Accept", "application/json")
            prefs(c).getString("token", "").orEmpty().let { if (it.isNotEmpty()) con.setRequestProperty("X-Cong-Dong", it) }
            if (body != null) {
                con.doOutput = true; con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                con.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val ma = con.responseCode
            return doc(ma, (if (ma < 400) con.inputStream else con.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty())
        } finally { con.disconnect() }
    }

    internal fun doc(ma: Int, chu: String): JSONObject {
        val j = runCatching { JSONObject(chu) }.getOrNull()
        if (j?.optBoolean("canCamKet") == true) throw CanCamKet(j.optString("noiDung"))
        if (ma >= 400 || j == null || !j.optBoolean("ok", true)) throw IOException(j?.optString("error").orEmpty().ifBlank { "Máy chủ đang bận. Thử lại sau ít phút." })
        return j
    }

    fun vao(c: Context, thu: String, matKhau: String, taoMoi: Boolean) {
        val j = goi(c, "POST", if (taoMoi) "cong-dong/dang-ky" else "cong-dong/dang-nhap", JSONObject().put("email", thu).put("matKhau", matKhau))
        prefs(c).edit().putString("token", j.getString("token")).putString("thu", thu).apply()
    }
    /** Máy chủ có đang trả lời không: chỉ hỏi tình trạng, không gửi gì của người dùng. */
    fun song(): Boolean = runCatching { (URL("$GOC/suc-khoe").openConnection() as HttpURLConnection).run { connectTimeout = 8000; readTimeout = 8000
        try { responseCode == 200 && JSONObject(inputStream.bufferedReader().use { it.readText() }).optBoolean("ok") } finally { disconnect() } } }.getOrDefault(false)
    fun ra(c: Context) { runCatching { goi(c, "POST", "cong-dong/dang-xuat", JSONObject()) }; roi(c) }
    fun xoaTaiKhoan(c: Context) { goi(c, "POST", "cong-dong/xoa-tai-khoan", JSONObject()); roi(c) }
    fun quenMatKhau(c: Context, thu: String): String = goi(c, "POST", "cong-dong/quen-mat-khau", JSONObject().put("email", thu)).optString("thongBao").ifBlank { "Đã gửi yêu cầu." }
    fun doiMatKhau(c: Context, cu: String, moi: String) { goi(c, "POST", "cong-dong/doi-mat-khau", JSONObject().put("matKhauCu", cu).put("matKhauMoi", moi)) }

    /** (đã cam kết, lời cam kết do máy chủ đưa ra). */
    fun camKet(c: Context): Pair<Boolean, String> = goi(c, "GET", "doi-ai/cam-ket").let { it.optBoolean("camKet") to it.optString("noiDung") }
    fun dongYCamKet(c: Context) { goi(c, "POST", "doi-ai/cam-ket", JSONObject().put("du18", true)) }

    fun hoiHuongDan(c: Context, cau: String): TraLoi = goi(c, "POST", "doi-ai/huong-dan", JSONObject().put("cau", cau).put("lichSu", JSONArray())).let { TraLoi(it.optString("chu"), it.optBoolean("coAi")) }

    fun daGuiKhoaGemini(c: Context): Boolean = goi(c, "GET", "doi-ai/khoa").optJSONArray("ai").let { a -> (0 until (a?.length() ?: 0)).any { a!!.getJSONObject(it).let { x -> x.optString("id") == "gemini" && x.optBoolean("noi") } } }
    fun guiKhoaGemini(c: Context, khoa: String) { goi(c, "POST", "doi-ai/khoa", JSONObject().put("hang", "gemini").put("khoa", khoa)) }
    fun goKhoaGemini(c: Context) { goi(c, "DELETE", "doi-ai/khoa/gemini") }

    fun giaoViec(c: Context, cau: String) { goi(c, "POST", "doi-ai/viec", JSONObject().put("cau", cau)) }
    fun dsViec(c: Context): List<Viec> = docViec(goi(c, "GET", "doi-ai/viec"))
    internal fun docViec(j: JSONObject): List<Viec> = j.optJSONArray("viec").let { a -> (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it).let { v -> Viec(v.optString("id"), v.optString("cau"), v.optString("tt"), v.optString("kq")) } } }
    fun xemViec(c: Context, id: String): Viec = goi(c, "GET", "doi-ai/viec/$id").getJSONObject("viec").let { Viec(it.optString("id"), it.optString("cau"), it.optString("tt"), it.optString("kq")) }
    fun xoaViec(c: Context, id: String) { goi(c, "DELETE", "doi-ai/viec/$id") }
}
