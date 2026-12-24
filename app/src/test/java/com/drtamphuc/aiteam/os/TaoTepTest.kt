package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.TaoTep
import com.drtamphuc.aiteam.os.ai.TaoTep.Loai
import com.drtamphuc.aiteam.os.brain.BanDoTinhNang
import com.drtamphuc.aiteam.os.util.Pptx
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TaoTepTest {
    @Test fun excelTienCoDauNghin() {
        val f = com.drtamphuc.aiteam.os.util.Xlsx.ghi("| Khoản chi | Số tiền (VNĐ) | Năm |\n|---|---|---|\n| Xăng | 1250000 | 2026 |", File("build/thu-tep-so.xlsx"))
        val chu = java.util.zip.ZipFile(f).use { z -> z.getInputStream(z.getEntry("xl/worksheets/sheet1.xml")).reader().readText() }
        assertTrue(chu, "r=\"B2\" s=\"3\"><v>1250000" in chu && "r=\"C2\" s=\"1\"><v>2026" in chu)
        val d = com.drtamphuc.aiteam.os.util.DocTaiLieu
        assertEquals("1.250.000", d.so("1250000", "#,##0")); assertEquals("-30.000,5", d.so("-30000.5", "#,##0")); assertEquals("999", d.so("999", "#,##0")); assertEquals("1250000", d.so("1250000", ""))
    }
    private val thu = File("build/thu-tep").apply { deleteRecursively(); mkdirs() }

    @Test fun nhanDungLoai() {
        mapOf("tạo file word đơn xin nghỉ phép 1 ngày" to Loai.WORD, "Soạn giúp mình đơn xin nghỉ học" to Loai.WORD, "viết báo cáo thực tập" to Loai.WORD,
            "lập bảng excel chi tiêu tháng này" to Loai.EXCEL, "làm slide về tăng huyết áp" to Loai.CHIEU, "tạo bài thuyết trình powerpoint 5 trang" to Loai.CHIEU,
            "cách làm slide đẹp" to null, "word là gì" to null, "viết tin nhắn xin lỗi bạn" to null, "hôm nay có gì" to null).forEach { (c, l) -> assertEquals(c, l, TaoTep.loai(c)) }
    }

    @Test fun suaTiepBangLoi() {
        val t = "tren-may/Chi tiêu.xlsx"
        assertTrue(TaoTep.yeuCau("thêm cột ghi chú thu chi", emptyList(), null) == null)
        assertTrue(TaoTep.yeuCau("thêm cột người trả", emptyList(), t)!!.suaTepTruoc)
        assertNull(TaoTep.yeuCau("thêm việc mua giấy in", emptyList(), t))
        assertNull(TaoTep.yeuCau("hôm nay trời đẹp", emptyList(), t))
        assertEquals(Loai.WORD, TaoTep.yeuCau("sửa ngày thành 24/12", listOf("don.docx"), null)!!.loai)
    }

    @Test fun ghiBaLoai() {
        val w = TaoTep.ghi(thu, thu, Loai.WORD, "TÊN: Đơn xin nghỉ\n# ĐƠN XIN NGHỈ\nKính gửi: ……")
        val w2 = TaoTep.ghi(thu, thu, Loai.WORD, "TÊN: Đơn xin nghỉ\n# ĐƠN")
        assertEquals("Đơn xin nghỉ.docx", w.name); assertEquals("Đơn xin nghỉ (2).docx", w2.name)
        val x = TaoTep.ghi(thu, thu, Loai.EXCEL, "**TÊN: Chi tiêu**\n## Tháng 12\n| Ngày | Số tiền |\n|---|---|\n| 1/12 | 50000 |")
        assertTrue(x.length() > 500)
        val p = TaoTep.ghi(thu, thu, Loai.CHIEU, "TÊN: Tăng huyết áp\n# Tăng huyết áp & điều trị\nBài giảng Y3\n" + (1..3).joinToString("\n") { i -> "## Phần $i\n" + (1..14).joinToString("\n") { "- Ý số $it: một câu tiếng Việt có dấu, đủ dài để xuống dòng khi chiếu lên màn hình lớp học" } })
        assertTrue(p.length() > 2000); assertTrue(Pptx.trang(TaoTep.nguon(thu, "tren-may/" + p.name)).size > 4)
        assertNotNull(TaoTep.tep(thu, "tren-may/" + p.name)); assertNull(TaoTep.tep(thu, "tren-may/../x")); assertNull(TaoTep.tep(thu, "ketqua/a.docx"))
        assertThrows(IllegalArgumentException::class.java) { TaoTep.ghi(thu, thu, Loai.EXCEL, "Mình không rõ") }
        println(TaoTep.loiXong(Loai.WORD, w)); println(TaoTep.loiXong(Loai.WORD, w, true))
    }

    @Test fun lichSuVanConTheTep() {
        val a = "Xong rồi.\n\ntren-may/Đơn xin nghỉ (2).docx"
        assertEquals(listOf("tren-may/Đơn xin nghỉ (2).docx"), com.drtamphuc.aiteam.os.ui.DinhKem.gopTepHienThi(emptyList(), a))
        assertEquals("Xong rồi.", com.drtamphuc.aiteam.os.ui.DinhKem.boDongTep(a))
    }

    @Test fun veNenTrangKhongDoiGiaoDien() {
        assertNull(BanDoTinhNang.traLoi("ve anh minh hoa la cam thao nen trang")?.lam)
        assertEquals("mode_sang", BanDoTinhNang.traLoi("đổi sang nền trắng")?.lam)
    }
}
