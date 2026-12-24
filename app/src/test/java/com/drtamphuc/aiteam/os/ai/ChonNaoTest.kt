package com.drtamphuc.aiteam.os.ai

import com.drtamphuc.aiteam.os.ai.ChonNao.Nao
import org.junit.Assert.*
import org.junit.Test

class ChonNaoTest {
    private fun hai(q: String) = ChonNao.chon(q, coBrain = true, coPro = true)

    @Test fun lenhNganVeBrain() = listOf(
        "thêm việc nộp bệnh án thứ Năm", "mở ghi chú", "nhắc tôi 7 giờ tối học bài", "ghi chú mua sách dược liệu", "hôm nay tôi có lịch gì",
    ).forEach { assertEquals(it, Nao.BRAIN, hai(it)) }

    @Test fun triThucVaVanBanVePro() = listOf(
        "so sánh Tứ quân tử thang và Tứ vật thang", "tỳ hư là gì", "soạn email xin nghỉ học sáng thứ Sáu",
        "tóm tắt: buổi học hôm nay nói về tạng tỳ và cách vận hóa", "giải thích vì sao gừng làm ấm người",
    ).forEach { assertEquals(it, Nao.PRO, hai(it)) }

    @Test fun keDonKhongDayPro() = listOf("kê đơn thuốc hạ sốt cho tôi", "tôi bị bệnh gì", "liều dùng paracetamol").forEach {
        assertEquals(it, Nao.BRAIN, hai(it)); assertFalse(ChonNao.lamThay(it, "@@GIAO", Nao.BRAIN, coPro = true, giaoDuoc = false))
    }

    @Test fun chiMotMoHinhVaChonTay() {
        assertEquals(Nao.BRAIN, ChonNao.chon("tỳ hư là gì", true, false))
        assertEquals(Nao.PRO, ChonNao.chon("mở ghi chú", false, true))
        assertNull(ChonNao.chon("mở ghi chú", false, false))
        assertEquals(Nao.PRO, ChonNao.chon("mở ghi chú", true, true, Nao.PRO))
        assertEquals(Nao.BRAIN, ChonNao.chon("tỳ hư là gì", true, false, Nao.PRO))
    }

    @Test fun giaoKhongDiDuocThiProLamThay() {
        val q = "gợi ý món ăn cho người hay lạnh bụng"
        assertTrue(ChonNao.lamThay(q, "@@GIAO", Nao.BRAIN, coPro = true, giaoDuoc = false))
        assertFalse(ChonNao.lamThay(q, "@@GIAO", Nao.BRAIN, coPro = true, giaoDuoc = true))
        assertFalse(ChonNao.lamThay(q, "@@GIAO", Nao.BRAIN, coPro = false, giaoDuoc = false))
    }
}
