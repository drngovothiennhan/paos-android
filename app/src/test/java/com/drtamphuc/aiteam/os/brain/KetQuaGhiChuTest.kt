package com.drtamphuc.aiteam.os.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class KetQuaGhiChuTest {
    private val vn = ZoneId.of("Asia/Ho_Chi_Minh")
    private fun t(h: Int, m: Int) = java.time.LocalDateTime.of(2026, 12, 20, h, m).atZone(vn).toInstant().toEpochMilli()

    @Test fun gopTrungVaKemGio() {
        val kq = ketQuaGhiChu(listOf(
            "QA236 mang theo but do" to t(9, 0),
            "QA236 mang theo but do" to t(22, 12),
            "QA236 mang theo but do" to t(15, 30),
            "QA236 hop khoa" to t(10, 5),
        ), vn)
        assertEquals(
            "Tìm thấy 4 ghi chú (2 nội dung khác nhau):\n• QA236 mang theo but do · 22:12 20/12 (×3)\n• QA236 hop khoa · 10:05 20/12",
            kq,
        )
    }

    @Test fun nhieuHon5NoiDung() {
        val kq = ketQuaGhiChu((1..7).map { "ghi chu $it" to t(8, it) }, vn)
        assertTrue(kq.startsWith("Tìm thấy 7 ghi chú:\n• ghi chu 7 · 08:07 20/12"))
        assertTrue(kq.endsWith("… và 2 ghi chú khác, mở Ghi chú để xem hết."))
    }
}
