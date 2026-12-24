package com.drtamphuc.aiteam.os.brain

import android.content.Context
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Gom các ca "Sai ý" (câu người dùng đã sửa) để cải tiến định kỳ, không làm liên tục.
 * Chỉ nằm trên máy. Bỏ qua khi người dùng tắt; tên, số điện thoại, email, đường dẫn bị thay bằng nhãn.
 * Xuất ra tệp là việc người dùng tự bấm.
 */
object ThuThapCa {
    data class Ca(val sai: String, val dung: String, val ngay: String)

    const val TOI_DA = 500
    private const val DAI_NHAT = 300

    private fun khoa(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9]+"), " ").trim()

    private val EMAIL = Regex("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+")
    private val URL = Regex("(?:https?://|www\\.)\\S+", RegexOption.IGNORE_CASE)
    private val SDT = Regex("(?<![\\d])(?:\\+?84|0)[\\d .-]{8,12}\\d")
    private val KHOA = Regex("sk-[A-Za-z0-9_-]{16,}|AIza[0-9A-Za-z_-]{20,}|gh[pous]_[A-Za-z0-9]{20,}")

    fun lamSach(s: String): String = s
        .replace(KHOA, "<khóa>").replace(EMAIL, "<email>").replace(URL, "<đường dẫn>").replace(SDT, "<số điện thoại>")
        .replace(Regex("\\s+"), " ").trim()

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_thu_thap_ca", Context.MODE_PRIVATE)
    fun bat(c: Context) = prefs(c).getBoolean("bat", true)
    fun datBat(c: Context, b: Boolean) = prefs(c).edit().putBoolean("bat", b).apply()

    fun tai(c: Context): List<Ca> = runCatching {
        val a = JSONArray(prefs(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Ca(it.getString("sai"), it.getString("dung"), it.optString("ngay")) }
    }.getOrDefault(emptyList())

    private fun luu(c: Context, ds: List<Ca>) = prefs(c).edit().putString("ds",
        JSONArray(ds.map { JSONObject().put("sai", it.sai).put("dung", it.dung).put("ngay", it.ngay) }).toString()).apply()

    /** Trả true nếu đã ghi (kể cả thay bản trùng). */
    @Synchronized
    fun ghi(c: Context, sai: String, dung: String, ngay: LocalDate = LocalDate.now(), rieng: Boolean = false): Boolean {
        if (rieng || !bat(c)) return false
        val a = lamSach(sai); val b = lamSach(dung)
        val ka = khoa(a); val kb = khoa(b)
        if (ka.isEmpty() || kb.isEmpty() || ka == kb || a.length > DAI_NHAT || b.length > DAI_NHAT) return false
        val con = tai(c).filterNot { khoa(it.sai) == ka && khoa(it.dung) == kb }
        luu(c, (con + Ca(a, b, ngay.toString())).takeLast(TOI_DA))
        return true
    }

    /** Người dùng vừa sửa một câu: đếm cho báo cáo tuần và gom ca (nếu được phép). */
    fun ghiSua(c: Context, sai: String, dung: String, rieng: Boolean) {
        com.drtamphuc.aiteam.os.ngay.SoLieu.cong(c, com.drtamphuc.aiteam.os.ngay.SoLieu.Loai.DAY_LAI)
        ghi(c, sai, dung, rieng = rieng)
        if (!rieng) SoLoi.ghi(c, "sai_y", sai, dung)
    }

    /** Mỗi dòng một ca, dùng làm bộ kiểm cho đợt cải tiến. */
    fun xuatJsonl(c: Context): String = tai(c).joinToString("\n") {
        JSONObject().put("loai", "sai_y").put("hoi", it.sai).put("dung", it.dung).put("ngay", it.ngay).toString()
    }

    fun xoaHet(c: Context) = prefs(c).edit().putString("ds", "[]").apply()
}
