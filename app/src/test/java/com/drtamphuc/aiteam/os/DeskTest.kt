package com.drtamphuc.aiteam.os

import android.app.Application
import com.drtamphuc.aiteam.os.ui.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DeskTest {
    @Test fun localBook() {
        val c = RuntimeEnvironment.getApplication()
        assertTrue(DeviceDesk.update(c,"remember","","Ưu tiên giáo trình"))
        assertTrue(DeviceDesk.update(c,"remember","","Ưu tiên giáo trình"))
        assertTrue(DeviceDesk.update(c,"plan","","Sinh học phân tử"))
        val desk = DeviceDesk.load(c, emptyList(), listOf("Học sinh học phân tử","Du lịch"), "Giao ban")
        assertEquals(2,desk.plans.size)
        assertTrue(desk.plans.last().prompt.contains("Học sinh học phân tử"))
        assertFalse(desk.plans.last().prompt.contains("Du lịch"))
        assertTrue(DeviceDesk.update(c,"forget",desk.notes.single().id,""))
        assertEquals("",DeviceDesk.context(c))
    }
    @Test fun pairedBook() {
        val state = Brain.parse(JSONObject("""{"desk":{"notes":[{"id":"a","text":"Ưu tiên Word"}],"plans":[{"id":"b","title":"Họp","steps":["Đọc tài liệu"],"prompt":"Nháp"}]}}"""))
        assertEquals("Ưu tiên Word",state.desk!!.notes.single().title)
        assertEquals("Đọc tài liệu",state.desk!!.plans.single().steps.single())
    }
    /** Ảnh sếp chụp 23/12: mục chuẩn bị liệt kê đường dẫn tệp nội bộ. */
    @Test fun soTayKhongHienDuongDanTep() {
        val j = JSONObject("""{"plans":[{"id":"auto-1","title":"Hôm nay học Ngoại cơ sở II, 13:00-15:50 (tiết 6-8), học trực tiếp, chưa có phòng.","steps":["Hôm nay · 07:00","Chưa thấy việc tương ứng trong Sổ cam kết","Nguồn gợi ý cần đối chiếu\nketqua/paos2389-audit/dt-2400/lich.txt\nketqua/PAOS-2.41.1-audit-so-sanh-Duet-Dots.docx\nketqua/Bien_ban_Noi_co_so_II_Phan_2.md","Mục tiêu học tập → nội dung chính → câu hỏi ôn tập"],"prompt":"Giúp tôi chuẩn bị: X. Soạn nháp theo khung: A. Tài liệu có sẵn: ketqua/a-1.2/lich.txt; ketqua/PAOS-2.41.1-audit.docx. Chỗ nào chưa đủ căn cứ thì ghi rõ."}],"notes":[{"id":"n","text":"Ưu tiên Word"}]}""")
        val d = Desk.parse(j); val p = d.plans.single()
        assertEquals(listOf("Mục tiêu học tập → nội dung chính → câu hỏi ôn tập"), p.steps)
        assertEquals("Giúp tôi chuẩn bị: X. Soạn nháp theo khung: A. Chỗ nào chưa đủ căn cứ thì ghi rõ.", p.prompt)
        assertTrue(p.keHoach); assertFalse(d.notes.single().keHoach)
    }
    @Test fun ngayGioVaDongLap() {
        assertEquals("Hạn 25/12; cần 2 giờ", ChuSach.ngay("Hạn 2026-12-25; cần 2 giờ", 2026))
        assertEquals("25/12/2026", ChuSach.ngay("2026-12-25", 2027))
        "bao-cao-2026-12-25.docx ketqua/2026-12-25/a 2026-12-25.txt".let { assertEquals(it, ChuSach.ngay(it, 2026)) }
        assertEquals("Hạn mai.", ChuSach.boLap("Còn 7 ngày: Liên hệ", "**Còn 7 ngày: Liên hệ**\n\nHạn mai."))
        assertEquals("Khác\nHạn", ChuSach.boLap("Còn 7 ngày", "Khác\nHạn")); assertEquals("Chào", ChuSach.boLap("Chào", "Chào"))
    }
    @Test fun cuaLocChuChung() {
        assertEquals("Đã lưu Bao_cao.docx.", ChuSach.hien("Đã lưu ketqua/2026/Bao_cao.docx."))
        assertEquals("Chuẩn bị họp", ChuSach.hien("[PAOS auto-12ab] Chuẩn bị họp"))
        assertFalse(ChuSach.hien("Gom thông báo (đọc bo-nho/thong-bao-mxh.json) hôm nay").contains("bo-nho"))
        assertFalse(ChuSach.hien("chạy node ../tools/tai-khoan.js thư").contains("tools"))
        listOf("Bộ công cụ", "20 giờ 2026", "https://hiutmc.com/a", "tam-thất 10 g").forEach { assertEquals(it, ChuSach.hien(it)) }
        assertTrue("Text dùng chung phải qua cửa lọc", java.io.File("src/main/java/com/drtamphuc/aiteam/os/ui/ChuCo.kt").readText().contains("ChuSach.hien(text)"))
    }
    @Test fun robotNghiDungTuTheVaKhongXinKhungLienTuc() {
        assertEquals(0f, RobotNhip.nang(RobotNhip.RANH_MS), .001f); assertEquals(0f, RobotNhip.liec(RobotNhip.RANH_MS), .001f); assertEquals(1f, RobotNhip.chop(RobotNhip.RANH_MS), .001f)
        assertEquals(.08f, RobotNhip.chop(4360), .01f); assertEquals(-1f, RobotNhip.liec(3000), .001f)
        val ui = java.io.File("src/main/java/com/drtamphuc/aiteam/os/ui")
        listOf("Robot.kt", "NenKinh.kt").forEach { assertFalse(it, Regex("rememberInfiniteTransition|while \\(true\\) withInfinite").containsMatchIn(java.io.File(ui, it).readText())) }
    }
    @Test fun selectedText() {
        assertFalse(selectionDraft("Tóm tắt","a".repeat(4000)+"xyz").contains("xyz"))
        assertTrue(selectionDraft("Đọc","A\nB").contains("“A\nB”"))
    }
}