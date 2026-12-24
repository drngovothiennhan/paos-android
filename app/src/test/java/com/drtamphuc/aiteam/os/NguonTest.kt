package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Nguon
import org.junit.Assert.assertEquals
import org.junit.Test

class NguonTest {
    @Test fun gomVeCuoiVaKhongLap() {
        val vao = """- **Chủ trị:** Đau mắt đỏ [y2-hk2-thuc-vat-duoc.md].
- **Phân bố:** Phế, Can
[y2-hk3-thuoc-1.md]
- Lặp lại [y2-hk2-thuc-vat-duoc.md] ở giữa câu [Sinh Lý 1 — Tuyến giáp (Y1-HK2)]."""
        assertEquals("""- **Chủ trị:** Đau mắt đỏ.
- **Phân bố:** Phế, Can
- Lặp lại ở giữa câu.

**Nguồn:**
- [y2 hk2 thuc vat duoc]
- [y2 hk3 thuoc 1]
- [Sinh Lý 1 — Tuyến giáp (Y1-HK2)]""", Nguon.gom(vao))
    }

    @Test fun ngoacKhacGiuNguyen() {
        val s = "Nồng độ [H+] tăng, xem [1] và [bài giảng](https://a.vn/x.pdf)."
        assertEquals(s, Nguon.gom(s))
    }
}
