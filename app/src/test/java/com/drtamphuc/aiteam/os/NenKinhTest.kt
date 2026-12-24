package com.drtamphuc.aiteam.os

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.ui.KieuNen
import com.drtamphuc.aiteam.os.ui.NenTroi
import com.drtamphuc.aiteam.os.ui.Troi
import com.drtamphuc.aiteam.os.widget.NenKinhWidget
import com.drtamphuc.aiteam.os.widget.OsWidget
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class NenKinhTest {
    private fun luu(b: Bitmap, ten: String) = File("build/anh").apply { mkdirs() }.let { dir -> File(dir, "$ten.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }

    @Test fun docThoiTiet() {
        assertEquals(Troi.MUA, NenTroi.troiTu("30°C, mưa phùn"))
        assertEquals(Troi.DONG, NenTroi.troiTu("27°C, mưa dông"))
        assertEquals(Troi.MAY, NenTroi.troiTu("29°C, nhiều mây"))
        assertEquals(Troi.SUONG, NenTroi.troiTu("18°C, sương mù"))
        assertEquals(Troi.NANG, NenTroi.troiTu("32°C, trời quang"))
        assertEquals(Troi.NANG, NenTroi.troiTu(null))
    }

    /** Một tấm ảnh gộp mọi kiểu nền và các loại thời tiết, để xem bằng mắt. */
    @Test fun anhMoiKieu() {
        val canh = KieuNen.entries.map { it.label to NenTroi.canh(it, Troi.NANG, 10) } +
            listOf(Troi.MUA, Troi.DONG, Troi.SUONG, Troi.MAY).map { it.name to NenTroi.canh(KieuNen.TU_DONG, it, 14) }
        val w = 360; val h = 230; val cot = 3
        val tam = Bitmap.createBitmap(cot * (w + 10), (canh.size + cot - 1) / cot * (h + 10), Bitmap.Config.ARGB_8888)
        val c = Canvas(tam)
        val chu = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 24f; isFakeBoldText = true }
        canh.forEachIndexed { i, (ten, k) ->
            c.save(); c.translate((i % cot) * (w + 10f), (i / cot) * (h + 10f)); c.clipRect(0, 0, w, h)
            NenTroi.veNen(c, w.toFloat(), h.toFloat(), k, 3.7f, 2f)
            NenTroi.veHat(c, w.toFloat(), h.toFloat(), k, 3.7f, 2f)
            NenTroi.veKinh(c, w.toFloat(), h.toFloat(), 56f, 2f)
            c.drawText(ten, 20f, h - 22f, chu); c.restore()
        }
        luu(tam, "nen-cac-kieu")
    }

    @Test fun anhWidget() {
        val ctx = RuntimeEnvironment.getApplication()
        listOf(Triple(R.layout.os_widget, Troi.MUA, "widget-lon"), Triple(R.layout.os_widget_vua, Troi.NANG, "widget-vua"), Triple(R.layout.os_widget_nho, Troi.MAY, "widget-nho")).forEach { (layout, troi, ten) ->
            val (wDp, hDp, kieu) = when (ten) { "widget-lon" -> Triple(340, 380, OsWidget.KIEU_LON); "widget-vua" -> Triple(340, 180, OsWidget.KIEU_VUA); else -> Triple(170, 180, OsWidget.KIEU_NHO) }
            val v = RemoteViews(ctx.packageName, layout)
            val o = android.os.Bundle().apply { putInt("appWidgetMinWidth", wDp); putInt("appWidgetMaxHeight", hDp) }
            NenKinhWidget.ve(ctx, v, NenTroi.canh(KieuNen.TU_DONG, troi, 14), o, kieu)
            v.setTextViewText(R.id.os_title, if (kieu == OsWidget.KIEU_NHO) "7 tin mới" else "7 tin mới · 2 việc")
            if (kieu != OsWidget.KIEU_NHO) v.setTextViewText(R.id.os_sub, "Thứ Hai 14/12 · 15:18")
            val cha = FrameLayout(ctx)
            val view = v.apply(ctx, cha)
            val d = ctx.resources.displayMetrics.density
            val w = (wDp * d).toInt(); val h = (hDp * d).toInt()
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(b))
            luu(b, ten)
        }
    }
}
