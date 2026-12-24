package com.drtamphuc.aiteam.os
import com.drtamphuc.aiteam.os.brain.*
import org.junit.Assert.*
import org.junit.Test
class CongCuCaNhanTest {
 @Test fun hanCoGioVaNhanBanNhap() {
    val g = LuatNgoaiTuyen.phanTich("thêm việc Họp hạn 2027-01-01 09:30")!!
    assertEquals("2027-01-01 09:30",g.thamSo["han"])
    assertEquals("Họp",g.thamSo["tieu_de"])
    assertTrue("soan_nhap" in CongCu.CAN_XAC_NHAN)
 }
 @Test fun luat() {
  for (q in listOf("đặt báo thức 07:30","hẹn giờ 5 phút","thêm sự kiện Họp 2027-01-01 09:00")) {
   val g = LuatNgoaiTuyen.phanTich(q)!!
   assertTrue(g.ten in CongCu.CAN_XAC_NHAN)
   assertNull(CongCu.kiemTra(g,CongCu.TAT_CA))
  }
  assertNotNull(CongCu.kiemTra(CongCu.Goi("them_su_kien",mapOf("tieu_de" to "a","bat_dau" to "2027-01-01")),CongCu.TAT_CA))
 }
}
