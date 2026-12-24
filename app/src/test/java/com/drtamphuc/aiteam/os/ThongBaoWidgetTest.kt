package com.drtamphuc.aiteam.os

import android.content.Context
import android.appwidget.AppWidgetHostView
import android.content.Intent
import android.view.View
import android.widget.ListView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.widget.OsWidget
import com.drtamphuc.aiteam.os.widget.WidgetRowActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lỗi trong video 14/12: bấm × trên thẻ tin ở widget mà thẻ vẫn treo đó. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ThongBaoWidgetTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()

    private fun soDong(v: View): Int = (v.findViewById<ListView>(R.id.os_list).adapter?.count ?: 0)

    @Test fun bamXThiTheTinMatNgayKhongCanMang() {
        c.getSharedPreferences("widget_live", Context.MODE_PRIVATE).edit().putString(
            "ds", """{"rows":[{"l":"moi","t":"HIU - Binh luan moi","c":"Facebook","d":"inbox","k":"s:1:2"},{"l":"viec","t":"Soan bai","c":"Viec","d":"tasks","k":""}],"moi":1,"viec":1}""",
        ).commit()
        // Khung widget như của màn hình chính; mỗi bản cập nhật được áp lên đúng khung đang hiện.
        val khung = AppWidgetHostView(c)
        fun ban() = OsWidget.banVa(c, OsWidget.KIEU_LON, OsWidget.cached(c)!!)
        val v = ban().apply(c, khung)
        khung.addView(v)
        ban().reapply(c, v)
        assertEquals(2, soDong(v))

        Robolectric.buildActivity(WidgetRowActivity::class.java, Intent().putExtra("khoa", "s:1:2").putExtra("an", true)).create()

        ban().reapply(c, v)
        assertEquals("thẻ tin phải biến mất", 1, soDong(v))
        assertEquals(0, OsWidget.cached(c)!!.moi)
        assertEquals("1 việc", v.findViewById<TextView>(R.id.os_title).text.toString())
    }
}
