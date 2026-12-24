package com.drtamphuc.aiteam.os

import android.content.Context
import android.webkit.CookieManager
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.WidgetApiClient
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class DangXuatMayChuTest {
    @Test fun xoaSachPhienNhungGiuLuaChonNguoiDung() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        WidgetApiClient.savePair(c, "ma-thu", null)
        c.getSharedPreferences("aiteam_auth", 0).edit().putString("x", "1").commit()
        val goc = WidgetApiClient.getOrigin(c)
        CookieManager.getInstance().setCookie(goc, "aiteam_sess=thu; Path=/")
        assertFalse(Edition.chuan(c)); assertEquals("sếp", Edition.xung(c))
        DangXuatMayChu.xoaTrenMay(c, goc)
        assertEquals("", WidgetApiClient.getToken(c))
        assertTrue(c.getSharedPreferences("aiteam_auth", 0).all.isEmpty())
        assertFalse("đăng nhập lại vẫn tự nhận lệnh", WidgetApiClient.prefs(c).all.entries.any { it.key.contains("user_off") && it.value == true })
    }
    @Test fun docTenCookie() {
        assertEquals(listOf("aiteam_sess", "b"), DangXuatMayChu.tenCookie("aiteam_sess=1=2; b=3; b=4"))
        assertTrue(DangXuatMayChu.tenCookie(null).isEmpty())
    }
}
