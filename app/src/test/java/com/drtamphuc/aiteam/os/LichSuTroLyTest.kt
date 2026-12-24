package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.LichSuTroLy
import com.drtamphuc.aiteam.os.ui.LichSuTroLy.Cuoc
import com.drtamphuc.aiteam.os.ui.LichSuTroLy.Luot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Trợ lý lưu từng cuộc trò chuyện để xem lại và tiếp tục, tách khỏi danh sách Việc PAOS. */
class LichSuTroLyTest {
    private fun cuoc(id: String, luc: Long, vararg hoi: String, kieu: String = "may") =
        Cuoc(id, LichSuTroLy.tieuDe(hoi.firstOrNull().orEmpty()), luc, kieu, if (kieu == "chu") "t-$id" else null, hoi.map { Luot(it, "đáp $it") })

    @Test fun tieuDeLaCauHoiDauRutGon() {
        assertEquals("Mở rộng lực của AI Team", LichSuTroLy.tieuDe("  Mở rộng lực của AI Team \n thêm"))
        assertTrue(LichSuTroLy.tieuDe("a".repeat(200)).length <= 50)
        assertEquals("Cuộc trò chuyện", LichSuTroLy.tieuDe("  "))
    }

    @Test fun capNhatCungMaThayCuocCuVaMoiNhatDungDau() {
        var ds = LichSuTroLy.luu(emptyList(), cuoc("a", 1, "một"))
        ds = LichSuTroLy.luu(ds, cuoc("b", 2, "hai"))
        ds = LichSuTroLy.luu(ds, cuoc("a", 3, "một", "ba"))
        assertEquals(listOf("a", "b"), ds.map { it.id })
        assertEquals(2, ds.first().luot.size)
    }

    @Test fun cuocRongKhongDuocLuuVaGioiHanSoCuoc() {
        assertTrue(LichSuTroLy.luu(emptyList(), Cuoc("x", "t", 1, "may", null, emptyList())).isEmpty())
        var ds = emptyList<Cuoc>()
        repeat(80) { ds = LichSuTroLy.luu(ds, cuoc("c$it", it.toLong(), "câu $it")) }
        assertEquals(LichSuTroLy.TOI_DA, ds.size)
        assertEquals("c79", ds.first().id)
    }

    @Test fun luuVaDocLaiGiuDuLieuKeCaDauTiengViet() {
        val ds = listOf(cuoc("a", 5, "Xin chào", "Tạng Tâm là gì?"), cuoc("b", 4, "x", kieu = "chu"))
        val doc = LichSuTroLy.doc(LichSuTroLy.json(ds))
        assertEquals(ds, doc)
        assertEquals("t-b", doc[1].thread)
        assertTrue(LichSuTroLy.doc("hỏng {").isEmpty())
    }

    @Test fun timKhongDauTheoTieuDeVaNoiDung() {
        val ds = listOf(cuoc("a", 2, "Tạng Tâm chủ gì"), cuoc("b", 1, "Lịch họp mai"))
        assertEquals(listOf("a"), LichSuTroLy.tim(ds, "tang tam").map { it.id })
        assertEquals(listOf("b"), LichSuTroLy.tim(ds, "đáp lịch họp").map { it.id })
        assertEquals(2, LichSuTroLy.tim(ds, "").size)
    }

    @Test fun xoaMotCuocTheoMa() {
        val ds = listOf(cuoc("a", 2, "một"), cuoc("b", 1, "hai"))
        assertEquals(listOf("b"), LichSuTroLy.xoa(ds, "a").map { it.id })
    }
}
