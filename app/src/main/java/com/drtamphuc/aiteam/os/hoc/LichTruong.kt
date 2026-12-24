package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Lịch học, lịch thi theo ngày thật, lấy từ Google Lịch mà One Uni đồng bộ ([LichGoogle]); dự phòng là ảnh chụp màn "Lịch học/ lịch thi".
 * Chỉ nằm trên máy. Thiếu ngày, giờ hoặc tên môn thì bỏ, không đoán.
 */
object LichTruong {
    data class Muc(val ngay: LocalDate, val bd: Int, val kt: Int, val mon: String, val noi: String = "", val thi: Boolean = false, val ma: String = "", val nghi: Boolean = false, val truc: Boolean = false, val link: String = "") {
        fun buoi() = Buoi(ngay.dayOfWeek.value, bd, kt, mon, noi, thi, truc, link, taiLop = !truc && !thi)
    }

    private val NGAY = Regex("""(?:thứ|th|t|chủ nhật|cn)\s*\.?\s*\d?\s*,\s*(\d{1,2})/(\d{1,2})(?:/(\d{4}))?""", RegexOption.IGNORE_CASE)
    private val LOAI = Regex("""^[•·\s]*Lịch (?!học\s*/)(?!hôm)(?!sắp)(?!học sắp)(\p{L}+)""", RegexOption.IGNORE_CASE)
    private val GIO = Regex("""(?<!\d)(\d{1,2})[:gh](\d{2})\s*[-–—]\s*(\d{1,2})[:gh](\d{2})(?!\d)""")
    private val TIET = Regex("""^\W*Tiết\s*\d""", RegexOption.IGNORE_CASE)
    private val PHONG = Regex("""(Phòng\s.+)""", RegexOption.IGNORE_CASE)
    private val GIO_THI = Regex("""Giờ thi\s*(\d{1,2})\s*[:gh]\s*(\d{2})""", RegexOption.IGNORE_CASE)
    private val DAI_THI = Regex("""Thời gian thi\s*(\d{1,3})""", RegexOption.IGNORE_CASE)
    private val MA = Regex("""Mã lớp HP\s*(\w+)""", RegexOption.IGNORE_CASE)
    private val NGHI = Regex("""(?<!\p{L})(huỷ|hủy|nghỉ|tạm ngưng|tạm hoãn|hoãn)(?!\p{L})""", RegexOption.IGNORE_CASE)
    private val NAM = Regex("""(?:/|tháng \d{1,2}, )(20\d{2})""")

    private val DAU_TEN = Regex("""^[^\p{L}\d]*(?:lịch\s+(?:học|thi|trực tuyến|online|thực hành|bù|học bù)(?!\p{L})|thi(?!\p{L})|học\s*[:\-–|\]])\s*[:\-–|\]]*\s*""", RegexOption.IGNORE_CASE)
    private val MA_CUOI = Regex("""\s*[(\[]\s*(\d{4,6}[A-Z]{2,4}\d{3,8})\s*[)\]]\s*$""")
    private val TRUC = Regex("""trực tuyến|online|e-?learning""", RegexOption.IGNORE_CASE)

    data class Ten(val mon: String, val ma: String, val truc: Boolean)
    /** "Lịch trực tuyến: Nội cơ sở II (26221MD324502)" → tên môn sạch, mã lớp, học trực tuyến. */
    fun tach(tieu: String): Ten {
        val ma = MA_CUOI.find(tieu)
        val sach = tieu.replace(MA_CUOI, "").replace(DAU_TEN, "").trim()
        return Ten(sach.ifBlank { tieu.trim() }, ma?.groupValues?.get(1).orEmpty(), TRUC.containsMatchIn(tieu))
    }

    /** [khoi]: chữ của từng ô trên màn hình (Trợ năng), hoặc một khối duy nhất là chữ quét từ ảnh. */
    fun doc(khoi: List<String>, nay: LocalDate): List<Muc> {
        val nam = khoi.firstNotNullOfOrNull { NAM.find(it) }?.groupValues?.get(1)?.toInt()
        fun ngay(m: MatchResult): LocalDate? {
            val (d, t) = m.groupValues[1].toInt() to m.groupValues[2].toInt()
            val co = m.groupValues[3].toIntOrNull()
            // Không ghi năm (tuần vắt qua Tết dương lịch): chọn năm làm ngày gần mốc đang xem nhất.
            val moc = if (nam == null || nam == nay.year) nay else LocalDate.of(nam, if (nam > nay.year) 1 else 12, 15)
            return (if (co != null) listOf(co) else listOf(moc.year - 1, moc.year, moc.year + 1))
                .mapNotNull { runCatching { LocalDate.of(it, t, d) }.getOrNull() }.minByOrNull { abs(ChronoUnit.DAYS.between(moc, it)) }
        }
        val ra = mutableListOf<Muc>()
        var dang: LocalDate? = null
        khoi.filterNot { it.contains(Regex("""\nTab \d""")) }.forEach { k ->
            val dong = k.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val dau = dong.indices.filter { LOAI.containsMatchIn(dong[it]) }
            // Ô Trợ năng ghi ngày ở cuối ô, ảnh quét ghi ngày phía trên: một ca thì ngày nằm đâu trong khối cũng là của ca đó.
            if (dau.size <= 1) dong.firstNotNullOfOrNull { NGAY.find(it) }?.let { dang = ngay(it) }
            dong.forEachIndexed { i, d ->
                if (dau.size > 1) NGAY.find(d)?.let { dang = ngay(it) }
                if (i in dau) dang?.let { n -> ca(dong.subList(i, dau.firstOrNull { it > i } ?: dong.size), n)?.let(ra::add) }
            }
        }
        return ra.distinct().sortedWith(compareBy({ it.ngay }, { it.bd }))
    }

    private fun ca(d: List<String>, ngay: LocalDate): Muc? {
        val lien = d.joinToString(" ")
        val thi = LOAI.find(d[0])!!.groupValues[1].equals("thi", true)
        val iMon = d.indexOfFirst { GIO.containsMatchIn(it) || TIET.containsMatchIn(it) }.takeIf { it >= 2 } ?: return null
        val mon = d[iMon - 1].trim(' ', '•', '·')
        fun p(h: String, m: String) = (h.toInt() * 60 + m.toInt()).takeIf { h.toInt() < 24 && m.toInt() < 60 }
        val g = GIO.find(lien); val gt = GIO_THI.find(lien)
        val bd = (if (g != null) p(g.groupValues[1], g.groupValues[2]) else gt?.let { p(it.groupValues[1], it.groupValues[2]) }) ?: return null
        val kt = if (g != null) p(g.groupValues[3], g.groupValues[4]) ?: return null else minOf(bd + (DAI_THI.find(lien)?.groupValues?.get(1)?.toInt() ?: 60), 1439)
        if (kt <= bd || mon.length < 2) return null
        val phong = d.firstNotNullOfOrNull { PHONG.find(it) }?.value.orEmpty().trim()
        return Muc(ngay, bd, kt, mon.take(80), phong.take(60), thi, MA.find(lien)?.groupValues?.get(1).orEmpty(), d.subList(0, iMon - 1).any { NGHI.containsMatchIn(it) }, TRUC.containsMatchIn(d[0]))
    }

    /** Một dòng chữ OCR và khung của nó trên ảnh. */
    data class Dong(val chu: String, val trai: Int, val tren: Int, val duoi: Int)

    /** OCR trả chữ theo cụm nên hay lẫn cột (giờ một nơi, phòng một nẻo). Xếp lại theo hàng trên ảnh, trong hàng từ trái sang phải. */
    fun xepDong(ds: List<Dong>): String {
        val hang = mutableListOf<MutableList<Dong>>()
        ds.sortedBy { it.tren + it.duoi }.forEach { d ->
            val h = hang.lastOrNull()?.takeIf { val m = it.first(); abs((m.tren + m.duoi) - (d.tren + d.duoi)) < minOf(m.duoi - m.tren, d.duoi - d.tren) }
            if (h != null) h += d else hang += mutableListOf(d)
        }
        return hang.joinToString("\n") { h -> h.sortedBy { it.trai }.joinToString("\n") { it.chu } }
    }

    private val DUOI = Regex("""^(.*\s)([Il1|]{1,4})$""")
    /** OCR hay đọc "II" thành "lIl". Chỉ nắn khi đúng một môn khác cùng phần đầu có đuôi La Mã sạch; không thì để nguyên cho người dùng thấy. */
    fun nan(ds: List<Muc>, biet: List<Muc> = emptyList()): List<Muc> {
        val sach = (ds + biet).map { it.mon }.filter { m -> DUOI.find(m)?.groupValues?.get(2)?.all { it == 'I' } == true }.distinct()
        return ds.map { m ->
            val g = DUOI.find(m.mon)?.groupValues ?: return@map m
            if (g[2].all { it == 'I' }) return@map m
            sach.filter { it.startsWith(g[1]) && !it.removePrefix(g[1]).contains(' ') }.singleOrNull()?.let { m.copy(mon = it) } ?: m
        }.distinct()
    }

    data class Gop(val ds: List<Muc>, val doi: List<String>)

    private fun ten(m: Muc) = "${if (m.thi) "Thi " else ""}${m.mon} ${m.ngay.dayOfMonth}/${m.ngay.monthValue}"

    /**
     * Nhập lịch mới vào lịch cũ. [tron] = khoảng ngày vừa đọc trọn vẹn: ca cũ không còn trong đó là đã bị gỡ.
     * Đọc lẻ (người dùng tự lướt One Uni) thì chỉ thêm và sửa, không gỡ.
     */
    fun gop(cu: List<Muc>, moi: List<Muc>, nay: LocalDate, tron: ClosedRange<LocalDate>? = null): Gop {
        val doi = mutableListOf<String>(); val bo = mutableSetOf<Muc>()
        moi.groupBy { Triple(it.ngay, it.mon, it.thi) }.forEach { (k, m) ->
            val c = cu.filter { Triple(it.ngay, it.mon, it.thi) == k }
            if (c.size == 1 && m.size == 1 && c[0] != m[0]) {
                bo += c[0]
                if (!m[0].ngay.isBefore(nay)) doi += when {
                    m[0].nghi && !c[0].nghi -> "${ten(m[0])}: nghỉ"
                    m[0].bd != c[0].bd -> "${ten(m[0])}: đổi giờ thành ${ThoiKhoaBieu.phut(m[0].bd)}"
                    m[0].truc != c[0].truc -> "${ten(m[0])}: " + if (m[0].truc) "chuyển sang học trực tuyến" else "chuyển sang học tại ${m[0].noi.ifBlank { "lớp" }}"
                    m[0].noi != c[0].noi -> "${ten(m[0])}: đổi phòng thành ${m[0].noi}"
                    else -> return@forEach
                }
            }
        }
        if (tron != null) cu.filter { it.ngay in tron && it !in bo && it !in moi }.forEach { x -> bo += x; if (!x.ngay.isBefore(nay) && moi.none { it.ngay == x.ngay && it.mon == x.mon && it.bd == x.bd }) doi += "${ten(x)}: không còn trên lịch trường" }
        val giu = nay.minusDays(30)
        return Gop((cu.filter { it !in bo } + moi).distinct().filter { !it.ngay.isBefore(giu) }.sortedWith(compareBy({ it.ngay }, { it.bd })), doi)
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_lich_truong", Context.MODE_PRIVATE)
    fun luc(c: Context): Long = prefs(c).getLong("luc", 0L)

    fun tai(c: Context): List<Muc> = runCatching {
        val a = JSONArray(prefs(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            // Bản trước 2.41 lưu cả "Lịch trực tuyến:" và mã lớp trong tên: làm sạch khi đọc để không báo nhầm "lịch thay đổi".
            val t = tach(it.getString("m"))
            Muc(LocalDate.parse(it.getString("d")), it.getInt("b"), it.getInt("k"), t.mon, it.optString("n"), it.optBoolean("t"), it.optString("h").ifBlank { t.ma }, it.optBoolean("x"), it.optBoolean("o") || t.truc, it.optString("l"))
        }
    }.getOrDefault(emptyList())

    /** Lưu và hẹn lại giờ nhắc; trả về các thay đổi đáng báo. */
    fun nhap(c: Context, moi: List<Muc>, tron: ClosedRange<LocalDate>? = null, nay: LocalDate = LocalDate.now()): List<String> {
        if (moi.isEmpty()) return emptyList()
        val g = gop(tai(c), moi, nay, tron)
        val a = JSONArray(); g.ds.forEach { a.put(JSONObject().put("d", it.ngay.toString()).put("b", it.bd).put("k", it.kt).put("m", it.mon).put("n", it.noi).put("t", it.thi).put("h", it.ma).put("x", it.nghi).put("o", it.truc).put("l", it.link)) }
        prefs(c).edit().putString("ds", a.toString()).putLong("luc", System.currentTimeMillis()).apply()
        NhacHoc.hen(c)
        return g.doi
    }

    fun xoa(c: Context) { prefs(c).edit().clear().apply(); NhacHoc.hen(c) }
}
