package com.drtamphuc.aiteam.os

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.drtamphuc.aiteam.os.ui.InboxClearConfirm
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class InboxConfirmTest {
    @get:Rule val compose = createComposeRule()

    @Test fun huyKhongThayDoiThongBao() {
        var deleted = 0
        var dismissed = 0
        compose.setContent { OsTheme { Surface {
            InboxClearConfirm(12, { dismissed++ }, { deleted++ })
        } } }
        compose.onNodeWithText("12 thông báo", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Huỷ").performClick()
        assertEquals(0, deleted)
        assertEquals(1, dismissed)
    }

    @Test fun chiXoaSauKhiBamXacNhan() {
        var deleted = 0
        compose.setContent { OsTheme { Surface {
            InboxClearConfirm(3, {}, { deleted++ })
        } } }
        compose.onNodeWithText("Không thể hoàn tác", substring = true).assertIsDisplayed()
        assertEquals(0, deleted)
        compose.onNodeWithText("Xoá tất cả").performClick()
        assertEquals(1, deleted)
    }
}

