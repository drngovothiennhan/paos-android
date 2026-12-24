package com.drtamphuc.aiteam.os

import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.brain.NaoHoc
import com.drtamphuc.aiteam.os.brain.NaoHoc.Viec
import com.drtamphuc.aiteam.os.brain.SoNao
import com.drtamphuc.aiteam.os.data.ChuKin
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class HocLichSuTest {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    @Before fun sach() {
        val k = javax.crypto.spec.SecretKeySpec(ByteArray(32) { 7 }, "AES"); ChuKin.layKhoa = { k }
        SoNao.quenBoNho(); SoNao.xoaHet(c); SoNao.datBat(c, true); c.getSharedPreferences("paos_nao_hoc", 0).edit().remove("moc_ls").commit()
    }
    private fun j(id: String, hoi: String, dap: String, luc: Long, doi: JSONObject.() -> Unit = {}) =
        JSONObject().put("id", id).put("status", "done").put("command", hoi).put("report", dap).put("finishedAt", luc).apply(doi)

    @Test fun hocTuMoiMayVaBoViecKhongHop() {
        val ds = JSONArray(listOf(
            j("a", "Viết tin nhắn rủ Lan đi quán trà", "Lan ơi, đi quán trà với mình nhé.", 10),
            j("b", "Thủ đô nước Úc là thành phố nào", "Thủ đô nước Úc là Canberra.", 20),
            j("c", "Chấm bài cho AI trên máy. Với từng bài", "[]", 30),
            j("d", "Viết tin nhắn rủ Mai đi rạp phim", "Mai ơi, đi xem phim nhé.", 40) { put("files", JSONArray(listOf("ketqua/a.docx"))) },
            j("e", "Bệnh nhân đau đầu dùng thuốc gì", "Không rõ.", 50),
            j("f", "Viết tin nhắn rủ Hoa đi công viên", "Hoa ơi, đi công viên nhé.", 60) { put("status", "error") }))
        val lan = mutableListOf<Boolean>()
        assertEquals(2, SoNao.hocLichSu(c) { lan += it; ds })
        assertEquals(setOf("a", "b"), SoNao.tai(c).bai.map { it.id }.toSet()); assertEquals(2, SoNao.tai(c).de.size)
        assertEquals("lần sau chỉ lấy phần mới", 0, SoNao.hocLichSu(c) { lan += it; ds }); assertEquals(listOf(true, false), lan)
    }
    @Test fun dungLaiCauDaHoc() {
        SoNao.hocTu(c, "b", "Thủ đô nước Úc là thành phố nào", "Thủ đô nước Úc là Canberra.")
        assertEquals("Thủ đô nước Úc là Canberra.", SoNao.daHoc(c, "thủ đô nước Úc là thành phố nào vậy em"))
        assertNull(SoNao.daHoc(c, "Thủ đô nước Pháp là thành phố nào")); SoNao.datBat(c, false); assertNull(SoNao.daHoc(c, "Thủ đô nước Úc là thành phố nào"))
    }
    @Test fun baiSaiDuocLamLaiMaKhongCongDiemThi() {
        SoNao.hocTu(c, "a", "Viết tin nhắn rủ Lan đi quán trà", "Lan ơi, đi quán trà với mình nhé.")
        val d = SoNao.tai(c).de.single()
        SoNao.sua(c) { SoNao.ketQua(it, d, false, "Nhớ ghi rõ tên người nhận.", 1) }
        val s = SoNao.tai(c); assertTrue(s.de.single().lai); assertEquals(1, s.tien(Viec.SOAN_TIN).thi.size)
        assertTrue(SoNao.khoiNho(c, "Viết tin nhắn rủ Mai đi thư viện", false).contains("Nhớ ghi rõ tên người nhận"))
        SoNao.sua(c) { SoNao.ketQua(it, it.de.single(), true, "", 2) }
        val t = SoNao.tai(c); assertEquals(1 to 1, t.laiDung to t.laiTong); assertEquals("không cộng điểm thi", 1, t.tien(Viec.SOAN_TIN).thi.size); assertTrue(t.de.isEmpty())
        SoNao.quenBoNho(); assertEquals(t, SoNao.tai(c))
    }
}
