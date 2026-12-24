package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.google.GoogleApi
import com.drtamphuc.aiteam.os.google.GoogleHeSinhThai
import com.drtamphuc.aiteam.os.ui.PaosSpring
import com.drtamphuc.aiteam.os.ui.ProHubSnap
import com.drtamphuc.aiteam.os.ui.VoiceRouter
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Paos2370NangCapTest {

    @Test
    fun googleHeSinhThai_luuVaDocTrangThaiMotTaiKhoan() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        GoogleHeSinhThai.ngatKetNoi(ctx)
        assertFalse(GoogleHeSinhThai.trangThai(ctx).coTokenOAuth)

        GoogleHeSinhThai.luuPhienGoogle(
            c = ctx,
            email = "drnhan@gmail.com",
            ten = "Dr Nhan",
            accessToken = "ya29.test-token",
            refreshToken = "1//refresh-test",
            expiresInSec = 3600L,
            scopeStr = "openid email https://www.googleapis.com/auth/gmail.readonly https://www.googleapis.com/auth/calendar.readonly https://www.googleapis.com/auth/drive.readonly",
        )
        val st = GoogleHeSinhThai.trangThai(ctx)
        assertEquals("drnhan@gmail.com", st.email)
        assertTrue(st.coTokenOAuth)
        assertTrue(st.tokenConHan)
        assertTrue(st.coDichVu(GoogleHeSinhThai.DichVu.GMAIL))
        assertTrue(st.coDichVu(GoogleHeSinhThai.DichVu.LICH))
        assertTrue(st.coDichVu(GoogleHeSinhThai.DichVu.DRIVE))
        assertTrue(st.coDichVu(GoogleHeSinhThai.DichVu.DOCS))

        GoogleHeSinhThai.ngatKetNoi(ctx)
        assertFalse(GoogleHeSinhThai.trangThai(ctx).coTokenOAuth)
    }

    @Test
    fun googleApi_docGmailCalendarDriveTuJsonChuan() {
        val fetcher: GoogleApi.GetJson = { url, _ ->
            when {
                url.contains("gmail.googleapis.com") && url.contains("q=is:unread") ->
                    JSONObject().put("messages", JSONArray().put(JSONObject().put("id", "m1")))
                url.contains("gmail.googleapis.com/gmail/v1/users/me/messages/m1") ->
                    JSONObject()
                        .put("snippet", "Lich hop giao ban 8h sang mai")
                        .put(
                            "payload",
                            JSONObject().put(
                                "headers",
                                JSONArray()
                                    .put(JSONObject().put("name", "From").put("value", "Truong HIU <hiu@edu.vn>"))
                                    .put(JSONObject().put("name", "Subject").put("value", "Thong bao hop khoa")),
                            ),
                        )
                url.contains("googleapis.com/calendar/v3") ->
                    JSONObject().put(
                        "items",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "e1")
                                .put("summary", "Hop YHCT")
                                .put("hangoutLink", "https://meet.google.com/abc-defg-hij")
                                .put("start", JSONObject().put("dateTime", "2026-12-22T08:00:00+07:00")),
                        ),
                    )
                else ->
                    JSONObject().put(
                        "files",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "f1")
                                .put("name", "Bao cao ATTP")
                                .put("mimeType", "application/vnd.google-apps.document")
                                .put("modifiedTime", "2026-12-21T10:00:00Z")
                                .put("webViewLink", "https://docs.google.com/document/d/f1"),
                        ),
                    )
            }
        }
        val thu = GoogleApi.docThuMoi("tok", 5, fetcher)
        assertEquals(1, thu.size)
        assertEquals("Thong bao hop khoa", thu[0].tieuDe)

        val lich = GoogleApi.docLichSapToi("tok", "2026-12-21T00:00:00Z", 5, fetcher)
        assertEquals(1, lich.size)
        assertEquals("https://meet.google.com/abc-defg-hij", lich[0].linkHop)

        val tep = GoogleApi.timTepDrive("tok", "ATTP", 5, fetcher)
        assertEquals(1, tep.size)
        assertEquals("Google Docs", tep[0].loai)

        var capturedUrl = ""
        val draftId = GoogleApi.soanNhapThu("tok", "s@hiu.vn", "Moi hop", "Kinh moi anh chi") { u, _, b ->
            capturedUrl = u
            assertTrue(b.getJSONObject("message").getString("raw").isNotBlank())
            JSONObject().put("id", "draft_123")
        }
        assertEquals("draft_123", draftId)
        assertTrue(capturedUrl.endsWith("/drafts"))
    }

    @Test
    fun proHubSnap_parseDuLieuMayChuChinhXac() {
        val j = JSONObject()
            .put("ai", JSONArray().put(JSONObject().put("id", "claude").put("ok", true)).put(JSONObject().put("id", "gemini").put("ok", true)))
            .put("agents", JSONArray().put(JSONObject().put("id", "a1").put("ten", "Ban tin sang")))
            .put("soLichTuChay", 5)
            .put("mcp", JSONArray().put(JSONObject().put("id", "mcp-google").put("ten", "Google Bridge").put("bat", true)))
            .put("mayAo", JSONObject().put("ramDungGb", 8.2).put("ramTongGb", 23.0).put("chayLienTucGio", 500))
        val snap = ProHubSnap.parse(j)
        assertEquals(2, snap.aiOnline)
        assertEquals(2, snap.aiTong)
        assertEquals(1, snap.soAgent)
        assertEquals(5, snap.soLichTuChay)
        assertEquals(1, snap.mcp.size)
        assertTrue(snap.mayAoTomTat.contains("8.2/23.0 GB"))
    }

    @Test
    fun voiceRouter_dinhTuyenGoogleVaMcpVaAgent() {
        assertEquals(VoiceRouter.Target.Go(Screen.TOOLS), VoiceRouter.parse("mở kết nối google"))
        assertEquals(VoiceRouter.Target.Go(Screen.TOOLS), VoiceRouter.parse("mở google drive"))
        assertEquals(VoiceRouter.Target.Go(Screen.TOOLS), VoiceRouter.parse("kiểm tra gmail"))
        assertEquals(VoiceRouter.Target.Go(Screen.TOOLS), VoiceRouter.parse("mở mcp"))
        assertEquals(VoiceRouter.Target.Go(Screen.TOOLS), VoiceRouter.parse("mở kết nối agent"))
    }

    @Test
    fun paosSpring_tonTrongCheDoTatHieuUng() {
        assertEquals(0.975f, PaosSpring.PRESS_SCALE, 0.0001f)
        assertTrue(PaosSpring.floatSpec(true) is androidx.compose.animation.core.SpringSpec)
        assertTrue(PaosSpring.floatSpec(false) is androidx.compose.animation.core.TweenSpec)
    }

    @Test
    fun phanLuongVaBanDo_khongChanCauHoiTriTueGmailHoacSoanThao() {
        assertTrue(com.drtamphuc.aiteam.os.ai.PhanLuong.canTriTue("kiểm tra gmail hôm nay có thư gì quan trọng"))
        assertTrue(com.drtamphuc.aiteam.os.ai.PhanLuong.canTriTue("soạn giúp anh kế hoạch giảng dạy tuần tới"))
        assertTrue(com.drtamphuc.aiteam.os.ai.PhanLuong.canTriTue("tìm hiểu về bài thuốc Lục vị địa hoàng hoàn"))
        assertTrue(com.drtamphuc.aiteam.os.ai.PhanLuong.canTriTue("góp ý giúp anh giao diện này"))
        assertEquals(null, com.drtamphuc.aiteam.os.brain.BanDoTinhNang.traLoi("hôm nay có mail gì quan trọng không"))
        assertTrue(com.drtamphuc.aiteam.os.brain.TroLyBrain.laKeDonHoacChanDoan("kê đơn thuốc hạ sốt cho tôi"))
        assertTrue(com.drtamphuc.aiteam.os.brain.TroLyBrain.laKeDonHoacChanDoan("tôi bị bệnh gì khi đau ngực"))
        assertFalse(com.drtamphuc.aiteam.os.brain.TroLyBrain.laKeDonHoacChanDoan("lịch sử hình thành chữ Quốc ngữ là gì"))
        assertEquals("Kiến thức tham khảo chung", com.drtamphuc.aiteam.os.brain.TroLyBrain.NHAN_KIEN_THUC_CHUNG)
    }
}
