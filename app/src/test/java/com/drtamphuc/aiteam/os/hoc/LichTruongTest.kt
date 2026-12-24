package com.drtamphuc.aiteam.os.hoc

import com.drtamphuc.aiteam.os.hoc.LichTruong.Muc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Bố cục chữ chép nguyên từ One Uni 1.6.3 trên máy thật 22/12/2026 (tên giảng viên đã thay). */
class LichTruongTest {
    private val nay = LocalDate.of(2026, 12, 22)
    private val luc = LocalDateTime.of(2026, 12, 22, 9, 0)
    private val nav = listOf("Trang chủ\nTab 1 trong tổng số 4", "Lịch học\nTab 2 trong tổng số 4", "Lịch học/ lịch thi")
    private val noi = "Lịch trực tuyến\nSắp diễn ra\nNội cơ sở II\n13:00 – 16:40\nTiết 6 - 9\nPhòng 12.2B (Cơ Sở 1)\nGiảng viên\nNGUYỄN VĂN A\nMã lớp HP\n26221MD324502"
    private val thi = "Lịch thi\nSắp diễn ra\nTrung văn chuyên ngành\nTiết 8 - 9\nPhòng 18.7 (Cơ Sở 1)\nMã lớp HP\n26121YC200102\nGiờ thi\n15g05\nThời gian thi\n70\nHình thức thi\nTrắc nghiệm\nTh 5, 24/12\n1 ca học"
    private val muc = Muc(nay, 780, 1000, "Nội cơ sở II", "Phòng 12.2B (Cơ Sở 1)", ma = "26221MD324502", truc = true)

    @Test fun ngayTuanThang() {
        assertEquals(listOf(muc), LichTruong.doc(nav + listOf("Th 3, 22/12/2026", "Ngày", noi, "Vào học"), nay))
        val tuan = LichTruong.doc(nav + listOf("Tuần 51\n21/12 - 27/12/2026", "Th 2\n21", "$noi\nTh 3, 22/12\n1 ca học", thi), nay)
        assertEquals(listOf(muc, Muc(LocalDate.of(2026, 12, 24), 905, 975, "Trung văn chuyên ngành", "Phòng 18.7 (Cơ Sở 1)", true, "26121YC200102")), tuan)
    }
    @Test fun sangNamMoi() {
        val k = "Lịch học\nSắp diễn ra\nNgoại cơ sở II\n07:30 – 11:10\nTiết 1 - 4\nPhòng BV.LVT.Y17 (Bệnh viện)\nMã lớp HP\n26221MD324702\nNhóm\n3\nTh 2, 04/01\n1 ca học"
        assertEquals(LocalDate.of(2027, 1, 4), LichTruong.doc(listOf("tháng 1, 2027", k), nay).single().ngay)
        assertEquals("tuần vắt năm", LocalDate.of(2027, 1, 4), LichTruong.doc(listOf(k), nay).single().ngay)
    }
    @Test fun anhQuetNgayNamTren() {
        val anh = "Lịch học/ lịch thi\nTh 2, 21/12\n" + noi + "\nTh 5, 24/12\nLịch học\nSắp diễn ra\nDược lý\n07:30 - 11:10\nTiết 1 - 4\nPhòng 5.1\nTrang chủ\nLịch học\nĐiểm danh"
        assertEquals(listOf(21 to "Nội cơ sở II", 24 to "Dược lý"), LichTruong.doc(listOf(anh), nay).map { it.ngay.dayOfMonth to it.mon })
    }
    /** Đúng thứ tự lộn xộn ML Kit trả về từ ảnh tuần vắt năm chụp trên máy tính bảng 22/12/2026. */
    @Test fun anhThatLanCotVanDuPhong() {
        fun d(s: String, x: Int, y: Int) = LichTruong.Dong(s, x, y - 14, y + 14)
        val o = listOf(d("Tuần 0", 12, 84), d("28/12 - 03/01/2027", 12, 118), d("Th 2, 28/12", 18, 188), d("• Lịch học O sắp diễn ra", 25, 226), d("Ngoại cơ sở II", 25, 252), d("O 07:30-12:00", 30, 281),
            d("Th 3, 29/12", 18, 384), d("Lịch học 9 sặp diên ra", 25, 424), d("Ngoại cơ sở lIl", 25, 450), d("O 07:30-12:00", 30, 477), d("Trang chủ", 90, 550),
            d("B Tiết 1-5 O Phòng BV.LVT.Y17 (Bệnh viện)", 142, 282), d("Tiết 1 -5", 142, 478), d("♡ Phòng BV.LVT.Y17 (Bệnh viện)", 230, 476), d("Lich học", 330, 551))
        val k = LichTruong.nan(LichTruong.doc(listOf(LichTruong.xepDong(o)), nay))
        assertEquals(listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 29)), k.map { it.ngay })
        assertEquals(setOf("Ngoại cơ sở II" to "Phòng BV.LVT.Y17 (Bệnh viện)"), k.map { it.mon to it.noi }.toSet())
    }
    @Test fun khongNanKhiMoHo() {
        val x = muc.copy(mon = "Nội cơ sở lI")
        assertEquals("Nội cơ sở lI", LichTruong.nan(listOf(x)).single().mon)
        assertEquals("Nội cơ sở lI", LichTruong.nan(listOf(x), listOf(muc, muc.copy(mon = "Nội cơ sở I"))).single().mon)
    }
    @Test fun thieuNgayGioThiBo() {
        assertTrue(LichTruong.doc(listOf(noi), nay).isEmpty())
        assertTrue(LichTruong.doc(listOf("Th 3, 22/12/2026", "Lịch học\nNội cơ sở II\nTiết 1 - 4"), nay).isEmpty())
        assertTrue(LichTruong.doc(listOf("Chức năng\nLịch học sắp tới\nTin tức", "Lịch hôm nay:\nTiết 6 - 9\nPhòng 12.2B\nNội cơ sở II"), nay).isEmpty())
    }
    @Test fun doiPhongDoiGioNghiVaGo() {
        val doi = LichTruong.gop(listOf(muc), listOf(muc.copy(noi = "Phòng 9")), nay)
        assertEquals(1, doi.ds.size); assertEquals(listOf("Nội cơ sở II 22/12: đổi phòng thành Phòng 9"), doi.doi)
        assertTrue(LichTruong.gop(listOf(muc), listOf(muc.copy(nghi = true)), nay).doi.single().endsWith("nghỉ"))
        val dl = muc.copy(mon = "Dược lý", ngay = nay.plusDays(2))
        assertEquals("đọc lẻ không gỡ", 2, LichTruong.gop(listOf(muc, dl), listOf(muc), nay).ds.size)
        assertEquals(listOf(muc), LichTruong.gop(listOf(muc, dl), listOf(muc), nay, nay..nay.plusDays(9)).ds)
        assertTrue("đọc lại y hệt thì im", LichTruong.gop(listOf(muc), listOf(muc), nay).doi.isEmpty())
        val hai = listOf(muc, muc.copy(bd = 1020, kt = 1100))
        assertEquals("hai ca cùng môn một ngày không nuốt nhau", 2, LichTruong.gop(hai, listOf(muc), nay).ds.size)
    }
    private val h = NhipHoc(listOf(Buoi(2, 780, 990, "Nội (dán tay)"), Buoi(3, 450, 690, "Dược lý")), listOf(muc, Muc(nay.plusDays(2), 905, 975, "Trung văn", "Phòng 18.7", true)))
    @Test fun lichTruongThangLichDan() {
        assertEquals(listOf("Nội cơ sở II"), h.ngay(nay).map { it.mon })
        assertEquals("ca báo nghỉ thì không nhắc lịch dán trùng giờ", emptyList<Buoi>(), NhipHoc(listOf(Buoi(2, 780, 990, "Nội")), listOf(muc.copy(nghi = true))).ngay(nay))
    }
    @Test fun mocNhac() {
        assertEquals(LocalDateTime.of(2026, 12, 22, 12, 30), h.mocKe(luc)!!.luc)
        val thi = h.mocKe(LocalDateTime.of(2026, 12, 23, 12, 0))!!
        assertEquals("tối trước ngày thi", LocalDateTime.of(2026, 12, 23, 19, 0), thi.luc)
        assertEquals("Ngày mai: Thi Trung văn", NhacHoc.cau("Thi Trung văn", "", thi.den, thi.luc)!!.first)
        assertEquals("trước 60 phút", LocalDateTime.of(2026, 12, 24, 14, 5), h.mocKe(LocalDateTime.of(2026, 12, 23, 20, 0))!!.luc)
    }
    @Test fun hoiLichTuNhien() {
        fun hoi(s: String, n: Boolean = false) = HoiHoc.traLoi(s, h, luc, n)
        for (s in listOf("hôm nay học gì", "Chiều nay em học môn gì?", "Lịch học hôm nay", "hôm nay có lịch học không")) assertTrue(s, hoi(s).orEmpty().contains("Nội cơ sở II"))
        for (s in listOf("mai học gì", "Ngày mai có học không", "thứ 4 học gì", "xem lịch học ngày mai")) assertTrue(s, hoi(s).orEmpty().contains("Dược lý"))
        for (s in listOf("bao giờ thi", "khi nào thi Trung văn", "lịch thi", "còn mấy ngày thi")) assertTrue(s, hoi(s).orEmpty().contains("Trung văn"))
        assertTrue(hoi("môn tiếp theo là gì")!!.contains("Nội cơ sở II"))
        assertNull(hoi("còn mai?")); assertTrue(hoi("còn mai?", true)!!.contains("Dược lý"))
        assertTrue(hoi("chủ nhật học gì")!!.contains("không có buổi học"))
        for (s in listOf("hôm nay học gì về tỳ hư", "học thuyết ngũ hành là gì", "tóm tắt buổi học hôm nay", "soạn đề thi Nội khoa", "lịch sử y học cổ truyền", "hôm nay có mail gì", "thi hào Nguyễn Du là ai")) assertNull(s, hoi(s, true))
    }
    @Test fun lenhHiuTmc() {
        fun u(s: String) = HiuTmc.lenh(s)?.url
        assertEquals("https://hiutmc.com/", u("mở hiutmc")); assertEquals("https://hiutmc.com/", u("vào trang HIU TMC giúp em"))
        assertEquals("https://hiutmc.com/apps/atlas/", u("mở Atlas 3D")); assertEquals("https://hiutmc.com/apps/study/", u("vào study os trên hiutmc"))
        assertEquals("https://hiutmc.com/search/?q=huy%E1%BB%87t%20h%E1%BB%A3p%20c%E1%BB%91c", u("tra huyệt hợp cốc trên hiutmc"))
        for (s in listOf("thiệt chẩn là gì", "mở zalo", "tra cứu kho cam thảo", "trung y văn có gì", "học châm cứu")) assertNull(s, HiuTmc.lenh(s))
    }
    @Test fun tinCong() {
        assertTrue(HiuTmc.tach("events", """{"events":[]}""").isEmpty())
        val t = HiuTmc.tach("events", """{"events":[{"title":"Hội thảo","url":"/community/"},{"title":""},{"title":"Lạ","url":"javascript:x"}]}""")
        assertEquals(listOf("https://hiutmc.com/community/", "https://hiutmc.com"), t.map { it.url })
    }
}
