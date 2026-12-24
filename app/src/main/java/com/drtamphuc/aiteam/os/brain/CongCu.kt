package com.drtamphuc.aiteam.os.brain

import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Danh mục công cụ AI local được gọi (docs/paos/GOI-KY-NANG.md mục 3). Cố định, không có công cụ gây hậu quả
 * (xóa, gửi tin, đẩy mã, trả tiền). Thuần Kotlin để kiểm thử.
 */
object CongCu {
    /** tên → các tham số bắt buộc. */
    val BAT_BUOC: Map<String, List<String>> = linkedMapOf(
        "mo_man_hinh" to listOf("man"),
        "mo_ung_dung" to listOf("ten"),
        "ghi_chu" to listOf("noi_dung"),
        "them_viec" to listOf("tieu_de"),
        "tinh" to listOf("bieu_thuc"),
        "tim_tri_thuc" to listOf("cau_hoi"),
        "gio_ngay" to emptyList(),
        "xem_viec" to emptyList(),
        "xong_viec" to listOf("tu_khoa"),
        "tim_ghi_chu" to listOf("tu_khoa"),
        "xem_lich" to emptyList(),
        "tao_tai_lieu" to listOf("ten", "noi_dung"),
        "soan_nhap" to listOf("loai", "noi_dung"),
        "dat_bao_thuc" to listOf("gio", "phut"),
        "hen_gio" to listOf("phut"),
        "them_su_kien" to listOf("tieu_de", "bat_dau"),
        "doc_thong_bao" to emptyList(),
        "nhac_lap" to listOf("viec", "gio"),
        "dung_nhac" to listOf("viec"),
        "xem_nhac" to emptyList(),
    )
    private val TUY_CHON: Map<String, List<String>> = mapOf(
        "them_viec" to listOf("han"),
        "xem_viec" to listOf("loc"),
        "tao_tai_lieu" to listOf("loai"),
        "soan_nhap" to listOf("nguoi_nhan"),
        "dat_bao_thuc" to listOf("nhan"),
        "hen_gio" to listOf("nhan"),
        "them_su_kien" to listOf("ghi_chu"),
        "doc_thong_bao" to listOf("nguon"),
        "nhac_lap" to listOf("lap"),
    )
    /** 7 công cụ gốc dùng lúc huấn luyện PAOS Brain (giữ đúng từng chữ với prompt huấn luyện). */
    val LOI: Set<String> = setOf("mo_man_hinh", "mo_ung_dung", "ghi_chu", "them_viec", "tinh", "tim_tri_thuc", "gio_ngay")
    /** Công cụ PAOS A.I. được học: bộ gốc và ba lệnh nhắc nhở bằng lời. Giữ đúng từng chữ với lời dặn lúc dạy. */
    val LOI_AI: Set<String> = LOI + setOf("nhac_lap", "dung_nhac", "xem_nhac")
    /** Toàn bộ 13 công cụ trợ lý AI thực thụ (gồm cả xem/xong việc, tìm ghi chú, xem lịch, tạo Word/Excel, soạn nháp). */
    val TAT_CA: Set<String> = BAT_BUOC.keys
    /** Tác động ra ngoài ứng dụng phải được xác nhận ngay trong hội thoại. */
    val CAN_XAC_NHAN: Set<String> = setOf("dat_bao_thuc", "hen_gio", "them_su_kien", "soan_nhap")

    data class Goi(val ten: String, val thamSo: Map<String, String>)

    sealed interface Ket {
        data class Co(val goi: Goi, val truoc: String) : Ket
        data class Loi(val lyDo: String) : Ket
        data object Khong : Ket
    }

    const val TIEN_TO = "@@CC"

    /** Tìm dòng đầu tiên có "@@CC {…}" trong câu trả lời của mô hình. [truoc] là phần chữ đứng trước dòng đó. */
    fun tim(traLoi: String): Ket {
        val lines = traLoi.lines()
        val idx = lines.indexOfFirst { it.contains(TIEN_TO) }
        if (idx < 0) return Ket.Khong
        val line = lines[idx]
        val raw = line.substring(line.indexOf(TIEN_TO) + TIEN_TO.length)
        val a = raw.indexOf('{'); val b = raw.lastIndexOf('}')
        if (a < 0 || b <= a) return Ket.Loi("Dòng gọi công cụ chưa đủ dấu { }")
        val j = runCatching { JSONObject(raw.substring(a, b + 1)) }.getOrElse { return Ket.Loi("Dòng gọi công cụ không đúng định dạng") }
        // Bản nén đôi khi viết tên lệnh có dấu hoặc khoảng trắng ("tính", "mở màn hình"): vẫn là lệnh đó.
        val ten = j.optString("cong_cu").trim().let { t -> if (t in BAT_BUOC) t else CachLam.khongDau(t).replace(Regex("[\\s-]+"), "_").takeIf { it in BAT_BUOC } ?: t }
        if (ten.isEmpty()) return Ket.Loi("Thiếu tên công cụ")
        val ts = j.optJSONObject("tham_so")
        val map = linkedMapOf<String, String>()
        ts?.keys()?.forEach { k -> map[k] = ts.opt(k)?.toString().orEmpty().trim() }
        val truoc = lines.take(idx).joinToString("\n").trim()
        return Ket.Co(Goi(ten, map), truoc)
    }

    /** Kiểm tên và tham số. [choPhep] là tập công cụ được bật (lõi + gói kỹ năng). Trả lý do lỗi hoặc null nếu hợp lệ. */
    fun kiemTra(goi: Goi, choPhep: Set<String> = LOI): String? {
        val bb = BAT_BUOC[goi.ten] ?: return "Không có công cụ \"${goi.ten}\""
        if (goi.ten !in choPhep) return "Công cụ \"${goi.ten}\" đang tắt"
        val thieu = bb.filter { goi.thamSo[it].isNullOrBlank() }
        if (thieu.isNotEmpty()) return "Thiếu tham số: ${thieu.joinToString(", ")}"
        goi.thamSo.forEach { (k, v) -> if (v.length > 2000) return "Tham số $k quá dài" }
        val han = goi.thamSo["han"]
        if (goi.ten == "them_viec" && !han.isNullOrBlank() && !ngayGioHopLe(han)) return "Hạn phải dạng YYYY-MM-DD hoặc YYYY-MM-DD HH:mm"
        if (goi.ten == "dat_bao_thuc") {
            val gio = goi.thamSo["gio"]?.toIntOrNull(); val phut = goi.thamSo["phut"]?.toIntOrNull()
            if (gio == null || gio !in 0..23 || phut == null || phut !in 0..59) return "Giờ báo thức phải từ 0:00 đến 23:59"
        }
        if (goi.ten == "nhac_lap" && !Regex("([01]?\\d|2[0-3]):[0-5]\\d").matches(goi.thamSo["gio"].orEmpty())) return "Giờ nhắc phải từ 0:00 đến 23:59"
        if (goi.ten == "hen_gio") {
            val phut = goi.thamSo["phut"]?.toIntOrNull()
            if (phut == null || phut !in 1..1440) return "Hẹn giờ phải từ 1 đến 1440 phút"
        }
        if (goi.ten == "them_su_kien" && (goi.thamSo["bat_dau"]?.length != 16 || !ngayGioHopLe(goi.thamSo["bat_dau"].orEmpty()))) return "Thời gian sự kiện phải dạng YYYY-MM-DD HH:mm"
        return null
    }

    private fun ngayGioHopLe(value: String): Boolean = runCatching {
        if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(value)) LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE)
        else if (Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").matches(value)) LocalDateTime.parse(value.replace(' ', 'T'), DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        else return false
        true
    }.getOrDefault(false)

    /** Bỏ tham số lạ, chỉ giữ tham số đã biết. */
    fun lamSach(goi: Goi): Goi {
        val ok = (BAT_BUOC[goi.ten].orEmpty() + TUY_CHON[goi.ten].orEmpty()).toSet()
        return goi.copy(thamSo = goi.thamSo.filterKeys { it in ok })
    }

    /** Ba lệnh nhắc nhở đổi thành câu nói thường để dùng chung bộ xử lý nhắc nhở của app. */
    fun cauNhac(g: Goi): String? {
        val viec = g.thamSo["viec"].orEmpty().replace(Regex("\\s+"), " ").trim()
        return when (g.ten) {
            "nhac_lap" -> "${if (g.thamSo["lap"] == "ngay_thuong") "ngày thường" else "mỗi ngày"} lúc ${g.thamSo["gio"].orEmpty().padStart(5, '0')} nhắc tôi $viec"
            "dung_nhac" -> if (Regex("(?i)^(tất cả|hết|mọi).*").matches(viec)) "dừng tất cả lời nhắc" else "dừng nhắc $viec"
            "xem_nhac" -> "xem các lời nhắc"
            else -> null
        }
    }

    /** Mô tả ngắn cho lời nhắc hệ thống của mô hình nhỏ. */
    fun moTaLoiNhac(choPhep: Set<String>): String = buildString {
        append("Khi cần thao tác trong app, viết ĐÚNG MỘT dòng rồi dừng: @@CC {\"cong_cu\":\"<tên>\",\"tham_so\":{...}}. Công cụ:\n")
        if ("mo_man_hinh" in choPhep) append("- mo_man_hinh {man}: mở màn hình PAOS (ghi chú, việc, thông báo, kho y khoa, văn phòng, studio, cài đặt, tri thức...)\n")
        if ("mo_ung_dung" in choPhep) append("- mo_ung_dung {ten}: mở ứng dụng trên máy\n")
        if ("ghi_chu" in choPhep) append("- ghi_chu {noi_dung}: tạo ghi chú\n")
        if ("them_viec" in choPhep) append(
            if (choPhep == LOI || choPhep == LOI_AI) "- them_viec {tieu_de, han=YYYY-MM-DD tùy chọn}: thêm việc\n"
            else "- them_viec {tieu_de, han=YYYY-MM-DD hoặc YYYY-MM-DD HH:mm tùy chọn}: thêm việc\n",
        )
        if ("tinh" in choPhep) append("- tinh {bieu_thuc}: tính số học (không tự nhẩm)\n")
        if ("tim_tri_thuc" in choPhep) append("- tim_tri_thuc {cau_hoi}: tìm trong tri thức đã nạp\n")
        if ("gio_ngay" in choPhep) append("- gio_ngay {}: giờ và ngày hôm nay\n")
        if ("nhac_lap" in choPhep) append("- nhac_lap {viec, gio=HH:MM, lap=moi_ngay|ngay_thuong}: đặt lời nhắc lặp lại\n")
        if ("dung_nhac" in choPhep) append("- dung_nhac {viec}: dừng hoặc huỷ một lời nhắc đang có\n")
        if ("xem_nhac" in choPhep) append("- xem_nhac {}: xem các lời nhắc đang có\n")
        if ("xem_viec" in choPhep) append("- xem_viec {loc=hom_nay|tat_ca tùy chọn}: xem danh sách việc đang mở\n")
        if ("xong_viec" in choPhep) append("- xong_viec {tu_khoa}: đánh dấu hoàn thành một việc đang mở\n")
        if ("tim_ghi_chu" in choPhep) append("- tim_ghi_chu {tu_khoa}: tìm trong các ghi chú đã lưu\n")
        if ("xem_lich" in choPhep) append("- xem_lich {}: xem lịch trình hôm nay và ngày âm dương\n")
        if ("tao_tai_lieu" in choPhep) append("- tao_tai_lieu {ten, noi_dung, loai=docx|xlsx tùy chọn}: tạo tệp Word/Excel lưu vào Văn phòng\n")
        if ("soan_nhap" in choPhep) append("- soan_nhap {loai, noi_dung, nguoi_nhan tùy chọn}: soạn nháp tin nhắn/email/công văn chờ xác nhận mở ứng dụng (không tự gửi)\n")
        if ("dat_bao_thuc" in choPhep) append("- dat_bao_thuc {gio=0..23, phut=0..59, nhan tùy chọn}: yêu cầu xác nhận rồi mở ứng dụng Đồng hồ\n")
        if ("hen_gio" in choPhep) append("- hen_gio {phut=1..1440, nhan tùy chọn}: yêu cầu xác nhận rồi mở ứng dụng Đồng hồ\n")
        if ("them_su_kien" in choPhep) append("- them_su_kien {tieu_de, bat_dau=YYYY-MM-DD HH:mm, ghi_chu tùy chọn}: yêu cầu xác nhận rồi mở Lịch để lưu sự kiện\n")
        if ("doc_thong_bao" in choPhep) append("- doc_thong_bao {nguon tùy chọn}: xem tối đa 8 thông báo chưa đọc\n")
        append("Không gọi công cụ khi chỉ cần trả lời chữ.")
    }
}
