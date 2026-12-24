package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Màu quả cầu theo trạng thái: nghe = Chu sa/San hô, PAOS đang đọc = cực quang, chờ = Ngọc. */
internal fun mauQuaCau(dangNghe: Boolean, dangDoc: Boolean): List<Color> = when {
    dangNghe -> listOf(Color(0xFFFF9F68), Color(0xFFE0705A), Color(0x00E0705A))
    dangDoc -> listOf(Color(0xFF41E0C0), Color(0xFF7B8CFF), Color(0x007B8CFF))
    else -> listOf(Color(0xFF6FD0B5), Color(0xFF0B6B58), Color(0x000B6B58))
}

/**
 * Tấm thoại (Ambient Voice Sheet) kiểu Dot/Next-Gen khi bật hội thoại giọng nói liên tục:
 * - Quả cầu 3 vòng sóng hữu cơ co giãn theo âm lượng micro bằng lò xo M3 Expressive.
 * - Nhãn trạng thái mượt mà (Đang nghe / PAOS đang nói / Chạm để nói), phụ đề trực tiếp cỡ lớn.
 * - Một chạm để ngắt lời PAOS kèm phản hồi rung nhẹ.
 * - Máy yếu (LocalAnimations = false) thì quả cầu đứng yên, chỉ đổi màu.
 */
@Composable
internal fun TamThoai(
    mucAm: Float,
    dangNghe: Boolean,
    dangDoc: Boolean,
    phuDe: String,
    onNgatLoi: () -> Unit,
    onKetThuc: () -> Unit,
) {
    val dong = LocalAnimations.current
    val hf = LocalHapticFeedback.current
    val muc by animateFloatAsState(
        if (dangNghe) mucAm.coerceIn(0f, 1f) else 0f,
        if (dong) spring(dampingRatio = 0.58f, stiffness = 280f) else tween(0),
        label = "muc",
    )
    val nhip = if (dong && (dangNghe || dangDoc)) {
        rememberInfiniteTransition(label = "cau").animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "nhip").value
    } else 0f
    val mau = mauQuaCau(dangNghe, dangDoc)
    val mauChinh by animateColorAsState(mau[1], if (dong) tween(260) else tween(0), label = "mauChinh")
    val cs = MaterialTheme.colorScheme
    val nhanTrangThai = when {
        dangNghe -> "● Đang nghe… sếp cứ nói"
        dangDoc -> "✦ PAOS đang nói · Chạm để ngắt lời"
        else -> "○ Sẵn sàng hội thoại liên tục"
    }
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = cs.surfaceContainerHigh,
        border = BorderStroke(1.dp, mauChinh.copy(alpha = 0.28f)),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = mauChinh.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, mauChinh.copy(alpha = 0.28f)),
            ) {
                Text(
                    nhanTrangThai,
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurface,
                )
            }
            Canvas(
                Modifier.size(114.dp)
                    .paosPressScale(enabled = true, haptic = false)
                    .clickable(remember { MutableInteractionSource() }, null) {
                        runCatching { hf.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        onNgatLoi()
                    }
                    .semantics { contentDescription = if (dangNghe) "Dừng nghe" else "Ngắt lời và nói với PAOS" },
            ) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val goc = size.minDimension / 2f
                val song1 = if (dong) (kotlin.math.sin(nhip * 2 * Math.PI).toFloat() * 0.045f) else 0f
                val song2 = if (dong) (kotlin.math.cos(nhip * 2 * Math.PI).toFloat() * 0.035f) else 0f
                val r = goc * (0.54f + 0.28f * muc + song1)
                // Vòng hào quang ngoài cùng
                drawCircle(Brush.radialGradient(listOf(mauChinh.copy(alpha = 0.34f), Color.Transparent), c, goc), goc, c)
                // Vòng sóng mở rộng nhịp thở (Dot-style fluid rings)
                if (dangNghe || dangDoc) {
                    val rRing1 = (r * (1.16f + 0.12f * muc + song2)).coerceAtMost(goc * 0.96f)
                    val rRing2 = (r * (1.30f + 0.14f * muc - song1)).coerceAtMost(goc * 0.99f)
                    drawCircle(mauChinh.copy(alpha = 0.28f), rRing1, c, style = Stroke(width = 2.5f))
                    drawCircle(mau[0].copy(alpha = 0.16f), rRing2, c, style = Stroke(width = 1.6f))
                }
                // Quả cầu chính
                drawCircle(Brush.radialGradient(listOf(mau[0], mauChinh, mauChinh.copy(alpha = 0.88f)), c, r), r, c)
                // Điểm sáng thủy tinh mềm mại
                drawCircle(Color.White.copy(alpha = 0.32f), r * 0.32f, Offset(c.x - r * 0.26f, c.y - r * 0.28f))
            }
            Text(
                phuDe.ifBlank { if (dangNghe) "Đang nghe… sếp cứ nói" else "Chạm quả cầu để nói" },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = if (dangNghe) cs.onSurface else cs.onSurfaceVariant,
            )
            // Thanh sóng âm 7 cột nhịp thực kiểu Dot khi đang nghe/đọc
            if (dangNghe || dangDoc) {
                Canvas(Modifier.fillMaxWidth(0.45f).size(width = 140.dp, height = 22.dp)) {
                    val bars = 7
                    val step = size.width / bars
                    val barW = step * 0.42f
                    for (i in 0 until bars) {
                        val phase = nhip * 2.0 * Math.PI + i * 0.85
                        val wave = if (dong) (0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin(phase)).toFloat()) else 0.45f
                        val h = (size.height * (0.25f + 0.75f * (muc * 0.65f + 0.35f) * wave)).coerceIn(4f, size.height)
                        val x = i * step + (step - barW) / 2f
                        val y = (size.height - h) / 2f
                        drawRoundRect(
                            color = mauChinh.copy(alpha = 0.78f),
                            topLeft = Offset(x, y),
                            size = androidx.compose.ui.geometry.Size(barW, h),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW, barW),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = {
                        runCatching { hf.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        onNgatLoi()
                    },
                    shape = RoundedCornerShape(16.dp),
                ) { ChuHinh(if (dangDoc) "✋ Ngắt lời" else if (dangNghe) "■ Dừng nghe" else "🎙 Nói") }
                OutlinedButton(
                    onClick = {
                        runCatching { hf.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        onKetThuc()
                    },
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Kết thúc") }
            }
        }
    }
}
