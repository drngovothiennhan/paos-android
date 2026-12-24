package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.congdong.MayChuChung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MayChuChungTest {
    /** 23/12: bàn phím tiếng Việt đổi "example" thành "ẽample", người dùng chỉ thấy không tạo được tài khoản. */
    @org.junit.Test fun thuCoDauThiChiRoChoSai() {
        val f = { s: String -> com.drtamphuc.aiteam.os.congdong.CongDong.loiThu(s) }
        org.junit.Assert.assertTrue(f("thu@ẽample.com")!!.contains("ẽ"))
        org.junit.Assert.assertTrue(f("thu@gmail")!!.contains("chưa đúng"))
        org.junit.Assert.assertNull(f("ten.toi+1@gmail.com"))
    }

    @Test fun chuaCamKetThiBaoDungLoi() {
        val e = runCatching { MayChuChung.doc(403, """{"ok":false,"canCamKet":true,"noiDung":"Tôi đủ 18","error":"x"}""") }.exceptionOrNull()
        assertTrue(e is MayChuChung.CanCamKet); assertEquals("Tôi đủ 18", (e as MayChuChung.CanCamKet).noiDung)
    }
    @Test fun loiMayChuNoiTiengViet() {
        assertEquals("Sai mật khẩu", runCatching { MayChuChung.doc(401, """{"ok":false,"error":"Sai mật khẩu"}""") }.exceptionOrNull()?.message)
        assertTrue(runCatching { MayChuChung.doc(502, "<html>") }.exceptionOrNull()?.message!!.startsWith("Máy chủ đang bận"))
    }
    @Test fun docDanhSachViec() {
        val ds = MayChuChung.docViec(org.json.JSONObject("""{"viec":[{"id":"a","cau":"tóm tắt","tt":"dang"},{"id":"b","cau":"dịch","tt":"xong","kq":"ok"}]}"""))
        assertTrue(ds[0].dangChay); assertEquals("Đang làm", ds[0].nhan); assertFalse(ds[1].dangChay); assertEquals("ok", ds[1].kq)
        assertTrue(MayChuChung.docViec(org.json.JSONObject("{}")).isEmpty())
    }
}
