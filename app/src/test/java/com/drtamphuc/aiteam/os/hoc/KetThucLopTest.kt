package com.drtamphuc.aiteam.os.hoc

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.hoc.KetThucLop.Phien
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.TheTanHoc
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class KetThucLopTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val n = LocalDate.of(2026, 12, 22)
    private val b = Buoi(2, 13 * 60, 16 * 60 + 40, "Nội cơ sở II", truc = true)
    private val z = ZoneId.systemDefault()
    private fun ms(h: Int, m: Int) = n.atTime(h, m).atZone(z).toInstant().toEpochMilli()

    @Before fun sach() { ctx.getSharedPreferences("paos_ket_thuc_lop", 0).edit().clear().commit() }

    @Test fun bamDaKetThucThiThoiDangHocVaMoLaiDuoc() {
        fun dang() = NhipHoc(listOf(b), emptyList(), KetThucLop.khoaXong(ctx, n)).dangHoc(n.atTime(15, 7))
        assertEquals("Nội cơ sở II", dang()!!.mon)
        KetThucLop.bam(ctx, b, ms(15, 7), n)
        assertNull(dang())
        assertTrue("tự bấm thì ẩn luôn", KetThucLop.tai(ctx, n).single().an)
        KetThucLop.moLai(ctx, KetThucLop.khoa(n, b), n)
        assertNotNull(dang())
        // Chỉ buổi hôm đó: tuần sau vẫn báo đang học.
        KetThucLop.bam(ctx, b, ms(15, 7), n)
        assertNotNull(NhipHoc(listOf(b), emptyList(), KetThucLop.khoaXong(ctx, n)).dangHoc(n.plusDays(7).atTime(15, 7)))
    }

    @Test fun botRoiPhongThiBaoDungGio() {
        // Ca thật 22/12: bot vào lần đầu 12:54 bị ngắt, vào lại 12:57, rời 15:10.
        val dau = Phien(ms(12, 54), ms(12, 56), "xong", true)
        assertTrue("còn phiên đang chạy", KetThucLop.tuPhien(listOf(b), n, listOf(dau, Phien(ms(12, 57), 0, "dang-hop", true)), ms(14, 0)).isEmpty())
        val tan = KetThucLop.tuPhien(listOf(b), n, listOf(dau, Phien(ms(12, 57), ms(15, 10), "dang-tom-tat", true)), ms(15, 11)).single()
        assertEquals("15:10", tan.gio(z)); assertFalse(tan.xong)
        assertTrue("rớt lúc vào phòng không phải tan học", KetThucLop.tuPhien(listOf(b), n, listOf(dau), ms(13, 5)).isEmpty())
        assertTrue("chưa vào được phòng", KetThucLop.tuPhien(listOf(b), n, listOf(Phien(ms(13, 0), ms(15, 0), "gian-doan", false)), ms(15, 1)).isEmpty())
    }

    @Test fun anVaXoaKhongHienLaiKhiBotCapNhat() {
        val m = KetThucLop.Muc(KetThucLop.khoa(n, b), b.mon, ms(15, 10), true)
        assertTrue(KetThucLop.ghep(ctx, listOf(m), n)); assertFalse("không đổi thì không vẽ lại", KetThucLop.ghep(ctx, listOf(m), n))
        KetThucLop.an(ctx, m.khoa, n); KetThucLop.ghep(ctx, listOf(m.copy(xong = true)), n)
        assertTrue(KetThucLop.tai(ctx, n).single().let { it.an && it.xong })
        KetThucLop.xoa(ctx, m.khoa, n); KetThucLop.ghep(ctx, listOf(m), n)
        assertTrue(KetThucLop.tai(ctx, n).isEmpty())
        assertTrue("xoá thẻ rồi vẫn nhớ buổi đã xong", m.khoa in KetThucLop.khoaXong(ctx, n))
    }

    @Test fun lichTrongNgayBoBuoiDaTan() {
        fun e(p: Int, ten: String) = com.drtamphuc.aiteam.os.device.LichMay.SuKien(n.atTime(p / 60, p % 60).atZone(z).toInstant().toEpochMilli(), 0, ten, false, "")
        val ds = listOf(e(b.bd, b.mon), e(b.bd, "Họp khoa"), e(b.bd + 240, b.mon))
        assertEquals("chưa tan thì giữ đủ", 3, KetThucLop.conLai(ds, emptySet(), z).size)
        assertEquals("chỉ bỏ đúng buổi đã tan, việc trùng giờ và ca sau vẫn còn", ds.drop(1), KetThucLop.conLai(ds, setOf(KetThucLop.khoa(n, b)), z))
    }

    @Test fun theTanHocCoAnVaXoa() {
        val nay = LocalDate.now()
        val m = KetThucLop.Muc(KetThucLop.khoa(nay, b), b.mon, ms(15, 10), true, xong = true)
        KetThucLop.ghep(ctx, listOf(m), nay)
        compose.setContent { OsTheme { TheTanHoc(listOf(m), {}) } }
        compose.onNodeWithText("Buổi học kết thúc lúc 15:10").assertExists()
        compose.onNodeWithText("Xem biên bản").assertExists()
        compose.onNodeWithText("Ẩn").performClick()
        assertTrue(KetThucLop.tai(ctx, nay).single().an)
        compose.onNodeWithText("Xoá").performClick()
        assertTrue(KetThucLop.tai(ctx, nay).isEmpty())
    }
}
