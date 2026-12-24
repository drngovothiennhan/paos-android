package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen
import com.drtamphuc.aiteam.os.brain.TachViec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 22/12: giao nhiều việc trong một câu phải tách đúng; câu một việc tuyệt đối không bị xé. */
class TachViecTest {
    @Test fun cauNhieuViec() {
        assertEquals(listOf("Nhắc tôi 20h uống thuốc", "Soạn kế hoạch ôn thi Nội"), TachViec.tach("nhắc tôi 20h uống thuốc và soạn kế hoạch ôn thi Nội"))
        assertEquals(3, TachViec.tach("Thêm việc nộp bài mai, ghi chú mua giấy in, tìm bài thuốc trị mất ngủ").size)
        assertEquals(listOf("Soạn đề cương Nội khoa", "Dịch tóm tắt sang tiếng Anh"), TachViec.tach("1. Soạn đề cương Nội khoa\n2. Dịch tóm tắt sang tiếng Anh"))
        assertEquals(2, TachViec.tach("nhac toi 20h uong thuoc va soan ke hoach on thi noi").size)
        // Mở ứng dụng khác thì để sau cùng, kẻo PAOS lùi ra nền khi việc sau chưa kịp giao.
        assertEquals("Mở Zalo nhé em", TachViec.tach("mở Zalo nhé em và nhắc tôi 20h uống thuốc").last())
    }
    @Test fun cauMotViecGiuNguyen() {
        listOf("ghi chú mua sữa và trứng", "so sánh Tứ quân tử thang và Tứ vật thang", "tóm tắt bài này rồi dịch sang tiếng Anh",
            "soạn báo cáo và dịch bản đó sang tiếng Anh", "soạn kế hoạch ôn thi và viết thư xin nghỉ học", "đau đầu, chóng mặt và buồn nôn là gì",
            "Giải thích huyệt Hợp cốc, Túc tam lý và Nội quan", "1. Trình bày tạng Tỳ\n2. Nêu công năng tạng Phế", "nhắc tôi 20h ôn bài và làm bài").forEach { assertEquals(it, listOf(it), TachViec.tach(it)) }
    }
    @Test fun viecDocLap() {
        assertTrue(TachViec.docLap("soạn kế hoạch ôn thi Nội tối nay"))
        listOf("viết ngắn lại", "dịch bản đó sang tiếng Anh", "giải thích vì sao", "thêm phần tài liệu nữa").forEach { assertFalse(it, TachViec.docLap(it)) }
    }
    @Test fun nhacCoGioLamNgayTrenMay() {
        val n = LocalDate.now()
        val g = LuatNgoaiTuyen.phanTich("nhắc tôi tối nay 20h uống thuốc", n)!!
        assertEquals("them_viec", g.ten); assertEquals("$n 20:00", g.thamSo["han"]); assertEquals("uống thuốc", g.thamSo["tieu_de"])
        listOf("nhắc tôi 7h sáng mỗi ngày uống thuốc", "nhắc tôi sau 30 phút", "nhắc tôi về bệnh tiểu đường").forEach { assertEquals(it, null, LuatNgoaiTuyen.phanTich(it, n)) }
    }
}

class GhepViecSongSongTest {
    @Test fun viecSongSongXongVanConTrenMan() {
        val VL = com.drtamphuc.aiteam.os.brain.ViecLoi
        // "b" chạy ở luồng khác, đã xong nên lượt hỏi này máy chủ không trả về: vẫn phải nằm sau "a".
        assertEquals(listOf("a", "b", "c"), VL.ghepLuot(listOf("a", "b", "c"), listOf("a", "c"), giu = { true }) { it })
        assertEquals(listOf("a", "c"), VL.ghepLuot(listOf("a", "b", "c"), listOf("a", "c")) { it })
    }
}
