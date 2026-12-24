package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.ViecNhe
import com.drtamphuc.aiteam.os.ngay.ThoiQuen
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.app.Application

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ViecNheTest {
    data class T(val from: String, val title: String, val text: String, val time: Long)

    @Test fun xepGapTruocQuangCaoSau() {
        val ds = listOf(T("Shopee", "Flash sale 12.12", "Giảm giá 50%", 5), T("Gmail", "Phòng Giáo vụ", "Hạn chót nộp điểm thứ Sáu", 1),
            T("Facebook", "Lan đã thích ảnh", "", 4), T("Zalo", "Phạm Linh", "Khách chốt rồi anh", 3))
        val x = ViecNhe.xep(ds, emptyMap(), { it.from }, { it.title }, { it.text }, { it.time }).map { it.from }
        assertEquals("Gmail", x.first()); assertEquals("Shopee", x.last()); assertEquals("Zalo", x[1])
    }

    @Test fun tuongTacTruocBangTin() {
        // Ca thật 20/12: Zalo "vừa đăng video mới vào nhật ký" từng đứng đầu, trên bình luận/gắn thẻ ở Facebook.
        val ds = listOf(T("Zalo", "Zalo — Phúc Flowers vừa đăng video mới vào nhật ký", "", 9),
            T("Zalo", "Zalo — Bes Lài vừa đăng khoảnh khắc mới", "", 8),
            T("Facebook", "Đặng Nguyễn Hoàng", "đã gắn thẻ bạn và 7 người khác trong một bài viết", 7),
            T("Facebook", "Quang Trần", "đã bình luận về bài viết của bạn", 6),
            T("Zalo", "Phạm Linh", "Khách chốt rồi anh", 1))
        val x = ViecNhe.xep(ds, emptyMap(), { it.from }, { it.title }, { it.text }, { it.time }).map { it.title }
        assertEquals("Phạm Linh", x[0])
        assertEquals(setOf("Đặng Nguyễn Hoàng", "Quang Trần"), x.subList(1, 3).toSet())
        assertTrue(x.indexOf("Zalo — Bes Lài vừa đăng khoảnh khắc mới") >= 3)
        assertEquals("Phúc Flowers vừa đăng video mới vào nhật ký", ViecNhe.boNguonLap("Zalo", "Zalo — Phúc Flowers vừa đăng video mới vào nhật ký"))
        assertEquals("Lan", ViecNhe.boNguonLap("Zalo", "Lan"))
    }

    @Test fun thoiQuenBamNhieuDuocUuTien() {
        val ds = listOf(T("Facebook", "Nhóm YHCT có bài mới", "", 9), T("TikTok", "Video mới", "", 10))
        val x = ViecNhe.xep(ds, mapOf("Facebook" to 3), { it.from }, { it.title }, { it.text }, { it.time })
        assertEquals("Facebook", x.first().from)
    }

    @Test fun giaoVaKhoi() {
        assertTrue(ViecNhe.laGiao("  @@GIAO {\"ly\":\"soan_thao\"}")); assertFalse(ViecNhe.laGiao("Đã lưu ghi chú"))
        assertEquals("Việc đang mở:\n- nộp báo cáo (hạn 2026-12-21)\n- gọi thợ (không hạn)", ViecNhe.khoiViec(listOf("nộp báo cáo" to "2026-12-21T00:00", "gọi thợ" to "")))
        assertTrue(ViecNhe.hoiThongBao("xếp thông báo giúp tôi")); assertTrue(ViecNhe.hoiNhacViec("hôm nay việc gì làm trước")); assertTrue(ViecNhe.hoiThoiQuen("em biết thói quen của tôi chưa"))
    }

    @Test fun thoiQuenDemVaTomTat() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val nay = java.time.LocalDate.of(2026, 12, 20)
        repeat(3) { ThoiQuen.ghi(c, "man", "Ghi chú", nay, 8) }
        ThoiQuen.ghi(c, "bam", "Zalo", nay, 21)
        val j = ThoiQuen.duLieu(c, nay)
        val t = ThoiQuen.tomTat(j)
        assertTrue(t, t.contains("hay mở Ghi chú") && t.contains("8 giờ") && t.contains("Zalo"))
        assertEquals(3, ThoiQuen.trongSoNguon(j)["Zalo"])
        var gui: JSONObject? = null
        ThoiQuen.guiNeuDenHan(c, { gui = it }, nay); ThoiQuen.guiNeuDenHan(c, { gui = null }, nay)
        assertTrue(gui != null && gui!!.has("tomTat"))
        ThoiQuen.datBat(c, false); ThoiQuen.ghi(c, "man", "Việc", nay, 9)
        assertFalse(ThoiQuen.duLieu(c, nay).getJSONObject("man").has("Việc"))
    }

    @Test fun rutGonKhongCutChu() {
        assertEquals("Hơn 2 bình luận đang chờ…", ViecNhe.rutGon("Hơn 2 bình luận đang chờ bạn trả lời", 28))
        assertEquals("ngắn", ViecNhe.rutGon("ngắn", 90))
        assertEquals("mai", ViecNhe.hanDep("2026-12-21", java.time.LocalDate.of(2026, 12, 20)))
    }

    @Test fun baoCaoTuanTraTrenMay() {
        assertTrue(ViecNhe.laHoiBaoCaoTuan("tuan nay anh lam duoc gi"))
        assertTrue(ViecNhe.laHoiBaoCaoTuan("Tuần này anh làm được gì"))
        assertTrue(ViecNhe.laHoiBaoCaoTuan("báo cáo tuần này thế nào"))
        assertFalse(ViecNhe.laHoiBaoCaoTuan("lịch tuần này thế nào"))
        assertFalse(ViecNhe.laHoiBaoCaoTuan("soạn báo cáo tuần này gửi trưởng khoa"))
    }

    /** 24/12: "tin mới hôm nay" là hỏi thời sự, không phải thông báo trên máy. */
    @Test fun tinMoiHomNayLaThoiSu() {
        assertTrue(!ViecNhe.hoiThongBao("tin moi hom nay")); assertTrue(!ViecNhe.hoiThongBao("tin mới nhất")); assertTrue(ViecNhe.hoiThongBao("có tin nhắn mới không")); assertTrue(ViecNhe.hoiThongBao("có tin mới không"))
    }
    @Test fun chuSachKhongConDauDanVaCongThuc() {
        val s = com.drtamphuc.aiteam.os.ui.sachChu("Thải ra khí carbon dioxide (\$CO_2\$) [tài liệu người dùng].\nGiá \$5 và \$10 [1]")
        org.junit.Assert.assertEquals("Thải ra khí carbon dioxide (CO₂).\nGiá \$5 và \$10 [1]", s)
        org.junit.Assert.assertEquals("C₆H₁₂O₆ + 6O₂ → 6CO₂", com.drtamphuc.aiteam.os.ui.sachChu("\$C_6H_{12}O_6 + 6O_2 \\rightarrow 6CO_2\$"))
    }
}
