package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ngay.DeXuat
import com.drtamphuc.aiteam.os.ngay.DieuNhac
import com.drtamphuc.aiteam.os.ngay.DieuNhac.Doi
import com.drtamphuc.aiteam.os.ngay.DieuNhac.Kieu
import com.drtamphuc.aiteam.os.ngay.DieuNhac.Nguon
import com.drtamphuc.aiteam.os.ngay.DieuNhac.Them
import com.drtamphuc.aiteam.os.ngay.NhatKy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/** Nhắc nhở điều khiển bằng lời, kể cả gõ không dấu; câu không phải lệnh nhắc thì không được nhận nhầm. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DieuNhacTest {
    private val luc = LocalDateTime.of(2026, 12, 23, 20, 0)
    private fun h(s: String) = DieuNhac.hieu(s, luc)
    private fun doi(s: String) = h(s) as? Doi ?: throw AssertionError("$s -> ${h(s)}")
    private fun them(s: String) = h(s) as? Them ?: throw AssertionError("$s -> ${h(s)}")

    @Test fun datNhacLap() {
        for ((c, v) in listOf(
            "mỗi sáng 7 giờ nhắc tôi uống thuốc" to Triple("Uống thuốc", "07:00", "daily"),
            "nhắc anh uống thuốc mỗi sáng lúc 7h" to Triple("Uống thuốc", "07:00", "daily"),
            "hằng ngày nhắc em tập thể dục lúc 17h30" to Triple("Tập thể dục", "17:30", "daily"),
            "Từ nay mỗi tối 9 giờ nhắc anh đọc sách nhé" to Triple("Đọc sách", "21:00", "daily"),
            "thứ 2 đến thứ 6 nhắc tôi điểm danh lúc 7h15" to Triple("Điểm danh", "07:15", "weekdays"),
            "moi toi nhac anh doc sach" to Triple("Doc sach", "20:00", "daily"),
        )) { val t = them(c); assertEquals(c, v, Triple(t.viec, t.gio.single(), t.lap)); assertEquals(c, "nhac", t.loai) }
        val n = them("mỗi 2 tiếng nhắc uống nước"); assertEquals("Uống nước", n.viec); assertEquals("08:00", n.gio.first()); assertEquals(7, n.gio.size)
        assertTrue(them("mỗi tối nhắc anh đọc sách").tuChonGio)
        assertEquals("viec", them("Mỗi sáng 6 giờ rưỡi tóm tắt thư mới").loai)
    }

    @Test fun dungHuyBatXem() {
        for ((c, k) in listOf("đừng nhắc uống nước nữa" to Kieu.DUNG, "dung nhac uong nuoc nua" to Kieu.DUNG, "thôi khỏi nhắc uống nước" to Kieu.DUNG, "em ơi tắt nhắc uống nước đi" to Kieu.DUNG,
            "không cần nhắc uống nước nữa" to Kieu.DUNG, "hủy nhắc uống nước" to Kieu.HUY, "xoá lời nhắc uống nước" to Kieu.HUY, "nhắc lại uống nước" to Kieu.BAT, "bật lại nhắc uống nước" to Kieu.BAT,
            "uống nước thôi không cần nhắc nữa" to Kieu.DUNG)) { val d = doi(c); assertEquals(c, k, d.kieu); assertEquals(c, listOf("uong", "nuoc"), d.tu) }
        assertEquals("19:00", doi("dừng nhắc uống nước lúc 19 giờ").gio)
        assertTrue(doi("tắt hết nhắc nhở").het); assertTrue(doi("đừng nhắc nữa").tu.isEmpty())
        assertEquals(listOf("sach"), doi("dừng nhắc đọc sách").tu - "doc")
        for (c in listOf("em đang nhắc gì vậy", "đang nhắc những gì", "xem các lời nhắc", "danh sách nhắc nhở", "có những lời nhắc nào")) assertEquals(c, Kieu.XEM, doi(c).kieu)
    }

    @Test fun khongNhanNham() {
        for (c in listOf("tắt nhạc", "tat nhac", "tat nhac di", "bật nhạc lên", "dừng ghi âm", "xoá ghi chú nhắc nộp bài", "huỷ việc", "nhắc tôi 3 giờ chiều gọi điện", "mai 8 giờ nhắc nộp báo cáo",
            "mỗi ngày nên uống bao nhiêu nước?", "mỗi ngày tôi đều mệt", "tắt wifi", "hủy cuộc gọi", "tóm tắt bài hôm nay", "bỏ qua phần này", "không uống nước có sao không", "thứ 5 hằng tuần nhắc tôi họp",
            "tôi không uống nước", "Đừng dịch câu này", "xoá file báo cáo", "soạn tin nhắc cô nộp bài", "thôi được rồi")) assertNull(c, h(c))
    }

    @Test fun khopVaHoiLai() {
        val ds = listOf(Nguon("lich", "1", "Sếp uống một cốc nước nhé", gio = "09:00"), Nguon("lich", "2", "Sếp uống một cốc nước nhé", gio = "19:00"), Nguon("lich", "3", "Bản tin buổi sáng", gio = "06:30"),
            Nguon("viec", "4", "Nộp báo cáo khoa"), Nguon("viec", "5", "Nộp báo cáo lớp"), Nguon("co", "nghi-mat", "Nghỉ mắt khi lướt mạng lâu", goiKhac = listOf("nghi mat")), Nguon("lich", "6", "Ngủ sớm", bat = false))
        fun k(s: String) = DieuNhac.khop(doi(s), ds).map { it.id }
        assertEquals(listOf("1", "2"), k("đừng nhắc uống nước nữa")); assertFalse(DieuNhac.phaiHoi(DieuNhac.khop(doi("đừng nhắc uống nước nữa"), ds)))
        assertEquals(listOf("2"), k("đừng nhắc uống nước lúc 19 giờ")); assertEquals(listOf("nghi-mat"), k("đừng nhắc nghỉ mắt nữa"))
        assertTrue(DieuNhac.phaiHoi(DieuNhac.khop(doi("đừng nhắc nộp báo cáo"), ds))); assertEquals(listOf("4"), k("đừng nhắc nộp báo cáo khoa"))
        assertEquals(listOf("6"), k("nhắc lại ngủ sớm")); assertEquals(listOf("3"), k("dừng bản tin buổi sáng")); assertEquals(emptyList<String>(), k("dừng nhắc tưới cây"))
        assertFalse("dừng hết không đụng tới việc trong sổ", "4" in k("tắt hết nhắc nhở"))
    }

    @Test fun lamThatVaTraLai() = runBlocking {
        val c = RuntimeEnvironment.getApplication(); androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(c); OsDb.reset()
        val repo = Repository(c); val id = repo.addTask("Nộp báo cáo khoa", "2099-12-24 08:00")
        val d = DieuNhac.lam(c, repo, "đừng nhắc nộp báo cáo khoa nữa")!!
        assertTrue(d, "thôi nhắc" in d && "vẫn còn trong sổ" in d); assertEquals("", repo.dao.openTasksNow().single().due)
        assertTrue(NhatKy.hoanTac(c, repo, NhatKy.homNay(c).first())); assertEquals("2099-12-24 08:00", repo.dao.openTasksNow().single { it.id == id || it.title == "Nộp báo cáo khoa" }.due)
        assertTrue("Uống nước" in DieuNhac.lam(c, repo, "đừng nhắc uống nước nữa")!!); assertTrue("nao-nuoc" in DeXuat.loaiTat(c))
        DieuNhac.lam(c, repo, "nhắc lại uống nước"); assertFalse("nao-nuoc" in DeXuat.loaiTat(c))
        assertTrue("Nộp báo cáo khoa" in DieuNhac.lam(c, repo, "em đang nhắc gì vậy")!!)
        assertTrue("việc nào" in DieuNhac.lam(c, repo, "đừng nhắc nữa")!!)
        OsDb.reset()
    }

    /** Vuốt gọi trợ lý đã bỏ hẳn: bản cài không được đăng ký làm trợ lý hệ thống nữa, để Circle to Search của Google còn chỗ. */
    @Test fun khongConDangKyTroLyHeThong() {
        val m = java.io.File("src/main/AndroidManifest.xml").readText()
        for (x in listOf("android.intent.action.ASSIST", "VoiceInteraction", "BIND_VOICE_INTERACTION", "BIND_RECOGNITION_SERVICE")) assertFalse(x, x in m)
    }

    @Test fun huyDungCaiVuaDatKhongDungLoiNhacMoiNgay() {
        val ngay = listOf("09:00", "11:00", "13:00").mapIndexed { i, g -> Nguon("lich", "n$i", "Sếp uống một cốc nước nhé", gio = g, mota = "mỗi ngày $g") }
        val nay = Nguon("viec", "v", "uong nuoc", gio = "09:00", mota = "hôm nay 09:00")
        fun k(s: String, ds: List<Nguon>) = DieuNhac.khop(doi(s), ds).map { it.id }
        assertEquals(listOf("v"), k("huy nhac uong nuoc", ngay + nay))
        assertEquals(listOf("v"), k("huy cai uong nuoc hom nay", ngay + nay))
        // Hôm nay không có lời nhắc riêng thì không được tắt lời nhắc mỗi ngày.
        assertEquals(emptyList<String>(), k("huỷ nhắc uống nước hôm nay", ngay))
        assertEquals(3, k("đừng nhắc uống nước nữa", ngay).size)
        val g = DieuNhac.gopGio(ngay + nay)
        assertEquals(2, g.size); assertEquals("mỗi ngày 09:00, 11:00, 13:00", g[0].mota)
    }
}
