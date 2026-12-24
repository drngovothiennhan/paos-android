package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.ui.rememberBamDay
import kotlinx.coroutines.launch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bám đáy khung chat: câu trả lời dài thêm không bị che; sếp kéo lên thì thôi bám; lượt mới thì bám lại. Ca thật 20-21/12. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class BamDayTest {
    @get:Rule val compose = createComposeRule()
    private val cao = mutableIntStateOf(100)
    private val luot = mutableIntStateOf(1)
    private lateinit var ds: LazyListState
    private lateinit var sc: kotlinx.coroutines.CoroutineScope

    private fun dung() {
        compose.setContent {
            ds = rememberLazyListState()
            sc = androidx.compose.runtime.rememberCoroutineScope()
            val h by cao
            val n by luot
            rememberBamDay(ds, n)
            Box(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize().testTag("ds"), state = ds) {
                    items(n + 2) { i -> Text("Dòng $i", Modifier.fillMaxWidth().height(if (i == n + 1) h.dp else 300.dp)) }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun traLoiDaiThemVanThayDongCuoi() {
        dung()
        compose.runOnIdle { cao.intValue = 600 }; compose.waitForIdle()
        compose.runOnIdle { cao.intValue = 2000 }; compose.waitForIdle()
        compose.runOnIdle { assertFalse("dòng cuối bị che", ds.canScrollForward) }
    }

    @Test fun keoLenThiThoiBamLuotMoiThiBamLai() {
        dung()
        compose.runOnIdle { cao.intValue = 1500 }; compose.waitForIdle()
        compose.onNodeWithTag("ds").performTouchInput { swipeDown() }
        compose.waitForIdle()
        compose.runOnIdle { cao.intValue = 2500 }; compose.waitForIdle()
        compose.runOnIdle { assertTrue("đang đọc lại mà bị kéo xuống đáy", ds.canScrollForward) }
        compose.runOnIdle { luot.intValue = 2 }; compose.waitForIdle()
        compose.runOnIdle { cao.intValue = 2600 }; compose.waitForIdle()
        compose.runOnIdle { assertFalse("lượt mới không bám lại đáy", ds.canScrollForward) }
    }

    @Test fun dangTuCuonMaTraLoiDaiThemVanBamDay() {
        dung()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { sc.launch { ds.animateScrollToItem(ds.layoutInfo.totalItemsCount - 1) } }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.runOnIdle { cao.intValue = 3000 }
        repeat(120) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.autoAdvance = true; compose.waitForIdle()
        compose.runOnIdle { assertFalse("đang tự cuộn thì mất bám, dòng cuối bị che", ds.canScrollForward) }
    }
}
