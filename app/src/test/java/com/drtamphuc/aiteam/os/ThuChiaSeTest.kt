package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.ThuChiaSe
import org.junit.Assert.*
import org.junit.Test

class ThuChiaSeTest {
    private fun han(s: String) = ThuChiaSe.doc("Nộp báo cáo $s")!!.han
    @Test fun duNgay() = assertEquals("25/12/2026", han("trước ngày 25/12/2026."))
    @Test fun duGio() = assertEquals("25/12/2026 16:30", han("hạn 16:30 ngày 25/12/2026"))
    @Test fun gioChan() = assertEquals("05/02/2027 08:00", han("trước 8h ngày 5/2/2027"))
    @Test fun thieuNam() = assertTrue(ThuChiaSe.doc("Nộp báo cáo trước 25/12")!!.canXem)
    @Test fun doiHan() = assertEquals("", han("dời từ 20/12/2026 đến 25/12/2026"))
    @Test fun nhieuHan() = assertEquals("", han("hạn 20/12/2026 hoặc 25/12/2026"))
    @Test fun ngayKhongTonTai() = assertEquals("", han("trước 31/02/2027"))
    @Test fun ngayTrenDauThu() = assertEquals("", ThuChiaSe.doc("Date: 25/12/2026\nNộp báo cáo trước thứ ba")!!.han)
    @Test fun gioChieu() = assertEquals("", han("trước 3 giờ chiều 25/12/2026"))
    @Test fun khongMacDinhHomNay() = assertEquals("", han("khi thuận tiện"))
    @Test fun boTrichDan() = assertEquals("26/12/2026", han("trước 26/12/2026\n> Nộp báo cáo trước 21/12/2026"))
    @Test fun traLoi() = assertNull(ThuChiaSe.doc("Cảm ơn!\nOn Monday, A wrote:\nNộp báo cáo trước 22/12/2026"))
    @Test fun chuyenTiep() = assertNull(ThuChiaSe.doc("FYI\n----- Forwarded message -----\nNộp báo cáo trước 25/12/2026"))
    @Test fun quangCao() = assertNull(ThuChiaSe.doc("Ưu đãi, đăng ký trước ngày 15/12/2026"))
    @Test fun maBaoMat() = assertNull(ThuChiaSe.doc("Xác nhận thanh toán bằng mã OTP 123456"))
    @Test fun cungNoiDung() {
        val t = com.drtamphuc.aiteam.os.ngay.GoiYViec.Tin("1", "Gmail", "Phòng đào tạo", "Nộp báo cáo hạn 15/01/2027", 1)
        val ds = com.drtamphuc.aiteam.os.ngay.GoiYViec.goiY(listOf(t, t.copy(key = "2")))
        assertEquals("2027-01-15", ds.single().han)
        assertNotNull(ds.single().xemThu)
    }
    @Test fun gmailKhongDoanNam() {
        val t = com.drtamphuc.aiteam.os.ngay.GoiYViec.Tin("1", "Gmail", "Khoa", "Nộp báo cáo trước 10/01", 1)
        val item = com.drtamphuc.aiteam.os.ngay.GoiYViec.goiY(listOf(t)).single()
        assertEquals("", item.han)
        assertNotNull(item.xemThu)
    }
    @Test fun gioSauLaNgay() = assertEquals("15/02/2027 08:00", han("trước 8h 15/02/2027"))
    @Test fun khongDungNgayLapThu() = assertEquals("", han("lập ngày 16/01/2027, hạn chưa xác định"))
    @Test fun luuGio() = assertEquals("2028-02-29 09:05", ThuChiaSe.hanViec("29/02/2028 09:05"))
    @Test fun luuNgay() = assertEquals("2027-01-01", ThuChiaSe.hanViec("01/01/2027"))
    @Test fun khongTuSuaNgay() = assertNull(ThuChiaSe.hanViec("29/02/2027"))
    @Test fun khongTuSuaGio() = assertNull(ThuChiaSe.hanViec("22/12/2026 24:00"))
}
