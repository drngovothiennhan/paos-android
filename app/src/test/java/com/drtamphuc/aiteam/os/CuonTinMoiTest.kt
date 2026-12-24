package com.drtamphuc.aiteam.os

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.cuonXuongCuoi
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Có tin mới thì danh sách tự cuộn tới cuối, kể cả khi mục cuối cao hơn cả màn hình. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h640dp-xhdpi", application = android.app.Application::class)
class CuonTinMoiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cuonToiCuoiMucRatCao() {
        lateinit var state: androidx.compose.foundation.lazy.LazyListState
        lateinit var chay: () -> Unit
        compose.setContent {
            OsTheme {
                state = rememberLazyListState()
                val scope = rememberCoroutineScope()
                chay = { scope.launch { state.cuonXuongCuoi() } }
                LazyColumn(Modifier.fillMaxWidth().height(300.dp), state = state) {
                    item { Box(Modifier.height(200.dp)) { Text("đầu") } }
                    item { Box(Modifier.fillMaxWidth().height(1500.dp)) { Text("tin mới nhất") } }
                }
            }
        }
        compose.waitForIdle()
        assertTrue("ban đầu ở đầu trang", state.firstVisibleItemIndex == 0)
        chay()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(2000)
        val cuoi = state.layoutInfo.visibleItemsInfo.last()
        // Đáy mục cuối nằm trong khung nhìn: đã cuộn tới cuối.
        assertTrue("phải thấy đáy mục cuối", cuoi.index == 1 && cuoi.offset + cuoi.size <= state.layoutInfo.viewportEndOffset + 2)
    }
}
