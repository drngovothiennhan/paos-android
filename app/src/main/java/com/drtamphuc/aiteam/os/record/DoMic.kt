package com.drtamphuc.aiteam.os.record

/**
 * Nghe chừng mức tiếng khi đang ghi: báo "tiếng nhỏ" khi cả 15 giây không có tiếng nào đủ to,
 * báo "phòng ồn" khi tiếng nền cao liên tục 20 giây (kể cả lúc người nói nghỉ). Gọi mỗi khi đọc biên độ (0..32767).
 */
class DoMic {
    enum class Canh { NHO, ON }

    private class Mau(val t: Long, val amp: Int)
    private val mau = ArrayDeque<Mau>()
    private var batDau = -1L

    fun them(amp: Int, nowMs: Long): Canh? {
        if (batDau < 0) batDau = nowMs
        mau += Mau(nowMs, amp)
        while (mau.isNotEmpty() && nowMs - mau.first().t > CUA_ON_MS) mau.removeFirst()
        if (nowMs - batDau < CUA_NHO_MS) return null
        val nho = mau.filter { nowMs - it.t <= CUA_NHO_MS }.map { it.amp }.sorted()
        if (nho.isNotEmpty() && nho[(nho.size * 0.95).toInt().coerceAtMost(nho.size - 1)] < NGUONG_NHO) return Canh.NHO
        if (nowMs - batDau >= CUA_ON_MS) {
            val tat = mau.map { it.amp }.sorted()
            if (tat[(tat.size * 0.10).toInt()] > NGUONG_ON) return Canh.ON
        }
        return null
    }

    private companion object {
        const val CUA_NHO_MS = 15_000L
        const val CUA_ON_MS = 20_000L
        const val NGUONG_NHO = 2_500
        const val NGUONG_ON = 3_000
    }
}
