package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.data.DongBoTroLy
import com.drtamphuc.aiteam.os.data.DongBoTroLy.LuotNhan
import com.drtamphuc.aiteam.os.ui.LichSuTroLy.Cuoc
import com.drtamphuc.aiteam.os.ui.LichSuTroLy.Luot
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** D03: lượt Trợ lý đám mây gửi lên máy chủ không trùng, kéo về gộp đúng cuộc, cuộc AI trên máy không gửi. */
class DongBoTroLyTest {
    private val chu = Cuoc("c1700-m", "Hỏi", 1_000L, "chu", "th_abc", listOf(Luot("Hỏi 1", "Đáp 1"), Luot("Hỏi 2", "Đáp 2")))

    /** Máy chủ trả lại đúng các lượt đã nhận (giả lập GET /api/tro-ly/lich-su). */
    private fun tuMayChu(ds: List<DongBoTroLy.LuotGui>) = ds.map { LuotNhan(it.id, it.vai, it.chu, it.luc, it.viec) }

    @Test fun maLuotCoDinhTheoCuocVaThuTu() {
        val g = DongBoTroLy.luotCanGui(chu)
        assertEquals(listOf("c1700:0:h", "c1700:0:d", "c1700:1:h", "c1700:1:d"), g.map { it.id })
        assertEquals(listOf("nguoi", "tro-ly", "nguoi", "tro-ly"), g.map { it.vai })
        assertTrue(g.all { it.viec == "th_abc" })
        assertEquals(g, DongBoTroLy.luotCanGui(chu)) // gửi lại cùng mã: máy chủ chống trùng
        assertEquals(listOf("c1700:1:h", "c1700:1:d"), DongBoTroLy.luotCanGui(chu, 1).map { it.id })
        assertTrue(g.all { Regex("^[A-Za-z0-9_.:-]{6,80}$").matches(it.id) })
    }

    @Test fun cuocTrenMayVaLuotChuaTraLoiKhongGui() {
        assertTrue(DongBoTroLy.luotCanGui(chu.copy(kieu = "may")).isEmpty())
        val chuaXong = chu.copy(luot = listOf(Luot("Hỏi", "")))
        assertTrue(DongBoTroLy.luotCanGui(chuaXong).isEmpty())
    }

    @Test fun khoaCuocAnToanVoiMaLa() {
        assertEquals("a_b_c", DongBoTroLy.khoa("a b/c"))
        assertEquals(60, DongBoTroLy.khoa("x".repeat(100)).length)
        assertEquals("cuoc", DongBoTroLy.khoa(""))
    }

    @Test fun jsonGuiDungHopDongMayChu() {
        val j = DongBoTroLy.jsonGui(DongBoTroLy.luotCanGui(chu), "Pixel 8")
        assertEquals("chu", j.getString("tk"))
        assertEquals("Pixel 8", j.getString("thietBi"))
        val l0 = j.getJSONArray("luot").getJSONObject(0)
        assertEquals("c1700:0:h", l0.getString("id")); assertEquals("nguoi", l0.getString("vai")); assertEquals("Hỏi 1", l0.getString("chu")); assertEquals("th_abc", l0.getString("viec"))
    }

    @Test fun hangChoBoTrungVaGioiHan() {
        val g = DongBoTroLy.luotCanGui(chu)
        val cho = DongBoTroLy.themCho(DongBoTroLy.themCho(emptyList(), g), g)
        assertEquals(4, cho.size)
        val nhieu = (0 until 1200).map { DongBoTroLy.LuotGui("k:$it:h", "nguoi", "c$it", it.toLong(), null) }
        val gioi = DongBoTroLy.themCho(emptyList(), nhieu)
        assertEquals(DongBoTroLy.TOI_DA_CHO, gioi.size)
        assertEquals("k:1199:h", gioi.last().id)
    }

    @Test fun docPhanHoiMayChuBoLuotHong() {
        val j = JSONObject("""{"ok":true,"luot":[{"id":"c1700:0:h","vai":"nguoi","chu":"Hỏi 1","luc":1},{"id":"x","vai":"la","chu":"?"},{"id":"y","vai":"tro-ly","chu":""}],"moc":5}""")
        assertEquals(listOf("c1700:0:h"), DongBoTroLy.docLuot(j).map { it.id })
        assertTrue(DongBoTroLy.docLuot(null).isEmpty())
    }

    @Test fun keoVeLuotCuaChinhMinhKhongDoiGi() {
        val nhom = DongBoTroLy.gom(tuMayChu(DongBoTroLy.luotCanGui(chu)))
        assertEquals(1, nhom.size)
        assertEquals("c1700", nhom[0].khoa)
        assertEquals(chu.luot, nhom[0].luot)
        val ds = listOf(chu)
        assertSame(ds, DongBoTroLy.gopCuoc(ds, nhom))
    }

    @Test fun keoVeLuotMoiTuThietBiKhacGopVaoDungCuoc() {
        val dai = chu.copy(luot = chu.luot + Luot("Hỏi 3 trên laptop", "Đáp 3"))
        val nhom = DongBoTroLy.gom(tuMayChu(DongBoTroLy.luotCanGui(dai)).shuffled(java.util.Random(7)))
        val kq = DongBoTroLy.gopCuoc(listOf(chu), nhom)
        assertEquals(1, kq.size)
        assertEquals(3, kq[0].luot.size)
        assertEquals("Hỏi 3 trên laptop", kq[0].luot[2].hoi)
        assertEquals("th_abc", kq[0].thread)
    }

    @Test fun cuocChuaCoTrenMayDuocThemVoiMaGocDung() {
        val la = listOf(
            LuotNhan("pwa-1", "nguoi", "Câu từ laptop", 10, "th_moi"),
            LuotNhan("pwa-2", "tro-ly", "Trả lời", 11, "th_moi"),
            LuotNhan("pwa-3", "nguoi", "Câu chưa trả lời", 12, "th_moi"),
        )
        val kq = DongBoTroLy.gopCuoc(listOf(chu), DongBoTroLy.gom(la))
        assertEquals(2, kq.size)
        val moi = kq.first { it.thread == "th_moi" }
        assertEquals("chu", moi.kieu)
        assertEquals("th_moi", moi.maGoc)
        assertEquals(listOf(Luot("Câu từ laptop", "Trả lời")), moi.luot)
    }

    @Test fun gopLuotGiuThuTuTrenMayThemLuotThieu() {
        val a = listOf(Luot("1", "a"), Luot("2", "b"))
        assertSame(a, DongBoTroLy.gopLuot(a, listOf(Luot("1", "a"))))
        assertEquals(a + Luot("3", "c"), DongBoTroLy.gopLuot(a, listOf(Luot("2", "b"), Luot("3", "c"))))
    }
}
