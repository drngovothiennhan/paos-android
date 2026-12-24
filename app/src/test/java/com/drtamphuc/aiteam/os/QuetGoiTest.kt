package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ota.QuetGoi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gói cập nhật phải qua quét trước khi cài: mã kiểm, tên gói, mã bản, khoá ký. */
class QuetGoiTest {
    private val khoa = setOf("aa11")
    private fun dg(sha: String = "abc", tai: String = "abc", ten: String? = "com.x", may: String = "com.x", ma: Long = 113, cb: Long = 113, kg: Set<String> = khoa, km: Set<String> = khoa) =
        QuetGoi.danhGia(sha, tai, ten, may, ma, cb, kg, km)

    @Test fun goiDungThiDat() = assertNull(dg())
    @Test fun shaKhongHoaThuongVanKhop() = assertNull(dg(sha = "ABC", tai = "abc"))
    @Test fun thieuMaKiemThiChan() = assertTrue(dg(sha = "")!!.contains("chưa gửi mã kiểm tra"))
    @Test fun lechShaThiChan() = assertEquals("Mã kiểm tra SHA-256 không khớp", dg(tai = "xyz"))
    @Test fun saiTenGoiThiChan() = assertEquals("Gói không phải của PAOS", dg(ten = "com.khac"))
    @Test fun maBanThapThiChan() = assertTrue(dg(ma = 100)!!.contains("thấp hơn"))
    @Test fun khacKhoaKyThiChan() = assertTrue(dg(kg = setOf("bb22"))!!.contains("Khoá ký"))
    @Test fun chuaKyThiChan() = assertTrue(dg(kg = emptySet())!!.contains("chưa được ký"))
    @Test fun khongDocDuocKhoaMayThiVanDuaVaoShaVaTenGoi() = assertNull(dg(km = emptySet()))
}
