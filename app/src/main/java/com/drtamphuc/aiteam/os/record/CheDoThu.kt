package com.drtamphuc.aiteam.os.record

import android.content.Context
import android.media.MediaRecorder

/** Kiểu thu âm: Tự động AI (lọc ồn + AGC xa/gần), Giọng nói, Micro thường, hoặc Người nói xa. */
enum class CheDoThu(val nhan: String, val goiY: String, val nguon: Int, val uuTienXa: Boolean = false) {
    TU_DONG("Tự động AI (Xa/Gần)", "Tự lọc tiếng ồn nền, cân bằng giọng xa/gần & micro ngoài", MediaRecorder.AudioSource.VOICE_RECOGNITION, true),
    GIONG("Giọng nói", "Lọc ồn cho tiếng nói, hợp phòng học", MediaRecorder.AudioSource.VOICE_RECOGNITION, false),
    THUONG("Micro thường", "Thu nguyên âm thanh quanh máy", MediaRecorder.AudioSource.MIC, false),
    XA("Người nói xa", "Khuếch đại giọng xa + lọc ồn mạnh, hợp giảng đường rộng", MediaRecorder.AudioSource.CAMCORDER, true);

    /** Một cách thu: nguồn mic, tần số lấy mẫu, tốc độ bit. */
    data class Cach(val nguon: Int, val tanSo: Int, val bitRate: Int)

    companion object {
        /**
         * Các cách thử lần lượt khi mở micro: ưu tiên 48 kHz / 160 kbps chất lượng cao,
         * fallback xuống 44.1 kHz / 128 kbps và 16 kHz / 64 kbps nếu thiết bị giới hạn.
         */
        fun cacLanThu(nguonChon: Int): List<Cach> = listOf(
            Cach(nguonChon, 48_000, 160_000),
            Cach(nguonChon, 44_100, 128_000),
            Cach(MediaRecorder.AudioSource.MIC, 44_100, 128_000),
            Cach(MediaRecorder.AudioSource.MIC, 16_000, 64_000),
        ).distinct()

        private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_thu", Context.MODE_PRIVATE)
        fun dang(c: Context): CheDoThu = entries.firstOrNull { it.name == prefs(c).getString("che_do", null) } ?: TU_DONG
        fun dat(c: Context, m: CheDoThu) = prefs(c).edit().putString("che_do", m.name).apply()
        fun nguon(c: Context): Int = dang(c).nguon
    }
}
