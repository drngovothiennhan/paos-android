package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Mỗi giao diện một bộ biểu tượng đủ hình, không bộ nào dùng lại hình của bộ khác. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w392dp-h850dp-xhdpi")
class BoIconTest {
    @get:Rule val r = createComposeRule()
    private val hinh = R.drawable::class.java.fields.filter { it.name.startsWith("ap_") }.map { it.getInt(null) }
    @After fun don() { Look.pick(RuntimeEnvironment.getApplication(), Skin.JADE) }

    @Test fun moiBoDuHinhRieng() {
        assertTrue(hinh.size >= 33)
        hinh.forEach { h -> assertEquals("thiếu hình riêng", Skin.entries.size, Skin.entries.map { hinhBo(h, it) }.toSet().size) }
    }
    @Test fun anhCacBo() {
        r.setContent { Column(Modifier.background(Color.White)) { for (s in Skin.entries) Column(Modifier.fillMaxWidth().background(s.paper).padding(6.dp)) { for (hang in hinh.take(33).chunked(11)) Row(Modifier.padding(bottom = 4.dp)) {
            for (h in hang) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(hinhBo(h, s)), null, Modifier.padding(end = 5.dp).size(29.dp)) } } } }
        r.onRoot().captureRoboImage("build/anh/bo-icon.png")
    }
}
