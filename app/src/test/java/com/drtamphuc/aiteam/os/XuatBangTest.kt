package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.util.Docx
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Câu trả lời chép từ ChatGPT/Claude thường có bảng Markdown: xuất Word phải ra bảng thật, không ra dấu |. */
class XuatBangTest {
    @Test fun wordCoBangThat() {
        val x = Docx.body("## So sánh\n| Mục | Phong hàn |\n|---|:---:|\n| Sốt | **nhẹ** |\nHết.")
        assertTrue(x.contains("<w:tbl>"))
        assertTrue(x.split("<w:tr>").size == 3)
        assertFalse(x.contains("|"))
        assertFalse(x.contains("---"))
    }
}
