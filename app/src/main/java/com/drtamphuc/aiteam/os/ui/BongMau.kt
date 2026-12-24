package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb

/** Màu và cỡ chữ của bóng chat nổi, lấy đúng bộ giao diện và chế độ sáng/tối đang chọn trong app. */
class BongMau private constructor(s: androidx.compose.material3.ColorScheme, phu: Color, bo: Skin, @JvmField val toi: Boolean, @JvmField val co: Float, @JvmField val dau: String) {
    /** Mặt khung. */
    private val mat = if (toi) androidx.compose.ui.graphics.lerp(Color(0xFF15191D), bo.main, .10f) else androidx.compose.ui.graphics.lerp(Color.White, bo.paper, if (bo.spec().iconStyle == IconStyle.SEAL_STAMP) .85f else .35f)
    @JvmField val nen = mat.toArgb()
    @JvmField val kieu = bo.spec().iconStyle
    /** Độ bo góc so với bộ chuẩn: bộ sắc cạnh thì mọi góc trong khung cũng gọn theo. */
    @JvmField val heBo = (bo.spec().cardDp / 24f).coerceIn(.5f, 1.2f)
    /** Ô nằm trên mặt khung (bong bóng trợ lý, ô nhắn, nút). */
    @JvmField val o = (if (toi) Color.White.copy(alpha = .10f) else Color.White.copy(alpha = .62f)).toArgb()
    @JvmField val chu = s.onSurface.toArgb()
    @JvmField val chuPhu = s.onSurfaceVariant.toArgb()
    @JvmField val chinh = (if (toi && bo == Skin.OBSIDIAN) androidx.compose.ui.graphics.lerp(s.primary, Color.White, .45f) else s.primary).toArgb()
    @JvmField val trenChinh = s.onPrimary.toArgb()
    @JvmField val nhat = s.primary.copy(alpha = if (toi) .24f else .12f).compositeOver(mat).toArgb()
    @JvmField val phu = phu.toArgb()
    @JvmField val vien = s.onSurface.copy(alpha = if (toi) .16f else .10f).toArgb()
    @JvmField val do_ = (if (toi) Color(0xFFFF8A80) else Color(0xFFC62828)).toArgb()
    @JvmField val doNhat = (if (toi) Color(0xFF43211F) else Color(0xFFFDE7E5)).toArgb()

    companion object {
        @JvmStatic fun lay(c: Context): BongMau {
            Look.load(c)
            val toi = when (Look.mode) { Mode.DARK -> true; Mode.LIGHT -> false; Mode.AUTO -> c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES }
            return BongMau(Look.scheme(toi), Look.spec.accent2, Look.skin, toi, Look.size.scale, "${Look.skin.id}|$toi|${Look.size.id}")
        }
    }
}
