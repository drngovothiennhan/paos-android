package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.SoDo
import com.drtamphuc.aiteam.os.ui.VeSoDo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class SoDoTest {
    @Test fun nhanYeuCauVe() {
        assertEquals(SoDo.Kieu.COT, SoDo.yeuCau("vẽ biểu đồ điểm thi: Toán 8, Lý 7,5")!!.kieu)
        assertEquals(SoDo.Kieu.TRON, SoDo.yeuCau("ve bieu do tron: a 1, b 2")!!.kieu)
        assertEquals(SoDo.Kieu.TU_DUY, SoDo.yeuCau("Tạo sơ đồ tư duy về bát cương")!!.kieu)
        assertEquals("bát cương", SoDo.yeuCau("Tạo sơ đồ tư duy về bát cương")!!.noiDung)
        assertEquals(SoDo.Kieu.DUONG, SoDo.yeuCau("vẽ biểu đồ cân nặng theo tháng: T1 60, T2 61")!!.kieu)
        for (q in listOf("nói về sơ đồ tư duy cho anh", "sơ đồ tư duy là gì", "cách vẽ biểu đồ trong Excel", "tóm tắt bài này")) assertNull(q, SoDo.yeuCau(q))
    }

    @Test fun veDuocTuDuLieuTrongCau() {
        val h = SoDo.tuMay(SoDo.yeuCau("vẽ biểu đồ điểm thi: Toán 8, Lý 7,5, Hóa 9 và Sinh 6")!!)!!
        assertEquals("Điểm thi", h.ten); assertEquals(listOf("Toán" to 8.0, "Lý" to 7.5, "Hóa" to 9.0, "Sinh" to 6.0), h.muc.map { it.ten to it.gia })
        assertEquals(1_500_000.0, SoDo.tuMay(SoDo.yeuCau("vẽ biểu đồ chi tiêu: ăn 1.500.000, xăng 300.000")!!)!!.muc[0].gia!!, 0.0)
        val t = SoDo.tuMay(SoDo.yeuCau("vẽ sơ đồ tư duy tứ chẩn: vọng, văn, vấn, thiết")!!)!!
        assertEquals(listOf(5.0, -3.0, -8.0, 4.0, 6.0), SoDo.tuMay(SoDo.yeuCau("vẽ biểu đồ lãi lỗ: Q1 5, Q2 -3, Q3: -8, Q4 - 4, Q5-6")!!)!!.muc.map { it.gia })
        assertEquals(listOf(58.0, 60.0, 62.0), SoDo.moc(58.25, 62.0)); assertEquals(listOf(0.0, 5.0, 10.0), SoDo.moc(0.0, 9.0)); assertTrue(SoDo.moc(7.0, 7.0).size >= 2)
        assertEquals("Tứ chẩn", t.ten); assertEquals(4, t.muc.size)
        assertEquals("Tu chan", SoDo.tuMay(SoDo.yeuCau("ve so do tu duy tu chan: vong, van, van, thiet")!!)!!.ten)
        assertEquals("Điểm thi", SoDo.tuMay(SoDo.yeuCau("vẽ biểu đồ về điểm thi: Toán 8, Lý 7")!!)!!.ten)
        val s = SoDo.tuMay(SoDo.yeuCau("vẽ sơ đồ tư duy ôn thi: sáng: dược liệu, ngoại; chiều: nội")!!)!!
        assertEquals(listOf("Sáng", "Chiều"), s.muc.map { it.ten }); assertEquals(2, s.muc[0].con.size)
        assertNull("thiếu số liệu thì để AI", SoDo.tuMay(SoDo.yeuCau("vẽ biểu đồ dân số Việt Nam")!!)); assertNull(SoDo.tuMay(SoDo.yeuCau("vẽ sơ đồ tư duy về bát cương")!!))
    }

    @Test fun ghiRoiDocLaiKhongSai() {
        for (q in listOf("vẽ biểu đồ điểm: Toán 8, Lý 7,5", "vẽ biểu đồ tròn chi tiêu: ăn 60, học 40", "vẽ biểu đồ đường cân nặng: T1 60, T2 61, T3 59", "vẽ sơ đồ tư duy ôn thi: sáng: dược liệu, ngoại; chiều: nội")) {
            val h = SoDo.tuMay(SoDo.yeuCau(q)!!)!!; assertEquals(q, h, SoDo.doc(SoDo.ghi(h).removePrefix("```mermaid\n").removeSuffix("\n```")))
        }
    }

    @Test fun docKhoiAiViet() {
        val m = SoDo.doc("mindmap\n  root((Bát cương))\n    Âm Dương\n      Âm chứng\n    b[Biểu Lý]\n    Hàn Nhiệt")!!
        assertEquals("Bát cương", m.ten); assertEquals(listOf("Âm Dương", "Biểu Lý", "Hàn Nhiệt"), m.muc.map { it.ten }); assertEquals("Âm chứng", m.muc[0].con[0].ten)
        val g = SoDo.doc("graph TD\n A[Khám] --> B[Vọng]\n A --> C[Văn]\n B -->|có| D(\"Sắc mặt\")")!!
        assertEquals("Khám", g.ten); assertEquals("Sắc mặt", g.muc[0].con[0].ten)
        assertEquals(2, SoDo.doc("pie showData\n title Cơ cấu\n \"Nam\" : 40\n \"Nữ\" : 60")!!.muc.size)
        for (x in listOf("", "sequenceDiagram\n A->>B: x", "graph TD\n A --> B\n B --> A", "pie title x", "mindmap", "xychart-beta\n x-axis [a, b]\n bar [1]")) assertNull(x, SoDo.doc(x))
    }

    @Test fun veRaAnhThatKhongVangVaLuuDeXem() {
        val sang = VeSoDo.Mau(-1, 0xFF1A1A1A.toInt(), 0xFF666666.toInt(), 0xFFD9D9D9.toInt(), false); val toi = VeSoDo.Mau(0xFF191919.toInt(), 0xFFEFEFEF.toInt(), 0xFF9C9C9C.toInt(), 0xFF444444.toInt(), true)
        val ds = listOf("vẽ biểu đồ điểm thi học kỳ: Dược liệu 8,5, Ngoại cơ sở II 7, Nội cơ sở 9, Giải phẫu sinh lý người 6,5", "vẽ biểu đồ tròn chi tiêu tháng: ăn uống 2.500.000, học phí 4.000.000, xăng xe 600.000, sách 300.000", "vẽ biểu đồ đường cân nặng: T1 60, T2 61, T3 59,5, T4 62", "vẽ biểu đồ lãi lỗ: Q1 5, Q2 -3, Q3 8",
            "vẽ sơ đồ tư duy bát cương: biểu lý: biểu chứng, lý chứng, bán biểu bán lý; hàn nhiệt: hàn chứng, nhiệt chứng; hư thực: hư chứng, thực chứng; âm dương: tổng cương của các cương còn lại, bao trùm sáu cương")
        val d = java.io.File("F:/CLAUDE/tam-claude/ux/sodo").apply { mkdirs() }
        ds.forEachIndexed { i, q -> val h = SoDo.tuMay(SoDo.yeuCau(q)!!)!!; for ((k, mau, r) in listOf(Triple("s", sang, 1080), Triple("t", toi, 720))) { val b = VeSoDo.ve(h, r, r / 360f, mau); assertTrue(b.height in 100..6000); if (d.isDirectory) java.io.File(d, "$i$k.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }
        assertNotNull(VeSoDo.ve(SoDo.Hinh(SoDo.Kieu.DUONG, "x", listOf(SoDo.Nut("a", 5.0), SoDo.Nut("b", 5.0))), 400, 1f, sang)); assertNotNull(VeSoDo.ve(SoDo.Hinh(SoDo.Kieu.COT, "x", listOf(SoDo.Nut("a", 0.0), SoDo.Nut("b", 0.0))), 400, 1f, sang))
    }

    /** Ca thật 23/12 trên OPPO: câu này chỉ được trả lời bằng chữ, không có hình. */
    @Test fun noiTuNhienVanVeDuoc() {
        val h = SoDo.tuMay(SoDo.yeuCau("ve so do tu duy: Nhan sam gom bo khi, sinh tan, an than")!!)!!
        assertEquals("Nhan sam", h.ten); assertEquals(listOf("Bo khi", "Sinh tan", "An than"), h.muc.map { it.ten })
        assertEquals("Tứ chẩn", SoDo.tuMay(SoDo.yeuCau("vẽ sơ đồ tư duy tứ chẩn gồm vọng, văn, vấn và thiết")!!)!!.ten)
        assertEquals(3, SoDo.tuMay(SoDo.yeuCau("vẽ sơ đồ tư duy: sáng, trưa, chiều")!!)!!.muc.size)
        assertNull(SoDo.tuMay(SoDo.yeuCau("vẽ sơ đồ tư duy về bát cương")!!))
    }

    @Test fun dungSoDoTuCauTraLoiBangChu() {
        val a = SoDo.tuBai("Nhan sam", "Nhân sâm (Panax ginseng): Đại bổ nguyên khí, ích huyết, kiện Tỳ ích Phế, sinh tân, an thần ích trí (Y2-HK2).")!!
        assertEquals("Nhân sâm (Panax ginseng)", a.ten); assertEquals(5, a.muc.size); assertEquals("An thần ích trí", a.muc.last().ten)
        val b = SoDo.tuBai("bát cương", "Bát cương gồm bốn cặp:\n- **Biểu lý**: vị trí bệnh, nông sâu\n- Hàn nhiệt: tính chất bệnh\n- Hư thực\n- Âm dương")!!
        assertEquals("Bát cương", b.ten); assertEquals(listOf("Biểu lý", "Hàn nhiệt", "Hư thực", "Âm dương"), b.muc.map { it.ten })
        assertNull(SoDo.tuBai("x", "Em chưa trả lời được câu này trên máy.")); assertNull(SoDo.tuBai("x", "Xem tại https://a.vn"))
    }
}
