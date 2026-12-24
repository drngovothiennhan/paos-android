package com.drtamphuc.aiteam.os

import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.drtamphuc.aiteam.os.hoc.NhacHoc
import com.drtamphuc.aiteam.os.hoc.NhacHocWorker
import com.drtamphuc.aiteam.os.ngay.Ngay
import com.drtamphuc.aiteam.os.ngay.NhatKy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDateTime

/** Ngày 23/12 máy thật nhắc cùng một buổi 8 lần lúc 12:29 đến 12:30. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class NhacTrungTest {
    private val moc = LocalDateTime.of(2026, 12, 23, 12, 30)

    @Test fun henKhongBaoGioSomHonMoc() {
        listOf(0L, 1L, 400L, 999L).forEach { le ->
            val luc = moc.minusHours(3).plusNanos(le * 1_000_000)
            assertFalse("$le", luc.plusNanos(NhacHoc.tre(luc, moc) * 1_000_000).isBefore(moc))
        }
        assertTrue(NhacHoc.tre(moc.plusMinutes(1), moc) >= 0)
    }

    @Test fun nhacSomVaiGiayVanHenTuSauMoc() {
        assertEquals(moc, NhacHoc.tu(moc.minusSeconds(1), moc))
        assertEquals(moc.plusSeconds(3), NhacHoc.tu(moc.plusSeconds(3), moc))
        assertEquals("đồng hồ bị chỉnh lùi", moc.minusHours(2), NhacHoc.tu(moc.minusHours(2), moc))
    }

    @Test fun motMocChiNhacMotLan() = runBlocking {
        val c = RuntimeEnvironment.getApplication()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(c)
        val den = LocalDateTime.now().plusMinutes(30); val m = den.minusMinutes(30)
        fun chay(moc: LocalDateTime) = runBlocking { TestListenableWorkerBuilder<NhacHocWorker>(c).setInputData(workDataOf("moc" to moc.toString(), "mon" to "Ngoại cơ sở II", "noi" to "", "luc" to den.toString(), "ten" to "Ngoại cơ sở II")).build().doWork() }
        repeat(8) { assertEquals(ListenableWorker.Result.success(), chay(m)) }
        fun dem() = NhatKy.tai(c).count { it.chu.startsWith("Nhắc giờ học") }
        assertEquals(1, dem())
        chay(m.plusMinutes(1)); assertEquals("mốc khác vẫn nhắc", 2, dem())
    }

    @Test fun khepNgayKhongHenSom() {
        val luc = LocalDateTime.of(2026, 12, 23, 8, 0, 20)
        assertFalse(luc.plusMinutes(Ngay.phutToi(luc, 21, 30)).isBefore(luc.toLocalDate().atTime(21, 30)))
    }
}
