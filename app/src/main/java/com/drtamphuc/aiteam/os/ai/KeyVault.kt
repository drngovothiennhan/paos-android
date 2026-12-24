package com.drtamphuc.aiteam.os.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Kho khóa API của người dùng: mã hóa AES-GCM bằng khóa trong Android Keystore; không gửi đi đâu, không ghi nhật ký. */
object KeyVault {
    private const val ALIAS = "paos_khoa_api"
    private const val PREFS = "paos_khoa"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return g.generateKey()
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun luu(c: Context, nha: Providers.Nha, khoa: String, model: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val enc = cipher.doFinal(khoa.trim().toByteArray(Charsets.UTF_8))
        prefs(c).edit()
            .putString("k_${nha.id}", Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP))
            .putString("m_${nha.id}", model.trim().ifBlank { nha.modelMacDinh })
            .apply()
    }

    fun khoa(c: Context, nha: Providers.Nha): String? = runCatching {
        val raw = prefs(c).getString("k_${nha.id}", null) ?: return null
        val (iv, data) = raw.split(":")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))) }
        String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
    }.getOrNull()

    /** Tên mô hình hãng đã tắt (hoặc đã hẹn tắt): máy còn lưu thì tự đổi sang mặc định, để khóa đúng không bị báo lỗi. */
    private val DA_NGUNG = setOf("gemini-2.0-flash", "gpt-4o-mini", "deepseek-chat", "deepseek-reasoner")

    fun model(c: Context, nha: Providers.Nha): String = prefs(c).getString("m_${nha.id}", null)?.takeUnless { it in DA_NGUNG } ?: nha.modelMacDinh
    fun co(c: Context, nha: Providers.Nha) = prefs(c).contains("k_${nha.id}")
    /** Chữ vừa chép có đúng dạng khóa Gemini không (để dán một chạm). */
    fun khoaGemini(chu: String): String? = chu.trim().takeIf { Regex("^(AIza[0-9A-Za-z_-]{30,}|AQ\\.[0-9A-Za-z_-]{30,})$").matches(it) }
    /** Chữ vừa chép có đúng dạng khóa DeepSeek (sk-...) không (để dán một chạm). */
    fun khoaDeepSeek(chu: String): String? = chu.trim().takeIf { Regex("^sk-[0-9A-Za-z_-]{20,}$").matches(it) }

    fun xoa(c: Context, nha: Providers.Nha) { prefs(c).edit().remove("k_${nha.id}").remove("m_${nha.id}").apply() }

    /** Nhà đầu tiên đã có khóa, theo thứ tự ưu tiên của người dùng (mặc định: Claude, OpenAI, Gemini, DeepSeek). */
    fun nhaDangCo(c: Context): Providers.Nha? {
        if (!PhapLy.daDongY(c)) return null
        return Providers.Nha.entries.firstOrNull { co(c, it) }
    }
}
