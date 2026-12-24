package com.drtamphuc.aiteam.os

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.drtamphuc.aiteam.NotifListener
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Lỗi 22/12: gom độc quyền ẩn thông báo Zalo gốc rồi xoá luôn nút trả lời, bóng chat phải chép dán. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TraLoiBongTest {
    private val c: Context = RuntimeEnvironment.getApplication()

    private fun tin(id: Int, deoTay: Boolean = false): StatusBarNotification {
        val pi = PendingIntent.getBroadcast(c, id, Intent("thu.tra.loi.$id").setPackage(c.packageName), PendingIntent.FLAG_MUTABLE)
        val nut = Notification.Action.Builder(null, "Trả lời", pi).addRemoteInput(RemoteInput.Builder("noi_dung").build()).build()
        val b = Notification.Builder(c, "k").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Lan $id").setContentText("Chiều nay họp nhé")
        if (deoTay) b.extend(Notification.WearableExtender().addAction(nut)) else b.addAction(nut)
        return StatusBarNotification("com.zing.zalo", "com.zing.zalo", id, null, Process.myUid(), 0, 0, b.build(), Process.myUserHandle(), System.currentTimeMillis())
    }

    private fun guiDuoc(id: Int, deoTay: Boolean, lyDo: Int) {
        val dv = Robolectric.setupService(NotifListener::class.java)
        val t = tin(id, deoTay)
        dv.onNotificationPosted(t)
        dv.onNotificationRemoved(t, null, lyDo)
        assertTrue(NotifListener.coTraLoi(t.key)); assertTrue(NotifListener.traLoi(c, t.key, "Vâng ạ"))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val gui = shadowOf(c as android.app.Application).broadcastIntents.last { it.action == "thu.tra.loi.$id" }
        assertEquals("Vâng ạ", RemoteInput.getResultsFromIntent(gui).getCharSequence("noi_dung").toString())
    }

    @Test fun anThongBaoGocVanTraLoiDuoc() = guiDuoc(1, false, NotificationListenerService.REASON_LISTENER_CANCEL)
    @Test fun nutChiKhaiChoDongHo() = guiDuoc(2, true, NotificationListenerService.REASON_LISTENER_CANCEL)
    @Test fun nguoiDungXoaThiBoNut() {
        val dv = Robolectric.setupService(NotifListener::class.java); val t = tin(3)
        dv.onNotificationPosted(t); NotifListener.xoaTrenMay(t.key)
        assertFalse(NotifListener.traLoi(c, t.key, "x"))
    }
}
