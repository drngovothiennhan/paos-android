package com.drtamphuc.aiteam.os

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.brain.ThuThapCa
import com.drtamphuc.aiteam.os.ngay.BaoCaoTuan
import com.drtamphuc.aiteam.os.ngay.Ngay
import com.drtamphuc.aiteam.os.ngay.SoLieu
import com.drtamphuc.aiteam.os.ngay.SoLieu.Loai
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Báo cáo tuần chạy hoàn toàn trên máy từ các con số đếm; ca "Sai ý" gom lại để cải tiến định kỳ. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BaoCaoTuanTest {
    private lateinit var ctx: Context
    // Thứ Tư 16/12/2026: tuần này là 14–20/12, tuần trước 07–13/12.
    private val nay = LocalDate.of(2026, 12, 16)

    @Before fun don() {
        ctx = ApplicationProvider.getApplicationContext()
        listOf("paos_so_lieu", "paos_ngay", "paos_thu_thap_ca").forEach { ctx.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
    }

    @Test fun demTheoNgayVaTheoLoai() {
        SoLieu.cong(ctx, Loai.VIEC_XONG, nay)
        SoLieu.cong(ctx, Loai.VIEC_XONG, nay, 2)
        SoLieu.cong(ctx, Loai.HOI_TRO_LY, nay)
        assertEquals(3, SoLieu.dem(ctx, Loai.VIEC_XONG, nay, nay))
        assertEquals(1, SoLieu.dem(ctx, Loai.HOI_TRO_LY, nay, nay))
        assertEquals(0, SoLieu.dem(ctx, Loai.VIEC_XONG, nay.plusDays(1), nay.plusDays(5)))
    }

    @Test fun truKhongDuoiAm() {
        SoLieu.cong(ctx, Loai.VIEC_XONG, nay)
        SoLieu.tru(ctx, Loai.VIEC_XONG, nay)
        SoLieu.tru(ctx, Loai.VIEC_XONG, nay)
        assertEquals(0, SoLieu.dem(ctx, Loai.VIEC_XONG, nay, nay))
    }

    @Test fun ghiXongVaBoXongCapNhatSoDem() {
        Ngay.ghiXong(ctx, "Nộp báo cáo", nay)
        Ngay.ghiXong(ctx, "Gọi khoa", nay)
        Ngay.boXong(ctx, "Gọi khoa", nay)
        assertEquals(1, SoLieu.dem(ctx, Loai.VIEC_XONG, nay, nay))
    }

    @Test fun xemSangVaKhepNgayDuocDem() {
        Ngay.xongSang(ctx, nay)
        Ngay.khep(ctx, nay, "mai họp sớm")
        assertEquals(1, SoLieu.dem(ctx, Loai.XEM_SANG, nay, nay))
        assertEquals(1, SoLieu.dem(ctx, Loai.KHEP_NGAY, nay, nay))
    }

    @Test fun tuanTinhTuThuHaiDenChuNhat() {
        val b = BaoCaoTuan.tinh(ctx, nay)
        assertEquals(LocalDate.of(2026, 12, 14), b.tu)
        assertEquals(LocalDate.of(2026, 12, 20), b.den)
        assertEquals(LocalDate.of(2026, 12, 14), BaoCaoTuan.tinh(ctx, LocalDate.of(2026, 12, 20)).tu)
        assertEquals(LocalDate.of(2026, 12, 21), BaoCaoTuan.tinh(ctx, LocalDate.of(2026, 12, 21)).tu)
    }

    @Test fun soVoiTuanTruoc() {
        SoLieu.cong(ctx, Loai.VIEC_XONG, LocalDate.of(2026, 12, 15), 5)
        SoLieu.cong(ctx, Loai.VIEC_XONG, LocalDate.of(2026, 12, 9), 3)
        val b = BaoCaoTuan.tinh(ctx, nay)
        assertEquals(5, b.so[Loai.VIEC_XONG])
        assertEquals(3, b.truoc[Loai.VIEC_XONG])
        assertEquals(2, b.chenh(Loai.VIEC_XONG))
        assertEquals(1, b.soNgayHoatDong)
    }

    @Test fun vanBanChiNoiDieuCoThat() {
        val trong = BaoCaoTuan.vanBan(BaoCaoTuan.tinh(ctx, nay))
        assertTrue(trong, trong.contains("chưa có") || trong.contains("Chưa có"))
        assertFalse(trong.contains("tăng"))

        SoLieu.cong(ctx, Loai.VIEC_XONG, LocalDate.of(2026, 12, 15), 5)
        SoLieu.cong(ctx, Loai.VIEC_XONG, LocalDate.of(2026, 12, 9), 3)
        SoLieu.cong(ctx, Loai.XEM_SANG, LocalDate.of(2026, 12, 15))
        val co = BaoCaoTuan.vanBan(BaoCaoTuan.tinh(ctx, nay))
        assertTrue(co, co.contains("5 việc"))
        assertTrue(co, co.contains("tăng 2"))
        assertTrue(co, co.contains("14/12"))
        assertFalse("không bịa số liệu không đo", co.contains("tiết kiệm"))
    }

    @Test fun giuToiDa120Ngay() {
        for (i in 0 until 200) SoLieu.cong(ctx, Loai.VIEC_XONG, nay.minusDays(i.toLong()))
        assertEquals(0, SoLieu.dem(ctx, Loai.VIEC_XONG, nay.minusDays(199), nay.minusDays(150)))
        assertEquals(1, SoLieu.dem(ctx, Loai.VIEC_XONG, nay, nay))
    }

    // ---- Thu thập ca Sai ý ----

    @Test fun ghiCaSaiYVaDocLai() {
        assertTrue(ThuThapCa.ghi(ctx, "mở máy tính", "mở ứng dụng máy tính", nay))
        val ds = ThuThapCa.tai(ctx)
        assertEquals(1, ds.size)
        assertEquals("mở máy tính", ds[0].sai)
        assertEquals("mở ứng dụng máy tính", ds[0].dung)
        assertEquals(nay.toString(), ds[0].ngay)
    }

    @Test fun cheDoRiengTuKhongGhi() {
        assertFalse(ThuThapCa.ghi(ctx, "mở máy tính", "mở ứng dụng máy tính", nay, rieng = true))
        assertEquals(0, ThuThapCa.tai(ctx).size)
    }

    @Test fun tatThuThapThiKhongGhi() {
        ThuThapCa.datBat(ctx, false)
        assertFalse(ThuThapCa.ghi(ctx, "a b c", "d e f", nay))
        assertEquals(0, ThuThapCa.tai(ctx).size)
    }

    @Test fun lamSachThongTinCaNhan() {
        ThuThapCa.ghi(ctx, "gọi 0912 345 678 giúp", "gọi số 0912345678 cho bác Ba", nay)
        ThuThapCa.ghi(ctx, "gửi mail a.b@gmail.com", "gửi thư tới a.b@gmail.com", nay)
        ThuThapCa.ghi(ctx, "mở https://x.vn/a?t=1 đi", "mở trang https://x.vn/a?t=1", nay)
        val j = ThuThapCa.tai(ctx).joinToString(" ") { it.sai + " " + it.dung }
        assertFalse(j, j.contains("0912"))
        assertFalse(j, j.contains("gmail"))
        assertFalse(j, j.contains("x.vn"))
        assertTrue(j, j.contains("<số điện thoại>") && j.contains("<email>") && j.contains("<đường dẫn>"))
    }

    @Test fun boTrungVaGiuToiDa() {
        ThuThapCa.ghi(ctx, "Mở lịch", "mở lịch tuần", nay)
        ThuThapCa.ghi(ctx, "mở  lịch ", "Mở lịch tuần", nay)
        assertEquals(1, ThuThapCa.tai(ctx).size)
        for (i in 0 until 600) ThuThapCa.ghi(ctx, "câu sai số $i", "câu đúng số $i", nay)
        assertEquals(ThuThapCa.TOI_DA, ThuThapCa.tai(ctx).size)
        assertEquals("câu sai số 599", ThuThapCa.tai(ctx).last().sai)
    }

    @Test fun boQuaCauTrungHoacRong() {
        assertFalse(ThuThapCa.ghi(ctx, "mở lịch", "Mở  lịch", nay))
        assertFalse(ThuThapCa.ghi(ctx, "", "mở lịch", nay))
        assertEquals(0, ThuThapCa.tai(ctx).size)
    }

    @Test fun xuatJsonlMoiDongMotCa() {
        ThuThapCa.ghi(ctx, "mở máy tính", "mở ứng dụng máy tính", nay)
        ThuThapCa.ghi(ctx, "đặt báo thức", "đặt báo thức 6 giờ", nay)
        val dong = ThuThapCa.xuatJsonl(ctx).trim().lines()
        assertEquals(2, dong.size)
        val j = org.json.JSONObject(dong[0])
        assertEquals("mở máy tính", j.getString("hoi"))
        assertEquals("mở ứng dụng máy tính", j.getString("dung"))
        assertEquals("sai_y", j.getString("loai"))
        assertNotNull(j.getString("ngay"))
    }

    @Test fun xoaHetCa() {
        ThuThapCa.ghi(ctx, "mở máy tính", "mở ứng dụng máy tính", nay)
        ThuThapCa.xoaHet(ctx)
        assertEquals(0, ThuThapCa.tai(ctx).size)
        assertNull(ThuThapCa.xuatJsonl(ctx).takeIf { it.isNotBlank() })
    }

    @Test fun keLaiTuanChiTuDieuDaLuu() {
        val z = java.time.ZoneId.systemDefault(); val n = LocalDate.of(2026, 12, 23)
        fun m(id: String, ngay: LocalDate, chu: String, app: String = "") = com.drtamphuc.aiteam.os.ngay.KhongGian.Muc(id, ngay.atTime(9, 0).atZone(z).toInstant().toEpochMilli(), chu, app = app, the = com.drtamphuc.aiteam.os.ngay.TheNho.tuMay(chu))
        val dan = com.drtamphuc.aiteam.os.ngay.KhongGian.DAN
        val ds = listOf(m("1", n, "xe gửi ở tầng hầm B2 cột 14", dan), m("2", n, "Chuyển khoản thành công\nSố tiền: 185.000 VND"), m("3", n.minusDays(20), "chuyện tháng trước", dan))
        val k = BaoCaoTuan.keLai(ds, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27), n)
        assertTrue(k, "dặn 1 điều" in k && "tầng hầm B2" in k && "185.000đ" in k && "tháng trước" !in k)
        assertEquals("", BaoCaoTuan.keLai(emptyList(), n, n, n))
    }
}
