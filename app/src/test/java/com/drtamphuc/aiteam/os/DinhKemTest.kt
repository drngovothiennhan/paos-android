package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.DinhKem
import com.drtamphuc.aiteam.os.ui.DinhKem.Tep
import com.drtamphuc.aiteam.os.ui.danhSachTep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DinhKemTest {
    @Test fun tenNganGiuDuoiTep() {
        assertEquals("ten.pdf", DinhKem.tenNgan("ten.pdf"))
        val dai = "Báo cáo kiểm tra an toàn thực phẩm năm 2026 của trạm y tế.docx"
        val ngan = DinhKem.tenNgan(dai)
        assertTrue(ngan.length <= 28)
        assertTrue(ngan.endsWith("….docx") || ngan.endsWith("…docx"))
    }

    @Test fun ghepLenhLietKeTepTruocCauLenh() {
        val tep = listOf(Tep("a.jpg", "uploads/a.jpg"), Tep("b.pdf", "uploads/b.pdf"))
        assertEquals("📎 a.jpg\n📎 b.pdf\nTóm tắt giúp tôi", DinhKem.ghepLenh("Tóm tắt giúp tôi", tep))
        assertEquals("📎 a.jpg", DinhKem.ghepLenh("  ", listOf(tep[0])))
        assertEquals("không đổi", DinhKem.ghepLenh("không đổi", emptyList()))
    }

    @Test fun lenhMacDinhChiKhiCoTep() {
        assertEquals("", DinhKem.lenhMacDinh(emptyList()))
        assertTrue(DinhKem.lenhMacDinh(listOf(Tep("a.jpg", "uploads/a.jpg"))).isNotBlank())
    }

    @Test fun mangDuongDanDungThuTu() {
        val a = DinhKem.mangDuongDan(listOf(Tep("a", "uploads/a"), Tep("b", "uploads/b")))
        assertEquals(2, a.length())
        assertEquals("uploads/a", a.getString(0))
        assertEquals("uploads/b", a.getString(1))
    }

    @Test fun danhSachTepDocDuocMangTuJson() {
        val job = org.json.JSONObject("{\"attachments\":[\"uploads/a.jpg\",\"\"],\"files\":[\"ketqua/bao-cao.docx\"]}")
        assertEquals(listOf("uploads/a.jpg"), job.danhSachTep("attachments"))
        assertEquals(listOf("ketqua/bao-cao.docx"), job.danhSachTep("files"))
        assertTrue(job.danhSachTep("khong-co").isEmpty())
    }

    @Test fun nhanRaAnhTheoDuoiTep() {
        for (t in listOf("a.jpg", "A.JPEG", "b.png", "c.webp", "d.gif", "e.heic", "uploads/x.PNG")) assertTrue(t, DinhKem.laAnh(t))
        for (t in listOf("a.pdf", "b.docx", "anh", "c.png.exe", "")) assertTrue(t, !DinhKem.laAnh(t))
    }

    @Test fun sampleSizeGiamAnhLonVeVuaKhung() {
        assertEquals(1, DinhKem.tinhSampleSize(800, 600, 1024))
        assertEquals(4, DinhKem.tinhSampleSize(4000, 3000, 1024))
        assertEquals(8, DinhKem.tinhSampleSize(8000, 6000, 1024))
        assertEquals(1, DinhKem.tinhSampleSize(0, 0, 1024))
    }

    @Test fun tenAnhChupCoDuoiJpgVaKhongTrung() {
        val a = DinhKem.tenAnhChup(1_700_000_000_000L)
        val b = DinhKem.tenAnhChup(1_700_000_001_000L)
        assertTrue(a.endsWith(".jpg") && a.startsWith("anh-chup-"))
        assertTrue(a != b)
    }

    @Test fun tepDinhKemGiuUriCucBoMacDinhRong() {
        assertEquals(null, Tep("a.jpg", "uploads/a.jpg").uriCucBo)
        assertEquals("content://x/1", Tep("a.jpg", "uploads/a.jpg", "content://x/1").uriCucBo)
    }

    @Test fun nhanChipNoiRoTepChiOTrenMayVaGiuDuoiDai() {
        val ten = "Hồ sơ bệnh án phục hồi chức năng ngoại trú.docx"
        val local = DinhKem.nhanChip(Tep(ten, "", chu = "nội dung"))
        assertTrue(local.startsWith("🔒 Chỉ trên máy · "))
        assertTrue(local.endsWith("….docx") || local.endsWith("…docx"))
        assertTrue(DinhKem.nhanChip(Tep(ten, "uploads/x" )).startsWith("📎 "))
    }

    @Test fun phanLoaiTepChoViewer() {
        assertEquals("image/jpeg", DinhKem.mime("anh.JPG"))
        assertEquals("application/pdf", DinhKem.mime("a.pdf"))
        assertEquals("*/*", DinhKem.mime("khong-ro.zzzz"))
    }

    @Test fun trichTepTuMarkdownVaGopKhongTrung() {
        val md = "Đây ạ: ![Infographic](ketqua/Infographic%20AI.png) và [file](/f/ketqua/bao-cao.docx) và ![x](../bi-mat.png)"
        assertEquals(
            listOf("ketqua/Infographic AI.png", "ketqua/bao-cao.docx"),
            DinhKem.trichTepTuMarkdown(md),
        )
        assertEquals(
            listOf("ketqua/bao-cao.docx", "ketqua/Infographic AI.png"),
            DinhKem.gopTepHienThi(listOf("ketqua/bao-cao.docx"), md),
        )
    }

    @Test fun tenTepTranTrongCauTraLoiCungMoDuoc() {
        assertEquals(listOf("ketqua/Ke_hoach.docx", "ketqua/on/b.pdf"), DinhKem.trichTepTuMarkdown("File: `ketqua/Ke_hoach.docx`. Xem thêm ketqua/on/b.pdf, trong `ketqua/` và ketqua/../x.docx"))
    }

    /** 24/12: nhờ làm PowerPoint, câu trả lời kể tên AI, đường dẫn và kèm hai tệp nháp. */
    @Test fun cauTraLoiKhongKeChuyenNoiBo() {
        val a = "PowerPoint đã xong, đủ 3 slide.\n\nTệp: [ketqua/gung/Gung.pptx](ketqua/gung/Gung.pptx)\n\n**Phân công thực hiện:** ChatGPT soạn nội dung.\n- Copilot đối chiếu\n\n**Vấn đề tồn đọng:** Không có."
        assertEquals("PowerPoint đã xong, đủ 3 slide.", DinhKem.boDongTep(a))
        assertEquals("Còn việc:\n**Vấn đề tồn đọng:** thiếu số liệu quý 4", DinhKem.boDongTep("Còn việc:\n**Vấn đề tồn đọng:** thiếu số liệu quý 4"))
        assertEquals("Phân công trực khoa tuần này:\n- An thứ Hai", DinhKem.boDongTep("Phân công trực khoa tuần này:\n- An thứ Hai"))
        assertEquals(listOf("ketqua/gung/Gung.pptx"), DinhKem.gopTepHienThi(listOf("ketqua/gung/Gung.pptx", "ketqua/gung/noi-dung.md", "ketqua/gung/doi-chieu.md"), a))
        assertEquals(listOf("ketqua/noi-dung.md"), DinhKem.gopTepHienThi(listOf("ketqua/noi-dung.md"), "xong"))
    }
}
