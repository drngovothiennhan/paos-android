package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay

/**
 * Hệ chuyển động chuẩn Android Native (Material 3 Expressive) cho PAOS 2.37.0:
 * - Lò xo tự nhiên có quán tính nhẹ, tự động tắt tức thì khi LocalAnimations = false (máy yếu/tiết kiệm pin/unit test).
 * - Hiệu ứng nhấn co nhẹ (paosPressScale) + phản hồi rung tinh tế cho thẻ, nút và lối tắt.
 * - Hiệu ứng xuất hiện lệch nhịp nhẹ (PaosStaggerItem) tạo chiều sâu thị giác mềm mại.
 */
/**
 * Nhịp vẽ thưa cho hình động trang trí: mỗi [moiMs] một khung rồi dừng hẳn sau [toiDaMs].
 * Hình động vô hạn kiểu Compose xin khung theo tần số màn hình (120 lần/giây) dù không ai chạm máy;
 * PAOS là màn hình chính nên từng làm máy ấm liên tục (đo 23/12: 2.416 khung trong 20 giây để yên).
 */
suspend fun nhipVe(moiMs: Long, toiDaMs: Long = Long.MAX_VALUE, ve: (Long) -> Unit) {
    var dau = 0L; var ms = 0L
    while (ms < toiDaMs) {
        androidx.compose.animation.core.withInfiniteAnimationFrameNanos { n -> if (dau == 0L) dau = n; ms = (n - dau) / 1_000_000; ve(ms.coerceAtMost(toiDaMs)) }
        // Mọi hình trang trí cùng bám một lưới 33 ms: vẽ chung một khung thay vì mỗi hình kéo thêm khung riêng (23/12: 80 khung/giây còn 30).
        val buoc = ((moiMs + 16) / 33).coerceAtLeast(1) * 33
        delay(buoc - android.os.SystemClock.uptimeMillis() % buoc)
    }
}

object PaosSpring {
    fun floatSpec(animate: Boolean, damping: Float = Look.spec.motionStyle.damping, stiffness: Float = Look.spec.motionStyle.stiffness): FiniteAnimationSpec<Float> =
        if (animate) spring(dampingRatio = damping, stiffness = stiffness) else tween(0)

    fun offsetSpec(animate: Boolean): FiniteAnimationSpec<IntOffset> {
        val m = Look.spec.motionStyle
        return if (animate) spring(dampingRatio = m.damping.coerceIn(0.65f, 1.0f), stiffness = m.stiffness * 1.4f, visibilityThreshold = IntOffset(1, 1)) else tween(0)
    }

    const val PRESS_SCALE = 0.975f
    val pressScale: Float get() = Look.spec.motionStyle.pressScale
}

/**
 * Hiệu ứng chạm nảy tự nhiên thay đổi theo vật lý của Dấu ấn PAOS (Lò xo mượt / Dịu nhẹ / Tức thì / Đàn hồi).
 */
fun Modifier.paosPressScale(enabled: Boolean = true, haptic: Boolean = false): Modifier = composed {
    if (!enabled) return@composed this
    val animate = LocalAnimations.current
    val hf = LocalHapticFeedback.current
    val m = Look.spec.motionStyle
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && animate) m.pressScale else 1f,
        animationSpec = PaosSpring.floatSpec(animate, damping = m.damping, stiffness = m.stiffness),
        label = "paosPressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled, animate, haptic) {
            while (true) {
                awaitPointerEventScope {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    if (haptic) runCatching { hf.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
        }
}

/**
 * Xuất hiện lệch nhịp mượt mà cho các khối Bento / thẻ danh sách (fade + trượt nhẹ từ dưới lên).
 * Tôn trọng LocalAnimations = false (hiển thị tức thì 0ms).
 */
@Composable
fun PaosStaggerItem(index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val animate = LocalAnimations.current
    if (!animate) {
        androidx.compose.foundation.layout.Box(modifier) { content() }
        return
    }
    val m = Look.spec.motionStyle
    val progress = remember(index, Look.skin) { Animatable(0f) }
    LaunchedEffect(index, Look.skin) {
        delay((index.coerceAtMost(6) * if (m == MotionStyle.SNAP_PRO) 12L else 26L))
        progress.animateTo(1f, spring(dampingRatio = m.damping, stiffness = m.stiffness))
    }
    val v = progress.value
    val lift = when (m) {
        MotionStyle.SNAP_PRO -> 8f
        MotionStyle.BOUNCY_PLAYFUL -> 26f
        MotionStyle.SILK_CALM -> 14f
        MotionStyle.SPRING_FLUID -> 18f
    }
    androidx.compose.foundation.layout.Box(
        modifier.graphicsLayer {
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * lift
            if (m == MotionStyle.BOUNCY_PLAYFUL) {
                val sc = 0.94f + 0.06f * v
                scaleX = sc
                scaleY = sc
            }
        },
    ) {
        content()
    }
}
