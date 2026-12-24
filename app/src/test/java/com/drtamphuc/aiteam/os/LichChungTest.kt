package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.hoc.LichChung
import com.drtamphuc.aiteam.os.hoc.LichNhac
import com.drtamphuc.aiteam.os.hoc.LichTruong
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class LichChungTest {
    private val nay = LocalDate.now()
    private val du = LichTruong.Muc(nay, 780, 950, "Ngoại cơ sở II", "Phòng 17.7 (Cơ Sở 1)")

    @Test fun mayKhongCoLichTruongVanThayPhong() {
        val c = RuntimeEnvironment.getApplication()
        LichNhac.luu(c, listOf(du.copy(noi = "")))
        assertEquals("", NhipHoc.tai(c).ngay(nay).single().noi)
        assertTrue(LichChung.nhan(c, LichChung.ma(listOf(du)))); assertFalse(LichChung.nhan(c, LichChung.ma(listOf(du))))
        assertEquals("Phòng 17.7 (Cơ Sở 1)", NhipHoc.tai(c).ngay(nay).single().cho())
    }

    @Test fun chiBuChoThieuKhongDeLenLichCuaMay() {
        assertEquals("P1", LichChung.bu(listOf(du.copy(noi = "P1")), listOf(du)).single().noi)
        assertEquals(du, LichChung.bu(listOf(du.copy(noi = "")), listOf(du)).single())
        assertEquals("", LichChung.bu(listOf(du.copy(noi = "", mon = "Nội cơ sở II")), listOf(du)).single().noi)
    }
}
