package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.drtamphuc.aiteam.os.brain.KyNang
import com.drtamphuc.aiteam.os.brain.KyNangKho
import com.drtamphuc.aiteam.os.brain.PaosKho
import com.drtamphuc.aiteam.os.ui.KhungKyNang
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Kiểm nghiệm giao diện Kỹ năng .paos dạng thẻ trực quan (không dùng công tắc gạt, có xem chi tiết và gỡ kỹ năng lẻ). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w412dp-h892dp-xhdpi", application = android.app.Application::class)
class QuanLyTriThucVaKyNangTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theKyNangHienTrangThaiChiTietVaGoLe() {
        val kn = KyNang(
            id = "tra-duoc",
            ten = "Tra dược liệu",
            phienBan = "1.0",
            nhom = "hoc-hoi",
            moTa = "Tra nhanh vị thuốc theo Dược điển",
            tacGia = "PAOS",
            huongDan = "Luôn nêu tính vị, quy kinh, công năng.",
            congCu = listOf("tim_tri_thuc"),
            kichHoat = listOf("dược liệu", "vị thuốc"),
            vidu = emptyList(),
        )
        var batState: Pair<String, Boolean>? = null
        var daGo: String? = null
        compose.setContent {
            OsTheme {
                KhungKyNang(
                    skills = listOf(KyNangKho.Muc(kn, bat = true, loi = false)),
                    goi = listOf(PaosKho.Muc("g-yhct", "Gói YHCT", 42, 1, "1.2")),
                    thongBao = null,
                    onBat = { id, on -> batState = id to on },
                    onGoGoi = {},
                    onNap = {},
                    onGoKyNang = { daGo = it },
                )
            }
        }
        compose.onNodeWithText("Tra dược liệu").assertIsDisplayed()
        compose.onNodeWithText("● Đang bật").assertIsDisplayed().performClick()
        assertEquals("tra-duoc" to false, batState)
        compose.onNodeWithText("Gỡ kỹ năng").assertIsDisplayed().performClick()
        assertEquals(null, daGo)
        compose.onNodeWithText("Huỷ").performClick()
        assertEquals(null, daGo)
        compose.onNodeWithText("Gỡ kỹ năng").performClick()
        compose.onNodeWithText("Xác nhận gỡ").performClick()
        assertEquals("tra-duoc", daGo)
    }
}
