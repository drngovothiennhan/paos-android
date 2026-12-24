package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.brain.BanDoTinhNang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lỗi sếp báo 15/12: "bạn là ai" trả lời sang Trí nhớ; "cúc hoa là gì" lặp lại cùng một bài nhiều lần. */
class LocTrungTest {
    private val chuyenLuan = "Cúc hoa (Flos Chrysanthemi indici) — TVQK: ngọt, hơi đắng, mát; Phế, Can, Thận. CNCT: tán phong nhiệt, thanh Can minh mục."
    private val thucVat = "Cây thuốc họ Cúc — Cúc hoa (Chrysanthemum indicum L.): cây cao 0,5-1,4m phủ lông mềm trắng. Công năng: thanh nhiệt giải độc."

    private fun goi(vararg p: Pair<String, String>) = SkillPack("1", "", emptyList(), p.map { Passage(it.first, it.second) })
    private fun dem(s: String, x: String) = s.split(x).size - 1

    @Test fun mot_bai_nap_hai_lan_chi_tra_mot_lan() {
        val ra = goi(
            "y2-thuoc-giai-bieu.md" to chuyenLuan,
            "y2-thuc-vat-duoc.md" to thucVat,
            "Thực vật dược — Lớp Ngọc lan (Y2-HK2)" to thucVat,
            "Thuốc YHCT 1 — Thuốc Giải biểu (Y2-HK3)" to "$chuyenLuan ",
        ).context("cúc hoa là gì", 3000)
        assertEquals(ra, 1, dem(ra, "TVQK"))
        assertEquals(ra, 1, dem(ra, "Cây thuốc họ Cúc"))
        // Giữ nguồn ghi tên bài cho người đọc, bỏ nguồn trùng ghi tên tệp.
        assertFalse(ra, ra.contains(".md]"))
    }

    @Test fun hai_vi_thuoc_gan_giong_nhau_van_giu_ca_hai() {
        val ra = goi(
            "A — 1" to "Cúc hoa trắng: tán phong nhiệt, thanh Can minh mục, giải độc.",
            "B — 2" to "Cúc hoa vàng: tán phong nhiệt, thanh Can minh mục, giải độc.",
        ).context("cúc hoa là gì", 3000)
        assertTrue(ra, ra.contains("Cúc hoa trắng") && ra.contains("Cúc hoa vàng"))
    }

    @Test fun hoi_ban_la_ai_thi_tu_gioi_thieu() {
        for (q in listOf("bạn là ai", "Bạn là ai?", "em là ai vậy", "bạn tên gì", "ban la ai")) {
            val d = BanDoTinhNang.traLoi(q)
            assertTrue("$q → ${d?.loi}", d != null && d.loi.contains("PAOS") && !d.loi.contains("Trí nhớ") && d.lam == null)
        }
    }

    @Test fun hoi_ve_minh_van_vao_tri_nho() {
        assertEquals("tri-nho", BanDoTinhNang.traLoi("bạn biết tôi là ai không")?.id)
    }
}
