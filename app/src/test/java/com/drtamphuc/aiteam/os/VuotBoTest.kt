package com.drtamphuc.aiteam.os

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.VuotBo
import com.drtamphuc.aiteam.os.ui.ago
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar

/** Vuốt để bỏ và giờ đọc được, như hộp thư (sếp dặn 24/12). */
@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class VuotBoTest {
    @get:Rule val compose = createComposeRule()

    @Test fun vuotMotLanBaoMotLanVaTheVeCho() {
        var lan = 0
        compose.setContent { OsTheme { Surface { VuotBo({ lan++ }) { Text("Tin của An", Modifier.fillMaxWidth()) } } } }
        compose.onNodeWithText("Tin của An").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(1, lan)
        compose.onNodeWithText("Tin của An").assertIsDisplayed()
    }

    @Test fun homQuaTheoNgayTrenLich() {
        fun luc(ngay: Int, gio: Int, phut: Int = 0) = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, ngay, gio, phut, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val nay = luc(24, 7)
        assertEquals("vừa xong", ago(nay, nay)); assertEquals("5 phút trước", ago(luc(24, 6, 55), nay)); assertEquals("5 giờ trước", ago(luc(24, 2), nay))
        assertEquals("hôm qua 22:22", ago(luc(23, 22, 22), nay)); assertEquals("22/12", ago(luc(22, 20), nay))
    }
}
