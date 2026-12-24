package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.congdong.KhoCapNhat
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class KhoCapNhatTest {
    @Test fun chiLayGoiMoi() {
        val dm = JSONObject("""{"goi":[{"id":"a","ten":"A","phienBan":"1"},{"id":"b","ten":"B","phienBan":"2"},{"id":"../x","phienBan":"1"}]}""")
        assertEquals(listOf("b"), KhoCapNhat.canTai(dm, mapOf("a" to "1", "b" to "1")).map { it.id })
    }
}
