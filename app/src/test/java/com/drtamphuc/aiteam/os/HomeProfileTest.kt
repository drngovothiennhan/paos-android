package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ui.HomeProfile
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HomeProfileTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun reset() {
        context.getSharedPreferences("ho_so_trang_chu", Context.MODE_PRIVATE).edit().clear().commit()
        HomeProfile.load(context)
    }

    @Test fun chuaChonKhongDoiLoiTat() {
        assertNull(HomeProfile.current(context))
        assertTrue(HomeProfile.pins.isEmpty())
    }

    @Test fun moiHoSoGiuLoiTatCuaRiengMinh() {
        HomeProfile.select(context, "medical")
        assertTrue("medical" in HomeProfile.pins)
        HomeProfile.toggle(context, "medical", false)
        HomeProfile.toggle(context, "scan", true)
        HomeProfile.select(context, "creative")
        assertTrue("studio" in HomeProfile.pins)
        HomeProfile.select(context, "medical")
        assertFalse("medical" in HomeProfile.pins)
        assertTrue("scan" in HomeProfile.pins)
        HomeProfile.load(context)
        assertEquals("medical", HomeProfile.current(context))
        assertTrue("scan" in HomeProfile.pins)
    }

    @Test fun tenRiengVaGhimDuocLuu() {
        HomeProfile.select(context, "custom")
        HomeProfile.renameCustom(context, "Nghiên cứu")
        HomeProfile.toggle(context, "office", true)
        HomeProfile.select(context, "personal")
        HomeProfile.select(context, "custom")
        assertEquals("Nghiên cứu", HomeProfile.displayName(HomeProfile.current(context)))
        assertTrue("office" in HomeProfile.pins)
    }

    @Test fun anTheVaTatHoSoLaHaiTuyChonDocLap() {
        HomeProfile.select(context, "medical")
        HomeProfile.setCardVisible(context, false)
        HomeProfile.load(context)
        assertFalse(HomeProfile.showCard)
        assertEquals("medical", HomeProfile.current(context))
        assertTrue("medical" in HomeProfile.pins)

        HomeProfile.toggle(context, "scan", true)
        HomeProfile.select(context, null)
        HomeProfile.load(context)
        assertNull(HomeProfile.current(context))
        assertTrue(HomeProfile.pins.isEmpty())

        HomeProfile.select(context, "medical")
        assertTrue("scan" in HomeProfile.pins)
        assertFalse(HomeProfile.showCard)
    }

    @Test fun khongNhanMaLa() {
        HomeProfile.select(context, "unknown")
        assertNull(HomeProfile.current(context))
    }
}
