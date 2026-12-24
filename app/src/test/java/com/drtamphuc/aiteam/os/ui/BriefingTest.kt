package com.drtamphuc.aiteam.os.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingTest {
    @Test
    fun `toi da 3 dong theo thu tu duyet, viec, AI`() {
        val t = briefingTriage(2, "Nộp báo cáo ATTP", "21/12", 1, "Tóm tắt buổi học")
        assertEquals(3, t.size)
        assertEquals(DongTriage.Loai.DUYET, t[0].loai)
        assertEquals(DongTriage.Loai.VIEC, t[1].loai)
        assertEquals("PAOS đang làm 1 việc", t[2].chu)
    }

    @Test
    fun `khong co gi thi rong, chi co viec vua xong thi hien vua xong`() {
        assertTrue(briefingTriage(0, null, null, 0, null).isEmpty())
        val t = briefingTriage(0, " ", null, 0, "Báo cáo tuần")
        assertEquals(1, t.size)
        assertEquals("Vừa xong: Báo cáo tuần", t[0].chu)
    }

    private val z = java.time.ZoneId.of("Asia/Ho_Chi_Minh"); private val n = java.time.LocalDate.of(2026, 12, 24)
    private fun sk(bd: Int, kt: Int, t: String, noi: String = "", ca: Boolean = false) = com.drtamphuc.aiteam.os.device.LichMay.SuKien(
        n.atStartOfDay(z).plusMinutes(bd.toLong()).toInstant().toEpochMilli(), n.atStartOfDay(z).plusMinutes(kt.toLong()).toInstant().toEpochMilli(), t, ca, noi)
    private val hoc = sk(780, 950, "Lịch trực tuyến: Chẩn đoán hình ảnh (26221MD324502)", "Học trực tuyến (lịch vẫn ghi Phòng 16.2A (Cơ sở 1))")
    private fun noi(phut: Int, lich: List<com.drtamphuc.aiteam.os.device.LichMay.SuKien> = listOf(hoc), viec: List<Pair<String, String>> = emptyList(), xong: String? = null, duyet: Int = 0, troi: String? = null, ca: List<String> = emptyList()) =
        LoiNoi.diemTin("Chào buổi sáng, sếp", "sếp", n, phut, LoiNoi.buoiHomNay(emptyList(), lich, n, z), ca, duyet, viec, 0, xong, troi)

    /** 24/12: sếp chê điểm tin cứng nhắc, đọc cả tên lệnh không dấu. Đây là đúng dữ liệu máy sếp sáng hôm đó. */
    @Test
    fun `diem tin noi nhu nguoi va bo cau vo nghia`() {
        assertEquals("Chào buổi sáng, sếp. Hôm nay thứ Năm, 24 tháng 12, Đêm Giáng sinh. 1 giờ chiều nay sếp học Chẩn đoán hình ảnh, học trực tuyến. Ngoài trời 26 độ, có mây.",
            noi(444, xong = "viet 3 cau ve loi ich cua gung", troi = "26°C, có mây", ca = listOf("Đêm Giáng sinh", "Christmas Eve")))
    }

    @Test
    fun `sap vao lop, dang hoc, hoc xong, trong lich`() {
        assertTrue(noi(740).contains("Còn 40 phút nữa sếp học Chẩn đoán hình ảnh, học trực tuyến."))
        assertTrue(noi(800).contains("Sếp đang học Chẩn đoán hình ảnh, đến 3 giờ 50 chiều thì xong."))
        assertTrue(noi(1000).contains("Lịch hôm nay xong cả rồi. Chưa có gì gấp cả."))
        assertTrue(noi(444, emptyList()).contains("Hôm nay sếp không có lịch hẹn nào."))
    }

    @Test
    fun `chi nhac viec can xu ly, khong nhac viec xa`() {
        assertTrue(noi(444, viec = listOf("Nộp báo cáo ATTP" to "2026-12-22")).contains("Việc nộp báo cáo an toàn thực phẩm đã trễ 2 ngày, sếp làm nốt hoặc bảo em dời hạn."))
        assertTrue(noi(444, viec = listOf("Gọi chị Lan" to "2026-12-24", "thu may in" to "2026-12-25")).contains("Hôm nay sếp cần xong việc gọi chị Lan. Còn 1 việc nữa cũng tới hạn"))
        val xa = noi(444, viec = listOf("Thi Dược lý" to "2027-01-05", "uong thuoc" to "2026-12-25"))
        assertFalse(xa.contains("Dược lý")); assertFalse(xa.contains("uong")); assertTrue(xa.contains("Có 1 việc tới hạn"))
        assertTrue(noi(444, duyet = 2).contains("Có 2 việc đang chờ sếp duyệt."))
        assertTrue(noi(444, xong = "Soạn kế hoạch ôn thi").contains("Việc sếp giao, soạn kế hoạch ôn thi, em làm xong rồi."))
    }

    @Test
    fun `chu viet doi thanh loi noi, so lieu giu nguyen`() {
        assertEquals("Hôm nay học Chẩn đoán hình ảnh, từ 1 giờ đến 3 giờ 50 chiều.", LoiNoi.doc("Hôm nay học Chẩn đoán hình ảnh, 13:00-15:50."))
        assertEquals("từ 7 giờ rưỡi sáng đến 1 giờ chiều", LoiNoi.doc("từ 07:30 đến 13:00"))
        assertEquals("lúc 9 giờ sáng, hạn ngày 25 tháng 12", LoiNoi.doc("lúc 09:00, hạn 25/12"))
        assertEquals("ngày 5 tháng 1 năm 2027", LoiNoi.doc("05/01/2027"))
        assertEquals("26 đến 32 độ, mưa 40 phần trăm", LoiNoi.doc("26–32°C, mưa 40%"))
        // Phân số, huyết áp, tỉ lệ không được biến thành ngày giờ.
        for (x in listOf("đạt 5/10 điểm", "uống 1/2 viên", "huyết áp 120/80", "tỉ lệ 1:10")) assertEquals(x, LoiNoi.doc(x))
        assertEquals("Việc một.\nViệc hai.", LoiNoi.ngatDong("Việc một\nViệc hai."))
    }
}
