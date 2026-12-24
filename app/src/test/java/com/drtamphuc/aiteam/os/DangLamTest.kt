package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.gomViec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Việc giao từ Trợ lý phải còn theo dõi được ở Việc PAOS khi đã sang cuộc trò chuyện khác (sếp báo 24/12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DangLamTest {
    private val nay = 1_800_000_000_000L
    private fun viec(id: String, thread: String, tt: String, phut: Int, nguon: String = "", lenh: String = "Soạn kế hoạch $id") = JSONObject().put("id", id).put("thread", thread).put("status", tt)
        .put("createdAt", nay - phut * 60_000L).put("nguon", nguon).put("command", lenh).put("phase", if (tt == "running") "Đang viết tệp Word" else "").put("trangThai", "")
        .apply { if (tt == "done") put("finishedAt", nay - phut * 60_000L) }

    @Test fun viecTroLyDangChayLuonThay() {
        val ds = gomViec(listOf(viec("a", "a", "done", 5), viec("b", "b", "running", 3, "tro-ly"), viec("c", "c", "running", 0, "tro-ly")), nay)
        assertEquals(listOf("c", "b", "a"), ds.map { it.id }); assertTrue(ds[1].dangMo && ds[1].troLy)
        assertEquals("Đang viết tệp Word  ·  3 phút  ·  từ Trợ lý", ds[1].dongDangLam(nay)); assertTrue(ds[0].dongDangLam(nay).contains("vừa bắt đầu"))
    }
    @Test fun viecTroLyXongGiuMotGioRoiThoi() {
        val ds = gomViec(listOf(viec("a", "a", "done", 20, "tro-ly"), viec("b", "b", "done", 90, "tro-ly"), viec("c", "c", "done", 90)), nay)
        assertEquals(listOf("a", "c"), ds.map { it.id })
    }
    @Test fun viecTroLyRaTepHoacLamLauGiuBayNgay() {
        val tep = viec("tep", "tep", "done", 300, "tro-ly").put("files", org.json.JSONArray().put("ke-hoach.docx"))
        val lau = viec("lau", "lau", "done", 200, "tro-ly").put("createdAt", nay - 201 * 60_000L)
        val cu = viec("cu", "cu", "done", 8 * 1440, "tro-ly").put("files", org.json.JSONArray().put("cu.docx"))
        assertEquals(listOf("lau", "tep"), gomViec(listOf(tep, lau, cu, viec("vat", "vat", "done", 90, "tro-ly")), nay).map { it.id })
    }
    @Test fun cuocNhieuCauLayTenCauDangLam() {
        val ds = gomViec(listOf(viec("a", "x", "done", 9, "tro-ly", "Chào em"), viec("b", "x", "running", 1, "tro-ly", "Làm bảng chi tiêu tháng 12")), nay)
        assertEquals(1, ds.size); assertTrue(ds[0].title, ds[0].title.contains("bảng chi tiêu"))
    }
    @Test fun baiMayTuChamKhongHien() = assertEquals(listOf("a"), gomViec(listOf(viec("a", "a", "done", 5), viec("b", "b", "running", 1, "", "Chấm bài cho AI trên máy. Với từng bài: ĐỀ là lời người dùng nhờ")), nay).map { it.id })

    /** Như hộp thư: việc mới xong thì đậm, mở xem thì thường, có thêm kết quả thì đậm lại; việc cũ trước khi có tính năng không đậm. */
    @Test fun chuaXemDamXemRoiThuong() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>(); val D = com.drtamphuc.aiteam.os.ui.DaXemViec
        val gio = System.currentTimeMillis()
        fun dong(luc: Long, tt: String = "done") = com.drtamphuc.aiteam.os.ui.ThreadRow("v1", "Soạn đề", tt, luc, 1)
        assertTrue(!D.chua(c, dong(gio - 5_000)))
        assertTrue(D.chua(c, dong(gio + 60_000))); assertTrue("đang chạy thì chưa có gì để xem", !D.chua(c, dong(gio + 60_000, "running")))
        D.xem(c, dong(gio + 60_000)); assertTrue(!D.chua(c, dong(gio + 60_000)))
        assertTrue("có kết quả mới", D.chua(c, dong(gio + 120_000)))
    }

    /** Viên nổi báo "đang làm" bao nhiêu thì mở Việc PAOS phải thấy bấy nhiêu. */
    @Test fun soTrenVienKhopVoiDanhSach() {
        val ds = listOf(viec("a", "a", "running", 1), viec("b", "b", "running", 1, "", "Chấm bài cho AI trên máy. Với từng bài: ĐỀ là"), viec("c", "c", "done", 2), viec("d", "d", "queued", 1))
        assertEquals(2, VienNoi.demThay(ds)); assertEquals(gomViec(ds, nay).count { it.dangMo }, VienNoi.demThay(ds))
    }

    @Test fun buocDangLamKhongKeTenAi() {
        val p = com.drtamphuc.aiteam.os.data.TrangThaiViec::pha
        assertEquals("Đang xử lý…", p("ChatGPT đang xử lý…")); assertEquals("Đang phân tích đề", p("DeepSeek V4.1 Flash đang phân tích đề")); assertEquals("Đang viết tệp Word", p("Đang viết tệp Word")); assertEquals("", p("null"))
        assertTrue(com.drtamphuc.aiteam.os.data.TrangThaiViec.tinNoiBo("Chờ duyệt: Chấm bài cho AI trên máy")); assertTrue(!com.drtamphuc.aiteam.os.data.TrangThaiViec.tinNoiBo("Xong: Chấm bài kiểm tra Y3"))
    }
    @Test fun bangVuaManKhiChiHoiRong() {
        val c = com.drtamphuc.aiteam.os.ui.coCot(listOf(80, 220, 220), 380); assertTrue(c.toString(), c.sum() in 370..380 && c[0] == 80)
        assertEquals(listOf(100, 100), com.drtamphuc.aiteam.os.ui.coCot(listOf(100, 100), 380)); assertEquals(List(6) { 200 }, com.drtamphuc.aiteam.os.ui.coCot(List(6) { 200 }, 380))
    }
}
