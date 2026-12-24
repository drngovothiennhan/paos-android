package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Context
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.ui.OfficeScreen
import com.drtamphuc.aiteam.os.ui.OfficeSuite
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.QuickEditor
import com.drtamphuc.aiteam.os.ui.localDocs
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
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** Kiểm nghiệm Văn phòng PAOS (2.33.2+): sửa trên máy, tệp máy chủ tải về thành bản riêng, tệp trên máy không tự lên máy chủ; Sửa nhanh DOCX/XLSX/PPTX. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w412dp-h892dp-xhdpi", application = Application::class)
class VanPhongSuaNhanhTest {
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

    /** Máy chủ giả: danh sách tài liệu + tải tệp; đếm mọi lần gọi tải lên để chứng minh tệp trên máy không tự lên máy chủ. */
    private fun mayChuGia(tenTep: String, bytes: ByteArray, uploads: AtomicInteger): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/van-phong/list") { ex ->
            val b = JSONArray().put(JSONObject().put("name", tenTep).put("size", bytes.size).put("mtime", 1000)).toString().toByteArray()
            ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
        }
        server.createContext("/api/van-phong/file") { ex ->
            ex.responseHeaders.add("Content-Type", "application/octet-stream")
            ex.sendResponseHeaders(200, bytes.size.toLong()); ex.responseBody.use { it.write(bytes) }
        }
        server.createContext("/api/van-phong/upload") { ex ->
            uploads.incrementAndGet(); val b = "{\"ok\":true}".toByteArray()
            ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
        }
        server.start()
        return server
    }

    /** 2.33.2: tệp máy chủ được tải về thành bản riêng trên máy và mở sửa ngay trong PAOS (cả khi lựa chọn cũ là "App ngoài"). */
    @Test fun tepMayChuTaiVeThanhBanRiengVaSuaTrongPaos() {
        ctx.getSharedPreferences("van_phong", Context.MODE_PRIVATE).edit().putString("mo_mac_dinh", "app").commit()
        localDocs(ctx).listFiles()?.forEach { it.delete() }
        val mau = OfficeSuite.taoTaiLieu(java.io.File(ctx.cacheDir, "mau").apply { mkdirs() }, "KeHoach", "docx", "# Kế hoạch\n\nNội dung kế hoạch")
        val uploads = AtomicInteger(0)
        val server = mayChuGia("KeHoach.docx", mau.readBytes(), uploads)
        try {
            WidgetApiClient.savePair(ctx, "tok", "http://127.0.0.1:${server.address.port}")
            compose.mainClock.autoAdvance = false
            compose.setContent { OsTheme { Surface { OfficeScreen() } } }
            doi { compose.onAllNodesWithText("Máy chủ").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Máy chủ").performClick()
            doi { compose.onAllNodesWithText("KeHoach.docx").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("KeHoach.docx").performClick()
            doi { localDocs(ctx).listFiles()?.any { it.name.startsWith("KeHoach") && it.name.endsWith(".docx") } == true }
            doi { compose.onAllNodesWithText("Đóng").fetchSemanticsNodes().isNotEmpty() }
            assertEquals("mở tệp máy chủ không được tải gì lên", 0, uploads.get())
        } finally { server.stop(0); mau.delete() }
    }

    /** Tài liệu chỉ có trên máy: sửa ngay trong PAOS, không có nút đưa lên máy chủ và không bao giờ tự tải lên. */
    @Test fun taiLieuTrenMayKhongTuLenMayChu() {
        ctx.getSharedPreferences("van_phong", Context.MODE_PRIVATE).edit().clear().commit()
        localDocs(ctx).listFiles()?.forEach { it.delete() }
        val localFile = OfficeSuite.taoTaiLieu(localDocs(ctx), "Ban_nhap_may", "docx", "# Tiêu đề\n\nNội dung máy")
        val uploads = AtomicInteger(0)
        val server = mayChuGia("Khac.docx", localFile.readBytes(), uploads)
        try {
            WidgetApiClient.savePair(ctx, "tok", "http://127.0.0.1:${server.address.port}")
            compose.mainClock.autoAdvance = false
            compose.setContent { OsTheme { Surface { OfficeScreen() } } }
            doi { compose.onAllNodesWithText("Ban nhap may").fetchSemanticsNodes().isNotEmpty() }
            assertTrue(compose.onAllNodesWithText("Lên máy chủ").fetchSemanticsNodes().isEmpty())
            compose.onNodeWithText("Ban nhap may").performClick()
            doi { compose.onAllNodesWithText("Đóng").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(0, uploads.get())
        } finally { server.stop(0); localFile.delete() }
    }

    @Test fun moSuaVaLuuDocxXlsxPptxTrongQuickEditor() {
        val saved = CopyOnWriteArrayList<JSONObject>()
        var docText = "Đoạn văn bản gốc"
        var xlsxVal = "120"
        var pptText = "Tiêu đề trang 1"
        var mtime = 2000.0

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/van-phong/sua-nhanh") { ex ->
            if (ex.requestMethod == "POST") {
                val req = JSONObject(ex.requestBody.bufferedReader().readText())
                saved.add(req)
                val edits = req.getJSONArray("edits")
                for (i in 0 until edits.length()) {
                    val e = edits.getJSONObject(i)
                    when (e.getString("id")) {
                        "word/document.xml#0" -> docText = e.getString("text")
                        "xl/worksheets/sheet1.xml!B2" -> xlsxVal = e.getString("text")
                        "ppt/slides/slide1.xml#0" -> pptText = e.getString("text")
                    }
                }
                mtime += 100.0
                val res = JSONObject().put("ok", true).put("n", edits.length()).put("mtime", mtime).toString().toByteArray()
                ex.sendResponseHeaders(200, res.size.toLong())
                ex.responseBody.use { it.write(res) }
            } else {
                val q = URLDecoder.decode(ex.requestURI.rawQuery ?: "", "UTF-8")
                val body = when {
                    q.contains(".xlsx") -> JSONObject().put("ok", true).put("kind", "xlsx").put("mtime", mtime).put(
                        "sheets",
                        JSONArray().put(
                            JSONObject().put("name", "Bảng 1").put(
                                "cells",
                                JSONArray()
                                    .put(JSONObject().put("id", "xl/worksheets/sheet1.xml!A1").put("ref", "A1").put("row", 1).put("col", 0).put("text", "Mục"))
                                    .put(JSONObject().put("id", "xl/worksheets/sheet1.xml!B1").put("ref", "B1").put("row", 1).put("col", 1).put("text", "Số lượng"))
                                    .put(JSONObject().put("id", "xl/worksheets/sheet1.xml!B2").put("ref", "B2").put("row", 2).put("col", 1).put("text", xlsxVal)),
                            ),
                        ),
                    )
                    q.contains(".pptx") -> JSONObject().put("ok", true).put("kind", "pptx").put("mtime", mtime).put(
                        "blocks",
                        JSONArray().put(JSONObject().put("id", "ppt/slides/slide1.xml#0").put("text", pptText).put("label", "Trang 1").put("style", "")),
                    )
                    else -> JSONObject().put("ok", true).put("kind", "docx").put("mtime", mtime).put(
                        "blocks",
                        JSONArray().put(JSONObject().put("id", "word/document.xml#0").put("text", docText).put("label", "").put("style", "Normal")),
                    )
                }.toString().toByteArray()
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
        }
        server.start()
        try {
            WidgetApiClient.savePair(ctx, "tok", "http://127.0.0.1:${server.address.port}")
            compose.mainClock.autoAdvance = false
            var fileName by mutableStateOf("Bao_cao.docx")
            compose.setContent { OsTheme { Surface { QuickEditor(fileName) {} } } }

            // 1. DOCX
            doi { compose.onAllNodesWithText("Đoạn văn bản gốc").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Đoạn văn bản gốc").performTextReplacement("Đoạn văn đã sửa")
            compose.onNodeWithText("Lưu").performClick()
            doi { saved.size == 1 && docText == "Đoạn văn đã sửa" }

            // 2. XLSX (sửa số)
            fileName = "Bang_so.xlsx"
            doi { compose.onAllNodesWithText("120").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("120").performTextReplacement("250")
            compose.onNodeWithText("Lưu").performClick()
            doi { saved.size == 2 && xlsxVal == "250" }

            // 3. PPTX
            fileName = "Bai_giang.pptx"
            doi { compose.onAllNodesWithText("Tiêu đề trang 1").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Trang 1").assertIsDisplayed()
            compose.onNodeWithText("Tiêu đề trang 1").performTextReplacement("Tiêu đề slide đã sửa")
            compose.onNodeWithText("Lưu").performClick()
            doi { saved.size == 3 && pptText == "Tiêu đề slide đã sửa" }
        } finally {
            server.stop(0)
        }
    }
}
