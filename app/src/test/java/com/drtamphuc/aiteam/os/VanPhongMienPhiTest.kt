package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.OfficeSuite
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipFile

/** Kiểm nghiệm tích hợp Văn phòng miễn phí: tạo thật .docx/.xlsx hợp lệ và danh sách app miễn phí. */
class VanPhongMienPhiTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun taoCungTenKhongGhiDeBanDaNhap() {
        val dir = tmp.newFolder("trung")
        for (ext in listOf("docx", "xlsx")) {
            val original = OfficeSuite.taoTaiLieu(dir, "Ban", ext, "Cũ")
            val before = original.readBytes()
            val other = OfficeSuite.taoTaiLieu(dir, "Ban", ext, "Mới")
            org.junit.Assert.assertEquals("Ban (1).$ext", other.name)
            org.junit.Assert.assertArrayEquals(before, original.readBytes())
            assertTrue(other.length() > 0)
        }
    }

    @Test fun taoDocxVaXlsxHopLeTrenMay() {
        val dir = tmp.newFolder("docs")
        val docx = OfficeSuite.taoTaiLieu(dir, "Bao_cao_YHCT", "docx", OfficeSuite.MAU_ND30)
        assertTrue(docx.exists() && docx.name.endsWith(".docx") && docx.length() > 500)
        ZipFile(docx).use { z ->
            assertTrue(z.getEntry("word/document.xml") != null)
        }

        val xlsx = OfficeSuite.taoTaiLieu(dir, "Ke_hoach", "xlsx", OfficeSuite.MAU_BANG_TINH)
        assertTrue(xlsx.exists() && xlsx.name.endsWith(".xlsx") && xlsx.length() > 500)
        ZipFile(xlsx).use { z ->
            assertTrue(z.getEntry("xl/workbook.xml") != null)
        }
    }

    @Test fun chiMoSuaNhanhVoiDinhDangHoTro() {
        for (name in listOf("Mau.DOCX", "Bang.xlsx", "Bai.pptx"))
            org.junit.Assert.assertTrue(com.drtamphuc.aiteam.os.ui.suaDuocTrongPaos(name))
        for (name in listOf("Mau.doc", "Bang.xls", "Bai.odt", "TaiLieu.pdf"))
            org.junit.Assert.assertFalse(com.drtamphuc.aiteam.os.ui.suaDuocTrongPaos(name))
    }

    @Test fun danhSachAppMienPhiCoCollaboraVaOnlyOffice() {
        val pkgs = OfficeSuite.FREE_APPS.map { it.pkg }
        assertTrue(pkgs.contains("com.collabora.libreoffice"))
        assertTrue(pkgs.contains("com.onlyoffice.documents"))
    }

    /** Hộp tạo tài liệu: người dùng chỉ gõ tiêu đề và tên cột, không cần biết ký hiệu Markdown. */
    @org.junit.Test fun taoTuTieuDeVaTenCot() {
        org.junit.Assert.assertEquals("# Bài nhóm\n\nNội dung", com.drtamphuc.aiteam.os.ui.OfficeSuite.vanBan("Bài nhóm", "Nội dung"))
        org.junit.Assert.assertTrue(com.drtamphuc.aiteam.os.ui.OfficeSuite.vanBan("X", "# Sẵn đề mục").startsWith("# Sẵn"))
        val b = com.drtamphuc.aiteam.os.ui.OfficeSuite.bangTheoCot("Tên, Điểm").lines()
        org.junit.Assert.assertEquals("| STT | Tên | Điểm |", b[0])
        org.junit.Assert.assertEquals("| 1 | | |", b[2])
    }
}
