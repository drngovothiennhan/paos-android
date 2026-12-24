package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.docNoiDungJob
import com.drtamphuc.aiteam.os.ui.laFollowUpHopLe
import com.drtamphuc.aiteam.os.ui.nenDungTrenMay
import com.drtamphuc.aiteam.os.ui.khongCoAiNgoai
import com.drtamphuc.aiteam.os.ui.loiMatMang
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kiểm nghiệm Đợt 1 (từ core đến UX):
 * 1. Đọc trường streaming `live` khi `report` chưa có; ưu tiên `report` khi đã xong.
 * 2. Chặn gửi `followUp` với ID giả (`ls-`, `huongdan-`, `brain-`, `khoa-`).
 * 3. Giữ nguyên khung chat online khi rớt mạng tạm thời (`coHoiThoaiOnline = true`).
 * 4. Tách `dungMay` khỏi `rieng` (ẩn danh) để mở cuộc trên máy vẫn lưu lịch sử.
 */
class Dot1TroLyUxTest {
    @Test fun docNoiDungJobUuTienReportVaDocLiveKhiDangChay() {
        val dangChay = JSONObject().put("report", "").put("live", "Đang viết báo cáo từng dòng...")
        assertEquals("Đang viết báo cáo từng dòng...", docNoiDungJob(dangChay))

        val daXong = JSONObject().put("report", "Báo cáo hoàn chỉnh.").put("live", "bản nháp")
        assertEquals("Báo cáo hoàn chỉnh.", docNoiDungJob(daXong))
    }

    @Test fun chanFollowUpVoiIdGia() {
        assertFalse(laFollowUpHopLe(null))
        assertFalse(laFollowUpHopLe(""))
        assertFalse(laFollowUpHopLe("ls-c123-0"))
        assertFalse(laFollowUpHopLe("huongdan-123"))
        assertFalse(laFollowUpHopLe("brain-123"))
        assertFalse(laFollowUpHopLe("khoa-123"))
        assertFalse(laFollowUpHopLe("tiendo-1797758426154"))
        assertFalse(laFollowUpHopLe("chomang-1797758426154"))
        assertFalse(laFollowUpHopLe("vieclam-1797758426154"))
        assertTrue(laFollowUpHopLe("m4x9a12bc"))
    }

    @Test fun aiTrenMayChiDungKhiKhongConAiNaoHoacMatMang() {
        assertFalse(nenDungTrenMay(lamThay = false, khongCoAi = false, net = true))
        assertTrue(nenDungTrenMay(lamThay = false, khongCoAi = false, net = false))
        assertTrue(nenDungTrenMay(lamThay = true, khongCoAi = false, net = true))
        assertTrue(nenDungTrenMay(lamThay = false, khongCoAi = true, net = true))
        assertFalse(khongCoAiNgoai(chuan = true, daGhep = false, coKhoa = true))
        assertTrue(khongCoAiNgoai(chuan = true, daGhep = false, coKhoa = false))
        assertFalse(khongCoAiNgoai(chuan = false, daGhep = true, coKhoa = false))
    }

    @Test fun matMangChiMotDongDungLoi() {
        assertEquals("Hiện không có mạng, PAOS đang trả lời bằng AI local trên máy.", loiMatMang(true))
        assertFalse(loiMatMang(false).contains("AI local"))
    }

    @Test fun luotTrenMayKhongBaoGioLaViecMayChu() = assertFalse(laFollowUpHopLe("may-1797758426154"))
}
