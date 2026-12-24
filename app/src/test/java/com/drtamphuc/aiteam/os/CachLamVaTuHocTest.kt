package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.AiGate
import com.drtamphuc.aiteam.os.ai.GiuMoHinh
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.ai.OnDeviceRouter
import com.drtamphuc.aiteam.os.brain.CachLam
import com.drtamphuc.aiteam.os.lesson.ChepLoi
import com.drtamphuc.aiteam.os.ui.BuocTiep
import com.drtamphuc.aiteam.os.ui.buocTiep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class CachLamVaTuHocTest {
    private val ds by lazy { CachLam.doc(File("src/main/assets/cach-lam.json").readText()) }

    @Test fun khopDungLoaiViec() {
        assertTrue(ds.size >= 45)
        mapOf("soạn email mời họp" to "email-soan", "lập kế hoạch 2 ngày ôn thi" to "on-thi", "viết script python đổi tên tệp" to "viet-code",
            "so sánh hai bài thuốc Tứ quân và Tứ vật" to "y-khoa-hoc").forEach { (c, id) -> assertEquals(c, id, CachLam.khop(ds, c)?.id) }
        assertNull(CachLam.khop(ds, "chào em"))
    }

    @Test fun baiDaDuyetVaoLoiNhacVaBiGioiHan() {
        val bai = CachLam.docBai("""{"email-soan":["ký tên BS. Nhân","${"x".repeat(500)}"]}""")
        val k = CachLam.khoi(ds, bai, "soạn email mời họp")
        assertTrue(k, k.contains("ký tên BS. Nhân") && k.length < 1500)
        assertEquals("", CachLam.khoi(ds, bai, "chào em"))
        assertTrue(CachLam.docBai("hỏng").isEmpty())
    }

    @Test fun boDinhTuyenChiNhanNhanHopLeVaBietNghi() {
        assertEquals("codex", OnDeviceRouter.nhanHopLe("codex"))
        assertNull(OnDeviceRouter.nhanHopLe("xin chào"))
        assertNull(OnDeviceRouter.nhanHopLe(null))
        assertEquals(0L, OnDeviceRouter.nghiDen(2, 1000))
        assertEquals(1000 + 86_400_000L, OnDeviceRouter.nghiDen(3, 1000))
        assertTrue(GiuMoHinh.giuDinhTuyen(2_000_000_000, false))
        assertFalse(GiuMoHinh.giuDinhTuyen(2_000_000_000, true))
        assertFalse(GiuMoHinh.giuDinhTuyen(900_000_000, false))
        assertFalse("đã có mô hình lớn trong RAM", GiuMoHinh.giuDinhTuyen(2_000_000_000, false, true))
    }

    @Test fun tenVaDieuKienHaiMoHinh() {
        assertEquals("PAOS Brain lite", ModelPack.BRAIN.label)
        assertEquals("PAOS Brain Pro", ModelPack.PRO.label)
        assertTrue(AiGate.checkLite(7_600_000_000).ok)
        assertFalse(AiGate.checkLite(5_600_000_000).ok)
    }

    @Test fun chepLoiNhoDoanDaXong() {
        val nho = java.nio.file.Files.createTempDirectory("chep").toFile()
        val goi = mutableListOf<Int>()
        // Rớt mạng ở đoạn 2: thử 3 lần rồi báo, đoạn 0 và 1 đã giữ.
        val e = assertThrows(IllegalStateException::class.java) {
            ChepLoi.tungDoan(3, nho, {}, {}) { i -> goi += i; if (i == 2) error("mất kết nối"); "đoạn $i" }
        }
        assertTrue(e.message!!, e.message!!.contains("Đã giữ 2/3 đoạn"))
        assertEquals(listOf(0, 1, 2, 2, 2), goi)
        goi.clear()
        assertEquals(listOf("đoạn 0", "đoạn 1", "đoạn 2"), ChepLoi.tungDoan(3, nho, {}, {}) { i -> goi += i; "đoạn $i" })
        assertEquals(listOf(2), goi)
        // Khóa API hỏng: không thử lại vô ích.
        goi.clear()
        assertThrows(IllegalStateException::class.java) { ChepLoi.tungDoan(1, File(nho, "x"), {}, {}) { i -> goi += i; error("Khóa API bị từ chối (mã 401)") } }
        assertEquals(1, goi.size)
        nho.deleteRecursively()
    }

    @Test fun moiLucChiGoiYMotViec() {
        assertEquals(BuocTiep.AI, buocTiep(false, false, false))
        assertEquals(BuocTiep.LICH, buocTiep(false, false, true))
        assertEquals(BuocTiep.GOOGLE, buocTiep(true, false, true))
        assertEquals(BuocTiep.XONG, buocTiep(true, true, true))
    }
}
