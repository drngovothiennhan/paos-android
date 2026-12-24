package com.drtamphuc.aiteam.os

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.launcher.NenMan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Hình nền, độ mờ và độ trong suốt của màn hình chính (sếp dặn 24/12). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class NenManTest {
    private val c get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun lamMoGiuDoSangVaXoaBienSacNet() {
        val b = Bitmap.createBitmap(200, 400, Bitmap.Config.ARGB_8888); for (y in 0 until 400) for (x in 0 until 200) b.setPixel(x, y, if (x < 100) Color.BLACK else Color.WHITE)
        val m = NenMan.lamMo(b, 100)
        assertEquals(.5f, NenMan.doSang(m), .06f)
        val giua = Color.red(m.getPixel(m.width / 2, m.height / 2)); assertTrue("giữa phải xám, đang $giua", giua in 90..165)
        assertTrue(Color.red(m.getPixel(1, 5)) < 40 && Color.red(m.getPixel(m.width - 2, 5)) > 215)
        assertTrue("mờ 0 thì giữ nguyên ảnh", NenMan.lamMo(b, 0) === b)
    }

    @Test fun phuKinKhungKhongMeo() {
        val r = NenMan.cat(4000, 3000, 1080, 2400); assertEquals(1080f / 2400, r.width().toFloat() / r.height(), .01f); assertEquals(3000, r.height()); assertEquals(2000, (r.left + r.right) / 2)
        assertEquals(1000, NenMan.cat(1000, 3000, 1000, 1000).height())
    }

    @Test fun macDinhGiongTruocVaTrongDan() {
        assertEquals(.9f, NenMan.dac(.9f, 10), .001f); assertEquals(1f, NenMan.dacNgan(NenMan.MAC_DINH_TRONG), .001f)
        assertEquals(.1f, NenMan.dac(.9f, 90), .001f); assertTrue(NenMan.dacNgan(90) in .4f..0.5f)
    }

    @Test fun chinhBangLoi() {
        NenMan.macDinh(c)
        assertNotNull(NenMan.lenh(c, "lam mo hinh nen 40")); assertEquals(40, NenMan.mo)
        NenMan.lenh(c, "giam do mo hinh nen"); assertEquals(15, NenMan.mo)
        NenMan.lenh(c, "cho hinh nen net 0"); assertEquals(0, NenMan.mo)
        NenMan.lenh(c, "widget trong suot 60"); assertEquals(60, NenMan.trong)
        NenMan.lenh(c, "dock trong suot 80"); assertEquals(80, NenMan.trongDuoi); assertEquals(60, NenMan.trong)
        NenMan.lenh(c, "cho thanh duoi duc han"); assertEquals(0, NenMan.trongDuoi)
        NenMan.lenh(c, "lam toi hinh nen"); assertEquals(20, NenMan.toi)
        NenMan.lenh(c, "doi hinh nen"); assertTrue(NenMan.moBang); NenMan.moBang = false
        for (q in listOf("mo hinh nen may tinh", "toi mai toi hoc gi", "lam mo anh nay", "the nao la trong suot", "tao anh nen bai giang slide", "mo widget")) assertNull(q, NenMan.lenh(c, q))
        NenMan.macDinh(c)
    }

    @Test fun moiHinhCoSanVeDuoc() = NenMan.SAN.forEach { s -> val b = NenMan.ve(s, 60, 120); assertEquals(s.ten, s.ma in setOf("hoa-dao", "giay-trang"), NenMan.doSang(b) > .62f) }
}
