package com.drtamphuc.aiteam.os.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Mã hoá chữ riêng tư trước khi ghi xuống máy: AES-256-GCM, khoá nằm trong Android Keystore, không sao lưu ra ngoài được. */
internal object ChuKin {
    private const val DAU = "kin1:"
    private const val ALIAS = "paos_tri_nho"
    /** Test thay khoá giả vì máy ảo kiểm thử không có Keystore. */
    internal var layKhoa: () -> SecretKey = ::khoaMay

    @Synchronized private fun khoaMay(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }

    /** Null khi máy không mã hoá được: nơi gọi không được ghi chữ trần thay thế. */
    fun dong(chu: String): String? = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, layKhoa()) }
        val kin = c.doFinal(chu.toByteArray(Charsets.UTF_8))
        DAU + Base64.getEncoder().encodeToString(c.iv) + ":" + Base64.getEncoder().encodeToString(kin)
    }.getOrNull()

    /** Chữ cũ chưa mã hoá thì giữ nguyên; bản mã không mở được (đổi máy, bị sửa) thì null. */
    fun mo(chu: String): String? {
        if (!chu.startsWith(DAU)) return chu
        return runCatching {
            val (iv, kin) = chu.removePrefix(DAU).split(":")
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, layKhoa(), GCMParameterSpec(128, Base64.getDecoder().decode(iv))) }
            String(c.doFinal(Base64.getDecoder().decode(kin)), Charsets.UTF_8)
        }.getOrNull()
    }

    fun dong(m: Memory): Memory? { return m.copy(text = dong(m.text) ?: return null, source = dong(m.source) ?: return null) }
    fun mo(m: Memory): Memory? { return m.copy(text = mo(m.text) ?: return null, source = mo(m.source) ?: return null) }
}
