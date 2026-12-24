package com.drtamphuc.aiteam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NotifyPollServiceTest {
    /** Android 14+ từ chối dịch vụ nền trước không khai loại: từng làm mất toàn bộ thông báo PAOS mà không văng lỗi. */
    @Test fun dichVuGoiStartForegroundPhaiKhaiLoai() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val dichVu = Regex("<service\\b[^>]*>").findAll(manifest).map { it.value }.toList()
        val nguon = File("src/main/java").walkTopDown().filter { it.extension == "kt" || it.extension == "java" }
            .filter { "startForeground(" in it.readText() }.map { it.readText() }.toList()
        val thieu = dichVu.filter { "foregroundServiceType" !in it }.map { Regex("android:name=\"([^\"]+)\"").find(it)!!.groupValues[1].substringAfterLast('.') }
            .filter { ten -> nguon.any { Regex("class $ten\\b[^{]*Service").containsMatchIn(it) } }
        assertTrue(dichVu.size > 5 && nguon.size >= 5)
        assertEquals(emptyList<String>(), thieu)
    }

    @Test fun tinCuKhongDonRaManHinh() {
        val now = 1_800_000_000_000L
        assertFalse(NotifyPollService.quaCu(now - 3600_000L, now))
        assertTrue(NotifyPollService.quaCu(now - 7 * 3600_000L, now))
        assertFalse(NotifyPollService.quaCu(0L, now))
    }

    /** 23/12: khoá thức mặc định bật làm máy sếp ấm liên tục. */
    @Test fun khongGiuMayThucSuotNgay() {
        val s = File("src/main/java/com/drtamphuc/aiteam/NotifyPollService.java").readText()
        assertTrue("getBoolean(\"luon_thuc\", false)" in s)
        assertFalse(NotifyPollService.quaLau(1_000_000L, 1_060_000L))
        assertTrue(NotifyPollService.quaLau(1_000_000L, 1_100_000L))
    }
}
