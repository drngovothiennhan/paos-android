package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import com.drtamphuc.aiteam.os.brain.TuHoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BrainTroLyTest {
    /** Lời nhắc phải trùng từng chữ với lời nhắc đã dạy mô hình (tools/xuat-du-lieu-brain.js). */
    @Test fun loiNhacDungNhuLucHuanLuyen() {
        val mau = javaClass.classLoader!!.getResourceAsStream("brain-loi-nhac.txt")!!.readBytes().toString(Charsets.UTF_8)
        assertEquals(mau, TroLyBrain.heThong(LocalDate.of(2027, 2, 20)))
    }

    @Test fun phanThemNoiSauLich() {
        val s = TroLyBrain.heThong(LocalDate.of(2027, 2, 20), "Tài liệu [A, trang 1]: x")
        assertTrue(s.endsWith(".\n\nTài liệu [A, trang 1]: x"))
        assertEquals(TroLyBrain.heThong(LocalDate.of(2027, 2, 20)), TroLyBrain.heThong(LocalDate.of(2027, 2, 20), "  "))
    }

    @Test fun nguCanhCaNhanDuocGioiHan() {
        val them = TroLyBrain.ghepNguCanh(caNhan = "Việc sắp tới: nộp báo cáo; Lịch hôm nay: họp khoa; Trí nhớ: thích câu trả lời ngắn.")
        assertTrue(them!!.contains("Việc sắp tới"))
        assertTrue(them.length <= 650)
    }

    @Test fun lichSuHoiThoaiChiLayNamLuotGanNhatVaGioiHanKyTu() {
        val turns = (1..8).map { "câu $it" to "đáp $it" }
        val history = TroLyBrain.lichSuNguCanh(turns)
        val dai = TroLyBrain.lichSuNguCanh((1..6).map { "câu $it" to "x".repeat(1800) })
        assertTrue(dai.length <= 1200 && (2..6).all { "câu $it" in dai } && "câu 1" !in dai)
        assertTrue(history.contains("câu 8"))
        assertTrue(!history.contains("câu 3"))
        assertTrue(history.length <= 1200)
        assertTrue(TroLyBrain.lichSuNguCanh(listOf("hỏi" to "đáp".repeat(1000))).length <= 1200)
    }

    @Test fun chiCauHoiCachDungMoiKemTinhNang() {
        assertTrue(TroLyBrain.hoiCachDung("ghi âm dùng thế nào"))
        assertTrue(!TroLyBrain.hoiCachDung("thêm việc nộp báo cáo mai"))
    }

    @Test fun goiModelKhopFileDaDuaLenMayChu() {
        assertEquals("qwen3-1-7b-paos-tro-ly", ModelPack.BRAIN.id)
        assertEquals(976_404_480L, ModelPack.BRAIN.baseBytesPublic)
        assertEquals("8c680d717b79b72298690b42643e47763bd4daea3fd84f94211ad0e5f4e188b2", ModelPack.BRAIN.sha256)
    }

    @Test fun daBoTuyChonQwen06Goc() {
        val ids = ModelPack.entries.map { it.id }
        assertTrue("Không còn gói qwen3-0-6b gốc", "qwen3-0-6b" !in ids)
        assertTrue("Vẫn giữ PAOS Brain định tuyến", "qwen3-0-6b-paos" in ids)
        assertTrue("Vẫn giữ PAOS Brain lite", "qwen3-1-7b-paos-tro-ly" in ids)
        assertTrue("Vẫn giữ PAOS Brain Pro", "gemma-4-e2b" in ids)
    }

    @Test fun brainChayTrucTiepKhongConNhanDungThu() {
        assertTrue("PAOS Brain lite không còn ghi Bản dùng thử", !ModelPack.BRAIN.note.contains("dùng thử", ignoreCase = true))
        assertTrue("PAOS Brain định tuyến không ghi Bản dùng thử", !ModelPack.PAOS.note.contains("dùng thử", ignoreCase = true))
    }

    @Test fun dongBoTriThucVaKyNangPaosVaoBrain() {
        val them = TroLyBrain.ghepNguCanh(
            triThuc = "[YHCT.paos]: Hoàng kỳ bổ khí thăng dương.",
            kyNangHuongDan = "Luôn tóm tắt 3 ý chính theo chuẩn ND30.",
            kyNangViDu = "Người dùng: tóm tắt công văn\nTrợ lý: 1) Mục đích...",
        )
        val sys = TroLyBrain.heThong(LocalDate.of(2027, 2, 20), them)
        assertTrue(sys.contains("Tài liệu [YHCT.paos]: Hoàng kỳ bổ khí thăng dương."))
        assertTrue(sys.contains("Kỹ năng đang bật:\nLuôn tóm tắt 3 ý chính theo chuẩn ND30."))
        assertTrue(sys.contains("Ví dụ:\nNgười dùng: tóm tắt công văn"))
    }

    @Test fun gpuChiDuocThuTrenProVaMayDatChuan() {
        val plan = com.drtamphuc.aiteam.os.ai.LocalAi.backendPlanForTest("gemma-4-e2b", true, false)
        assertEquals(listOf("GPU", "CPU"), plan)
        assertEquals(listOf("CPU"), com.drtamphuc.aiteam.os.ai.LocalAi.backendPlanForTest("gemma-4-e2b", false, false))
        assertEquals(listOf("CPU"), com.drtamphuc.aiteam.os.ai.LocalAi.backendPlanForTest("qwen3-1-7b-paos-tro-ly", true, false))
        assertEquals(listOf("CPU"), com.drtamphuc.aiteam.os.ai.LocalAi.backendPlanForTest("gemma-4-e2b", true, true))
    }

    @Test fun nhoCauDaSuaVaDungLai() {
        val so = TuHoc.them(emptyList(), "Mở cái sổ kia!", "mở ghi chú")
        assertEquals("mở ghi chú", TuHoc.tra(so, "mo cai so kia"))
        assertEquals("mở ghi chú", TuHoc.tra(so, "Mở cái sổ kia nhé, giúp anh"))
        assertNull(TuHoc.tra(so, "mở cái khác"))
        assertNull(TuHoc.tra(so, "đừng mở cái sổ kia"))
    }

    @Test fun suaLaiThiThayBanCuVaXoaDuoc() {
        var so = TuHoc.them(emptyList(), "bật cái đó", "mở ghi âm")
        so = TuHoc.them(so, "Bật cái đó", "mở quét chữ")
        assertEquals(1, so.size)
        assertEquals("mở quét chữ", TuHoc.tra(so, "bật cái đó"))
        assertTrue(TuHoc.xoa(so, "bật cái đó").isEmpty())
    }

    @Test fun khongNhoCauRongTrungNhauHoacQuaDai() {
        assertTrue(TuHoc.them(emptyList(), "  ", "mở ghi chú").isEmpty())
        assertTrue(TuHoc.them(emptyList(), "mở ghi chú", "").isEmpty())
        assertTrue(TuHoc.them(emptyList(), "Mở ghi chú", "mo ghi chu").isEmpty())
        assertTrue(TuHoc.them(emptyList(), "a".repeat(400), "mở ghi chú").isEmpty())
    }

    @Test fun chiGiuSoCauGanNhat() {
        var so = emptyList<TuHoc.Cau>()
        repeat(TuHoc.TOI_DA + 5) { so = TuHoc.them(so, "câu $it", "mở ghi chú") }
        assertEquals(TuHoc.TOI_DA, so.size)
        assertNull(TuHoc.tra(so, "câu 0"))
    }

    @Test fun luuVaDocLai() {
        val so = TuHoc.them(TuHoc.them(emptyList(), "a b", "c d"), "e \"f\"", "g\nh")
        assertEquals(so, TuHoc.doc(TuHoc.ghi(so)))
        assertTrue(TuHoc.doc("rác").isEmpty())
    }

    @Test fun nhanRaCauTuSua() {
        assertEquals("mở ghi chú", TuHoc.yToiLa("Ý tôi là mở ghi chú"))
        assertEquals("mở ghi âm", TuHoc.yToiLa("không, ý mình là: mở ghi âm"))
        assertEquals("mo cai dat", TuHoc.yToiLa("khong phai, y toi la mo cai dat"))
        assertNull(TuHoc.yToiLa("ý tôi là"))
        assertNull(TuHoc.yToiLa("ghi chú ý tôi là thế"))
    }
}
