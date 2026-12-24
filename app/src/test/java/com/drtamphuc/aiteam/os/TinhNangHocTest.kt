package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.lesson.DocPdf
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TheOn
import com.drtamphuc.aiteam.os.lesson.TimBuoi
import com.drtamphuc.aiteam.os.lesson.TomTatHoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Gom 15/12: đọc chữ trong PDF, thẻ ôn, tìm trong mọi buổi, nhận khóa Gemini. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TinhNangHocTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private fun meta(token: String, title: String, tomTat: String? = null, loiChep: String? = null, pdf: String? = null) =
        LessonStore.Meta(token, "Buổi học: $title", 1L, pdf, emptyList(), "", ketThuc = true, tomTat = tomTat, loiChep = loiChep)

    @Test fun chuTrongPdfGhiSoTrangVaDuaVaoLoiTomTat() {
        val chu = DocPdf.ghep(listOf("Tâm chủ huyết mạch", "  ", "Can chủ sơ tiết"))
        assertEquals("[Trang 1]\nTâm chủ huyết mạch\n\n[Trang 3]\nCan chủ sơ tiết", chu)
        val m = meta("a", "Tạng phủ")
        assertFalse(TomTatHoc.duDuLieu(null, m, "", null))
        assertTrue(TomTatHoc.duDuLieu(null, m, "", "[Trang 1]\n" + "Tâm chủ huyết mạch. ".repeat(20)))
        assertTrue(TomTatHoc.loi(m, null, "", chu).contains("[Trang 3]\nCan chủ sơ tiết"))
    }

    @Test fun docPdfMotLanRoiDungBanDaLuu() {
        val pdf = LessonStore.pdf(ctx, "bai.pdf").apply { writeText("x") }
        kotlinx.coroutines.runBlocking {
            DocPdf.doc(ctx, pdf.name, { _, _ -> }) { _, xong -> listOf("Trang một", "Trang hai").also { xong(2, 2) } }
            var lan = 0
            val lai = DocPdf.doc(ctx, pdf.name, { _, _ -> }) { _, _ -> lan++; emptyList() }
            assertEquals(0, lan)
            assertTrue(lai.contains("[Trang 2]\nTrang hai"))
        }
        assertTrue(DocPdf.daDoc(ctx, pdf.name)!!.startsWith("[Trang 1]"))
    }

    @Test fun theOnLayTuDinhNghiaVaCauHoi() {
        val md = "## Ý chính\n- không phải thẻ\n\n## Định nghĩa\n- **Sơ tiết**: điều đạt khí cơ\n- **Tàng thần** – chứa thần minh\n\n## Câu hỏi ôn\n1. Tâm chủ gì? Đáp án: huyết mạch\n2. **Can tàng gì?**\n   Đáp: huyết\n- Câu không có đáp án?"
        val the = TheOn.tach(md)
        assertEquals(listOf("Sơ tiết", "Tàng thần", "Tâm chủ gì?", "Can tàng gì?"), the.map { it.truoc })
        assertEquals(listOf("điều đạt khí cơ", "chứa thần minh", "huyết mạch", "huyết"), the.map { it.sau })
    }

    @Test fun lichTheNhoThiGianDanQuenThiLamLai() {
        val nay = LocalDate.of(2026, 12, 15)
        val the = TheOn.The("Sơ tiết", "điều đạt")
        assertTrue(TheOn.denHan(ctx, "a", the, nay))
        TheOn.cham(ctx, "a", the, true, nay)
        assertFalse(TheOn.denHan(ctx, "a", the, nay))
        assertTrue(TheOn.denHan(ctx, "a", the, nay.plusDays(1)))
        TheOn.cham(ctx, "a", the, true, nay.plusDays(1))
        assertFalse(TheOn.denHan(ctx, "a", the, nay.plusDays(3)))
        assertTrue(TheOn.denHan(ctx, "a", the, nay.plusDays(4)))
        TheOn.cham(ctx, "a", the, false, nay.plusDays(4))
        assertTrue(TheOn.denHan(ctx, "a", the, nay.plusDays(4)))
    }

    @Test fun timTrongMoiBuoiKhongCanGoDau() {
        val ds = listOf(meta("a", "Tạng phủ", tomTat = "- Tâm chủ huyết mạch"), meta("b", "Phóng xạ", loiChep = "Đồng vị Tc-99m dùng xạ hình."), meta("c", "Khác"))
        assertEquals("b", TimBuoi.tim(ds, "tc-99m") { null }.single().buoi.token)
        val kq = TimBuoi.tim(ds, "huyet mach") { null }.single()
        assertEquals("a", kq.buoi.token)
        assertTrue(kq.trich.contains("huyết mạch"))
        assertEquals("c", TimBuoi.tim(ds, "thận dương") { if (it.token == "c") "[Trang 4]\nThận dương hư" else null }.single().buoi.token)
        assertTrue(TimBuoi.tim(ds, "   ") { null }.isEmpty())
    }

    @Test fun nhanDungKhoaGemini() {
        assertEquals("AIza" + "b".repeat(35), KeyVault.khoaGemini("  AIza" + "b".repeat(35) + "\n"))
        assertEquals(null, KeyVault.khoaGemini("s" + "k-abcdefghijklmnopqrstuvwxyz012345"))
        assertEquals(null, KeyVault.khoaGemini("đoạn chữ thường vừa chép"))
    }
}
