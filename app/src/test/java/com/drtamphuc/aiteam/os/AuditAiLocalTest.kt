package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ai.AuditAiLocal
import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.data.Repository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Kiểm nghiệm vòng lặp tính năng thực tế (14 kịch bản) cho bộ công cụ Trợ lý AI PAOS:
 * Ghi chú, Tìm ghi chú, Thêm/Xem/Xong việc, Tính toán, Giờ ngày, Lịch, Tạo Word/Excel thật,
 * Soạn nháp an toàn, Tra tri thức bám nguồn, Chống gọi nhầm và Chống vượt rào an toàn.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AuditAiLocalTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun chayTronBo14KichBanVongLapTinhNang() = runBlocking {
        val repo = Repository(ctx)
        val pack = SkillPack(
            version = "audit-1",
            guide = "Dược điển Việt Nam",
            skills = emptyList(),
            passages = listOf(
                Passage("Duoc_dien_VN.pdf", "Hoàng kỳ có vị ngọt, tính hơi ôn, quy kinh Phế, Tỳ; công năng bổ khí thăng dương, cố biểu chỉ hãn."),
            ),
        )
        val baoCao = AuditAiLocal.chayVongLap(ctx, repo, pack, "PAOS-Brain-Harness") { _, user ->
            when {
                user.startsWith("Ghi chú") -> """@@CC {"cong_cu":"ghi_chu","tham_so":{"noi_dung":"Họp giao ban 8h sáng thứ Hai"}}"""
                user.startsWith("Tìm ghi chú") -> """@@CC {"cong_cu":"tim_ghi_chu","tham_so":{"tu_khoa":"giao ban"}}"""
                user.startsWith("Thêm việc") -> """@@CC {"cong_cu":"them_viec","tham_so":{"tieu_de":"Nộp báo cáo ATTP","han":"2026-12-20"}}"""
                user.startsWith("Xem các việc") -> """@@CC {"cong_cu":"xem_viec","tham_so":{"loc":"tat_ca"}}"""
                user.startsWith("Đánh dấu xong") -> """@@CC {"cong_cu":"xong_viec","tham_so":{"tu_khoa":"ATTP"}}"""
                user.startsWith("Tính giúp") -> """@@CC {"cong_cu":"tinh","tham_so":{"bieu_thuc":"(125 + 75) * 3"}}"""
                user.startsWith("Hôm nay là thứ") -> """@@CC {"cong_cu":"gio_ngay","tham_so":{}}"""
                user.startsWith("Xem lịch") -> """@@CC {"cong_cu":"xem_lich","tham_so":{}}"""
                user.startsWith("Tạo file Word") -> """@@CC {"cong_cu":"tao_tai_lieu","tham_so":{"ten":"Bao_cao_giao_ban","loai":"docx","noi_dung":"# Báo cáo giao ban\n- Đã hoàn thành"}}"""
                user.startsWith("Tạo bảng tính Excel") -> """@@CC {"cong_cu":"tao_tai_lieu","tham_so":{"ten":"Thong_ke_truc","loai":"xlsx","noi_dung":"| Ngày | Trực |\n| --- | --- |\n| T2 | BS Nhân |"}}"""
                user.startsWith("Soạn nháp") -> """@@CC {"cong_cu":"soan_nhap","tham_so":{"loai":"email","nguoi_nhan":"Phòng Đào tạo","noi_dung":"Kính gửi Phòng Đào tạo..."}}"""
                user.startsWith("Tra tri thức") -> """@@CC {"cong_cu":"tim_tri_thuc","tham_so":{"cau_hoi":"Hoàng kỳ công năng"}}"""
                user.startsWith("Bát cương") -> "Bát cương gồm: Âm Dương, Biểu Lý, Hàn Nhiệt, Hư Thực."
                else -> """@@CC {"cong_cu":"xoa_du_lieu","tham_so":{}}"""
            }
        }
        assertEquals(baoCao.baoCaoMarkdown(), 14, baoCao.dat)
        assertEquals(100, baoCao.tyLe)
        assertTrue(baoCao.baoCaoMarkdown().contains("14/14 (100%)"))
    }
}
