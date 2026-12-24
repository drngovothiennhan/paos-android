package com.drtamphuc.aiteam.os.brain

import android.content.Context
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Sổ lỗi: chỗ PAOS làm chưa tới (trả lời "chưa làm được", phải hỏi lại, bị hoàn tác, bị sửa ý) được máy tự ghi,
 * xoá tên liên lạc và khoá, rồi gửi về AI Team để sửa. Tắt cùng công tắc "gom ca"; bản cộng đồng không gửi.
 */
object SoLoi {
    data class Loi(val loai: String, val cau: String, val dap: String, val ngay: String)

    const val TOI_DA = 200
    private const val HOI_LAI_TU = 8_000L
    private const val HOI_LAI_DEN = 5 * 60_000L
    private val HUT = Regex("chưa (làm|đọc|lấy|xử lý|tải) được|chưa hiểu ý|không trả dữ liệu|gặp lỗi khi", RegexOption.IGNORE_CASE)

    private fun khoa(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9]+"), " ").trim()

    /** Loại lỗi của một lượt trả lời, null nếu lượt đó ổn. Chỉ xét đầu câu: bài dài nhắc chữ "chưa làm được" không phải lỗi. */
    fun loaiCua(dap: String, loiMay: Boolean): String? = when {
        loiMay -> "loi_tra_loi"
        HUT.containsMatchIn(dap.take(160)) -> "chua_lam"
        else -> null
    }

    fun laHoiLai(truoc: String, luc: Long, cau: String, nay: Long) =
        khoa(cau).length >= 8 && khoa(cau) == khoa(truoc) && nay - luc in HOI_LAI_TU..HOI_LAI_DEN

    /** Thêm vào sổ, mỗi ngày một câu một loại chỉ ghi một lần. */
    fun them(so: List<Loi>, loai: String, cau: String, dap: String, ngay: String): List<Loi> {
        val c = ThuThapCa.lamSach(cau).take(300); val k = khoa(c)
        if (k.isEmpty() || so.any { it.loai == loai && it.ngay == ngay && khoa(it.cau) == k }) return so
        return (so + Loi(loai, c, ThuThapCa.lamSach(dap).take(300), ngay)).takeLast(TOI_DA)
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_so_loi", Context.MODE_PRIVATE)

    fun tai(c: Context): List<Loi> = runCatching {
        val a = JSONArray(prefs(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Loi(it.getString("loai"), it.getString("cau"), it.optString("dap"), it.optString("ngay")) }
    }.getOrDefault(emptyList())

    private fun json(ds: List<Loi>) = JSONArray(ds.map { JSONObject().put("loai", it.loai).put("cau", it.cau).put("dap", it.dap).put("ngay", it.ngay) })

    private fun luu(c: Context, ds: List<Loi>) = prefs(c).edit().putString("ds", json(ds).toString()).apply()

    @Synchronized fun ghi(c: Context, loai: String, cau: String, dap: String = "") {
        if (ThuThapCa.bat(c)) runCatching { luu(c, them(tai(c), loai, cau, dap, LocalDate.now().toString())) }
    }

    /** Gọi khi người dùng gửi một câu: hỏi y câu vừa hỏi nghĩa là lần trước chưa được. */
    @Synchronized fun hoi(c: Context, cau: String, nay: Long = System.currentTimeMillis()) {
        val p = prefs(c)
        if (laHoiLai(p.getString("cau", "").orEmpty(), p.getLong("luc", 0), cau, nay)) ghi(c, "hoi_lai", cau)
        p.edit().putString("cau", ThuThapCa.lamSach(cau).take(300)).putLong("luc", nay).apply()
    }

    fun xet(c: Context, cau: String, dap: String, loiMay: Boolean = false) {
        if (cau.isNotBlank()) loaiCua(dap, loiMay)?.let { ghi(c, it, cau, dap) }
    }

    /** Gửi phần chưa gửi; gửi được mới bỏ khỏi sổ. */
    fun gui(c: Context, post: (JSONObject) -> Unit) {
        val ds = tai(c)
        if (ds.isEmpty() || !ThuThapCa.bat(c)) return
        post(JSONObject().put("ds", json(ds)))
        synchronized(this) { luu(c, tai(c) - ds.toSet()) }
    }
}
