package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.BamTriThuc
import com.drtamphuc.aiteam.os.brain.TraMang
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.PhanTichBuoiHoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BuoiHocTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    private fun meta() = LessonStore.Meta(
        "abc12345", "Buổi học: Tạng phủ", 1_000L, "abc12345.pdf", listOf(0 to 1, 300 to 2, 1500 to 5), "Âm dương cân bằng",
        ghi = listOf(
            LessonStore.GhiNhanh(120, 1, "dinh-nghia", "Tạng là nơi tàng trữ tinh khí"),
            LessonStore.GhiNhanh(1600, 5, "thi", ""),
            LessonStore.GhiNhanh(1700, 5, "cau-hoi", "Phân biệt tạng và phủ?"),
        ),
        audio = "hop-1.m4a", dur = 2400, ketThuc = false,
    )

    @Test fun luuNgayVaKhoiPhucBuoiDangHoc() {
        val m = meta()
        LessonStore.save(ctx, m); LessonStore.datDangHoc(ctx, m.token)
        val lai = LessonStore.dangHoc(ctx)!!
        assertEquals("abc12345.pdf", lai.pdfFile)
        assertEquals(3, lai.ghi.size)
        assertEquals(5, lai.ghi[1].p)
        assertEquals("Tạng là nơi tàng trữ tinh khí", lai.ghi[0].chu)
        // Đã kết thúc thì không còn là buổi đang học, nhưng vẫn nằm trong thư viện.
        LessonStore.save(ctx, lai.copy(ketThuc = true))
        assertNull(LessonStore.dangHoc(ctx))
        assertTrue(LessonStore.all(ctx).any { it.token == m.token && it.ketThuc })
        // Gửi xong vẫn giữ PDF trên máy.
        LessonStore.pdf(ctx, "abc12345.pdf").writeText("x")
        LessonStore.markDone(ctx, lai.copy(noteId = "n1"))
        assertTrue(LessonStore.pdf(ctx, "abc12345.pdf").exists())
        assertEquals("n1", LessonStore.get(ctx, m.token)!!.noteId)
        LessonStore.xoa(ctx, lai)
        assertNull(LessonStore.get(ctx, m.token))
    }

    @Test fun banCuChuaCoCoKetThucCoiNhuDaXong() {
        val j = org.json.JSONObject().put("token", "old").put("title", "Buổi học: x").put("t0", 5L).put("notes", "")
        assertTrue(LessonStore.fromJson(j).ketThuc)
    }

    @Test fun ghiChuGuiKemCoMoc() {
        val s = meta().ghiChuDayDu()
        assertTrue(s, s.contains("[2:00 · tr.1] 📖 Định nghĩa: Tạng là nơi tàng trữ tinh khí"))
        assertTrue(s.startsWith("Âm dương cân bằng"))
    }

    @Test fun phanTichTrenMay() {
        val md = PhanTichBuoiHoc.markdown(meta(), "Ghi chú trên PDF:\n- Trang 5: hỏi lại", listOf(30))
        assertTrue(md, md.contains("## Định nghĩa đã đánh dấu"))
        assertTrue(md, md.contains("## Cần hỏi lại giảng viên"))
        assertTrue(md, md.contains("Trang 2: 20:00")) // trang 2 từ giây 300 tới 1500
        assertTrue(md, md.contains("Ôn kỹ 1 phần giảng viên nói sẽ thi (trang 5)."))
        assertTrue(md, md.contains("Đánh dấu từ thông báo: 0:30"))
        assertEquals(mapOf(1 to 300, 2 to 1200, 5 to 900), PhanTichBuoiHoc.thoiGianTrang(meta().pages, 2400))
    }

    @Test fun dongYTraMang() {
        listOf("có", "cho phép tìm trên mạng", "Ừ tra đi", "được, tìm giúp em", "Cho phép", "ok tìm đi", "tìm").forEach { assertTrue(it, BamTriThuc.dongYTraMang(it)) }
        listOf("không", "không cần tìm", "thôi", "mở kết nối tài khoản AI", "tạng phủ là gì trong y học cổ truyền hãy giải thích chi tiết cho em").forEach { assertFalse(it, BamTriThuc.dongYTraMang(it)) }
    }

    @Test fun tuKhoaTraMang() {
        assertEquals("Tạng phủ", TraMang.tuKhoa("Tạng phủ là gì?"))
        assertEquals("Hải Thượng Lãn Ông", TraMang.tuKhoa("Cho em biết Hải Thượng Lãn Ông là ai"))
    }
}
