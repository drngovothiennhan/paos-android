package com.drtamphuc.aiteam.os.hoc

import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.data.TrangThaiViec
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import com.drtamphuc.aiteam.os.ui.huongTheoMan
import com.drtamphuc.aiteam.os.ui.laTepKyThuat
import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class HocTest {
    private fun mot(s: String) = ThoiKhoaBieu.doc(s).buoi.single()

    @Test fun docCacCachVietThuongGap() {
        assertEquals(Buoi(1, 450, 690, "Nội cơ sở II", "phòng B203"), mot("Thứ 2 7:30-11:30 Nội cơ sở II, phòng B203"))
        assertEquals(Buoi(3, 780, 990, "Dược lý"), mot("T4 13h-16h30 Dược lý"))
        assertEquals(Buoi(1, 450, 720, "Nội cơ sở II"), mot("- Thứ Hai: 07:30 – 12:00 (tiết 1-5) Nội cơ sở II"))
        assertEquals(7, mot("CN 8h đến 10h Ôn nhóm").thu)
        assertEquals("BV Lê Văn Thịnh", mot("thứ 5, Lâm sàng Nội 7g30-11g, BV Lê Văn Thịnh").noi)
    }

    @Test fun thuDungRiengMotDong() {
        val k = ThoiKhoaBieu.doc("Thứ 3\n7:00-9:00 Giải phẫu\n9:15-11:00 Sinh lý\nThứ 6\n13:00-15:00 Châm cứu")
        assertEquals(listOf(2, 2, 5), k.buoi.map { it.thu }); assertTrue(k.chuaHieu.isEmpty())
    }

    @Test fun khongDoanKhiThieu() {
        val k = ThoiKhoaBieu.doc("Thứ 2 tiết 1-5 Nội cơ sở\nThứ 3 11:00-9:00 Sai giờ\nLịch học tuần 12\nThứ 4 7:00-9:00")
        assertTrue(k.buoi.toString(), k.buoi.isEmpty()); assertEquals(4, k.chuaHieu.size)
    }

    @Test fun vietRoiDocLaiKhongMat() {
        val ds = listOf(Buoi(1, 450, 690, "Nội cơ sở II", "phòng B203"), Buoi(3, 780, 990, "Dược lý"), Buoi(7, 480, 600, "Ôn nhóm", "Thư viện"))
        val lai = ThoiKhoaBieu.doc(ThoiKhoaBieu.viet(ds)).buoi
        assertEquals(ds.map { it.mon to it.bd }, lai.map { it.mon to it.bd }); assertEquals(lai, ThoiKhoaBieu.doc(ThoiKhoaBieu.viet(lai)).buoi)
    }

    // 22/12/2026 là thứ Ba.
    private val ds = listOf(Buoi(2, 450, 690, "Nội"), Buoi(2, 780, 900, "Dược"), Buoi(1, 420, 540, "Ngoại"))
    @Test fun buoiKeTiepVaDangHoc() {
        val sang = LocalDateTime.of(2026, 12, 22, 7, 10)
        assertEquals("Nội", NhipHoc(ds, emptyList()).keTiep(sang)!!.first.mon)
        assertEquals("quá mốc nhắc 7:00 thì hẹn lúc tan học để ôn", sang.withHour(11).withMinute(35), NhipHoc(ds, emptyList()).mocKe(sang)!!.luc)
        assertEquals("rồi tới buổi chiều", "Dược", NhipHoc(ds, emptyList()).mocKe(sang.withHour(11).withMinute(35))!!.buoi.mon)
        assertEquals("Nội", NhipHoc(ds, emptyList()).dangHoc(sang)!!.mon)
        assertNull(NhipHoc(ds, emptyList()).dangHoc(sang.withHour(12)))
        val toi = NhipHoc(ds, emptyList()).keTiep(LocalDateTime.of(2026, 12, 22, 20, 0))!!
        assertEquals(LocalDateTime.of(2026, 12, 28, 7, 0), toi.second)
        assertEquals("cùng thứ tuần sau", LocalDate.of(2026, 12, 29), NhipHoc(ds.take(1), emptyList()).keTiep(LocalDateTime.of(2026, 12, 22, 20, 0))!!.second.toLocalDate())
        assertNull(NhipHoc(emptyList(), emptyList()).keTiep(sang))
    }

    @Test fun suKienDungNgay() {
        val z = ZoneId.of("Asia/Ho_Chi_Minh")
        assertEquals(listOf("Nội", "Dược"), NhipHoc(ds, emptyList()).suKien(LocalDate.of(2026, 12, 22), z).map { it.tieu })
        assertTrue(NhipHoc(ds, emptyList()).suKien(LocalDate.of(2026, 12, 23), z).isEmpty())
    }

    @Test fun cauNhac() {
        val den = LocalDateTime.of(2026, 12, 22, 7, 30)
        assertEquals("Còn 30 phút: Nội", NhacHoc.cau("Nội", "B203", den, den.minusMinutes(30))!!.first)
        assertEquals("Đến giờ: Nội", NhacHoc.cau("Nội", "", den, den.plusMinutes(5))!!.first)
        assertNull(NhacHoc.cau("Nội", "", den, den.plusMinutes(40)))
    }

    @Test fun kyThiGanNhat() {
        val nay = LocalDate.of(2026, 12, 22)
        fun v(t: String, h: String, x: Boolean = false) = Task(t, t, h, x)
        assertEquals("Thi Dược lý", KyThi.gan(listOf(v("Thi Nội", "2027-01-10"), v("Thi Dược lý", "2026-12-27"), v("Thi cũ", "2026-12-01"), v("Thi xong", "2026-12-23", true)), nay)!!.first.title)
        listOf("Mua thịt", "Nếu mưa thì nghỉ", "Nộp đề thi", "Kiểm tra mail").forEach { assertNull(it, KyThi.gan(listOf(v(it, "2026-12-23")), nay)) }
    }

    @Test fun loiKhongLoChuKyThuat() {
        assertEquals("x", IllegalStateException("The coroutine scope left the composition").loiViet("x"))
        assertEquals("Mã ghép đã hết hạn", IllegalStateException("Mã ghép đã hết hạn").loiViet("x"))
        assertTrue(java.net.UnknownHostException("ai").loiViet("x").contains("mất mạng"))
        assertThrows(java.util.concurrent.CancellationException::class.java) { runCatching { throw java.util.concurrent.CancellationException("x") }.boQuaHuy() }
    }

    @Test fun tinNhacKhongPhaiViecXong() {
        assertTrue(TrangThaiViec.laTuDong("KHẨN: Nộp báo cáo trường")); assertTrue(TrangThaiViec.laTuDong("Bản tin buổi sáng: tóm tắt"))
        assertFalse(TrangThaiViec.laTuDong("soạn nháp email mời họp"))
    }

    @Test fun mayTinhBangKhongEpDoc() {
        val tuDo = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        assertEquals(tuDo, huongTheoMan(true, ngang = false, manLon = true))
        assertNotEquals(tuDo, huongTheoMan(true, ngang = false)); assertNotEquals(tuDo, huongTheoMan(true, ngang = true, manLon = true))
    }

    @Test fun anTepKyThuat() {
        listOf("AI-Team.apk.tai", "AI-Team.apk.moi", "apk-version.json").forEach { assertTrue(it, laTepKyThuat(it)) }
        listOf("PAOS.apk", "Bao_cao.docx", "du-lieu.json").forEach { assertFalse(it, laTepKyThuat(it)) }
    }
}
