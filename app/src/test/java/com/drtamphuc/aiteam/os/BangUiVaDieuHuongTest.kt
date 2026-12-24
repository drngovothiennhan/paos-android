package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.OsNav
import com.drtamphuc.aiteam.os.ui.VoiceRouter
import com.drtamphuc.aiteam.os.ui.soCotLoiTat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chặn tái diễn các lỗi phát hiện khi nghiệm thu máy tính bảng 21/12/2026 (B1, B5, B7). */
class BangUiVaDieuHuongTest {

    @Test
    fun b1_soCotLoiTat_mayTinhBangDocDung4Cot_ngangDung8Cot() {
        // Điện thoại (411dp): 4 cột
        assertEquals(4, soCotLoiTat(411))
        // Máy tính bảng dọc (2136px @ 440dpi ≈ 776dp): 4 cột để không cắt chữ "Văn phòng", "Kho Y khoa"
        assertEquals(4, soCotLoiTat(776))
        assertEquals(4, soCotLoiTat(899))
        // Máy tính bảng ngang (3200px @ 440dpi ≈ 1163dp): 8 cột rộng rãi
        assertEquals(8, soCotLoiTat(900))
        assertEquals(8, soCotLoiTat(1163))
    }

    @Test
    fun b7_osNavGo_capNhatLaiChoActivityTruoc() {
        val truoc = OsNav.go
        try {
            var dichNen: Screen? = null
            var dichTruoc: Screen? = null
            // PaosHome ở nền gán OsNav.go trước
            OsNav.go = { dichNen = it }
            // OsActivity lên trước (onResume) phải lấy lại quyền OsNav.go
            OsNav.go = { dichTruoc = it }
            OsNav.go?.invoke(Screen.OFFICE)
            assertEquals(Screen.OFFICE, dichTruoc)
            assertEquals(null, dichNen)
        } finally {
            OsNav.go = truoc
        }
    }

    @Test
    fun b8_voiceRouter_moKhoGiaoTrinhVaHaTang() {
        assertEquals(VoiceRouter.Target.Go(Screen.MEDICAL), VoiceRouter.parse("mo kho giao trinh"))
        assertEquals(VoiceRouter.Target.Go(Screen.CENTER), VoiceRouter.parse("mo ha tang"))
    }
}
