package com.drtamphuc.aiteam.os

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LienKetTest {
    @Test fun chiNhanMayChuDuocTin() {
        listOf("https://ai.drtamphuc.com", "https://ai.drtamphuc.com/?text=a%20b", "https://drtamphuc.com/x").forEach { assertTrue(it, LienKet.tinCay(it)) }
        listOf(null, "", "http://ai.drtamphuc.com", "https://evil.com", "https://drtamphuc.com.evil.com", "https://evildrtamphuc.com",
            "https://ai.drtamphuc.com@evil.com", "https://evil.com\\@ai.drtamphuc.com", "http://127.0.0.1:8000", "javascript:alert(1)", "file:///sdcard/a.html")
            .forEach { assertFalse(it.toString(), LienKet.tinCay(it)) }
        assertTrue(LienKet.ghepDuoc(null))
        assertFalse(LienKet.ghepDuoc("https://evil.com"))
    }
}
