package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.lesson.LessonStore.GhiNhanh
import com.drtamphuc.aiteam.os.lesson.TroGiang
import com.drtamphuc.aiteam.os.lesson.TrongTam
import com.drtamphuc.aiteam.os.lesson.TrongTam.Loai
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Trợ giảng chủ động: tự tìm trọng tâm, thuật ngữ, câu ôn; không đợi người học đánh dấu từng đoạn. */
class TrongTamTest {
    private val bai = """
        ## Tạng Tâm
        [05:10] Tâm chủ huyết mạch. Đây là ý rất quan trọng, các em cần nhớ kỹ.
        - **Thần minh**: hoạt động tinh thần ý thức do Tâm chủ.
        
        [08:40] Phần này tôi nói về thời tiết hôm nay và lịch nghỉ lễ của trường.
        
        [12:00] Cuối kỳ sẽ thi phần biện chứng Tâm huyết hư, chú ý phân biệt với Tâm âm hư.
        
        Hư chứng gọi là chứng do chính khí suy yếu.
    """.trimIndent()
    private val doan = TroGiang.chiaDoan(bai)

    @Test fun luatTimDungDoanQuanTrongSeThiVaThuatNgu() {
        val k = TrongTam.theoLuat(doan, emptyList())
        val theoLoai = k.diem.associate { doan[it.so].md.take(12) to it.loai }
        assertTrue(k.diem.any { it.loai == Loai.QUAN_TRONG && doan[it.so].md.contains("rất quan trọng") })
        assertTrue(k.diem.any { it.loai == Loai.THI && doan[it.so].md.contains("sẽ thi") })
        assertTrue(k.diem.any { it.loai == Loai.THUAT_NGU && doan[it.so].md.contains("Thần minh") })
        assertTrue(k.diem.none { doan[it.so].md.contains("thời tiết") })
        assertTrue(k.diem.none { doan[it.so].tieuDe })
        assertTrue(theoLoai.isNotEmpty())
        assertTrue(!k.tuAi)
    }

    @Test fun moiDiemCoLyDoNganGonDeNguoiHocThayVisao() {
        TrongTam.theoLuat(doan, emptyList()).diem.forEach { assertTrue(it.ly.isNotBlank() && it.ly.length < 60) }
    }

    @Test fun mocGhiNhanhCuaNguoiHocDanhDauDoanGanNhatTheoGio() {
        // Người học bấm "Sẽ thi" ở 08:42, gần đoạn nói về thời tiết nhất.
        val k = TrongTam.theoLuat(doan, listOf(GhiNhanh(8 * 60 + 42, null, "thi", "")))
        val d = k.diem.single { doan[it.so].md.contains("thời tiết") }
        assertEquals(Loai.THI, d.loai)
        assertTrue(d.ly.contains("đã đánh dấu"))
    }

    @Test fun docKetQuaAiCoChuThichBaoQuanhVaBoSoNgoaiBai() {
        val tho = """Đây là kết quả:
            ```json
            {"trong_tam":[{"so":1,"loai":"quan_trong","ly":"Ý chính của chương"},{"so":99,"ly":"không có"},{"so":3,"loai":"thi","ly":"Giảng viên nói sẽ thi"}],
             "thuat_ngu":[{"tu":"Hư chứng","nghia":"chứng do chính khí suy yếu"}],
             "cau_hoi":[{"hoi":"Tâm chủ gì?","dap":"Huyết mạch"}]}
            ```
            _— AI trên máy_"""
        val k = TrongTam.doc(tho, doan.size)!!
        assertTrue(k.tuAi)
        assertEquals(listOf(1, 3), k.diem.map { it.so })
        assertEquals(Loai.THI, k.diem[1].loai)
        assertEquals("Hư chứng", k.thuatNgu.single().tu)
        assertEquals("Huyết mạch", k.cauHoi.single().dap)
    }

    @Test fun docKetQuaHongThiTraNull() {
        assertNull(TrongTam.doc("Xin lỗi tôi không làm được", 5))
        assertNull(TrongTam.doc("{không phải json}", 5))
    }

    @Test fun gopUuTienAiNhungGiuDiemMaLuatThayMaAiBo() {
        val luat = TrongTam.theoLuat(doan, emptyList())
        val ai = TrongTam.Ket(listOf(TrongTam.Diem(luat.diem.first().so, Loai.THI, "AI nói")), emptyList(), emptyList(), true)
        val g = TrongTam.gop(luat, ai)
        assertEquals("AI nói", g.diem.single { it.so == luat.diem.first().so }.ly)
        assertTrue(g.diem.size == luat.diem.size)
        assertTrue(g.tuAi)
    }

    @Test fun loiNhoAiDanhSoDoanVaBoQuaDeMuc() {
        val l = TrongTam.loiNhoAi("Tạng phủ", doan)
        assertTrue(l.contains("[1] ") && !l.contains("[0] "))
        assertTrue(l.contains("JSON"))
        assertTrue(!l.contains("[0]"))
    }
}
