package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.LocTrung
import com.drtamphuc.aiteam.os.brain.ChaoHoi
import com.drtamphuc.aiteam.os.data.TrangThaiViec
import com.drtamphuc.aiteam.os.ui.buocJob
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TroLyTuNhienTest {
    @Test fun chaoHoiTraLoiNgay() {
        for (c in listOf("chao em", "Chào em!", "xin chào PAOS", "hello", "cảm ơn em nhiều", "tạm biệt", "em lam duoc nhung gi", "em làm được gì?", "bạn là ai", "PAOS là gì"))
            assertNotNull(c, ChaoHoi.dap(c, "bạn", false))
        for (c in listOf("chào em, mai mấy giờ học", "soạn lời chào hội nghị", "cảm ơn em, thêm việc nộp bài", "tỳ hư là gì", "em làm được bài thi không", ""))
            assertNull(c, ChaoHoi.dap(c, "bạn", true))
        assertFalse(ChaoHoi.dap("chào em", "bạn", false)!!.contains("sếp"))
    }

    @Test fun moHinhMacVongThiCat() {
        val cau = "Em ghi nhận bạn gõ \"chao em\" nên em dựa vào đó. "
        assertNull(LocTrung.catVong(cau + cau))
        assertEquals(cau.trim(), LocTrung.catVong(cau + cau + cau))
        assertEquals("Mở đầu. " + cau.trim(), LocTrung.catVong("Mở đầu. " + cau + cau + cau))
        assertNull("bảng, gạch kẻ không phải mắc vòng", LocTrung.catVong("| a | b |\n" + "|---|---|---|---|---|---|---|---|---|---|---|---|"))
        assertNull(LocTrung.catVong("Nhân sâm bổ khí. Bạch truật kiện tỳ. Phục linh thẩm thấp. Cam thảo điều hoà các vị thuốc trong bài."))
    }

    private fun viec(bao: String, tep: String = "[]") = JSONObject().put("status", "done").put("trangThai", "co-ban-nhap").put("report", bao)
        .put("files", org.json.JSONArray(tep)).put("tasks", org.json.JSONArray("""[{"status":"done","title":"Nhắn Zalo"}]"""))

    @Test fun viecChuaLamDuocKhongGhiXong() {
        for (b in listOf("Dạ sếp, em chưa gửi được và cũng chưa soạn nháp được vào Hộp chờ duyệt.", "Em không thể truy cập Zalo.", "Chưa thực hiện việc này được."))
            assertEquals(b, "Chưa làm được", TrangThaiViec.nhan(viec(b), 0))
        for (b in listOf("Dạ sếp, hôm nay không có thư quan trọng chưa đọc.", "Không tìm được thư nào từ trường.", "Dạ sếp, em đã soạn nháp. Nháp chưa gửi được khi sếp chưa duyệt.", "Tỳ hư là chức năng tỳ suy giảm."))
            assertNull(b, TrangThaiViec.nhan(viec(b), 0))
        assertNull("có tệp kết quả là đã làm", TrangThaiViec.nhan(viec("Em chưa gửi được thư.", """["a.docx"]"""), 0))
        assertEquals("✕ Nhắn Zalo", buocJob(viec("Em chưa gửi được.")))
        assertEquals("✓ Nhắn Zalo", buocJob(viec("Em đã gửi.")))
    }
}
