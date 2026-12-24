package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.DongHoan
import org.junit.Assert.assertEquals
import org.junit.Test

class DongHoanTest {
    @Test fun rangThiLamNgay() {
        val d = DongHoan(); var n = 0
        d.yeuCau("a") { n++ }
        assertEquals(1, n)
    }

    @Test fun banThiDeDanhRoiLamKhiXong() {
        val d = DongHoan(); var n = 0
        d.bat(); d.bat()
        d.yeuCau("a") { n++ }; d.yeuCau("a") { n++ }
        assertEquals(0, n)
        d.xong(); assertEquals(0, n)
        d.xong(); assertEquals(1, n)
        d.xong(); assertEquals(1, n)
    }
}
