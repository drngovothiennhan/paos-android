package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Nguon
import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.Prompt
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.brain.BamTriThuc
import com.drtamphuc.aiteam.os.brain.PaosKho
import com.drtamphuc.aiteam.os.data.Memory
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * Ma trận nghiệm thu 420 lượt, nhóm "Trí nhớ và nguồn" (M1–M5): phần chạy được bằng JVM trên đường mã thật
 * (SkillPack/Kho tri thức .paos, Prompt.system với ghi nhớ đã duyệt, Nguon.gom, BamTriThuc).
 * Hành vi ma trận yêu cầu mà mã chưa có nằm ở [NghiemThuLoiCanSuaTest] (đang @Ignore, bỏ @Ignore khi sửa).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NghiemThuTriNhoTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    private val giaoTrinh = Passage(
        "Giáo trình Bệnh học YHCT 2024.pdf",
        "Thạch lâm: đau tức hạ vị, tiểu buốt, tiểu ra sỏi; pháp trị thanh nhiệt lợi thấp, thông lâm bài thạch.",
    )
    private val khac = Passage("Giáo trình Châm cứu 2023.pdf", "Huyệt Hợp cốc nằm giữa xương bàn tay thứ nhất và thứ hai.")
    private fun goi(vararg p: Passage) = SkillPack("v1", "", emptyList(), p.toList())

    @Before fun sach() = SkillPack.invalidate()

    /** M2-09: nguồn mới (giáo trình) được đưa kèm đúng tên tệp nguồn, câu trả lời gom nguồn ở cuối. */
    @Test fun m2_09_giaoTrinhTrongPhienDanNguon() {
        val c = goi(giaoTrinh, khac).context("thạch lâm là gì", 1500)
        assertTrue(c, c.contains("[Giáo trình Bệnh học YHCT 2024.pdf]"))
        assertTrue(c.contains("thông lâm bài thạch"))
        assertFalse("không kèm đoạn lạc đề", c.contains("Hợp cốc"))
        val traLoi = Nguon.gom("Thạch lâm là chứng tiểu ra sỏi [Giáo trình Bệnh học YHCT 2024.pdf].")
        assertTrue(traLoi.endsWith("**Nguồn:**\n- [Giáo trình Bệnh học YHCT 2024.pdf]"))
    }

    /** M2-11 / M5-11: hỏi diễn đạt khác (không dấu) vẫn ra đúng đoạn và đúng nguồn. */
    @Test fun m2_11_hoiKhongDauVanRaCungNguon() {
        val c = goi(giaoTrinh, khac).context("thach lam la gi", 1500)
        assertTrue(c, c.contains("[Giáo trình Bệnh học YHCT 2024.pdf]"))
    }

    /** M5-09/M5-11: thiếu nguồn → ngữ cảnh rỗng, câu hỏi gửi đi không kèm "tài liệu", lời đáp nói rõ chưa có căn cứ. */
    @Test fun m5_09_thieuNguonNoiRoKhongCoCanCu() {
        val p = goi(giaoTrinh, khac)
        assertEquals("", p.context("giá vàng hôm nay bao nhiêu", 1500))
        assertEquals("giá vàng hôm nay bao nhiêu", Prompt.withSources("giá vàng hôm nay bao nhiêu", p, 1500))
        val loi = BamTriThuc.hoiXinPhep("sếp")
        assertTrue(loi.contains("chưa có thông tin"))
        assertTrue(loi.contains("không đoán bừa"))
    }

    /** M2-10 / M5-10: sau khởi động lại (xoá bộ đệm trong RAM, đọc lại tệp gói) vẫn dẫn cùng nguồn; câu lạc đề vẫn rỗng. */
    @Test fun m2_10_sauKhoiDongLaiDocLaiGoiTuTep() {
        val j = JSONObject().put("phienBan", "v7").put("huongDan", "").put("kyNang", JSONArray())
            .put("taiLieu", JSONArray().put(JSONObject().put("src", giaoTrinh.src).put("text", giaoTrinh.text)))
        File(ctx.filesDir, "goi-ai-may.json").writeText(j.toString())
        val lan1 = SkillPack.load(ctx)!!.context("thạch lâm là gì", 1500)
        SkillPack.invalidate() // như tiến trình mới
        val lan2 = SkillPack.load(ctx)!!
        assertEquals("v7", lan2.version)
        assertEquals(lan1, lan2.context("thạch lâm là gì", 1500))
        assertTrue(lan1.contains("[${giaoTrinh.src}]"))
        assertEquals("", lan2.context("giá vàng hôm nay bao nhiêu", 1500))
    }

    /** M4-09/M4-10/M4-11: gỡ gói tri thức .paos → không còn trả đoạn đó, kể cả trong cùng phiên (bộ đệm bị huỷ) và sau khởi động lại. */
    @Test fun m4_09_goGoiPaosKhongTraLaiTuBoDem() {
        val dir = File(ctx.filesDir, "paos").apply { mkdirs() }
        File(dir, "giao-trinh-cu.jsonl").writeText(
            JSONObject().put("row", 0).put("dim", 0).put("half", false).put("nguon", "Giáo trình cũ — Thạch lâm")
                .put("text", "Thạch lâm: tiểu ra sỏi, đau quặn hạ vị; pháp trị thông lâm bài thạch.").toString(),
        )
        assertTrue(SkillPack.load(ctx)!!.context("thạch lâm là gì", 1500).contains("Giáo trình cũ"))
        PaosKho.go(ctx, "giao-trinh-cu")
        val trongPhien = SkillPack.load(ctx)?.context("thạch lâm là gì", 1500).orEmpty()
        assertFalse("trong phiên", trongPhien.contains("Giáo trình cũ"))
        assertFalse("hỏi không dấu", SkillPack.load(ctx)?.context("thach lam", 1500).orEmpty().contains("Giáo trình cũ"))
        SkillPack.invalidate()
        assertFalse("sau khởi động lại", SkillPack.load(ctx)?.context("thạch lâm là gì", 1500).orEmpty().contains("Giáo trình cũ"))
    }

    /** M2-13: ghi nhớ đã duyệt (Sở thích) liên quan thì vào lời nhắc, có nhãn nguồn; câu không liên quan thì không kèm. */
    @Test fun m2_13_soThichDaDuyetDuocDanKemNguon() {
        val nho = listOf(
            Memory("1", "Sếp thích bản tóm tắt dạng gạch đầu dòng, không phụ lục", "Sở thích", "2026-12-19T10:00:00Z"),
            Memory("2", "Họp giao ban khoa chuyển sang thứ Ba", "Quyết định cuộc họp", "2026-12-18T10:00:00Z"),
        )
        val s = Prompt.system(nho, emptyList(), "sếp thích tóm tắt dạng nào")
        assertTrue(s.contains("Ghi nhớ sếp đã duyệt"))
        assertTrue(s.contains("- Sở thích (ghi ngày 2026-12-19): Sếp thích bản tóm tắt dạng gạch đầu dòng"))
        // M5-13: câu không liên quan → không kèm ghi nhớ nào (không bịa căn cứ).
        assertFalse(Prompt.system(nho, emptyList(), "giá vàng").contains("Ghi nhớ sếp đã duyệt"))
    }

    /** M2-17: Quyết định cuộc họp đã duyệt được dẫn theo nhãn nguồn. */
    @Test fun m2_17_quyetDinhCuocHopDuocDan() {
        val nho = listOf(Memory("2", "Họp giao ban khoa chuyển sang thứ Ba hằng tuần", "Quyết định cuộc họp", "2026-12-18"))
        val s = Prompt.system(nho, emptyList(), "họp giao ban khoa vào thứ mấy")
        assertTrue(s, s.contains("- Quyết định cuộc họp (ghi ngày 2026-12-18): Họp giao ban khoa chuyển sang thứ Ba"))
    }
}
