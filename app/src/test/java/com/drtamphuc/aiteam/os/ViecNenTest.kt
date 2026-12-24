package com.drtamphuc.aiteam.os

import android.app.NotificationManager
import com.drtamphuc.aiteam.os.nen.ViecNen
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** AI chạy nền (15/12): rời màn vẫn trả lời tiếp; đang xem thì không báo, không xem thì báo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ViecNenTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val tb get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private fun chay() = shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun quyen() = shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

    @Test fun khongXemThiBaoKhiXong() {
        quyen()
        val cho = CompletableDeferred<Boolean>()
        ViecNen.chay(ctx, "k1", "tro_ly", "Tâm chủ gì?", Screen.ASSISTANT) { cho.await() }
        chay()
        assertTrue(ViecNen.dang("k1"))
        assertTrue(tb.allNotifications.isEmpty())
        cho.complete(true); chay()
        assertFalse(ViecNen.dang("k1"))
        val n = tb.allNotifications.single()
        assertEquals("PAOS đã trả lời", n.extras.getString("android.title"))
        assertEquals("Tâm chủ gì?", n.extras.getCharSequence("android.text").toString())
    }

    @Test fun dangXemThiKhongBao() {
        quyen()
        ViecNen.xem("tro_ly")
        ViecNen.chay(ctx, "k2", "tro_ly", "câu", Screen.ASSISTANT) { true }
        chay()
        assertTrue(tb.allNotifications.isEmpty())
        ViecNen.roi("tro_ly")
    }

    @Test fun loiThiBaoChuaTraLoiDuocVaKhongGoiTrung() {
        quyen()
        var lan = 0
        val cho = CompletableDeferred<Boolean>()
        ViecNen.chay(ctx, "k3", "bai", "Giảng lại", Screen.LESSON) { lan++; cho.await() }
        ViecNen.chay(ctx, "k3", "bai", "Giảng lại", Screen.LESSON) { lan++; true }
        chay(); cho.complete(false); chay()
        assertEquals(1, lan)
        assertEquals("AI chưa trả lời được", tb.allNotifications.single().extras.getString("android.title"))
    }

    @Test fun noiKhacDaBaoThiKhongBaoLan2() {
        quyen()
        ViecNen.chay(ctx, "k5", "tro_ly", "việc máy chủ", Screen.ASSISTANT) { null }
        chay()
        assertFalse(ViecNen.dang("k5"))
        assertTrue(tb.allNotifications.isEmpty())
    }

    @Test fun bamDungThiKhongBao() {
        quyen()
        val job = ViecNen.chay(ctx, "k4", "tro_ly", "câu", Screen.ASSISTANT) { CompletableDeferred<Boolean>().await() }
        chay(); job.cancel(); chay()
        assertFalse(ViecNen.dang("k4"))
        assertTrue(tb.allNotifications.isEmpty())
    }
}
