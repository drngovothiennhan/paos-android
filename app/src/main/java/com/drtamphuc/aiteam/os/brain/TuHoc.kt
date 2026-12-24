package com.drtamphuc.aiteam.os.brain

import android.content.Context
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tự học lớp 1: nhớ trên máy các câu người dùng đã sửa ("nói câu này thì ý là câu kia"), lần sau làm theo câu đúng.
 * Chỉ thay câu đầu vào rồi đi đúng đường xử lý cũ, nên mọi kiểm tra an toàn vẫn giữ nguyên. Xem, xoá, tắt được.
 */
object TuHoc {
    data class Cau(val sai: String, val dung: String)

    const val TOI_DA = 200
    private const val DAI_NHAT = 300

    private fun khoa(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9]+"), " ").trim()

    fun them(so: List<Cau>, sai: String, dung: String): List<Cau> {
        val a = sai.trim(); val b = dung.trim(); val k = khoa(a)
        if (k.isEmpty() || khoa(b).isEmpty() || k == khoa(b) || a.length > DAI_NHAT || b.length > DAI_NHAT) return so
        return (xoa(so, a) + Cau(a, b)).takeLast(TOI_DA)
    }

    fun tra(so: List<Cau>, q: String): String? = khoa(q).let { k ->
        so.firstOrNull { khoa(it.sai) == k }?.let { return it.dung }
        val clean = k.replace(Regex("""\b(giup anh|nhe)\b""")," ").trim()
        val qTokens = clean.split(' ').filter(String::isNotBlank).toSet()
        so.firstOrNull { c ->
            val saved = khoa(c.sai)
            if (saved == k) true else {
                val sTokens = saved.split(' ').filter(String::isNotBlank).toSet()
                if ((qTokens - sTokens).any { it in setOf("khong","dung","huy","chua") || it.any(Char::isDigit) }) return@firstOrNull false
                val denom = qTokens.union(sTokens).size
                denom >= 2 && qTokens.intersect(sTokens).size.toDouble() / denom >= 0.85
            }
        }?.dung
    }

    fun xoa(so: List<Cau>, sai: String): List<Cau> = khoa(sai).let { k -> so.filterNot { khoa(it.sai) == k } }

    fun ghi(so: List<Cau>): String = JSONArray(so.map { JSONObject().put("sai", it.sai).put("dung", it.dung) }).toString()

    fun doc(s: String): List<Cau> = runCatching {
        val a = JSONArray(s)
        (0 until a.length()).map { a.getJSONObject(it) }.map { Cau(it.getString("sai"), it.getString("dung")) }
    }.getOrDefault(emptyList())

    /** "Ý tôi là …" / "không, ý mình là …": trả phần câu đúng, hoặc null nếu không phải câu tự sửa. */
    fun yToiLa(q: String): String? =
        Regex("^\\s*(?:(?:không|khong)(?:\\s+(?:phải|phai))?[\\s,.:]+)?(?:ý|y)\\s+(?:tôi|toi|mình|minh)\\s+(?:là|la)[\\s:,]+(.+)$", RegexOption.IGNORE_CASE)
            .find(q)?.groupValues?.get(1)?.trim()?.ifEmpty { null }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_tu_hoc", Context.MODE_PRIVATE)
    fun tai(c: Context): List<Cau> = doc(prefs(c).getString("so", "[]").orEmpty())
    fun luu(c: Context, so: List<Cau>) = prefs(c).edit().putString("so", ghi(so)).apply()
    fun bat(c: Context): Boolean = prefs(c).getBoolean("bat", true)
    fun datBat(c: Context, b: Boolean) = prefs(c).edit().putBoolean("bat", b).apply()
}
