package com.drtamphuc.aiteam.os

import android.app.Application
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.ngay.GomTin
import com.drtamphuc.aiteam.os.widget.WidgetMoi
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Bộ widget gọn: dựng đúng RemoteViews thật như màn hình chính của máy, chụp ảnh sáng và tối. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class WidgetMoiTest {
    private val c get() = RuntimeEnvironment.getApplication()
    private val nay = LocalDate.of(2026, 12, 24)
    private val viec = listOf(Task("1", "Nộp báo cáo an toàn thực phẩm quý bốn cho trung tâm y tế", "2026-12-24", false, false), Task("2", "Chuẩn bị bài Chẩn đoán hình ảnh", "2026-12-25", false, false),
        Task("3", "Gọi lại cho phòng đào tạo", "", false, false), Task("4", "Mua sách", "", false, false), Task("5", "Tập thể dục", "", false, false))
    private fun tin(k: String, nguon: String, tieu: String, chu: String) = GomTin.Tin(k, nguon, tieu, chu, 1000L - k.toLong(), false)
    private val nhom = GomTin.gom(listOf(tin("1", "Zalo", "Khánh Ngân", "Mai mẹ qua nhé"), tin("2", "Zalo", "Khánh Ngân", "Alo"), tin("3", "Facebook", "Lớp YHCT", "Có lịch thi mới"), tin("4", "Gmail", "Phòng đào tạo", "Hạn nộp hồ sơ trước 25/12")))

    private fun dung(v: RemoteViews, ten: String, rong: Int, cao: Int): View {
        val a = Robolectric.buildActivity(android.app.Activity::class.java).setup().get(); val d = a.resources.displayMetrics.density
        val host = FrameLayout(a).apply { setBackgroundColor(0xFF6F8F86.toInt()); setPadding(24, 24, 24, 24) }
        val x = v.apply(a, host); host.addView(x, FrameLayout.LayoutParams((rong * d).toInt(), (cao * d).toInt())); a.setContentView(host)
        host.captureRoboImage("build/anh/wm-$ten.png"); return x
    }
    private fun chu(v: View, id: Int) = v.findViewById<TextView>(id).text.toString()
    /** Không dòng nào đang hiện bị cắt ở mép dưới. */
    private fun tronVen(v: View, vararg id: Int) = id.map { v.findViewById<View>(it) }.filter { it.visibility == View.VISIBLE }.forEach { h ->
        val cha = h.parent as View; assertTrue("dòng bị cắt: ${h.bottom} > ${cha.height}", h.bottom <= cha.height) }

    @Test fun viecHienDuDongVaHoanTac() {
        val v = dung(WidgetMoi.viec(c, viec, WidgetMoi.soHang(200, 40, 62), null, nay), "viec", 260, 200)
        assertEquals("5 việc cần làm", chu(v, R.id.wm_ten)); assertEquals(View.VISIBLE, v.findViewById<View>(R.id.wm_h2).visibility); assertEquals(View.GONE, v.findViewById<View>(R.id.wm_h3).visibility)
        tronVen(v, R.id.wm_h0, R.id.wm_h1, R.id.wm_h2, R.id.wm_h3)
        assertTrue(v.findViewById<View>(R.id.wm_x0).hasOnClickListeners())
        val h = dung(WidgetMoi.viec(c, viec.drop(1), WidgetMoi.soHang(200, 40, 98), "1" to viec[0].title, nay), "viec-hoan-tac", 260, 200)
        assertTrue(chu(h, R.id.wm_hoan).startsWith("Hoàn tác: ")); tronVen(h, R.id.wm_h0, R.id.wm_h1, R.id.wm_h2)
        val r = dung(WidgetMoi.viec(c, emptyList(), 3, null, nay), "viec-trong", 260, 200)
        assertEquals(View.VISIBLE, r.findViewById<View>(R.id.wm_trong).visibility)
    }

    @Test fun gomTheoNguoiTinCanLenTruoc() {
        val v = dung(WidgetMoi.gom(c, nhom, WidgetMoi.soHang(210, 48, 60)), "gom", 340, 210)
        tronVen(v, R.id.wm_h0, R.id.wm_h1, R.id.wm_h2)
        val ten = listOf(R.id.wm_t0, R.id.wm_t1, R.id.wm_t2).map { chu(v, it) }
        assertEquals(3, ten.toSet().size); assertEquals("2", chu(v, listOf(R.id.wm_s0, R.id.wm_s1, R.id.wm_s2)[ten.indexOf("Khánh Ngân")]))
    }

    @Test @Config(qualifiers = "+night") fun banToi() {
        dung(WidgetMoi.viec(c, viec, 3, null, nay), "viec-toi", 260, 200); dung(WidgetMoi.gom(c, nhom, 3), "gom-toi", 340, 210); dung(WidgetMoi.lenh(c), "lenh-toi", 340, 64)
    }

    @Test fun gioVaLenh() {
        val g = runBlocking { WidgetMoi.gio(c) }; val v = dung(g, "gio", 340, 120)
        assertTrue(chu(v, R.id.wm_am).isNotBlank()); assertTrue(chu(v, R.id.wm_sap_toi).isNotBlank())
        dung(WidgetMoi.lenh(c), "lenh", 340, 64)
        assertEquals("Cần làm: Nộp bài", WidgetMoi.sapToi(null, "Nộp bài")); assertEquals("Hôm nay không còn lịch", WidgetMoi.sapToi(null, null))
        assertTrue(WidgetMoi.sapToi(0L to "Nội khoa", "x").endsWith("  Nội khoa"))
    }

    @Test fun soDongTheoChieuCao() { assertEquals(1, WidgetMoi.soHang(60, 40, 62)); assertEquals(3, WidgetMoi.soHang(200, 40, 62)); assertEquals(6, WidgetMoi.soHang(900, 40, 62)) }
}
