package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.DichMan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DichNoiTest {
    @Test fun banDichNoiRongTrenNenTrong() {
        val b = android.graphics.Bitmap.createBitmap(400, 100, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(-1)
        val o = android.graphics.Rect(20, 40, 120, 60); val kia = android.graphics.Rect(300, 40, 360, 60)
        assertEquals(-1, DichMan.nen(b, o)); assertTrue(DichMan.noiPhai(b, o, -1, listOf(o)) >= 360); assertTrue(DichMan.noiPhai(b, o, -1, listOf(o, kia)) in 260..284)
        for (y in 0 until 100) for (x in 200..210) b.setPixel(x, y, 0xff0000ff.toInt()); assertTrue(DichMan.noiPhai(b, o, -1, listOf(o)) < 202)
    }
}
