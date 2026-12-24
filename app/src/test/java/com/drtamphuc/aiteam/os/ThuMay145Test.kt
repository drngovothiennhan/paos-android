package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.brain.BanDoTinhNang
import com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lỗi tìm thấy khi thử bản 145 trên điện thoại thật (20/12). */
class ThuMay145Test {
    @Test fun cauTinhCoDuoiHoiKhongMoManThietBi() {
        for (c in listOf("27*15 bằng bao nhiêu", "27*15 bang bao nhieu", "12+5 = ?", "3x4 là mấy")) {
            val g = LuatNgoaiTuyen.phanTich(c)
            assertEquals(c, "tinh", g?.ten)
            assertNull(c, BanDoTinhNang.traLoi(c))
        }
        assertEquals("27*15", LuatNgoaiTuyen.phanTich("27*15 bằng bao nhiêu")?.thamSo?.get("bieu_thuc"))
        // Câu hỏi tính năng thật vẫn đi bản đồ.
        assertTrue(BanDoTinhNang.traLoi("chế độ tối ở đâu") != null)
    }

    @Test fun tomTatKhongKemVanBanKhongGoiMoHinh() {
        assertTrue(TroLyBrain.tomTatThieuVanBan("Tóm tắt buổi học sáng nay"))
        assertFalse(TroLyBrain.tomTatThieuVanBan("Tóm tắt: Họp giao ban lúc 7h30 thứ ba."))
        val rieng = TroLyBrain.loiTomTatThieu(true, "Tóm tắt buổi học sáng nay")
        assertTrue(rieng, rieng.contains("mất mạng"))
        assertFalse(rieng.contains("2024"))
        assertTrue(TroLyBrain.loiTomTatThieu(false, "tóm tắt giúp anh").contains("dấu hai chấm"))
    }

    @Test fun soanTinNhanLaSoanNhapKhongPhaiGui() {
        assertTrue(TroLyBrain.laSoanNhap("Soạn tin nhắn mời họp giao ban thứ ba 7h30"))
        assertTrue(TroLyBrain.laSoanNhap("viết giúp thư cảm ơn thầy"))
        assertFalse(TroLyBrain.laSoanNhap("gửi tin nhắn cho Lan"))
        assertFalse(TroLyBrain.laSoanNhap("Tóm tắt: soạn tin nhắn"))
        val m = TroLyBrain.nhapMau("Soạn tin nhắn mời họp giao ban thứ ba 7h30")
        assertTrue(m, m.contains("kính mời anh/chị họp giao ban thứ ba 7h30"))
        assertFalse(m.contains("Em không tự"))
    }

    @Test fun triThucKhongTraDoanChiKhopTuChung() {
        val ds = (1..80).map { Passage("K$it", "Bài $it: tác dụng của thuốc nhóm $it lên cơ thể, tác dụng phụ thường gặp.") } +
            Passage("VLYSH", "Tác dụng sinh học bức xạ, y học hạt nhân và an toàn phóng xạ: gốc tự do, tác dụng ngẫu nhiên.") +
            Passage("DL", "Hoàng kỳ: bổ khí thăng dương, cố biểu chỉ hãn, lợi niệu tiêu thũng.")
        val p = SkillPack("1", "", emptyList(), ds)
        val r = p.context("Hoang ky co tac dung gi", 1500)
        assertTrue(r, r.startsWith("[DL]"))
        val khongCo = SkillPack("1", "", emptyList(), ds.dropLast(1)).context("Hoang ky co tac dung gi", 1500)
        assertFalse(khongCo, khongCo.contains("bức xạ"))
    }

    @Test fun lenhViecGhiChuLichChayLuatKhongMoMan() {
        val nay = java.time.LocalDate.of(2026, 12, 20) // Chủ nhật
        LuatNgoaiTuyen.phanTich("tim ghi chu mua thuoc", nay).let { assertEquals("tim_ghi_chu", it?.ten); assertEquals("mua thuoc", it?.thamSo?.get("tu_khoa")) }
        assertNull(BanDoTinhNang.traLoi("tim ghi chu mua thuoc"))
        assertEquals("xong_viec", LuatNgoaiTuyen.phanTich("xong viec nop bao cao", nay)?.ten)
        assertEquals("nop bao cao", LuatNgoaiTuyen.phanTich("danh dau xong viec nop bao cao", nay)?.thamSo?.get("tu_khoa"))
        assertEquals("hom_nay", LuatNgoaiTuyen.phanTich("xem viec hom nay", nay)?.thamSo?.get("loc"))
        assertEquals("xem_lich", LuatNgoaiTuyen.phanTich("hôm nay có lịch gì", nay)?.ten)
        assertNull(BanDoTinhNang.traLoi("xem viec hom nay"))
        val v = LuatNgoaiTuyen.phanTich("thêm việc nộp báo cáo ATTP trước thứ sáu", nay)
        assertEquals("2026-12-25", v?.thamSo?.get("han"))
        assertEquals("nộp báo cáo ATTP", v?.thamSo?.get("tieu_de"))
        assertEquals("2026-12-27", LuatNgoaiTuyen.phanTich("them viec hop khoa chu nhat", nay)?.thamSo?.get("han"))
        // Câu hỏi cách dùng vẫn là bản đồ tính năng.
        assertTrue(BanDoTinhNang.traLoi("tìm ghi chú ở đâu") != null)
    }

    @Test fun tomTatBuoiHocLaViecKhongMoManCuocHop() {
        assertNull(BanDoTinhNang.traLoi("tom tat buoi hoc sang nay"))
    }

    @Test fun nguCanhKhopKhuonHuanLuyen() {
        assertTrue(TroLyBrain.canNguCanhCaNhan("sáng nay anh cần ưu tiên việc gì"))
        assertFalse(TroLyBrain.canNguCanhCaNhan("hoàng kỳ có tác dụng gì"))
        val t = TroLyBrain.ghepNguCanh(triThuc = "[DL] Hoàng kỳ bổ khí.")
        assertEquals("Tài liệu [DL]: Hoàng kỳ bổ khí.", t)
    }
}
