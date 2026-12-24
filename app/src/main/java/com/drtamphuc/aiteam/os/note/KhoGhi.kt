package com.drtamphuc.aiteam.os.note

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors

/** Sắp xếp ghi chú: thư mục nhiều cấp, yêu thích, khoá, thẻ, bìa, thùng rác 30 ngày. Nội dung chữ vẫn nằm ở bảng ghi chú để đồng bộ và tìm kiếm. */
object KhoGhi {
    data class Muc(val id: String, val thuMuc: String = "", val sao: Boolean = false, val khoa: Boolean = false, val the: List<String> = emptyList(), val tao: Long = 0, val xoa: Long = 0, val bia: Int = 0, val voTan: Boolean = true, val pdf: String = "", val chuCuoi: String = "", val ghi: List<String> = emptyList(), val chuLuu: String = "")
    data class ThuMuc(val id: String, val ten: String, val mau: Int, val cha: String = "")
    data class So(val muc: Map<String, Muc> = emptyMap(), val thuMuc: List<ThuMuc> = emptyList())
    enum class Xep(val ten: String) { SUA("Ngày sửa"), TAO("Ngày tạo"), TEN("Tên") }
    const val NGAY_RAC = 30L

    val doi = MutableStateFlow(0); private var nho: So? = null; private var cua = ""
    private val luong = Executors.newSingleThreadExecutor { Thread(it, "ghi-net").apply { isDaemon = true } }
    fun hang(f: () -> Unit) { luong.execute(f) }
    /** Chờ các lượt ghi tệp đang xếp hàng xong. */
    fun cho() { luong.submit {}.get() }
    fun thuMuc(c: Context) = File(c.applicationContext.filesDir, "ghi-chu-net").also { it.mkdirs() }
    fun tepNet(c: Context, id: String) = File(thuMuc(c), id.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".json")
    fun tepPdf(c: Context, ten: String) = File(thuMuc(c), ten)

    @Synchronized fun so(c: Context): So {
        val f = File(thuMuc(c), "so.json"); if (cua != f.path) { nho = null; cua = f.path }
        return nho ?: (runCatching { doc(JSONObject(f.readText())) }.getOrNull() ?: So()).also { nho = it }
    }
    @Synchronized private fun dat(c: Context, s: So) { nho = s; val f = File(thuMuc(c), "so.json"); val g = ghi(s).toString(); runCatching { val m = File(f.path + ".moi"); m.writeText(g); thayTep(m, f) }; doi.value++ }
    fun muc(c: Context, id: String) = so(c).muc[id] ?: Muc(id)
    fun sua(c: Context, id: String, f: (Muc) -> Muc) = so(c).let { s -> dat(c, s.copy(muc = s.muc + (id to f(s.muc[id] ?: Muc(id, tao = System.currentTimeMillis()))))) }
    /** Máy chủ cấp mã mới cho ghi chú vừa gửi: nét vẽ và chỗ xếp phải theo mã mới. */
    fun doiMa(c: Context, cu: String, moi: String) {
        if (cu == moi) return; runCatching { cho() }
        tepNet(c, cu).takeIf { it.isFile }?.let { runCatching { thayTep(it, tepNet(c, moi)) } }
        val s = so(c); s.muc[cu]?.let { dat(c, s.copy(muc = s.muc - cu + (moi to it.copy(id = moi)))) }; maMoi[cu] = moi
    }
    /** Màn đang mở ghi chú vẫn cầm mã cũ: tra ra mã mới để lưu đúng chỗ. */
    private val maMoi = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun ma(id: String): String { var x = id; repeat(5) { x = maMoi[x] ?: return x }; return x }
    fun xoaHan(c: Context, id: String) { hang { tepNet(c, id).delete() }; val m = muc(c, id); if (m.pdf.isNotEmpty() && so(c).muc.values.none { it.id != id && it.pdf == m.pdf }) tepPdf(c, m.pdf).delete(); so(c).let { dat(c, it.copy(muc = it.muc - id)) } }
    /** Ghi chú đã ở thùng rác quá 30 ngày. */
    fun quaHan(c: Context, nay: Long = System.currentTimeMillis()) = so(c).muc.values.filter { it.xoa > 0 && nay - it.xoa > NGAY_RAC * 86_400_000L }.map { it.id }

    fun taoThuMuc(c: Context, ten: String, mau: Int, cha: String = ""): String { val m = ThuMuc(UUID.randomUUID().toString().take(8), ten.trim().take(60), mau, cha); so(c).let { dat(c, it.copy(thuMuc = it.thuMuc + m)) }; return m.id }
    fun suaThuMuc(c: Context, id: String, ten: String, mau: Int) = so(c).let { s -> dat(c, s.copy(thuMuc = s.thuMuc.map { if (it.id == id) it.copy(ten = ten.trim().take(60), mau = mau) else it })) }
    fun conChau(s: So, id: String): Set<String> { val ra = linkedSetOf(id); var them = true; while (them) them = ra.addAll(s.thuMuc.filter { it.cha in ra }.map { it.id }); return ra }
    /** Xoá thư mục và thư mục con; trả về các ghi chú bên trong để đưa vào thùng rác. */
    fun xoaThuMuc(c: Context, id: String): List<String> { val s = so(c); val h = conChau(s, id); val ds = s.muc.values.filter { it.thuMuc in h && it.xoa == 0L }.map { it.id }; dat(c, s.copy(thuMuc = s.thuMuc.filter { it.id !in h }, muc = s.muc.mapValues { (_, m) -> if (m.thuMuc in h) m.copy(thuMuc = "") else m })); return ds }
    /** Thùng rác giữ chữ và nét trên máy này 30 ngày; bản đồng bộ được xoá ngay để máy khác và trợ lý không còn thấy. */
    suspend fun vaoRac(c: Context, r: com.drtamphuc.aiteam.os.data.Repository, id: String) { val n = r.dao.note(id) ?: return; sua(c, id) { it.copy(xoa = System.currentTimeMillis(), chuLuu = n.text) }; r.deleteNote(id) }
    suspend fun khoiPhuc(c: Context, r: com.drtamphuc.aiteam.os.data.Repository, id: String): String? {
        val m = so(c).muc[id]?.takeIf { it.xoa > 0 } ?: return null; val moi = r.saveNote(null, m.chuLuu); doiMa(c, id, moi)
        sua(c, moi) { it.copy(xoa = 0, chuLuu = "", chuCuoi = bam(m.chuLuu), thuMuc = if (so(c).thuMuc.any { t -> t.id == m.thuMuc }) m.thuMuc else "") }; return moi
    }
    /** Ghi chú bị xoá ở máy khác: nét vẽ chỉ có ở máy này nên giữ lại trong thùng rác. */
    fun mayKhacXoa(c: Context, id: String, chu: String) { if (tepNet(c, id).isFile && (so(c).muc[id]?.xoa ?: 0) == 0L) sua(c, id) { it.copy(xoa = System.currentTimeMillis(), chuLuu = chu) } }
    val nen = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    /** Thư mục theo thứ tự cây kèm độ sâu. */
    fun cay(s: So, cha: String = "", sau: Int = 0): List<Pair<ThuMuc, Int>> = s.thuMuc.filter { it.cha == cha }.sortedBy { it.ten.lowercase() }.flatMap { listOf(it to sau) + if (sau < 5) cay(s, it.id, sau + 1) else emptyList() }

    private fun ghi(s: So) = JSONObject().put("thuMuc", JSONArray(s.thuMuc.map { JSONObject().put("i", it.id).put("t", it.ten).put("m", it.mau).put("c", it.cha) }))
        .put("muc", JSONArray(s.muc.values.map { JSONObject().put("i", it.id).put("f", it.thuMuc).put("s", it.sao).put("k", it.khoa).put("h", JSONArray(it.the)).put("t", it.tao).put("x", it.xoa).put("b", it.bia).put("v", it.voTan).put("p", it.pdf).put("c", it.chuCuoi).put("g", JSONArray(it.ghi)).put("l", it.chuLuu) }))
    private fun ds(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.getString(it) }
    private fun doc(o: JSONObject): So {
        val a = o.optJSONArray("muc") ?: JSONArray(); val b = o.optJSONArray("thuMuc") ?: JSONArray()
        return So((0 until a.length()).map { a.getJSONObject(it) }.associate { it.getString("i") to Muc(it.getString("i"), it.optString("f"), it.optBoolean("s"), it.optBoolean("k"), ds(it.optJSONArray("h")), it.optLong("t"), it.optLong("x"), it.optInt("b"), it.optBoolean("v", true), it.optString("p"), it.optString("c"), ds(it.optJSONArray("g")), it.optString("l")) },
            (0 until b.length()).map { b.getJSONObject(it) }.map { ThuMuc(it.getString("i"), it.getString("t"), it.optInt("m"), it.optString("c")) })
    }

    // ---- Chữ của ghi chú ----
    const val THAN = "than"
    fun tieuDe(chu: String) = chu.lineSequence().firstOrNull().orEmpty().let { if (it.startsWith("# ")) it.removePrefix("# ").trim() else "" }
    fun than(chu: String) = if (chu.startsWith("# ")) chu.substringAfter('\n', "").trimStart('\n') else chu
    /** Chữ để đồng bộ và tìm: tên, thân gõ, rồi chữ ở hộp và chữ nhận từ nét viết. */
    fun chuGop(ten: String, s: SoGhi): String {
        val t = s.trang.flatMap { it.vat }.filterIsInstance<HopChu>(); val than = t.firstOrNull { it.id == THAN }?.chu.orEmpty().trimEnd()
        val them = chuThem(s)
        return ("# " + ten.trim() + "\n\n" + than + (if (them.isEmpty()) "" else "\n\n" + them)).trimEnd()
    }
    private fun chuThem(s: SoGhi) = (s.trang.flatMap { it.vat }.filterIsInstance<HopChu>().filter { it.id != THAN && it.chu.isNotBlank() }.map { it.chu.trim() } + s.trang.mapNotNull { s.chuNet[it.id]?.takeIf(String::isNotBlank) }).joinToString("\n")
    /** Mở ghi chú: nếu chữ đã đổi ở máy khác thì thay phần thân gõ, giữ nguyên nét vẽ. */
    fun mo(c: Context, id: String?, chu: String, giay: MauGiay = MauGiay.TRON, voTan: Boolean = true, nen: Int = TRANG_NEN): SoGhi {
        val (coMay, dongMay) = coMay(c)
        val m = id?.let { muc(c, it) }; val f = id?.let { tepNet(c, it) }; val co = f?.isFile == true
        val s = SoGhi(f, giay, if (co) m?.voTan ?: true else voTan); s.hang = ::hang; s.coChu = coMay; s.dongKe = dongMay
        if (s.trang.isEmpty()) s.trang += Trang(s.ma(), giay = giay, dong = dongMay)
        if (!co) s.trang[0] = s.trang[0].copy(giay = giay, nen = nen, dong = dongMay)
        // Ghi chú chỉ có chữ gõ: chữ theo cỡ người dùng đang chọn. Có nét vẽ thì giữ nguyên để nét không lệch khỏi chữ.
        else s.trang.singleOrNull()?.let { t -> (t.vat.singleOrNull() as? HopChu)?.takeIf { it.id == THAN && it.co < coMay }?.let { h -> s.trang[0] = t.copy(dong = dongMay, vat = listOf(h.copy(co = coMay).let { it.copy(cao = VeTrang.caoChu(it)) })).nan().let { it.copy(cao = maxOf(it.cao, it.vat[0].khung().bottom + 400f)) } } }
        if (!co || (m != null && m.chuCuoi.isNotEmpty() && m.chuCuoi != bam(chu))) {
            // Chữ của các hộp và chữ nhận từ nét được nối ở cuối khi đồng bộ: bỏ ra, kẻo hiện hai lần.
            val them = chuThem(s); datThan(s, than(chu).trimEnd().let { if (them.isNotEmpty()) it.removeSuffix(them).trimEnd() else it })
        }
        return s
    }
    /** Trang luôn rộng [RONG] đơn vị nên trên điện thoại chữ bị thu nhỏ: tính ngược để ra cỡ đọc được, theo cỡ chữ của máy và của app. */
    fun coMay(c: Context): Pair<Float, Float> {
        val cf = c.resources.configuration; val rong = cf.smallestScreenWidthDp.takeIf { it > 0 } ?: 400
        val co = Math.round(18f * cf.fontScale * com.drtamphuc.aiteam.os.ui.Look.size.scale * RONG / rong).toFloat().coerceIn(CO_CHU, 76f)
        return co to Math.round(co * 0.75f) * 2f
    }
    fun bam(s: String) = s.trimEnd().let { it.length.toString(36) + "-" + it.hashCode().toString(36) }
    fun datThan(s: SoGhi, chu: String) {
        val t = s.trang.firstOrNull() ?: return; val cu = t.vat.filterIsInstance<HopChu>().firstOrNull { it.id == THAN }
        if (chu.isBlank() && cu == null) return
        val toi = android.graphics.Color.luminance(t.nen) < 0.4f; val h0 = (cu ?: HopChu(THAN, 56f, 48f, 888f, "", if (toi) 0xFFF4F4F5.toInt() else 0xFF1B1B1F.toInt(), s.coChu)).copy(chu = chu); val h = t.nan(h0.copy(cao = VeTrang.caoChu(h0))).let { it.copy(cao = VeTrang.caoChu(it)) }
        s.trang[0] = t.copy(vat = if (cu == null) listOf(h) + t.vat else t.vat.map { if (it.id == THAN) h else it }, cao = maxOf(t.cao, h.khung().bottom + if (h.khung().bottom > CAO - 80) 500f else 0f))
    }

    // ---- Xuất ----
    fun anh(c: Context, ten: String): Bitmap? = File(File(c.filesDir, "vat"), ten).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.path) }
    /** PDF khổ A4 (595 điểm rộng), nét là đường vẽ nên phóng to không vỡ. */
    /** Trang vô tận cắt thành nhiều trang A4, bỏ phần trống cuối. */
    internal fun cat(t: Trang): List<Pair<Float, Float>> {
        if (t.pdf >= 0 || t.cao <= CAO + 1) return listOf(0f to t.cao)
        val day = maxOf(CAO, t.vat.maxOfOrNull { it.khung().bottom } ?: 0f)
        return generateSequence(0f) { it + CAO }.takeWhile { it < day - 1 }.map { it to CAO }.toList()
    }
    fun xuatPdf(trang: List<Trang>, ra: OutputStream, nenPdf: (Int, Int) -> Bitmap?, anh: (String) -> Bitmap?): Int {
        val d = PdfDocument(); val k = 595f / RONG; var so = 0; val cuoi = maxOf(0, trang.indexOfLast { it.pdf >= 0 || it.vat.isNotEmpty() })
        try {
            trang.take(cuoi + 1).forEach { t ->
                val manh = cat(t)
                val nen = if (t.pdf >= 0) nenPdf(t.pdf, 1600) else null
                manh.forEach { (y, h) -> val p = d.startPage(PdfDocument.PageInfo.Builder(595, (h * k).toInt().coerceAtLeast(1), ++so).create()); p.canvas.scale(k, k); p.canvas.translate(0f, -y); VeTrang.trang(p.canvas, t, nen, anh); d.finishPage(p) }
            }
            d.writeTo(ra)
        } finally { d.close() }
        return so
    }
}
