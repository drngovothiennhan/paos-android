package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Luật co giãn theo màn hình, thuần số để kiểm thử được mọi cỡ máy mà không cần máy thật. */
object BoCuc {
    /** Bề rộng (dp) mà các màn PAOS được vẽ vừa ở cỡ chữ chuẩn. */
    private const val RONG_CHUAN = 330f

    /**
     * Màn hẹp hoặc chữ hệ thống to thì thu cả giao diện lại một chút (tối đa 8%) để mọi ô giữ nguyên hàng.
     * Người cố ý chọn chữ rất lớn vẫn được chữ lớn: phần chữ vượt 1,15 không bị bù lại.
     */
    fun thu(rongDp: Int, coChu: Float): Float =
        if (rongDp <= 0) 1f else (rongDp / (RONG_CHUAN * coChu.coerceIn(1f, 1.15f))).coerceIn(0.92f, 1f)

    enum class Cach { NGUYEN, CO, CAT }

    /** Chữ ngắn chỉ dài hơn ô một ít thì co lại cho vừa một hàng. [motDong]: chữ bắt buộc một hàng, co hết mức rồi mới cắt. */
    fun chon(rongChu: Int, rongO: Int, motDong: Boolean): Pair<Cach, Float> = when {
        rongChu <= rongO || rongO <= 0 -> Cach.NGUYEN to 1f
        rongO.toFloat() / rongChu >= CO_NHO_NHAT -> Cach.CO to rongO.toFloat() / rongChu
        motDong -> Cach.CAT to CO_NHO_NHAT
        else -> Cach.NGUYEN to 1f
    }

    const val CO_NHO_NHAT = 0.88f
    /** Dài hơn chừng này là đoạn văn: để xuống dòng bình thường. */
    const val CHU_NGAN = 48
}

/** Đo một lần rồi thu bằng lớp vẽ: không dựng lại giao diện, không nháy. */
private fun Modifier.vuaO(motDong: Boolean): Modifier = layout { m, c ->
    if (!c.hasBoundedWidth) { val p = m.measure(c); return@layout layout(p.width, p.height) { p.place(0, 0) } }
    val dai = m.maxIntrinsicWidth(c.maxHeight)
    val (cach, s) = BoCuc.chon(dai, c.maxWidth, motDong)
    if (cach == BoCuc.Cach.NGUYEN) { val p = m.measure(c); return@layout layout(p.width, p.height) { p.place(0, 0) } }
    val rong = if (cach == BoCuc.Cach.CO) dai else (c.maxWidth / s).toInt()
    val p = m.measure(Constraints(minWidth = rong, maxWidth = rong, maxHeight = c.maxHeight))
    layout(c.maxWidth, ceil(p.height * s).roundToInt().coerceIn(c.minHeight, c.maxHeight)) {
        p.placeWithLayer(0, 0) { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 0f) }
    }
}

private fun Modifier.neuCan(dai: Int, xuongDong: Boolean, maxLines: Int, minLines: Int) =
    if (minLines > 1 || xuongDong || (maxLines > 1 && dai > BoCuc.CHU_NGAN)) this else vuaO(maxLines == 1)

/**
 * Chữ của toàn bộ PAOS. Cùng tên và cùng tham số với Material nên mọi màn trong gói này tự dùng, không phải sửa từng chỗ.
 * Nhãn, tên màn, chữ trên nút dài hơn ô một ít sẽ tự co cho vừa một hàng thay vì nhảy dòng hoặc bị cắt "…".
 */
@Composable
fun Text(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null, fontWeight: FontWeight? = null, fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE, minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null, style: TextStyle = androidx.compose.material3.LocalTextStyle.current,
) {
    val sach = androidx.compose.runtime.remember(text) { ChuSach.hien(text) }
    androidx.compose.material3.Text(
    sach, modifier.neuCan(sach.length, '\n' in sach, maxLines, minLines), color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign, lineHeight,
    if (maxLines == 1 && overflow == TextOverflow.Clip) TextOverflow.Ellipsis else overflow, softWrap, maxLines, minLines, onTextLayout, style,
)
}

@Composable
fun Text(
    text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null, fontWeight: FontWeight? = null, fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE, minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(), onTextLayout: (TextLayoutResult) -> Unit = {}, style: TextStyle = androidx.compose.material3.LocalTextStyle.current,
) = androidx.compose.material3.Text(
    text, modifier.neuCan(text.length, inlineContent.isNotEmpty() || '\n' in text, maxLines, minLines), color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign, lineHeight,
    if (maxLines == 1 && overflow == TextOverflow.Clip) TextOverflow.Ellipsis else overflow, softWrap, maxLines, minLines, inlineContent, onTextLayout, style,
)
