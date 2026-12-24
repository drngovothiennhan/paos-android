package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.drtamphuc.aiteam.os.ngay.LenhAnh
import com.drtamphuc.aiteam.os.ngay.LenhAnh.Lam
import com.drtamphuc.aiteam.os.ngay.LenhAnh.Mau
import com.drtamphuc.aiteam.os.ngay.LenhAnh.Viec
import com.drtamphuc.aiteam.os.ngay.MauAnh
import com.drtamphuc.aiteam.os.ui.SuaAnhActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Sửa ảnh bằng lời và màn sửa ảnh theo nhóm: nói sao làm vậy, đúng thứ tự, màu lưu ra đúng như đang xem. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w392dp-h850dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LenhAnhTest {
    @get:Rule val man = createEmptyComposeRule()

    private fun ten(c: String) = LenhAnh.hieu(c).joinToString(">") { when (it) { is Lam -> it.viec.name; is Mau -> it.m.run { listOf("sang" to sang, "tp" to tuongPhan, "dam" to dam, "am" to am).filter { x -> x.second != 0f }.joinToString("") { (k, v) -> k + if (v > 0) "+" else "-" } } } }

    @Test fun hieuCauNoi() {
        for ((c, m) in listOf(
            "sáng hơn một chút, mờ nền rồi lưu" to "sang+>MO_NEN>LUU", "lam sang len va am hon" to "sang+am+", "xoá nền giúp anh" to "TACH_NEN", "làm mờ hậu cảnh" to "MO_NEN",
            "ảnh tối quá" to "sang+", "bớt sáng" to "sang-", "bớt vàng đi" to "am-", "chuyển sang đen trắng" to "tp+dam-", "cắt vuông" to "CAT", "cắt 16:9 rồi chia sẻ" to "CAT>CHIA_SE",
            "che số điện thoại rồi gửi cho cô" to "CHE>CHIA_SE", "xoá người phía sau" to "XOA_VAT", "làm nét lên" to "NET", "xoay ngang" to "XOAY", "ảnh bị nghiêng" to "THANG",
            "tự làm đẹp" to "TU_DEP", "trả lại như cũ" to "TRA_LAI", "sạch giấy rồi lưu lại" to "GIAY>LUU", "đừng xoá nền" to "", "hôm nay trời đẹp" to "", "lưu rồi làm nét" to "NET>LUU",
        )) assertEquals(c, m, ten(c))
        assertEquals(1f, (LenhAnh.hieu("cắt vuông").single() as Lam).tiLe, .001f)
        val it = LenhAnh.hieu("sáng hơn một chút").single() as Mau; val nhieu = LenhAnh.hieu("sáng hơn thật nhiều").single() as Mau; assertTrue(it.m.sang < nhieu.m.sang)
    }

    private fun ap(m: FloatArray, r: Float, g: Float, b: Float) = (0..2).map { i -> m[i * 5] * r + m[i * 5 + 1] * g + m[i * 5 + 2] * b + m[i * 5 + 4] }
    @Test fun maTranDungHuong() {
        ap(MauAnh().maTran(), 90f, 120f, 200f).zip(listOf(90f, 120f, 200f)).forEach { (a, b) -> assertEquals(b, a, .5f) }
        assertTrue(ap(MauAnh(sang = .5f).maTran(), 100f, 100f, 100f).all { it > 110f }); assertTrue(ap(MauAnh(sang = -.5f).maTran(), 100f, 100f, 100f).all { it < 90f })
        val x = ap(MauAnh(dam = -1f).maTran(), 200f, 40f, 90f); assertEquals(x[0], x[1], 1f); assertEquals(x[1], x[2], 1f)
        val am = ap(MauAnh(am = .6f).maTran(), 120f, 120f, 120f); assertTrue(am[0] > am[1] && am[1] > am[2])
        val tp = MauAnh(tuongPhan = .5f).maTran(); assertTrue(ap(tp, 40f, 40f, 40f)[0] < 40f && ap(tp, 220f, 220f, 220f)[0] > 220f)
        fun p(r: Int, g: Int, b: Int) = (0xff shl 24) or (r shl 16) or (g shl 8) or b
        val anh = IntArray(400) { p(80 + it % 40, 100 + it % 40, 160 + it % 40) }; val mau = IntArray(400) { p(180 + it % 40, 130 + it % 40, 70 + it % 40) }
        val m = MauAnh.theoMau(anh, mau); val y = ap(m, 100f, 120f, 180f); assertTrue("kéo về tông ấm của ảnh mẫu", y[0] > 150f && y[2] < 125f)
    }

    private fun mo(): SuaAnhActivity {
        val png = ByteArrayOutputStream().also { o -> Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888).apply { for (y in 0 until 400) for (x in 0 until 600) setPixel(x, y, (0xff shl 24) or (x * 255 / 600 shl 16) or (y * 255 / 400 shl 8) or 120) }.compress(Bitmap.CompressFormat.PNG, 100, o) }.toByteArray()
        val u = Uri.parse("content://thu/mau"); shadowOf(RuntimeEnvironment.getApplication().contentResolver).registerInputStreamSupplier(u) { ByteArrayInputStream(png) }
        val a = Robolectric.buildActivity(SuaAnhActivity::class.java, Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u)).setup().get()
        doi { a.anhDangMo != null }; return a
    }
    private fun doi(ok: () -> Boolean) { val han = System.currentTimeMillis() + 15000; while (!ok() && System.currentTimeMillis() < han) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20) }; assertTrue("quá giờ", ok()); man.waitForIdle() }

    @Test fun suaBangLoiRoiHoanTacLamLai() {
        val a = mo(); val goc = a.anhDangMo!!
        man.onRoot().captureRoboImage("build/anh/sua-anh-ai.png")
        man.onNodeWithText("Nói muốn sửa gì, ví dụ sáng hơn, mờ nền").performTextInput("cắt vuông rồi xoay"); man.onNodeWithContentDescription("Sửa theo lời").performClick()
        doi { a.anhDangMo!!.width == 400 && a.anhDangMo!!.height == 400 && a.anhDangMo!!.getPixel(5, 5) != goc.getPixel(105, 5) }
        man.onNodeWithContentDescription("Hoàn tác").performClick(); doi { a.anhDangMo!!.getPixel(5, 5) == goc.getPixel(105, 5) }
        man.onNodeWithContentDescription("Hoàn tác").performClick(); doi { a.anhDangMo!!.width == 600 }
        man.onNodeWithContentDescription("Làm lại").performClick(); doi { a.anhDangMo!!.width == 400 }
    }

    @Test fun doiNhomTuGopMau() {
        val a = mo(); val truoc = a.anhDangMo!!.getPixel(300, 200)
        for ((n, f) in listOf("Cắt xén" to "cat", "Điều chỉnh" to "chinh", "Kiểu" to "kieu")) { man.onNodeWithText(n).performClick(); man.waitForIdle(); man.onRoot().captureRoboImage("build/anh/sua-anh-$f.png") }
        man.onNodeWithText("Đen trắng").performScrollTo().performClick(); man.waitForIdle(); assertEquals("chưa gộp thì ảnh gốc còn nguyên", truoc, a.anhDangMo!!.getPixel(300, 200))
        man.onNodeWithText("Vẽ").performClick(); doi { a.anhDangMo!!.getPixel(300, 200) != truoc }
        val p = a.anhDangMo!!.getPixel(300, 200); assertEquals((p shr 16 and 255).toFloat(), (p and 255).toFloat(), 2f); man.waitForIdle(); man.onRoot().captureRoboImage("build/anh/sua-anh-ve.png")
    }
}
