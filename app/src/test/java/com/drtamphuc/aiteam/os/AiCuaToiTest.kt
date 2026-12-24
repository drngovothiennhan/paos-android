package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.AiCuaToi
import com.drtamphuc.aiteam.os.ai.AiCuaToi.Viec
import com.drtamphuc.aiteam.os.ai.Providers
import com.drtamphuc.aiteam.os.ai.Providers.Nha
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quy định 21/12: bản chuẩn nối được khóa nào thì mở tính năng AI tương ứng; cần máy chủ thì chỉ cách tự dựng. */
class AiCuaToiTest {
    @Test fun chiCoDeepSeekThiMoChuKhongMoAnhTraMangChepLoi() {
        val b = AiCuaToi.bang(setOf(Nha.DEEPSEEK)).associateBy { it.tinhNang.id }
        assertEquals(Nha.DEEPSEEK, b["tro-chuyen"]!!.nha)
        assertEquals(Nha.DEEPSEEK, b["soan-thao"]!!.nha)
        assertEquals(Nha.DEEPSEEK, b["doc-tep"]!!.nha)
        assertNull(b["doc-anh"]!!.nha)
        assertNull(b["tra-mang"]!!.nha)
        assertNull(b["chep-loi"]!!.nha)
        assertEquals("Gemini", b["tra-mang"]!!.canKhoa)
    }

    @Test fun coGeminiThiMoDuSauTinhNang() {
        assertTrue(AiCuaToi.bang(setOf(Nha.GEMINI)).all { it.nha == Nha.GEMINI })
    }

    @Test fun chuaNoiGiThiKhoaHet() {
        assertTrue(AiCuaToi.bang(emptySet()).all { it.nha == null })
        assertTrue(AiCuaToi.vanBan(emptySet()).startsWith("Bạn chưa nối AI nào"))
    }

    @Test fun cauNhanhDungHangReTruocViecLonDungClaudeTruoc() {
        val co = setOf(Nha.CLAUDE, Nha.DEEPSEEK, Nha.GEMINI)
        assertEquals(listOf(Nha.DEEPSEEK, Nha.GEMINI, Nha.CLAUDE), AiCuaToi.chon(co, Viec.NHANH))
        assertEquals(listOf(Nha.CLAUDE, Nha.GEMINI, Nha.DEEPSEEK), AiCuaToi.chon(co, Viec.LON))
        assertEquals(listOf(Nha.GEMINI, Nha.CLAUDE), AiCuaToi.chon(co, Viec.ANH))
        assertEquals(listOf(Nha.GEMINI), AiCuaToi.chon(co, Viec.TRA_MANG))
    }

    @Test fun phanLoaiCau() {
        assertEquals(Viec.NHANH, AiCuaToi.phanLoai("27 nhân 15 bằng mấy", false, false))
        assertEquals(Viec.LON, AiCuaToi.phanLoai("Soạn công văn xin nghỉ phép", false, false))
        assertEquals(Viec.LON, AiCuaToi.phanLoai("Giúp tôi", coTep = true, coAnh = false))
        assertEquals(Viec.ANH, AiCuaToi.phanLoai("Ảnh này là gì", coTep = true, coAnh = true))
        assertEquals(Viec.TRA_MANG, AiCuaToi.phanLoai("Giá vàng hôm nay bao nhiêu", false, false))
        assertEquals(Viec.TRA_MANG, AiCuaToi.phanLoai("tra mạng tin tức y tế", false, false))
    }

    @Test fun vanBanLietKeMoKhoaVaCanMayChu() {
        val t = AiCuaToi.vanBan(setOf(Nha.DEEPSEEK))
        assertTrue(t, t.contains("Đang dùng được:") && t.contains("Trò chuyện, hỏi nhanh (DeepSeek)"))
        assertTrue(t, t.contains("Tra mạng có dẫn nguồn: cần khóa Gemini"))
        assertTrue(t, t.contains("Cần máy chủ riêng") && t.contains("Chrome Remote Desktop"))
    }

    @Test fun ghiChuNoiRoThieuKhoa() {
        assertTrue(AiCuaToi.ghiChu(Viec.TRA_MANG, setOf(Nha.CLAUDE), Nha.CLAUDE).contains("nối thêm khóa Gemini"))
        assertFalse(AiCuaToi.ghiChu(Viec.NHANH, setOf(Nha.CLAUDE), Nha.CLAUDE).contains("nối thêm"))
    }

    @Test fun luotTruocVaAnhVaoDungChoTungHang() {
        val ls = listOf(Providers.Luot("Tôi tên Lan", "Chào Lan"))
        val anh = Providers.Anh("image/jpeg", byteArrayOf(1, 2, 3))
        val oa = JSONObject(Providers.dung(Nha.OPENAI, "m", "sys", "Ảnh gì?", "k", ls, anh).body).getJSONArray("messages")
        assertEquals(4, oa.length())
        assertEquals("assistant", oa.getJSONObject(2).getString("role"))
        assertEquals("image_url", oa.getJSONObject(3).getJSONArray("content").getJSONObject(1).getString("type"))
        // DeepSeek không đọc ảnh: chỉ gửi chữ.
        val ds = JSONObject(Providers.dung(Nha.DEEPSEEK, "m", "sys", "Ảnh gì?", "k", ls, anh).body).getJSONArray("messages")
        assertEquals("Ảnh gì?", ds.getJSONObject(3).getString("content"))
        val an = JSONObject(Providers.dung(Nha.CLAUDE, "m", "sys", "Ảnh gì?", "k", ls, anh).body).getJSONArray("messages")
        assertEquals("image", an.getJSONObject(2).getJSONArray("content").getJSONObject(0).getString("type"))
        val ge = JSONObject(Providers.dung(Nha.GEMINI, "m", "sys", "Ảnh gì?", "k", ls, anh, traMang = true).body)
        assertEquals("model", ge.getJSONArray("contents").getJSONObject(1).getString("role"))
        assertTrue(ge.getJSONArray("contents").getJSONObject(2).getJSONArray("parts").getJSONObject(0).has("inline_data"))
        assertTrue(ge.getJSONArray("tools").getJSONObject(0).has("google_search"))
        // Không tra mạng thì không gửi công cụ.
        assertFalse(JSONObject(Providers.dung(Nha.GEMINI, "m", "sys", "x", "k").body).has("tools"))
    }

    @Test fun geminiTraMangKemNguon() {
        val json = """{"candidates":[{"content":{"parts":[{"text":"Giá vàng hôm nay tăng."}]},
            "groundingMetadata":{"groundingChunks":[{"web":{"uri":"https://a.vn/1","title":"Báo A"}},{"web":{"uri":"https://a.vn/1","title":"Báo A"}},{"web":{"uri":"https://b.vn","title":"B"}}]}}]}"""
        val t = Providers.doc(Nha.GEMINI, json)
        assertTrue(t, t.startsWith("Giá vàng hôm nay tăng.\n\nNguồn:"))
        assertEquals(2, Regex("\\]\\(https").findAll(t).count())
    }

    @Test fun banDoTraLoiCauHoiAiCuaToi() {
        assertEquals("ai-cua-toi", com.drtamphuc.aiteam.os.brain.BanDoTinhNang.traLoi("tôi dùng được AI gì")?.id)
        assertEquals("ai-cua-toi", com.drtamphuc.aiteam.os.brain.BanDoTinhNang.traLoi("tính năng AI của tôi")?.id)
    }

    @Test fun geminiChamThiDoiBanNhe() {
        val chinh = Nha.GEMINI.modelMacDinh
        assertEquals(listOf(AiCuaToi.GEMINI_NHE, chinh), AiCuaToi.mauThu(Nha.GEMINI, Viec.NHANH, chinh).map { it.first })
        assertEquals(listOf(chinh, AiCuaToi.GEMINI_NHE), AiCuaToi.mauThu(Nha.GEMINI, Viec.LON, chinh).map { it.first })
        assertEquals("tu-chon", AiCuaToi.mauThu(Nha.GEMINI, Viec.NHANH, "tu-chon")[0].first)
        assertEquals(1, AiCuaToi.mauThu(Nha.GEMINI, Viec.LON, AiCuaToi.GEMINI_NHE).size)
        assertEquals(1, AiCuaToi.mauThu(Nha.CLAUDE, Viec.LON, "m").size)
        assertTrue(AiCuaToi.nenDoiMau(java.net.SocketTimeoutException()))
        assertTrue(AiCuaToi.nenDoiMau(Providers.LoiHang(429, "x")))
        assertFalse(AiCuaToi.nenDoiMau(Providers.LoiHang(401, "x")))
        fun nghi(m: String, n: Boolean) = JSONObject(Providers.dung(Nha.GEMINI, m, "s", "x", "k", nhanh = n).body).has("generationConfig")
        assertTrue(nghi(chinh, true)); assertFalse(nghi(chinh, false)); assertFalse(nghi(AiCuaToi.GEMINI_NHE, true))
    }
}
