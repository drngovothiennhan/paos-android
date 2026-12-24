package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.drtamphuc.aiteam.os.brain.HuongDan
import com.drtamphuc.aiteam.os.ui.AccountScreen
import com.drtamphuc.aiteam.os.ui.GioiThieuTrang
import com.drtamphuc.aiteam.os.ui.GuideApiScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.StartCard
import com.drtamphuc.aiteam.os.ui.ToolsScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Bản chuẩn cho người dùng ngoài: luật dẫn đường (thuần) và ảnh các màn hình mới ở bề ngang 375dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class BanChuanTest {
    @get:Rule val compose = createComposeRule()

    @Test fun huongDanNoiAi() {
        for (q in listOf("làm sao nối AI", "Cách lấy khóa API ChatGPT", "hướng dẫn nối claude", "tôi muốn kết nối AI")) assertEquals(q, Screen.GUIDE_API, HuongDan.phanTich(q)?.den)
    }
    @Test fun huongDanTaiKhoan() {
        for (q in listOf("tạo tài khoản", "đăng ký tài khoản paos", "làm sao nhận cập nhật")) assertEquals(q, Screen.ACCOUNT, HuongDan.phanTich(q)?.den)
    }
    @Test fun huongDanCongCuVaAiMay() {
        assertEquals(Screen.TOOLS, HuongDan.phanTich("mcp là gì, mở công cụ AI")?.den)
        assertEquals(Screen.DEVICE, HuongDan.phanTich("làm sao cài AI trên máy khi không có mạng")?.den)
    }
    @Test fun batDauKhongChuyenMan() {
        val d = HuongDan.phanTich("bắt đầu"); assertNotNull(d); assertNull(d!!.den)
    }
    @Test fun cauThuongKhongBiNuot() {
        for (q in listOf("ghi chú mai 8 giờ họp", "tính 15% của 2 400 000", "hôm nay trời thế nào", "")) assertNull(q, HuongDan.phanTich(q))
    }

    @Test fun boTestNaoChayKhongCanMayChu() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        val cu = com.drtamphuc.aiteam.os.ai.ModelBench.set
        try {
            com.drtamphuc.aiteam.os.ai.ModelBench.set = com.drtamphuc.aiteam.os.ai.ModelBench.TestSet.THAT
            val bo = kotlinx.coroutines.runBlocking { com.drtamphuc.aiteam.os.ai.ModelBench.loadSet(ctx) }
            assertEquals(100, bo.size)
            org.junit.Assert.assertTrue(bo.none { it.user.contains("drtamphuc") || it.user.contains("hiutmc") })
            com.drtamphuc.aiteam.os.ai.ModelBench.set = com.drtamphuc.aiteam.os.ai.ModelBench.TestSet.DAY_DU
            assertEquals(521, kotlinx.coroutines.runBlocking { com.drtamphuc.aiteam.os.ai.ModelBench.loadSet(ctx) }.size)
        } finally { com.drtamphuc.aiteam.os.ai.ModelBench.set = cu }
    }

    @Test fun boNaoChiDuong() {
        assertEquals(Screen.TOOLS, com.drtamphuc.aiteam.os.brain.ChiDuong.theoNhan("claude", "xem lịch họp mai").den)
        assertEquals(Screen.APPS, com.drtamphuc.aiteam.os.brain.ChiDuong.theoNhan("codex", "tạo bảng excel lương").den)
        assertEquals(Screen.DEVICE, com.drtamphuc.aiteam.os.brain.ChiDuong.theoNhan("chu_noi_bo", "dịch câu này").den)
    }

    @Test fun huongDanGoogle() {
        val d = com.drtamphuc.aiteam.os.brain.HuongDan.phanTich("làm sao nối lịch Google")
        assertEquals(Screen.TOOLS, d?.den)
        assertEquals(Screen.ACCOUNT, com.drtamphuc.aiteam.os.brain.HuongDan.phanTich("tạo tài khoản PAOS bằng Google")?.den)
    }

    @Test fun banChuanKhongGoiTenChu() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        assertEquals("Chào buổi sáng", Edition.loiChao(ctx, 8))
        assertEquals("bạn", Edition.xung(ctx))
        Edition.datTenGoi(ctx, "Lan"); assertEquals("Chào buổi tối, Lan", Edition.loiChao(ctx, 20)); Edition.datTenGoi(ctx, "")
        val p = com.drtamphuc.aiteam.os.ai.Prompt.system(emptyList(), emptyList(), "chào", nguoi = "")
        org.junit.Assert.assertFalse(p, p.contains("Nhân") || p.contains("sếp"))
        org.junit.Assert.assertTrue(com.drtamphuc.aiteam.os.ai.Prompt.system(emptyList(), emptyList(), "chào").contains("sếp Nhân"))
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        compose.mainClock.autoAdvance = false
        compose.setContent { OsTheme { Surface { content() } } }
        compose.mainClock.advanceTimeBy(600); compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/anh/$name.png")
    }

    @Test fun anhGioiThieu() = shot("bc-gioi-thieu-0") {
        GioiThieuTrang(false, {}, {}, {}, {})
    }
    @Test fun anhGioiThieuDieuKhoan() = shot("bc-gioi-thieu-1") {
        GioiThieuTrang(true, {}, {}, {}, {})
    }
    @Test fun anhHuongDanApi() = shot("bc-huong-dan-api") { GuideApiScreen {} }
    @Test fun anhCongCu() = shot("bc-cong-cu") { ToolsScreen {} }
    @Test fun anhTaiKhoan() = shot("bc-tai-khoan") { AccountScreen() }
    @Test fun anhTheBatDau() = shot("bc-the-bat-dau") { StartCard {} }

    /** 23/12 trên OPPO: nhờ viết lời chúc mà PAOS đọc bài giới thiệu về mình, chỉ vì trong câu có chữ "giúp tôi". */
    @Test fun nhoLamViecKhongBiHieuLaHoiCachDung() {
        for (q in listOf("viet giup toi loi chuc mung sinh nhat co giao", "giúp tôi viết đơn xin nghỉ học", "Soạn hướng dẫn sắc thuốc cho người bệnh", "viết giúp em email gửi qua Gmail cho thầy",
            "giải thích ChatGPT là gì cho tôi", "so sánh Claude và Gemini giúp tôi", "tóm tắt giúp tôi bài này", "lập kế hoạch ôn thi giúp tôi", "giúp tôi với bài tập về nhà môn dược liệu",
            "lịch của tôi hôm nay", "hướng dẫn tôi bấm huyệt Hợp Cốc", "tôi cần drive đi Vũng Tàu")) assertNull(q, HuongDan.phanTich(q))
        for (q in listOf("hướng dẫn", "giúp tôi với", "dùng PAOS thế nào", "bạn làm được gì", "em giúp được gì", "hướng dẫn tôi dùng PAOS")) assertNotNull(q, HuongDan.phanTich(q))
    }

    /** 23/12 trên OPPO: hỏi thủ đô nước Úc, PAOS trả lời lượng nước tiểu kèm nguồn. */
    @Test fun hoiNgoaiTriThucKhongTraDoanLacDe() {
        val P = { s: String, t: String -> com.drtamphuc.aiteam.os.ai.Passage(s, t) }
        val nen = (1..70).map { P("Bài $it", "Đoạn nền số $it nói về mạch máu, đo huyết áp, thu nhận dịch và cách ghi chép hồ sơ.") }
        val kho = com.drtamphuc.aiteam.os.ai.SkillPack("t", "", emptyList(), nen +
            P("Sinh lý bệnh Thận", "Khi lượng nước tiểu dưới 500 mL/24h gọi là thiểu niệu. Thu nước tiểu, đo và ức chế tái hấp thu.") + P("Dược liệu", "Hoàng kỳ có tác dụng bổ khí, lợi tiểu."))
        for (q in listOf("thu do cua nuoc uc la gi", "Thủ đô của nước Úc là gì?")) assertEquals(q, "", kho.context(q, 2000))
        assertTrue(kho.context("lượng nước tiểu bao nhiêu gọi là thiểu niệu", 2000).contains("thiểu niệu"))
        assertTrue(kho.context("tac dung cua hoang ky la gi", 2000).contains("bổ khí"))
    }

    /** 23/12 trên OPPO: hỏi âm dương ngũ hành mà PAOS đọc lại dòng quản lý đầu tệp. */
    @Test fun doanTriThucBoDongQuanLy() {
        val N = com.drtamphuc.aiteam.os.ai.Nguon; val P = com.drtamphuc.aiteam.os.ai.Passage("y3-hk1-am-duong.md", "Trung văn chuyên ngành — Âm Dương & Ngũ Hành Nguồn: K24 HIU | Y3-HK1 | Tệp gốc: AM DUONG (1).pdf | Từ khóa: 阴阳学说, 的地得 1. Âm dương là hai mặt đối lập của sự vật.")
        val k = N.sachDoan(P); assertEquals("Trung văn chuyên ngành — Âm Dương & Ngũ Hành", k.src); assertEquals("1. Âm dương là hai mặt đối lập của sự vật.", k.text)
        val thuong = P.copy(text = "Nguồn: sách giáo khoa. Hoàng kỳ bổ khí."); assertEquals(thuong, N.sachDoan(thuong))
        assertTrue(!N.gom("Âm dương đối lập [y3-hk1-am-duong.md]").contains(".md"))
    }
}
