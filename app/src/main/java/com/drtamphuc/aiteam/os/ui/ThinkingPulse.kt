package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Hiệu ứng "PAOS đang nghĩ" thay thanh chạy ngang: ba chấm màu cực quang (cùng tông vành sáng của trợ lý)
 * nhảy thành sóng, kèm dòng chữ có vệt sáng lướt qua. Tắt chuyển động khi máy tiết kiệm pin.
 */
@Composable
fun ThinkingPulse(note: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val animate = LocalAnimations.current
    val t = rememberInfiniteTransition(label = "nghi")
    val phase = if (animate) t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "phase").value else 0.25f
    val sweep = if (animate) t.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "sweep").value else 0.5f
    val colors = listOf(Color(0xFF41E0C0), Color(0xFF7B8CFF), Color(0xFFE38BFF))
    val base = MaterialTheme.colorScheme.onSurfaceVariant
    val shine = MaterialTheme.colorScheme.primary

    Row(modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(width = 34.dp, height = 16.dp)) {
            val r = size.height * 0.22f
            for (i in 0 until 3) {
                val wave = sin(((phase - i * 0.18f) * 2 * PI).toFloat())
                val lift = (wave.coerceAtLeast(0f)) * size.height * 0.32f
                val cx = r + i * (size.width - 2 * r) / 2f
                val cy = size.height / 2f - lift
                drawCircle(colors[i].copy(alpha = 0.25f), r * 1.8f, Offset(cx, cy))
                drawCircle(colors[i], r * (0.85f + 0.25f * wave.coerceAtLeast(0f)), Offset(cx, cy))
            }
        }
        Text(
            note,
            maxLines = maxLines,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.merge(
                TextStyle(
                    brush = Brush.horizontalGradient(
                        0f to base, (sweep - 0.15f).coerceIn(0f, 1f) to base,
                        sweep.coerceIn(0f, 1f) to shine,
                        (sweep + 0.15f).coerceIn(0f, 1f) to base, 1f to base,
                    ),
                ),
            ),
        )
    }
}

/**
 * Viên thuốc trạng thái "đang nghĩ / đang chạy việc" bấm để mở/đóng:
 * thu gọn chỉ một dòng (vd "Đang chạy Đội AI · Bước 2/3"), mở ra xem đủ từng bước.
 */
@Composable
fun ThinkingPill(note: String, modifier: Modifier = Modifier) {
    var mo by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val dai = note.length > 46 || note.contains('\n')
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
            .animateContentSize()
            .then(if (dai) Modifier.clickable { mo = !mo } else Modifier)
            .semantics { contentDescription = if (mo) "Thu gọn trạng thái" else "Mở chi tiết trạng thái" },
    ) {
        Row(Modifier.padding(start = 10.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ThinkingPulse(note, Modifier.weight(1f, fill = false), maxLines = if (mo) Int.MAX_VALUE else 1)
            if (dai) Text(if (mo) " ▴" else " ▾", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Vành sáng trạng thái AI quanh khung nhập: đang nghe = Chu sa/San hô ấm, đang nghĩ/chạy Đội AI = cực quang Ngọc–Lam.
 * Máy yếu (LocalAnimations = false) thì vành đứng yên, không chạy khung hình.
 */
fun Modifier.vanhSangAi(dangNghe: Boolean, dangNghi: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier = composed {
    if (!dangNghe && !dangNghi) return@composed this
    val mau = if (dangNghe) listOf(Color(0xFFE0705A), Color(0xFFFF9F68), Color(0xFFE0705A))
    else listOf(Color(0xFF41E0C0), Color(0xFF4CBFA0), Color(0xFF7B8CFF), Color(0xFF41E0C0))
    if (!LocalAnimations.current) return@composed this.border(1.5.dp, Brush.horizontalGradient(mau), shape)
    val t = rememberInfiniteTransition(label = "vanh")
    val p = t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (dangNghe) 1400 else 2600, easing = LinearEasing)), label = "p").value
    this.border(
        1.75.dp,
        Brush.linearGradient(mau, start = Offset(p * 1600f - 800f, 0f), end = Offset(p * 1600f, 320f), tileMode = androidx.compose.ui.graphics.TileMode.Mirror),
        shape,
    )
}
