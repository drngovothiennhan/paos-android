package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Trạng thái của trợ lý (cùng bộ trạng thái với bản web: robot.js). */
enum class RobotState { IDLE, LISTENING, THINKING, SPEAKING, OFFLINE }

/** Tư thế robot theo thời gian (mili-giây). */
internal object RobotNhip {
    /** Bội số của một nhịp nâng hạ, để lúc nghỉ robot dừng đúng tư thế ban đầu, mắt nhìn thẳng. */
    const val RANH_MS = 19_200L
    private fun quaLai(ms: Long, ky: Long): Float { val p = (ms % (ky * 2)) / ky.toFloat(); return FastOutSlowInEasing.transform(if (p <= 1f) p else 2f - p) }
    private fun noi(x: Float, x0: Float, x1: Float, a: Float, b: Float) = a + (b - a) * ((x - x0) / (x1 - x0)).coerceIn(0f, 1f)
    fun nang(ms: Long) = quaLai(ms, 3200)
    fun nhip(ms: Long, s: RobotState) = quaLai(ms, if (s == RobotState.LISTENING || s == RobotState.SPEAKING) 520 else 1800)
    fun chop(ms: Long): Float { val t = (ms % 4600).toFloat(); return when { t < 4250 -> 1f; t < 4360 -> noi(t, 4250f, 4360f, 1f, .08f); else -> noi(t, 4360f, 4480f, .08f, 1f) } }
    fun liec(ms: Long): Float { val t = (ms % 9000).toFloat(); return when { t < 2400 -> 0f; t < 4200 -> noi(t, 2400f, 2800f, 0f, -1f); t < 6400 -> noi(t, 4200f, 4800f, -1f, 1f); else -> noi(t, 6400f, 6900f, 1f, 0f) } }
}

/**
 * Robot dùng chung với bóng chat và widget. Đổi biểu cảm theo trạng thái của trợ lý.
 * Tự tiết chế hiệu ứng khi máy nóng hoặc bật tiết kiệm pin ([LocalAnimations]).
 */
@Composable
fun PaosRobot(state: RobotState, size: Dp = 84.dp, animate: Boolean = LocalAnimations.current, onClick: () -> Unit) {
    val tint = Look.skin.robot
    val off = state == RobotState.OFFLINE
    val run = animate && !off
    // Đọc pha trong Canvas để chỉ vẽ lại robot, không cập nhật toàn bộ khung trợ lý.
    var pha by remember { mutableLongStateOf(0L) }
    var chop by remember { mutableFloatStateOf(1f) }
    val vong = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    if (run) LaunchedEffect(state) {
        vong.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (state != RobotState.IDLE) nhipVe(28) { pha = it }
            else {
                // Rảnh: cử động một lúc rồi nghỉ, sau đó chỉ thỉnh thoảng chớp mắt.
                nhipVe(28, RobotNhip.RANH_MS) { pha = it }
                while (true) { delay(5_000); nhipVe(28, 230) { chop = RobotNhip.chop(4250 + it) }; chop = 1f }
            }
        }
    }

    val label = when (state) {
        RobotState.IDLE -> "Trợ lý PAOS, đang rảnh. Chạm để nói chuyện"
        RobotState.LISTENING -> "Trợ lý PAOS đang nghe giọng nói"
        RobotState.THINKING -> "Trợ lý PAOS đang suy nghĩ. Chạm để nói chuyện"
        RobotState.SPEAKING -> "Trợ lý PAOS đang đọc câu trả lời"
        RobotState.OFFLINE -> "Trợ lý PAOS mất kết nối. Chạm để nói chuyện"
    }
    val face = runCatching { RobotLook.face }.getOrElse { RobotFace.entries.first() } // lần đầu khởi tạo trong snapshot khác: không văng app
    val interactions = remember { MutableInteractionSource() }
    val pressed = interactions.collectIsPressedAsState()
    Canvas(
        Modifier.size(size)
            .semantics { contentDescription = label }
            .graphicsLayer {
                val scale = if (pressed.value) 0.94f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactions, null, onClick = onClick),
    ) {
        drawRobot(face, state.expr(), tint, if (run) RobotAnim(RobotNhip.nang(pha), minOf(chop, RobotNhip.chop(pha)), if (state == RobotState.IDLE) RobotNhip.liec(pha) else 0f, RobotNhip.nhip(pha, state)) else RobotAnim(0.5f, 1f, 0f, 0.4f))
    }
}
