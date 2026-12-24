package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsNotEnabled
import com.drtamphuc.aiteam.os.ui.KhoiVideo
import com.drtamphuc.aiteam.os.ui.LichSuNap
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lịch sử nạp và video đã tạo: gom trong khối cuộn được, xoá từng mục hoặc dọn cả loạt, có hỏi lại trước khi xoá. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class GomKhoiTest {
    @get:Rule val compose = createComposeRule()

    private fun nap(id: String, st: String) = JSONObject().put("id", id).put("trangThai", st).put("ten", "https://drive.google.com/drive/folders/$id").put("buoc", "Đã nạp 80 tệp")
    private fun vid(id: String, st: String) = JSONObject().put("id", id).put("trang_thai", st).put("tieu_de", "Video $id").put("khung", "9:16")
        .put("files", JSONObject().put("video", "studio/$id/v.mp4"))

    @Test fun lichSuNapXoaTungLanVaXoaHetCoHoiLai() {
        val ds = (1..12).map { nap("n$it", "xong") } + nap("chay", "dang-chay")
        val xoaId = mutableListOf<String>(); var het = 0
        compose.setContent { OsTheme { LichSuNap(ds, { xoaId += it }, { het++ }) } }
        compose.onNodeWithText("13 lần gần đây").assertExists()
        // Lần đang chạy không có nút xoá riêng: 12 nút cho 12 lần đã xong.
        assertEquals(12, compose.onAllNodesWithContentDescription("Xoá lần nạp này").fetchSemanticsNodes().size)
        compose.onAllNodesWithContentDescription("Xoá lần nạp này")[0].performClick()
        assertEquals(listOf("n1"), xoaId)
        compose.onNodeWithText("Xoá lịch sử").performClick()
        compose.onNodeWithText("Xoá lịch sử nạp?").assertExists()
        assertEquals(0, het)
        compose.onAllNodesWithText("Xoá lịch sử")[1].performClick()
        assertEquals(1, het)
    }

    @Test fun lichSuChiCoViecDangChayThiKhongChoXoa() {
        compose.setContent { OsTheme { LichSuNap(listOf(nap("chay", "dang-chay")), {}, {}) } }
        compose.onNodeWithText("Xoá lịch sử").assertIsNotEnabled()
    }

    @Test fun khoiVideoDonChiXoaVideoDaXongVaGiuVideoDangDung() {
        val ds = listOf(vid("a", "xong"), vid("b", "dang-dung"), vid("c", "hoan-thanh"), vid("d", "loi"))
        var don = emptyList<String>()
        compose.setContent { OsTheme { KhoiVideo(ds, { _, _ -> }, {}, { don = it }, { _, _ -> }) } }
        compose.onNodeWithText("4 video · 2 đã xong").assertExists()
        compose.onNodeWithText("Dọn video đã xong").performClick()
        compose.onNodeWithText("Dọn 2 video").performClick()
        assertEquals(listOf("a", "c"), don)
    }

    @Test fun khoiVideoXoaMotVideoCoHoiLaiVaVideoDangDungKhongCoNutXoa() {
        val ds = listOf(vid("a", "xong"), vid("b", "dang-dung"))
        val xoa = mutableListOf<String>()
        compose.setContent { OsTheme { KhoiVideo(ds, { _, _ -> }, { xoa += it }, {}, { _, _ -> }) } }
        assertEquals(1, compose.onAllNodesWithText("Xoá").fetchSemanticsNodes().size)
        compose.onNodeWithText("Xoá").performClick()
        compose.onNodeWithText("Xoá video này?").assertExists()
        assertEquals(0, xoa.size)
        compose.onNodeWithText("Xoá video").performClick()
        assertEquals(listOf("a"), xoa)
    }
}
