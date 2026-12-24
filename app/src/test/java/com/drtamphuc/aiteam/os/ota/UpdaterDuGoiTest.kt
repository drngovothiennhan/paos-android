package com.drtamphuc.aiteam.os.ota

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tệp cập nhật tải dở từng bị tự cài (INSTALL_PARSE_FAILED_NOT_APK trên máy người dùng 19/12 và 21/12). */
class UpdaterDuGoiTest {
    private val du = ByteArray(5000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(du).joinToString("") { "%02x".format(it) }
    private fun tep(b: ByteArray) = File.createTempFile("PAOS-", ".apk").apply { writeBytes(b); deleteOnExit() }
    private fun ban(size: Long = 5000, ma: String = sha) = Updater.Release(152, "2.36.2", "", size, "/downloads/PAOS.apk", ma)

    @Test fun goiDuThiDuocCai() = assertTrue(Updater.duGoi(tep(du), ban()))
    @Test fun goiTaiDoKhongDuocCaiVaKhongBiXoa() {
        val f = tep(du.copyOf(3000))
        assertFalse(Updater.duGoi(f, ban())); assertTrue(f.exists())
    }
    @Test fun taiDoKhiKhongBietKichThuoc() = assertFalse(Updater.duGoi(tep(du.copyOf(3000)), ban(size = 0)))
    @Test fun duDaiNhungHongNoiDung() = assertFalse(Updater.duGoi(tep(du.copyOf().also { it[9] = 0x7f }), ban()))
    @Test fun khongCoMaKiemTraThiKhongTuCai() = assertFalse(Updater.duGoi(tep(du), ban(ma = "")))
}
