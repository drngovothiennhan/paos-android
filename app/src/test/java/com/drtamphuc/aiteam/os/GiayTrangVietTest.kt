package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.laGiayTrang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Cuộc họp mới có giấy trắng: viết và gõ chữ lên giấy được ngay. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class GiayTrangVietTest {
    @get:Rule val compose = createComposeRule()

    @Test fun nhanRaGiayTrang() {
        assertTrue(laGiayTrang("ab12cd34-giay-4821.pdf"))
        assertFalse(laGiayTrang("baigiang.pdf"))
        assertFalse(laGiayTrang(null))
    }
}
