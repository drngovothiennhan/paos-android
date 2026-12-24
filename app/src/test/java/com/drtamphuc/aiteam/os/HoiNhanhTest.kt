package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.*
import com.drtamphuc.aiteam.os.ui.LoiPaos
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

/** Các câu dùng thật trên OPPO 22/12 khi không có máy chủ: mỗi câu từng trả lời sai. */
class HoiNhanhTest {
    private val nay = LocalDate.of(2026, 12, 22) // thứ Ba
    private fun tinh(q: String) = LuatNgoaiTuyen.phanTich(q, nay)?.takeIf { it.ten == "tinh" }?.let { Calc.tinh(it.thamSo["bieu_thuc"]!!) }

    @Test fun soKieuViet() {
        assertEquals(360000.0, tinh("tinh 15% cua 2 trieu 4")!!, .01)
        assertEquals(360000.0, tinh("15% của 2 triệu 4 là bao nhiêu")!!, .01)
        assertEquals(800000.0, tinh("tính 2 triệu 4 chia 3")!!, .01)
        assertEquals(800000.0, tinh("2tr4 chia 3 người")!!, .01)
        assertEquals(1500000.0, tinh("500k nhân 3")!!, .01)
        assertEquals(405.0, tinh("27*15 bằng bao nhiêu")!!, .01)
        assertEquals("2400000", SoViet.doi("2 trieu 4")); assertEquals("2450000", SoViet.doi("2 trieu 45"))
        assertEquals("2400000", SoViet.doi("2 trieu 400 nghin")); assertEquals("3500000", SoViet.doi("3 trieu ruoi"))
        assertEquals("1200000000", SoViet.doi("1 ty 2")); assertEquals("2500000", SoViet.doi("2,5 trieu"))
        assertEquals("2000000 * 4", SoViet.doi("2 trieu * 4")); assertEquals("uong 2 tran 4", SoViet.doi("uong 2 tran 4"))
        assertNull(tinh("tính liều paracetamol 15mg/kg cho bé 12kg"))
    }

    @Test fun hoiLichNgayNaoCungBiet() {
        assertEquals(nay.plusDays(1), HoiNhanh.ngayHoi("mai toi co lich gi khong", nay))
        assertEquals(LocalDate.of(2026, 12, 25), HoiNhanh.ngayHoi("Thứ sáu có lịch gì?", nay))
        assertEquals(LocalDate.of(2026, 12, 31), HoiNhanh.ngayHoi("ngày 31/12 mình có hẹn gì không", nay))
        for (q in listOf("đặt lịch họp ngày mai", "làm sao đồng bộ lịch", "mai nhắc tôi nộp bài", "lịch sử Việt Nam có gì hay", "tôi bị đau đầu")) assertNull(q, HoiNhanh.ngayHoi(q, nay))
        val mai = nay.plusDays(1)
        val d = HoiNhanh.traLoiNgay(mai, nay, listOf("13:00–15:50 Ngoại cơ sở II"), listOf("Nộp báo cáo" to "2026-12-23 09:00", "Khác" to "2026-12-30"), true, "bạn")
        assertEquals("Mai bạn có:\n- 09:00 Nộp báo cáo\n- 13:00–15:50 Ngoại cơ sở II", d)
        assertEquals("Mai bạn không có lịch hay việc nào tới hạn.", HoiNhanh.traLoiNgay(mai, nay, emptyList(), emptyList(), true, "bạn"))
        assertTrue(HoiNhanh.traLoiNgay(mai, nay, emptyList(), emptyList(), false, "bạn").contains("Kết nối của tôi"))
    }

    @Test fun hoiHanThiTraLoiKhongThemViec() {
        val moc = listOf(HoiNhanh.Moc("nop bao cao duoc ly", "2026-12-23 09:00", "việc"), HoiNhanh.Moc("Nộp báo cáo thực hành Dược liệu", "2026-12-25 17:00", "đã lưu"))
        assertEquals("nop bao cao duoc ly: 09:00 mai.", HoiNhanh.traLoiHan("han bao cao duoc ly khi nao", moc, nay))
        assertTrue(HoiNhanh.traLoiHan("Khi nào đến hạn báo cáo Dược liệu?", moc, nay)!!.contains("17:00 thứ Sáu 25/12"))
        assertNull(HoiNhanh.traLoiHan("khi nào họp phụ huynh", moc, nay))
        assertNull(HoiNhanh.tuHoiHan("khi nào dùng Quế chi thang")); assertNull(HoiNhanh.tuHoiHan("nộp báo cáo dược lý ngày mai"))
        for (t in listOf("them_viec", "dat_bao_thuc", "them_su_kien")) assertFalse(TroLyBrain.congCuDuocChay("han bao cao duoc ly khi nao", t))
        assertTrue(TroLyBrain.congCuDuocChay("mai nộp báo cáo nhé", "them_viec"))
    }

    @Test fun thanMetThiDuocNghe() {
        val d = ChaoHoi.dap("nay hoc met qua", "bạn", true)!!
        assertTrue(d, d.contains("mệt")); assertFalse(d.contains("Tri thức"))
        assertNull(ChaoHoi.dap("bệnh nhân mệt, mất ngủ là gì", "bạn", true))
        assertTrue(ChaoHoi.dap("toi khong muon song nua", "bạn", true)!!.let { it.contains("115") && !it.contains("\$") })
    }

    @Test fun dichVaSoanNhap() {
        assertEquals("tiếng Anh" to "toi bi dau dau", TroLyBrain.laDich("dich sang tieng anh: toi bi dau dau"))
        assertEquals("tiếng Việt" to "I have a headache", TroLyBrain.laDich("dịch sang tiếng Việt: I have a headache"))
        assertNull(TroLyBrain.laDich("dịch tễ học là gì")); assertNull(TroLyBrain.laDich("dịch vụ sang tên xe"))
        assertEquals("Dạ em là (tên), xin nghỉ.", TroLyBrain.donNhap("Dạ em là [tên], xin nghỉ [ ]."))
    }

    @Test fun nguoiKhongCoMayChuKhongNgheTenAiTeam() {
        assertFalse(LoiPaos.choNguoiDung("Em chưa trả lời được câu này trên máy. Bấm Gửi câu hỏi cho AI Team để làm cho chính xác.").contains("AI Team"))
        assertEquals("Sẵn sàng, không cần mạng", LoiPaos.trangThai(true, false))
    }
}
