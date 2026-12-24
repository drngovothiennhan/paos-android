package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.ChonNao
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.brain.CongCu
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import com.drtamphuc.aiteam.os.ngay.DieuNhac
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** PAOS A.I.: một bộ não lo cả lệnh lẫn việc chữ. */
class PaosAiTest {
    /** Lệch một chữ so với lúc dạy là điểm đo trên đề kín không còn đúng với máy thật. */
    @Test fun loiDanTrungTungChuVoiLucDay() {
        val mau = javaClass.getResourceAsStream("/loi-dan-paos-ai.txt")!!.bufferedReader().readText()
        assertEquals(mau, TroLyBrain.heThong(LocalDate.parse("2026-03-23"), ai = true))
        assertFalse("nhac_lap" in TroLyBrain.heThong(LocalDate.parse("2026-03-23"))) // bộ não nhỏ chưa học lệnh này
    }

    @Test fun baLenhNhacVaoDungBoXuLy() {
        fun hieu(ten: String, vararg t: Pair<String, String>): DieuNhac.Lenh? {
            val g = CongCu.Goi(ten, mapOf(*t)); assertNull(CongCu.kiemTra(g, CongCu.TAT_CA)); return DieuNhac.hieu(CongCu.cauNhac(g)!!)
        }
        val a = hieu("nhac_lap", "viec" to "uống nước", "gio" to "9:00", "lap" to "moi_ngay") as DieuNhac.Them
        assertEquals("Uống nước", a.viec); assertEquals(listOf("09:00"), a.gio); assertEquals("daily", a.lap); assertEquals("nhac", a.loai)
        val b = hieu("nhac_lap", "viec" to "gửi báo cáo", "gio" to "16:30", "lap" to "ngay_thuong") as DieuNhac.Them
        assertEquals("weekdays", b.lap); assertEquals(listOf("16:30"), b.gio); assertEquals("Gửi báo cáo", b.viec)
        val d = hieu("dung_nhac", "viec" to "gửi báo cáo ngày") as DieuNhac.Doi
        assertEquals(DieuNhac.Kieu.DUNG, d.kieu); assertTrue(d.tu.containsAll(listOf("gui", "bao", "cao")))
        assertTrue((hieu("dung_nhac", "viec" to "tất cả") as DieuNhac.Doi).het)
        assertEquals(DieuNhac.Kieu.XEM, (hieu("xem_nhac") as DieuNhac.Doi).kieu)
        assertNotNull(CongCu.kiemTra(CongCu.Goi("nhac_lap", mapOf("viec" to "a", "gio" to "25:00")), CongCu.TAT_CA))
    }

    @Test fun tenLenhCoDauVanHieu() {
        fun ten(t: String) = (CongCu.tim("@@CC {\"cong_cu\":\"$t\",\"tham_so\":{\"bieu_thuc\":\"1710*32\"}}") as CongCu.Ket.Co).goi.ten
        assertEquals("tinh", ten("tính")); assertEquals("mo_man_hinh", ten("Mở màn hình")); assertEquals("xoá hết", ten("xoá hết"))
    }

    @Test fun viecNenXongThiTraBoNho() {
        val g = com.drtamphuc.aiteam.os.ai.GiuMoHinh
        assertTrue("tự học lúc khoá màn", g.phaiHen(appDangMo = false, coMoHinh = true))
        assertFalse("đang dùng app thì giữ", g.phaiHen(appDangMo = true, coMoHinh = true)); assertFalse(g.phaiHen(appDangMo = false, coMoHinh = false))
    }

    @Test fun motBoNaoLoHet() {
        assertEquals(ChonNao.Nao.PRO, ChonNao.chon("mở ghi chú", coBrain = true, coPro = true, motNao = true))
        assertEquals(ChonNao.Nao.BRAIN, ChonNao.chon("mở ghi chú", coBrain = true, coPro = true))
        assertEquals(ChonNao.Nao.BRAIN, ChonNao.chon("mở ghi chú", coBrain = true, coPro = false, motNao = true))
        assertTrue(ModelPack.laAI(4)); assertFalse(ModelPack.laAI(1))
    }
}
