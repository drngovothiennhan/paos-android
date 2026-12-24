package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.ShareLauncherActivity
import com.drtamphuc.aiteam.os.ai.NhoAi
import com.drtamphuc.aiteam.os.ui.Handoff
import com.drtamphuc.aiteam.os.ui.NhanChiaSeScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.util.Xlsx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

/** Giai đoạn 1 "Nhờ AI": hỏi app AI có sẵn → nhận câu trả lời về PAOS → tạo Word/Excel. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class NhoAiTest {
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    private fun caiApp(goi: String, nhanChu: Boolean) {
        val pm = shadowOf(ctx.packageManager)
        val main = ComponentName(goi, "$goi.Main")
        pm.addActivityIfNotPresent(main)
        pm.addIntentFilterForActivity(main, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        if (nhanChu) pm.addIntentFilterForActivity(main, IntentFilter(Intent.ACTION_SEND).apply { addCategory(Intent.CATEGORY_DEFAULT); addDataType("text/plain") })
    }

    @Test fun chiHienAppDaCai() {
        assertTrue(NhoAi.daCai(ctx).isEmpty())
        caiApp("com.anthropic.claude", true)
        assertEquals(listOf("Claude"), NhoAi.daCai(ctx).map { it.ten })
    }

    @Test fun guiThangCauHoiNeuAppNhanChu() {
        caiApp("com.openai.chatgpt", true)
        val (i, chep) = NhoAi.lenh(ctx, NhoAi.daCai(ctx).single(), "Tóm tắt cảm mạo")!!
        assertEquals(Intent.ACTION_SEND, i.action)
        assertEquals("com.openai.chatgpt", i.`package`)
        assertEquals("Tóm tắt cảm mạo", i.getStringExtra(Intent.EXTRA_TEXT))
        assertEquals(false, chep)
    }

    @Test fun appKhongNhanChuThiChepRoiMo() {
        caiApp("com.google.android.apps.bard", false)
        val (i, chep) = NhoAi.lenh(ctx, NhoAi.daCai(ctx).single(), "hỏi")!!
        assertEquals(Intent.ACTION_MAIN, i.action)
        assertEquals(true, chep)
    }

    @Test fun chiaSeChuVaoManPaosKhongMoWeb() {
        val gui = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Câu trả lời dài")
        Robolectric.buildActivity(ShareLauncherActivity::class.java, gui).create()
        val mo = shadowOf(ctx).nextStartedActivity
        assertEquals(OsActivity::class.java.name, mo.component!!.className)
        assertEquals("nhan", mo.data!!.lastPathSegment)
        assertEquals("Câu trả lời dài", mo.getStringExtra("chiaSeChu"))
    }

    @Test fun manNhanCoNutTaoTep() {
        Handoff.nhan = "# Tiêu đề\nNội dung"
        compose.setContent { OsTheme { Surface { NhanChiaSeScreen(null) } } }
        compose.onNodeWithText("Tạo Word").assertExists()
        compose.onNodeWithText("Tạo Excel").assertExists()
        compose.onNodeWithText("Lưu vào Ghi chú").assertExists()
    }

    private fun doc(f: File, ten: String) = ZipFile(f).use { z -> z.getEntry(ten)?.let { e -> z.getInputStream(e).readBytes().toString(Charsets.UTF_8) } }

    @Test fun excelTuBangMarkdown() {
        val md = "Đây là bảng:\n\n| STT | Vị thuốc | Liều |\n|---|---|---|\n| 1 | **Quế chi** | 007 |\n| 2 | a <b> & =SUM(1) | 1,5 |\n\nHết."
        val f = Xlsx.ghi(md, File(ctx.cacheDir, "a.xlsx"))
        val s = doc(f, "xl/worksheets/sheet1.xml")!!
        assertEquals(3, s.split("<row ").size - 1)
        assertTrue(s.contains("<c r=\"A2\" s=\"1\"><v>1</v></c>"))
        assertTrue(s.contains(">Quế chi<"))
        assertTrue("số có 0 đầu giữ dạng chữ", s.contains(">007<"))
        assertTrue(s.contains("a &lt;b&gt; &amp; =SUM(1)"))
        assertTrue(!s.contains("<f>") && !s.contains("Hết"))
        assertNull(doc(f, "xl/worksheets/sheet2.xml"))
        listOf("[Content_Types].xml", "xl/workbook.xml", "xl/styles.xml", "xl/_rels/workbook.xml.rels", "_rels/.rels").forEach { p ->
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(doc(f, p)!!.byteInputStream())
        }
    }

    @Test fun excelHaiBangVaBangDanTuMangHinh() {
        val hai = Xlsx.ghi("|a|b|\n|-|-|\n|1|2|\n\nchữ\n\n|c|\n|-|\n|3|", File(ctx.cacheDir, "b.xlsx"))
        assertTrue(doc(hai, "xl/worksheets/sheet2.xml")!!.contains(">c<"))
        val tab = Xlsx.bang("Tên\tLiều\nQuế chi\t6")
        assertEquals(listOf(listOf(listOf("Tên", "Liều"), listOf("Quế chi", "6"))), tab)
    }

    @Test fun excelKhongCoBangThiMoiDongMotHang() {
        assertEquals(listOf(listOf(listOf("Một"), listOf("Hai"))), Xlsx.bang("# Một\n\n- Hai"))
    }

    @Test fun kyTuDieuKhienKhongLamHongTep() {
        val f = Xlsx.ghi("a\u0000b\u000bc", File(ctx.cacheDir, "c.xlsx"))
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(doc(f, "xl/worksheets/sheet1.xml")!!.byteInputStream())
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse("<r xmlns:w=\"x\">${com.drtamphuc.aiteam.os.util.Docx.body("a\u0000b")}</r>".byteInputStream())
    }
}
