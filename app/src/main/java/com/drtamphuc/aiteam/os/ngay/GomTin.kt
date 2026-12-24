package com.drtamphuc.aiteam.os.ngay

import com.drtamphuc.aiteam.os.brain.ViecNhe

/** Gom thông báo: cùng một người, một nhóm thì thành một thẻ; tin cần xem lên trước, lượt thích và quảng cáo xuống cuối. */
object GomTin {
    enum class Muc(val ten: String) { CAN("Cần xem trước"), THUONG("Tin mới"), PHU("Không gấp") }
    data class Tin(val khoa: String, val nguon: String, val tieu: String, val chu: String, val luc: Long, val daXem: Boolean)
    data class Nhom(val khoa: String, val muc: Muc, val tin: List<Tin>) { val dau get() = tin.first(); val moi get() = tin.count { !it.daXem } }

    private fun gon(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd').replace('Đ', 'D').lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
    private val NHE = Regex("\\b(da thich|bay to cam xuc|tha tim|goi y cho ban|co the ban biet|dang cho ban|ban co thong bao moi|bat dau theo doi|da xem trang|vua dang|khuyen mai|giam gia|uu dai|voucher|flash sale)\\b")

    fun muc(t: Tin, trongSo: Map<String, Int> = emptyMap()): Muc {
        val f = gon(t.tieu + " " + t.chu); val d = ViecNhe.diem(t.nguon, t.tieu, t.chu, trongSo)
        return when { d >= 5 -> Muc.CAN; NHE.containsMatchIn(f) || d < 0 -> Muc.PHU; else -> Muc.THUONG }
    }

    /** Thẻ xếp theo mức rồi mới nhất trước. Nhóm đã xem hết thì không còn là "cần xem". */
    fun gom(ds: List<Tin>, trongSo: Map<String, Int> = emptyMap()): List<Nhom> = ds.groupBy { it.nguon + "|" + gon(it.tieu).ifBlank { it.khoa } }.map { (k, v) ->
        val tin = v.sortedByDescending { it.luc }; val chua = tin.filter { !it.daXem }.ifEmpty { tin }
        Nhom(k, chua.minOf { muc(it, trongSo) }.let { if (it == Muc.CAN && tin.all { t -> t.daXem }) Muc.THUONG else it }, tin)
    }.sortedWith(compareBy<Nhom> { it.muc }.thenByDescending { it.dau.luc })

    /** Một câu đầu màn: có gì cần xem, của ai. */
    fun tom(ds: List<Nhom>): String {
        val moi = ds.filter { it.moi > 0 }; val can = moi.filter { it.muc == Muc.CAN }
        if (moi.isEmpty()) return "Không có gì mới."
        if (can.isEmpty()) return "Không có tin gấp. ${moi.sumOf { it.moi }} tin mới, xem lúc rảnh cũng được."
        val ten = can.take(2).joinToString(", ") { it.dau.tieu.ifBlank { it.dau.nguon }.take(32) }
        return "${can.size} mục cần xem trước: $ten" + (if (can.size > 2) " và ${can.size - 2} mục khác." else ".")
    }
}
