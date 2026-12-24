package com.drtamphuc.aiteam.os.lesson

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Làm sạch tiếng nói trước khi gửi đi chép lời: cắt tiếng ù thấp, hạ tiếng ồn nền giữa các câu,
 * nâng người nói nhỏ lên mức nghe rõ (tối đa khoảng 24 dB), chặn vỡ tiếng. Thuần số học nên kiểm thử được.
 */
object LamSach {
    const val TAN_SO = 16_000
    private const val KHUNG_MS = 20
    private const val MUC_TIEU = 3000.0     // RMS đích cho tiếng nói, khoảng -20 dBFS
    private const val TANG_TOI_DA = 15.8     // +24 dB
    private const val HA_ON = 0.3            // hạ khung chỉ có ồn nền

    /** Bộ lọc bậc hai (biquad), dùng cho lọc ù thấp ở đây và lọc chống nhiễu răng cưa khi đổi tần số lấy mẫu. */
    class Biquad private constructor(private val b0: Double, private val b1: Double, private val b2: Double, private val a1: Double, private val a2: Double) {
        private var x1 = 0.0; private var x2 = 0.0; private var y1 = 0.0; private var y2 = 0.0
        fun loc(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }
        companion object {
            private fun tao(fc: Double, fs: Double, cao: Boolean): Biquad {
                val w = 2 * PI * fc / fs; val al = sin(w) / (2 * 0.7071); val c = cos(w)
                val a0 = 1 + al
                return if (cao) Biquad((1 + c) / 2 / a0, -(1 + c) / a0, (1 + c) / 2 / a0, -2 * c / a0, (1 - al) / a0)
                else Biquad((1 - c) / 2 / a0, (1 - c) / a0, (1 - c) / 2 / a0, -2 * c / a0, (1 - al) / a0)
            }
            fun thongCao(fc: Double, fs: Double) = tao(fc, fs, true)
            fun thongThap(fc: Double, fs: Double) = tao(fc, fs, false)
        }
    }

    fun xuLy(vao: ShortArray, tanSo: Int = TAN_SO): ShortArray {
        if (vao.size < 4) return vao.copyOf()
        val hp = Biquad.thongCao(110.0, tanSo.toDouble())
        val x = DoubleArray(vao.size) { hp.loc(vao[it].toDouble()) }

        val khung = (tanSo * KHUNG_MS / 1000).coerceAtLeast(1)
        val soKhung = (x.size + khung - 1) / khung
        val rms = DoubleArray(soKhung) { k ->
            val tu = k * khung; val den = minOf(x.size, tu + khung)
            var s = 0.0; for (i in tu until den) s += x[i] * x[i]
            sqrt(s / (den - tu))
        }
        val xep = rms.sortedArray()
        val nen = xep[(soKhung * 0.15).toInt().coerceIn(0, soKhung - 1)].coerceAtLeast(1.0)
        val cua = nen * 2.2

        // Độ lợi theo khung: có tiếng thì kéo về mức đích, chỉ có ồn thì hạ; lên chậm, xuống nhanh cho khỏi giật.
        var g = 1.0
        val loi = DoubleArray(soKhung) { k ->
            val muc = if (rms[k] < cua) HA_ON else (MUC_TIEU / rms[k]).coerceIn(1.0, TANG_TOI_DA)
            g = if (muc < g) g + (muc - g) * 0.6 else g + (muc - g) * 0.08
            g
        }
        val ra = ShortArray(x.size)
        for (i in x.indices) {
            val k = i / khung
            // Nội suy tuyến tính giữa hai khung để không có bước nhảy.
            val t = (i % khung).toDouble() / khung
            val gi = loi[k] + ((loi.getOrElse(k + 1) { loi[k] }) - loi[k]) * t
            val y = x[i] * gi
            // Chặn mềm: dưới 22000 giữ nguyên, trên đó nén dần về 32767.
            val s = abs(y); val z = if (s <= 22000.0) y else Math.signum(y) * (22000.0 + 10767.0 * Math.tanh((s - 22000.0) / 10767.0))
            ra[i] = z.toInt().coerceIn(-32768, 32767).toShort()
        }
        return ra
    }
}
