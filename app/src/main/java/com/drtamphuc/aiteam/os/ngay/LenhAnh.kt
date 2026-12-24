package com.drtamphuc.aiteam.os.ngay

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.sqrt

/** Chỉnh màu bằng một ma trận duy nhất: xem trước tức thì, lưu ra đúng như đang thấy. Mỗi thông số -1..1, 0 là giữ nguyên. */
data class MauAnh(val sang: Float = 0f, val tuongPhan: Float = 0f, val dam: Float = 0f, val am: Float = 0f, val phai: Float = 0f) {
    val khong get() = this == MauAnh()
    fun cong(o: MauAnh) = MauAnh(k(sang + o.sang), k(tuongPhan + o.tuongPhan), k(dam + o.dam), k(am + o.am), k(phai + o.phai))
    fun nhan(t: Float) = MauAnh(sang * t, tuongPhan * t, dam * t, am * t, phai * t)
    private fun k(v: Float) = v.coerceIn(-1f, 1f)

    /** Ma trận 4x5 theo thứ tự của Android ColorMatrix. */
    fun maTran(): FloatArray {
        val s = if (dam < 0) 1f + dam else 1f + dam * .9f; val c = 1f + tuongPhan * .55f
        val tang = 1f + sang * .45f; val r = tang * (1f + am * .16f); val b = tang * (1f - am * .16f)
        val lech = 128f * (1f - c) + sang * 18f + phai * 34f; val ep = 1f - abs(phai) * .2f
        fun hang(kr: Float, i: Int) = FloatArray(5).also { h ->
            val l = floatArrayOf(.213f, .715f, .072f); for (j in 0..2) h[j] = (l[j] * (1 - s) + if (i == j) s else 0f) * c * kr * ep; h[4] = lech }
        return hang(r, 0) + hang(tang, 1) + hang(b, 2) + floatArrayOf(0f, 0f, 0f, 1f, 0f)
    }

    companion object {
        /** Kiểu màu dựng sẵn; chỉnh được đậm nhạt. */
        val KIEU = listOf(
            "Gốc" to MauAnh(), "Trong trẻo" to MauAnh(sang = .22f, tuongPhan = .12f, dam = .18f), "Ấm áp" to MauAnh(sang = .08f, tuongPhan = .08f, dam = .15f, am = .5f),
            "Mát" to MauAnh(sang = .06f, dam = .05f, am = -.45f), "Đậm đà" to MauAnh(tuongPhan = .4f, dam = .45f), "Phim" to MauAnh(tuongPhan = -.1f, dam = -.22f, am = .22f, phai = .5f),
            "Đen trắng" to MauAnh(tuongPhan = .22f, dam = -1f), "Hoài cổ" to MauAnh(sang = .05f, tuongPhan = -.12f, dam = -.55f, am = .75f, phai = .35f),
        )

        /** Ma trận đưa sắc độ của [anh] về gần [mau]: khớp độ sáng trung bình và độ trải của từng kênh, có chặn để không cháy ảnh. */
        fun theoMau(anh: IntArray, mau: IntArray, luc: Float = .75f): FloatArray {
            fun do_(p: IntArray, dich: Int): Pair<Float, Float> {
                if (p.isEmpty()) return 128f to 50f
                var t = 0.0; p.forEach { t += it shr dich and 255 }; val tb = t / p.size; var v = 0.0; p.forEach { val d = (it shr dich and 255) - tb; v += d * d }
                return tb.toFloat() to sqrt(v / p.size).toFloat()
            }
            val m = FloatArray(20); m[18] = 1f
            for ((i, d) in intArrayOf(16, 8, 0).withIndex()) {
                val (ta, sa) = do_(anh, d); val (tm, sm) = do_(mau, d)
                val k = 1f + ((sm / maxOf(sa, 8f)).coerceIn(.65f, 1.5f) - 1f) * luc
                m[i * 5 + i] = k; m[i * 5 + 4] = (ta + (tm - ta) * luc) - k * ta
            }
            return m
        }
    }
}

/** Câu nói thường thành các bước sửa ảnh, theo đúng thứ tự người dùng nói. */
object LenhAnh {
    enum class Viec { TU_DEP, NET, GIAY, MO_NEN, TACH_NEN, CHE, XOA_VAT, XOAY, LAT, THANG, CAT, VE, TRA_LAI, LUU, CHIA_SE }
    sealed interface Buoc
    data class Lam(val viec: Viec, val tiLe: Float = 0f) : Buoc
    data class Mau(val m: MauAnh) : Buoc

    private fun f(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace(Regex("[^a-z0-9:%, ]"), " ").replace(Regex("\\s+"), " ").trim()
    private const val K = "(?:bot|giam|dung|khong|dung co)"
    private class L(re: String, val tao: (MatchResult, Float) -> Buoc) { val re = Regex("\\b(?:$re)\\b") }
    private fun muc(d: String): Float = when { Regex("\\b(?:rat|that|manh|hon nhieu|nhieu|cuc|toi da|han)\\b").containsMatchIn(d) -> .7f; Regex("\\b(?:chut|ti|nhe|hoi|xiu)\\b").containsMatchIn(d) -> .2f; else -> .4f }

    // Cụm dài đứng trước để không bị cụm ngắn ăn mất.
    private val LUAT = listOf(
        L("(?:lam )?mo (?:cai )?(?:nen|hau canh|phong nen|xung quanh|phia sau)|xoa phong|chan dung") { _, _ -> Lam(Viec.MO_NEN) },
        L("(?:tach|xoa|bo|cat) (?:bo )?(?:cai )?(?:nen|phong nen|hau canh)|nen trong suot|tach (?:nguoi|vat)") { _, _ -> Lam(Viec.TACH_NEN) },
        L("(?:sach|quet|khu bong|lam sach) (?:to )?(?:giay|tai lieu|trang giay|van ban)|(?:lam )?trang giay|khu bong") { _, _ -> Lam(Viec.GIAY) },
        L("che (?:di |bot |het )?(?:so|thong tin|email|sdt|dien thoai|tai khoan|rieng tu|cccd|can cuoc)[a-z ]{0,24}?(?= roi|,|$)|giau (?:so|thong tin)|che rieng tu") { _, _ -> Lam(Viec.CHE) },
        L("(?:xoa|tay|bo|go) (?:cai |di |bo )?(?:vat|nguoi|chu|vet|day dien|rac|cho nay|do)[a-z ]{0,20}?(?= roi|,|$)|tay vat") { _, _ -> Lam(Viec.XOA_VAT) },
        L("(?:tra lai|ve) (?:nhu cu|anh goc|ban dau)|hoan tac|lam lai tu dau") { _, _ -> Lam(Viec.TRA_LAI) },
        L("den trang|trang den|bo mau|mat mau") { _, _ -> Mau(MauAnh.KIEU.first { it.first == "Đen trắng" }.second) },
        L("hoai co|co dien|xua cu|kieu xua|vintage") { _, _ -> Mau(MauAnh.KIEU.first { it.first == "Hoài cổ" }.second) },
        L("mau phim|kieu phim|nhu phim") { _, _ -> Mau(MauAnh.KIEU.first { it.first == "Phim" }.second) },
        L("$K sang|toi (?:hon|lai|di|bot)|lam toi|qua sang|choi qua|bi choi") { _, l -> Mau(MauAnh(sang = -l)) },
        L("sang (?:hon|len|them)|tang sang|lam sang|qua toi|bi toi|anh toi|toi qua|nguoc sang") { _, l -> Mau(MauAnh(sang = l)) },
        L("$K tuong phan") { _, l -> Mau(MauAnh(tuongPhan = -l)) }, L("(?:tang |them )?tuong phan(?: hon)?") { _, l -> Mau(MauAnh(tuongPhan = l)) },
        L("nhat mau|(?:$K) (?:dam|ruc|mau)|mau nhat|diu mau") { _, l -> Mau(MauAnh(dam = -l)) }, L("dam mau|mau (?:dam|ruc|tuoi)|ruc ro|tuoi (?:hon|tan|mau)|dam (?:hon|da)") { _, l -> Mau(MauAnh(dam = l)) },
        L("(?:am|vang) (?:hon|len|ap|them)|tong am|mau am") { _, l -> Mau(MauAnh(am = l)) }, L("(?:lanh|mat|xanh) (?:hon|len|them|me)|tong lanh|mau lanh|bot vang|am vang|bi vang") { _, l -> Mau(MauAnh(am = -l)) },
        L("(?:lam |cho )?(?:net|ro) (?:hon|len|them|net)|lam net|bi mo|bot mo|khu mo") { _, _ -> Lam(Viec.NET) },
        L("lat (?:ngang|guong|anh|nguoc)|soi guong") { _, _ -> Lam(Viec.LAT) }, L("xoay(?: (?:ngang|doc|anh|90|phai|trai|lai))*") { _, _ -> Lam(Viec.XOAY) },
        L("(?:lam |cho |canh )?thang (?:lai|hang|ra|theo chu)|lam thang|bi nghieng|het nghieng") { _, _ -> Lam(Viec.THANG) },
        L("(?:cat )?(?:hinh |anh |khung )?vuong|1:1|anh dai dien") { _, _ -> Lam(Viec.CAT, 1f) }, L("(?:cat )?(?:ti le |khung )?(\\d{1,2}):(\\d{1,2})") { m, _ -> Lam(Viec.CAT, m.groupValues[1].toFloat() / maxOf(1f, m.groupValues[2].toFloat())) },
        L("(?:hinh |anh )?(?:story|tin doc|doc man hinh)") { _, _ -> Lam(Viec.CAT, 9f / 16) }, L("cat(?: (?:anh|bot|xen|goc))?") { _, _ -> Lam(Viec.CAT) },
        L("(?:tu )?(?:lam )?dep (?:hon|len|lai)|lam dep|tu dep|tu dong|chinh dep|sua cho dep") { _, _ -> Lam(Viec.TU_DEP) },
        L("ve (?:len|vao|mui ten|khoanh)|ghi chu len|danh dau|khoanh do") { _, _ -> Lam(Viec.VE) },
        L("chia se|gui (?:di|cho|qua)") { _, _ -> Lam(Viec.CHIA_SE) }, L("luu(?: lai| anh)*") { _, _ -> Lam(Viec.LUU) },
    )

    fun hieu(cau: String): List<Buoc> {
        val g = f(cau); if (g.isBlank()) return emptyList()
        val da = BooleanArray(g.length); val ra = ArrayList<Pair<Int, Buoc>>()
        for (l in LUAT) for (m in l.re.findAll(g)) {
            if (m.range.any { da[it] }) continue
            // "đừng xoá nền" không phải lệnh xoá nền.
            if (Regex("\\b(?:dung|khong can|khoi|khong)\\s*$").containsMatchIn(g.substring(0, m.range.first))) { m.range.forEach { da[it] = true }; continue }
            m.range.forEach { da[it] = true }
            val quanh = g.substring(0, m.range.first).takeLast(6) + " " + m.value + " " + g.substring(m.range.last + 1).split(Regex(",| roi | va ")).first().split(' ').take(4).joinToString(" ")
            ra += m.range.first to l.tao(m, muc(quanh))
        }
        // Lưu và chia sẻ luôn sau cùng; các chỉnh màu liền nhau gộp một bước.
        val ds = ra.sortedBy { it.first }.map { it.second }.distinct(); val cuoi = ds.filter { it is Lam && (it.viec == Viec.LUU || it.viec == Viec.CHIA_SE) }
        val kq = ArrayList<Buoc>()
        for (b in ds - cuoi.toSet()) { val t = kq.lastOrNull(); if (b is Mau && t is Mau) kq[kq.size - 1] = Mau(t.m.cong(b.m)) else kq += b }
        return kq + cuoi
    }
}
