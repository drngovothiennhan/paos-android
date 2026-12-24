package com.drtamphuc.aiteam.os.brain

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/**
 * Cách làm (công thức từng loại việc): cùng một nguồn với AI Team (tools/tao-cach-lam.js → assets/cach-lam.json), cộng bài học
 * đã được duyệt tải về từ /api/cach-lam/goi. Dùng cho AI bạn đã nối và PAOS Brain Pro. Không đưa vào PAOS Brain lite: lời nhắc của
 * lite phải trùng từng chữ với lúc huấn luyện. Khớp giống core/hoc-cach-lam.js để hai bên hiểu cùng một loại việc.
 */
object CachLam {
    data class Cach(val id: String, val nhom: String, val ten: String, val khop: Regex, val buoc: List<String>, val khuon: String, val kiem: String)

    private val CHUNG = setOf("ke-hoach", "giai-thich", "tra-cuu", "phap-ly", "bao-cao", "hoi-app", "doc-anh")
    private val DAU = Regex("\\p{M}+")
    @Volatile private var kho: List<Cach>? = null

    internal fun khongDau(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(DAU, "").replace('đ', 'd').replace('Đ', 'd').lowercase()

    private fun JSONArray?.chuoi(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotBlank() }

    fun doc(json: String): List<Cach> {
        val j = JSONObject(json)
        require(j.optString("chuan") == "paos-cachlam/1") { "Sai chuẩn cách làm" }
        val a = j.getJSONArray("ds")
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Cach(it.getString("id"), it.optString("nhom"), it.getString("ten"), Regex(it.getString("khop"), RegexOption.IGNORE_CASE),
                it.optJSONArray("buoc").chuoi(), it.optString("khuon"), it.optString("kiem"))
        }
    }

    fun khop(ds: List<Cach>, cau: String): Cach? {
        val t = khongDau(cau).take(400)
        return ds.mapNotNull { x ->
            x.khop.find(t)?.let { m -> x to m.value.trim().length + (if (x.id in CHUNG) 0 else 20) + (if (x.nhom == "y-khoa") 100 else 0) }
        }.fold(null as Pair<Cach, Int>?) { tot, k -> if (tot == null || k.second > tot.second) k else tot }?.first
    }

    fun khoi(ds: List<Cach>, bai: Map<String, List<String>>, cau: String): String {
        val x = khop(ds, cau) ?: return ""
        val b = bai[x.id].orEmpty()
        return "\n\nCách làm cho việc \"${x.ten}\": ${x.buoc.joinToString(" → ")}.\nTrả lời: ${x.khuon}.\nTự kiểm trước khi trả lời: ${x.kiem}." +
            (if (b.isEmpty()) "" else "\nNgười dùng đã dặn cho loại việc này: " + b.joinToString(" | ")) +
            "\nNgười dùng yêu cầu khác thì theo người dùng; không nhắc tới công thức này trong câu trả lời."
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_cach_lam", Context.MODE_PRIVATE)

    /** Bài học đã duyệt: {"email-soan": ["..."]}; tối đa 5 bài một loại, mỗi bài 200 ký tự. */
    internal fun docBai(json: String?): Map<String, List<String>> = runCatching {
        val o = JSONObject(json ?: "{}")
        o.keys().asSequence().associateWith { k -> o.optJSONArray(k).chuoi().takeLast(5).map { it.replace(Regex("\\s+"), " ").take(200) } }.filterValues { it.isNotEmpty() }
    }.getOrDefault(emptyMap())

    /** Công thức khớp với câu, để biết đây là loại việc gì. */
    fun loai(c: Context, cau: String): Cach? = runCatching {
        khop(kho ?: doc(c.applicationContext.assets.open("cach-lam.json").bufferedReader().use { it.readText() }).also { kho = it }, cau)
    }.getOrNull()

    /** Khối thêm vào lời nhắc; lỗi đọc thì bỏ qua, không chặn câu trả lời. */
    fun khoi(c: Context, cau: String): String = runCatching {
        val ds = kho ?: doc(c.applicationContext.assets.open("cach-lam.json").bufferedReader().use { it.readText() }).also { kho = it }
        khoi(ds, docBai(prefs(c).getString("bai", null)), cau)
    }.getOrDefault("")

    /** Tải bài đã duyệt, nhiều nhất 6 giờ một lần. */
    fun dongBo(c: Context, tai: () -> JSONObject, now: Long = System.currentTimeMillis()) {
        val p = prefs(c)
        if (now - p.getLong("luc", 0) < 6 * 3600_000L) return
        val j = tai()
        if (j.optString("chuan") != "paos-cachlam-bai/1") return
        p.edit().putString("bai", (j.optJSONObject("bai") ?: JSONObject()).toString()).putLong("luc", now).apply()
    }
}
