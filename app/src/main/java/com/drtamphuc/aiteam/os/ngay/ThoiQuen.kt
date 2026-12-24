package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.IsoFields

/**
 * Học thói quen dùng app: chỉ đếm (màn hay mở, giờ dùng, loại câu hỏi, nguồn thông báo hay bấm, giờ xong việc),
 * không ghi nội dung. AI trên máy dùng để xếp thông báo và nhắc đúng lúc; bản tổng mỗi ngày gửi về máy chủ AI Team
 * (chỉ máy đã ghép, không phải bản cộng đồng) để cải tiến app. Tắt được ở Cài đặt.
 */
object ThoiQuen {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_thoi_quen", Context.MODE_PRIVATE)
    fun bat(c: Context) = prefs(c).getBoolean("bat", true)
    fun datBat(c: Context, b: Boolean) = prefs(c).edit().putBoolean("bat", b).apply()

    private fun tuan(d: LocalDate) = "${d.get(IsoFields.WEEK_BASED_YEAR)}-W${d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"

    @Synchronized
    fun ghi(c: Context, nhom: String, khoa: String, nay: LocalDate = LocalDate.now(), gio: Int = LocalTime.now().hour) {
        if (!bat(c) || khoa.isBlank()) return
        val j = doc(c, nay)
        val n = j.optJSONObject(nhom) ?: JSONObject().also { j.put(nhom, it) }
        n.put(khoa.take(40), n.optInt(khoa.take(40)) + 1)
        val g = j.optJSONObject("gio") ?: JSONObject().also { j.put("gio", it) }
        g.put(gio.toString(), g.optInt(gio.toString()) + 1)
        prefs(c).edit().putString("d", j.toString()).apply()
    }

    /** Dữ liệu tuần này; sang tuần mới thì cất tuần trước vào "truoc" và bắt đầu lại. */
    private fun doc(c: Context, nay: LocalDate): JSONObject {
        val j = runCatching { JSONObject(prefs(c).getString("d", "{}").orEmpty()) }.getOrDefault(JSONObject())
        if (j.optString("tuan") == tuan(nay)) return j
        if (j.has("tuan")) prefs(c).edit().putString("truoc", j.toString()).apply()
        return JSONObject().put("tuan", tuan(nay))
    }

    private val TEN = mapOf("notes" to "Ghi chú", "tasks" to "Việc", "assistant" to "Trợ lý", "inbox" to "Thông báo", "record" to "Ghi âm",
        "buoi-hoc" to "Buổi học", "tri-thuc" to "Tri thức", "y-khoa" to "Kho y khoa", "lich" to "Lịch", "thu-muc" to "Thư mục", "office" to "Văn phòng",
        "scan" to "Quét chữ", "sang" to "Sáng nay", "khep" to "Khép ngày", "studio" to "Studio", "settings" to "Cài đặt", "memory" to "Trí nhớ")
    fun moMan(c: Context, route: String) { TEN[route]?.let { ghi(c, "man", it) } }
    fun hoi(c: Context, loai: String) = ghi(c, "hoi", loai)
    fun bamThongBao(c: Context, nguon: String) = ghi(c, "bam", nguon)
    fun xongViec(c: Context) = ghi(c, "xong", LocalTime.now().hour.toString())

    fun duLieu(c: Context, nay: LocalDate = LocalDate.now()): JSONObject = doc(c, nay)

    /** Nguồn thông báo hay bấm → trọng số 0–3 cho việc xếp. */
    fun trongSoNguon(j: JSONObject): Map<String, Int> {
        val b = j.optJSONObject("bam") ?: return emptyMap()
        val tong = b.keys().asSequence().sumOf { b.optInt(it) }.coerceAtLeast(1)
        return b.keys().asSequence().associateWith { (b.optInt(it) * 6 / tong).coerceIn(0, 3) }
    }

    private fun top(j: JSONObject?, n: Int): List<String> = j?.keys()?.asSequence()?.sortedByDescending { j.optInt(it) }?.take(n)?.toList().orEmpty()

    /** Một câu tóm thói quen cho ngữ cảnh AI trên máy (khuôn trùng dữ liệu huấn luyện). Chưa đủ dữ liệu thì rỗng. */
    fun tomTat(j: JSONObject): String {
        val phan = mutableListOf<String>()
        top(j.optJSONObject("man"), 3).takeIf { it.isNotEmpty() }?.let { phan += "hay mở ${it.joinToString(", ")}" }
        top(j.optJSONObject("gio"), 2).takeIf { it.isNotEmpty() }?.let { phan += "dùng nhiều lúc ${it.sortedBy { g -> g.toInt() }.joinToString(" và ") { g -> "$g giờ" }}" }
        top(j.optJSONObject("hoi"), 2).takeIf { it.isNotEmpty() }?.let { phan += "hay hỏi ${it.joinToString(", ")}" }
        top(j.optJSONObject("bam"), 2).takeIf { it.isNotEmpty() }?.let { phan += "hay xem thông báo ${it.joinToString(", ")}" }
        top(j.optJSONObject("xong"), 1).takeIf { it.isNotEmpty() }?.let { phan += "thường xong việc lúc ${it[0]} giờ" }
        return phan.joinToString("; ").let { if (it.isEmpty()) "" else "$it." }
    }

    /** Gửi bản tổng (chỉ con số) về máy chủ mỗi ngày một lần. */
    fun guiNeuDenHan(c: Context, gui: (JSONObject) -> Unit, nay: LocalDate = LocalDate.now()) {
        if (!bat(c) || prefs(c).getString("gui_ngay", "") == nay.toString()) return
        val j = duLieu(c, nay)
        if (j.length() <= 1) return
        gui(JSONObject().put("ngay", nay.toString()).put("thoiQuen", j).put("tomTat", tomTat(j)))
        prefs(c).edit().putString("gui_ngay", nay.toString()).apply()
    }
}
