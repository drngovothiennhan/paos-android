package com.drtamphuc.aiteam.os.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TamThoaiTest {
    @Test
    fun `mau qua cau doi theo trang thai, nghe uu tien hon doc`() {
        assertEquals(Color(0xFFFF9F68), mauQuaCau(dangNghe = true, dangDoc = true)[0])
        assertEquals(Color(0xFF41E0C0), mauQuaCau(dangNghe = false, dangDoc = true)[0])
        assertNotEquals(mauQuaCau(false, false)[0], mauQuaCau(false, true)[0])
    }
}
