package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.util.TraSom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Lỗi thật 23/12 trên Xiaomi: vừa cập nhật xong, widget chờ mạng quá 10 giây nên máy báo PAOS không phản hồi. */
class TraSomTest {
    @Test fun viecTreoVanTraLuotDungHan() {
        val dem = AtomicInteger(); val c = CountDownLatch(1); val t = System.nanoTime()
        val xong = TraSom.motLan(150) { dem.incrementAndGet(); c.countDown() }
        assertTrue(c.await(3, TimeUnit.SECONDS)); assertTrue((System.nanoTime() - t) / 1_000_000 in 100..2500)
        xong.run(); xong.run(); assertEquals("chỉ trả một lần", 1, dem.get())
    }

    @Test fun viecNhanhTraNgay() {
        val dem = AtomicInteger(); TraSom.motLan(60_000) { dem.incrementAndGet() }.run(); assertEquals(1, dem.get())
        TraSom.motLan(60_000) { error("lượt đã trả rồi") }.run()
    }

    @Test fun khongConNoiNaoTuTraLuotKieuCu() {
        val goc = java.io.File("src/main/java"); assertTrue(goc.isDirectory)
        val sai = goc.walkTopDown().filter { it.extension in setOf("kt", "java") && it.name != "TraSom.kt" && Regex("goAsync\\(\\)(?!\\))").containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), sai)
    }

    @Test fun anhDangGhiDoThiThuLai() = kotlinx.coroutines.runBlocking {
        var n = 0; assertEquals("ảnh", com.drtamphuc.aiteam.os.ui.DinhKem.moLai(4, 5) { if (++n < 3) null else "ảnh" }); assertEquals(3, n)
        n = 0; assertEquals(null, com.drtamphuc.aiteam.os.ui.DinhKem.moLai<String>(3, 5) { n++; throw java.io.IOException("đang ghi") }); assertEquals(3, n)
        n = 0; assertEquals(null, com.drtamphuc.aiteam.os.ui.DinhKem.moLai<String>(3, 5) { n++; throw SecurityException() }); assertEquals("không có quyền thì thôi ngay", 1, n)
    }
}
