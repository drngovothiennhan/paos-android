package com.drtamphuc.aiteam.os.brain

import android.content.Context
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.json.JSONArray
import org.json.JSONObject

/**
 * Gợi ý tạo kỹ năng: người dùng hỏi gần giống nhau từ 3 lần trở lên, trong ít nhất 2 ngày, thì PAOS đề nghị gói lại thành
 * một kỹ năng (chuẩn paos-kynang/1). Chỉ gợi ý; xem trước và bấm đồng ý mới lưu. Lịch sử chỉ nằm trên máy này.
 * Không bao giờ gợi ý cho câu hỏi kiến thức/y khoa (câu trả lời phải đến từ nguồn, không đóng băng thành ví dụ)
 * và cho lệnh đã có luật sẵn.
 */
object DeXuatKyNang {
    data class Luot(val cau: String, val tra: String, val ngay: Long)
    data class DeXuat(val id: String, val ten: String, val kichHoat: List<String>, val vidu: List<Luot>, val soLan: Int)

    const val TOI_THIEU_LAN = 3
    const val TOI_THIEU_NGAY = 2
    private const val GIONG_TOI_THIEU = 0.6
    private const val TOI_DA_LUOT = 150
    private const val DAI_CAU = 200
    private const val DAI_TRA = 400
    private const val TOI_DA_VIDU = 3

    private val DUNG = setOf("giup", "minh", "em", "toi", "nhe", "a", "di", "voi", "cho", "hay", "xin", "lam", "on", "sep", "ban", "oi", "duoc", "khong", "nha")

    private class Tu(val khoa: String, val goc: String)

    private fun tu(cau: String): List<Tu> =
        cau.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
            .map { Tu(SkillPack.fold(it), it) }
            .filter { it.khoa.length >= 2 && it.khoa !in DUNG && !it.khoa.all(Char::isDigit) }

    private fun khoaTu(cau: String): Set<String> = tu(cau).map { it.khoa }.toSet()

    private fun giong(a: Set<String>, b: Set<String>): Double {
        if (a.size < 2 || b.size < 2) return 0.0
        return a.intersect(b).size.toDouble() / a.union(b).size
    }

    /** Câu có đáng gói thành kỹ năng không: không phải câu hỏi kiến thức, không phải lệnh đã có luật sẵn. */
    private fun duDieuKien(cau: String): Boolean =
        !TroLyBrain.hoiKienThuc(cau) && !BamTriThuc.laCauHoiKienThuc(cau).let { it && BamTriThuc.laCauHoiRo(cau) } &&
            BanDoTinhNang.traLoi(cau) == null && LuatNgoaiTuyen.phanTich(cau) == null

    fun tim(ls: List<Luot>, daTu: Set<String> = emptySet(), daCo: List<KyNang> = emptyList()): DeXuat? {
        val ung = ls.filter { duDieuKien(it.cau) && it.tra.isNotBlank() }
        class Nhom(val hat: Set<String>, val ds: MutableList<Luot> = mutableListOf())
        val nhom = mutableListOf<Nhom>()
        for (l in ung) {
            val k = khoaTu(l.cau)
            val n = nhom.firstOrNull { giong(it.hat, k) >= GIONG_TOI_THIEU } ?: Nhom(k).also { nhom += it }
            n.ds += l
        }
        for (n in nhom.sortedByDescending { it.ds.size }) {
            if (n.ds.size < TOI_THIEU_LAN || n.ds.map { it.ngay }.toSet().size < TOI_THIEU_NGAY) continue
            val d = taoDeXuat(n.ds) ?: continue
            if (d.id in daTu) continue
            if (daCo.any { k -> k.id == d.id || d.vidu.any { v -> k.kichHoat.any { it.isNotBlank() && v.cau.lowercase().contains(it.lowercase()) } } }) continue
            return d
        }
        return null
    }

    private fun taoDeXuat(ds: List<Luot>): DeXuat? {
        val chung = ds.map { l -> tu(l.cau) }
        val dem = HashMap<String, Int>(); val goc = HashMap<String, String>()
        for (t in chung) for (x in t.distinctBy { it.khoa }) { dem[x.khoa] = (dem[x.khoa] ?: 0) + 1; goc.putIfAbsent(x.khoa, x.goc) }
        val kich = dem.filter { it.value * 3 >= ds.size * 2 }.keys.sortedWith(compareByDescending<String> { it.length }.thenBy { it }).take(5).mapNotNull { goc[it] }
        if (kich.isEmpty()) return null
        val seed = khoaTu(ds.first().cau).sorted().joinToString(" ")
        val ma = Integer.toHexString(seed.hashCode() and 0xffff).padStart(4, '0')
        val slug = kich.joinToString("-") { SkillPack.fold(it) }.replace(Regex("[^a-z0-9-]"), "").take(36)
        val moi = ds.sortedBy { it.ngay }.takeLast(TOI_DA_VIDU).map { Luot(it.cau.trim().take(DAI_CAU), it.tra.trim().take(DAI_TRA), it.ngay) }
        val ten = "Hay hỏi: " + ds.last().cau.trim().take(40)
        return DeXuat("tu-$slug-$ma".take(48), ten, kich, moi, ds.size)
    }

    /** Nội dung tệp kỹ năng (paos-kynang/1) cho đề xuất đã được người dùng duyệt. */
    fun taoJson(d: DeXuat, ten: String = d.ten): String {
        val huongDan = ("Người dùng hay hỏi kiểu này: \"${d.vidu.last().cau}\". Trả lời theo cách và độ dài của các ví dụ kèm theo; " +
            "không bịa số liệu, thiếu dữ liệu thì nói rõ.").take(KyNang.MAX_HUONG_DAN)
        return JSONObject()
            .put("chuan", KyNang.CHUAN).put("id", d.id).put("ten", ten.trim().ifEmpty { d.ten }.take(60)).put("phienBan", "1")
            .put("nhom", "tu-duy").put("moTa", "Tạo từ việc bạn lặp lại ${d.soLan} lần").put("tacGia", "PAOS tự đề xuất, bạn duyệt")
            .put("huongDan", huongDan).put("congCu", JSONArray()).put("kichHoat", JSONArray(d.kichHoat))
            .put("vidu", JSONArray(d.vidu.map { JSONObject().put("hoi", it.cau).put("tra", it.tra) }))
            .toString()
    }

    // ---- Lưu trên máy ----
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_de_xuat_ky_nang", Context.MODE_PRIVATE)

    fun doc(c: Context): List<Luot> = runCatching {
        val a = JSONArray(prefs(c).getString("ls", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Luot(it.getString("c"), it.getString("t"), it.getLong("n")) }
    }.getOrDefault(emptyList())

    fun ghiNhan(c: Context, cau: String, tra: String, ngay: Long) {
        if (!bat(c) || cau.isBlank() || tra.isBlank() || cau.length > DAI_CAU * 2) return
        val ls = (doc(c) + Luot(cau.trim().take(DAI_CAU), tra.trim().take(DAI_TRA), ngay)).takeLast(TOI_DA_LUOT)
        prefs(c).edit().putString("ls", JSONArray(ls.map { JSONObject().put("c", it.cau).put("t", it.tra).put("n", it.ngay) }).toString()).apply()
    }

    fun deXuat(c: Context): DeXuat? =
        if (!bat(c)) null else tim(doc(c), daTu(c), KyNangKho.danhSach(c.applicationContext).map { it.kyNang })

    private fun daTu(c: Context): Set<String> = prefs(c).getStringSet("tu_choi", emptySet()) ?: emptySet()
    fun tuChoi(c: Context, id: String) = prefs(c).edit().putStringSet("tu_choi", daTu(c) + id).apply()
    fun bat(c: Context): Boolean = prefs(c).getBoolean("bat", true)
    fun datBat(c: Context, b: Boolean) = prefs(c).edit().putBoolean("bat", b).apply()

    /** Người dùng đồng ý: lưu kỹ năng; trả lỗi hoặc null nếu xong. */
    fun luuKyNang(c: Context, d: DeXuat, ten: String): String? = KyNangKho.nap(c.applicationContext, taoJson(d, ten))
}
