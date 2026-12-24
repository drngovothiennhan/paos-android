package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.LocTrung
import com.drtamphuc.aiteam.os.brain.BamTriThuc
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Câu kiến thức nhường cho AI giỏi hơn; PAOS Brain không tự mở app khi người dùng đang hỏi; lọc đoạn lặp. */
class TroLyDinhTuyenTest {
    @Test fun cauThuTrenXiaomiKhongDuocGhiChu() {
        val q = "Tom tat 1cau: Lop hop luc 8h thu hai. Can mang sach."
        assertEquals("Lop hop luc 8h thu hai, can mang sach.", TroLyBrain.tomTatNgan(q))
        assertEquals("Lớp họp lúc 8h thứ hai, không mang sách.", TroLyBrain.tomTatNgan(
            "Tóm tắt 1 câu: Lớp họp lúc 8h thứ hai. Không mang sách."))
        for (cmd in listOf(q, "Hãy tóm tắt bài học", "Tóm tắt: ghi chú thử", "Tóm lược đoạn văn sau")) {
            for (tool in listOf("ghi_chu", "them_viec", "mo_ung_dung", "them_su_kien", "xem_lich"))
                assertFalse(cmd, TroLyBrain.congCuDuocChay(cmd, tool))
        }
        assertTrue(TroLyBrain.congCuDuocChay("Ghi chú: mua sách", "ghi_chu"))
        assertFalse(TroLyBrain.congCuDuocChay("Dịch đoạn này giúp tôi", "ghi_chu"))
        assertEquals(null, TroLyBrain.tomTatNgan("Tóm tắt buổi học: 09:00"))
    }

    @Test fun nhan_ra_cau_hoi_kien_thuc() {
        for (q in listOf("nhân sâm là gì", "cúc hoa có công dụng gì?", "tại sao trời mưa")) assertTrue(q, TroLyBrain.hoiKienThuc(q))
        for (q in listOf("mở Zalo", "giúp tôi mở Zalo được không?", "thêm việc nộp báo cáo mai", "chế độ tối ở đâu", "bạn là ai", "chào bạn"))
            assertFalse(q, TroLyBrain.hoiKienThuc(q))
    }

    @Test fun dang_hoi_kien_thuc_thi_khong_cho_mo_ung_dung() {
        assertFalse(TroLyBrain.congCuDuocChay("nhân sâm là gì", "mo_ung_dung"))
        assertFalse(TroLyBrain.congCuDuocChay("nhân sâm là gì", "them_viec"))
        assertTrue(TroLyBrain.congCuDuocChay("nhân sâm là gì", "tim_tri_thuc"))
        assertTrue(TroLyBrain.congCuDuocChay("mở Zalo", "mo_ung_dung"))
    }

    @Test fun bo_doan_va_cau_lap_lien_tiep() {
        val doan = "Cây thuốc họ Cúc — Cúc hoa: cây cao 0,5-1,4m phủ lông mềm trắng, lá mọc cách, chia thùy, mép răng cưa."
        assertEquals("$doan\n\nHết.", LocTrung.chu("$doan\n\n$doan\n\nHết."))
        assertEquals("Uống ấm sau ăn.", LocTrung.chu("Uống ấm sau ăn. Uống ấm sau ăn. Uống ấm sau ăn."))
        assertEquals("- Thanh nhiệt\n- Giải độc", LocTrung.chu("- Thanh nhiệt\n- Thanh nhiệt\n- Giải độc"))
    }

    @Test fun hai_vi_cung_kieng_ky_thi_van_giu_du() {
        val s = "Cúc hoa\nKiêng kỵ: Tỳ Vị hư hàn.\n\nBạc hà\nKiêng kỵ: Tỳ Vị hư hàn."
        assertEquals(s, LocTrung.chu(s))
    }

    @Test fun trich_cau_khong_lap() {
        val cau = "Nhân sâm đại bổ nguyên khí, sinh tân và an thần."
        val ra = BamTriThuc.trichCau("nhân sâm đại bổ gì", "[A] $cau\n\n[B] $cau")
        assertEquals(ra, 1, ra.split("đại bổ nguyên khí").size - 1)
    }
}
