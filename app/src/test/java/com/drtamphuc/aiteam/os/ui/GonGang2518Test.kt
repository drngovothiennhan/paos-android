package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.ngay.LichTrung
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Chữ hiện ra cho người dùng: không lộ tên tệp thô, đường dẫn, lời dặn máy hay lời nhắc lặp nhiều dòng. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class GonGang2518Test {
    @Test fun tenTepDeDoc() {
        assertEquals("Kế hoạch ôn thi Nội cơ sở II 3 ngày", tenTepDoc("Ke_hoach_on_thi_Noi_co_so_II_3_ngay.docx"))
        assertEquals("Ngoại cơ sở II hệ thống hoá 23/12/2026", tenTepDoc("ngoai-co-so-ii-he-thong-hoa-2026-12-23.md")); assertEquals("Họp online", tenTepDoc("hop-online-hmx3k2p9a.mp3")); assertEquals("Bài giảng", tenNhomTaiLieu("bai-giang"))
        assertEquals("Báo cáo.docx", tenTepDoc("Báo cáo.docx")); assertEquals(".env", tenTepDoc(".env"))
    }

    @Test fun theGhiChuKhongLoDuongDan() {
        val t = GhiChuNhanh.xemTruoc("# Buổi học\n- Thời gian: 13:00\n- Âm thanh: [phien-1.m4a](am-thanh/phien-1.m4a)\n- Liên kết: https://teams.microsoft.com/l/abc\n\n## Tóm tắt\nViêm ruột thừa, xem [bài](https://x.vn/a)")
        for (x in listOf("m4a", "http", "](", "Âm thanh")) assertFalse(x, x in t)
        assertTrue("Tóm tắt" in t && "Viêm ruột thừa, xem bài" in t)
        assertEquals("Mua sữa", GhiChuNhanh.xemTruoc("Mua sữa")); assertTrue(GhiChuNhanh.xemTruoc("https://x.vn").isNotBlank())
    }

    @Test fun viecKhongLoLoiDanMay() {
        assertEquals("Tra cứu: Tam giác gan mật là gì", LichTrung.tenViec("[Tra cứu nhanh khi học — Ngoại cơ sở II, đang xem trang 1, trả lời ngắn 3–6 dòng] Tam giác gan mật là gì"))
    }

    @Test fun nhacNhieuGioGopMotDong() {
        fun o(id: String, g: String, chu: String, bat: Boolean = true) = JSONObject().put("id", id).put("time", g).put("repeat", "daily").put("kind", "nhac").put("text", chu).put("on", bat).put("enabled", bat)
        val ds = TuChay.doc(JSONArray(listOf(o("1", "19:00", "Uống nước"), o("2", "09:00", "Uống nước"), o("3", "07:00", "Đọc sách"))))
        val g = TuChay.gop(ds); assertEquals(2, g.size); assertEquals(listOf("09:00", "19:00"), g.first { it.size == 2 }.map { it.gio })
    }
}
