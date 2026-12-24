package com.drtamphuc.aiteam.os.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Bảng tin của widget khi không có việc gì: tin RSS công khai (VnExpress) đổi mỗi lần widget làm mới,
 * mất mạng thì hiện mẹo sống khỏe có sẵn. Có việc/thông báo thì danh sách che bảng tin (ẩn tự động).
 * Facebook không cho app khác đọc bảng tin nếu không đăng nhập API riêng, nên không lấy từ Facebook.
 */
object BangTinWidget {
    data class Tin(val tieuDe: String, val moTa: String, val nguon: String, val link: String, val ts: Long)

    private val NGUON = listOf(
        "VnExpress" to "https://vnexpress.net/rss/tin-moi-nhat.rss",
        "VnExpress Sức khỏe" to "https://vnexpress.net/rss/suc-khoe.rss",
    )
    private const val HAN_MS = 30 * 60_000L
    private const val PREF = "bang_tin_widget"

    /** Mẹo chung, không có liều thuốc hay chẩn đoán: dùng khi chưa tải được tin. */
    val MEO = listOf(
        "Uống một cốc nước ấm sau khi thức dậy giúp cơ thể tỉnh táo hơn.",
        "Cứ 30 phút ngồi, đứng dậy đi lại 2–3 phút cho máu lưu thông.",
        "Nhìn xa 20 giây sau mỗi 20 phút nhìn màn hình để mắt đỡ mỏi.",
        "Ăn chậm, nhai kỹ giúp tiêu hoá tốt và no lâu hơn.",
        "Ngủ trước 23 giờ giúp cơ thể hồi phục tốt hơn.",
        "Hít thở sâu 5 lần bằng bụng khi thấy căng thẳng.",
        "Đi bộ nhanh 30 phút mỗi ngày tốt cho tim mạch.",
        "Ra nắng sớm 10–15 phút giúp tinh thần sảng khoái.",
        "Giữ ấm cổ, bàn chân khi trời lạnh, nhất là người lớn tuổi.",
        "Ghi 3 việc quan trọng nhất trong ngày vào Việc hôm nay để không quên.",
    )

    private fun pref(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun daLuu(c: Context): List<Tin> = runCatching {
        val a = JSONArray(pref(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Tin(it.getString("t"), it.optString("m"), it.optString("n"), it.optString("l"), it.optLong("ts")) }
    }.getOrDefault(emptyList())

    /** Tải lại tin khi quá 30 phút (gọi từ luồng nền). Lỗi mạng thì giữ tin cũ. */
    fun lamMoiNeuCu(c: Context, now: Long = System.currentTimeMillis()) {
        val p = pref(c)
        if (now - p.getLong("luc", 0) < HAN_MS) return
        p.edit().putLong("luc", now).apply()
        val tin = NGUON.flatMap { (ten, url) -> runCatching { docRss(tai(url), ten) }.getOrDefault(emptyList()) }
        if (tin.isEmpty()) return
        val gop = tin.distinctBy { it.link }.sortedByDescending { it.ts }.take(30)
        val a = JSONArray()
        gop.forEach { a.put(JSONObject().put("t", it.tieuDe).put("m", it.moTa).put("n", it.nguon).put("l", it.link).put("ts", it.ts)) }
        p.edit().putString("ds", a.toString()).apply()
    }

    private fun tai(url: String): String {
        val k = URL(url).openConnection() as HttpURLConnection
        k.connectTimeout = 5000; k.readTimeout = 5000
        k.setRequestProperty("User-Agent", "PAOS-widget")
        return try { k.inputStream.bufferedReader().use { it.readText() } } finally { k.disconnect() }
    }

    private fun the(item: String, ten: String): String =
        Regex("<$ten[^>]*>([\\s\\S]*?)</$ten>").find(item)?.groupValues?.get(1).orEmpty()

    internal fun sach(s: String): String = s.replace("<![CDATA[", "").replace("]]>", "")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ").trim()

    /** Đọc RSS 2.0 bằng chuỗi (thuần Kotlin, kiểm thử được không cần máy). */
    fun docRss(xml: String, nguon: String): List<Tin> =
        Regex("<item>([\\s\\S]*?)</item>").findAll(xml).mapNotNull { m ->
            val it = m.groupValues[1]
            val t = sach(the(it, "title")); val l = sach(the(it, "link"))
            if (t.isBlank() || !l.startsWith("http")) null
            else Tin(t, sach(the(it, "description")).take(220), nguon, l, ngay(sach(the(it, "pubDate"))))
        }.toList()

    private fun ngay(s: String): Long = runCatching {
        java.time.ZonedDateTime.parse(s, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
    }.getOrDefault(0L)

    /** Tin hiện ở lượt vẽ này: đổi theo phút; chưa có tin thì null (dùng mẹo). */
    fun chon(ds: List<Tin>, now: Long = System.currentTimeMillis()): Tin? =
        if (ds.isEmpty()) null else ds[((now / 60_000L) % ds.size).toInt()]

    fun meo(now: Long = System.currentTimeMillis()): String = MEO[((now / 60_000L) % MEO.size).toInt()]

    fun truoc(ts: Long, now: Long = System.currentTimeMillis()): String {
        if (ts <= 0) return ""
        val ph = (now - ts) / 60_000L
        return when { ph < 1 -> "vừa xong"; ph < 60 -> "$ph phút trước"; ph < 24 * 60 -> "${ph / 60} giờ trước"; else -> "${ph / 1440} ngày trước" }
    }
}
