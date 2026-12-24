package com.drtamphuc.aiteam.os.note

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Lõi trình ghi chú kiểu sổ tay (23/12/2026), dùng chung cho app Ghi chú và Buổi học & họp.
 * Mọi toạ độ tính theo trang rộng [RONG] đơn vị nên đúng ở mọi cỡ màn hình, mức phóng và khi xuất PDF.
 * Trang là dữ liệu bất biến: hoàn tác chỉ là giữ lại danh sách cũ.
 */
const val RONG = 1000f
const val CAO = 1414f

enum class But(val ten: String, val day: Float) {
    MAY("Bút máy", 4f), BI("Bút bi", 3f), THU_PHAP("Thư pháp", 9f), CHI("Bút chì", 4f), CO("Cọ", 12f),
    DA_QUANG("Dạ quang", 26f), DANH_DAU("Bút đánh dấu", 18f);
    val sang get() = this == DA_QUANG || this == DANH_DAU
    /** Độ đậm khi tô: dạ quang phải nhìn xuyên thấy chữ. */
    val dam get() = when (this) { DA_QUANG -> 0.35f; DANH_DAU -> 0.6f; CHI -> 0.72f; else -> 1f }
}

enum class MauGiay(val ten: String) {
    TRON("Trơn"), KE("Kẻ ngang"), KE_RONG("Kẻ ngang rộng"), O_LY("Ô ly"), O_VUONG("Ô vuông"), O_NHO("Ô vuông nhỏ"), CHAM("Chấm"),
    CORNELL("Cornell"), HAI_COT("Hai cột"), VIEC("Danh sách việc"), NGAY("Kế hoạch ngày"), TUAN("Kế hoạch tuần"), NHAC("Khuông nhạc"), HOP("Biên bản họp")
}

sealed interface Vat {
    val id: String
    fun khung(): Rect
    fun bien(b: Bien): Vat
    fun sao(id: String): Vat
}

/** Phép dời, đổi cỡ, xoay quanh tâm ([x], [y]). */
data class Bien(val x: Float, val y: Float, val dx: Float = 0f, val dy: Float = 0f, val ti: Float = 1f, val goc: Float = 0f) {
    fun diem(px: Float, py: Float): Offset {
        val a = (px - x) * ti; val b = (py - y) * ti; val c = cos(goc); val s = sin(goc)
        return Offset(x + a * c - b * s + dx, y + a * s + b * c + dy)
    }
}

/** [d] = x0,y0,x1,y1…; [luc] lực nhấn từng điểm (rỗng nếu không có); [giay] mốc ghi âm lúc viết, -1 nếu không ghi; [ghi] tệp ghi âm. */
class Net(override val id: String, val but: But, val mau: Int, val day: Float, val d: FloatArray, val luc: FloatArray = FloatArray(0), val giay: Float = -1f, val ghi: String = "") : Vat {
    val so get() = d.size / 2
    /** Hình vẽ đã dựng, giữ lại để cuộn và phóng không phải tính lại. */
    @Transient var nho: Any? = null
    fun p(i: Int) = Offset(d[i * 2], d[i * 2 + 1])
    private val hop: Rect by lazy {
        var a = Float.MAX_VALUE; var b = Float.MAX_VALUE; var c = -Float.MAX_VALUE; var e = -Float.MAX_VALUE
        for (i in 0 until so) { a = min(a, d[i * 2]); c = max(c, d[i * 2]); b = min(b, d[i * 2 + 1]); e = max(e, d[i * 2 + 1]) }
        Rect(a - day / 2, b - day / 2, c + day / 2, e + day / 2)
    }
    override fun khung() = hop
    override fun bien(b: Bien): Net { val m = FloatArray(d.size); for (i in 0 until so) { val q = b.diem(d[i * 2], d[i * 2 + 1]); m[i * 2] = q.x; m[i * 2 + 1] = q.y }; return thay(d = m, day = day * b.ti) }
    override fun sao(id: String) = thay(id = id)
    fun thay(id: String = this.id, but: But = this.but, mau: Int = this.mau, day: Float = this.day, d: FloatArray = this.d, luc: FloatArray = this.luc) = Net(id, but, mau, day, d, luc, giay, ghi)
    override fun equals(other: Any?) = other is Net && other.id == id && other.mau == mau && other.day == day && other.but == but && other.d.contentEquals(d)
    override fun hashCode() = id.hashCode()
}

data class HopChu(override val id: String, val x: Float, val y: Float, val w: Float, val chu: String, val mau: Int, val co: Float = 30f, val dam: Boolean = false, val nghieng: Boolean = false, val gach: Boolean = false, val nen: Int = 0, val cao: Float = 44f, /** 0 trái, 1 giữa, 2 phải */ val canh: Int = 0, /** Chiều cao một hàng chữ khi nằm trên giấy kẻ, tính lại theo giấy nên không lưu; 0 là giấy không kẻ. */ val hang: Float = 0f) : Vat {
    override fun khung() = Rect(x, y, x + w, y + cao)
    override fun bien(b: Bien) = b.diem(x, y).let { copy(x = it.x, y = it.y, w = w * b.ti, co = co * b.ti, cao = cao * b.ti) }
    override fun sao(id: String) = copy(id = id)
}

/** [loai] "anh" hoặc "am". [tep] nằm trong thư mục tệp đính kèm của app. */
data class Hinh(override val id: String, val x: Float, val y: Float, val w: Float, val h: Float, val tep: String, val loai: String = "anh", val ten: String = "", val goc: Float = 0f) : Vat {
    override fun khung(): Rect {
        if (goc == 0f) return Rect(x, y, x + w, y + h)
        val c = Offset(x + w / 2, y + h / 2); val a = abs(cos(goc)); val s = abs(sin(goc)); val nw = w * a + h * s; val nh = w * s + h * a
        return Rect(c.x - nw / 2, c.y - nh / 2, c.x + nw / 2, c.y + nh / 2)
    }
    override fun bien(b: Bien): Hinh { val c = b.diem(x + w / 2, y + h / 2); val nw = w * b.ti; val nh = h * b.ti; return copy(x = c.x - nw / 2, y = c.y - nh / 2, w = nw, h = nh, goc = goc + b.goc) }
    override fun sao(id: String) = copy(id = id)
}

/** [pdf] = số thứ tự trang PDF làm nền, -1 nếu là giấy. */
data class Trang(val id: String, val vat: List<Vat> = emptyList(), val giay: MauGiay = MauGiay.TRON, val nen: Int = TRANG_NEN, val cao: Float = CAO, val pdf: Int = -1, val dau: Boolean = false, val anhNen: String = "", /** Khoảng cách dòng kẻ. */ val dong: Float = DONG_KE) {
    /** Hàng kẻ ở tung độ [y]: (khoảng cách, một dòng làm mốc); null nếu giấy không có hàng để bám. Vẽ giấy và đặt chữ cùng đọc ở đây. */
    fun ke(y: Float = 0f): Pair<Float, Float>? = if (pdf >= 0 || anhNen.isNotEmpty()) null else when (giay) {
        MauGiay.KE, MauGiay.HAI_COT -> dong to dong * 2
        MauGiay.KE_RONG -> Math.round(dong * 1.375f).toFloat().let { it to it * 2 }
        MauGiay.O_LY -> 48f to 48f
        MauGiay.O_VUONG, MauGiay.O_NHO -> 50f to 50f
        MauGiay.CHAM -> 40f to 40f
        MauGiay.CORNELL -> dong to 128f + dong
        MauGiay.VIEC -> 60f to 138f
        MauGiay.NGAY -> 74f to 130f
        MauGiay.HOP -> dong to (if (y < cao * 0.7f) 242f + dong else cao * 0.7f + 62f + dong)
        else -> null
    }
    /** Đặt hộp chữ cho chân chữ nằm trên dòng kẻ gần nhất. */
    fun nan(h: HopChu): HopChu {
        val (b, g) = ke(h.y) ?: return if (h.hang == 0f) h else h.copy(hang = 0f).let { it.copy(cao = VeTrang.caoChu(it)) }
        val hang = b * kotlin.math.ceil(h.co * 1.1f / b).coerceAtLeast(1f); var y = g + Math.round((h.y + hang - g) / b) * b - hang; while (y < 0f) y += b
        if (h.hang == hang && abs(h.y - y) < 0.06f) return h
        return h.copy(y = y, hang = hang).let { it.copy(cao = VeTrang.caoChu(it)) }
    }
    fun nan(): Trang { var doi = false; val v = vat.map { if (it is HopChu) nan(it).also { m -> if (m !== it) doi = true } else it }; return if (doi) copy(vat = v) else this }
}
const val DONG_KE = 48f; const val CO_CHU = 32f
const val TRANG_NEN = 0xFFFFFFFF.toInt()

object HinhHoc {
    fun toiDoan(p: Offset, a: Offset, b: Offset): Float {
        val dx = b.x - a.x; val dy = b.y - a.y; val l = dx * dx + dy * dy
        val t = if (l == 0f) 0f else (((p.x - a.x) * dx + (p.y - a.y) * dy) / l).coerceIn(0f, 1f)
        return hypot(p.x - a.x - dx * t, p.y - a.y - dy * t)
    }
    fun cham(n: Net, p: Offset, r: Float): Boolean {
        val k = n.khung(); if (p.x < k.left - r || p.x > k.right + r || p.y < k.top - r || p.y > k.bottom + r) return false
        val v = r + n.day / 2; if (n.so == 1) return (n.p(0) - p).getDistance() <= v
        for (i in 0 until n.so - 1) if (toiDoan(p, n.p(i), n.p(i + 1)) <= v) return true
        return false
    }
    fun trong(p: Offset, vung: List<Offset>): Boolean {
        var o = false; var j = vung.size - 1
        for (i in vung.indices) { val a = vung[i]; val b = vung[j]; if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) o = !o; j = i }
        return o
    }
    /** Vật có nằm trong vùng khoanh không. [motPhan]: chỉ cần chạm một phần; không thì phải nằm trọn (cho lệch một ít vì tay run). */
    fun trongVung(v: Vat, vung: List<Offset>, motPhan: Boolean): Boolean {
        if (vung.size < 3) return false
        val d = when (v) {
            is Net -> List(v.so) { v.p(it) }
            else -> v.khung().let { k -> listOf(k.topLeft, k.topRight, k.bottomLeft, k.bottomRight, k.center) }
        }
        val n = d.count { trong(it, vung) }
        return if (motPhan) n > 0 || (v !is Net && trong(v.khung().center, vung)) else n >= d.size * 0.85f
    }

    /** Tẩy theo vùng: cắt nét tại chỗ đầu tẩy đi qua, giữ các khúc còn lại. */
    fun catNet(n: Net, p: Offset, r: Float, ma: () -> String): List<Net>? {
        if (!cham(n, p, r)) return null
        // Chẻ nhỏ đoạn dài để vết tẩy tròn đúng cỡ dù nét viết nhanh chỉ có vài điểm.
        val x = ArrayList<Offset>(); val l = ArrayList<Float>(); val co = n.luc.size == n.so && n.so > 0; val buoc = max(1.5f, r / 3)
        for (i in 0 until n.so) {
            if (i > 0) { val a = n.p(i - 1); val b = n.p(i); val k = (hypot(b.x - a.x, b.y - a.y) / buoc).toInt(); for (q in 1 until k) { val t = q / k.toFloat(); x += Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t); if (co) l += n.luc[i - 1] + (n.luc[i] - n.luc[i - 1]) * t } }
            x += n.p(i); if (co) l += n.luc[i]
        }
        val ra = ArrayList<Net>(); var dau = -1
        fun chot(cuoi: Int) { if (dau >= 0 && cuoi - dau >= 2) ra += n.thay(id = ma(), d = FloatArray((cuoi - dau) * 2) { val q = x[dau + it / 2]; if (it % 2 == 0) q.x else q.y }, luc = if (co) FloatArray(cuoi - dau) { l[dau + it] } else FloatArray(0)); dau = -1 }
        x.forEachIndexed { i, q -> if ((q - p).getDistance() <= r) chot(i) else if (dau < 0) dau = i }
        chot(x.size); return ra
    }

    /** Rút bớt điểm thừa (Douglas-Peucker). */
    fun gon(ds: List<Offset>, e: Float): List<Offset> {
        if (ds.size < 3) return ds
        val giu = BooleanArray(ds.size); giu[0] = true; giu[ds.size - 1] = true; val st = ArrayDeque<Pair<Int, Int>>(); st += 0 to ds.size - 1
        while (st.isNotEmpty()) { val (a, b) = st.removeLast(); var m = 0f; var k = -1; for (i in a + 1 until b) { val d = toiDoan(ds[i], ds[a], ds[b]); if (d > m) { m = d; k = i } }; if (m > e && k > 0) { giu[k] = true; st += a to k; st += k to b } }
        return ds.filterIndexed { i, _ -> giu[i] }
    }

    enum class Dang { THANG, MUI_TEN, TRON, TAM_GIAC, CHU_NHAT, DA_GIAC }
    /** Giữ bút cuối nét: nét vẽ tay thành hình chuẩn. Không chắc là hình gì thì trả null, giữ nguyên nét. */
    fun nhanHinh(ds: List<Offset>): Pair<Dang, List<Offset>>? {
        if (ds.size < 6) return null
        val a = ds.minOf { it.x }; val b = ds.minOf { it.y }; val c = ds.maxOf { it.x }; val d = ds.maxOf { it.y }; val cheo = hypot(c - a, d - b); if (cheo < 24f) return null
        val dai = ds.zipWithNext().sumOf { (p, q) -> (q - p).getDistance().toDouble() }.toFloat(); val dau = ds.first(); val cuoi = ds.last(); val hai = (cuoi - dau).getDistance()
        if (hai > dai * 0.93f && ds.all { toiDoan(it, dau, cuoi) < cheo * 0.06f }) {
            // Gần ngang hoặc gần dọc thì nắn cho ngay.
            val g = abs(atan2(cuoi.y - dau.y, cuoi.x - dau.x) * 180 / PI.toFloat()); val e = when { g < 6 || g > 174 -> Offset(cuoi.x, dau.y); g in 84f..96f -> Offset(dau.x, cuoi.y); else -> cuoi }
            return Dang.THANG to listOf(dau, e)
        }
        if (hai > cheo * 0.28f) return null
        val tam = Offset((a + c) / 2, (b + d) / 2); val rx = (c - a) / 2; val ry = (d - b) / 2
        if (rx < 8f || ry < 8f) return null
        val lech = ds.map { abs(hypot((it.x - tam.x) / rx, (it.y - tam.y) / ry) - 1f) }.average()
        val goc = gocNhon(ds, cheo)
        if (lech < 0.085 && goc.size != 4 || lech < 0.05) {
            val r = if (abs(rx - ry) < max(rx, ry) * 0.18f) (rx + ry) / 2 else 0f
            return Dang.TRON to List(65) { val t = it * 2 * PI.toFloat() / 64; Offset(tam.x + (if (r > 0) r else rx) * cos(t), tam.y + (if (r > 0) r else ry) * sin(t)) }
        }
        return when (goc.size) {
            3 -> Dang.TAM_GIAC to goc + goc.first()
            4 -> {
                val thang = goc.indices.all { i -> val e = goc[(i + 1) % 4] - goc[i]; val g = abs(atan2(e.y, e.x)) * 180 / PI.toFloat() % 90; min(g, 90 - g) < 14 }
                Dang.CHU_NHAT to if (thang) listOf(Offset(a, b), Offset(c, b), Offset(c, d), Offset(a, d), Offset(a, b)) else goc + goc.first()
            }
            5, 6 -> Dang.DA_GIAC to goc + goc.first()
            else -> null
        }
    }
    private fun gocNhon(ds: List<Offset>, cheo: Float): List<Offset> {
        val g = gon(ds + ds.first(), cheo * 0.075f).dropLast(1).toMutableList(); if (g.size < 3) return g
        // Điểm bắt đầu có thể nằm giữa cạnh: bỏ góc gần bẹt; gộp hai góc sát nhau.
        var i = 0
        while (i < g.size && g.size > 2) {
            val t = g[(i + g.size - 1) % g.size]; val p = g[i]; val s = g[(i + 1) % g.size]; val u = t - p; val v = s - p
            val k = (u.x * v.x + u.y * v.y) / (u.getDistance() * v.getDistance()).coerceAtLeast(1e-3f)
            if (v.getDistance() < cheo * 0.1f || k < -0.88f) { g.removeAt(i); i = 0 } else i++
        }
        return g
    }

    /** Gom nét thành từng hàng chữ, từ trên xuống. */
    fun hang(ds: List<Net>): List<List<Net>> {
        if (ds.isEmpty()) return emptyList()
        val cao = ds.map { it.khung().height }.sorted().let { it[it.size * 3 / 4] }.coerceAtLeast(8f); val ra = ArrayList<MutableList<Net>>()
        // Dấu câu, dấu thanh nhỏ được ghép vào hàng gần nhất sau cùng.
        val (to, nho) = ds.partition { it.khung().height >= cao * 0.45f || it.khung().width >= cao * 1.2f }
        to.sortedBy { it.khung().left }.forEach { n ->
            val h = ra.minByOrNull { r -> val g = r.sortedBy { abs(it.khung().center.x - n.khung().center.x) }.take(3); abs(g.map { it.khung().center.y }.average().toFloat() - n.khung().center.y) }
            val gan = h?.sortedBy { abs(it.khung().center.x - n.khung().center.x) }?.take(3)?.map { it.khung().center.y }?.average()?.toFloat()
            if (gan != null && abs(gan - n.khung().center.y) < cao * 0.75f) h.add(n) else ra += mutableListOf(n)
        }
        if (ra.isEmpty()) return listOf(ds)
        nho.forEach { n -> ra.minByOrNull { r -> r.minOf { m -> (m.khung().center - n.khung().center).getDistance() } }!!.add(n) }
        return ra.sortedBy { r -> r.map { it.khung().center.y }.average() }
    }
    /** Làm thẳng hàng: xoay từng hàng cho chân chữ nằm ngang, dóng lề trái, chia đều khoảng cách hàng. */
    fun lamThang(ds: List<Net>): List<Net> {
        val h = hang(ds); if (h.isEmpty()) return ds
        val xoay = h.map { r ->
            val d = r.map { it.khung().center }; val n = d.size; val mx = d.map { it.x }.average(); val my = d.map { it.y }.average()
            val tu = d.sumOf { (it.x - mx) * (it.y - my) }; val mau = d.sumOf { (it.x - mx) * (it.x - mx) }
            val g = if (n < 3 || mau < 1) 0f else atan2(tu, mau).toFloat().coerceIn(-0.5f, 0.5f)
            r.map { it.bien(Bien(mx.toFloat(), my.toFloat(), goc = -g)) }
        }
        val k = xoay.map { r -> Rect(r.minOf { it.khung().left }, r.minOf { it.khung().top }, r.maxOf { it.khung().right }, r.maxOf { it.khung().bottom }) }
        val trai = k.minOf { it.left }; val buoc = if (k.size > 1) (k.last().center.y - k.first().center.y) / (k.size - 1) else 0f; val cao = k.maxOf { it.height }
        val deu = max(buoc, cao * 0.9f)
        return xoay.flatMapIndexed { i, r -> val dx = if (k[i].left - trai < cao * 1.5f) trai - k[i].left else 0f; r.map { it.bien(Bien(0f, 0f, dx, k[0].center.y + deu * i - k[i].center.y)) } }
    }

    /** Bề dày tại từng điểm: bút máy và cọ theo lực, thư pháp theo hướng ngòi, bút bi đều nét. */
    fun beDay(n: Net, i: Int): Float {
        val l = if (n.luc.size == n.so && n.so > 0) n.luc[i.coerceIn(0, n.so - 1)] else -1f
        return when (n.but) {
            But.BI, But.DA_QUANG, But.DANH_DAU -> n.day
            But.CHI -> n.day * (if (l < 0) 1f else 0.6f + 0.7f * l)
            But.MAY -> n.day * (if (l < 0) thon(n, i, 0.55f) else 0.4f + 1.15f * l)
            But.CO -> n.day * (if (l < 0) thon(n, i, 0.2f) else 0.12f + 1.4f * l * l + 0.25f * l)
            But.THU_PHAP -> { val a = n.p(max(0, i - 1)); val b = n.p(min(n.so - 1, i + 1)); val g = atan2(b.y - a.y, b.x - a.x); n.day * (0.22f + 0.78f * abs(sin(g + PI.toFloat() / 4))) }
        }
    }
    /** Viết bằng ngón tay không có lực nhấn: vuốt thon hai đầu nét cho mềm. */
    private fun thon(n: Net, i: Int, nho: Float): Float { val d = min(i, n.so - 1 - i) / max(1f, min(6f, n.so / 4f)); return nho + (1 - nho) * d.coerceIn(0f, 1f) }
}

/** Đổi sang và từ JSON. Số làm tròn 0,1 đơn vị để tệp nhỏ. */
object GhiNet {
    private fun r(f: Float) = (Math.round(f * 10) / 10.0)
    fun vat(v: Vat): JSONObject = when (v) {
        is Net -> JSONObject().put("k", "n").put("i", v.id).put("b", v.but.name).put("m", v.mau).put("d", r(v.day)).put("p", JSONArray(v.d.map(::r))).also { o -> if (v.luc.isNotEmpty()) o.put("l", JSONArray(v.luc.map { Math.round(it * 100) })); if (v.giay >= 0) o.put("s", r(v.giay)).put("g", v.ghi) }
        is HopChu -> JSONObject().put("k", "c").put("i", v.id).put("x", r(v.x)).put("y", r(v.y)).put("w", r(v.w)).put("t", v.chu).put("m", v.mau).put("z", r(v.co)).put("f", (if (v.dam) 1 else 0) + (if (v.nghieng) 2 else 0) + v.canh * 8 + (if (v.gach) 4 else 0)).put("n", v.nen).put("h", r(v.cao))
        is Hinh -> JSONObject().put("k", "h").put("i", v.id).put("x", r(v.x)).put("y", r(v.y)).put("w", r(v.w)).put("h", r(v.h)).put("t", v.tep).put("l", v.loai).put("n", v.ten).put("o", v.goc.toDouble())
    }
    private fun JSONObject.f(k: String, d: Double = 0.0) = optDouble(k, d).toFloat()
    fun doVat(o: JSONObject): Vat? = when (o.optString("k")) {
        "n" -> { val p = o.getJSONArray("p"); val l = o.optJSONArray("l"); Net(o.getString("i"), But.entries.firstOrNull { it.name == o.optString("b") } ?: But.BI, o.optInt("m"), o.f("d", 3.0), FloatArray(p.length() / 2 * 2) { p.getDouble(it).toFloat() }, FloatArray(l?.length() ?: 0) { l!!.getInt(it) / 100f }, o.f("s", -1.0), o.optString("g")) }
        "c" -> o.optInt("f").let { f -> HopChu(o.getString("i"), o.f("x"), o.f("y"), o.f("w", 400.0), o.optString("t"), o.optInt("m"), o.f("z", 30.0), f and 1 > 0, f and 2 > 0, f and 4 > 0, o.optInt("n"), o.f("h", 44.0), f shr 3 and 3) }
        "h" -> Hinh(o.getString("i"), o.f("x"), o.f("y"), o.f("w"), o.f("h"), o.optString("t"), o.optString("l", "anh"), o.optString("n"), o.f("o"))
        else -> null
    }
    fun trang(t: Trang): JSONObject = JSONObject().put("i", t.id).put("g", t.giay.name).put("n", t.nen).put("c", r(t.cao)).put("p", t.pdf).put("d", t.dau).put("a", t.anhNen).put("r", r(t.dong)).put("v", JSONArray(t.vat.map(::vat)))
    fun doTrang(o: JSONObject): Trang { val a = o.optJSONArray("v") ?: JSONArray(); return Trang(o.getString("i"), (0 until a.length()).mapNotNull { runCatching { doVat(a.getJSONObject(it)) }.getOrNull() }, MauGiay.entries.firstOrNull { it.name == o.optString("g") } ?: MauGiay.TRON, o.optInt("n", TRANG_NEN), o.f("c", CAO.toDouble()), o.optInt("p", -1), o.optBoolean("d"), o.optString("a"), o.f("r", DONG_KE.toDouble())).nan() }

    /** Nét, chữ, hình ghi trên PDF bằng trình cũ (toạ độ 0..1): đọc nguyên vẹn vào trình mới. */
    fun tuBanCu(o: JSONObject, cao: (Int) -> Float, ma: () -> String): Map<Int, List<Vat>> {
        val ra = HashMap<Int, MutableList<Vat>>()
        fun moi(k: String, f: (Int, JSONObject, Float) -> Vat) = o.optJSONObject(k)?.let { n -> n.keys().forEach { t -> val a = n.getJSONArray(t); val i = t.toInt(); repeat(a.length()) { ra.getOrPut(i) { ArrayList() } += f(i, a.getJSONObject(it), cao(i)) } } }
        moi("vat") { _, v, c -> val w = v.f("w") * RONG; Hinh(ma(), v.f("x") * RONG, v.f("y") * c, if (v.optString("l") == "am") 260f else w, if (v.optString("l") == "am") 56f else w, v.optString("f"), v.optString("l", "anh"), v.optString("n")) }
        moi("net") { _, v, c -> val p = v.getJSONArray("p"); val l = v.optJSONArray("a"); Net(ma(), if (v.optBoolean("q")) But.DA_QUANG else But.MAY, v.getInt("m"), v.f("d") * RONG, FloatArray(p.length() / 2 * 2) { p.getDouble(it).toFloat() * (if (it % 2 == 0) RONG else c) }, FloatArray(l?.length() ?: 0) { l!!.getDouble(it).toFloat() }) }
        moi("chu") { _, v, c -> val x = v.f("x") * RONG; HopChu(ma(), x, v.f("y") * c, (RONG * 0.97f - x).coerceAtLeast(120f), v.optString("t"), v.optInt("m")) }
        return ra
    }
}
