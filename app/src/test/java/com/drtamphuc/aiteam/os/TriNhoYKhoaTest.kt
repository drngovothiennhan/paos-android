package com.drtamphuc.aiteam.os

import android.app.Application
import android.app.KeyguardManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ai.PhanLuong
import com.drtamphuc.aiteam.os.brain.PaosFile
import com.drtamphuc.aiteam.os.brain.PaosKho
import com.drtamphuc.aiteam.os.congdong.ChoKyNang
import com.drtamphuc.aiteam.os.data.ChuKin
import com.drtamphuc.aiteam.os.data.Memory
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class TriNhoYKhoaTest {
    @get:Rule val compose = createComposeRule()
    private val c get() = ApplicationProvider.getApplicationContext<Application>()
    private val cu = ChuKin.layKhoa
    @After fun tra() { ChuKin.layKhoa = cu }
    private val cho = File("../../../cho-ky-nang")
    private fun danhMuc() = ChoKyNang.docDanhMuc(File(cho, "index.json").readText())
    private fun chup(ten: String) = compose.onRoot().captureRoboImage("build/anh/$ten.png")

    @Test fun triNhoMaHoaMoLaiDungVaSuaThiHong() {
        val k = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(); ChuKin.layKhoa = { k }
        val m = Memory("1", "Điều riêng tư", "Sở thích", "2026-12-23"); val kin = ChuKin.dong(m)!!
        assertFalse("Điều riêng tư" in kin.text || "Sở thích" in kin.source)
        assertEquals(m, ChuKin.mo(kin))
        assertNotEquals("mỗi lần một bản mã", kin.text, ChuKin.dong(m)!!.text)
        val la = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(); ChuKin.layKhoa = { la }
        assertNull("khoá máy khác không mở được", ChuKin.mo(kin))
        ChuKin.layKhoa = { error("máy không có kho khoá") }
        assertNull("không mã hoá được thì không ghi chữ trần", ChuKin.dong(m))
        assertEquals("cũ", ChuKin.mo("cũ"))
    }

    @Test fun triNhoKhoaSanKhiMayCoKhoa() {
        Shadows.shadowOf(c.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        KhoaKhongGian.quenDaMo()
        KhoaKhongGian.roi(c, nho = false) // Ký Ức không khoá: rời ra không được mở luôn Trí nhớ
        KhongGian.themChu(c, "Mã tủ đồ ở phòng khám", KhongGian.DAN)
        assertTrue(KhoaKhongGian.khoaNho(c, System.currentTimeMillis() + 120_000))
        compose.setContent { OsTheme { Surface { MemoryScreen(Repository(c)) } } }
        compose.onNodeWithText("Trí nhớ đang khoá").assertExists()
        compose.onAllNodesWithText("Mã tủ đồ", substring = true).assertCountEquals(0)
        chup("tri-nho-khoa")
    }

    @Test fun nguoiKhacCoTriNhoRiengTrenMay() {
        KhongGian.themChu(c, "Xe gửi ở tầng hầm B2", KhongGian.DAN)
        compose.setContent { OsTheme { Surface { MemoryScreen(Repository(c)) } } }
        compose.onNodeWithText("Xe gửi ở tầng hầm B2").assertExists()
        compose.onAllNodesWithText("AI Team", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("sếp", substring = true).assertCountEquals(0)
        chup("tri-nho-tren-may")
    }

    @Test fun suaSoNhoDungMotDieu() {
        val so = "# Ghi nhớ\n\n## Thói quen\n- Dậy sớm\n- **Uống** trà\n\n## Khác\nCâu trần\n"
        assertEquals(listOf("Thói quen", "Khác"), SoNho.chia(so).map { it.ten })
        assertEquals("Uống trà", SoNho.chu(SoNho.chia(so)[0].dieu[1]))
        assertEquals(so.replace("- Dậy sớm", "- Dậy 6 giờ"), SoNho.doi(so, "- Dậy sớm", "Dậy 6 giờ"))
        assertEquals(so.replace("- Dậy sớm\n", ""), SoNho.doi(so, "- Dậy sớm", null))
        assertNull(SoNho.doi(so, "- Không có", "x"))
        assertTrue(SoNho.them(so, "Mới\nhai dòng").endsWith("\n- Mới hai dòng\n"))
    }

    @Test fun moiMonDangPhatDeuCaiDuocVaCoTriThuc() {
        val mon = danhMuc().filter(YKhoa::la)
        assertTrue("${mon.size}", mon.size >= 27)
        assertTrue(mon.none { it.nganh.isBlank() || it.soBai == 0 || it.capNhat.isBlank() })
        mon.forEach { m ->
            val b = File(cho, m.tep).readBytes(); assertNull(m.id, ChoKyNang.xacMinh(m, b))
            val r = PaosFile.doc(b); assertTrue(m.id + " " + r, r is PaosFile.Ket.Ok)
            (r as PaosFile.Ket.Ok).goi.let { g -> assertEquals(m.id, 0, g.dongHong); assertEquals(m.id, m.soHat, g.hat.size); assertTrue(m.id, g.hat.isNotEmpty()) }
        }
        val m = mon.first { it.id == "mon-ngoai-co-so" }
        val loi = PaosKho.nap(c, File(cho, m.tep).readBytes(), 5000)
        assertTrue(loi, loi.startsWith("Đã nạp") && "Kỹ năng không nạp được" !in loi)
        assertTrue(PaosKho.passages(c).any { "Ngoại cơ sở" in it.src })
        assertEquals(listOf(m.id), ChoKyNang.canCapNhat(mon.map { if (it.id == m.id) it.copy(phienBan = "9.0.0") else it }, ChoKyNang.daCai(c)).map { it.id })
    }

    @Test fun mucYKhoaChiaChuyenNganhRoiTungMon() {
        val mon = danhMuc().filter(YKhoa::la); val ten = YKhoa.chia(mon).map { it.first }
        assertEquals(listOf("Y học cơ sở", "Lâm sàng", "Y học cổ truyền", "Sức khoẻ cộng đồng", "Ngoại ngữ y khoa"), ten)
        assertEquals(mon.size, YKhoa.chia(mon).sumOf { it.second.size })
        assertEquals("Môn khác", YKhoa.chia(listOf(mon[0].copy(nganh = "moi-la"))).single().first)
        compose.setContent { OsTheme { Surface { Column(Modifier.verticalScroll(rememberScrollState())) {
            TheYKhoa(mon, emptyMap()) {}; KhoYKhoa(mon, mapOf("mon-giai-phau" to "0.9.0", "mon-sinh-ly" to mon.first { it.id == "mon-sinh-ly" }.phienBan), null, {}, {}, {}) } } } }
        compose.onAllNodesWithText("Y1", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Cập nhật").assertExists()
        chup("y-khoa")
    }

    @Test fun troChuyenThuongDeuGiaoAiTeam() {
        listOf("hôm qua Việt Nam đá với ai", "nên mua điện thoại nào dưới 10 triệu", "thủ đô nước Úc là thành phố nào", "phim này kết thúc ra sao", "cho anh vài món ăn tối nay", "đội tuyển đang đứng thứ mấy").forEach { assertTrue(it, PhanLuong.nenGiao(it)) }
        listOf("bật đèn pin", "27*15 bằng bao nhiêu", "chào em", "bạn là ai", "xem việc hôm nay", "chế độ tối ở đâu", "ừ").forEach { assertFalse(it, PhanLuong.nenGiao(it)) }
    }

    @Test fun manTuChayDocLuotLaHieu() {
        fun o(id: String, gio: String, lap: String, ngay: String?, loai: String, chu: String, bat: Boolean = true) = JSONObject().put("id", id).put("time", gio).put("repeat", lap).put("kind", loai).put("text", chu).put("enabled", bat).apply { if (ngay != null) put("date", ngay) }
        val ds = TuChay.doc(JSONArray(listOf(
            o("a", "11:00", "once", "2026-12-23", "nhac", "Hôm nay học CHIỀU Ngoại cơ sở II, 13:00-15:50 (tiết 7-9), tại lớp."),
            o("b", "12:30", "once", "2026-12-24", "nhac", "Ngày mai học CHIỀU Chẩn đoán hình ảnh, 13:00-15:50, trực tuyến."),
            o("d", "06:30", "daily", null, "viec", "Bản tin buổi sáng: tóm tắt lịch và thư quan trọng"),
            o("e", "08:00", "daily", null, "web", "https://hiutmc.com"),
            o("f", "07:00", "weekdays", null, "nhac", "Uống nước", false))))
        val luc = LocalDateTime.of(2026, 12, 23, 12, 40); val n = TuChay.chia(ds, luc)
        assertEquals(listOf("b"), n.sap.flatMap { it.second }.map { it.id }); assertEquals(listOf("a"), n.qua.map { it.id }); assertEquals(3, n.lap.size)
        assertEquals("Học Ngoại cơ sở II" to "13:00-15:50 · tại lớp", TuChay.tieu(ds[0])); assertEquals("Bản tin buổi sáng", TuChay.tieu(ds[2]).first)
        assertEquals("Kiểm tra trang hiutmc.com", TuChay.tieu(ds[3]).first)
        assertNull(TuChay.keTiep(ds[4], luc)); assertEquals(LocalDateTime.of(2026, 12, 24, 6, 30), TuChay.keTiep(ds[2], luc))
        assertEquals("thứ Sáu tối nhảy sang thứ Hai", 28, TuChay.keTiep(ds[4].copy(bat = true), LocalDateTime.of(2026, 12, 25, 9, 0))!!.dayOfMonth)
        compose.setContent { OsTheme { Surface { androidx.compose.foundation.lazy.LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) { noiDungTuChay(ds, luc, false, {}, {}, {}) } } } }
        chup("tu-chay-moi")
    }
}
