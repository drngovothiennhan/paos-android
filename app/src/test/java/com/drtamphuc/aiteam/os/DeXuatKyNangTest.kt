package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.DeXuatKyNang
import com.drtamphuc.aiteam.os.brain.DeXuatKyNang.Luot
import com.drtamphuc.aiteam.os.brain.KyNang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gợi ý tạo kỹ năng khi người dùng hay lặp lại một việc. Chỉ gợi ý; lưu phải có duyệt. */
class DeXuatKyNangTest {
    private fun lap(cau: String, ngay: Long, tra: String = "Chào cả nhóm, tuần mới nhiều niềm vui, mình cùng cố gắng nhé.") = Luot(cau, tra, ngay)

    private val lichTuan = listOf(
        lap("viết lời chào đầu tuần cho nhóm", 100),
        lap("viết lời chào đầu tuần cho nhóm ngắn gọn", 101),
        lap("viết lời chào đầu tuần cho nhóm giúp mình", 101),
    )

    @Test fun lap_du_so_lan_va_nhieu_ngay_thi_de_xuat() {
        val d = DeXuatKyNang.tim(lichTuan)
        assertNotNull(d)
        assertEquals(3, d!!.soLan)
        assertTrue(d.kichHoat.toString(), d.kichHoat.any { it.contains("chào") })
        assertTrue(d.vidu.size in 1..3)
    }

    @Test fun it_lan_hoac_chi_mot_ngay_thi_chua_de_xuat() {
        assertNull(DeXuatKyNang.tim(lichTuan.take(2)))
        assertNull(DeXuatKyNang.tim(lichTuan.map { it.copy(ngay = 100) }))
    }

    @Test fun viec_khac_nhau_khong_gop_chung() {
        val ls = listOf(lap("viết lời chào đầu tuần cho nhóm", 100), lap("soạn thư nhắc lịch họp khoa", 101), lap("đổi màu giao diện sang xanh", 102))
        assertNull(DeXuatKyNang.tim(ls))
    }

    @Test fun cau_kien_thuc_y_khoa_khong_bao_gio_thanh_ky_nang() {
        val ls = listOf(lap("nhân sâm là gì", 100, "Nhân sâm đại bổ nguyên khí."), lap("nhân sâm là gì", 101, "Nhân sâm đại bổ nguyên khí."), lap("nhân sâm là gì", 102, "Nhân sâm đại bổ nguyên khí."))
        assertNull(DeXuatKyNang.tim(ls))
    }

    @Test fun lenh_da_co_luat_san_thi_khong_de_xuat() {
        val ls = listOf(lap("mở ghi chú", 100, "Em mở Ghi chú."), lap("mở ghi chú", 101, "Em mở Ghi chú."), lap("mở ghi chú", 102, "Em mở Ghi chú."))
        assertNull(DeXuatKyNang.tim(ls))
    }

    @Test fun da_tu_choi_hoac_da_co_ky_nang_thi_thoi() {
        val d = DeXuatKyNang.tim(lichTuan)!!
        assertNull(DeXuatKyNang.tim(lichTuan, daTu = setOf(d.id)))
        val co = (KyNang.parse(DeXuatKyNang.taoJson(d)) as KyNang.Companion.Ket.Ok).kyNang
        assertNull(DeXuatKyNang.tim(lichTuan, daCo = listOf(co)))
    }

    @Test fun json_tao_ra_hop_chuan_ky_nang() {
        val dai = "x".repeat(2000)
        val d = DeXuatKyNang.tim(lichTuan.map { it.copy(tra = dai) } + lap("viết lời chào đầu tuần cho nhóm nhé", 103, dai))!!
        val r = KyNang.parse(DeXuatKyNang.taoJson(d, "Lời chào đầu tuần"))
        assertTrue(r.toString(), r is KyNang.Companion.Ket.Ok)
        val k = (r as KyNang.Companion.Ket.Ok).kyNang
        assertEquals("Lời chào đầu tuần", k.ten)
        assertTrue(k.id, Regex("[a-z0-9-]{1,48}").matches(k.id))
        assertTrue(k.vidu.size in 1..3 && k.vidu.all { it.tra != null && it.tra!!.length <= 400 && it.goi == null })
        assertTrue(k.kichHoat.isNotEmpty() && k.huongDan.isNotBlank() && k.huongDan.length <= KyNang.MAX_HUONG_DAN)
        assertEquals(d.id, k.id)
    }
}
