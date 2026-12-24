package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.drtamphuc.aiteam.R
import java.lang.ref.SoftReference

/**
 * Ba linh vật 3D của PAOS: Hạt, Mây, Bầu. Ảnh kết xuất từ chính mẫu 3D trong bản phác thảo nên trong app giống hệt bản đã duyệt.
 * Mỗi bạn chín khung: vui, chào, nghĩ, ngủ, chớp mắt, nói, buồn, ngạc nhiên, thích.
 */
object LinhVat {
    private val ANH = mapOf(
        RobotFace.HAT to intArrayOf(R.drawable.lv_hat_0, R.drawable.lv_hat_1, R.drawable.lv_hat_2, R.drawable.lv_hat_3, R.drawable.lv_hat_4, R.drawable.lv_hat_5, R.drawable.lv_hat_6, R.drawable.lv_hat_7, R.drawable.lv_hat_8),
        RobotFace.DAM_MAY to intArrayOf(R.drawable.lv_may_0, R.drawable.lv_may_1, R.drawable.lv_may_2, R.drawable.lv_may_3, R.drawable.lv_may_4, R.drawable.lv_may_5, R.drawable.lv_may_6, R.drawable.lv_may_7, R.drawable.lv_may_8),
        RobotFace.BAU to intArrayOf(R.drawable.lv_bau_0, R.drawable.lv_bau_1, R.drawable.lv_bau_2, R.drawable.lv_bau_3, R.drawable.lv_bau_4, R.drawable.lv_bau_5, R.drawable.lv_bau_6, R.drawable.lv_bau_7, R.drawable.lv_bau_8),
    )
    @Volatile private var app: Context? = null
    private val kho = HashMap<Int, SoftReference<ImageBitmap>>()

    fun nap(c: Context) { app = c.applicationContext }
    fun la(f: RobotFace) = f in ANH

    /** Khung hình hợp với biểu cảm và nhịp chuyển động hiện tại. */
    internal fun khung(e: Expr, a: RobotAnim): Int = when (e) {
        Expr.VUI -> if (a.blink < 0.3f) 4 else 0
        Expr.NGHE -> 1
        Expr.NGHI -> 2
        Expr.NGU -> 3
        Expr.NOI -> if (a.pulse > 0.5f) 5 else 0
        Expr.BUON -> 6
        Expr.NGAC_NHIEN, Expr.BAO_DONG -> 7
        Expr.YEU -> 8
    }

    @Synchronized private fun anh(f: RobotFace, i: Int): ImageBitmap? {
        val id = ANH[f]?.get(i) ?: return null
        kho[id]?.get()?.let { return it }
        return runCatching { BitmapFactory.decodeResource((app ?: return null).resources, id, BitmapFactory.Options().apply { inScaled = false }).asImageBitmap() }.getOrNull()?.also { kho[id] = SoftReference(it) }
    }

    /** Trả false khi chưa nạp được ảnh để nơi gọi vẽ robot dự phòng. */
    fun ve(d: DrawScope, f: RobotFace, e: Expr, a: RobotAnim): Boolean = with(d) {
        val im = anh(f, khung(e, a)) ?: return false
        val w = size.width
        if (e == Expr.BAO_DONG || e == Expr.NGHE) drawCircle(
            androidx.compose.ui.graphics.Brush.radialGradient(listOf((if (e == Expr.BAO_DONG) Color(0xFFE5483A) else Color(0xFF38B6FF)).copy(alpha = 0.18f + 0.22f * a.pulse), Color.Transparent), Offset(w / 2, w / 2), w * 0.5f), w * 0.5f, Offset(w / 2, w / 2))
        withTransform({
            translate(0f, (a.float - 0.5f) * w * 0.02f)
            rotate(a.look * 2.5f, Offset(w / 2, w * 0.9f))
            scale(1f, 1f + (a.float - 0.5f) * 0.02f, Offset(w / 2, w * 0.92f))
        }) { drawImage(im, IntOffset.Zero, IntSize(im.width, im.height), IntOffset.Zero, IntSize(w.toInt(), w.toInt()), filterQuality = FilterQuality.High) }
        true
    }
}
