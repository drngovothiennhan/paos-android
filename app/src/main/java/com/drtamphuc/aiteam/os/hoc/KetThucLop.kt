package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Buổi học tan sớm hơn lịch: người học bấm "Đã kết thúc", hoặc bot ghi bài đã rời phòng.
 * Từ lúc đó mọi nơi thôi nói "đang học". Chỉ nhớ trong ngày, không đụng lịch, bản ghi hay biên bản.
 */
object KetThucLop {
    /** [tuBot]: bot báo thì hiện thẻ "Buổi học kết thúc lúc…"; tự bấm thì ẩn luôn. */
    data class Muc(val khoa: String, val mon: String, val luc: Long, val tuBot: Boolean, val an: Boolean = false, val xong: Boolean = false) {
        fun gio(z: ZoneId = ZoneId.systemDefault()): String = Instant.ofEpochMilli(luc).atZone(z).let { "%02d:%02d".format(it.hour, it.minute) }
    }

    private const val TEN = "paos_ket_thuc_lop"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(TEN, Context.MODE_PRIVATE)
    fun khoa(n: LocalDate, b: Buoi) = "$n|${b.bd}|${b.mon.trim().lowercase()}"

    /** Mục của hôm nay, kể cả đã xoá thẻ: vẫn phải nhớ là buổi đó đã xong. */
    private fun doc(c: Context, n: LocalDate): List<Pair<Muc, Boolean>> = runCatching {
        val a = JSONArray(prefs(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getString("k").startsWith("$n|") }.map {
            Muc(it.getString("k"), it.optString("mon"), it.optLong("luc"), it.optBoolean("bot"), it.optBoolean("an"), it.optBoolean("bb")) to it.optBoolean("xoa")
        }
    }.getOrDefault(emptyList())

    private fun ghi(c: Context, ds: List<Pair<Muc, Boolean>>) {
        val a = JSONArray()
        ds.forEach { (m, xoa) -> a.put(JSONObject().put("k", m.khoa).put("mon", m.mon).put("luc", m.luc).put("bot", m.tuBot).put("an", m.an).put("bb", m.xong).put("xoa", xoa)) }
        prefs(c).edit().putString("ds", a.toString()).apply()
    }

    fun tai(c: Context, n: LocalDate = LocalDate.now()): List<Muc> = doc(c, n).filter { !it.second }.map { it.first }
    fun khoaXong(c: Context, n: LocalDate = LocalDate.now()): Set<String> = doc(c, n).map { it.first.khoa }.toSet()

    /** Lịch trong ngày bỏ các buổi đã tan: dùng cho chỗ nói "đang diễn ra" hay mời vào phòng. */
    fun conLai(ds: List<com.drtamphuc.aiteam.os.device.LichMay.SuKien>, daXong: Set<String>, z: ZoneId = ZoneId.systemDefault()) = if (daXong.isEmpty()) ds else ds.filter { e ->
        val t = Instant.ofEpochMilli(e.batDau).atZone(z)
        listOf(e.tieu, LichTruong.tach(e.tieu).mon).none { "${t.toLocalDate()}|${t.hour * 60 + t.minute}|${it.trim().lowercase()}" in daXong }
    }

    fun bam(c: Context, b: Buoi, luc: Long = System.currentTimeMillis(), n: LocalDate = LocalDate.now()) {
        val k = khoa(n, b)
        ghi(c, doc(c, n).filter { it.first.khoa != k } + (Muc(k, b.mon, luc, false, an = true) to false))
    }
    /** Cất khỏi Trang chủ, vẫn xem lại được ở màn HIU TMC. */
    fun an(c: Context, k: String, n: LocalDate = LocalDate.now()) = ghi(c, doc(c, n).map { if (it.first.khoa == k) it.first.copy(an = true) to it.second else it })
    /** Bỏ hẳn thẻ báo. Bản ghi âm và biên bản không bị xoá. */
    fun xoa(c: Context, k: String, n: LocalDate = LocalDate.now()) = ghi(c, doc(c, n).map { if (it.first.khoa == k) it.first to true else it })
    /** Bấm nhầm "Đã kết thúc": trả buổi học lại như cũ. */
    fun moLai(c: Context, k: String, n: LocalDate = LocalDate.now()) = ghi(c, doc(c, n).filter { it.first.khoa != k })

    /** Phiên bot ghi bài đọc từ máy chủ. [ketThuc] = 0 là máy chủ chưa ghi giờ. */
    data class Phien(val batDau: Long, val ketThuc: Long, val trangThai: String, val daVao: Boolean)
    private val DANG = setOf("dang-vao", "cho-duyet-phong", "dang-hop")
    private val XONG = setOf("ket-thuc", "dang-chep-loi", "dang-tom-tat", "xong", "gian-doan")

    /**
     * Buổi nào hôm nay bot đã rời phòng. Bot vào lại nhiều lần trong một buổi thì lấy phiên cuối; còn phiên đang chạy thì chưa coi là tan.
     * Bot rớt trong 15 phút đầu là sự cố vào phòng, không phải tan học.
     */
    fun tuPhien(buoi: List<Buoi>, n: LocalDate, phien: List<Phien>, now: Long, z: ZoneId = ZoneId.systemDefault()): List<Muc> {
        fun ms(p: Int) = n.atTime(p / 60, p % 60).atZone(z).toInstant().toEpochMilli()
        return buoi.filter { !it.thi }.mapNotNull { b ->
            val cua = phien.filter { it.batDau in (ms(b.bd) - 45 * 60_000L) until ms(b.kt) }
            if (cua.any { it.trangThai in DANG }) return@mapNotNull null
            val cuoi = cua.filter { it.trangThai in XONG && it.daVao }.maxByOrNull { it.batDau } ?: return@mapNotNull null
            val luc = cuoi.ketThuc.takeIf { it > 0 } ?: now
            if (luc < ms(b.bd) + 15 * 60_000L) null else Muc(khoa(n, b), b.mon, luc, true, xong = cuoi.trangThai == "xong")
        }
    }

    fun docPhien(a: JSONArray?): List<Phien> = (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it) }
        .map { Phien(it.optLong("batDau"), it.optLong("ketThuc"), it.optString("trangThai"), it.optBoolean("daVaoPhong")) }

    /** Ghép tin từ bot. Buổi người học đã tự bấm thì giữ nguyên. Trả true khi có gì đổi. */
    fun ghep(c: Context, moi: List<Muc>, n: LocalDate = LocalDate.now()): Boolean {
        val cu = doc(c, n); val ds = cu.toMutableList()
        moi.forEach { m ->
            val i = ds.indexOfFirst { it.first.khoa == m.khoa }
            if (i < 0) ds += m to false
            else if (ds[i].first.tuBot) ds[i] = m.copy(an = ds[i].first.an) to ds[i].second
        }
        if (ds == cu) return false
        ghi(c, ds); return true
    }
}
