package com.drtamphuc.aiteam.os.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.json.JSONArray
import org.json.JSONObject

/** Đơn giản: chỉ những thứ dùng hằng ngày. Đầy đủ: mọi thứ, tuỳ người dùng sắp xếp. Đổi qua lại không mất gì. */
object CheDo {
    var donGian by mutableStateOf(false); private set
    private var daDoc = false
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("che_do", Context.MODE_PRIVATE)
    fun doc(c: Context): Boolean { if (!daDoc) { daDoc = true; donGian = p(c).getBoolean("don_gian", false) }; return donGian }
    fun dat(c: Context, v: Boolean) { daDoc = true; donGian = v; p(c).edit().putBoolean("don_gian", v).apply() }
    /** Ứng dụng còn hiện ở chế độ đơn giản. */
    val APP = listOf("Trợ lý", "Việc hôm nay", "Ghi chú", "Cuộc họp", "Ký Ức", "Quét chữ", "Văn phòng", "Cài đặt")
    /** Khối Trang chủ còn hiện ở chế độ đơn giản. */
    fun hienKhoi(id: String) = !donGian || id == "viec" || id == "loi-tat"
}

/** Một ô: một ứng dụng, hoặc một nhóm có tên. */
data class OApp(val app: List<String>, val ten: String = "", val cho: Map<Int, CellO> = emptyMap()) {
    val nhom get() = ten.isNotEmpty()
    /** Rời chỗ cũ (sang trang khác, trang đầy) nhưng giữ cỡ người dùng đã chỉnh. */
    fun boCho() = if (cho.isEmpty()) this else copy(cho = cho.mapValues { it.value.copy(cot = -1, hang = -1) })
}
/** Chỗ người dùng đã đặt trên lưới. Nhớ riêng theo số cột, nên xoay máy không làm hỏng bố cục dọc hay ngang. cot = -1: chỉ nhớ cỡ. */
data class CellO(val cot: Int, val hang: Int, val rong: Int, val cao: Int) {
    fun de(o: CellO) = cot < o.cot + o.rong && o.cot < cot + rong && hang < o.hang + o.cao && o.hang < hang + cao
}
data class TrangO(val ten: String, val o: List<OApp>)

/** Bố cục các trang ứng dụng. Thuần dữ liệu: mỗi thao tác trả về bản mới, không bao giờ làm rơi ứng dụng. */
data class BoTrang(val trang: List<TrangO>, val an: Set<String> = emptySet()) {
    val tatCa get() = trang.flatMap { t -> t.o.flatMap { it.app } }

    private fun boRa(k: String) = copy(trang = trang.map { t -> t.copy(o = t.o.mapNotNull { x ->
        if (k !in x.app) x else (x.app - k).let { con -> if (con.isEmpty()) null else if (con.size == 1) OApp(con, cho = x.cho) else x.copy(app = con) } }) })

    /** Ứng dụng mới thêm ở bản sau thì nối vào trang cuối; ứng dụng không còn thì giữ chỗ, giao diện tự bỏ qua. */
    fun bu(co: List<String>): BoTrang {
        val moi = co.filter { it !in tatCa && it !in an }
        if (trang.isEmpty()) return BoTrang(listOf(TrangO("Trang 1", moi.map { OApp(listOf(it)) })), an)
        return if (moi.isEmpty()) this else copy(trang = trang.dropLast(1) + trang.last().let { it.copy(o = it.o + moi.map { k -> OApp(listOf(k)) }) })
    }
    fun trangCua(k: String) = trang.indexOfFirst { t -> t.o.any { k in it.app } }
    fun viTri(k: String) = trang.getOrNull(trangCua(k))?.o?.indexOfFirst { k in it.app } ?: -1

    /** Đưa ô thứ [tu] của trang [i] tới chỗ [den] cùng trang. */
    fun doiCho(i: Int, tu: Int, den: Int): BoTrang {
        val t = trang.getOrNull(i) ?: return this
        if (tu !in t.o.indices) return this
        return copy(trang = trang.toMutableList().also { l -> l[i] = t.copy(o = t.o.toMutableList().apply { val x = removeAt(tu); add(den.coerceIn(0, size), x) }) })
    }
    /** Đưa cả ô sang trang khác; [sang] bằng số trang hiện có thì tạo trang mới. */
    fun chuyenO(i: Int, o: Int, sang: Int): BoTrang {
        val x = trang.getOrNull(i)?.o?.getOrNull(o) ?: return this
        if (sang == i || sang < 0) return this
        val b = if (sang >= trang.size) themTrang() else this
        val dich = sang.coerceAtMost(b.trang.lastIndex)
        return b.copy(trang = b.trang.mapIndexed { n, t -> when (n) { i -> t.copy(o = t.o.filterIndexed { m, _ -> m != o }); dich -> t.copy(o = t.o + x.boCho()); else -> t } })
    }
    fun chuyen(k: String, sang: Int): BoTrang {
        if (k !in tatCa || trangCua(k) == sang || sang < 0) return this
        val b = boRa(k).let { if (sang >= it.trang.size) it.themTrang() else it }; val d = sang.coerceAtMost(b.trang.lastIndex)
        return b.copy(trang = b.trang.mapIndexed { n, t -> if (n == d) t.copy(o = t.o + OApp(listOf(k))) else t })
    }
    /** Gom [k] vào ô đang chứa [voi]. */
    fun gom(k: String, voi: String, ten: String = ""): BoTrang {
        if (k == voi || k !in tatCa || voi !in tatCa || trang.any { t -> t.o.any { k in it.app && voi in it.app } }) return this
        return boRa(k).let { b -> b.copy(trang = b.trang.map { t -> t.copy(o = t.o.map { x -> if (voi in x.app) OApp(x.app + k, x.ten.ifEmpty { ten.ifBlank { "Nhóm mới" } }, x.cho) else x }) }) }
    }
    /** Lấy ra khỏi nhóm, đặt ngay sau nhóm đó. */
    fun tach(k: String): BoTrang = copy(trang = trang.map { t -> t.copy(o = t.o.flatMap { x ->
        if (k !in x.app || x.app.size < 2) listOf(x) else (x.app - k).let { con -> listOf(if (con.size == 1) OApp(con, cho = x.cho) else x.copy(app = con), OApp(listOf(k))) } }) })
    fun datTenNhom(k: String, ten: String) = if (ten.isBlank()) this else copy(trang = trang.map { t -> t.copy(o = t.o.map { x -> if (k in x.app && x.nhom) x.copy(ten = ten.trim().take(24)) else x }) })
    fun anDi(k: String) = if (k !in tatCa) this else boRa(k).copy(an = an + k)
    fun hienLai(k: String) = if (k !in an) this else copy(an = an - k, trang = trang.dropLast(1) + trang.last().let { it.copy(o = it.o + OApp(listOf(k))) })
    fun them(k: String, i: Int) = if (k in tatCa) this else copy(an = an - k, trang = trang.mapIndexed { n, t -> if (n == i) t.copy(o = t.o + OApp(listOf(k))) else t })
    /** Đặt ô chứa [k] vào trang [i] và ghi chỗ mọi ô của trang theo [cho] (khoá là ứng dụng đầu của ô). [rieng]: chỉ lấy đúng [k], không kéo theo cả nhóm. */
    fun datCho(k: String, i: Int, cot: Int, cho: Map<String, CellO>, rieng: Boolean = false): BoTrang {
        if (i !in trang.indices) return this
        val cu = trang.firstNotNullOfOrNull { t -> t.o.firstOrNull { k in it.app } }
        val x = if (cu == null || rieng && cu.app.size > 1) OApp(listOf(k)) else cu
        val b = if (trang[i].o.any { it === x }) this else x.app.fold(this) { a, m -> a.boRa(m) }.let { r -> r.copy(an = r.an - k, trang = r.trang.mapIndexed { n, t -> if (n == i) t.copy(o = t.o + x) else t }) }
        return b.copy(trang = b.trang.mapIndexed { n, t -> if (n != i) t else t.copy(o = t.o.map { o -> cho[o.app[0]]?.let { o.copy(cho = o.cho + (cot to it)) } ?: o }) })
    }
    /** Ghi cỡ cho [k], chỗ thì để máy tìm. */
    fun datCo(k: String, cot: Int, rong: Int, cao: Int) = copy(trang = trang.map { t -> t.copy(o = t.o.map { if (it.app[0] == k) it.copy(cho = it.cho + (cot to CellO(-1, -1, rong, cao))) else it }) })
    /** Bỏ hẳn: chỉ dùng cho ứng dụng của máy, PAOS không xoá ứng dụng đó. */
    fun bo(k: String) = boRa(k)
    fun themTrang(ten: String = "") = if (trang.size >= TOI_DA) this else copy(trang = trang + TrangO(ten.ifBlank { "Trang ${trang.size + 1}" }, emptyList()))
    /** Bớt trang: ứng dụng trong đó dồn sang trang bên cạnh. */
    fun botTrang(i: Int): BoTrang {
        if (trang.size < 2 || i !in trang.indices) return this
        val ke = if (i == 0) 1 else i - 1
        return copy(trang = trang.mapIndexed { n, t -> if (n == ke) t.copy(o = t.o + trang[i].o.map { it.boCho() }) else t }.filterIndexed { n, _ -> n != i })
    }
    fun doiTen(i: Int, ten: String) = if (ten.isBlank()) this else copy(trang = trang.mapIndexed { n, t -> if (n == i) t.copy(ten = ten.trim().take(24)) else t })
    fun doiTrang(i: Int, d: Int): BoTrang {
        val j = i + d; if (i !in trang.indices || j !in trang.indices) return this
        return copy(trang = trang.toMutableList().apply { add(j, removeAt(i)) })
    }

    fun json(): String = JSONObject().put("an", JSONArray(an.toList())).put("trang", JSONArray(trang.map { t ->
        JSONObject().put("ten", t.ten).put("o", JSONArray(t.o.map { JSONObject().put("t", it.ten).put("a", JSONArray(it.app)).apply { if (it.cho.isNotEmpty()) put("c", JSONArray(it.cho.map { (n, c) -> JSONArray(listOf(n, c.cot, c.hang, c.rong, c.cao)) })) } })) })).toString()

    companion object {
        const val TOI_DA = 9
        private fun JSONArray?.chu() = this?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty()
        private fun JSONArray?.vat() = this?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
        fun doc(s: String?): BoTrang? = runCatching {
            val j = JSONObject(s ?: return null); val daCo = HashSet<String>()
            val t = j.optJSONArray("trang").vat().map { x -> TrangO(x.optString("ten").ifBlank { "Trang" }, x.optJSONArray("o").vat().mapNotNull { o ->
                val a = o.optJSONArray("a").chu().filter { daCo.add(it) }
                if (a.isEmpty()) null else OApp(a, if (a.size > 1) o.optString("t").ifBlank { "Nhóm" } else "", o.optJSONArray("c")?.let { c ->
                    (0 until c.length()).mapNotNull { n -> c.optJSONArray(n)?.takeIf { it.length() == 5 && it.optInt(3) > 0 && it.optInt(4) > 0 }?.let { it.optInt(0) to CellO(it.optInt(1), it.optInt(2), it.optInt(3), it.optInt(4)) } }.toMap() }.orEmpty()) }) }
            if (t.isEmpty()) null else BoTrang(t, j.optJSONArray("an").chu().toSet() - daCo)
        }.getOrNull()
        val MAC_DINH = BoTrang(listOf(
            TrangO("Hằng ngày", listOf("Trợ lý", "Việc hôm nay", "Ghi chú", "Cuộc họp", "Ký Ức", "Quét chữ", "Văn phòng", "Thư mục", "Thông báo", "Việc PAOS", "Ghi âm", "Cài đặt").map { OApp(listOf(it)) }),
            TrangO("Học và làm", listOf("Kho Y khoa", "HIU TMC", "Chợ kỹ năng", "Trí nhớ", "Tự học", "Sửa ảnh", "Studio Video", "Điều khiển PC").map { OApp(listOf(it)) }),
            TrangO("Máy và tài khoản", listOf("Thiết bị & AI", "Quản lý tài khoản", "Ngăn ứng dụng", "Bản Web đầy đủ").map { OApp(listOf(it)) }),
        ))
    }
}

/** Nơi cất một bộ trang (màn Ứng dụng, màn hình chính): đọc, ghi, hoàn tác một bước. */
open class KhoTrang(private val tep: String, private val goc: () -> BoTrang) {
    var bo by mutableStateOf(goc()); private set
    private var daDoc = false
    private var truoc: BoTrang? = null
    val lui get() = truoc != null
    private fun p(c: Context) = c.applicationContext.getSharedPreferences(tep, Context.MODE_PRIVATE)
    fun nap(c: Context) { if (!daDoc) { daDoc = true; bo = BoTrang.doc(p(c).getString("bo", null)) ?: goc() } }
    fun dat(c: Context, m: BoTrang) { nap(c); if (m == bo) return; truoc = bo; bo = m; p(c).edit().putString("bo", m.json()).apply() }
    fun hoanTac(c: Context) { truoc?.let { t -> bo = t; truoc = null; p(c).edit().putString("bo", t.json()).apply() } }
    fun macDinh(c: Context) = dat(c, goc())
}

/** Bố cục màn Ứng dụng, và hiểu lời nói về sắp xếp ứng dụng. */
object TrangApp : KhoTrang("trang_app", { BoTrang.MAC_DINH }) {

    private fun gon(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9& ]"), " ").replace(Regex("\\s+"), " ").trim()
    private val GOI = mapOf("buoi hoc" to "Cuộc họp", "hop" to "Cuộc họp", "viec can lam" to "Việc hôm nay", "so viec" to "Việc hôm nay", "y khoa" to "Kho Y khoa", "studio" to "Studio Video",
        "may tinh" to "Điều khiển PC", "dieu khien may tinh" to "Điều khiển PC", "thiet bi" to "Thiết bị & AI", "tai khoan" to "Quản lý tài khoản", "ban web" to "Bản Web đầy đủ")
    private fun tim(ten: String, co: Collection<String>): String? {
        val t = gon(ten).removePrefix("ung dung ").removePrefix("app ").removePrefix("muc ").trim()
        return co.firstOrNull { gon(it) == t } ?: GOI[t]?.takeIf { it in co }
    }

    /**
     * "gom ghi chú với quét chữ", "chuyển studio sang trang 2", "ẩn chợ kỹ năng", "hiện lại studio", "thêm trang", "bớt trang 3", "chế độ đơn giản".
     * Trả về câu đáp; null: không phải lệnh sắp xếp, hoặc không chắc là nói về ứng dụng nào, để chỗ khác lo.
     */
    /** Lấy lại đúng chữ có dấu người dùng nói cho đoạn đã bỏ dấu [khongDau]. */
    internal fun chuGoc(cau: String, khongDau: String): String {
        val w = cau.trim().split(Regex("\\s+")); val n = khongDau.split(' ').size
        val i = (w.size - n downTo 0).firstOrNull { gon(w.subList(it, it + n).joinToString(" ")) == khongDau } ?: return khongDau.replaceFirstChar { it.uppercase() }
        return w.subList(i, i + n).joinToString(" ").trim('.', '!', ',', '"', '“', '”').replaceFirstChar { it.uppercase() }
    }

    fun lenh(c: Context, cau: String): String? {
        val t = gon(cau).removePrefix("paos ").removePrefix("em ").removePrefix("hay ").removeSuffix(" di").removeSuffix(" nhe").removeSuffix(" giup toi").removeSuffix(" giup anh").trim()
        if (t.length > 90) return null
        Regex("^(?:bat |chuyen sang |doi sang |dung |ve )?(?:che do |giao dien )(don gian|day du)$").find(t)?.let {
            val dg = it.groupValues[1] == "don gian"; CheDo.dat(c, dg)
            return if (dg) "Em chuyển sang chế độ đơn giản rồi, chỉ còn những mục dùng hằng ngày. Muốn thấy lại hết, nói \"chế độ đầy đủ\"." else "Em mở lại chế độ đầy đủ rồi."
        }
        Regex("^(an|tat|bo|hien|hien lai|bat|mo lai) (?:muc |the )?lich hoc$").find(t)?.let {
            val hien = it.groupValues[1].let { d -> d.startsWith("hien") || d == "bat" || d == "mo lai" }
            com.drtamphuc.aiteam.os.ui.HomeLayout.run { load(c); toggle(c, "lich-hoc", hien) }
            return if (hien) "Em hiện lại lịch học và nhắc trước giờ học." else "Em ẩn lịch học rồi, cũng thôi nhắc giờ học. Cần lại thì nói \"hiện lịch học\"."
        }
        NenMan.lenh(c, t)?.let { dap ->
            val dang = PaosLauncher.isDefault(c)
            if (dap == "MO_BANG") {
                if (!dang) { NenMan.moBang = false; return "Hình nền này dành cho lúc PAOS làm màn hình chính. Bạn bật ở Cài đặt, mục Màn hình chính, rồi nói lại với em nhé." }
                android.os.Handler(android.os.Looper.getMainLooper()).post { com.drtamphuc.aiteam.os.ui.OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.HOME) }
                return "Em mở bảng hình nền rồi, bạn chọn hình và kéo độ mờ tuỳ ý."
            }
            return if (dang) dap else "$dap Khi PAOS làm màn hình chính thì bạn sẽ thấy."
        }
        nap(c); val b = bo; val co = b.tatCa
        if (Regex("^(?:them|tao) (?:mot |1 )?trang(?: moi| ung dung)?(?: moi)?$").matches(t)) {
            if (b.trang.size >= BoTrang.TOI_DA) return "Đang có ${b.trang.size} trang, nhiều nhất rồi ạ."
            dat(c, b.themTrang()); return "Em thêm trang ${bo.trang.size} rồi. Nói \"chuyển … sang trang ${bo.trang.size}\" để đưa ứng dụng qua."
        }
        // "Tạo trang mới tên Giải trí", "đổi tên trang 2 thành Học tập". Trang web thì để AI làm.
        Regex("^(?:them|tao) (?:mot |1 )?trang (?:moi |ung dung )*(?:dat |co )?(?:ten|goi)(?: la)? (.+)$").find(t)?.let { m ->
            if (b.trang.size >= BoTrang.TOI_DA) return "Đang có ${b.trang.size} trang, nhiều nhất rồi ạ."
            val ten = chuGoc(cau, m.groupValues[1]); dat(c, b.themTrang(ten))
            return "Em thêm trang $ten rồi. Nói \"chuyển … sang trang ${bo.trang.size}\" để đưa ứng dụng qua."
        }
        Regex("^(?:doi|dat) ten trang (\\d) (?:thanh |la )?(.+)$").find(t)?.let { m ->
            val i = m.groupValues[1].toInt() - 1
            if (i !in b.trang.indices) return "Hiện chỉ có ${b.trang.size} trang ạ."
            val ten = chuGoc(cau, m.groupValues[2]); dat(c, b.doiTen(i, ten)); return "Em đổi tên trang ${i + 1} thành $ten rồi."
        }
        Regex("^(?:bot|xoa|bo) trang (\\d)$").find(t)?.let {
            val i = it.groupValues[1].toInt() - 1
            if (i !in b.trang.indices) return "Hiện chỉ có ${b.trang.size} trang ạ."
            if (b.trang.size < 2) return "Còn đúng một trang nên em giữ lại."
            dat(c, b.botTrang(i)); return "Em bớt trang ${i + 1} rồi, ứng dụng trong đó dồn sang trang bên cạnh."
        }
        Regex("^(?:chuyen|dua|doi) (.+?) (?:sang|qua|vao|den|toi) trang (\\d|moi)$").find(t)?.let { m ->
            val k = tim(m.groupValues[1], co) ?: return null
            val i = m.groupValues[2].toIntOrNull()?.minus(1) ?: b.trang.size
            if (i > b.trang.size || i < 0 || i >= BoTrang.TOI_DA) return "Hiện chỉ có ${b.trang.size} trang ạ."
            dat(c, b.chuyen(k, i)); return "Em đưa $k sang trang ${i + 1} rồi."
        }
        Regex("^(?:gom|gop|nhom) (.+)$").find(t)?.let { m ->
            val (ds, ten) = Regex("^(.+?) (?:thanh|vao) nhom (.+)$").find(m.groupValues[1])?.let { it.groupValues[1] to it.groupValues[2] } ?: (m.groupValues[1] to "")
            val k = ds.split(Regex(" (?:voi|va|cung) |, ")).map { tim(it, co) ?: return null }.distinct()
            if (k.size < 2) return null
            // Tên nhóm lấy đúng chữ có dấu người dùng nói, không lấy bản đã bỏ dấu.
            val tenGoc = if (ten.isEmpty()) "" else cau.trim().split(Regex("\\s+")).takeLast(ten.split(' ').size).joinToString(" ").trimEnd('.', '!')
            dat(c, k.drop(1).fold(b) { x, y -> x.gom(y, k[0], tenGoc) }); return "Em gom ${k.joinToString(", ")} vào một nhóm rồi."
        }
        Regex("^(?:an|cat|giau) (.+)$").find(t)?.let { m ->
            val k = tim(m.groupValues[1], co) ?: return null
            if (k == "Cài đặt") return "Cài đặt em giữ lại, ẩn đi thì khó mở lại các mục khác."
            dat(c, b.anDi(k)); return "Em ẩn $k rồi. Cần lại thì nói \"hiện lại $k\"."
        }
        Regex("^(?:hien lai|hien|bo an|mo lai) (.+)$").find(t)?.let { m ->
            val k = tim(m.groupValues[1], b.an) ?: return null
            dat(c, b.hienLai(k)); return "Em hiện lại $k ở trang cuối rồi."
        }
        return null
    }
}
