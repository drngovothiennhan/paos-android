package com.drtamphuc.aiteam.os

import android.app.NotificationManager
import android.content.Context
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.ai.ModelUpdates
import com.drtamphuc.aiteam.os.ota.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 15/12: thông báo cập nhật không được mang ghi chú của bản cũ, không treo mãi; hai gói AI không báo cùng một câu. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ThongBaoCapNhatTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private val ota get() = ctx.getSharedPreferences("ota", Context.MODE_PRIVATE)
    private fun quyen() = shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    private fun noiDung() = nm.allNotifications.single().extras.getCharSequence("android.text").toString()

    @Test fun ghiChuCuKhongGanVaoBanMoi() {
        quyen()
        ota.edit().putString("tu_cai_ghi", "2.23.4: mặt trăng nằm ô riêng").putLong("tu_cai", 95).commit()
        Updater.baoDaCapNhat(ctx)
        assertEquals("Bản mới đã sẵn sàng.", noiDung())
    }

    @Test fun ghiChuDungBanThiHien() {
        quyen()
        Updater.nhoGhiChu(ctx, Updater.installedCode(ctx), "2.99.0: có thẻ ôn")
        Updater.baoDaCapNhat(ctx)
        assertEquals("2.99.0: có thẻ ôn", noiDung())
    }

    @Test fun moAppThiGoThongBaoCapNhatDaXong() {
        quyen()
        Updater.baoDaCapNhat(ctx)
        Updater.donThongBao(ctx)
        assertEquals(0, nm.allNotifications.size)
    }

    @Test fun conBanMoiHonDangChoThiGiuThongBao() {
        quyen()
        Updater.baoDaCapNhat(ctx)
        ota.edit().putLong("notified2", (Updater.installedCode(ctx) + 1) * 10).commit()
        Updater.donThongBao(ctx)
        assertEquals(1, nm.allNotifications.size)
    }

    @Test fun haiGoiBoNaoBaoHaiCauKhacNhau() {
        assertNotEquals(ModelUpdates.loiDaCai(ModelPack.PAOS), ModelUpdates.loiDaCai(ModelPack.BRAIN))
    }

    @Test fun hienThiDungPhienBanTuInfoJsonVaOk() {
        val dir = ModelPack.dir(ctx, ModelPack.BRAIN).apply { mkdirs() }
        ModelPack.model(ctx, ModelPack.BRAIN).writeText("abc")
        java.io.File(dir, ".ok").writeText("deadbeef\n3")
        java.io.File(dir, "info.json").writeText("""{"id":"qwen3-1-7b-paos-tro-ly","phienNao":2}""")
        assertEquals(2, ModelPack.installedVer(ctx, ModelPack.BRAIN))
        assertEquals("PAOS Brain lite v2", ModelPack.tenBan(ctx, ModelPack.BRAIN))
        java.io.File(dir, ".ok").writeText("deadbeef\n3\n4")
        assertEquals(4, ModelPack.installedVer(ctx, ModelPack.BRAIN))
        assertEquals("PAOS Brain lite v4", ModelPack.tenBan(ctx, ModelPack.BRAIN))
    }
}
