package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.work.testing.WorkManagerTestInitHelper
import com.drtamphuc.aiteam.os.data.Rejected
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.record.GuiDoan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GuiDoanTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val phien = "ab12cd34-1766130000000"

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        GuiDoan.quen(ctx, phien)
    }

    private fun doan(ten: String, kb: Int = 4) = File(ctx.filesDir, ten).apply { writeBytes(ByteArray(kb * 1024) { 7 }) }

    @Test fun doanDongTronDuocGiuBanChoGuiKeCaKhiTepGocBiXoa() {
        GuiDoan.batDau(ctx, phien, "Cuộc họp: Nội cơ sở II")
        val g1 = doan("hop-1.phan1.m4a"); val g2 = doan("hop-1.phan2.m4a")
        GuiDoan.moDoan(ctx, phien, 1, 0, g1.name)
        GuiDoan.dongDoan(ctx, phien, 1, g1)
        GuiDoan.moDoan(ctx, phien, 2, 180, g2.name)
        GuiDoan.dongDoan(ctx, phien, 2, g2)
        GuiDoan.moDoan(ctx, phien, 3, 361, "hop-1.phan3.m4a") // đoạn cuối chưa đóng (app bị tắt)
        assertEquals(3, GuiDoan.tong(ctx, phien))
        // Ghép tệp trên máy xoá đoạn gốc: bản chờ gửi vẫn còn.
        g1.delete(); g2.delete()
        assertTrue(GuiDoan.tepGui(ctx, phien, 1).isFile && GuiDoan.tepGui(ctx, phien, 2).isFile)
        val daGui = ArrayList<String>()
        GuiDoan.guiConLai(ctx, phien) { f, p, stt, bd, ten -> assertEquals(phien, p); assertEquals("Cuộc họp: Nội cơ sở II", ten); daGui += "$stt@$bd:${f.length()}" }
        assertEquals(listOf("1@0:4096", "2@180:4096"), daGui) // đoạn 3 chưa đóng thì không gửi
        assertFalse(GuiDoan.tepGui(ctx, phien, 1).exists())
        assertEquals(2 to 2, GuiDoan.tienDo(ctx, phien))
        // Gửi lại không gửi trùng.
        GuiDoan.guiConLai(ctx, phien) { _, _, _, _, _ -> fail("không được gửi lại đoạn đã gửi") }
    }

    @Test fun loiMangThiNemRaDeThuLaiConMayChuTuChoiThiBo() {
        GuiDoan.batDau(ctx, phien, "Họp")
        val g1 = doan("x.phan1.m4a"); val g2 = doan("x.phan2.m4a")
        GuiDoan.moDoan(ctx, phien, 1, 0, g1.name); GuiDoan.dongDoan(ctx, phien, 1, g1)
        GuiDoan.moDoan(ctx, phien, 2, 180, g2.name); GuiDoan.dongDoan(ctx, phien, 2, g2)
        try { GuiDoan.guiConLai(ctx, phien) { _, _, _, _, _ -> throw IOException("mất mạng") }; fail("phải báo lỗi mạng") } catch (_: IOException) {}
        assertTrue("lỗi mạng giữ bản chờ gửi", GuiDoan.tepGui(ctx, phien, 1).isFile)
        GuiDoan.guiConLai(ctx, phien) { _, _, stt, _, _ -> if (stt == 1) throw Rejected("Máy chủ trả mã 404") }
        assertFalse("máy chủ từ chối thì bỏ bản chờ", GuiDoan.tepGui(ctx, phien, 1).exists())
        assertEquals(1 to 2, GuiDoan.tienDo(ctx, phien))
        GuiDoan.quen(ctx, phien)
        assertEquals(0, GuiDoan.tong(ctx, phien))
        assertFalse(File(ctx.filesDir, "gui-doan/$phien").exists())
    }

    @Test fun doanQuaNhoHoacChuaMoThiKhongXepGui() {
        GuiDoan.batDau(ctx, phien, "Họp")
        val nho = File(ctx.filesDir, "nho.m4a").apply { writeBytes(ByteArray(200)) }
        GuiDoan.moDoan(ctx, phien, 1, 0, nho.name)
        GuiDoan.dongDoan(ctx, phien, 1, nho)
        GuiDoan.dongDoan(ctx, phien, 2, doan("chua-mo.m4a"))
        assertEquals(0 to 0, GuiDoan.tienDo(ctx, phien))
        assertEquals(1, GuiDoan.tong(ctx, phien))
    }

    @Test fun metaLuuPhienVaTongDoan() {
        val m = LessonStore.Meta("ab12cd34", "Cuộc họp: A", 1L, null, emptyList(), "", ketThuc = true, phien = phien, tongDoan = 7)
        val lai = LessonStore.fromJson(LessonStore.toJson(m))
        assertEquals(phien, lai.phien); assertEquals(7, lai.tongDoan)
        val cu = LessonStore.fromJson(LessonStore.toJson(m.copy(phien = null, tongDoan = 0)))
        assertEquals(null, cu.phien); assertEquals(0, cu.tongDoan)
    }
}
