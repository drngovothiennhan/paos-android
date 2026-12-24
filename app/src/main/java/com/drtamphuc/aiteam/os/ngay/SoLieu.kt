package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/**
 * Bộ đếm theo ngày, chỉ là các con số nằm trên máy (không có nội dung, không gửi đi đâu).
 * Nuôi báo cáo tuần. Giữ tối đa 120 ngày gần nhất.
 */
object SoLieu {
    enum class Loai { VIEC_XONG, XEM_SANG, KHEP_NGAY, HOI_TRO_LY, DAY_LAI }

    private const val GIU_NGAY = 120L
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_so_lieu", Context.MODE_PRIVATE)
    private fun doc(c: Context): JSONObject = runCatching { JSONObject(prefs(c).getString("d", "{}").orEmpty()) }.getOrDefault(JSONObject())

    @Synchronized
    private fun sua(c: Context, ngay: LocalDate, loai: Loai, doi: Int) {
        val j = doc(c)
        val k = ngay.toString()
        val o = j.optJSONObject(k) ?: JSONObject()
        o.put(loai.name, maxOf(0, o.optInt(loai.name, 0) + doi))
        j.put(k, o)
        val moiNhat = j.keys().asSequence().maxOrNull()?.let { LocalDate.parse(it) } ?: ngay
        val han = moiNhat.minusDays(GIU_NGAY).toString()
        j.keys().asSequence().filter { it < han }.toList().forEach { j.remove(it) }
        prefs(c).edit().putString("d", j.toString()).apply()
    }

    fun cong(c: Context, loai: Loai, ngay: LocalDate = LocalDate.now(), n: Int = 1) = sua(c, ngay, loai, n)
    fun tru(c: Context, loai: Loai, ngay: LocalDate = LocalDate.now()) = sua(c, ngay, loai, -1)

    /** Tổng một loại trong khoảng [tu, den], tính cả hai đầu. */
    fun dem(c: Context, loai: Loai, tu: LocalDate, den: LocalDate): Int {
        val j = doc(c)
        var s = 0
        var d = tu
        while (!d.isAfter(den)) { s += j.optJSONObject(d.toString())?.optInt(loai.name, 0) ?: 0; d = d.plusDays(1) }
        return s
    }

    /** Ngày nào trong khoảng có ít nhất một hoạt động. */
    fun ngayCoHoatDong(c: Context, tu: LocalDate, den: LocalDate): Int {
        val j = doc(c)
        var n = 0
        var d = tu
        while (!d.isAfter(den)) {
            val o = j.optJSONObject(d.toString())
            if (o != null && o.keys().asSequence().any { o.optInt(it, 0) > 0 }) n++
            d = d.plusDays(1)
        }
        return n
    }
}
