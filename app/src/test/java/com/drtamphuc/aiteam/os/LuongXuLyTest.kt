package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.LuongXuLy
import com.drtamphuc.aiteam.os.ai.LuongXuLy.KetQuaOcr
import com.drtamphuc.aiteam.os.ai.LuongXuLy.Nguon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LuongXuLyTest {
    @Test fun riengTuKhongGuiGiongRaMang() {
        for (ghep in listOf(true, false)) {
            assertEquals(null, LuongXuLy.noiDoc(true, false, false, ghep))
            assertEquals(null, LuongXuLy.noiDoc(true, true, false, ghep))
            assertEquals(Nguon.MAY, LuongXuLy.noiDoc(true, true, true, ghep))
        }
        assertEquals(Nguon.MAY_CHU, LuongXuLy.noiDoc(false, false, false, true))
        assertEquals(Nguon.MAY, LuongXuLy.noiDoc(false, true, true, true))
    }

    @Test fun thuBrainV3PhaiTraDungNhan() {
        val bench = com.drtamphuc.aiteam.os.ai.ModelBench
        assertTrue(bench.ketQuaThuDinhTuyen("chuột tap").startsWith("Chưa đạt"))
        assertTrue(bench.ketQuaThuDinhTuyen("claude").startsWith("Chưa đạt"))
        assertTrue(bench.ketQuaThuDinhTuyen("codex").startsWith("Đạt"))
    }
    private val coDau = "Sỏi bàng quang gây đau tức vùng hạ vị, tiểu buốt, tiểu rắt và có thể bí tiểu khi sỏi kẹt cổ bàng quang."
    private val matDau = "Soi bang quang gay dau tuc vung ha vi, tieu buot va co the bi tieu khi soi ket co cua bang quang, benh nhan khong uong du nuoc."

    @Test fun nhanRaTiengVietMatDau() {
        assertTrue(LuongXuLy.matDauTiengViet(matDau))
        assertFalse(LuongXuLy.matDauTiengViet(coDau))
        // Tiếng Anh không bị nhận nhầm là tiếng Việt mất dấu.
        assertFalse(LuongXuLy.matDauTiengViet("The patient was given the drug to reduce pain in the lower abdomen today."))
        assertFalse(LuongXuLy.matDauTiengViet("cua khong"))
    }

    @Test fun tinCayTheoDoDaiDong() {
        assertEquals(0.9f, LuongXuLy.tinCay(listOf("abcdefghij" to 0.9f, "" to 0.1f, "xyz" to null))!!, 1e-4f)
        assertEquals(0.75f, LuongXuLy.tinCay(listOf("aaa" to 1f, "a" to 0f))!!, 1e-4f)
        assertNull(LuongXuLy.tinCay(listOf("abc" to null)))
    }

    @Test fun lyDoNhoMayChu() {
        assertNull(LuongXuLy.lyDoCanMayChu(coDau, 0.93f))
        assertNull(LuongXuLy.lyDoCanMayChu(coDau, null))
        assertTrue(LuongXuLy.lyDoCanMayChu(matDau, 0.97f)!!.contains("mất dấu"))
        assertTrue(LuongXuLy.lyDoCanMayChu(coDau, 0.5f)!!.contains("50%"))
        assertTrue(LuongXuLy.lyDoCanMayChu("  ", null)!!.contains("không thấy chữ"))
    }

    @Test fun chonBanDungHon() {
        val may = KetQuaOcr(matDau, Nguon.MAY, 0.95f)
        val chu = KetQuaOcr(coDau, Nguon.MAY_CHU, 0.7f)
        assertEquals(Nguon.MAY_CHU, LuongXuLy.chon(may, chu).nguon) // còn dấu thắng dù điểm thấp hơn
        assertEquals(Nguon.MAY, LuongXuLy.chon(KetQuaOcr(coDau, Nguon.MAY, 0.9f), KetQuaOcr(matDau, Nguon.MAY_CHU, 0.99f)).nguon)
        assertEquals(Nguon.MAY, LuongXuLy.chon(KetQuaOcr(coDau, Nguon.MAY, 0.8f), KetQuaOcr(coDau, Nguon.MAY_CHU, 0.83f)).nguon)
        assertEquals(Nguon.MAY_CHU, LuongXuLy.chon(KetQuaOcr(coDau, Nguon.MAY, 0.6f), KetQuaOcr(coDau, Nguon.MAY_CHU, 0.9f)).nguon)
        assertEquals(Nguon.MAY, LuongXuLy.chon(may, null).nguon)
        assertEquals(Nguon.MAY_CHU, LuongXuLy.chon(KetQuaOcr("", Nguon.MAY, null), chu).nguon)
        assertTrue(LuongXuLy.chon(may, chu).nhan("chữ bị mất dấu").startsWith("AI Team đã đọc lại cho rõ dấu"))
    }

    @Test fun chiaDoanDocCatCuoiCau() {
        val dai = (1..60).joinToString(" ") { "Câu thứ $it nói về thạch lâm." }
        val ds = LuongXuLy.chiaDoanDoc(dai, 200)
        assertTrue(ds.size > 5)
        assertTrue(ds.all { it.length <= 200 })
        assertTrue(ds.dropLast(1).all { it.endsWith(".") })
        assertEquals(dai.replace(" ", ""), ds.joinToString("").replace(" ", ""))
        assertEquals(listOf("ngắn"), LuongXuLy.chiaDoanDoc(" ngắn ", 200))
        assertTrue(LuongXuLy.chiaDoanDoc("", 200).isEmpty())
        // Không có dấu câu, không có khoảng trắng: vẫn cắt đúng độ dài.
        assertTrue(LuongXuLy.chiaDoanDoc("a".repeat(450), 200).map { it.length } == listOf(200, 200, 50))
    }
}
