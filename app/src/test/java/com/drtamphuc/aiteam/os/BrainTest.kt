package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.BoKyNang
import com.drtamphuc.aiteam.os.brain.Calc
import com.drtamphuc.aiteam.os.brain.CongCu
import com.drtamphuc.aiteam.os.brain.HatNao
import com.drtamphuc.aiteam.os.brain.KyNang
import com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen
import com.drtamphuc.aiteam.os.ai.Providers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BrainTest {
    @Test fun `hat id on dinh va chuan hoa`() {
        val a = HatNao.id("nguon", HatNao.chuanHoa("Hợp  cốc   là huyệt"))
        val b = HatNao.id("nguon", HatNao.chuanHoa("Hợp cốc là huyệt "))
        assertEquals(a, b); assertEquals(12, a.length)
        assertTrue(a != HatNao.id("nguon-khac", "Hợp cốc là huyệt"))
    }

    @Test fun `tach hat theo do dai va bo doan ngan`() {
        val dai = (1..60).joinToString(" ") { "Câu số $it nói về một vị thuốc cổ truyền." }
        val hat = HatNao.tach("giao-trinh", "y-khoa", "ngắn quá\n\n$dai")
        assertTrue(hat.isNotEmpty())
        assertTrue(hat.all { it.text.length in HatNao.MIN_KY_TU..HatNao.MAX_KY_TU })
        assertEquals(hat.size, hat.map { it.id }.toSet().size)
    }

    @Test fun `don vi hien thi va han muc`() {
        assertEquals("5 hạt", HatNao.hienThi(5))
        assertEquals("3 nhánh 120 hạt", HatNao.hienThi(3L * 1024 + 120))
        assertEquals("2 tán 10 nhánh", HatNao.hienThi((2L * 1024 + 10) * 1024))
        assertEquals(HatNao.CapMay.YEU, HatNao.capMay(2L * 1024 * 1024 * 1024))
        assertEquals(HatNao.CapMay.MANH, HatNao.capMay(8L * 1024 * 1024 * 1024))
        assertEquals(3 * 1024L, HatNao.kib(1024, true))
        val hs = (1..5).map { HatNao.Hat("id$it", "n", "g", "x".repeat(50)) } + HatNao.Hat("id1", "n", "g", "y".repeat(50))
        val (giu, bo) = HatNao.apHanMuc(hs, 3)
        assertEquals(3, giu.size); assertEquals(2, bo)
    }

    @Test fun `may tinh an toan`() {
        assertEquals(360000.0, Calc.tinh("2400000*15/100"), 1e-6)
        assertEquals(360000.0, Calc.tinh("2.400.000 x 15%"), 1e-6)
        assertEquals(7.0, Calc.tinh("1+2*3"), 1e-9)
        assertEquals(9.0, Calc.tinh("(1+2)×3"), 1e-9)
        assertEquals(1.5, Calc.tinh("3/2"), 1e-9)
        assertEquals(8.0, Calc.tinh("2^3"), 1e-9)
        assertEquals("360.000", Calc.dinhDang(360000.0))
        assertEquals("2.400.000 × 15 ÷ 100", Calc.hienBieuThuc("2400000*15/100"))
        assertEquals("1,5 × 2026", Calc.hienBieuThuc("1,5*2026"))
        assertEquals("1,5", Calc.dinhDang(1.5))
        for (bad in listOf("1/0", "abc", "2+", "System.exit(0)", "")) {
            try { Calc.tinh(bad); throw AssertionError("phải lỗi: $bad") } catch (e: Calc.Loi) { }
        }
    }

    @Test fun `phan tich dong goi cong cu`() {
        val ok = CongCu.tim("Em mở ngay.\n@@CC {\"cong_cu\":\"mo_man_hinh\",\"tham_so\":{\"man\":\"ghi chú\"}}\nthêm") as CongCu.Ket.Co
        assertEquals("mo_man_hinh", ok.goi.ten); assertEquals("ghi chú", ok.goi.thamSo["man"]); assertEquals("Em mở ngay.", ok.truoc)
        assertTrue(CongCu.tim("không có gì") is CongCu.Ket.Khong)
        assertTrue(CongCu.tim("@@CC {hỏng") is CongCu.Ket.Loi)
        assertNull(CongCu.kiemTra(ok.goi))
        assertNotNull(CongCu.kiemTra(CongCu.Goi("xoa_tat_ca", emptyMap())))
        assertNotNull(CongCu.kiemTra(CongCu.Goi("ghi_chu", emptyMap())))
        assertNotNull(CongCu.kiemTra(CongCu.Goi("them_viec", mapOf("tieu_de" to "a", "han" to "mai"))))
        assertNull(CongCu.kiemTra(CongCu.Goi("them_viec", mapOf("tieu_de" to "a", "han" to "2026-12-20 09:30")), CongCu.TAT_CA))
        assertNull(CongCu.kiemTra(CongCu.Goi("dat_bao_thuc", mapOf("gio" to "7", "phut" to "30")), CongCu.TAT_CA))
        assertNotNull(CongCu.kiemTra(CongCu.Goi("dat_bao_thuc", mapOf("gio" to "25", "phut" to "30")), CongCu.TAT_CA))
        assertNull(CongCu.kiemTra(CongCu.Goi("hen_gio", mapOf("phut" to "10")), CongCu.TAT_CA))
        assertNull(CongCu.kiemTra(CongCu.Goi("them_su_kien", mapOf("tieu_de" to "Họp", "bat_dau" to "2026-12-20 09:30")), CongCu.TAT_CA))
        assertTrue(CongCu.TAT_CA.containsAll(setOf("dat_bao_thuc", "hen_gio", "them_su_kien", "doc_thong_bao")))
        assertNotNull(CongCu.kiemTra(CongCu.Goi("tinh", mapOf("bieu_thuc" to "1+1")), emptySet()))
        assertEquals(mapOf("tieu_de" to "a"), CongCu.lamSach(CongCu.Goi("them_viec", mapOf("tieu_de" to "a", "la" to "b"))).thamSo)
    }

    private val goiHopLe = """{"chuan":"paos-kynang/1","id":"tinh-toan-co-ban","ten":"Tính toán cơ bản","phienBan":"1.0.0","nhom":"tinh-toan",
        "huongDan":"Luôn dùng công cụ tinh.","congCu":["tinh"],"kichHoat":["tính","phần trăm"],
        "vidu":[{"hoi":"tính 15% của 100","goi":{"cong_cu":"tinh","tham_so":{"bieu_thuc":"100*15/100"}}},{"hoi":"chào","tra":"Chào sếp"}]}"""

    @Test fun `goi ky nang hop le va khong hop le`() {
        val ok = KyNang.parse(goiHopLe) as KyNang.Companion.Ket.Ok
        assertEquals("tinh-toan-co-ban", ok.kyNang.id); assertEquals(2, ok.kyNang.vidu.size)
        fun loi(s: String) = KyNang.parse(s) is KyNang.Companion.Ket.Loi
        assertTrue(loi("khong phai json"))
        assertTrue(loi(goiHopLe.replace("paos-kynang/1", "khac/1")))
        assertTrue(loi(goiHopLe.replace("\"nhom\":\"tinh-toan\"", "\"nhom\":\"la\"")))
        assertTrue(loi(goiHopLe.replace("\"congCu\":[\"tinh\"]", "\"congCu\":[\"xoa\"]")))
        assertTrue(loi(goiHopLe.replace("\"id\":\"tinh-toan-co-ban\"", "\"id\":\"../x\"")))
        assertTrue(loi(goiHopLe.replace("\"tra\":\"Chào sếp\"", "\"tra\":\"a\",\"goi\":{\"cong_cu\":\"tinh\",\"tham_so\":{}}")))
    }

    @Test fun `bo ky nang ghep chi dan va vi du`() {
        val k = (KyNang.parse(goiHopLe) as KyNang.Companion.Ket.Ok).kyNang
        val b = BoKyNang(listOf(k))
        assertTrue("tinh" in b.congCuChoPhep)
        assertTrue(b.huongDan("tính giúp em", 500).contains("công cụ tinh"))
        assertTrue(b.viDu("tính 5%", 3).contains("@@CC"))
        assertEquals("", b.viDu("hôm nay trời đẹp", 3))
    }

    @Test fun `luat ngoai tuyen`() {
        val d = LocalDate.of(2026, 12, 12)
        fun p(s: String) = LuatNgoaiTuyen.phanTich(s, d)
        assertEquals("mai 8h họp khoa", p("ghi chú: mai 8h họp khoa")!!.thamSo["noi_dung"])
        val v = p("thêm việc nộp báo cáo ngày mai")!!
        assertEquals("them_viec", v.ten); assertEquals("nộp báo cáo", v.thamSo["tieu_de"]); assertEquals("2026-12-13", v.thamSo["han"])
        assertEquals("2026-12-20", p("thêm việc họp hội đồng 20/12")!!.thamSo["han"])
        assertEquals("2400000*15/100", p("15% của 2 400 000")!!.thamSo["bieu_thuc"].let { it!!.replace(" ", "") })
        assertEquals("tinh", p("tính 12*(3+4)")!!.ten)
        assertEquals("tinh", p("12*(3+4)")!!.ten)
        assertEquals("gio_ngay", p("mấy giờ rồi")!!.ten)
        assertNull(p("huyệt hợp cốc ở đâu"))
        assertNull(p("hôm nay thế nào"))
    }

    @Test fun `goi ky nang di kem app deu hop le`() {
        val dir = java.io.File("src/main/assets/kynang")
        val files = dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        assertEquals(5, files.size)
        files.forEach { f ->
            val r = KyNang.parse(f.readText(Charsets.UTF_8))
            assertTrue("${f.name}: $r", r is KyNang.Companion.Ket.Ok)
            assertEquals(f.nameWithoutExtension, (r as KyNang.Companion.Ket.Ok).kyNang.id)
        }
    }

    @Test fun `dung va doc yeu cau cac nha AI`() {
        val oa = Providers.dung(Providers.Nha.OPENAI, "m", "sys", "hi", "K1")
        assertEquals("Bearer K1", oa.header["Authorization"])
        assertEquals("sys", org.json.JSONObject(oa.body).getJSONArray("messages").getJSONObject(0).getString("content"))
        assertEquals("xin chào", Providers.doc(Providers.Nha.OPENAI, """{"choices":[{"message":{"content":" xin chào "}}]}"""))
        val an = Providers.dung(Providers.Nha.CLAUDE, "m", "sys", "hi", "K2")
        assertEquals("K2", an.header["x-api-key"]); assertEquals("sys", org.json.JSONObject(an.body).getString("system"))
        assertEquals("ab", Providers.doc(Providers.Nha.CLAUDE, """{"content":[{"type":"text","text":"a"},{"type":"text","text":"b"}]}"""))
        val ge = Providers.dung(Providers.Nha.GEMINI, "gemini-x", "sys", "hi", "K3")
        assertTrue(ge.url.endsWith("gemini-x:generateContent")); assertEquals("K3", ge.header["x-goog-api-key"])
        assertEquals("ok", Providers.doc(Providers.Nha.GEMINI, """{"candidates":[{"content":{"parts":[{"text":"ok"}]}}]}"""))
        try { Providers.doc(Providers.Nha.OPENAI, """{"error":{"message":"sai khóa"}}"""); throw AssertionError("phải lỗi") } catch (e: IllegalStateException) { assertEquals("sai khóa", e.message) }
        assertTrue(!oa.body.contains("K1"))
    }
}
