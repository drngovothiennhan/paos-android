package com.drtamphuc.aiteam.os.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

private val gloss = Color.White.copy(alpha = 0.68f)

/** Năm mẫu mới, vẽ theo tỉ lệ để đọc được biểu cảm ở kích thước bóng chat. */
internal fun DrawScope.drawCompanion(face: RobotFace, expr: Expr, anim: RobotAnim, cx: Float, cy: Float, r: Float) {
    val center = Offset(cx, cy)
    fun point(x: Float, y: Float) = Offset(cx + x * r, cy + y * r)
    fun plating(light: Long, mid: Long, dark: Long) =
        Brush.linearGradient(listOf(Color(light), Color(mid), Color(dark)), point(-1f, -1.2f), point(0.7f, 1.1f))
    fun frame(brush: Brush, width: Float, height: Float, corner: Float, y: Float = 0f) {
        drawRoundRect(brush, point(-width / 2, y - height / 2), Size(width * r, height * r), CornerRadius(corner * r))
    }
    fun visor(color: Long, width: Float = 1.7f, height: Float = 1.02f, y: Float = 0.14f, corner: Float = 0.38f) {
        drawRoundRect(Color(color), point(-width / 2, y - height / 2), Size(width * r, height * r), CornerRadius(corner * r))
        drawRoundRect(Color.White.copy(alpha = 0.13f), point(-width * 0.32f, y - height * 0.39f), Size(width * r * 0.28f, 0.075f * r), CornerRadius(0.035f * r))
    }
    fun face(color: Long, eyeRadius: Float = 0.14f, eyeY: Float = 0.03f, mouthY: Float = 0.43f, rounded: Boolean = true) {
        features(expr, cx, cy + eyeY * r, 0.32f * r, eyeRadius * r, cy + mouthY * r, 1.65f * r, Color(color), anim, rounded)
    }
    fun pin(x: Float, y: Float, color: Long, radius: Float = 0.07f) = drawCircle(Color(color), radius * r, point(x, y))
    fun petal(x: Float, y: Float, x2: Float, y2: Float, color: Long) {
        val p = Path().apply {
            val base = point(x, y)
            val tip = point(x2, y2)
            val side = if (x2 < x) -1f else 1f
            val outer = point(x2 - side * 0.15f, y2 - 0.12f)
            val inner = point(x2 + side * 0.15f, y2 + 0.62f)
            moveTo(base.x, base.y)
            quadraticBezierTo(outer.x, outer.y, tip.x, tip.y)
            quadraticBezierTo(inner.x, inner.y, base.x, base.y)
            close()
        }
        drawPath(p, Color(color))
    }
    fun polygon(coords: FloatArray, color: Long) {
        val p = Path().apply {
            for (i in coords.indices step 2) {
                val pt = point(coords[i], coords[i + 1])
                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
            close()
        }
        drawPath(p, Color(color))
    }

    when (face) {
        RobotFace.MAM -> {
            // Vỏ gốm xanh và hai lá lệch chiều cao.
            petal(0.03f, -0.68f, -0.72f, -1.16f, 0xFF42BD83)
            petal(-0.01f, -0.72f, 0.56f, -1.39f, 0xFF087C5F)
            frame(plating(0xFFECFFF4, 0xFF8BDABB, 0xFF36997C), 2.18f, 1.82f, 0.72f, 0.13f)
            visor(0xFF103B36, width = 1.71f, y = 0.19f, corner = 0.46f)
            pin(-0.54f, 0.79f, 0xFFEEFFF4, 0.065f)
            pin(-0.34f, 0.79f, 0xFFEEFFF4, 0.04f)
            face(0xFFC3FFDA, eyeY = 0.07f, mouthY = 0.44f)
        }
        RobotFace.CAO -> {
            // Tai tam giác và hai dải gốm trắng mô phỏng gò má cáo.
            polygon(floatArrayOf(-1.01f, -0.16f, -0.93f, -1.28f, -0.27f, -0.70f), 0xFFAD4233)
            polygon(floatArrayOf(1.01f, -0.16f, 0.93f, -1.28f, 0.27f, -0.70f), 0xFFAD4233)
            polygon(floatArrayOf(-0.83f, -0.48f, -0.81f, -0.94f, -0.48f, -0.71f), 0xFFFFC49B)
            polygon(floatArrayOf(0.83f, -0.48f, 0.81f, -0.94f, 0.48f, -0.71f), 0xFFFFC49B)
            frame(plating(0xFFFFDCBA, 0xFFF28962, 0xFFA74339), 2.22f, 1.76f, 0.75f)
            visor(0xFF44232B, width = 1.82f, height = 1.03f, y = 0.12f)
            polygon(floatArrayOf(-0.93f, 0.41f, -0.68f, 0.67f, -0.37f, 0.72f, -0.64f, 0.4f), 0xFFFFE2C6)
            polygon(floatArrayOf(0.93f, 0.41f, 0.68f, 0.67f, 0.37f, 0.72f, 0.64f, 0.4f), 0xFFFFE2C6)
            face(0xFFFFE0B7, 0.16f, mouthY = 0.37f, rounded = false)
        }
        RobotFace.SAO -> {
            // Mặt kính tím trong khung lục giác, có ăng-ten hình sao.
            val shell = Path().apply {
                for (i in 0 until 6) {
                    val angle = Math.toRadians((i * 60.0) + 30.0)
                    val p = point(cos(angle).toFloat() * 1.18f, sin(angle).toFloat() * 1.03f + 0.04f)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawLine(Color(0xFF7855B7), point(0f, -0.76f), point(0f, -1.14f), r * 0.085f, StrokeCap.Round)
            polygon(floatArrayOf(0f, -1.34f, 0.09f, -1.21f, 0.23f, -1.14f, 0.09f, -1.07f, 0f, -0.94f, -0.09f, -1.07f, -0.23f, -1.14f, -0.09f, -1.21f), 0xFFF4C4FF)
            drawPath(shell, plating(0xFFF6DCFF, 0xFFA47AD8, 0xFF53398D))
            drawPath(shell, gloss.copy(alpha = 0.47f), style = Stroke(width = r * 0.025f))
            visor(0xFF271A4A, width = 1.72f, height = 1.05f, y = 0.13f, corner = 0.28f)
            pin(0f, 0.84f, 0xFFEBD3FF, 0.075f)
            face(0xFFF4D5FF, 0.15f, mouthY = 0.40f)
        }
        RobotFace.SONG -> {
            // Vỏ xanh than, tai là hai bộ thu có vòng đồng tâm.
            for (side in listOf(-1f, 1f)) {
                val ear = point(side * 0.98f, 0.09f)
                drawRoundRect(Color(0xFF164E7C), ear - Offset(0.30f * r, 0.40f * r), Size(0.60f * r, 0.8f * r), CornerRadius(0.27f * r))
                drawCircle(Color(0xFF7DDEFF), 0.19f * r, ear, style = Stroke(width = r * 0.05f))
            }
            frame(plating(0xFFCAEDFF, 0xFF5CB2EA, 0xFF1C5C91), 2.06f, 1.72f, 0.39f)
            visor(0xFF0A2945, width = 1.81f, y = 0.05f, corner = 0.24f)
            for (x in listOf(-0.22f, 0f, 0.22f)) pin(x, 0.69f, 0xFF9FEFFF, 0.04f)
            face(0xFFB6F4FF, 0.16f, eyeY = -0.05f, mouthY = 0.32f, rounded = false)
        }
        RobotFace.MAY -> {
            // Mũ phi hành gia màu ngọc trai, vành hồng và dấu trăng.
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFFFF1EE), Color(0xFFE9A8B4)), point(-0.32f, -0.56f), 1.8f * r), 1.13f * r, center)
            drawCircle(Color(0xFFFFD6DC), 1.03f * r, center, style = Stroke(width = 0.05f * r))
            visor(0xFF442D4D, width = 1.8f, height = 1.13f, y = 0.21f, corner = 0.47f)
            val moon = Path().apply {
                val start = point(0.12f, -0.93f)
                val end = point(0.25f, -0.63f)
                val outer = point(-0.31f, -0.65f)
                val inner = point(0.01f, -0.68f)
                moveTo(start.x, start.y)
                quadraticBezierTo(outer.x, outer.y, end.x, end.y)
                quadraticBezierTo(inner.x, inner.y, start.x, start.y)
                close()
            }
            drawPath(moon, Color(0xFFAB5675))
            pin(-0.71f, 0.32f, 0xFFE69ABE, 0.062f)
            pin(0.71f, 0.32f, 0xFFE69ABE, 0.062f)
            face(0xFFFFD3F0, 0.15f, eyeY = 0.04f, mouthY = 0.45f)
        }
        else -> Unit
    }
}
