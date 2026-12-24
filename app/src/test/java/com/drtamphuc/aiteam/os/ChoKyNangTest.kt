package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.congdong.ChoKyNang
import com.drtamphuc.aiteam.os.congdong.ChoKyNang.TrangThai
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Chợ kỹ năng: đọc danh mục, trạng thái cài, kiểm mã băm trước khi nạp. */
class ChoKyNangTest {
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private val mau = """{"chuan":"paos-cho/1","goi":[
        {"id":"goi-a","ten":"Gói A","moTa":"Mô tả A","tacGia":"X","phienBan":"1.0.0","giayPhep":"CC0-1.0","soHat":0,"soKyNang":2,"kichThuoc":1000,"nhom":["tu-duy"],"congCu":[],"yKhoa":null,"tep":"goi/goi-a.paos","sha256":"${"a".repeat(64)}","canhBao":[]},
        {"id":"goi-b","ten":"Gói B","moTa":"Mô tả B","tacGia":"Y","phienBan":"2.0.0","giayPhep":"CC-BY-4.0","soHat":3,"soKyNang":1,"kichThuoc":2000,"nhom":["hoc-hoi"],"congCu":["tinh"],"yKhoa":{"nguon":"N","canhBao":"Chỉ để học tập, không thay đơn thuốc."},"tep":"goi/goi-b.paos","sha256":"${"b".repeat(64)}","canhBao":["Có kỹ năng mở ứng dụng"]}]}"""

    @Test fun doc_danh_muc_hop_le() {
        val l = ChoKyNang.docDanhMuc(mau)
        assertEquals(listOf("goi-a", "goi-b"), l.map { it.id })
        assertEquals(2, l[0].soKyNang)
        assertTrue(l[1].yKhoa)
        assertEquals("Chỉ để học tập, không thay đơn thuốc.", l[1].yKhoaCanhBao)
        assertEquals(listOf("tinh"), l[1].congCu)
    }

    @Test fun bo_muc_sai_nhung_giu_muc_dung() {
        val sai = mau.replace("\"id\":\"goi-a\"", "\"id\":\"Sai Id!\"").replace("goi/goi-b.paos", "../ngoai.paos")
        assertEquals(emptyList<String>(), ChoKyNang.docDanhMuc(sai).map { it.id })
        assertEquals(emptyList<String>(), ChoKyNang.docDanhMuc("khong phai json").map { it.id })
        assertEquals(emptyList<String>(), ChoKyNang.docDanhMuc("""{"chuan":"khac","goi":[]}""").map { it.id })
        val sha = mau.replace("a".repeat(64), "zz")
        assertEquals(listOf("goi-b"), ChoKyNang.docDanhMuc(sha).map { it.id })
    }

    @Test fun trang_thai_cai_dat() {
        val l = ChoKyNang.docDanhMuc(mau)
        assertEquals(TrangThai.CHUA_CAI, ChoKyNang.trangThai(l[0], emptyMap()))
        assertEquals(TrangThai.DA_CAI, ChoKyNang.trangThai(l[0], mapOf("goi-a" to "1.0.0")))
        assertEquals(TrangThai.CO_BAN_MOI, ChoKyNang.trangThai(l[1], mapOf("goi-b" to "1.0.0")))
    }

    @Test fun xac_minh_ma_bam_va_kich_thuoc() {
        val b = "noi dung goi".toByteArray()
        val m = ChoKyNang.docDanhMuc(mau)[0].copy(sha256 = sha(b), kichThuoc = b.size.toLong())
        assertNull(ChoKyNang.xacMinh(m, b))
        assertNotNull(ChoKyNang.xacMinh(m, b + 1))
        assertNotNull(ChoKyNang.xacMinh(m.copy(sha256 = "0".repeat(64)), b))
        assertNotNull(ChoKyNang.xacMinh(m, ByteArray(ChoKyNang.MAX_BYTE + 1)))
    }

    @Test fun danh_muc_that_cua_kho_doc_duoc_va_goi_khop_ma_bam() {
        val dir = listOf("../../../cho-ky-nang", "../../cho-ky-nang").map(::File).first { File(it, "index.json").exists() }
        val l = ChoKyNang.docDanhMuc(File(dir, "index.json").readText())
        assertTrue("cần ≥ 4 gói, có ${l.size}", l.size >= 4)
        for (m in l) {
            val f = File(dir, m.tep)
            assertTrue(f.path, f.exists())
            assertNull(m.id, ChoKyNang.xacMinh(m, f.readBytes()))
        }
    }
}
