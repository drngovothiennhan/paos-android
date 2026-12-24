package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TomTatHoc
import com.drtamphuc.aiteam.os.ui.GhiChuNhanh
import com.drtamphuc.aiteam.os.util.Docx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class GhiChuTest {
    @Test fun phanLoaiVaThe() {
        assertEquals(GhiChuNhanh.Loai.HOP_ONLINE, GhiChuNhanh.loai("# Biên bản họp online: Giao ban"))
        assertEquals(GhiChuNhanh.Loai.BUOI_HOC, GhiChuNhanh.loai("# Họp: Buổi học: Nội kinh — 2026"))
        assertEquals(GhiChuNhanh.Loai.HOP, GhiChuNhanh.loai("# Họp: Giao ban"))
        assertEquals(GhiChuNhanh.Loai.GHI, GhiChuNhanh.loai("# Mua thuốc"))
        assertEquals(listOf("yhct", "on-thi"), GhiChuNhanh.the("# Tiêu đề\nÔn kinh lạc #YHCT #on-thi, xem http://a.b/#x"))
        val (con2, loi2) = GhiChuNhanh.tachLoiChep("# Biên bản họp online: X\n\n## Tóm tắt\n- A\n\n## Toàn văn lời chép\nNội dung dài")
        assertEquals("Nội dung dài", loi2); assertTrue(con2.contains("## Tóm tắt"))
    }

    @Test fun xoaTheGiuTieuDeVaCacTheKhac() {
        val t = "# Hồ sơ\n\nNội dung #yhct, còn #on-thi."
        val sau = GhiChuNhanh.xoaThe(t, "yhct")
        assertEquals("# Hồ sơ\n\nNội dung, còn #on-thi.", sau)
        assertEquals(listOf("on-thi"), GhiChuNhanh.the(sau))
    }

    @Test fun viecVaChuyen() {
        val t = "# A\n- [ ] Nộp báo cáo thứ 6\n- [x] Đã xong\n- [ ] Gọi khoa"
        assertEquals(listOf("Nộp báo cáo thứ 6", "Gọi khoa"), GhiChuNhanh.viec(t))
        assertEquals(listOf("Gọi khoa"), GhiChuNhanh.viec(GhiChuNhanh.danhDauDaChuyen(t, "Nộp báo cáo thứ 6")))
    }

    @Test fun tachLoiChepVaGanBocTach() {
        val t = "# Họp: X\n\nÝ\n\n## Lời chép\nabc dài\n\n## Tóm tắt buổi học\n- y"
        val (con, loi) = GhiChuNhanh.tachLoiChep(t)
        assertEquals("abc dài", loi); assertTrue(con.contains("## Tóm tắt buổi học")); assertFalse(con.contains("abc"))
        val g1 = GhiChuNhanh.ganBocTach(t, "## AI bóc tách\n### Ý lõi\n- một")
        assertTrue(g1.indexOf("## AI bóc tách") < g1.indexOf("## Lời chép"))
        val g2 = GhiChuNhanh.ganBocTach(g1, "## AI bóc tách\n### Ý lõi\n- hai")
        assertEquals(1, Regex("## AI bóc tách").findAll(g2).count()); assertTrue(g2.contains("- hai") && !g2.contains("- một"))
        assertEquals("# Mua sâm\n\nngày mai", GhiChuNhanh.taoGhiNhanh("Mua sâm\nngày mai"))
    }

    @Test fun tomTatGonVaDuDuLieu() {
        val md = "## Ý chính\n- Khí là gốc\n\n## Định nghĩa\nKhông có định nghĩa.\n\n## Câu hỏi ôn\n"
        assertEquals("## Ý chính\n- Khí là gốc", TomTatHoc.lamGon(md))
        val m = LessonStore.Meta("t", "Buổi học: CĐHA", 0L, null, emptyList(), "", null, null, false, listOf(LessonStore.GhiNhanh(18, 1, "dinhnghia", "")))
        assertFalse(TomTatHoc.duDuLieu(null, m, ""))
        assertTrue(TomTatHoc.duDuLieu("x".repeat(400), m, ""))
        assertTrue(TomTatHoc.loi(m, null, "").contains("Không mô tả tài liệu"))
    }

    @Test fun xuatWord() {
        val f = File.createTempFile("paos", ".docx")
        Docx.ghi("# Tiêu đề\n\n## Ý chính\n- **Khí** là *gốc* & <x>\n1. Câu một", f)
        ZipFile(f).use { z ->
            val doc = z.getInputStream(z.getEntry("word/document.xml")).bufferedReader().readText()
            assertTrue(doc.contains("w:val=\"Title\"") && doc.contains("Heading2") && doc.contains("<w:b/>") && doc.contains("&amp; &lt;x&gt;"))
            assertTrue(z.getEntry("word/styles.xml") != null && z.getEntry("[Content_Types].xml") != null)
        }
        assertEquals("Chan-doan-hinh-anh", Docx.tenTep("Chẩn đoán hình ảnh"))
        f.delete()
    }
}
