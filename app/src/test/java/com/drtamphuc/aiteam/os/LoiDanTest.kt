package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.ViecNhe
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import com.drtamphuc.aiteam.os.ngay.LoiDan
import com.drtamphuc.aiteam.os.ngay.LoiDan.Viec
import com.drtamphuc.aiteam.os.ngay.NguCanhNgay
import com.drtamphuc.aiteam.os.ui.LoiPaos
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

/** Dặn một lần cho buổi học: hiểu đúng buổi, đúng nhánh trực tuyến/tại lớp, không nuốt câu hỏi thường. */
class LoiDanTest {
    private val luc = LocalDateTime.of(2026, 12, 22, 20, 30) // thứ Ba
    private val lop = Buoi(3, 780, 950, "Ngoại cơ sở II", "", taiLop = true)
    private val truc = lop.copy(truc = true, taiLop = false, link = "https://teams.microsoft.com/l/meetup-join/abc")
    private val nhip = NhipHoc(listOf(lop, Buoi(5, 420, 600, "Dược lý", "Phòng 3.1", taiLop = true)), emptyList())
    // Nguyên văn câu dặn ngày 22/12
    private val cauDan = "mai lúc học ngoại cơ sở 2 em kiểm tra xem online hay offline, online thì em tự vô team và ghi chú giúp anh, offline thì nhắc anh liên hệ thầy xin tài liệu, xác nhận anh có tham gia học tại lớp chưa và tìm tài liệu cho anh"

    @Test fun hieuDungCauDanThat() {
        val d = LoiDan.hieu(cauDan, nhip, luc)!!
        assertEquals(LocalDate.of(2026, 12, 23), d.ngay); assertEquals(780, d.bd)
        assertTrue(d.truc.toString(), Viec.VAO_LOP in d.truc && Viec.GHI_BAI in d.truc && Viec.XIN_TAI_LIEU !in d.truc)
        assertTrue(d.lop.toString(), Viec.XIN_TAI_LIEU in d.lop && Viec.HOI_CO_MAT in d.lop && Viec.TIM_TAI_LIEU in d.lop && Viec.VAO_LOP !in d.lop)
        // Viết hoa hết và không dấu vẫn vậy
        assertEquals(d.lop, LoiDan.hieu(cauDan.uppercase(), nhip, luc)!!.lop)
    }

    @Test fun banPhimTelexVaVietTat() {
        val dung = LoiDan.hieu(cauDan, nhip, luc)!!
        listOf("ofline", "off line", "off", "offline").forEach { o -> listOf("onl", "online").forEach { n ->
            val d = LoiDan.hieu(cauDan.replace("offline", o).replace("online", n), nhip, luc)
            assertEquals("$o/$n", dung.truc to dung.lop, d?.truc to d?.lop) } }
        val hong = dung.copy(truc = Viec.entries.toSet(), lop = emptySet())
        assertEquals(dung.lop, LoiDan.gop(listOf(hong), dung, luc.toLocalDate())[0].lop)
        assertTrue("muốn em làm gì" in LoiDan.loiNhan(hong, lop, true, luc.toLocalDate()))
    }

    @Test fun noiLaiDungHinhThucTrongLich() {
        val d = LoiDan.hieu(cauDan, nhip, luc)!!; val nay = luc.toLocalDate()
        LoiDan.loiNhan(d, lop, true, nay).let { assertTrue(it, "học tại lớp (chưa có phòng)" in it && "11:00" in it && "xin tài liệu" in it && "Nếu lịch đổi sang trực tuyến" in it) }
        LoiDan.loiNhan(d, truc, true, nay).let { assertTrue(it, "học trực tuyến" in it && "12:57" in it && "điểm danh" in it) }
        LoiDan.loiNhan(d, truc.copy(link = ""), true, nay).let { assertTrue(it, "chưa có liên kết" in it) }
        LoiDan.loiNhan(d, truc, false, nay).let { assertTrue(it, "chưa tự vào thay được" in it) }
        assertTrue("trực tuyến" in LoiDan.baoTruoc(d, truc).tieu); assertTrue("tại lớp" in LoiDan.baoTruoc(d, lop).tieu)
    }

    @Test fun loiNhacRiengGiuNguyenChu() {
        val d = LoiDan.hieu("mai học ngoại cơ sở 2 nhắc anh mang ống nghe", nhip, luc)!!
        assertEquals("mang ống nghe", d.nhac)
        assertTrue("mang ống nghe" in LoiDan.baoTruoc(d, lop).noi)
    }

    @Test fun khongNeuTenMonThiLayBuoiDuyNhatNgayDo() {
        listOf("mai học online thì em vào Teams ghi chú giúp anh nhé", "mai đi học nhắc anh mang ống nghe", "mai lên lớp nhắc anh nộp bài").forEach { assertEquals(it, "Ngoại cơ sở II", LoiDan.hieu(it, nhip, luc)?.mon) }
    }

    @Test fun khongNuotCauThuong() {
        listOf("mai học môn gì", "ngoại cơ sở 2 học online hay offline?", "Ngoại cơ sở II là môn gì", "soạn đề cương ngoại cơ sở 2 giúp anh", "hôm nay anh mệt quá",
            "mai 7 giờ nhắc anh mang hồ sơ", "tóm tắt bài ngoại cơ sở 2 hôm trước", "nhắc anh gọi mẹ lúc 8 giờ tối", "mai học giải phẫu bệnh nhắc anh mang áo blouse").forEach { assertNull(it, LoiDan.hieu(it, nhip, luc)) }
    }

    @Test fun gopVaDocLai() {
        val nay = luc.toLocalDate()
        val a = LoiDan.hieu(cauDan, nhip, luc)!!; val b = LoiDan.hieu("mai học ngoại cơ sở 2 nhắc anh mang ống nghe", nhip, luc)!!
        val ds = LoiDan.gop(LoiDan.gop(emptyList(), a, nay), b, nay)
        assertEquals(1, ds.size); assertEquals(a.lop, ds[0].lop); assertEquals("mang ống nghe", ds[0].nhac)
        assertEquals(ds, LoiDan.tuChu(LoiDan.thanhChu(ds))); assertEquals(emptyList<LoiDan.Dan>(), LoiDan.tuChu("hỏng"))
        assertTrue(LoiDan.gop(ds, b.copy(ngay = nay.plusDays(9)), nay.plusDays(8)).size == 1)
    }

    @Test fun mocKhongGoiTruocSauGioSang() {
        val som = LoiDan.Dan(LocalDate.of(2026, 12, 24), 420, "Dược lý", "", setOf(), setOf(Viec.HOI_CO_MAT))
        assertEquals(6, LoiDan.lucTruoc(som).hour); assertEquals(11, LoiDan.lucTruoc(LoiDan.hieu(cauDan, nhip, luc)!!).hour)
    }

    @Test fun chaoTheoNgayThat() {
        fun c(h: Int, viec: List<Pair<String, String>> = emptyList(), n: NhipHoc = nhip, ngay: Int = 22) = LoiPaos.chao("sếp", n, viec, LocalDateTime.of(2026, 12, ngay, h, 30))
        assertTrue(c(20), "Ngoại cơ sở II" in c(20)); assertTrue(c(13, ngay = 23), "Đang giờ" in c(13, ngay = 23)); assertTrue(c(11, ngay = 23), "13:00" in c(11, ngay = 23))
        assertTrue(c(9, listOf("Nộp báo cáo" to "2026-12-22")).contains("Nộp báo cáo")); assertTrue("Khuya" in c(1))
        (0..23).forEach { h -> assertTrue(c(h), c(h).first().isUpperCase() && c(h).length < 140) }
        assertTrue(LoiPaos.goiY(nhip, true, luc).size in 2..3)
        LoiPaos.goiY(nhip, true, luc).first { !it.gui }.let { assertNotNull(it.cau, LoiDan.hieu(it.cau, nhip, luc)) }
    }

    @Test fun nguCanhNgayNoiRoBuoiNaoDaXong() {
        val t = NguCanhNgay.dung(luc, listOf(Buoi(2, 780, 1000, "Nội cơ sở II", truc = true)), listOf(lop), (1..7).map { "Việc $it" to "" }, listOf("x"))
        assertTrue(t, "đã xong" in t && "Ngoại cơ sở II (tại lớp)" in t && "2 việc khác" in t)
    }

    @Test fun thanMetThiKhongTraBangViec() {
        listOf("nhiều việc quá anh không biết bắt đầu từ đâu", "hôm nay mệt quá", "áp lực quá").forEach { assertTrue(it, ViecNhe.laTamSu(it) && !ViecNhe.laHoiViecTruoc(it)) }
        listOf("việc nào làm trước", "bệnh nhân mệt mỏi chán ăn").forEach { assertFalse(it, ViecNhe.laTamSu(it)) }
    }
}
