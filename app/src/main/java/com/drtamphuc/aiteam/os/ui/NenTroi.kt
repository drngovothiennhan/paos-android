package com.drtamphuc.aiteam.os.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Kiểu nền kính người dùng chọn cho Trang chủ và widget. */
enum class KieuNen(val id: String, val label: String, val note: String) {
    TU_DONG("tu-dong", "Trời thật", "Đổi theo thời tiết và giờ trong ngày"),
    BINH_MINH("binh-minh", "Bình minh", "Hồng cam, mây sớm"),
    HOANG_HON("hoang-hon", "Hoàng hôn", "Tím cam, mặt trời lặn"),
    DEM_SAO("dem-sao", "Đêm sao", "Trời đêm, sao nhấp nháy"),
    CUC_QUANG("cuc-quang", "Cực quang", "Dải sáng xanh uốn lượn"),
    RUNG_NGOC("rung-ngoc", "Rừng ngọc", "Xanh ngọc, lá thuốc rơi"),
    BIEN("bien", "Biển xanh", "Sóng nước êm"),
    MUA("mua", "Mưa rơi", "Trời xám, mưa liên tục"),
    DON_GIAN("don-gian", "Đơn giản", "Màu phẳng, không chuyển động");

    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } ?: TU_DONG }
}

enum class Troi { NANG, MAY, MUA, DONG, SUONG, TUYET }

/** Một cảnh cụ thể để vẽ: màu trời và những thứ có trên trời. */
data class Canh(
    val mau: IntArray, val dem: Boolean = false, val matTroi: Boolean = false, val trang: Boolean = false, val sao: Int = 0,
    val may: Int = 0, val mua: Int = 0, val set: Boolean = false, val suong: Boolean = false, val tuyet: Boolean = false,
    val bui: Int = 0, val cucQuang: Boolean = false, val la: Boolean = false, val song: Boolean = false, val phang: Boolean = false,
    /** Hai màu khối "chất lỏng" trôi phía sau lớp kính. */
    val khoi: IntArray = intArrayOf(0x55FFFFFF, 0x33FFFFFF),
) {
    /** Màu đậm nhất của cảnh: dùng làm nền chữ và chấm trên thước giờ. */
    val dam: Int get() = mau.first()
    /** Cảnh có hạt chuyển động nhanh (mưa, tuyết) thì widget lật khung nhanh hơn. */
    val nhanh: Boolean get() = mua > 0 || tuyet

    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

object NenTroi {
    /** Đọc câu thời tiết của máy chủ, ví dụ "30°C, mưa phùn". Không có dữ liệu thì coi là trời quang. */
    fun troiTu(thoiTiet: String?): Troi {
        val s = thoiTiet.orEmpty().lowercase()
        return when {
            "dông" in s || "giông" in s || "sấm" in s -> Troi.DONG
            "tuyết" in s -> Troi.TUYET
            "mưa" in s -> Troi.MUA
            "sương" in s || "mù" in s -> Troi.SUONG
            "mây" in s || "âm u" in s -> Troi.MAY
            else -> Troi.NANG
        }
    }

    private fun m(vararg v: Long) = IntArray(v.size) { v[it].toInt() }

    fun canh(kieu: KieuNen, troi: Troi, gio: Int, mauChinh: Int = 0xFF0B6B58.toInt()): Canh {
        val dem = gio >= 19 || gio < 5
        val som = gio in 5..7
        val chieu = gio in 17..18
        return when (kieu) {
            KieuNen.TU_DONG -> when (troi) {
                Troi.MUA -> Canh(if (dem) m(0xFF0B1424, 0xFF1C2E4A, 0xFF2F4867) else m(0xFF22344F, 0xFF3D5878, 0xFF5E7B99), dem, may = 4, mua = 70)
                Troi.DONG -> Canh(m(0xFF0D0F1F, 0xFF23264A, 0xFF433F6B), true, may = 5, mua = 90, set = true)
                Troi.SUONG -> Canh(if (dem) m(0xFF1B232E, 0xFF38434F, 0xFF535F6B) else m(0xFF4A5A68, 0xFF6E7F8D, 0xFF8C9AA5), dem, suong = true)
                Troi.TUYET -> Canh(m(0xFF2B4264, 0xFF4F6C92, 0xFF7C97B8), dem, may = 3, tuyet = true)
                Troi.MAY -> Canh(
                    if (dem) m(0xFF0C1630, 0xFF22324F, 0xFF3A4C6B) else m(0xFF2C5580, 0xFF4D7BA6, 0xFF7C9FBF),
                    dem, matTroi = !dem, trang = dem, sao = if (dem) 14 else 0, may = 5, bui = if (dem) 0 else 8,
                )
                Troi.NANG -> when {
                    dem -> canh(KieuNen.DEM_SAO, troi, gio)
                    som -> canh(KieuNen.BINH_MINH, troi, gio)
                    chieu -> canh(KieuNen.HOANG_HON, troi, gio)
                    else -> Canh(m(0xFF0A4A9E, 0xFF1D6FC4, 0xFF3F9BD9), matTroi = true, may = 2, bui = 16, khoi = m(0x66FFE08A, 0x553FE0D0))
                }
            }
            KieuNen.BINH_MINH -> Canh(m(0xFF3B3A8C, 0xFFB45A8A, 0xFFF0925F), matTroi = true, may = 2, bui = 16, khoi = m(0x66FFC27A, 0x55FF7AA8))
            KieuNen.HOANG_HON -> Canh(m(0xFF2A1B5C, 0xFF8E3B7A, 0xFFE0703F), matTroi = true, may = 3, bui = 14, khoi = m(0x66FF9A52, 0x557A4BE0))
            KieuNen.DEM_SAO -> Canh(m(0xFF070B23, 0xFF151E4A, 0xFF2B2F6E), true, trang = true, sao = 46, khoi = m(0x446C7BFF, 0x33B06CFF))
            KieuNen.CUC_QUANG -> Canh(m(0xFF031421, 0xFF0A2E42, 0xFF12485A), true, sao = 30, cucQuang = true, khoi = m(0x443DF0B0, 0x335A8CFF))
            KieuNen.RUNG_NGOC -> Canh(m(0xFF06362D, 0xFF0B6B58, 0xFF2F9A7C), la = true, khoi = m(0x66B8F5C8, 0x44E8D27A))
            KieuNen.BIEN -> Canh(m(0xFF063B5C, 0xFF0A6E8F, 0xFF23A3B4), matTroi = !dem, trang = dem, song = true, bui = 10, khoi = m(0x557CF2FF, 0x443D7BFF))
            KieuNen.MUA -> canh(KieuNen.TU_DONG, Troi.MUA, gio)
            KieuNen.DON_GIAN -> Canh(intArrayOf(toi(mauChinh, 0.30f), toi(mauChinh, 0.30f)), phang = true, khoi = intArrayOf(0, 0))
        }
    }

    private fun toi(c: Int, k: Float): Int {
        fun f(v: Int) = (v * (1 - k)).toInt()
        return (0xFF shl 24) or (f(c shr 16 and 255) shl 16) or (f(c shr 8 and 255) shl 8) or f(c and 255)
    }

    /** Số giả ngẫu nhiên cố định theo thứ tự hạt, để hạt không nhảy chỗ giữa các khung. */
    private fun r(i: Int, k: Int): Float { val x = sin((i * 127.1 + k * 311.7)) * 43758.5453; return (x - kotlin.math.floor(x)).toFloat() }
    private fun frac(v: Float) = v - kotlin.math.floor(v)
    private fun song(v: Float) = sin(v * 2.0 * PI).toFloat()
    private fun a(mau: Int, alpha: Float) = (mau and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24)

    private fun cau(c: Canvas, x: Float, y: Float, bk: Float, mau: Int, p: Paint) {
        if (bk <= 0f) return
        p.shader = RadialGradient(x, y, bk, mau, a(mau, 0f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, bk, p); p.shader = null
    }

    /**
     * Lớp nền: trời, khối chất lỏng, mặt trời/trăng, mây, cực quang, sóng, sương.
     * [t] là giây (app) hoặc 0..1 (widget). [d] là số điểm ảnh của 1dp.
     */
    /** Mặt trời / mặt trăng (kèm quầng sáng) tại một điểm: nền lớn vẽ góc trên phải, thẻ chữ và widget đặt vào ô riêng. */
    fun veMat(c: Canvas, tx: Float, ty: Float, canh: Canh, t: Float, d: Float, quang: Float = Float.MAX_VALUE) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (canh.matTroi) {
            val nhip = 1f + 0.06f * song(t * 0.25f)
            cau(c, tx, ty, minOf(78f * d * nhip, quang), a(0xFFFFE29A.toInt(), 0.55f), p)
            p.color = a(0xFFFFF1C4.toInt(), 0.92f); c.drawCircle(tx, ty, 17f * d, p)
        }
        if (canh.trang) {
            cau(c, tx, ty, minOf(58f * d, quang), a(0xFFCFE0FF.toInt(), 0.35f), p)
            val lop = c.saveLayer(tx - 20f * d, ty - 20f * d, tx + 20f * d, ty + 20f * d, null)
            p.color = 0xFFF4F1DC.toInt(); c.drawCircle(tx, ty, 15f * d, p)
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR); c.drawCircle(tx + 7f * d, ty - 5f * d, 13f * d, p); p.xfermode = null
            c.restoreToCount(lop)
        }
    }

    fun veNen(c: Canvas, w: Float, h: Float, canh: Canh, t: Float, d: Float, veMat: Boolean = true) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w * 0.35f, h, canh.mau, null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p); p.shader = null
        if (canh.phang) return
        val rong = maxOf(w, h)
        cau(c, w * (0.18f + 0.05f * song(t * 0.05f)), h * (0.72f + 0.05f * song(t * 0.04f + 0.3f)), rong * 0.42f, canh.khoi[0], p)
        cau(c, w * (0.86f + 0.05f * song(t * 0.045f + 0.6f)), h * (0.30f + 0.06f * song(t * 0.035f)), rong * 0.36f, canh.khoi[1], p)

        if (canh.cucQuang) for (k in 0..2) {
            val duong = Path()
            val y0 = h * (0.16f + k * 0.14f)
            duong.moveTo(0f, y0)
            var x = 0f
            while (x <= w) { duong.lineTo(x, y0 + h * 0.07f * song(x / w * 1.3f + t * 0.06f + k * 0.33f)); x += w / 24f }
            duong.lineTo(w, y0 + h * 0.24f); duong.lineTo(0f, y0 + h * 0.24f); duong.close()
            val mau = if (k == 1) 0xFF5A8CFF.toInt() else 0xFF3DF0B0.toInt()
            p.shader = LinearGradient(0f, y0 - h * 0.05f, 0f, y0 + h * 0.24f, a(mau, 0.34f), a(mau, 0f), Shader.TileMode.CLAMP)
            c.drawPath(duong, p); p.shader = null
        }

        if (veMat) veMat(c, w * 0.84f, h * 0.28f, canh, t, d)

        for (i in 0 until canh.may) {
            val cx = frac(r(i, 1) + t * (0.006f + 0.006f * r(i, 2))) * (w + 200f * d) - 100f * d
            val cy = h * (0.08f + 0.34f * r(i, 3))
            val co = (30f + 26f * r(i, 4)) * d
            val mau = if (canh.dem || canh.mua > 0) 0xFFB8C4DC.toInt() else 0xFFFFFFFF.toInt()
            // Mây là một khối liền, đặc ở trên và tan dần xuống dưới, như miếng kính nổi.
            val dam = Path().apply {
                addCircle(cx, cy - co * 0.22f, co * 0.62f, Path.Direction.CW)
                for ((dx, dy, bk) in listOf(Triple(0.62f, 0.06f, 0.46f), Triple(-0.62f, 0.12f, 0.40f), Triple(1.08f, 0.24f, 0.28f), Triple(-1.04f, 0.26f, 0.26f))) {
                    op(Path().apply { addCircle(cx + dx * co, cy + dy * co, bk * co, Path.Direction.CW) }, Path.Op.UNION)
                }
                op(Path().apply { addRoundRect(cx - co * 1.3f, cy + co * 0.08f, cx + co * 1.34f, cy + co * 0.52f, co * 0.22f, co * 0.22f, Path.Direction.CW) }, Path.Op.UNION)
            }
            val mo = if (canh.mua > 0) 0.6f else 1f
            p.shader = LinearGradient(0f, cy - co * 0.85f, 0f, cy + co * 0.55f, a(mau, 0.50f * mo), a(mau, 0.10f * mo), Shader.TileMode.CLAMP)
            c.drawPath(dam, p); p.shader = null
            cau(c, cx, cy - co * 0.2f, co * 1.7f, a(mau, 0.14f), p)
        }

        if (canh.suong) for (i in 0..4) {
            val y = h * (0.18f + i * 0.17f)
            val dx = w * 0.12f * song(t * 0.03f + i * 0.2f)
            p.shader = LinearGradient(0f, y - 16f * d, 0f, y + 16f * d, intArrayOf(0, a(-1, 0.20f), 0), null, Shader.TileMode.CLAMP)
            c.drawRect(-w * 0.2f + dx, y - 16f * d, w * 1.2f + dx, y + 16f * d, p); p.shader = null
        }

        if (canh.song) for (k in 0..2) {
            val duong = Path()
            val y0 = h * (0.70f + k * 0.09f)
            duong.moveTo(0f, h); duong.lineTo(0f, y0)
            var x = 0f
            while (x <= w) { duong.lineTo(x, y0 + 8f * d * song(x / (150f * d) + t * (0.12f + k * 0.04f) + k * 0.4f)); x += 8f * d }
            duong.lineTo(w, h); duong.close()
            p.color = a(if (k == 2) 0xFF04283F.toInt() else 0xFF9BEFF5.toInt(), if (k == 2) 0.30f else 0.14f)
            c.drawPath(duong, p)
        }
    }

    /**
     * Lớp hạt chuyển động: sao, mưa, tuyết, lá, chớp. Lặp khít khi [t] đi từ 0 đến 1,
     * nhờ vậy widget chỉ cần vài khung hình là chuyển động liên tục.
     */
    fun veHat(c: Canvas, w: Float, h: Float, canh: Canh, t: Float, d: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until canh.sao) {
            val sang = 0.35f + 0.65f * abs(song(t * 0.5f + r(i, 5)))
            p.color = a(-1, sang * (0.5f + 0.5f * r(i, 6)))
            c.drawCircle(r(i, 7) * w, r(i, 8) * h * 0.75f, (0.6f + 1.2f * r(i, 9)) * d, p)
        }
        // Hạt sáng lơ lửng cho ngày nắng, nhấp nhô lên xuống.
        for (i in 0 until canh.bui) {
            val x = r(i, 30) * w + 6f * d * song(t + r(i, 31))
            val y = r(i, 32) * h + 9f * d * song(t + r(i, 33))
            cau(c, x, y, (3f + 6f * r(i, 34)) * d, a(0xFFFFF4D0.toInt(), 0.20f + 0.35f * abs(song(t * 0.5f + r(i, 35)))), p)
        }
        if (canh.mua > 0) {
            p.strokeWidth = 1.4f * d; p.strokeCap = Paint.Cap.ROUND
            for (i in 0 until canh.mua) {
                val y = frac(r(i, 11) + t * (1 + i % 2)) * (h + 30f * d) - 20f * d
                val x = r(i, 12) * (w + 40f * d) - y * 0.16f
                val dai = (9f + 9f * r(i, 13)) * d
                p.color = a(0xFFD6E8FF.toInt(), 0.22f + 0.34f * r(i, 14))
                c.drawLine(x, y, x - dai * 0.16f, y + dai, p)
            }
        }
        if (canh.tuyet) for (i in 0 until 46) {
            val y = frac(r(i, 15) + t) * (h + 10f * d) - 5f * d
            p.color = a(-1, 0.45f + 0.5f * r(i, 16))
            c.drawCircle(r(i, 17) * w + 8f * d * song(t + r(i, 18)), y, (1.2f + 1.8f * r(i, 19)) * d, p)
        }
        if (canh.la) for (i in 0 until 14) {
            val y = frac(r(i, 20) + t) * (h + 30f * d) - 15f * d
            val x = r(i, 21) * w + 16f * d * song(t + r(i, 22))
            val co = (5f + 4f * r(i, 23)) * d
            c.save(); c.rotate(r(i, 24) * 360f + 40f * song(t + r(i, 25)), x, y)
            val la = Path().apply { moveTo(x - co, y); quadTo(x, y - co * 0.75f, x + co, y); quadTo(x, y + co * 0.75f, x - co, y); close() }
            p.color = a(if (i % 3 == 0) 0xFFF2DC8A.toInt() else 0xFFB9F0C4.toInt(), 0.28f + 0.3f * r(i, 26))
            c.drawPath(la, p); c.restore()
        }
        if (canh.set && frac(t * 0.17f) < 0.035f) {
            p.color = a(-1, 0.30f); c.drawRect(0f, 0f, w, h, p)
        }
    }

    /** Ánh kính: tối nhẹ phía dưới cho chữ trắng dễ đọc, vệt sáng chéo ở mép trên và viền mảnh. */
    fun veKinh(c: Canvas, w: Float, h: Float, goc: Float, d: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(a(0xFF000000.toInt(), 0.06f), a(0xFF000000.toInt(), 0.12f), a(0xFF000000.toInt(), 0.28f)), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, w, h, goc, goc, p)
        p.shader = LinearGradient(0f, 0f, w * 0.55f, h * 0.55f, intArrayOf(a(-1, 0.20f), a(-1, 0.04f), 0), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, w, h, goc, goc, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d
        p.shader = LinearGradient(0f, 0f, w, h, intArrayOf(a(-1, 0.75f), a(-1, 0.12f), a(-1, 0.45f)), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(0.6f * d, 0.6f * d, w - 0.6f * d, h - 0.6f * d, goc, goc, p)
    }
}
