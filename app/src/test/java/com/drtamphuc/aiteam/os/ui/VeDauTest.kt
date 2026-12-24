package com.drtamphuc.aiteam.os.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import android.app.Application
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Ca thật 21/12: chạm 2 lần ô thanh dưới lúc được lúc không — màn dựng sau lần yêu cầu vẫn phải biết để cuộn về đầu. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class VeDauTest {
    @Test fun yeuCauConHieuLucTrongMotRuoiGiayRoiHet() {
        val truoc = VeDau.dem
        VeDau.yeuCau()
        assertEquals(truoc + 1, VeDau.dem)
        assertTrue(VeDau.vuaYeuCau())
        ShadowSystemClock.advanceBy(Duration.ofMillis(1000))
        assertTrue("màn gốc dựng chậm sau chuyển cảnh vẫn cuộn", VeDau.vuaYeuCau())
        ShadowSystemClock.advanceBy(Duration.ofMillis(800))
        assertFalse("mở màn bình thường về sau thì không tự cuộn", VeDau.vuaYeuCau())
    }
}
