package com.drtamphuc.aiteam.os.ai

import kotlin.math.roundToInt

/**
 * Chọn luồng xử lý giữa trên máy và máy chủ AI Team cho quét chữ (OCR) và đọc to (TTS).
 *
 * Nguyên tắc: làm trên máy trước (nhanh, ảnh/chữ không rời điện thoại); chỉ nhờ máy chủ khi kết quả trên máy có dấu
 * hiệu sai (độ tin cậy thấp, tiếng Việt mất dấu, máy không có giọng Việt) và máy đã ghép với máy chủ. Luôn báo cho
 * người dùng biết kết quả đến từ đâu.
 */
object LuongXuLy {
    /** Dưới mức này coi như ML Kit đọc chưa chắc. */
    const val NGUONG_TIN_CAY = 0.75f

    /** Đoạn tối đa mỗi lần gửi giọng đọc máy chủ (máy chủ nhận ≤ 1200 ký tự). */
    const val DOAN_GIONG_MAY_CHU = 1100

    enum class Nguon { MAY, MAY_CHU }

    /** Mất mạng ([rieng]) thì không dùng giọng mạng của Android và không gửi chữ tới AI Team. */
    fun noiDoc(rieng: Boolean, coGiongViet: Boolean, ngoaiTuyen: Boolean, daGhep: Boolean): Nguon? = when {
        coGiongViet && ngoaiTuyen -> Nguon.MAY
        rieng -> null
        coGiongViet -> Nguon.MAY
        daGhep -> Nguon.MAY_CHU
        else -> null
    }

    data class KetQuaOcr(val text: String, val nguon: Nguon, val tinCay: Float?) {
        fun nhan(lyDo: String? = null): String {
            val kiem = if ((tinCay ?: 1f) < 0.75f) " Ảnh hơi khó đọc, bạn xem lại vài chữ nhé." else ""
            return when (nguon) {
                Nguon.MAY -> "Đọc ngay trên máy, ảnh không gửi đi đâu.$kiem"
                Nguon.MAY_CHU -> "AI Team đã đọc lại cho rõ dấu" + (lyDo?.let { " vì $it" } ?: "") + ".$kiem"
            }
        }
    }

    private val DAU_VIET = Regex("[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ]")

    /** Từ tiếng Việt hay gặp khi bị mất dấu, đã bỏ các từ trùng tiếng Anh (the, to, do…) để khỏi nhận nhầm. */
    private val TU_VIET_MAT_DAU = setOf(
        "cua", "duoc", "nguoi", "khong", "nhung", "mot", "voi", "benh", "thuoc", "dieu", "nay", "nhieu", "phai",
        "cung", "truoc", "hoac", "neu", "thi", "cac", "trong", "nhan", "chung", "trieu", "chan", "doan", "tinh",
        "phuong", "phap", "dung", "lieu", "ngay", "uong", "kinh", "huyet", "khi", "tang", "phu", "gan",
    )

    /** Chữ tiếng Việt nhưng gần như không có dấu: dấu hiệu bộ nhận chữ trên máy làm rơi dấu. */
    fun matDauTiengViet(text: String): Boolean {
        val tu = Regex("\\p{L}+").findAll(text.lowercase()).map { it.value }.toList()
        if (tu.size < 6) return false
        val coDau = tu.count { DAU_VIET.containsMatchIn(it) }
        val trung = tu.filter { it in TU_VIET_MAT_DAU }.toSet().size
        return trung >= 3 && coDau.toFloat() / tu.size < 0.15f
    }

    /** Độ tin cậy trung bình theo số ký tự từng dòng (0..1); không dòng nào có điểm thì null. */
    fun tinCay(dong: List<Pair<String, Float?>>): Float? {
        val co = dong.mapNotNull { (t, c) -> if (c != null && c >= 0f && t.isNotBlank()) t.length to c else null }
        if (co.isEmpty()) return null
        return (co.sumOf { (n, c) -> n * c.toDouble() } / co.sumOf { it.first }).toFloat()
    }

    /** Lý do nên nhờ máy chủ đọc lại; null = kết quả trên máy dùng được. */
    fun lyDoCanMayChu(text: String, tinCay: Float?): String? = when {
        text.isBlank() -> "trên máy không thấy chữ"
        matDauTiengViet(text) -> "chữ tiếng Việt trên máy bị mất dấu"
        tinCay != null && tinCay < NGUONG_TIN_CAY -> "trên máy đọc chưa chắc (${(tinCay * 100).roundToInt()}%)"
        else -> null
    }

    /** Chọn bản đúng hơn: ưu tiên bản còn dấu tiếng Việt, rồi tới bản có độ tin cậy cao hơn rõ rệt. */
    fun chon(may: KetQuaOcr, mayChu: KetQuaOcr?): KetQuaOcr {
        if (mayChu == null || mayChu.text.isBlank()) return may
        if (may.text.isBlank()) return mayChu
        val mayMat = matDauTiengViet(may.text)
        val chuMat = matDauTiengViet(mayChu.text)
        if (mayMat != chuMat) return if (mayMat) mayChu else may
        return if ((mayChu.tinCay ?: 0f) > (may.tinCay ?: 0.8f) + 0.05f) mayChu else may
    }

    /** Chia văn bản dài thành đoạn ≤ [toiDa] ký tự, cắt ở cuối câu (rồi dấu phẩy, khoảng trắng) để đọc liền mạch. */
    fun chiaDoanDoc(text: String, toiDa: Int): List<String> {
        val t = text.trim()
        if (t.isEmpty() || toiDa < 20) return listOfNotNull(t.ifEmpty { null })
        val ra = ArrayList<String>()
        var i = 0
        while (i < t.length) {
            if (t.length - i <= toiDa) { ra += t.substring(i); break }
            val cua = t.substring(i, i + toiDa)
            var cat = cua.lastIndexOfAny(charArrayOf('.', '!', '?', '\n', ';', ':', '…'))
            if (cat < toiDa / 3) cat = cua.lastIndexOf(',')
            if (cat < toiDa / 3) cat = cua.lastIndexOf(' ')
            if (cat < toiDa / 3) cat = toiDa - 1
            ra += cua.substring(0, cat + 1)
            i += cat + 1
        }
        return ra.map { it.trim() }.filter { it.isNotEmpty() }
    }
}
