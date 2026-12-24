package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.TeamChat
import com.sun.net.httpserver.HttpServer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/** Kiểm nghiệm mục Việc PAOS (TeamChat) với màn dọc/ngang, vùng thấp khi mở bàn phím, gửi, đổi chế độ và theo dõi cuộc việc. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w412dp-h892dp-xhdpi", application = Application::class)
class ViecPaosCongNangTest {
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    private fun doi(mili: Long = 8_000, ok: () -> Boolean) {
        val han = System.currentTimeMillis() + mili
        while (!ok() && System.currentTimeMillis() < han) {
            ShadowLooper.idleMainLooper()
            compose.mainClock.advanceTimeBy(50)
            Thread.sleep(20)
        }
        assertTrue("Điều kiện chưa đạt sau $mili ms", ok())
    }

    @Test fun nutGuiVanHienTrongVungThap() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        compose.setContent { OsTheme { Surface {
            Box(Modifier.height(240.dp).width(320.dp)) {
                TeamChat(Repository(ctx), prefill = "Tóm tắt báo cáo")
            }
        } } }
        compose.onNodeWithContentDescription("Gửi", substring = true).assertIsDisplayed()
    }

    @Test fun nutGuiCungHangOInputKhiManNgangMoBanPhim() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val turnsJson = JSONArray()
        for (i in 1..12) {
            turnsJson.put(
                JSONObject()
                    .put("id", "j$i")
                    .put("thread", "t-long")
                    .put("command", "Lượt $i: phân tích báo cáo dài với nhiều ảnh và tệp đính kèm")
                    .put("report", "Kết quả chi tiết lượt $i\n".repeat(4))
                    .put("status", "done")
                    .put("attachments", JSONArray().put("uploads/anh-$i.jpg").put("uploads/tai-lieu-$i.pdf"))
                    .put("files", JSONArray().put("ketqua/xuat-$i.docx")),
            )
        }
        server.createContext("/api/jobs") { ex ->
            val b = turnsJson.toString().toByteArray()
            ex.sendResponseHeaders(200, b.size.toLong())
            ex.responseBody.use { it.write(b) }
        }
        server.start()
        try {
            WidgetApiClient.savePair(ctx, "tok", "http://127.0.0.1:${server.address.port}")
            compose.mainClock.autoAdvance = false
            // Mô phỏng màn ngang điện thoại khi mở Laban Key (~155dp còn lại)
            compose.setContent { OsTheme { Surface {
                Box(Modifier.height(155.dp).width(540.dp)) {
                    TeamChat(Repository(ctx), start = "t-long", prefill = "Kiểm tra nút gửi")
                }
            } } }
            doi { compose.onAllNodesWithText("Kiểm tra nút gửi").fetchSemanticsNodes().isNotEmpty() }
            val inputBounds = compose.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot
            val sendNode = compose.onNodeWithContentDescription("Gửi", substring = true)
            sendNode.assertIsDisplayed()
            val sendBounds = sendNode.fetchSemanticsNode().boundsInRoot
            assertTrue("Nút Gửi (${sendBounds.left}) phải ở bên phải ô nhập (${inputBounds.right - 2f})", sendBounds.left >= inputBounds.right - 2f)
            val sendMidY = (sendBounds.top + sendBounds.bottom) / 2f
            assertTrue("Nút Gửi (midY=$sendMidY) phải nằm cùng hàng với ô nhập (${inputBounds.top}..${inputBounds.bottom})", sendMidY in inputBounds.top..inputBounds.bottom)
        } finally {
            server.stop(0)
        }
    }

    @Test fun doiCheDoGuiViecVaFollowUpCapNhatNgay() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val posted = CopyOnWriteArrayList<JSONObject>()
        val jobs = CopyOnWriteArrayList<JSONObject>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/jobs") { ex ->
            if (ex.requestMethod == "POST") {
                val req = JSONObject(ex.requestBody.bufferedReader().readText())
                posted.add(req)
                val id = "job-${posted.size}"
                val threadId = if (jobs.isEmpty()) id else jobs.first().getString("thread")
                jobs.add(
                    JSONObject()
                        .put("id", id)
                        .put("thread", threadId)
                        .put("command", req.getString("command"))
                        .put("report", "Đã xong ${req.getString("command")}")
                        .put("status", "done"),
                )
                val res = JSONObject().put("id", id).toString().toByteArray()
                ex.sendResponseHeaders(200, res.size.toLong())
                ex.responseBody.use { it.write(res) }
            } else {
                val arr = JSONArray()
                jobs.forEach { arr.put(it) }
                val res = arr.toString().toByteArray()
                ex.sendResponseHeaders(200, res.size.toLong())
                ex.responseBody.use { it.write(res) }
            }
        }
        server.start()
        try {
            WidgetApiClient.savePair(ctx, "tok", "http://127.0.0.1:${server.address.port}")
            compose.mainClock.autoAdvance = false
            compose.setContent { OsTheme { Surface { TeamChat(Repository(ctx)) } } }
            compose.onNode(hasSetTextAction()).performTextInput("Lập kế hoạch tuần")
            doi { compose.onAllNodesWithContentDescription("Gửi", substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Gửi", substring = true).performClick()
            doi { posted.size == 1 && compose.onAllNodesWithText("Đã xong Lập kế hoạch tuần", substring = true).fetchSemanticsNodes().isNotEmpty() }
            assertEquals("quick", posted[0].optString("mode")); assertEquals("", posted[0].optString("agent"))
            assertEquals("viec-paos", posted[0].optString("nguon"))

            // Gửi nối tiếp khi cuộc việc vừa xong: phải kích poll lại ngay thay vì chờ 15 giây
            compose.onNode(hasSetTextAction()).performTextInput("Bổ sung phụ lục")
            doi { compose.onAllNodesWithContentDescription("Gửi", substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Gửi", substring = true).performClick()
            doi(mili = 3_000) {
                posted.size == 2 && compose.onAllNodesWithText("Đã xong Bổ sung phụ lục", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals("job-1", posted[1].optString("followUp"))
        } finally {
            server.stop(0)
        }
    }

    @Test fun chuyenSangViecMoiXoaLichSuCuocCu() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/jobs") { ex ->
            val res = JSONArray().put(
                JSONObject().put("id", "old-1").put("thread", "t-old").put("command", "Việc cũ cần ẩn").put("report", "Nội dung cũ").put("status", "done"),
            ).toString().toByteArray()
            ex.sendResponseHeaders(200, res.size.toLong())
            ex.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            WidgetApiClient.savePair(ctx, "tok", "http://127.0.0.1:${server.address.port}")
            compose.mainClock.autoAdvance = false
            var active by mutableStateOf<String?>("t-old")
            compose.setContent { OsTheme { Surface { TeamChat(Repository(ctx), start = active) } } }
            doi { compose.onAllNodesWithText("Nội dung cũ", substring = true).fetchSemanticsNodes().isNotEmpty() }
            active = null
            doi { compose.onAllNodesWithText("Mẫu giao việc nhanh").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(0, compose.onAllNodesWithText("Nội dung cũ", substring = true).fetchSemanticsNodes().size)
        } finally {
            server.stop(0)
        }
    }

    @Test fun teamChatCoMauViecVaKhongBatChonAiNao() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        compose.setContent { OsTheme { Surface { androidx.compose.foundation.layout.Column { TeamChat(Repository(ctx)) } } } }
        compose.onNodeWithText("Mẫu giao việc nhanh").assertIsDisplayed()
        // Sếp dặn 23/12: không bắt người dùng chọn AI nào làm hay làm theo kiểu gì.
        listOf("Nhanh", "Cả nhóm", "Hội đồng", "Tự động", "@Claude").forEach { assertEquals(it, 0, compose.onAllNodesWithText(it, substring = it != "Nhanh").fetchSemanticsNodes().size) }
    }
}
