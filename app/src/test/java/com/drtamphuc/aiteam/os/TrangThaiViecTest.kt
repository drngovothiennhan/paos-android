package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.data.TrangThaiViec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nhãn việc theo hợp đồng chống treo: trạng thái chờ có lý do, "Cần thử lại" luôn có lý do, mất nhịp > 30 giây báo chờ máy chủ. */
class TrangThaiViecTest {
    private val now = 1_800_000_000_000L

    @Test fun choCoLyDoHienNguyenVan() {
        assertEquals("Chờ hạn mức: Hết lượt tính phí hôm nay", TrangThaiViec.nhan("cho-han-muc", "Hết lượt tính phí hôm nay", 0, now))
        assertEquals("Tạm dừng", TrangThaiViec.nhan("tam-dung", "", 0, now))
        assertEquals("Chờ Sếp duyệt: Gửi thư cho Sở", TrangThaiViec.nhan("cho-sep", "Gửi thư cho Sở", 0, now))
        assertEquals("Đã huỷ", TrangThaiViec.nhan("da-huy", "", 0, now))
    }

    @Test fun canThuLaiLuonCoLyDo() {
        assertEquals("Cần thử lại: AI Team chưa phản hồi sau 90 giây", TrangThaiViec.nhan("can-thu-lai", "AI Team chưa phản hồi sau 90 giây", 0, now))
        assertEquals("Cần thử lại: máy chủ chưa ghi lý do", TrangThaiViec.nhan("can-thu-lai", "  ", 0, now))
    }

    @Test fun dangXuLyMatNhipQua30GiayBaoChoMayChu() {
        assertEquals("Đang chờ máy chủ phản hồi…", TrangThaiViec.nhan("dang-xu-ly", "", now - 31_000, now))
        assertNull(TrangThaiViec.nhan("dang-xu-ly", "", now - 5_000, now))
        assertNull(TrangThaiViec.nhan("dang-xu-ly", "", 0, now))
        // Đồng hồ máy chậm hơn máy chủ 40 giây: nhịp vừa xong theo giờ máy chủ thì chưa báo.
        assertNull(TrangThaiViec.nhan("dang-xu-ly", "", now + 35_000, now, lech = 40_000))
    }

    @Test fun mayChuCuHoacXongBinhThuongGiuNhanCu() {
        assertNull(TrangThaiViec.nhan("", "", 0, now))
        assertNull(TrangThaiViec.nhan("co-ban-nhap", "", 0, now))
        assertNull(TrangThaiViec.nhan("da-duyet", "", 0, now))
        assertNull(TrangThaiViec.nhan("la-qua", "", 0, now))
        assertNull(TrangThaiViec.nhan(null as JSONObject?))
    }

    @Test fun docTuJsonViecVaNhanBietChongTreo() {
        val o = JSONObject("""{"id":"j1","status":"running","trangThai":"cho-han-muc","lyDo":"Ngân sách tăng thêm 0đ","nhipAt":0}""")
        assertEquals("Chờ hạn mức: Ngân sách tăng thêm 0đ", TrangThaiViec.nhan(o, now))
        assertTrue(TrangThaiViec.coChongTreo(o))
        assertFalse(TrangThaiViec.coChongTreo(JSONObject("""{"status":"running"}""")))
        assertNull(TrangThaiViec.nhan(JSONObject("""{"status":"error","lyDo":null}"""), now))
    }

    @Test fun lyDoDaiDuocRutGon() {
        val dai = "x".repeat(300)
        val n = TrangThaiViec.nhan("can-thu-lai", dai, 0, now)!!
        assertTrue(n.length <= "Cần thử lại: ".length + TrangThaiViec.DAI_LY_DO)
        assertTrue(n.endsWith("…"))
        assertEquals("a b", TrangThaiViec.gon("  a \n b "))
        assertTrue(TrangThaiViec.canChuY("can-thu-lai") && !TrangThaiViec.canChuY("dang-xu-ly"))
    }
}
