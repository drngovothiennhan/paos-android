package com.drtamphuc.aiteam.os.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 21/12: thẻ Briefing không được giữ mãi việc đã xong; sếp ẩn được từng dòng. */
class BriefingAnTest {
    private val now = 1_800_000_000_000L
    private val gio = 3600_000L

    @Test fun viecXongQua3GioThiKhongHien() =
        assertNull(chonVuaXong(listOf(ViecXong("a", "Soạn kế hoạch", now - 4 * gio)), now, emptySet()))

    @Test fun viecVuaXongThiHienViecMoiNhat() =
        assertEquals("b", chonVuaXong(listOf(ViecXong("a", "Cũ", now - 2 * gio), ViecXong("b", "Mới", now - 10 * 60_000)), now, emptySet())?.id)

    @Test fun viecDaAnThiBoQuaLayViecKe() =
        assertEquals("a", chonVuaXong(listOf(ViecXong("a", "Cũ", now - 2 * gio), ViecXong("b", "Mới", now - 60_000)), now, setOf("b"))?.id)

    @Test fun khongCoGioXongThiKhongHien() =
        assertNull(chonVuaXong(listOf(ViecXong("a", "Không rõ giờ", 0L)), now, emptySet()))

    @Test fun dongAiKhongConKhiKhongCoViecVuaXong() =
        assertEquals(emptyList<DongTriage>(), briefingTriage(0, null, null, 0, null))
}
