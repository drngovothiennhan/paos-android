package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.ModelDownloads
import com.drtamphuc.aiteam.os.ai.ModelPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tốc độ tải hiện lên thông báo để biết máy chủ chậm hay bị kẹt. */
class TocDoTaiTest {
    @Test fun lanDauChuaCoSo() {
        assertEquals(0L, ModelDownloads.TocDo().cap(ModelPack.PRO, 1_000_000, now = 10_000))
    }

    @Test fun tinhByteMoiGiay() {
        val t = ModelDownloads.TocDo()
        t.cap(ModelPack.PRO, 0, now = 0)
        assertEquals(2_000_000L, t.cap(ModelPack.PRO, 4_000_000, now = 2_000)) // 4 MB trong 2 giây
    }

    @Test fun treQuaLauThiDoLai() {
        val t = ModelDownloads.TocDo()
        t.cap(ModelPack.PRO, 0, now = 0)
        assertEquals(0L, t.cap(ModelPack.PRO, 9_000_000, now = 60_000)) // nghỉ quá 30 giây: không báo tốc độ sai
    }

    @Test fun tungGoiDoRieng() {
        val t = ModelDownloads.TocDo()
        t.cap(ModelPack.PRO, 0, now = 0); t.cap(ModelPack.PAOS, 0, now = 0)
        t.cap(ModelPack.PRO, 1_000_000, now = 1_000)
        val paos = t.cap(ModelPack.PAOS, 5_000_000, now = 1_000)
        assertTrue(paos >= 5_000_000L)
    }

    /** Mô hình mới cài tay (số cao hơn) không bị danh mục cũ trên máy chủ tải đè. */
    @Test fun khongTaiDeBanCu() {
        assertTrue(ModelPack.nenThay(1, 2)); assertTrue(ModelPack.nenThay(2, 2))
        assertTrue(ModelPack.nenThay(0, 1)); assertTrue(ModelPack.nenThay(3, 0))
        org.junit.Assert.assertFalse(ModelPack.nenThay(4, 1))
    }
}
