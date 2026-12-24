package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.PaosFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaosFileTest {
    private fun zip(vararg f: Pair<String, String>): ByteArray {
        val b = ByteArrayOutputStream()
        ZipOutputStream(b).use { z -> f.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return b.toByteArray()
    }
    private val hat = """{"nguon":"t","nhom":"x","text":"Đây là một đoạn tri thức thử nghiệm đủ dài để đạt tối thiểu bốn mươi ký tự."}"""
    private fun ok(x: PaosFile.Ket) = (x as PaosFile.Ket.Ok).goi
    private fun loi(x: PaosFile.Ket) = (x as PaosFile.Ket.Loi).lyDo

    @Test fun vectorInt8TheoDong() {
        val m = """{"chuan":"paos/1","ten":"A","vector":{"chieu":2,"kieu":"int8"}}"""
        val g = ok(PaosFile.doc(zip("manifest.json" to m, "hat.jsonl" to "rác\n$hat", "vec.bin" to "\u0000\u0001\u0001\u0000")))
        assertEquals(1,g.hat.single().thuTu)
        assertEquals(1.0,com.drtamphuc.aiteam.os.brain.HatNao.Vector(g.vec!!,2,g.dim,g.half).cosine(floatArrayOf(1f,0f)),0.001)
    }
    @Test fun gói_mẫu_của_sếp_đọc_được() {
        val f = listOf("../../../luat/goi-mau/PAOS-Bo-ky-nang-co-ban.paos", "../../luat/goi-mau/PAOS-Bo-ky-nang-co-ban.paos").map(::File).first { it.exists() }
        val g = ok(PaosFile.doc(f.readBytes()))
        assertEquals("bo-ky-nang-co-ban", g.manifest.id)
        assertEquals(6, g.kyNang.size)
        assertEquals(5, g.hat.size)
        assertEquals(0, g.dongHong)
    }

    @Test fun gói_tối_thiểu_và_dòng_hỏng() {
        val g = ok(PaosFile.doc(zip("manifest.json" to """{"chuan":"paos/1","ten":"A"}""", "hat.jsonl" to hat + "\nrác\n" + """{"text":"ngắn"}""")))
        assertEquals(1, g.hat.size); assertEquals(2, g.dongHong); assertEquals("a", g.manifest.id)
    }

    @Test fun từ_chối_sai_chuẩn_thiếu_manifest_mã_băm_sai_đường_dẫn_lạ() {
        assertTrue(loi(PaosFile.doc(zip("manifest.json" to """{"chuan":"paos-nao/1","ten":"A"}""", "hat.jsonl" to hat))).contains("Sai chuẩn"))
        assertTrue(loi(PaosFile.doc(zip("hat.jsonl" to hat))).contains("manifest"))
        assertTrue(loi(PaosFile.doc(zip("manifest.json" to """{"chuan":"paos/1","ten":"A","sha256":{"hat.jsonl":"00"}}""", "hat.jsonl" to hat))).contains("mã băm"))
        assertTrue(loi(PaosFile.doc(zip("manifest.json" to """{"chuan":"paos/1","ten":"A"}""", "../x.json" to "{}"))).contains("không an toàn"))
        assertTrue(loi(PaosFile.doc("không phải zip".toByteArray())).contains("ZIP"))
        assertTrue(loi(PaosFile.doc(zip("manifest.json" to """{"chuan":"paos/1","ten":"A"}"""))).contains("không có tri thức"))
    }

    @Test fun kỹ_năng_sai_thì_từ_chối_cả_gói() {
        val bad = """{"chuan":"paos-kynang/1","id":"x","ten":"X","nhom":"cong-cu","congCu":["xoa_file"]}"""
        assertTrue(loi(PaosFile.doc(zip("manifest.json" to """{"chuan":"paos/1","ten":"A"}""", "kynang/x.json" to bad))).contains("không hợp lệ"))
    }

    @Test fun giải_thích_chênh_lệch_gói_với_Kho() {
        val j = org.json.JSONObject("""{"doiChieu":{"khoTong":8543,"vaoGoi":5124,"trung":2280,"quaNgan":30,"tepBoQua":0,"vuotHanMuc":0,"ngoaiNguon":1085}}""")
        val t = com.drtamphuc.aiteam.os.ai.SkillPack.giaiThichChenh(j)!!
        assertTrue(t.contains("8543") && t.contains("5124") && t.contains("2280 đoạn trùng") && t.contains("1085 đoạn trong ketqua"))
        assertEquals(null, com.drtamphuc.aiteam.os.ai.SkillPack.giaiThichChenh(null))
    }
}
