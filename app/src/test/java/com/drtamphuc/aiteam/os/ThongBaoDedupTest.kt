package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.InboxItem
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import com.drtamphuc.aiteam.NotifyPollService
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ThongBaoDedupTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun reset() {
        ThongBaoDedup.xoaBoDem()
        context.getSharedPreferences("aiteam_notify", 0).edit().clear().commit()
    }

    @Test
    fun duyetTheoIdTrongCungDotVaQuaNhieuDot() {
        val seen = mutableSetOf<String>()
        assertFalse(ThongBaoDedup.duyetMoi("cu", true, emptySet(), seen))
        val now = mutableSetOf<String>()
        assertFalse(ThongBaoDedup.duyetMoi("cu", false, seen, now))
        assertTrue(ThongBaoDedup.duyetMoi("A", false, seen, now))
        assertTrue(ThongBaoDedup.duyetMoi("B", false, seen, now))
        assertFalse(ThongBaoDedup.duyetMoi("A", false, seen, now))
        assertFalse(ThongBaoDedup.duyetMoi("B", false, now, mutableSetOf()))
    }

    @Test
    fun duyetUuTienVaDatLaiMocRungChung() {
        val t = ThongBaoDedup
        val truoc = t.appDangMo
        try {
            t.appDangMo = false
            assertEquals(t.RUNG, t.chonCachBao(context, false, 100_000L))
            t.appDangMo = true
            assertEquals(t.KHONG_BAO, t.chonCachBao(context, false, 101_000L))
            assertEquals(t.RUNG, t.chonCachBao(context, true, 102_000L))
            t.appDangMo = false
            assertEquals(t.IM_LANG, t.chonCachBao(context, false, 191_999L))
            assertEquals(t.RUNG, t.chonCachBao(context, false, 192_000L))
        } finally {
            t.appDangMo = truoc
        }
    }

    @Test
    fun nhomChiDemTinConKhacId() {
        val nm = context.getSystemService(NotificationManager::class.java)!!
        fun tin() = NotificationCompat.Builder(context, "paos_thong_bao_rung")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
        NotifyPollService.phatNhom(context, 101, tin())
        nm.notify(103, tin().setGroup("khac").build())
        NotifyPollService.phatNhom(context, 102, tin().setSilent(true))
        NotifyPollService.phatNhom(context, 102, tin().setSilent(true))
        val nhom = nm.activeNotifications.map { it.notification }.filter { it.group == "paos_nhom" }
        assertEquals(3, nhom.size)
        val tom = nhom.single { (it.flags and Notification.FLAG_GROUP_SUMMARY) != 0 }
        assertEquals("2 tin mới", tom.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
    }

    @Test
    fun chanTrungTrongCuaSo2Phut() {
        val t0 = 1_000_000L
        assertTrue(ThongBaoDedup.choPhepPhat(null, "paos", "🔔 Xong việc", "Đã tạo báo cáo", now = t0))
        // Cùng nội dung khác emoji/khoảng trắng trong vòng 2 phút -> bị chặn
        assertFalse(ThongBaoDedup.choPhepPhat(null, "PAOS", "✦ Xong   việc", "Đã tạo báo cáo", now = t0 + 15_000L))
        // Sau 2 phút -> cho phép lại
        assertTrue(ThongBaoDedup.choPhepPhat(null, "PAOS", "Xong việc", "Đã tạo báo cáo", now = t0 + 125_000L))
    }

    @Test
    fun nhanMoiIdMotLanQuaKhoiDongLaiNhungChapNhanTinGiongNoiDung() {
        assertTrue(ThongBaoDedup.ghiNhanServerId(context, 201L))
        assertTrue(ThongBaoDedup.ghiNhanServerId(context, 202L))
        assertFalse(ThongBaoDedup.ghiNhanServerId(context, 201L))
        assertFalse(ThongBaoDedup.ghiNhanServerId(context, 202L))
    }

    @Test
    fun chonMotKenhChuDongKhiBongDangChay() {
        // Tin thường + bóng đang chạy -> KHÔNG nhân bản lên thanh trạng thái
        assertFalse(ThongBaoDedup.nenHienTrenThanhTrangThai(bongDangChay = true, khanCap = false))
        // Tin thường + bóng tắt -> hiện trên thanh trạng thái
        assertTrue(ThongBaoDedup.nenHienTrenThanhTrangThai(bongDangChay = false, khanCap = false))
        // Tin khẩn cấp (Cổng duyệt) -> luôn hiện trên thanh trạng thái
        assertTrue(ThongBaoDedup.nenHienTrenThanhTrangThai(bongDangChay = true, khanCap = true))
    }

    @Test
    fun locTrungDanhSachInboxGiuBanMoiNhat() {
        val ds = listOf(
            InboxItem("s:100:1", "Zalo", "BS Lan", "Hẹn 9h sáng mai", 100L, pkg = "com.zing.zalo"),
            InboxItem("s:200:1", "Zalo", "BS Lan", "Hẹn  9h sáng mai", 200L, pkg = "com.zing.zalo"),
            InboxItem("p:1", "PAOS", "Xong việc", "Đã gửi báo cáo", 150L, serverId = 1),
            InboxItem("p:2", "PAOS", "✦ Xong việc", "Đã gửi báo cáo", 250L, serverId = 2),
        )
        val sau = ThongBaoDedup.locTrungDanhSach(ds)
        assertEquals(2, sau.size)
        assertEquals("p:2", sau[0].key)
        assertEquals("s:200:1", sau[1].key)
    }

    @Test fun cachBaoEmTuNhien() {
        val T = ThongBaoDedup
        assertEquals(T.RUNG, T.cachBao(appDangMo = true, khanCap = true, lanRungTruoc = 0, bayGio = 1_000_000))
        assertEquals(T.KHONG_BAO, T.cachBao(appDangMo = true, khanCap = false, lanRungTruoc = 0, bayGio = 1_000_000))
        assertEquals(T.IM_LANG, T.cachBao(appDangMo = false, khanCap = false, lanRungTruoc = 1_000_000 - 30_000, bayGio = 1_000_000))
        assertEquals(T.RUNG, T.cachBao(appDangMo = false, khanCap = false, lanRungTruoc = 1_000_000 - 120_000, bayGio = 1_000_000))
    }
}
