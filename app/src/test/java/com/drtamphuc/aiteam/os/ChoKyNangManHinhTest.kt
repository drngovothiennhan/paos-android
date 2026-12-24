package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import com.drtamphuc.aiteam.os.congdong.ChoKyNang
import com.drtamphuc.aiteam.os.ui.ChoDau
import com.drtamphuc.aiteam.os.ui.ChoHinh
import com.drtamphuc.aiteam.os.ui.ChoTheGoi
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Chợ kỹ năng là ứng dụng riêng: đầu trang giới thiệu, thẻ gói có hình theo nhóm, cài từ thẻ. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class ChoKyNangManHinhTest {
    @get:Rule val compose = createComposeRule()

    private fun muc(nhom: String = "hoc-hoi") = ChoKyNang.Muc("hoc-va-on", "Học và ôn bài", "Tự kiểm tra và lên lịch ôn.", "Cộng đồng PAOS", "1.0.0", "CC0-1.0",
        0, 3, 3072, listOf(nhom), emptyList(), false, "", "goi/hoc-va-on.paos", "a".repeat(64), emptyList())

    @Test fun dauTrangNeuMienPhiVaKhongChayMa() {
        compose.setContent { OsTheme { ChoDau() } }
        compose.onNodeWithText("Miễn phí").assertExists()
        compose.onNodeWithText("Không chạy mã").assertExists()
    }

    @Test fun theGoiHienTenMoTaVaBamCaiThiGoiHamCai() {
        var cai = 0
        compose.setContent { OsTheme { ChoTheGoi(muc(), ChoKyNang.TrangThai.CHUA_CAI, null, {}, { cai++ }) } }
        compose.onNodeWithText("Học và ôn bài").assertExists()
        compose.onNodeWithText("Tự kiểm tra", substring = true).assertExists()
        compose.onNodeWithText("Cài").performClick()
        assertEquals(1, cai)
    }

    @Test fun goiDaCaiKhongConNutCai() {
        compose.setContent { OsTheme { ChoTheGoi(muc(), ChoKyNang.TrangThai.DA_CAI, null, {}, {}) } }
        compose.onNodeWithText("Đã cài").assertExists()
        assertEquals(0, compose.onAllNodesWithTextCount("Cài"))
    }

    @Test fun moiNhomCoHinhRiengVaNhomLaVanCoHinhMacDinh() {
        assertNotEquals(ChoHinh.cua(listOf("tu-duy")).tren, ChoHinh.cua(listOf("tinh-toan")).tren)
        assertEquals("Khác", ChoHinh.cua(listOf("nhom-la")).ten)
        assertEquals("Tính toán", ChoHinh.ten("tinh-toan"))
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(t: String) =
        onAllNodesWithText(t).fetchSemanticsNodes().size
}
