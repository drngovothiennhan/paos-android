package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.DoiViec
import com.drtamphuc.aiteam.os.brain.DoiViec.Ket
import com.drtamphuc.aiteam.os.data.Task
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class DoiViecTest {
    private val luc = LocalDateTime.of(2026, 12, 22, 20, 0)
    private val hop = Task("a", "Họp phụ huynh lớp 3A", "2026-12-26 08:00", false)
    private val bao = Task("b", "Nộp báo cáo trường", "2026-12-24", false)
    private val khoa = Task("c", "Họp khoa", "2026-12-23 09:00", false)
    private val ds = listOf(hop, bao, khoa)
    private fun h(c: String, vua: String? = null, viec: List<Task> = ds) = DoiViec.hieu(c, viec, vua, luc)

    @Test fun doiDungViecGiuPhanKhongNoi() {
        assertEquals(Ket.Doi(hop, "2026-12-26 09:00"), h("dời họp phụ huynh sang 9 giờ"))
        assertEquals(Ket.Doi(hop, "2026-12-25 08:00"), h("đổi họp phụ huynh qua thứ sáu"))
        assertEquals(Ket.Doi(bao, "2026-12-23"), h("doi bao cao truong sang mai"))
        assertEquals(Ket.Doi(khoa, "2026-12-23 14:00"), h("dời việc đó sang 2 giờ chiều", "c"))
        assertEquals(Ket.Doi(bao, "2026-12-24"), h("chuyển việc đó qua 24/12", null, listOf(bao)))
    }
    @Test fun haiViecCungKhopThiHoi() {
        assertEquals(listOf(hop, khoa), (h("dời họp sang 9 giờ", null, listOf(hop, khoa)) as Ket.Hoi).ds.sortedBy { it.id })
        assertTrue(h("dời buổi đó sang 9 giờ") is Ket.Hoi)
        assertEquals(Ket.Doi(khoa, "2026-12-23 10:00"), h("dời họp khoa sang 10 giờ"))
    }
    @Test fun noiKetQuaHoanTac() {
        fun m(chu: String, k: String, cu: String) = com.drtamphuc.aiteam.os.ngay.NhatKy.Muc("i", 0, chu, listOf(com.drtamphuc.aiteam.os.ngay.NhatKy.Lui(k, "a", cu)))
        assertEquals("Em bỏ việc vừa thêm rồi: gọi cô Lan sang nhà.", DoiViec.loiHoanTac(m("Thêm việc: gọi cô Lan sang nhà", "viec-them", ""), luc.toLocalDate()))
        assertEquals("Em để lại như cũ rồi: gọi cô Lan, 26/12 09:00.", DoiViec.loiHoanTac(m("Dời gọi cô Lan sang 26/12 10:00", "viec-han", "2026-12-26 09:00"), luc.toLocalDate()))
    }

    @Test fun khongNuotCauKhac() {
        listOf("đổi giọng văn sang trang trọng", "chuyển file này sang word", "dời đô là gì", "đổi 100 usd sang vnd", "nên dời họp sang mai không?", "mai 7 giờ nhắc anh mang hồ sơ", "chuyển sang phần 2").forEach { assertFalse(it, DoiViec.laDoi(it, luc)) }
        assertNull(h("dời buổi giải phẫu sang 9 giờ")); assertTrue(DoiViec.laHoanTac("trả lại như cũ đi")); assertFalse(DoiViec.laHoanTac("hoàn tác là gì"))
    }
}
