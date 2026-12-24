package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.LichTrung
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** U02: thẻ "Lịch trùng giờ" nêu đúng cặp xung đột và gợi ý của máy chủ; không có thì ẩn. */
class LichTrungTest {
    private val homNay = JSONObject("""{"ok":true,"xungDot":[
        {"a":"Họp giao ban khoa","gioA":"08:00","nguonA":"Lịch nhắc","b":"Dạy lớp YHCT K15","gioB":"08:30","nguonB":"Sổ cam kết · Phòng đào tạo",
         "phuongAn":["Giữ \"Dạy lớp YHCT K15\" (08:30), dời \"Họp giao ban khoa\" sang 10:00–11:00.","Xin vắng hoặc ủy quyền dự \"Họp giao ban khoa\" (soạn nháp để Sếp duyệt, không tự gửi)."]}]}""")

    private val apiLich = JSONObject("""{"ok":true,"ngay":"2026-12-20","suKien":[],"xungDot":[
        {"a":{"tieuDe":"Họp Sở Y tế","batDau":"14:00","ketThuc":"15:00","nguon":"Lịch nhắc"},
         "b":{"tieuDe":"Khám bệnh chiều","batDau":"14:30","ketThuc":"16:00","nguon":"Sổ cam kết"},
         "phutTrung":30,"khe":"16:00","phuongAn":["Giữ \"Họp Sở Y tế\" (14:00), dời \"Khám bệnh chiều\" sang 16:00–17:30."]}]}""")

    @Test fun docDangHomNayNeuDungCap() {
        val ds = LichTrung.doc(homNay)
        assertEquals(1, ds.size)
        val x = ds[0]
        assertEquals("Họp giao ban khoa", x.a.tieuDe)
        assertEquals("08:30", x.b.batDau)
        assertEquals("Sổ cam kết · Phòng đào tạo", x.b.nguon)
        assertEquals("\"Họp giao ban khoa\" trùng giờ với \"Dạy lớp YHCT K15\"", LichTrung.tomTat(x))
        assertTrue(LichTrung.goiY(x).startsWith("Giữ \"Dạy lớp YHCT K15\""))
        assertEquals(2, x.phuongAn.size)
    }

    @Test fun docDangApiLichCoGioKetThucVaPhutTrung() {
        val x = LichTrung.doc(apiLich).single()
        assertEquals("14:00–15:00 · Họp Sở Y tế (Lịch nhắc)", LichTrung.dong(x.a))
        assertEquals("14:30–16:00 · Khám bệnh chiều (Sổ cam kết)", LichTrung.dong(x.b))
        assertEquals(30, x.phutTrung)
        assertTrue(LichTrung.tomTat(x).endsWith("(chồng 30 phút)"))
    }

    @Test fun khongCoXungDotThiRongDeAnThe() {
        assertTrue(LichTrung.doc(JSONObject("""{"ok":true,"xungDot":[]}""")).isEmpty())
        assertTrue(LichTrung.doc(JSONObject("""{"ok":true}""")).isEmpty())
        assertTrue(LichTrung.doc(null).isEmpty())
        assertTrue(LichTrung.doc("không phải json").isEmpty())
    }

    @Test fun thieuTenMotViecThiBoKhongDoan() {
        val j = JSONObject("""{"xungDot":[{"a":"Họp","gioA":"08:00","b":"","gioB":"08:00"},{"a":null,"b":"Dạy"}]}""")
        assertTrue(LichTrung.doc(j).isEmpty())
    }

    @Test fun capLapLaiDaoThuTuChiGiuMot() {
        val j = JSONObject("""{"xungDot":[{"a":"A","gioA":"08:00","b":"B","gioB":"08:15"},{"a":"B","gioA":"08:15","b":"A","gioB":"08:00"}]}""")
        assertEquals(1, LichTrung.doc(j).size)
    }

    @Test fun khongCoPhuongAnThiDungCauChungKhongBiaGio() {
        val x = LichTrung.doc(JSONObject("""{"xungDot":[{"a":"A","gioA":"08:00","b":"B","gioB":"08:15"}]}""")).single()
        assertEquals(LichTrung.GOI_Y_MAC_DINH, LichTrung.goiY(x))
        assertEquals("08:00 · A", LichTrung.dong(x.a))
    }

    @Test fun nhanMangTranVaChuoiJson() {
        assertEquals(1, LichTrung.doc(homNay.getJSONArray("xungDot")).size)
        assertEquals(1, LichTrung.doc(apiLich.toString()).size)
    }
}
