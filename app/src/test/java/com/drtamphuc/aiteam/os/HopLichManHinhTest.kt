package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.TheHopSapToi
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w412dp-h892dp-xhdpi", application = Application::class)
class HopLichManHinhTest {
    @get:Rule val ui = createComposeRule()
    private val link = "https://meet.google.com/abc-defg-hij"
    private val now = System.currentTimeMillis()
    private val buoi = LichMay.SuKien(now + 30 * 60_000L, now + 90 * 60_000L, "Buổi thử", false, "", "Riêng tư $link")

    @Test fun chuaGhepMayAoChiMoPhong() {
        ui.setContent { OsTheme { TheHopSapToi(listOf(buoi)) } }
        ui.onNodeWithText("Mở phòng họp").assertExists()
        ui.onNodeWithText("Cho PAOS vào ghi chú").assertDoesNotExist()
    }

    @Test fun huyKhongGhiDuyetGuiDungMotLan() {
        val calls = CopyOnWriteArrayList<JSONObject>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/hop-online/tham-gia") { ex ->
            calls.add(JSONObject(ex.requestBody.bufferedReader().use { it.readText() }))
            val response = """{"ok":true}""".toByteArray()
            ex.sendResponseHeaders(200, response.size.toLong())
            ex.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            val ctx = RuntimeEnvironment.getApplication()
            val origin = "http://127.0.0.1:${server.address.port}"
            WidgetApiClient.savePair(ctx, "tok", origin)
            assertEquals(origin, WidgetApiClient.getOrigin(ctx))
            ui.setContent { OsTheme { TheHopSapToi(listOf(buoi)) } }
            ui.onNodeWithText("Cho PAOS vào ghi chú").performClick()
            ui.onNodeWithText("Hủy").performClick()
            ui.onNodeWithText("Cho PAOS vào ghi chú").performClick()
            ui.onNodeWithText("Cho phép ghi cuộc họp?").assertExists()
            assertTrue(calls.isEmpty())
            ui.onNodeWithText("Đã có đồng ý, bắt đầu ghi").performClick()
            ui.waitUntil(10_000) { ui.onAllNodesWithText("PAOS đang vào họp", substring = true).fetchSemanticsNodes().isNotEmpty() }
            val body = calls.single()
            assertEquals(link, body.getString("url"))
            assertEquals("Buổi thử", body.getString("ten"))
            assertEquals(105.0, body.getDouble("maxPhut"), 0.5)
            assertEquals(setOf("url", "ten", "maxPhut"), body.keys().asSequence().toSet())
        } finally { server.stop(0) }
    }
}
