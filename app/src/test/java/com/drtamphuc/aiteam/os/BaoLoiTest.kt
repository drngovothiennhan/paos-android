package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.WidgetApiClient
import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BaoLoiTest {
    @Test fun khachGuiGopYQuaDuongCongKhai() {
        var duong = ""
        var than = ""
        var ma: String? = "chua-nhan"
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/") { x ->
            duong = x.requestURI.path
            ma = x.requestHeaders.getFirst("x-widget-token")
            than = x.requestBody.readBytes().toString(Charsets.UTF_8)
            x.sendResponseHeaders(200, 2); x.responseBody.use { it.write("{}".toByteArray()) }
        }
        s.start()
        try {
            val ctx = RuntimeEnvironment.getApplication()
            WidgetApiClient.savePair(ctx, "", "http://127.0.0.1:${s.address.port}")
            assertTrue(Report.gopY(ctx, "Thêm chế độ đọc", "a@thu.test"))
            assertEquals("/api/cong-dong/bao-loi", duong)
            assertNull(ma)
            assertEquals("gop-y", JSONObject(than).getString("loai"))
            assertEquals("Thêm chế độ đọc", JSONObject(than).getString("loi"))
        } finally { s.stop(0) }
    }
}
