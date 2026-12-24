package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.nen.ViecNen
import com.drtamphuc.aiteam.os.ui.HoiThoai
import com.drtamphuc.aiteam.os.ui.LichSuTroLy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Trợ lý làm nhiều việc cùng lúc: mỗi việc một luồng, không chờ nhau, không mất, không treo (sếp dặn 24/12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DaNhiemTest {
    private val c get() = ApplicationProvider.getApplicationContext<Application>()
    private fun tt() = HoiThoai.trangThaiLuong()
    @Before fun dau() { HoiThoai.cloudTurns = emptyList(); HoiThoai.sending = false }

    @Test fun nhieuViecXongLonXonVanDungCho() {
        val id = (1..12).map { HoiThoai.moLuong("khoa", "việc $it", "Em đang trả lời") }
        assertEquals("mã không được trùng dù giao cùng lúc", 12, id.toSet().size)
        assertFalse("không giữ cờ gửi nên giao tiếp được", HoiThoai.sending)
        id.shuffled(java.util.Random(7)).forEach { x -> HoiThoai.dongLuong(c, x, "", "đáp " + (id.indexOf(x) + 1)) }
        assertEquals((1..12).map { "đáp $it" }, tt().map { it.third }); assertTrue(tt().all { it.second == "done" })
    }

    @Test fun mayViecChayThatCungLuc() {
        val dau = System.currentTimeMillis()
        val viec = (1..5).map { n ->
            val id = HoiThoai.moLuong("khoa", "việc $n", "Em đang trả lời")
            ViecNen.chay(c, "troLy:$id", "tro_ly", "việc $n", Screen.ASSISTANT) {
                val r = runCatching { withContext(Dispatchers.IO) { delay(600); if (n == 3) error("hỏng"); "đáp $n" } }
                HoiThoai.dongLuong(c, id, "việc $n", r.getOrElse { "Em chưa gọi được AI" }, if (r.isSuccess) "done" else "error"); null
            }
        }
        while (viec.any { it.isActive } && System.currentTimeMillis() - dau < 10_000) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(10) }
        val mat = System.currentTimeMillis() - dau
        assertTrue("5 việc 600 ms mà mất $mat ms là đang chờ nhau", mat < 2_400)
        assertEquals("một việc hỏng không kéo việc khác", listOf("done", "done", "error", "done", "done"), tt().map { it.second })
    }

    @Test fun dungRoiThiKetQuaDenSauKhongDe() {
        val a = HoiThoai.moLuong("khoa", "a", ""); val b = HoiThoai.moLuong("khoa", "b", "")
        HoiThoai.dungLuong(c, a); HoiThoai.dongLuong(c, a, "a", "đến muộn"); HoiThoai.dongLuong(c, b, "b", "ok")
        assertEquals(listOf("error", "done"), tt().map { it.second }); assertFalse(tt()[0].third.contains("muộn")); assertFalse(HoiThoai.boLuong(a))
    }

    @Test fun sangCuocKhacVanGiuKetQua() {
        val a = HoiThoai.moLuong("khoa", "soạn thư mời họp lớp", ""); HoiThoai.cloudTurns = emptyList()
        HoiThoai.dongLuong(c, a, "soạn thư mời họp lớp", "Thư mời đây")
        assertTrue(tt().isEmpty()); assertTrue(LichSuTroLy.tai(c).any { x -> x.luot.any { it.dap == "Thư mời đây" } })
    }
}
