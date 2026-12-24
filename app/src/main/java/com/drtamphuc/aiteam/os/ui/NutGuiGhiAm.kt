package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import kotlinx.coroutines.withTimeoutOrNull

/** Giữ nút bao lâu thì chuyển sang ghi âm. */
const val GIU_GHI_AM_MS = 3000L

/**
 * Một nút cho cả gửi chữ và nói: có chữ thì chạm là gửi, giữ 3 giây thì ghi âm; chưa có chữ thì chạm là ghi âm.
 * Đang nghe thì chạm để dừng. Giữ nút có vòng tiến độ để biết còn bao lâu.
 */
@Composable
fun NutGuiGhiAm(coChu: Boolean, dangNghe: Boolean, choGui: Boolean, onGui: () -> Unit, onGhiAm: () -> Unit, modifier: Modifier = Modifier) {
    var giu by remember { mutableStateOf(false) }
    val tienDo by animateFloatAsState(if (giu) 1f else 0f, tween(if (giu) GIU_GHI_AM_MS.toInt() else 120, easing = LinearEasing), label = "giu")
    val guiDuoc = coChu && !choGui && !dangNghe
    fun chamNut() { if (dangNghe) onGhiAm() else if (!coChu) onGhiAm() else if (guiDuoc) onGui() }
    val mau = if (dangNghe) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val nhan = when {
        dangNghe -> "Dừng nghe"
        coChu -> "Gửi. Giữ ${GIU_GHI_AM_MS / 1000} giây để nói"
        else -> "Nói với PAOS"
    }
    Box(
        modifier.size(56.dp)
            .background(if (coChu && choGui && !dangNghe) MaterialTheme.colorScheme.surfaceVariant else mau, CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = nhan
                onClick { chamNut(); true }
                if (coChu && !dangNghe) onLongClick("Ghi âm") { onGhiAm(); true }
            }
            .pointerInput(coChu, dangNghe, choGui) {
                awaitEachGesture {
                    awaitFirstDown()
                    giu = coChu && !dangNghe
                    var nha: PointerInputChange? = null
                    var xong = false
                    withTimeoutOrNull(if (coChu && !dangNghe) GIU_GHI_AM_MS else Long.MAX_VALUE / 4) { nha = waitForUpOrCancellation(); xong = true }
                    giu = false
                    if (!xong) { onGhiAm(); waitForUpOrCancellation() }
                    else if (nha != null) chamNut()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (giu) CircularProgressIndicator(progress = { tienDo }, Modifier.size(52.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp)
        Lu(
            if (dangNghe) R.drawable.lu_square else if (coChu) R.drawable.lu_send else R.drawable.lu_mic, Modifier.size(24.dp),
            tint = if (coChu && choGui && !dangNghe) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary,
        )
    }
}
