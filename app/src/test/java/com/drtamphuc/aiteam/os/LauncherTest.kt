package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.launcher.DeviceApp
import com.drtamphuc.aiteam.os.launcher.DeviceApps
import com.drtamphuc.aiteam.os.launcher.PaosLauncher
import com.drtamphuc.aiteam.os.ui.Mjpeg
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LauncherTest {
    private val c: Application get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `alias launcher mac dinh tat`() {
        assertFalse(PaosLauncher.aliasOn(c))
        assertFalse(PaosLauncher.isDefault(c))
    }

    @Test
    fun `van 3 lan khi dang lam launcher thi tu tat`() {
        c.packageManager.setComponentEnabledSetting(ComponentName(c, PaosLauncher.ALIAS), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        assertTrue(PaosLauncher.aliasOn(c))
        PaosLauncher.onCrash(c); PaosLauncher.onCrash(c)
        assertTrue("2 lần chưa tắt", PaosLauncher.aliasOn(c))
        PaosLauncher.onCrash(c)
        assertFalse("3 lần phải tắt", PaosLauncher.aliasOn(c))
        assertTrue(PaosLauncher.autoTurnedOff(c))
    }

    @Test
    fun `van khi khong lam launcher thi khong dong gi`() {
        repeat(5) { PaosLauncher.onCrash(c) }
        assertFalse(PaosLauncher.autoTurnedOff(c))
    }

    @Test
    fun `ghim va bo ghim ung dung`() {
        val a = DeviceApp("com.zing.zalo", "com.zing.zalo.ui.SplashActivity", "Zalo")
        DeviceApps.pin(c, a, true)
        assertTrue(DeviceApps.isPinned(c, a))
        DeviceApps.pin(c, a, true)
        assertEquals(1, DeviceApps.pinned(c).size)
        DeviceApps.pin(c, a, false)
        assertFalse(DeviceApps.isPinned(c, a))
        // App đã gỡ: mở không văng, chỉ báo lỗi
        assertFalse(DeviceApps.launch(c, a))
        assertEquals(null, DeviceApps.icon(c, a))
    }

    @Test
    fun `doc luong MJPEG dung tung khung`() {
        val f1 = byteArrayOf(1, 2, 3, 13, 10, 45, 45)
        val f2 = ByteArray(70_000) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        for (f in listOf(f1, f2)) {
            out.write("--frame\r\nContent-Type: image/jpeg\r\nContent-Length: ${f.size}\r\n\r\n".toByteArray())
            out.write(f); out.write("\r\n".toByteArray())
        }
        out.write("--frame\r\nContent-Length: 50\r\n\r\nabc".toByteArray()) // khung cụt cuối luồng
        val got = mutableListOf<ByteArray>()
        Mjpeg.read(ByteArrayInputStream(out.toByteArray())) { got += it }
        assertEquals(2, got.size)
        assertArrayEquals(f1, got[0]); assertArrayEquals(f2, got[1])
    }

    @Test
    fun `lenh noi nhanh`() {
        val apps = listOf("Zalo", "Messenger", "Máy ảnh", "Google Chrome", "YouTube")
        fun p(t: String) = com.drtamphuc.aiteam.os.ui.VoiceRouter.parse(t, apps)
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.App(0), p("Mở Zalo"))
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.App(2), p("mở máy ảnh đi"))
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.App(3), p("mo chrome"))
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.Go(Screen.PC), p("Điều khiển máy tính"))
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.Go(Screen.NOTES), p("mở ghi chú"))
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.Go(Screen.HOME), p("về trang chủ"))
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.Lock, p("Khoá màn hình"))
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.Go(Screen.KNOWLEDGE), p("mở nạp tri thức"))
        // Câu hỏi thường không bị nuốt
        assertEquals(null, p("Huyệt hợp cốc nằm ở đâu"))
        assertEquals(null, p("soạn công văn mời họp giao ban"))
        assertEquals(null, p("mở đầu bài giảng về kinh lạc nên nói gì"))
    }

    @Test
    fun `sap xep trang chu giu khoi moi`() {
        val got = com.drtamphuc.aiteam.os.ui.HomeLayout.parse("viec,ghim,la-ma,duyet")
        assertEquals(listOf("viec", "ghim", "duyet"), got.take(3))
        assertEquals(com.drtamphuc.aiteam.os.ui.HomeBlock.entries.size, got.size)
        assertEquals(com.drtamphuc.aiteam.os.ui.HomeBlock.entries.map { it.id }, com.drtamphuc.aiteam.os.ui.HomeLayout.parse(null))
        assertEquals(listOf("w:5", "viec"), com.drtamphuc.aiteam.os.ui.HomeLayout.parse("w:5,viec,w:x").take(2))
    }

    @Test fun khongTinhSinhNhatVaViecNgayMaiVaoHanHomNay() {
        val d = java.time.LocalDate.of(2026, 12, 20)
        val dl = com.drtamphuc.aiteam.os.ui.DayLine
        val mai = com.drtamphuc.aiteam.os.data.Task("id", "QA", "2026-12-21", false)
        assertEquals(0, dl.hanHomNay(listOf(mai, mai.copy(due = d.toString(), done = true)), d))
        assertEquals(1, dl.hanHomNay(listOf(mai, mai.copy(due = "$d 15:00")), d))
        assertEquals("2 sự kiện cả ngày", dl.nhanCaNgay(0, 2))
        assertEquals("1 việc đến hạn chưa định giờ · 2 sự kiện cả ngày", dl.nhanCaNgay(1, 2))
    }

    @Test
    fun `dong ngay tinh moc va thoi gian con lai`() {
        val d = java.time.LocalDate.of(2026, 12, 12)
        val t = { id: String, due: String, done: Boolean -> com.drtamphuc.aiteam.os.data.Task(id, "v$id", due, done) }
        val (ev, allDay) = com.drtamphuc.aiteam.os.ui.DayLine.events(
            listOf(t("1", "2026-12-12 14:00", false), t("2", "2026-12-12 09:30", false), t("3", "2026-12-12", false), t("4", "2026-12-13 10:00", false), t("5", "2026-12-12 11:00", true)), d,
        )
        assertEquals(listOf(570, 840), ev.map { it.minutes })
        assertEquals(1, allDay)
        assertEquals(840, com.drtamphuc.aiteam.os.ui.DayLine.next(ev, 600)?.minutes)
        assertEquals(null, com.drtamphuc.aiteam.os.ui.DayLine.next(ev, 900))
        assertEquals("còn 3 giờ 20 phút", com.drtamphuc.aiteam.os.ui.DayLine.remaining(840, 640))
        assertEquals("còn 25 phút", com.drtamphuc.aiteam.os.ui.DayLine.remaining(840, 815))
        assertEquals("đã bắt đầu 5 phút", com.drtamphuc.aiteam.os.ui.DayLine.remaining(840, 845))
        // Lớp 13:00–16:40: 13:35 vẫn là đang học, không phải "đã xong lịch".
        val lop = listOf(com.drtamphuc.aiteam.os.ui.DayEvent(780, "Nội cơ sở II", 1000), com.drtamphuc.aiteam.os.ui.DayEvent(900, "Nộp bài"))
        assertEquals(780, com.drtamphuc.aiteam.os.ui.DayLine.next(lop, 815)?.minutes)
        assertEquals(900, com.drtamphuc.aiteam.os.ui.DayLine.next(lop, 890)?.minutes)
        assertEquals("đang diễn ra, còn 3 giờ 5 phút", com.drtamphuc.aiteam.os.ui.DayLine.remaining(780, 815, 1000))
    }
}
