package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.ViecTuThu
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w412dp-h892dp-xhdpi", application = Application::class)
class ViecTuThuTest {
    @get:Rule(order = 0) val db = object : ExternalResource() { override fun after() = OsDb.reset() }
    @get:Rule(order = 1) val ui = createComposeRule()
    private val context get() = RuntimeEnvironment.getApplication()
    private val repo by lazy { Repository(context) }

    private fun doi(chu: String) {
        ui.waitUntil(10_000) { ui.onAllNodesWithText(chu).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun suaHanRoiDuyetNgoaiTuyen() {
        val thu = "Nộp báo cáo dời từ 02/03/2027 sang 05/03/2027\nNội dung riêng không được đưa vào việc."
        ui.setContent { OsTheme { ViecTuThu(thu, repo) } }
        ui.onNodeWithText("Tìm việc trong thư trên máy").performClick()
        doi("Thêm việc không có hạn")
        val fields = ui.onAllNodes(hasSetTextAction())
        fields[0].performTextReplacement("Nộp báo cáo tháng")
        fields[1].performTextReplacement("31/02/2027")
        ui.onNodeWithText("Xác nhận thêm việc").assertIsNotEnabled()
        fields[1].performTextReplacement("05/03/2027")
        assertTrue(runBlocking { repo.dao.allTasks().isEmpty() })
        ui.onNodeWithText("Xác nhận thêm việc").performClick()
        doi("Đã thêm vào Việc.")
        val task = runBlocking { repo.dao.allTasks().single() }
        assertEquals("Nộp báo cáo tháng", task.title)
        assertEquals("2027-03-05", task.due)
        assertTrue(task.isLocalOnly && task.dirty)
    }

    @Test fun dongDeXuatKhongTaoViec() {
        ui.setContent { OsTheme { ViecTuThu("Nộp báo cáo trước 21/12/2027", repo) { fail("Không được đánh dấu đã thêm") } } }
        ui.onNodeWithText("Xem và xác nhận hạn").performClick()
        doi("Xác nhận thêm việc")
        ui.onNodeWithText("Đóng").performClick()
        ui.onNodeWithText("Xem và xác nhận hạn").assertExists()
        assertTrue(runBlocking { repo.dao.allTasks().isEmpty() })
    }

    @Test fun haiNguonNhanLienTiepChiTaoMotViec() = runBlocking {
        val hai = Repository(context)
        val ketQua = (1..8).map { i ->
            async(Dispatchers.IO) {
                if (i % 2 == 0) hai.addTaskFromMail("  BÁO CÁO  ", "2027-03-05")
                else repo.addTaskFromMail("Báo cáo", "2027-03-05")
            }
        }.awaitAll()
        assertEquals(1, ketQua.count { it })
        assertEquals(1, repo.dao.allTasks().size)
        assertTrue(repo.addTaskFromMail("Báo cáo", "2027-04-05"))
        assertEquals(2, repo.dao.allTasks().size)
    }

    @Test fun matMangSauKhiDaNhanMaKhongTaoTrung() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val dem = AtomicInteger()
        server.createContext("/") { ex ->
            val tao = ex.requestURI.path == "/api/cam-ket" && ex.requestMethod == "POST"
            if (tao) dem.incrementAndGet()
            val bytes = (if (tao) """{"item":{"id":"server-test"}}""" else """{"items":[],"error":"offline"}""").toByteArray()
            ex.sendResponseHeaders(if (!tao && ex.requestURI.path == "/api/cam-ket") 503 else 200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val origin = "http://127.0.0.1:${server.address.port}"
            WidgetApiClient.savePair(context, "test", origin)
            assertEquals(origin, WidgetApiClient.getOrigin(context))
            assertTrue(repo.addTaskFromMail("Gửi báo cáo", "2027-03-05"))
            assertTrue(repo.sync().isFailure)
            assertEquals("server-test", repo.dao.allTasks().single().id)
            assertFalse(repo.addTaskFromMail("Gửi báo cáo", "2027-03-05"))
            assertTrue(repo.sync().isFailure)
            assertEquals(1, dem.get())
        } finally { server.stop(0) }
    }

    @Test fun thieuHanKhongGuiVaKhongChanViecKhac() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val gui = java.util.concurrent.CopyOnWriteArrayList<String>()
        val ds = org.json.JSONArray()
        server.createContext("/") { ex ->
            val json = when {
                ex.requestURI.path != "/api/cam-ket" -> """{"items":[]}"""
                ex.requestMethod == "POST" -> {
                    val item = org.json.JSONObject(ex.requestBody.bufferedReader().use { it.readText() })
                    gui.add(item.getString("viec") + "/" + item.getString("han"))
                    item.put("id", "id-" + gui.size)
                    ds.put(item)
                    org.json.JSONObject().put("item", item).toString()
                }
                else -> org.json.JSONObject().put("ds", ds).toString()
            }
            val bytes = json.toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val origin = "http://127.0.0.1:${server.address.port}"
            WidgetApiClient.savePair(context, "test", origin)
            assertEquals(origin, WidgetApiClient.getOrigin(context))
            repo.addTaskFromMail("Việc riêng", "")
            repo.addTaskFromMail("Việc có hạn", "2027-03-05")
            repo.sync().getOrThrow()
            assertEquals(listOf("Việc có hạn/2027-03-05"), gui.toList())
            val local = repo.dao.allTasks().single { it.isLocalOnly }
            assertEquals("Việc riêng", local.title)
            assertEquals("", local.due)
            repo.doiHan(local, "2027-03-09")
            repo.sync().getOrThrow()
            repo.sync().getOrThrow()
            assertEquals(listOf("Việc có hạn/2027-03-05", "Việc riêng/2027-03-09"), gui.toList())
            assertEquals(2, repo.dao.allTasks().size)
        } finally { server.stop(0) }
    }
}
