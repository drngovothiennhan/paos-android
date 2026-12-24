package com.drtamphuc.aiteam.os.ui

import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.sin

/** Biểu cảm của robot. Trạng thái của trợ lý quy về một biểu cảm; sếp cũng thử từng biểu cảm trong Cài đặt. */
enum class Expr(val label: String) {
    VUI("Vui"), NGHE("Đang nghe"), NGHI("Đang nghĩ"), NOI("Đang nói"), NGU("Ngủ"),
    NGAC_NHIEN("Ngạc nhiên"), BUON("Buồn"), BAO_DONG("Báo động"), YEU("Thích");
}

/** Thứ tự trong danh sách cũng là thứ tự từ thứ Hai đến Chủ nhật. */
enum class RobotFace(val id: String, val label: String) {
    TRON("tron", "Tròn"),
    VUONG("vuong", "Vuông"),
    MAM("mam", "Mầm"),
    CAO("cao", "Cáo"),
    SAO("sao", "Sao"),
    SONG("song", "Sóng"),
    MAY("may", "Mây nhỏ"),
    // Linh vật 3D đại diện PAOS, đứng sau bảy robot theo ngày trong tuần.
    HAT("hat", "Hạt"),
    DAM_MAY("dam-may", "Mây"),
    BAU("bau", "Bầu");

    companion object {
        val TUAN = entries.take(7)
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: TRON
    }
}

fun RobotState.expr(): Expr = when (this) {
    RobotState.IDLE -> Expr.VUI
    RobotState.LISTENING -> Expr.NGHE
    RobotState.THINKING -> Expr.NGHI
    RobotState.SPEAKING -> Expr.NOI
    RobotState.OFFLINE -> Expr.NGU
}

/** Thông số chuyển động tại một khung hình. */
data class RobotAnim(val float: Float = 0.5f, val blink: Float = 1f, val look: Float = 0f, val pulse: Float = 0.4f)

private val INK = Color(0xFF1B2A27)

/** Vẽ một robot hoàn chỉnh (đầu + mặt) vào vùng vuông của DrawScope. Dùng cho app, xem thử và widget. */
fun DrawScope.drawRobot(face: RobotFace, expr: Expr, tint: Color, a: RobotAnim = RobotAnim()) {
    if (LinhVat.la(face) && LinhVat.ve(this, face, expr, a)) return
    val w = size.width
    val cx = w / 2f
    val cy = w / 2f + (a.float - 0.5f) * w * 0.05f
    val r = w * 0.34f
    val off = expr == Expr.NGU
    // Bóng dưới chân
    drawOval(Color.Black.copy(alpha = if (off) 0.08f else 0.16f - a.float * 0.05f), Offset(cx - r * (0.75f - a.float * 0.12f), w * 0.9f), Size(r * (1.5f - a.float * 0.24f), w * 0.06f))
    val alert = expr == Expr.BAO_DONG
    val halo = if (alert) Color(0xFFE5483A) else if (expr == Expr.NGHE) Color(0xFFB3402A) else tint
    drawCircle(Brush.radialGradient(listOf(halo.copy(alpha = if (off) 0f else 0.2f + 0.2f * a.pulse), Color.Transparent), Offset(cx, cy), r * 1.55f), r * 1.55f, Offset(cx, cy))
    when (face) {
        RobotFace.TRON -> {
            drawCircle(Brush.radialGradient(listOf(mix(Color(0xFFFFE08A), Color.White, 0.35f), Color(0xFFFFC94D), Color(0xFFE59A1F)), Offset(cx - r * 0.3f, cy - r * 0.4f), r * 1.8f), r * 1.12f, Offset(cx, cy))
            if (expr == Expr.VUI || expr == Expr.YEU) for (s in listOf(-1f, 1f)) drawOval(Color(0xFFFF7A6B).copy(alpha = 0.45f), Offset(cx + s * r * 0.62f - r * 0.2f, cy + r * 0.22f), Size(r * 0.4f, r * 0.24f))
            features(expr, cx, cy - r * 0.12f, r * 0.42f, r * 0.17f, cy + r * 0.5f, r * 1.8f, INK, a, round = true)
        }
        RobotFace.VUONG -> {
            val s = r * 1.15f
            // Ăng-ten
            drawLine(Color(0xFF8A96A0), Offset(cx, cy - s), Offset(cx, cy - s - r * 0.20f), strokeWidth = w * 0.02f, cap = StrokeCap.Round)
            drawCircle(if (alert) Color(0xFFFF5A4A) else Color(0xFF41E0C0).copy(alpha = 0.6f + 0.4f * a.pulse), w * 0.032f, Offset(cx, cy - s - r * 0.22f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF1F4F6), Color(0xFFB4BFC6)), cy - s, cy + s), Offset(cx - s, cy - s), Size(s * 2, s * 2), CornerRadius(s * 0.42f))
            val sw = s * 1.6f; val sh = s * 1.15f; val top = cy - sh * 0.55f
            drawRoundRect(Color(0xFF0B1220), Offset(cx - sw / 2, top), Size(sw, sh), CornerRadius(sh * 0.22f))
            features(expr, cx, top + sh * 0.42f, sw * 0.22f, sw * 0.13f, top + sh * 0.76f, sw, Color(0xFF6BFFE0), a, round = false)
        }
        // Ảnh linh vật chưa nạp được (máy thiếu bộ nhớ): vẫn phải có một gương mặt.
        else -> if (LinhVat.la(face)) drawRobot(RobotFace.TRON, expr, tint, a) else drawCompanion(face, expr, a, cx, cy, r)
    }
}

/** Mắt, lông mày và miệng theo biểu cảm. [ex] là độ lệch ngang của mỗi mắt, [ew] nửa bề rộng mắt. */
internal fun DrawScope.features(expr: Expr, cx: Float, eyeY: Float, ex: Float, ew: Float, mouthY: Float, faceW: Float, col: Color, a: RobotAnim, round: Boolean) {
    val w = size.width
    val sw = w * 0.022f
    val dx = a.look * faceW * 0.04f
    val eh0 = ew * 1.7f
    fun eyes(h: Float, wide: Float = 1f) {
        for (s in listOf(-1f, 1f)) {
            val x = cx + s * ex + dx
            val ww = ew * wide
            if (round) {
                drawRoundRect(col.copy(alpha = 0.22f), Offset(x - ww * 0.75f, eyeY - h * 0.75f), Size(ww * 1.5f, h * 1.5f), CornerRadius(ww * 0.75f))
                drawRoundRect(col, Offset(x - ww / 2, eyeY - h / 2), Size(ww, h), CornerRadius(ww / 2))
            } else drawRoundRect(col, Offset(x - ww / 2, eyeY - h / 2), Size(ww, h), CornerRadius(ww * 0.12f))
        }
    }
    fun arcEye(up: Boolean) { // mắt cong: ∩ (vui) hoặc ∪ (ngủ)
        for (s in listOf(-1f, 1f)) {
            val x = cx + s * ex + dx
            val p = Path().apply { moveTo(x - ew * 0.6f, eyeY + if (up) ew * 0.25f else -ew * 0.1f); quadraticBezierTo(x, eyeY + if (up) -ew * 0.7f else ew * 0.7f, x + ew * 0.6f, eyeY + if (up) ew * 0.25f else -ew * 0.1f) }
            drawPath(p, col, style = Stroke(width = sw, cap = StrokeCap.Round))
        }
    }
    fun heart(x: Float, y: Float, sz: Float) {
        val p = Path().apply {
            moveTo(x, y + sz * 0.9f)
            cubicTo(x - sz * 1.4f, y - sz * 0.1f, x - sz * 0.7f, y - sz * 1.2f, x, y - sz * 0.35f)
            cubicTo(x + sz * 0.7f, y - sz * 1.2f, x + sz * 1.4f, y - sz * 0.1f, x, y + sz * 0.9f); close()
        }
        drawPath(p, Color(0xFFFF4D6A))
    }
    fun smile(wid: Float, depth: Float, up: Boolean = true) {
        val y = mouthY
        val p = Path().apply { moveTo(cx - wid + dx, y); quadraticBezierTo(cx + dx, y + if (up) depth else -depth, cx + wid + dx, y) }
        drawPath(p, col, style = Stroke(width = sw, cap = StrokeCap.Round))
    }
    when (expr) {
        Expr.VUI -> { eyes(eh0 * a.blink); smile(faceW * 0.11f, faceW * 0.1f) }
        Expr.YEU -> { for (s in listOf(-1f, 1f)) heart(cx + s * ex + dx, eyeY, ew * 0.95f); smile(faceW * 0.12f, faceW * 0.12f) }
        Expr.NGU -> {
            arcEye(false); drawLine(col, Offset(cx - faceW * 0.06f, mouthY), Offset(cx + faceW * 0.06f, mouthY), strokeWidth = sw, cap = StrokeCap.Round)
            val z = Path().apply { val x = cx + ex * 1.5f; val y = eyeY - ew * 2.4f; moveTo(x, y); lineTo(x + ew, y); lineTo(x, y + ew); lineTo(x + ew, y + ew) }
            drawPath(z, col.copy(alpha = 0.7f), style = Stroke(width = sw * 0.8f, cap = StrokeCap.Round))
        }
        Expr.NGAC_NHIEN -> {
            for (s in listOf(-1f, 1f)) { val x = cx + s * ex; drawCircle(col, ew * 0.95f, Offset(x, eyeY), style = Stroke(width = sw)); drawCircle(col, ew * 0.35f, Offset(x + dx, eyeY)) }
            drawOval(col, Offset(cx - faceW * 0.04f, mouthY - faceW * 0.03f), Size(faceW * 0.08f, faceW * 0.1f), style = Stroke(width = sw))
            for (s in listOf(-1f, 1f)) drawLine(col, Offset(cx + s * ex - ew * 0.7f, eyeY - ew * 1.7f), Offset(cx + s * ex + ew * 0.7f, eyeY - ew * 1.7f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
        }
        Expr.BUON -> {
            eyes(eh0 * 0.85f * a.blink)
            for (s in listOf(-1f, 1f)) drawLine(col, Offset(cx + s * ex - s * ew * 0.9f, eyeY - ew * 1.5f), Offset(cx + s * ex + s * ew * 0.7f, eyeY - ew * 1.1f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
            smile(faceW * 0.09f, faceW * 0.08f, up = false)
            drawOval(Color(0xFF6CB8FF), Offset(cx + ex + ew * 0.2f, eyeY + ew * 1.2f + a.pulse * ew), Size(ew * 0.45f, ew * 0.7f))
        }
        Expr.BAO_DONG -> {
            eyes(eh0 * 1.15f, 1.2f)
            for (s in listOf(-1f, 1f)) drawLine(col, Offset(cx + s * ex + s * ew * 0.9f, eyeY - ew * 1.9f), Offset(cx + s * ex - s * ew * 0.8f, eyeY - ew * 1.35f), strokeWidth = sw, cap = StrokeCap.Round)
            val p = Path().apply { val y = mouthY; moveTo(cx - faceW * 0.11f, y); for (i in 1..6) lineTo(cx - faceW * 0.11f + i * faceW * 0.037f, y + if (i % 2 == 1) -faceW * 0.025f else faceW * 0.025f) }
            drawPath(p, col, style = Stroke(width = sw, cap = StrokeCap.Round))
            val ex1 = cx + ex * 1.9f
            drawRoundRect(Color(0xFFFF9F1C), Offset(ex1 - w * 0.012f, eyeY - ew * 3.2f), Size(w * 0.024f, w * 0.075f), CornerRadius(w * 0.01f))
            drawCircle(Color(0xFFFF9F1C), w * 0.014f, Offset(ex1, eyeY - ew * 3.2f + w * 0.1f))
        }
        Expr.NGHI -> {
            eyes(eh0 * 0.9f * a.blink)
            drawLine(col, Offset(cx + ex - ew, eyeY - ew * 1.6f), Offset(cx + ex + ew, eyeY - ew * 2.1f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
            drawLine(col, Offset(cx - faceW * 0.06f + dx, mouthY), Offset(cx + faceW * 0.04f + dx, mouthY - faceW * 0.01f), strokeWidth = sw, cap = StrokeCap.Round)
            for (i in 0 until 3) drawCircle(col.copy(alpha = (0.42f + 0.31f * sin((a.pulse * 2 * PI + i * 1.8).toFloat()))), w * (0.014f + 0.006f * i), Offset(cx + ex * 1.5f + i * w * 0.045f, eyeY - ew * 2.8f - i * w * 0.03f))
        }
        Expr.NGHE -> {
            eyes(eh0 * 1.25f, 1.15f)
            for (i in 0 until 5) {
                val ph = sin((a.pulse * 2 * PI + i * 1.2).toFloat()); val bh = faceW * (0.03f + 0.05f * (0.5f + 0.5f * ph))
                drawLine(col, Offset(cx + (i - 2) * faceW * 0.045f, mouthY - bh / 2), Offset(cx + (i - 2) * faceW * 0.045f, mouthY + bh / 2), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
        Expr.NOI -> {
            eyes(eh0 * a.blink)
            for (i in 0 until 5) {
                val ph = sin((a.pulse * 2 * PI + i * 1.2).toFloat()); val bh = faceW * (0.04f + 0.09f * (0.5f + 0.5f * ph))
                drawLine(col, Offset(cx + (i - 2) * faceW * 0.05f, mouthY - bh / 2), Offset(cx + (i - 2) * faceW * 0.05f, mouthY + bh / 2), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
    }
}

private fun mix(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)

/** Vẽ robot ra ảnh (widget không vẽ được Compose trực tiếp). */
fun robotBitmap(face: RobotFace, expr: Expr, tint: Color, px: Int, anim: RobotAnim = RobotAnim()): Bitmap {
    val img = ImageBitmap(px, px)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(img), Size(px.toFloat(), px.toFloat())) { drawRobot(face, expr, tint, anim) }
    return img.asAndroidBitmap()
}
