package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.drtamphuc.aiteam.os.lesson.*
import com.drtamphuc.aiteam.os.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

/** Trợ lý học tập: lời chép sạch, tóm tắt không sót ý, trợ giảng nhắn tin bám slide và lời thầy cô. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w392dp-h850dp-xhdpi", application = Application::class)
class HocDuYTest {
    @get:Rule(order = 0) val dong = object : org.junit.rules.ExternalResource() { override fun after() = com.drtamphuc.aiteam.os.data.OsDb.reset() }
    @get:Rule(order = 1) val man = createComposeRule()
    private val c get() = RuntimeEnvironment.getApplication()

    @Test fun locCauQuangCaoGiuLoiGiang() {
        listOf("Hãy subscribe cho kênh Ghiền Mì Gõ Để không bỏ lỡ những video hấp dẫn", "Các bạn hãy đăng ký kênh để ủng hộ kênh của chúng mình nhé.", "Cảm ơn các bạn đã theo dõi và hẹn gặp lại.", "HÃY ĐĂNG KÝ KÊNH ĐỂ ỦNG HỘ MÌNH NHÉ!")
            .forEach { assertEquals(it, "", LocAoGiac.loc(it).filter { x -> x.isLetter() }) }
        listOf("Các em đăng ký kiểm tra lại vào thứ sáu nhé.", "Kênh động mạch phổi, còn ống động mạch.", "Cảm ơn các bạn đã trả lời.").forEach { assertEquals(it, LocAoGiac.loc(it)) }
        assertEquals("[00:01] Sỏi niệu quản\n[01:00] Đau quặn", LocAoGiac.loc("[00:01] Sỏi niệu quản\n[00:30] Hãy subscribe cho kênh La La School Để không bỏ lỡ những video hấp dẫn.\n[01:00] Đau quặn"))
    }

    private val y60 = (1..60).map { "Y%02d".format(it) }
    private val bai60 = y60.mapIndexed { i, y -> "[%02d:00] %s ".format(i, y) + "lời giảng dài dòng về bệnh học. ".repeat(12) }.joinToString("\n")
    private fun ma(t: String) = Regex("Y\\d\\d").findAll(t).map { it.value }.toSet()

    @Test fun tomTatKhongSotYDuAiRutThieu() = runBlocking {
        val r = TomTatHoc.tomTatDu("Thử", bai60, "[Trang 1]\nSỏi", "", 5_000) { l ->
            val goc = l.substringAfter("=== LỜI GIẢNG ĐÃ CHÉP ===", "")
            when {
                l.startsWith("Rút") -> if (goc.isEmpty()) "TRỐNG" else "### Mục\n" + ma(goc).filterIndexed { i, _ -> i % 5 != 0 }.joinToString("\n") { "- $it" }
                l.startsWith("So bản") -> { val co = ma(l.substringAfter("=== BẢN RÚT ===").substringBefore("=== LỜI GIẢNG")); (ma(goc) - co).joinToString("\n") { "- $it bù" }.ifBlank { "ĐỦ" } }
                else -> "## Ý chính\n- Y01 cốt lõi\n\n## Câu hỏi ôn\n1. Hỏi? — Đáp"
            }
        }
        val gon = TomTatHoc.lamGon(r.md)
        assertTrue(r.phan >= 4); assertEquals(0, r.hong); assertEquals(y60.toSet(), ma(gon)); assertTrue(gon.startsWith("## Ý chính")); assertTrue(gon.contains(TomTatHoc.MUC_DAY_DU))
        val hong = TomTatHoc.tomTatDu("Thử", bai60, null, "", 5_000) { l -> if (l.contains("Y01 ")) error("bận"); if (l.startsWith("So")) "ĐỦ" else "### M\n- có ý" }
        assertEquals(1, hong.hong); assertTrue(hong.md.contains("Chưa đủ: 1/"))
    }

    private val slide = "[Trang 1]\nSỎI TIẾT NIỆU\n\n[Trang 2]\nSỏi niệu quản: cơn đau quặn thận, lan xuống bẹn bìu, tiểu máu. Nguyên nhân ứ nước do tắc nghẽn đường niệu trên, siêu âm thấy giãn đài bể thận.\n\n[Trang 3]\nSỏi bàng quang: tiểu tắc giữa dòng, tiểu buốt, bàn tay khai ở trẻ em. Chẩn đoán bằng siêu âm và chụp bụng không chuẩn bị."
    @Test fun chiaPhanTheoSlideKhongMatCau() {
        val loi = "[00:10] Rồi hôm nay học sỏi niệu quản, đau quặn thận lan xuống bẹn nha.\n[05:00] Tiểu tắc giữa dòng là sỏi bàng quang, trẻ em có bàn tay khai.\n[06:00] Cái này thi đó nha."
        val theoGio = GiangBai.chiaPhan(slide, loi, listOf(0 to 2, 290 to 3)); assertEquals(listOf(2, 3), theoGio.map { it.trang })
        assertTrue(theoGio[0].slide.contains("SỎI TIẾT NIỆU")); assertTrue(theoGio[1].loi.contains("thi đó"))
        // Mở một trang rồi để yên: so chữ vẫn xếp đúng trang.
        val theoChu = GiangBai.chiaPhan(slide, loi, listOf(0 to 1)); assertEquals(listOf(2, 3), theoChu.map { it.trang }); assertTrue(theoChu[1].loi.contains("bàn tay khai"))
        val dai = GiangBai.chiaPhan(null, bai60, emptyList()); assertEquals(y60.toSet(), ma(dai.joinToString { it.loi })); assertTrue(dai.size > 5)
        assertEquals(y60.toSet(), ma(GiangBai.chiaPhan(slide, bai60, listOf(0 to 1)).joinToString { it.loi }))
    }

    @Test fun troChuyenVoiTroGiang() {
        val loi = ("[00:10] Rồi, hôm nay học sỏi niệu quản, đau quặn thận lan xuống bẹn nha các bạn. ".repeat(25)).trim()
        LessonStore.save(c, LessonStore.Meta("gb1", "Cuộc họp: Ngoại cơ sở II", 1_000L, null, emptyList(), "", ketThuc = true, loiChep = loi))
        val cau = mutableListOf<Pair<String, String>>()
        var m by androidx.compose.runtime.mutableStateOf(LessonStore.get(c, "gb1")!!)
        val p = PhienNhan(c, "gb1", { m }, { m = it; LessonStore.save(c, it) }) { sys, l -> cau += sys to l
            when { l.startsWith("Đọc lời giảng") -> "- Hay nói \"rồi\", gọi lớp là \"các bạn\", cuối câu thêm \"nha\"."
                l.startsWith("Người học vừa nhắn") -> "Đúng rồi nha. **Đau quặn thận** lan xuống bẹn bìu."
                else -> "Rồi, bài này mình học **sỏi tiết niệu** nha.\n---\nSỏi niệu quản làm tắc đường niệu trên, nên cơn đau **quặn từng cơn** ở hông lưng, lan xuống bẹn.\n---\nThử nhớ lại: đau lan xuống đâu?" } }
        man.setContent { OsTheme { androidx.compose.material3.Surface { GiangBaiChat(p, m, slide, loi, "", null, false, {}, {}) } } }
        man.onNodeWithText("Bắt đầu giảng").performClick()
        man.waitUntil(10_000) { !p.dang && p.tin.size == 3 }
        assertTrue("học cách giảng trước khi giảng", cau[0].second.startsWith("Đọc lời giảng")); assertTrue(cau[1].first.contains("gọi lớp là")); assertTrue(cau[1].second.contains("=== LỜI THẦY CÔ ==="))
        man.onNodeWithText("Hỏi hoặc trả lời trợ giảng…").performTextInput("lan xuống bẹn bìu"); man.onNodeWithText("Gửi").performClick()
        man.waitUntil(10_000) { !p.dang && p.tin.size == 5 }
        assertEquals("cách giảng chỉ rút một lần", 3, cau.size); assertTrue(cau[2].second.contains("Trợ giảng: Thử nhớ lại"))
        man.waitForIdle(); man.onRoot().captureRoboImage("build/anh/giang-bai.png")
        assertEquals("đóng app mở lại vẫn còn", 5, GiangBai.doc(LessonStore.get(c, "gb1")!!.giang[GiangBai.KHOA_CHAT]).size)
    }
}
