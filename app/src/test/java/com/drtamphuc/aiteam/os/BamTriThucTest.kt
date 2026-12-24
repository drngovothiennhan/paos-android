package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.BamTriThuc
import com.drtamphuc.aiteam.os.brain.TraMang
import org.junit.Assert.*
import org.junit.Test

class BamTriThucTest {
    @Test fun phanLoaiCau() {
        assertTrue(BamTriThuc.laCauHoiKienThuc("Hợp cốc có tác dụng gì"))
        assertFalse(BamTriThuc.laCauHoiKienThuc("xin chào"))
        assertFalse(BamTriThuc.laCauHoiKienThuc("mở app"))
    }
    @Test fun dongY() {
        assertTrue(BamTriThuc.dongYTraMang("Có."))
        assertTrue(BamTriThuc.dongYTraMang("đồng ý"))
        assertFalse(BamTriThuc.dongYTraMang("không"))
        assertFalse(BamTriThuc.dongYTraMang("hợp cốc là gì"))
    }
    @Test fun docKetQuaWiki() {
        val tim = """{"query":{"search":[{"title":"Nhân sâm"},{"title":"B"}]}}"""
        val r = TraMang.doc(tim) { "Nhân sâm là một loại cây thân thảo thuộc họ Ngũ gia bì, rễ dùng làm thuốc bổ." }
        assertTrue(r!!.startsWith("[Wikipedia: Nhân sâm]"))
        assertNull(TraMang.doc("""{"query":{"search":[]}}""") { null })
    }
    @Test fun trichCauCuaGoi() {
        val tl = "[goi-yhct] Hợp cốc là huyệt thuộc kinh Đại trường, nằm ở mu bàn tay. Huyệt dùng chữa đau đầu và đau răng. Bài thuốc khác không liên quan gì ở đây."
        val r = BamTriThuc.trichCau("Hợp cốc là huyệt gì", tl)
        assertTrue(r.contains("Hợp cốc là huyệt") && r.contains("[goi-yhct]"))
        assertEquals("", BamTriThuc.trichCau("Bitcoin là gì", tl))
        assertTrue(BamTriThuc.laCauHoiRo("Hợp cốc là gì"))
    }
}
