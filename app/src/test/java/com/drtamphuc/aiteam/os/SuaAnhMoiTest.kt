package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import com.drtamphuc.aiteam.os.ui.SuaAnhActivity
import org.junit.Assert.*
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

/** Chia sẻ ảnh thứ hai khi màn Sửa ảnh còn mở: phải thấy ảnh mới, và không làm mất ảnh đang sửa dở. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SuaAnhMoiTest {
    private fun gui(ten: String, rong: Int): Intent {
        val png = ByteArrayOutputStream().also { Bitmap.createBitmap(rong, 60, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val u = Uri.parse("content://thu/$ten")
        shadowOf(RuntimeEnvironment.getApplication().contentResolver).registerInputStreamSupplier(u) { ByteArrayInputStream(png) }
        return Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u)
    }
    private fun doi(ok: () -> Boolean) { val han = System.currentTimeMillis() + 8000; while (!ok() && System.currentTimeMillis() < han) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20) } }

    @Test fun anhThuHaiThayAnhCu() {
        val c = Robolectric.buildActivity(SuaAnhActivity::class.java, gui("a", 80)).setup()
        doi { c.get().anhDangMo?.width == 80 }; assertEquals(80, c.get().anhDangMo?.width)
        c.newIntent(gui("b", 120)); doi { c.get().anhDangMo?.width == 120 }
        assertEquals(120, c.get().anhDangMo?.width)
    }

    @Test fun anhDangSuaChuaLuuThiHoiTruoc() {
        val c = Robolectric.buildActivity(SuaAnhActivity::class.java, gui("c", 80)).setup()
        doi { c.get().anhDangMo?.width == 80 }
        c.get().danhDauChuaLuu(); c.newIntent(gui("d", 120)); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(200); shadowOf(Looper.getMainLooper()).idle()
        assertTrue(c.get().dangHoiThay); assertEquals(80, c.get().anhDangMo?.width)
    }

    @Test fun manNhanChiaSeNhanLaiLenhMoi() {
        val m = java.io.File("src/main/AndroidManifest.xml").readText()
        listOf("SuaAnhActivity", "DichManActivity").forEach { t -> assertTrue(t, Regex("<activity[^>]*$t[^>]*>").find(m)!!.value.contains("launchMode=\"singleTop\"")) }
    }
}
