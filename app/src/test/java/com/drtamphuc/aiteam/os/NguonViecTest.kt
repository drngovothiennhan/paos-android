package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.NguonViec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** C04: việc rút tự động luôn kèm đoạn nguồn, thiếu hạn/người giao thì ghi "chưa nêu", không đoán. */
class NguonViecTest {
    private val today = JSONObject("""{"camKet":{"soPhatHien":2,"phatHien":[
        {"id":"ck1","viec":"Nộp báo cáo ATTP","han":"chưa nêu","hanChuaNeu":true,"nguoi":"chưa nêu","kenh":"Zalo","tu":"Chị Lan","trich":"[Zalo · Chị Lan] “Anh nộp giúp em báo cáo ATTP nhé”"},
        {"id":"ck2","viec":"Họp Sở Y tế","han":"2026-12-22 08:00","hanChuaNeu":false,"nguoi":"Sở Y tế","kenh":"Gmail","tu":"so-yte","trich":""}]}}""")

    @Test fun docMucPhatHienTuApiToday() {
        val ds = NguonViec.phatHien(today)
        assertEquals(listOf("ck1", "ck2"), ds.map { it.id })
        val a = ds[0]
        assertTrue(a.hanChuaNeu)
        assertEquals("", a.han)
        assertEquals("Hạn: chưa nêu · Người giao: chưa nêu", NguonViec.dongHan(a))
        assertEquals("[Zalo · Chị Lan] “Anh nộp giúp em báo cáo ATTP nhé”", NguonViec.nguonHienThi(a))
    }

    @Test fun coHanThiDinhDangNgayVietNam() {
        val b = NguonViec.phatHien(today)[1]
        assertEquals("22/12/2026 08:00", NguonViec.hanHienThi(b))
        assertEquals("Sở Y tế", NguonViec.nguoiHienThi(b))
        // Thiếu câu trích vẫn nêu kênh và người gửi.
        assertEquals("[Gmail · so-yte]", NguonViec.nguonHienThi(b))
    }

    @Test fun hanTrongMaKhongCoCoVanLaChuaNeu() {
        val m = NguonViec.docMuc(JSONObject("""{"id":"x","viec":"Gọi lại khách","han":"","nguon":"tu-dong"}"""))!!
        assertEquals(NguonViec.CHUA_NEU, NguonViec.hanHienThi(m))
        assertEquals(NguonViec.CHUA_NEU, NguonViec.nguoiHienThi(m))
        assertEquals("", NguonViec.nguonHienThi(m))
        assertEquals("25/12/2026", NguonViec.hanHienThi(m.copy(han = "2026-12-25")))
    }

    @Test fun khopDongTheoDoiChiVoiViecRutTuDong() {
        val ds = NguonViec.docDs(JSONArray("""[
            {"id":"1","viec":"Nộp báo cáo ATTP","han":"","hanChuaNeu":true,"nguon":"tu-dong","trich":"[Zalo · Chị Lan] “…”"},
            {"id":"2","viec":"Mua thuốc","han":"2026-12-21","nguon":"sep"}]"""))
        assertEquals("1", NguonViec.khop("  nộp báo cáo attp ", ds)?.id)
        assertNull(NguonViec.khop("Mua thuốc", ds)) // việc Sếp tự thêm: không cần dòng nguồn
        assertNull(NguonViec.khop("", ds))
        assertFalse(ds[1].tuDong)
    }

    @Test fun boMucKhongCoTenViec() {
        assertTrue(NguonViec.docDs(JSONArray("""[{"id":"1","viec":""},{"id":"2"}]""")).isEmpty())
        assertTrue(NguonViec.phatHien(JSONObject("{}")).isEmpty())
        assertTrue(NguonViec.phatHien(null).isEmpty())
    }
}
