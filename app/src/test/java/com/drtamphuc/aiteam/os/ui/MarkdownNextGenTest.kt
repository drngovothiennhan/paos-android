package com.drtamphuc.aiteam.os.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownNextGenTest {
    @Test
    fun `bang co tieu de thanh mot khoi Table, cot deu nhau`() {
        val md = "Bảng liều:\n| Vị | Liều | Ghi chú |\n| --- | :---: | --- |\n| Đương quy | 10g |\n| Hoàng kỳ | 12g | sao |\nHết."
        val b = parseMarkdown(md)
        assertEquals(3, b.size)
        val t = b[1] as MdBlock.Table
        assertEquals(listOf("Vị", "Liều", "Ghi chú"), t.header)
        assertEquals(2, t.rows.size)
        assertEquals(listOf("Đương quy", "10g", ""), t.rows[0])
        assertTrue(b[2] is MdBlock.Paragraph)
    }

    @Test
    fun `bang khong co dong ke thi khong co tieu de`() {
        val t = parseMarkdown("| a | b |\n| c | d |").single() as MdBlock.Table
        assertTrue(t.header.isEmpty())
        assertEquals(2, t.rows.size)
    }

    @Test
    fun `hai bang cach nhau doan van la hai khoi`() {
        val b = parseMarkdown("| a | b |\n|---|---|\n| 1 | 2 |\n\nxen giữa\n| c | d |\n|---|---|\n| 3 | 4 |")
        assertEquals(3, b.count { it is MdBlock.Table } + b.count { it is MdBlock.Paragraph })
        assertEquals(2, b.count { it is MdBlock.Table })
    }

    @Test
    fun `chip trich dan va link khong lan nhau`() {
        val s = buildInlineMarkdown("Theo [Dược điển VN V], xem [trang](https://x.vn).", Color.Gray, Color.Red, Color.Blue).text
        assertTrue(s.contains("Dược điển VN V"))
        assertFalse(s.contains("["))
        assertFalse(s.contains("https://"))
        assertTrue(s.contains("trang"))
        assertTrue(laNhanTrichDan("1"))
        assertFalse(laNhanTrichDan("x"))
        assertFalse(laNhanTrichDan(" "))
    }

    @Test
    fun `the ket qua chi cho noi dung co cau truc`() {
        val vi = "## Nhân sâm\n- Tính vị: ngọt, hơi đắng\n- Quy kinh: Tỳ, Phế\n- Công năng: đại bổ nguyên khí"
        assertEquals("Dược liệu · YHCT", loaiTheKetQua(vi))
        val cv = "# CÔNG VĂN\nKính gửi: Trạm Y tế\nNội dung: đề nghị...\n- Ý 1"
        assertEquals("Văn bản hành chính", loaiTheKetQua(cv))
        assertNull(loaiTheKetQua("Bây giờ là 17:07 ngày 20/12/2026."))
        assertNull(loaiTheKetQua("công năng của nút này là gửi"))
    }

    @Test
    fun `doc to bo dong ke bang`() {
        val s = stripMarkdownForSpeech("| Vị | Liều |\n| --- | --- |\n| Quy | 10g |")
        assertFalse(s.contains("---"))
        assertTrue(s.contains("Quy"))
    }

    // 21/12 (ca A1 bản 157): thư nháp dạng "> …" hiện cả dấu ">" thô.
    @org.junit.Test fun trichDanKhongLoDauLonHon() {
        val b = parseMarkdown("Bản ngắn:\n> Kính gửi các anh chị,\n>\n> Trân trọng.\nHết.")
        val q = b.filterIsInstance<MdBlock.Quote>()
        org.junit.Assert.assertEquals(1, q.size)
        org.junit.Assert.assertEquals("Kính gửi các anh chị,\n\nTrân trọng.", q[0].text)
        org.junit.Assert.assertFalse(b.filterIsInstance<MdBlock.Paragraph>().any { it.text.contains(">") })
    }
}
