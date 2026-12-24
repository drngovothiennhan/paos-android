package com.drtamphuc.aiteam.os

import android.app.Application
import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.NotifListener
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class NotifHubTest {

    @Test
    fun gomDocQuyen_luuVaDocTrangThaiChinhXac() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        NotifListener.datGomDocQuyen(ctx, false)
        assertFalse(NotifListener.gomDocQuyen(ctx))
        NotifListener.datGomDocQuyen(ctx, true)
        assertTrue(NotifListener.gomDocQuyen(ctx))
        NotifListener.datGomDocQuyen(ctx, false)
        assertFalse(NotifListener.gomDocQuyen(ctx))
    }

    @Test
    fun nenAnThongBaoGoc_anAppNgoaiNhungGiuCuocGoiBaoThucHeThongVaPaos() {
        val self = "com.drtamphuc.aiteam"
        // App thường (Zalo, Gmail, Facebook, Shopee): ĐƯỢC ẩn bản gốc khi bật Gom độc quyền
        assertTrue(NotifListener.nenAnThongBaoGoc("com.zing.zalo", Notification.CATEGORY_MESSAGE, false, true, self))
        assertTrue(NotifListener.nenAnThongBaoGoc("com.google.android.gm", Notification.CATEGORY_EMAIL, false, true, self))
        assertTrue(NotifListener.nenAnThongBaoGoc("com.facebook.orca", Notification.CATEGORY_MESSAGE, false, true, self))
        assertTrue(NotifListener.nenAnThongBaoGoc("com.shopee.vn", null, false, true, self))

        // Bảo vệ an toàn cứng: KHÔNG BAO GIỜ ẩn
        assertFalse(NotifListener.nenAnThongBaoGoc(self, null, false, true, self)) // chính PAOS
        assertFalse(NotifListener.nenAnThongBaoGoc("com.zing.zalo", Notification.CATEGORY_CALL, false, true, self)) // cuộc gọi Zalo
        assertFalse(NotifListener.nenAnThongBaoGoc("com.android.deskclock", Notification.CATEGORY_ALARM, false, true, self)) // báo thức
        assertFalse(NotifListener.nenAnThongBaoGoc("com.google.android.apps.maps", Notification.CATEGORY_NAVIGATION, true, false, self)) // đang dẫn đường
        assertFalse(NotifListener.nenAnThongBaoGoc("com.zing.zalo", Notification.CATEGORY_MESSAGE, true, true, self)) // đang chạy ongoing
        assertFalse(NotifListener.nenAnThongBaoGoc("com.android.systemui", null, false, true, self)) // hệ thống
    }
}
