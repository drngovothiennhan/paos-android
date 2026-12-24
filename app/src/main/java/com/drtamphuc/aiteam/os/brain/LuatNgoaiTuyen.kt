package com.drtamphuc.aiteam.os.brain

import java.text.Normalizer
import java.time.LocalDate

/**
 * Luật cứng cho câu lệnh rõ ràng, chạy tức thì không cần mô hình (máy yếu, mô hình chưa tải, mô hình viết sai dòng công cụ).
 * Chỉ nhận câu mở đầu bằng cụm lệnh rõ; câu khác trả null để mô hình xử lý.
 */
object LuatNgoaiTuyen {
    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D')

    fun phanTich(raw: String, homNay: LocalDate = LocalDate.now()): CongCu.Goi? {
        val goc = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
        if (goc.isEmpty() || goc.length > 400) return null
        val f = fold(goc).lowercase()
        require(f.length == goc.length)

        fun sau(prefix: String): String? {
            if (!f.startsWith(prefix)) return null
            val r = goc.substring(prefix.length).trimStart(' ', ':', '-', ',').trim()
            return r.ifEmpty { null }
        }

        Regex("""(?:dat )?bao thuc (?:luc )?(\d{1,2})[:h](\d{2})""").matchEntire(f)?.let {
            return CongCu.Goi("dat_bao_thuc",mapOf("gio" to it.groupValues[1],"phut" to it.groupValues[2]))
        }
        Regex("""hen gio (\d+) phut""").matchEntire(f)?.let { return CongCu.Goi("hen_gio",mapOf("phut" to it.groupValues[1])) }
        Regex("""them su kien (.+) (\d{4}-\d\d-\d\d \d\d:\d\d)""").matchEntire(f)?.let {
            return CongCu.Goi("them_su_kien",mapOf("tieu_de" to goc.substring(it.groups[1]!!.range),"bat_dau" to it.groupValues[2]))
        }
        if (f == "doc thong bao") return CongCu.Goi("doc_thong_bao",emptyMap())
        // Ghi chú
        // D01: "ghi nhớ sở thích / nhớ lâu dài / từ nay…" là ghi nhớ có duyệt của AI Team, không phải ghi chú trên máy.
        if (ViecLoi.laGhiNhoSoThich(f)) return null
        for (p in listOf("ghi chu", "ghi nho", "ghi lai", "luu ghi chu")) sau(p)?.takeUnless { Regex("^(nay|do|kia|cua|truoc|hom)\\b.*(la gi|gi|nao|o dau|khong|chua|\\?)$").containsMatchIn(fold(it).lowercase()) }?.let { return CongCu.Goi("ghi_chu", mapOf("noi_dung" to it)) }

        // Tìm ghi chú: "tìm ghi chú mua thuốc" → tìm luôn, không chỉ mở màn Ghi chú.
        for (p in listOf("tim lai ghi chu", "tim trong ghi chu", "tim ghi chu", "tim note", "tra ghi chu")) sau(p)?.let { r ->
            val k = r.replace(Regex("^(?i)(ve|co|chua|nao)\\s+"), "").trim()
            if (k.isNotEmpty() && k.length <= 60 && !Regex("^(o dau|the nao|nhu the nao|bang cach nao|la gi)\\??$").matches(fold(k).lowercase())) return CongCu.Goi("tim_ghi_chu", mapOf("tu_khoa" to k))
        }
        // Việc: xem / đánh dấu xong.
        for (p in listOf("xong viec", "hoan thanh viec", "da xong viec", "danh dau xong")) sau(p)?.let { return CongCu.Goi("xong_viec", mapOf("tu_khoa" to it.replace(Regex("^(?i)viec\\s+"), ""))) }
        if (Regex("^(xem |liet ke |danh sach )?(cac )?viec( can lam)?( hom nay| con lai| dang mo| chua xong)?( cua anh)?( la gi| gi| nao)?\\??$").matches(f) && f.contains("viec") && f.length >= 7)
            return CongCu.Goi("xem_viec", if (f.contains("hom nay")) mapOf("loc" to "hom_nay") else emptyMap())
        if (Regex("^(hom nay )?(co )?(lich|su kien)( gi| nao)?( hom nay)?( khong)?\\??$|^xem lich( hom nay)?$|^lich hom nay( the nao| co gi)?\\??$").matches(f))
            return CongCu.Goi("xem_lich", emptyMap())
        // Thêm việc (kèm hạn nếu có)
        for (p in listOf("them viec", "viec moi", "nhac viec", "tao viec", "them cong viec")) sau(p)?.let { return viec(it, homNay) }

        // "nhắc tôi 20h uống thuốc", "nhắc anh mai nộp bài": có giờ/ngày rõ thì hẹn ngay trên máy. Nhắc lặp lại ("mỗi ngày") cần lịch của AI Team.
        if (!Regex("\\b(moi|hang|cu) (ngay|tuan|thang|sang|toi|chieu|thu|\\d)").containsMatchIn(f) && !Regex("\\b(sau|trong) \\d+ (phut|gio|tieng)|\\d+ (phut|tieng) nua").containsMatchIn(f))
            for (p in listOf("nhac toi", "nhac anh", "nhac em", "nhac minh", "nhac chi")) sau(p)?.let { r -> viec(r, homNay).takeIf { !it.thamSo["han"].isNullOrBlank() }?.let { return it } }

        // "mai 7 giờ nhắc mình mang hồ sơ", "nhắc mẹ uống thuốc lúc 8 giờ tối": thời điểm đứng trước, hoặc nhắc giúp người nhà. Phải có giờ/ngày rõ, không lặp lại.
        if (!Regex("\\b(moi|hang|cu) (ngay|tuan|thang|sang|toi|chieu|thu|\\d)|\\b(sau|trong) \\d+ (phut|gio|tieng)|\\d+ (phut|tieng) nua|\\bneu\\b|\\b(online|offline)\\b").containsMatchIn(f) && f.length <= 160) {
            Regex("^(.{2,40}?) (?:thi |nho )?nhac (?:toi|anh|em|minh|chi|sep) (.+)$").matchEntire(f)?.takeIf { Regex("\\b(mai|nay|thu|chu nhat|\\d{1,2} ?(h|gio|:)|\\d{1,2}/\\d{1,2})").containsMatchIn(it.groupValues[1]) }?.let { m ->
                return viec(goc.substring(m.groups[2]!!.range) + " " + goc.substring(m.groups[1]!!.range), homNay).takeIf { !it.thamSo["han"].isNullOrBlank() } }
            if (Regex("^nhac (me|ba|bo|cha|vo|chong|con|be|ong|co|chu|bac|di)\\b").containsMatchIn(f)) viec(goc, homNay).takeIf { !it.thamSo["han"].isNullOrBlank() }?.let { return it }
        }

        // Giờ ngày
        if (Regex("^(may gio( roi)?|bay gio la may gio|hom nay (la )?(ngay|thu) may|hom nay (la )?ngay bao nhieu|ngay may|xem gio|ngay hom nay)").containsMatchIn(f)) return CongCu.Goi("gio_ngay", emptyMap())

        // Tính toán: "x% của y", "tính ...", "bao nhiêu là ..."
        val fs = SoViet.doi(f)
        val tinhText = sau("tinh") ?: sau("bao nhieu la") ?: sau("ket qua")
        if (tinhText != null) return tinhTu(tinhText)
        Regex("^([0-9][0-9., ]*)\\s*%\\s*(cua|of)\\s*([0-9][0-9., ]*?)(?: (?:la|bang) (?:bao nhieu|may))?\\??$").matchEntire(fs)?.let { m ->
            return CongCu.Goi("tinh", mapOf("bieu_thuc" to "${m.groupValues[3].trim()}*${m.groupValues[1].trim()}/100"))
        }
        // "2 triệu 4 chia 3 người": có chữ số kiểu Việt hoặc phép tính bằng chữ thì tính trên bản đã đổi.
        if (fs != f) Regex("^([0-9(][0-9+\\-*/^%(). ,]*[0-9)%])(?: (?:nguoi|phan|ngay|thang|ban))?(?: (?:la|bang|duoc|moi nguoi)(?: (?:bao nhieu|may|nhieu))?| bao nhieu)?\\s*\\??$").matchEntire(fs)?.let { m ->
            if (Regex("[+\\-*/^]").containsMatchIn(m.groupValues[1])) return CongCu.Goi("tinh", mapOf("bieu_thuc" to m.groupValues[1].trim()))
        }
        // "27*15 bằng bao nhiêu", "12+5 = ?", "3x4 là mấy": bỏ đuôi hỏi rồi tính.
        Regex("^(.*?[0-9)%])\\s*(?:=|bang|la)?\\s*(?:bao nhieu|may|nhieu|\\?)?\\s*\\??$").matchEntire(f)?.let { m ->
            val bt = m.groupValues[1].trim()
            if (bt != f && Regex("^[0-9(][0-9+\\-*/x×÷^%(). ,]*[0-9)%]$").matches(bt) && Regex("[+\\-*/x×÷^]").containsMatchIn(bt)) return CongCu.Goi("tinh", mapOf("bieu_thuc" to goc.substring(0, bt.length)))
        }
        // Câu chỉ gồm biểu thức có phép tính
        if (Regex("^[0-9(][0-9+\\-*/x×÷^%(). ,]*[0-9)%]$").matches(f) && Regex("[+\\-*/x×÷^]").containsMatchIn(f)) return CongCu.Goi("tinh", mapOf("bieu_thuc" to goc))
        return null
    }

    private fun tinhTu(rest: String): CongCu.Goi? {
        val f = SoViet.doi(fold(rest).lowercase().trim()).replace(Regex("\\s*(?:nguoi|phan)?\\s*(?:la|bang)?\\s*(?:bao nhieu|may)?\\s*\\??$"), "")
        Regex("^([0-9][0-9., ]*)\\s*%\\s*(cua|of)\\s*([0-9][0-9., ]*)$").matchEntire(f)?.let { m ->
            return CongCu.Goi("tinh", mapOf("bieu_thuc" to "${m.groupValues[3].trim()}*${m.groupValues[1].trim()}/100"))
        }
        if (!Regex("[0-9]").containsMatchIn(f)) return null
        // "tính liều paracetamol 15mg/kg cho bé 12kg" không phải phép tính thuần: để AI trả lời, đừng báo "không hiểu".
        if (Regex("[a-z]{2,}").containsMatchIn(f) && runCatching { Calc.tinh(rest.trim()) }.isFailure) return null
        return CongCu.Goi("tinh", mapOf("bieu_thuc" to if (runCatching { Calc.tinh(rest.trim()) }.isSuccess) rest.trim() else f))
    }

    private fun viec(rest: String, homNay: LocalDate): CongCu.Goi {
        Regex("""^(.+?)\s+(?:(?:han|ngay) )?(\d{4}-\d{2}-\d{2}(?: \d\d:\d\d)?)$""").matchEntire(fold(rest).lowercase())?.let {
            return CongCu.Goi("them_viec",mapOf("tieu_de" to rest.substring(it.groups[1]!!.range),"han" to it.groupValues[2]))
        }
        var title = rest
        var han: LocalDate? = null
        val fr = fold(rest).lowercase()
        fun cut(range: IntRange) { title = (title.substring(0, range.first) + " " + title.substring(range.last + 1)).replace(Regex("\\s+"), " ").trim(' ', ',', '-') }
        Regex("\\b(ngay mai|mai)\\b").find(fr)?.let { han = homNay.plusDays(1); cut(it.range) }
        if (han == null) Regex("\\bhom nay\\b").find(fr)?.let { han = homNay; cut(it.range) }
        // "trước thứ sáu", "thứ 6", "chủ nhật": ngày gần nhất sắp tới (hôm nay thì sang tuần sau).
        if (han == null) Regex("\\b(?:truoc |vao |han )?(thu (hai|ba|tu|nam|sau|bay|[2-7])|chu nhat|cn)\\b").find(fr)?.let { m ->
            val ten = m.groupValues[1]
            val dow = when {
                ten.startsWith("chu") || ten == "cn" -> 7
                else -> when (m.groupValues[2]) { "hai", "2" -> 1; "ba", "3" -> 2; "tu", "4" -> 3; "nam", "5" -> 4; "sau", "6" -> 5; else -> 6 }
            }
            var d = homNay.plusDays(1); while (d.dayOfWeek.value != dow) d = d.plusDays(1)
            han = d; cut(m.range)
        }
        if (han == null) Regex("\\b(?:han |ngay )?([0-3]?\\d)/([01]?\\d)(?:/(\\d{4}))?\\b").find(fr)?.let { m ->
            val d = m.groupValues[1].toInt(); val mo = m.groupValues[2].toInt(); val y = m.groupValues[3].ifEmpty { null }?.toInt() ?: homNay.year
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let { han = it; cut(m.range) }
        }
        // Có giờ ("tối nay 20h", "8h30 mai"): dùng bộ tách giờ chung để hạn có cả giờ, nhắc đúng lúc.
        if (Regex("\\b([01]?\\d|2[0-3]) ?(gio|h|:)").containsMatchIn(fr) || Regex("\\b(sang|trua|chieu|toi) nay\\b").containsMatchIn(fr)) {
            val nay = java.time.LocalDateTime.now().let { if (it.toLocalDate() == homNay) it else homNay.atStartOfDay() }
            val (tieu, h) = com.drtamphuc.aiteam.os.ngay.NoiNhanh.han(rest, nay)
            if (h.isNotEmpty()) return CongCu.Goi("them_viec", mapOf("tieu_de" to tieu, "han" to h))
        }
        val map = linkedMapOf("tieu_de" to title.ifBlank { rest })
        han?.let { map["han"] = it.toString() }
        return CongCu.Goi("them_viec", map)
    }
}
