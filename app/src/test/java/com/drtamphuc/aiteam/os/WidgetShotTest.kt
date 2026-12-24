package com.drtamphuc.aiteam.os

import android.app.Application
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.Color
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.ui.Expr
import com.drtamphuc.aiteam.os.ui.RobotFace
import com.drtamphuc.aiteam.os.ui.robotBitmap
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Ảnh widget PAOS Live (bố cục thật os_widget.xml, dòng mẫu đặt vào chỗ danh sách) và bảng mặt robot × biểu cảm. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class WidgetShotTest {
    private val tint = Color(0xFF0B6B58)

    @Test fun widget() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val host = FrameLayout(activity).apply { setBackgroundColor(0xFF6F8F86.toInt()); setPadding(24, 24, 24, 24) }
        val v = activity.layoutInflater.inflate(R.layout.os_widget, host, false)
        val sky = com.drtamphuc.aiteam.os.widget.NenKinhWidget.nen(
            com.drtamphuc.aiteam.os.ui.Canh(intArrayOf(0xFF102030.toInt(), 0xFF203040.toInt())), 680, 760, 2f)
        v.findViewById<ImageView>(R.id.os_nen).setImageBitmap(sky)
        org.junit.Assert.assertTrue(android.graphics.Color.alpha(sky.getPixel(340, 380)) in 1..254)
        v.findViewById<ImageView>(R.id.os_robot_a).setImageBitmap(robotBitmap(RobotFace.TRON, Expr.BAO_DONG, tint, 112))
        v.findViewById<TextView>(R.id.os_title).text = "2 chờ duyệt · 1 đang làm · 3 tin mới"
        v.findViewById<TextView>(R.id.os_sub).text = "Thứ Bảy 12/12 · 21:40"
        v.findViewById<TextView>(R.id.os_badge).apply { visibility = View.VISIBLE; text = "6" }
        v.findViewById<View>(R.id.os_empty).visibility = View.GONE
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        fun row(tag: String, title: String, text: String, color: Int) {
            val c = activity.layoutInflater.inflate(R.layout.os_widget_item, box, false)
            c.findViewById<TextView>(R.id.os_item_from).apply { this.text = tag; setTextColor(color) }
            c.findViewById<TextView>(R.id.os_item_title).text = title
            c.findViewById<TextView>(R.id.os_item_text).text = text
            box.addView(c)
        }
        row("CHỜ SẾP DUYỆT", "Đẩy mã lên kho (git push): ai-team", "Chạm để mở Duyệt lệnh", 0xFFFF8A80.toInt())
        row("ĐANG LÀM", "kiểm tra kho tri thức nếu có nội dung nạp trùng", "Đang làm", 0xFF90CAF9.toInt())
        row("TIN MỚI", "Khánh Ngân", "Zalo · Mai mẹ qua nhé", 0xFF80CBC4.toInt())
        (v.findViewById<View>(R.id.os_list).parent as FrameLayout).addView(box)
        val d = activity.resources.displayMetrics.density
        host.addView(v, FrameLayout.LayoutParams((340 * d).toInt(), (380 * d).toInt()))
        activity.setContentView(host)
        host.captureRoboImage("build/anh/widget.png")
        val frames = listOf("sang" to android.graphics.Color.WHITE, "toi" to android.graphics.Color.BLACK).map { (tag, color) ->
            host.setBackgroundColor(color)
            val exact = View.MeasureSpec.EXACTLY
            host.measure(View.MeasureSpec.makeMeasureSpec(728, exact), View.MeasureSpec.makeMeasureSpec(808, exact))
            host.layout(0, 0, 728, 808)
            val image = android.graphics.Bitmap.createBitmap(728, 808, android.graphics.Bitmap.Config.ARGB_8888)
            host.draw(android.graphics.Canvas(image))
            val file = java.io.File("build/anh/paos236-widget-$tag.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            image.getPixel(36, 400)
        }
        org.junit.Assert.assertNotEquals(frames.first(), frames.last())
    }

    @Test fun robotFaces() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val grid = GridLayout(activity).apply {
            columnCount = Expr.entries.size + 1
            setBackgroundColor(0xFFEEF2F1.toInt())
            setPadding(8, 8, 8, 8)
        }
        val cell = 72
        fun title(name: String) = TextView(activity).apply {
            text = name
            setTextColor(0xFF223E38.toInt())
            textSize = 8f
            gravity = android.view.Gravity.CENTER
            layoutParams = GridLayout.LayoutParams().apply { width = cell; height = cell }
        }
        grid.addView(title("PAOS"))
        Expr.entries.forEach { grid.addView(title(it.label)) }
        for (face in RobotFace.entries) {
            grid.addView(title(face.label))
            for (expr in Expr.entries) {
                grid.addView(ImageView(activity).apply {
                    setImageBitmap(robotBitmap(face, expr, tint, cell))
                    layoutParams = GridLayout.LayoutParams().apply { width = cell; height = cell }
                })
            }
        }
        activity.setContentView(grid)
        assertEquals((RobotFace.entries.size + 1) * (Expr.entries.size + 1), grid.childCount)
        grid.captureRoboImage("build/anh/robot-mat.png")
    }
}
