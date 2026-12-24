package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ui.yDinhGiaoMayTinh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Giao cho PAOS máy tính" phải đưa đủ chữ: địa chỉ web quá dài bị máy chủ từ chối nên chữ đi kèm Intent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GiaoMayTinhTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()
    private val dai = "Đương quy bổ huyết, hoạt huyết.\n".repeat(600) + "HẾT"

    @Test fun guiDuNoiDungVaDiaChiNgan() {
        val i = yDinhGiaoMayTinh(ctx, dai)
        assertEquals(dai, i.getStringExtra("chiaSeChu"))
        assertTrue(i.dataString!!.length < 200)
    }

    @Test fun trangLayChuDungMotLan() {
        val a = org.robolectric.Robolectric.buildActivity(com.drtamphuc.aiteam.MainWebActivity::class.java, yDinhGiaoMayTinh(ctx, dai)).create().get()
        val cau = a.AndroidBridge()
        assertEquals(dai, cau.layChuChiaSe())
        assertEquals("", cau.layChuChiaSe())
    }
}
