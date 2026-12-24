package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import com.drtamphuc.aiteam.os.brain.ViecLoi
import com.drtamphuc.aiteam.os.brain.ViecNhe
import com.drtamphuc.aiteam.os.brain.CongCu
import com.drtamphuc.aiteam.os.hoc.HiuTmc
import com.drtamphuc.aiteam.os.hoc.HoiHoc
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import com.drtamphuc.aiteam.os.ui.VoiceRouter
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Câu người dùng hay nói phải tới đúng chỗ. Thứ tự xét giống sendCloud trong Assistant.kt: đổi ở đó thì đổi ở đây. */
class BoCauTroLyTest {
    private val luc = LocalDateTime.of(2026, 12, 22, 20, 0)

    private val nhip = NhipHoc(listOf(Buoi(3, 780, 950, "Ngoại cơ sở II", "Phòng 12.2B"), Buoi(2, 780, 1330, "Nội cơ sở II", truc = true)), emptyList())

    private fun tuyen(q: String): String {
        HiuTmc.lenh(q)?.let { return "hiu" }
        HoiHoc.vaoLop(q, nhip, luc)?.let { return "vao_lop" }
        HoiHoc.traLoi(q, nhip, luc, false)?.let { return "lich_hoc" }
        TroLyBrain.tomTatNgan(q)?.let { return "tom_tat" }
        if (ViecNhe.laHoiSoViec(q)) return "so_viec"
        if (ViecNhe.laXemThongBao(q)) return "thong_bao"
        if (ViecNhe.laHoiViecTruoc(q)) return "viec_truoc"
        if (ViecNhe.laHoiBaoCaoTuan(q)) return "tuan"
        if (ViecLoi.hoiTienDo(q)) return "tien_do"
        if (ViecLoi.laHuyViec(q)) return "huy"
        LuatNgoaiTuyen.phanTich(q, luc.toLocalDate())?.takeIf { it.ten in ViecNhe.CONG_CU_MAY && it.ten !in CongCu.CAN_XAC_NHAN }?.let { return it.ten }
        (VoiceRouter.parse(q) as? VoiceRouter.Target.Go)?.takeIf { it.screen != Screen.ASSISTANT }?.let { return "man:" + it.screen.route }
        return "ai"
    }

    private val BO = """
        lich_hoc|mai học gì;mai hoc gi;hôm nay học mấy giờ;tuần này học những môn nào;lịch học thứ sáu;hôm nay có lịch học không;mai có tiết không
        vao_lop|vào lớp;vao lop online;mở lớp đang học giúp tôi
        viec_truoc|hôm nay cần làm gì;hom nay toi can lam gi;việc nào làm trước;hôm nay có việc gì;nên làm gì trước
        so_viec|việc nào quá hạn;co viec nao qua han khong;việc sắp đến hạn;đã đóng học phí chưa;hoc phi ky 2 dong chua
        thong_bao|có thông báo gì mới không;xem thông báo;co tin nhan moi khong;xếp thông báo giúp anh
        tuan|tuần này anh làm được gì;báo cáo tuần
        tien_do|tới đâu rồi;làm tới đâu rồi;viec toi dau roi
        them_viec|thêm việc nộp báo cáo mai;nhắc tôi 20h uống thuốc;nhac toi 7h sang mai mang ho so;nhắc anh thứ sáu họp khoa;mai 7 giờ nhắc mình mang hồ sơ;nhắc mẹ uống thuốc lúc 8 giờ tối;chiều mai 3h nhắc tôi gọi khách
        ghi_chu|ghi chú mua sữa;ghi nho mat khau wifi phong hop o bang trang;ghi lại ý tưởng làm video;lưu ghi chú họp lớp
        tim_ghi_chu|tìm ghi chú mua sữa;tim lai ghi chu hop lop
        xong_viec|xong việc nộp báo cáo;đánh dấu xong việc mua sữa
        gio_ngay|mấy giờ rồi;hôm nay thứ mấy;hom nay ngay may
        tinh|15% của 200000;tinh 25*4;12+5 bằng bao nhiêu;27*15 = ?
        ai|soạn mail xin nghỉ học ngày mai;viết tin nhắn xin nghỉ gửi cô;dịch câu này sang tiếng Anh;so sánh Quy tỳ thang và Bổ trung ích khí thang;tóm tắt bài này giúp tôi;lập kế hoạch ôn thi 3 ngày;tý hư là gì;viết thông báo họp lớp;soạn thông báo nghỉ tết;thời tiết Đà Nẵng hôm nay;gộp hai file excel này lại giữ nguyên form;gợi ý món ăn tối nay;lên thực đơn ba ngày trong 500 nghìn;so hai gói mạng này cho ba mẹ;mai đi khám cần chuẩn bị gì;cuối tuần về quê giúp sắp xếp;tháng này tôi tiêu bao nhiêu;giải thích hợp đồng này;có thư nào quan trọng không;tóm tắt mail hôm nay;điểm tin mạng xã hội hôm nay;tạo file word kế hoạch tự học;làm slide về tạng phế;nhắc lại câu trên;nhắc lại ý chính;ghi chú này nghĩa là gì;xong chưa em ơi thì làm tiếp bài thơ;học phí trường nào rẻ nhất;hôm nay có gì vui;kể chuyện cười;tối nay ăn gì;cách học bài nhanh thuộc;tạo lịch học tiếng Anh 30 ngày
        man:notes|mở ghi chú;mo ghi chu
        man:khong-gian|mở không gian;mo khong gian
        man:tasks|mở việc hôm nay
        man:settings|mở cài đặt
        man:scan|quét chữ;mở quét chữ
        man:office|mở văn phòng
    """.trimIndent().lines().associate { it.substringBefore('|').trim() to it.substringAfter('|').split(';').map(String::trim) }

    @Test fun cauThatToiDungCho() {
        val sai = BO.flatMap { (dung, ds) -> ds.mapNotNull { q -> tuyen(q).takeIf { it != dung }?.let { "$q → $it (cần $dung)" } } }
        val tong = BO.values.sumOf { it.size }
        println("BO_CAU: ${tong - sai.size}/$tong\n" + sai.joinToString("\n"))
        assertTrue("${sai.size}/$tong sai:\n" + sai.joinToString("\n"), sai.isEmpty())
    }
}
