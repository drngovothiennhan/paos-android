package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Intent
import android.graphics.*
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.drtamphuc.aiteam.FloatingBubbleService
import com.drtamphuc.aiteam.os.ui.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings

/** Bóng chat nổi theo bộ giao diện của app; dựng ảnh để soát mắt. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "vi-rVN-w392dp-h850dp-xhdpi")
class BongGiaoDienTest {
    private val c get() = RuntimeEnvironment.getApplication()
    private fun <T> o(s: Any, ten: String): T { val f = FloatingBubbleService::class.java.getDeclaredField(ten); f.isAccessible = true; @Suppress("UNCHECKED_CAST") return f.get(s) as T }
    private fun goi(s: Any, ten: String) { FloatingBubbleService::class.java.getDeclaredMethod(ten).apply { isAccessible = true }.invoke(s) }
    private fun noi(s: Any, ai: String, chu: String, minh: Boolean) { FloatingBubbleService::class.java.getDeclaredMethod("addChatBubble", String::class.java, String::class.java, Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(s, ai, chu, minh); ShadowLooper.idleMainLooper() }
    private fun moi(): FloatingBubbleService { ShadowSettings.setCanDrawOverlays(true); return Robolectric.buildService(FloatingBubbleService::class.java).create().get().also { it.onStartCommand(Intent(), 0, 1); ShadowLooper.idleMainLooper() } }
    private fun tatCa(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { tatCa(g.getChildAt(it)) } } ?: emptyList())
    private fun hien(v: View): Boolean = v.visibility == View.VISIBLE && ((v.parent as? View)?.let { hien(it) } ?: true)
    private fun trong(v: View, goc: View): Rect { val r = Rect(0, 0, v.width, v.height); (goc as ViewGroup).offsetDescendantRectToMyCoords(v, r); return r }

    private fun ve(v: View, rong: Int, cao: Int?, ten: String, nen: Int = 0xFF8FA6B5.toInt()) {
        val at = View.MeasureSpec.makeMeasureSpec(rong, if (cao != null) View.MeasureSpec.EXACTLY else if (v is TextView) View.MeasureSpec.AT_MOST else View.MeasureSpec.EXACTLY)
        v.measure(at, if (cao != null) View.MeasureSpec.makeMeasureSpec(cao, View.MeasureSpec.EXACTLY) else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); val k = Canvas(b); k.drawColor(nen); val a = v.alpha; v.draw(k); v.alpha = a
        java.io.File("build/anh").mkdirs(); java.io.File("build/anh/$ten.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @After fun don() { Look.pick(c, Skin.JADE); Look.pick(c, Mode.AUTO); Look.pick(c, TextSize.NORMAL) }

    /** Mở khung, dựng ảnh, soát chữ không bị cắt và ô nhắn còn nằm trong màn hình. */
    private fun khung(s: FloatingBubbleService, ten: String, cao: Int = 1700, rong: Int = 784) {
        goi(s, "expandPanel"); ShadowLooper.idleMainLooper()
        val r = o<ViewGroup>(s, "panelRoot"); ve(r, rong, cao, ten)
        val nhap = o<EditText>(s, "panelInput"); val v = trong(nhap, r)
        assertTrue("$ten: ô nhắn ra ngoài $v", v.bottom <= cao && v.top >= 0 && v.height() >= 80)
        tatCa(o(s, "panelCard")).filter { it.hasOnClickListeners() && hien(it) }.forEach { assertTrue("$ten: nút không nhãn", it is TextView || it.contentDescription != null || it === o<View>(s, "panelCard")) }
    }

    @Test fun sangToiChuLon() {
        val s = moi(); goi(s, "expandPanel"); khung(s, "bong-moi")
        noi(s, "Bạn", "Chiều nay học ở đâu?", true); noi(s, "PAOS", "Chiều nay 13:00–15:50 có Ngoại cơ sở II, học tại lớp. Nhớ mang sổ ghi.", false); khung(s, "bong-tro-chuyen")
        assertEquals(View.GONE, o<View>(s, "panelSummaryTv").visibility)
        goi(s, "collapseFromBack"); ShadowLooper.idleMainLooper(); s.collapse()
        Look.pick(c, Mode.DARK); Look.pick(c, TextSize.XLARGE); Look.pick(c, Skin.TUOI_TRE); khung(s, "bong-toi-chu-lon")
        assertEquals("đổi giao diện vẫn giữ hội thoại", 2, o<ViewGroup>(s, "chatFeed").childCount)
        s.onDestroy()
    }
    private fun FloatingBubbleService.collapse() { FloatingBubbleService::class.java.getDeclaredMethod("removePanelView").apply { isAccessible = true }.invoke(this); ShadowLooper.idleMainLooper() }

    @Test fun banPhimMoVanThayONhan() {
        val s = moi(); s.onStartCommand(Intent(FloatingBubbleService.ACTION_INCOMING).putExtra("title", "Nhắc học").putExtra("body", "Ngoại cơ sở II 13:00").putExtra("target", "aiteam://os/inbox").putExtra("tbId", 5L), 0, 2)
        repeat(10) { noi(s, "PAOS", "Câu trả lời dài số $it để vùng trò chuyện đầy, phải cuộn được.", it % 2 == 0) }
        khung(s, "bong-ban-phim", 900); khung(s, "bong-day"); s.onDestroy()
    }

    @Test fun nutDoiGiuaMicroVaGuiVaChoTraLoi() {
        val s = moi(); goi(s, "expandPanel"); val nhap = o<EditText>(s, "panelInput")
        assertEquals("ô trống: micro", View.GONE, o<View>(s, "guiBtn").visibility)
        nhap.setText("mai học gì"); ShadowLooper.idleMainLooper(); assertEquals(View.VISIBLE, o<View>(s, "guiBtn").visibility); assertEquals(View.GONE, o<View>(s, "voiceBtn").visibility)
        nhap.setText(""); assertEquals(View.VISIBLE, o<View>(s, "voiceBtn").visibility)
        noi(s, "Bạn", "Mai học gì?", true); val cho = FloatingBubbleService::class.java.getDeclaredMethod("cho", Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        cho.invoke(s, true); khung(s, "bong-cho"); assertEquals(2, o<ViewGroup>(s, "chatFeed").childCount)
        noi(s, "PAOS", "**Mai 13:00** Chẩn đoán hình ảnh", false); val f = o<ViewGroup>(s, "chatFeed")
        assertEquals("trả lời xong thì hết dấu chờ", 2, f.childCount); assertEquals("Mai 13:00 Chẩn đoán hình ảnh", (f.getChildAt(1) as TextView).text.toString()); s.onDestroy()
    }

    @Test fun keoXuongThiThu() {
        val s = moi(); goi(s, "expandPanel"); ShadowLooper.idleMainLooper(); val v = o<ViewGroup>(s, "panelCard"); ve(o(s, "panelRoot"), 784, 1700, "bong-keo")
        fun cham(a: Int, y: Float, t: Long) = android.view.MotionEvent.obtain(0, t, a, 300f, y, 0).also { v.dispatchTouchEvent(it) }
        cham(0, 20f, 0); cham(2, 60f, 200); cham(2, 80f, 600); cham(1, 80f, 1200); assertTrue("kéo ít thì ở lại", o<Boolean>(s, "panelExpanded"))
        cham(0, 20f, 2000); cham(2, 60f, 2100); cham(2, 420f, 2300); cham(1, 420f, 2400); assertFalse("kéo nhiều thì thu", o<Boolean>(s, "panelExpanded")); s.onDestroy()
    }

    @Test fun bongTheTinVaVien() {
        val s = moi(); s.onStartCommand(Intent(FloatingBubbleService.ACTION_INCOMING).putExtra("title", "Đã soạn xong đề cương").putExtra("body", "Đề cương Ngoại cơ sở II, 12 trang, có câu hỏi ôn.").putExtra("target", "aiteam://os/inbox").putExtra("tbId", 7L), 0, 2)
        ShadowLooper.idleMainLooper(); val b = o<View>(s, "orbContainer"); b.alpha = 1f; ve(b, 144, 144, "bong-tron"); val p = o<View>(s, "notifPill"); p.alpha = 1f; ve(p, 560, null, "bong-the-tin")
        val vien = o<TextView>(s, "liveIsland"); vien.text = "●  Đang làm 2 việc  ›"; ve(vien, 460, null, "bong-vien"); s.onDestroy()
    }

    /** Số thông báo phải nằm trên mặt bóng, kể cả khi chữ hệ thống phóng lớn và số là 9+. */
    @Test fun soThongBaoKhongBiChe() {
        c.resources.configuration.fontScale = 1.6f; @Suppress("DEPRECATION") c.resources.updateConfiguration(c.resources.configuration, c.resources.displayMetrics)
        val s = moi(); fun tin(n: Int) = s.onStartCommand(Intent(FloatingBubbleService.ACTION_INCOMING).putExtra("title", "Tin $n").putExtra("body", "Nội dung $n").putExtra("target", "aiteam://os/inbox").putExtra("tbId", 100L + n), 0, n)
        val b = o<View>(s, "orbContainer"); val so = o<TextView>(s, "orbBadge"); val mat = o<View>(s, "orbImg")
        for ((n, chu) in listOf(3 to "3", 12 to "12")) {
            while (o<Int>(s, "unread") < n) tin(o<Int>(s, "unread") + 1)
            ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS); b.alpha = 1f; ve(b, 144, 144, "bong-so-$n"); assertEquals(chu, so.text.toString())
            assertTrue("số nổi trên mặt", so.z > mat.z); assertTrue("chữ vừa chấm", so.layout.getLineWidth(0) + so.paddingLeft + so.paddingRight <= so.width + 1)
            val a = BitmapFactory.decodeFile("build/anh/bong-so-$n.png"); val r = trong(so, b); assertTrue("trong bóng $r", r.left > 72 && r.right <= 144 && r.top >= 0)
            val x = r.left + 9; assertTrue("chỗ số phải là đỏ, không bị mặt che", Color.red(a.getPixel(x, r.centerY())) > 190 && Color.blue(a.getPixel(x, r.centerY())) < 80)
        }
        s.onDestroy(); c.resources.configuration.fontScale = 1f; @Suppress("DEPRECATION") c.resources.updateConfiguration(c.resources.configuration, c.resources.displayMetrics)
    }

    private fun cham(v: View, a: Int, x: Float, y: Float, t: Long) = android.view.MotionEvent.obtain(0, t, a, x, y, 0).also { v.dispatchTouchEvent(it) }

    /** Kéo góc cho gọn lại, kéo đầu khung lên góc trái trên: khung nằm đúng đó, mở lại vẫn nhớ, bàn phím mở vẫn thấy ô nhắn. */
    @Test fun doiCoVaDoiChoRoiNho() {
        c.getSharedPreferences("bong_khung", 0).edit().clear().commit()
        val s = moi(); goi(s, "expandPanel"); ShadowLooper.idleMainLooper(); val goc = o<ViewGroup>(s, "panelRoot"); val v = o<ViewGroup>(s, "panelCard"); ve(goc, 784, 1700, "bong-doi-0")
        assertEquals("mặc định sát đáy", 1680, v.bottom); val g = tatCa(v).first { it.contentDescription?.startsWith("Đổi cỡ") == true }
        cham(g, 0, 50f, 30f, 0); cham(g, 2, -130f, -350f, 100); cham(g, 1, -130f, -350f, 200); ve(goc, 784, 1700, "bong-doi-1")
        assertEquals(572, v.width); assertTrue("cao thêm ${v.height}", v.height in 640..760); assertEquals("mép dưới đứng yên", 1680, v.bottom); assertEquals("mép trái đứng yên", 16, v.left)
        val cao = v.height; cham(v, 0, 200f, 20f, 1000); cham(v, 2, 230f, -20f, 1100); cham(v, 2, 230f + 90f, -20f - 700f, 1500); cham(v, 2, 320f, -720f, 1900); cham(v, 1, 320f, -720f, 2300)
        assertTrue(o<Boolean>(s, "panelExpanded")); ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS); ve(goc, 784, 1700, "bong-doi-2")
        assertEquals("cao giữ nguyên", cao, v.height); assertTrue("dời lên ${v.top}", v.bottom < 1100); assertTrue("dời ngang ${v.left}", v.left in 60..180)
        val cho = listOf(v.left, v.top, v.width, v.height); goi(s, "collapseFromBack"); ShadowLooper.idleMainLooper(); s.onDestroy()
        val s2 = moi(); khung(s2, "bong-doi-3"); val v2 = o<View>(s2, "panelCard"); assertEquals("mở lại đúng chỗ cũ", cho, listOf(v2.left, v2.top, v2.width, v2.height))
        khung(s2, "bong-doi-ban-phim", 860); khung(s2, "bong-doi-ngang", 700, 1600); s2.onDestroy(); c.getSharedPreferences("bong_khung", 0).edit().clear().commit()
    }

    /** Mỗi giao diện một mặt kính; chữ vẫn đủ rõ khi kính mờ nằm trên nền trắng hoặc đen. */
    @Test fun kinhTheoTungGiaoDien() {
        c.getSharedPreferences("bong_khung", 0).edit().clear().commit()
        fun sang(m: Int): Double { fun k(v: Int) = (v / 255.0).let { if (it <= .03928) it / 12.92 else Math.pow((it + .055) / 1.055, 2.4) }
            return .2126 * k(Color.red(m)) + .7152 * k(Color.green(m)) + .0722 * k(Color.blue(m)) }
        fun tuong(a: Int, b: Int): Double { val x = sang(a); val y = sang(b); return (maxOf(x, y) + .05) / (minOf(x, y) + .05) }
        fun tren(a: Int, d: Float, b: Int) = Color.rgb((Color.red(a) * d + Color.red(b) * (1 - d)).toInt(), (Color.green(a) * d + Color.green(b) * (1 - d)).toInt(), (Color.blue(a) * d + Color.blue(b) * (1 - d)).toInt())
        val nenAnh = 0xFF8FA6B5.toInt()
        for (sk in Skin.entries) for (md in listOf(Mode.LIGHT, Mode.DARK)) {
            Look.pick(c, sk); Look.pick(c, md); val m = BongMau.lay(c)
            for (sau in listOf(Color.BLACK, Color.WHITE)) { val nen = tren(m.nen, KinhMo.TRONG, sau); assertTrue("$sk $md chữ ${tuong(m.chu, nen)}", tuong(m.chu, nen) >= 4.5); assertTrue("$sk $md chữ phụ ${tuong(m.chuPhu, nen)}", tuong(m.chuPhu, nen) >= 2.4) }
            val s = moi(); goi(s, "expandPanel"); noi(s, "Bạn", "Chiều nay học gì?", true); noi(s, "PAOS", "13:00 Ngoại cơ sở II, học tại lớp. Nhớ mang sổ ghi.", false)
            val k = o<View>(s, "panelCard"); (k.background as KinhLong).duc = KinhMo.TRONG; khung(s, "kinh-${sk.id}-${md.id}", 760)
            if (md == Mode.LIGHT) { val b = o<View>(s, "orbContainer"); b.alpha = 1f; ve(b, 144, 144, "bong-${sk.id}", nenAnh) }
            s.onDestroy()
        }
    }
}
