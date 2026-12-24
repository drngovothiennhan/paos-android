package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.drtamphuc.aiteam.FloatingBubbleService
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings

/** 23/12: bóng báo lịch học, chạm robot mở ra thì nội dung mất. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BongTinTest {
    private fun chu(v: View): String = when (v) { is TextView -> v.text.toString() + "\n"; is ViewGroup -> (0 until v.childCount).joinToString("") { chu(v.getChildAt(it)) }; else -> "" }
    private fun <T> o(s: Any, ten: String): T { val f = FloatingBubbleService::class.java.getDeclaredField(ten); f.isAccessible = true; @Suppress("UNCHECKED_CAST") return f.get(s) as T }
    private fun goi(s: Any, ten: String) { FloatingBubbleService::class.java.getDeclaredMethod(ten).apply { isAccessible = true }.invoke(s) }
    private fun tin(t: String, b: String, id: Long) = Intent(FloatingBubbleService.ACTION_INCOMING).putExtra("title", t).putExtra("body", b).putExtra("target", "aiteam://os/inbox").putExtra("tbId", id)

    @Test fun chamRobotVanThayDuTinVuaBao() {
        ShadowSettings.setCanDrawOverlays(true)
        val s = Robolectric.buildService(FloatingBubbleService::class.java).create().get()
        s.onStartCommand(tin("Nhắc học", "Ngoại cơ sở II 13:00", 11), 0, 1)
        s.onStartCommand(tin("Lịch mai", "Chẩn đoán hình ảnh, trực tuyến", 12), 0, 2)
        goi(s, "hideNotifPill") // viên tin tự ẩn sau 12 giây
        goi(s, "expandPanel")
        val c = chu(o<View>(s, "notifBox"))
        assertTrue(c, "Ngoại cơ sở II 13:00" in c && "Chẩn đoán hình ảnh" in c)
        goi(s, "refreshNotifBox")
        assertTrue("mở lại vẫn còn", "Ngoại cơ sở II 13:00" in chu(o<View>(s, "notifBox")))
        assertTrue(o<Map<*, *>>(s, "choXem").isEmpty())
        ShadowLooper.idleMainLooper(); s.onDestroy()
    }
}
