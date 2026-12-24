package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.congdong.CongDong
import com.drtamphuc.aiteam.os.ngay.NoiNhanh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/** 23/12: "nhắc tôi điểm danh lúc 7h15" bị thành 19:15; người mới gõ mật khẩu ngắn thì bị báo "sai mật khẩu". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NhacToiGioTest {
    @Test fun toiKhongPhaiBuoiToi() {
        val luc = LocalDateTime.of(2026, 12, 23, 6, 0)
        for ((c, g) in listOf("nhắc tôi điểm danh lúc 7h15" to "07:15", "nhac toi diem danh luc 7h15" to "07:15", "tối nay 8 giờ nhắc tôi họp" to "20:00", "toi nay luc 8h hop" to "20:00", "tối nhắc tôi học lúc 9 giờ" to "21:00", "nhắc tôi 7 giờ tối đi ăn" to "19:00", "chiều nhắc tôi đón con lúc 4h" to "16:00"))
            assertEquals(c, g, NoiNhanh.han(c, luc).second.takeLast(5))
    }

    @Test fun matKhauNganNoiRo() {
        val c = RuntimeEnvironment.getApplication()
        val e = assertThrows(java.io.IOException::class.java) { CongDong.vaoHoacTao(c, "ban@example.com", "12345") }
        assertTrue(e.message!!, e.message!!.contains("8 ký tự"))
    }

    @Test fun choMaGoogleTuTatKhiXong() {
        val c = RuntimeEnvironment.getApplication(); assertEquals(false, CongDong.dangChoGoogle(c))
        val t = CongDong.batDauGoogle(c); assertEquals(43, t.length); assertTrue(CongDong.dangChoGoogle(c)); CongDong.xongGoogle(c); assertEquals(false, CongDong.dangChoGoogle(c))
    }
}
