package com.drtamphuc.aiteam.os.hoc

import com.drtamphuc.aiteam.os.lesson.LessonStore.Meta
import org.junit.Assert.*
import org.junit.Test

class BaiDaHocTest {
    private fun m(t: String, n: Long, tom: String? = "ý chính") = Meta(t, "Cuộc họp: $t", n, null, emptyList(), "", tomTat = tom)
    private val ds = listOf(m("Nội cơ sở II", 1), m("Lịch trực tuyến: Nội cơ sở II (26221MD324502)", 5), m("Nội cơ sở I", 3), m("Châm cứu", 4), m("Nội cơ sở II", 9, null))
    private fun hoi(q: String) = BaiDaHoc.khop(q, ds).map { it.t0 }
    @Test fun dungMonDungHocPhan() {
        assertEquals(listOf(5L, 1L), hoi("on nhanh Noi co so 2 truoc gio hoc 5 y chinh"))
        assertEquals(listOf(5L, 1L), hoi("Tóm tắt ý chính môn Nội cơ sở II"))
        assertEquals(listOf(4L), hoi("đố tôi 5 câu trắc nghiệm châm cứu"))
    }
    @Test fun khongKeoNham() {
        assertTrue(hoi("mở nhạc").isEmpty()); assertTrue(hoi("ôn dược lý").isEmpty()); assertTrue(hoi("hôm nay nội dung họp là gì").isEmpty())
    }
}
