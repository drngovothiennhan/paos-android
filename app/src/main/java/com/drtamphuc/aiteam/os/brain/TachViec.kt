package com.drtamphuc.aiteam.os.brain

/**
 * Một câu giao nhiều việc ("nhắc tôi 20h uống thuốc và soạn kế hoạch ôn thi Nội") → từng việc riêng để làm song song.
 * Luật chữ, không gọi mô hình. Thà không tách còn hơn tách sai: chỉ tách khi MỌI phần đều mở đầu bằng động từ giao việc
 * và không phần nào nhắc lại phần trước ("rồi gửi nó", "dịch bản đó").
 */
object TachViec {
    private fun fold(s: String) = NoiChuan.bo(s)

    private val MO_DAU = Regex("^(?:(?:em|paos|hay|giup|cho|toi|anh|minh|va|dong thoi|voi lai) )*(nhac|them (viec|cong viec)|viec moi|tao viec|ghi (chu|nho|lai)|luu ghi chu|dat bao thuc|bao thuc|hen gio|xem (lich|viec)|tim|tra|mo|soan|viet|lam|tao|lap|dich|tom tat|giai thich|so sanh|tinh|kiem tra|doc)\\b")
    /** Chỉ vào thứ đã nói trước đó: phần này phụ thuộc phần kia. "tối nay/hôm nay" không tính. */
    private val NHAC_LAI = Regex("(?<!hom |toi |sang |trua |chieu |dem |tuan |thang )\\bnay\\b|\\b(no|vua (soan|viet|lam|tao|dich|tom tat)|o tren|ket qua (do|tren)|cai do|ban do|bai do|file do|tep do|viec do|doan do)\\b")
    private val NOI_TIEP = Regex("\\b(roi|sau do|xong thi|xong roi)\\b")

    /** Câu tự đứng một mình: giao thêm được ngay trong lúc việc khác còn chạy, không cần chờ hay kèm ngữ cảnh cũ. */
    fun docLap(cau: String): Boolean { val f = fold(cau); return MO_DAU.containsMatchIn(f) && !NHAC_LAI.containsMatchIn(f) && f.split(' ').size >= 3 && !Regex("^(viet|lam|soan|dich|tom tat|giai thich) (lai|tiep|ngan|dai|ro|ky|them|vi sao|tai sao|cau|doan|muc|phan|y|buoc)\\b").containsMatchIn(f) }

    fun tach(cau: String): List<String> {
        val goc = cau.trim()
        if (goc.length !in 12..600 || goc.any { it == '"' || it == '“' || it == '{' }) return listOf(goc)
        val dong = goc.split('\n', ';').map { it.trim().replace(Regex("^(\\d{1,2}[.)]|[-•*+])\\s+"), "") }.filter { it.isNotBlank() }
        val phan = if (dong.size > 1) dong else catTrongDong(goc)
        if (phan.size !in 2..8 || phan.any { !docLap(it) }) return listOf(goc)
        if (NOI_TIEP.containsMatchIn(fold(goc))) return listOf(goc)
        // Một dòng nối bằng "và"/dấu phẩy: chỉ tách khi có việc máy tự làm được ngay; toàn việc trí tuệ thì để AI Team tự chia.
        if (dong.size == 1 && phan.none { laNhe(it) }) return listOf(goc)
        // Mở ứng dụng khác làm PAOS lùi ra nền: để sau cùng.
        return phan.map { it.trim().trimEnd('.', ',').replaceFirstChar(Char::uppercase) }.sortedBy { if (moApp(it)) 1 else 0 }
    }

    fun moApp(cau: String) = Regex("^(?:(?:em|paos|hay|giup|toi|anh|minh) )*mo\\b").containsMatchIn(fold(cau))
    private fun laNhe(p: String) = moApp(p) || LuatNgoaiTuyen.phanTich(p)?.let { it.ten in ViecNhe.CONG_CU_MAY } == true

    /** Cắt ở dấu phẩy, "và", "đồng thời" chỉ khi phía sau là động từ giao việc ("mua sữa và trứng" giữ nguyên). */
    private fun catTrongDong(s: String): List<String> {
        val moc = Regex("(?i)\\s*(?:[,.]\\s+(?:và\\s+|đồng thời\\s+)?|\\s+(?:và|đồng thời|với lại|va|dong thoi)\\s+)").findAll(s)
        val ra = mutableListOf<String>(); var dau = 0
        for (m in moc) if (MO_DAU.containsMatchIn(fold(s.substring(m.range.last + 1)))) { ra += s.substring(dau, m.range.first); dau = m.range.last + 1 }
        ra += s.substring(dau)
        return ra.filter { it.isNotBlank() }
    }
}

/** Bỏ dấu, chữ thường, gọn khoảng trắng: dùng chung cho các luật chữ. */
internal object NoiChuan {
    fun bo(s: String): String = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd').replace('Đ', 'D').lowercase().replace(Regex("\\s+"), " ").trim()
}
