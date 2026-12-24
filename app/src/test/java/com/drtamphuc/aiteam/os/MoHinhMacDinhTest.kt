package com.drtamphuc.aiteam.os

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.ai.Providers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Hãng tắt mô hình cũ thì khóa đúng vẫn báo lỗi: mặc định và tên đã lưu trong máy không được là mô hình đã ngừng. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MoHinhMacDinhTest {
    private val c = ApplicationProvider.getApplicationContext<Context>()
    // Gemini 2.0 Flash ngừng 1/6/2026; gpt-4o-mini ngừng 14/1/2027; DeepSeek nay dùng tên deepseek-flash (DeepSeek V4.1 Flash).
    private val daNgung = setOf("gemini-2.0-flash", "gpt-4o-mini", "deepseek-chat", "deepseek-reasoner")

    @Test fun macDinhKhongLaMoHinhDaNgung() {
        Providers.Nha.entries.forEach { assertFalse(it.modelMacDinh, it.modelMacDinh in daNgung) }
        assertEquals("deepseek-flash", Providers.Nha.DEEPSEEK.modelMacDinh)
    }

    @Test fun mayDaLuuTenCuThiTuDoiSangMacDinh() {
        val p = c.getSharedPreferences("paos_khoa", Context.MODE_PRIVATE)
        p.edit().putString("m_gemini", "gemini-2.0-flash").putString("m_openai", "gpt-4o-mini")
            .putString("m_deepseek", "deepseek-chat").putString("m_claude", "claude-opus-5-5").commit()
        listOf(Providers.Nha.GEMINI, Providers.Nha.OPENAI, Providers.Nha.DEEPSEEK)
            .forEach { assertFalse(KeyVault.model(c, it), KeyVault.model(c, it) in daNgung); assertEquals(it.modelMacDinh, KeyVault.model(c, it)) }
        p.edit().putString("m_deepseek", "deepseek-reasoner").commit()
        assertEquals("deepseek-flash", KeyVault.model(c, Providers.Nha.DEEPSEEK))
        val testKey = "sk-" + "x".repeat(20)
        assertEquals(testKey, KeyVault.khoaDeepSeek("  $testKey  "))
        assertEquals(null, KeyVault.khoaDeepSeek("khong-phai-khoa"))
        // Tên người dùng tự chọn và còn dùng được thì giữ nguyên.
        assertEquals("claude-opus-5-5", KeyVault.model(c, Providers.Nha.CLAUDE))
    }
}
