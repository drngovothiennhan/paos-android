package com.drtamphuc.aiteam.os.note

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Thay tệp nguyên khối. Android đổi tên đè được ngay; Windows (lúc chạy thử) phải xoá tệp cũ trước. */
fun thayTep(moi: File, dich: File) { if (!moi.renameTo(dich)) { dich.delete(); check(moi.renameTo(dich)) { "không thay được tệp" } } }

enum class CongCu(val ten: String) { CHU("Gõ chữ"), BUT("Bút"), SANG("Dạ quang"), TAY("Tẩy"), CHON("Chọn vùng"), HINH("Hình"), XEM("Đọc") }
enum class KieuTay(val ten: String) { NET("Tẩy cả nét"), VUNG("Tẩy theo vùng") }

/** Trạng thái một cuốn ghi chú đang mở. Không giữ Context nên thử được từng thao tác. */
class SoGhi(var tep: File?, val macDinh: MauGiay = MauGiay.TRON, val voTan: Boolean = false) {
    private var dem = 0
    /** Cỡ chữ gõ mới và khoảng cách dòng kẻ hợp với màn hình và cỡ chữ người dùng chọn. */
    var coChu = CO_CHU; var dongKe = DONG_KE
    fun ma() = UUID.randomUUID().toString().take(8) + (dem++)
    val trang = mutableStateListOf<Trang>()
    var ban by mutableIntStateOf(0); private set
    var cc by mutableStateOf(CongCu.BUT)
    private var truoc = CongCu.BUT
    var but by mutableStateOf(But.MAY)
    var butSang by mutableStateOf(But.DA_QUANG)
    /** Màu và độ dày nhớ riêng từng loại bút. */
    val mauBut = mutableStateMapOf<But, Int>().apply { But.entries.forEach { put(it, if (it.sang) 0xFFFFD54F.toInt() else 0xFF1B1B1F.toInt()) } }
    val dayBut = mutableStateMapOf<But, Float>().apply { But.entries.forEach { put(it, it.day) } }
    val yeuThich = mutableStateListOf<Triple<But, Int, Float>>()
    var kieuTay by mutableStateOf(KieuTay.NET)
    var coTay by mutableFloatStateOf(22f)
    var chiSang by mutableStateOf(false)
    var chonKhung by mutableStateOf(false)
    var motPhan by mutableStateOf(true)
    var netThang by mutableStateOf(false)
    var nanHinh by mutableStateOf(true)
    var chiBut by mutableStateOf(false)
    /** Đang ghi âm: giây hiện tại và tệp, gắn vào từng nét để nghe lại đúng chỗ. */
    var giay: () -> Float = { -1f }
    var tepGhi: () -> String = { "" }

    // ---- Vùng chọn ----
    var trangChon by mutableIntStateOf(-1)
    val chon = mutableStateListOf<String>()
    fun vatChon() = trang.getOrNull(trangChon)?.vat?.filter { it.id in chon }.orEmpty()
    fun khungChon(): Rect? = vatChon().map { it.khung() }.takeIf { it.isNotEmpty() }?.reduce { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }
    fun boChon() { chon.clear(); trangChon = -1 }

    // ---- Hoàn tác, làm lại ----
    private val lui = ArrayDeque<List<Trang>>(); private val toi = ArrayDeque<List<Trang>>()
    var luiDuoc by mutableStateOf(false); private set
    var toiDuoc by mutableStateOf(false); private set
    private fun ghiLai() { lui += trang.toList(); if (lui.size > 200) lui.removeFirst(); toi.clear(); luiDuoc = true; toiDuoc = false }
    private fun dat(ds: List<Trang>) { trang.clear(); trang.addAll(ds); boChon(); xong() }
    fun hoanTac() { val x = lui.removeLastOrNull() ?: return; toi += trang.toList(); dat(x); luiDuoc = lui.isNotEmpty(); toiDuoc = true }
    fun lamLai() { val x = toi.removeLastOrNull() ?: return; lui += trang.toList(); dat(x); toiDuoc = toi.isNotEmpty(); luiDuoc = true }
    private var gop: String? = null
    /** Các bước liền nhau cùng [khoa] (kéo, xoay, một lượt tẩy) chỉ tính một lần hoàn tác. */
    private fun ghiGop(khoa: String) { if (gop != khoa) { ghiLai(); gop = khoa } }
    fun hetGop() { gop = null }
    private fun doi(i: Int, nan: Boolean = true, f: (Trang) -> Trang) { val t = trang.getOrNull(i) ?: return; val m = f(t).let { if (nan) it.nan() else it }; if (m !== t) trang[i] = m }
    private fun xong() { ban++; luu() }

    // ---- Nét ----
    val butDang get() = if (cc == CongCu.SANG) butSang else but
    fun themNet(i: Int, ds: List<Offset>, luc: List<Float> = emptyList(), hinh: Boolean = false): Net? {
        if (ds.isEmpty() || i !in trang.indices) return null
        val b = butDang; val d = if (ds.size == 1) ds + ds else ds
        val n = Net(ma(), b, mauBut.getValue(b), dayBut.getValue(b), FloatArray(d.size * 2) { val p = d[it / 2]; if (it % 2 == 0) p.x else p.y }, if (!hinh && luc.size == d.size) luc.toFloatArray() else FloatArray(0), giay(), tepGhi())
        ghiLai(); doi(i) { t -> t.copy(vat = t.vat + n, cao = caoMoi(t, n)) }
        // Trang rời: viết vào trang cuối thì có sẵn trang trống kế tiếp để viết sang.
        if (!voTan && i == trang.size - 1 && trang[i].pdf < 0) trang += Trang(ma(), giay = trang[i].giay, nen = trang[i].nen, dong = trang[i].dong)
        xong(); return n
    }
    /** Trang vô tận: viết gần đáy thì giấy tự dài thêm. */
    private fun caoMoi(t: Trang, v: Vat) = if (voTan && t.pdf < 0 && v.khung().bottom > t.cao - CAO * 0.4f) v.khung().bottom + CAO else t.cao
    fun tay(i: Int, p: Offset): Boolean {
        val t = trang.getOrNull(i) ?: return false; val r = coTay / 2; var co = false; val ra = ArrayList<Vat>(t.vat.size)
        for (v in t.vat) {
            if (v !is Net || (chiSang && !v.but.sang)) { ra += v; continue }
            if (kieuTay == KieuTay.NET) { if (HinhHoc.cham(v, p, r)) co = true else ra += v }
            else HinhHoc.catNet(v, p, r) { ma() }?.let { co = true; ra += it } ?: ra.add(v)
        }
        if (co) { ghiGop("tay"); doi(i) { it.copy(vat = ra) }; ban++ }
        return co
    }
    fun hetTay() { if (gop == "tay") { hetGop(); luu() } }
    fun xoaTrang(i: Int) { ghiLai(); doi(i) { it.copy(vat = emptyList()) }; boChon(); xong() }
    fun them(i: Int, v: Vat) { if (i !in trang.indices) return; ghiLai(); doi(i) { it.copy(vat = it.vat + v, cao = caoMoi(it, v)) }; xong() }
    fun suaVat(i: Int, id: String, gopKhoa: String? = null, f: (Vat) -> Vat?) {
        if (gopKhoa != null) ghiGop(gopKhoa) else { hetGop(); ghiLai() }
        doi(i) { t -> t.copy(vat = t.vat.mapNotNull { if (it.id == id) f(it) else it }) }; xong()
    }

    /** Chữ đang gõ: thêm hộp nếu chưa có, gộp cả lượt gõ một từ thành một lần hoàn tác. */
    fun ghiChu(i: Int, h: HopChu) {
        val t = trang.getOrNull(i) ?: return; ghiGop("chu"); val co = t.vat.any { it.id == h.id }
        doi(i) { x -> x.copy(vat = if (co) x.vat.map { if (it.id == h.id) h else it } else listOf(h) + x.vat, cao = caoMoi(x, h).let { c -> if (x.pdf < 0 && h.khung().bottom > c - 60f) h.khung().bottom + 400f else c }) }; xong()
    }
    /** Chữ đọc được từ nét, giữ để tìm kiếm. Đọc cả trang thì thay, đọc một vùng thì nối thêm. */
    fun chuNetDat(ma: String, chon: List<String>, chu: String) {
        if (chu.isBlank()) return; val t = trang.firstOrNull { it.id == ma } ?: return; val het = t.vat.filterIsInstance<Net>().all { it.id in chon }; val cu = chuNet[ma].orEmpty()
        chuNet[ma] = if (het || cu.isBlank()) chu else if (chu in cu) cu else "$cu\n$chu"; xong()
    }

    /** Nút bên thân bút: giữ thì tẩy, thả ra về công cụ cũ. */
    fun giuTay() { if (cc != CongCu.TAY) { truoc = cc; cc = CongCu.TAY } }
    fun thaTay() { if (cc == CongCu.TAY) cc = truoc }

    // ---- Chọn vùng ----
    fun khoanh(i: Int, vung: List<Offset>) {
        val t = trang.getOrNull(i) ?: return; chon.clear()
        // Chạm một cái (không khoanh) thì chọn vật nằm trên cùng ở chỗ đó.
        val hop = if (vung.isEmpty()) 0f else hypotVung(vung)
        val ds = if (hop < 12f) vung.firstOrNull()?.let { p -> t.vat.lastOrNull { v -> if (v is Net) HinhHoc.cham(v, p, 14f) else v.khung().inflate(8f).contains(p) } }?.let(::listOf).orEmpty()
        else t.vat.filter { HinhHoc.trongVung(it, vung, motPhan) }
        chon.addAll(ds.map { it.id }); trangChon = if (ds.isEmpty()) -1 else i
    }
    private fun hypotVung(v: List<Offset>) = maxOf(v.maxOf { it.x } - v.minOf { it.x }, v.maxOf { it.y } - v.minOf { it.y })
    private fun doiChon(khoa: String?, f: (Vat) -> Vat?) {
        if (chon.isEmpty()) return
        if (khoa != null) ghiGop(khoa) else { hetGop(); ghiLai() }
        doi(trangChon, khoa != "bien") { t -> t.copy(vat = t.vat.mapNotNull { if (it.id in chon) f(it) else it }) }
        if (khoa == null) xong() else ban++
    }
    fun bienChon(b: Bien) = doiChon("bien") { it.bien(b) }
    fun hetKeo() { if (gop == "bien") { doi(trangChon) { it }; ban++; hetGop(); luu() } }
    fun xoaChon() { doiChon(null) { null }; boChon() }
    fun mauChon(m: Int) = doiChon(null) { when (it) { is Net -> it.thay(mau = m); is HopChu -> it.copy(mau = m); else -> it } }
    fun dayChon(d: Float) = doiChon("day") { if (it is Net) it.thay(day = d) else it }
    fun thuTu(len: Boolean) {
        val i = trangChon; if (chon.isEmpty()) return; hetGop(); ghiLai()
        doi(i) { t -> val (a, b) = t.vat.partition { it.id in chon }; t.copy(vat = if (len) b + a else a + b) }; xong()
    }
    fun thangChon() {
        val ds = vatChon().filterIsInstance<Net>(); if (ds.isEmpty()) return
        val m = HinhHoc.lamThang(ds).associateBy { it.id }; doiChon(null) { m[it.id] ?: it }
    }
    fun chep() { val k = khungChon() ?: return; khay = vatChon(); khayGoc = k.topLeft }
    fun cat() { chep(); xoaChon() }
    /** Dán tại [p]; không có chỗ thì lệch một chút cho dễ thấy. Dán được sang trang và ghi chú khác. */
    fun dan(i: Int, p: Offset? = null) {
        if (khay.isEmpty() || i !in trang.indices) return
        val d = if (p != null) p - khayGoc else Offset(28f, 28f); val m = khay.map { it.bien(Bien(0f, 0f, d.x, d.y)).sao(ma()) }
        hetGop(); ghiLai(); doi(i) { it.copy(vat = it.vat + m) }; chon.clear(); chon.addAll(m.map { it.id }); trangChon = i; xong()
    }
    fun nhanDoi() { chep(); dan(trangChon) }
    /** Thay các nét đang chọn bằng chữ gõ, đặt đúng chỗ cũ. */
    fun thanhChu(chu: String) {
        val k = khungChon() ?: return; val i = trangChon; val hang = HinhHoc.hang(vatChon().filterIsInstance<Net>()).size.coerceAtLeast(1)
        val m = (vatChon().firstOrNull() as? Net)?.mau ?: 0xFF1B1B1F.toInt(); val h = HopChu(ma(), k.left, k.top, (RONG - k.left - 30f).coerceAtLeast(160f), chu, m, (k.height / hang * 0.62f).coerceIn(20f, 60f))
        hetGop(); ghiLai(); doi(i) { t -> t.copy(vat = t.vat.filterNot { it.id in chon && it is Net } + h) }; chon.clear(); chon.add(h.id)
        // Chữ đã nằm trong hộp thì bỏ khỏi phần chữ nhận từ nét, kẻo tìm và đồng bộ ra hai lần.
        trang.getOrNull(i)?.let { t -> chuNet[t.id]?.let { c -> val x = c.replace(chu, "").trim(); if (x.isBlank() || t.vat.none { it is Net }) chuNet.remove(t.id) else chuNet[t.id] = x } }; xong()
    }

    // ---- Trang ----
    fun trangMoi(sau: Int = trang.size - 1): Int {
        val m = trang.getOrNull(sau); ghiLai(); val v = (sau + 1).coerceIn(0, trang.size)
        trang.add(v, Trang(ma(), giay = m?.giay ?: macDinh, nen = m?.nen ?: TRANG_NEN, cao = if (m != null && m.pdf < 0 && !voTan) m.cao else CAO, dong = m?.dong ?: dongKe)); boChon(); xong(); return v
    }
    fun boTrang(i: Int) { if (trang.size <= 1 || i !in trang.indices) return; ghiLai(); trang.removeAt(i); boChon(); xong() }
    fun saoTrang(i: Int) { val t = trang.getOrNull(i) ?: return; ghiLai(); trang.add(i + 1, t.copy(id = ma(), vat = t.vat.map { it.sao(ma()) })); boChon(); xong() }
    fun doiCho(a: Int, b: Int) { if (a !in trang.indices || b !in trang.indices || a == b) return; ghiLai(); trang.add(b, trang.removeAt(a)); boChon(); xong() }
    fun danhDau(i: Int) { doi(i) { it.copy(dau = !it.dau) }; xong() }
    /** Đổi mẫu giấy; [het]: áp cho mọi trang. Trang PDF giữ nguyên nền. */
    fun datGiay(i: Int, g: MauGiay, nen: Int, het: Boolean, anh: String = "") { ghiLai(); trang.indices.forEach { k -> if (het || k == i) doi(k) { if (it.pdf >= 0) it else it.copy(giay = g, nen = nen, anhNen = anh, dong = dongKe) } }; xong() }

    // ---- Lưu, mở ----
    /** Chữ gõ và chữ đã nhận từ nét viết, để tìm kiếm và để trợ lý đọc. */
    val chuNet = mutableStateMapOf<String, String>()
    fun chuTrenTrang() = trang.mapIndexed { i, t -> i to (t.vat.filterIsInstance<HopChu>().map { it.chu } + listOfNotNull(chuNet[t.id])).filter { it.isNotBlank() }.joinToString("; ") }
    fun coNet() = trang.any { it.vat.isNotEmpty() }
    fun json(): JSONObject = JSONObject().put("ban", 2).put("voTan", voTan).put("trang", JSONArray(trang.map(GhiNet::trang))).put("chuNet", JSONObject(chuNet.toMap()))
    fun doc(o: JSONObject) {
        trang.clear(); val a = o.optJSONArray("trang"); repeat(a?.length() ?: 0) { trang += GhiNet.doTrang(a!!.getJSONObject(it)) }
        o.optJSONObject("chuNet")?.let { c -> c.keys().forEach { chuNet[it] = c.getString(it) } }
    }
    /** Lưu nguyên khối: mất điện giữa chừng vẫn còn bản trước. */
    fun luu() { val t = tep ?: return; runCatching { val g = json().toString(); (hang ?: { f: () -> Unit -> f() })({ runCatching { t.parentFile?.mkdirs(); val m = File(t.path + ".moi"); m.writeText(g); thayTep(m, t) } }) } }
    /** Nơi chạy việc ghi tệp (một luồng riêng, đúng thứ tự); null thì ghi ngay. */
    var hang: ((() -> Unit) -> Unit)? = null

    init { tep?.takeIf { it.isFile }?.let { f -> runCatching { JSONObject(f.readText()) }.getOrNull()?.takeIf { it.optInt("ban") == 2 }?.let(::doc) }; if (trang.isEmpty() && tep?.isFile != true) trang += Trang(ma(), giay = macDinh) }

    companion object {
        /** Khay chép dùng chung: chép ở ghi chú này, dán ở ghi chú khác. */
        var khay: List<Vat> by mutableStateOf(emptyList()); var khayGoc = Offset.Zero
        val MAU = listOf(0xFF1B1B1F, 0xFF6B7280, 0xFFD32F2F, 0xFFF57C00, 0xFFF9A825, 0xFF2E7D32, 0xFF00897B, 0xFF1565C0, 0xFF5E35B1, 0xFFC2185B, 0xFF6D4C41, 0xFFFFFFFF).map { it.toInt() }
        val MAU_SANG = listOf(0xFFFFD54F, 0xFFA5D66F, 0xFF80DEEA, 0xFFF48FB1, 0xFFFFAB91, 0xFFB39DDB).map { it.toInt() }
        val NEN = listOf(0xFFFFFFFF, 0xFFFFF8E7, 0xFFF1F5EC, 0xFFEAF2FB, 0xFFFBEFF3, 0xFF2B2B30).map { it.toInt() }
    }
}
