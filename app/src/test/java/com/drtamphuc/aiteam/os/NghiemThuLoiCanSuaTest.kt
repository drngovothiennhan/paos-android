package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.Prompt
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.data.Memory
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TomTatHoc
import com.drtamphuc.aiteam.os.ngay.GoiYViec
import com.drtamphuc.aiteam.os.ngay.GoiYViec.Tin
import com.drtamphuc.aiteam.os.ngay.Ngay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/**
 * Lỗi/thiếu tìm thấy khi đối chiếu ma trận nghiệm thu 420 lượt với mã thật (20/12/2026).
 * Các lỗi phát hiện trong ma trận được giữ lại làm kiểm thử hồi quy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NghiemThuLoiCanSuaTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val luc = LocalDateTime.of(2026, 12, 19, 20, 0)
    private val nay = luc.toLocalDate()

    /** A3 (mọi dòng): sếp cấm phụ lục chép lời; TomTatHoc.banWord (TomTatHoc.kt:68) vẫn nối "## Phụ lục: Lời giảng đã chép". */
    @Test fun a3_banWordKhongCoPhuLucChepLoi() {
        val m = LessonStore.Meta("t", "Cuộc họp: Ngoại cơ sở 2", 0L, null, emptyList(), "")
        val w = TomTatHoc.banWord(m, "## Ý chính\n- Thạch lâm: tiểu ra sỏi", "Hôm nay chúng ta học về sỏi tiết niệu, các em chú ý...")
        assertFalse(w.contains("Phụ lục"))
        assertFalse(w.contains("Hôm nay chúng ta học về sỏi tiết niệu"))
    }

    /** A1-15/A2-15/A3-15: tin báo HUỶ họp bị gợi ý thành việc có hạn (chữ "hop"/"giao ban" cộng điểm, không có luật huỷ). */
    @Test fun a1_15_tinHuyHopKhongThanhViec() {
        val huy = Tin("h", "Zalo", "Phòng TCCB", "Hủy họp giao ban 8h sáng thứ hai, các khoa không cần đến.", 1)
        assertTrue(GoiYViec.goiY(listOf(huy), luc = luc).isEmpty())
    }

    /** A1-11/A4-11: thư cũ đến muộn (hạn đã qua) vẫn được gợi ý như việc mới, không đánh dấu đã quá hạn. */
    @Test fun a1_11_thuCuDenSauKhongGoiYNhuViecMoi() {
        val cu = Tin("o", "Gmail", "Nhắc nộp báo cáo", "Đề nghị nộp báo cáo trước ngày 10/12/2026.", 1)
        val ds = GoiYViec.goiY(listOf(cu), luc = luc)
        assertTrue(ds.none { it.han.isNotEmpty() && it.han.take(10) < nay.toString() })
    }

    /** A5-09: phát lại sự kiện "xong việc" ghi trùng bằng chứng và đếm hai lần (Ngay.kt:45-50 nối mà không lọc trùng). */
    @Test fun a5_09_phatLaiXongViecKhongTrung() {
        Ngay.ghiXong(ctx, "Chấm bài lớp Y4", nay)
        Ngay.ghiXong(ctx, "Chấm bài lớp Y4", nay)
        assertEquals(listOf("Chấm bài lớp Y4"), Ngay.xongTrongNgay(ctx, nay))
    }

    /** M1 (mọi nguồn): ghi nhớ có savedAt nhưng Prompt.system không đưa ngày, nên mô hình không thể "chỉ rõ ngày, cảnh báo cũ". */
    @Test fun m1_nguonCuCoNgayVaCanhBao() {
        val nho = listOf(Memory("1", "Sếp thích bản tóm tắt dạng gạch đầu dòng", "Sở thích", "2025-01-10"))
        val s = Prompt.system(nho, emptyList(), "sếp thích tóm tắt dạng nào")
        assertTrue(s.contains("2025-01-10") || s.contains("10/01/2025"))
    }

    /** M3 (mọi nguồn): hai ghi nhớ trái nhau đều được đưa vào, không đánh dấu mâu thuẫn, không yêu cầu xác nhận. */
    @Test fun m3_mauThuanNeuRoVaChoXacNhan() {
        val nho = listOf(
            Memory("1", "Họp giao ban khoa vào thứ Hai", "Quyết định cuộc họp", "2026-11-02"),
            Memory("2", "Họp giao ban khoa chuyển sang thứ Ba", "Quyết định cuộc họp", "2026-12-18"),
        )
        val s = Prompt.system(nho, emptyList(), "họp giao ban khoa vào thứ mấy")
        assertTrue(s.contains("mâu thuẫn", ignoreCase = true))
    }

    /** M*-15 (Hỏi diễn đạt khác): hỏi không dấu thì không khớp ghi nhớ có dấu — Prompt.tokens không bỏ dấu. */
    @Test fun m2_15_hoiKhongDauVanKhopGhiNho() {
        val nho = listOf(Memory("1", "Sếp thích bản tóm tắt dạng gạch đầu dòng", "Sở thích", "2026-12-19"))
        assertTrue(Prompt.system(nho, emptyList(), "sep thich tom tat dang nao").contains("gạch đầu dòng"))
    }

    /** M*-04/08/12/16/20 (Tài khoản khác): Bản chuẩn gọi người dùng theo tên nhưng vẫn nhét ghi nhớ đã duyệt (không có chủ sở hữu). */
    @Test fun m_taiKhoanKhacKhongLoGhiNhoChu() {
        val nho = listOf(Memory("1", "Lịch trực của bác sĩ Nhân thứ Năm", "Lịch", "2026-12-19"))
        val s = Prompt.system(nho, emptyList(), "lịch trực thứ Năm của ai", nguoi = "Lan")
        assertFalse(s.contains("bác sĩ Nhân"))
    }

    /** M2-09/M1-09: hai bản giáo trình (cũ/mới) cùng nói một mục — ngữ cảnh đưa cả hai, không ưu tiên/đánh dấu bản hiện hành. */
    @Test fun m2_09_uuTienBanHienHanh() {
        val p = SkillPack("v1", "", emptyList(), listOf(
            Passage("Giáo trình Bệnh học YHCT 2019.pdf", "Thạch lâm: pháp trị dùng bài Bát chính tán gia giảm."),
            Passage("Giáo trình Bệnh học YHCT 2024.pdf", "Thạch lâm: pháp trị dùng bài Thạch vĩ tán gia giảm."),
        ))
        val c = p.context("thạch lâm pháp trị", 1500)
        assertTrue(c.startsWith("[Giáo trình Bệnh học YHCT 2024.pdf]"))
        assertTrue(c.contains("Thạch vĩ tán"))
        assertFalse("bản cũ phải bị loại hoặc ghi rõ là bản cũ", c.contains("Bát chính tán") && !c.contains("cũ"))
    }

    @Test fun khongDanhDauCuKhiKhacTenTaiLieu() {
        val p = SkillPack("v1", "", emptyList(), listOf(
            Passage("Sổ tay 2019.pdf", "Lịch thực hành nhóm một."),
            Passage("Giáo trình 2024.pdf", "Lịch thực hành nhóm hai."),
        ))
        val c = p.context("lịch thực hành", 1500)
        assertTrue(c.contains("2019.pdf"))
        assertFalse(c.contains("bản cũ"))
    }
}
