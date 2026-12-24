package com.drtamphuc.aiteam.os.ui

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Cảnh trời chuyển động bấy lâu mỗi lần mở màn rồi đứng yên. */
private const val DONG_MS = 25_000L

/** Vẽ cảnh trời chuyển động (hoặc đứng yên khi người dùng tắt chuyển động). */
@Composable
fun NenTroiVe(canh: Canh, modifier: Modifier = Modifier, goc: Float = 28f, dong: Boolean = LocalAnimations.current, veMat: Boolean = true) {
    var t by remember { mutableFloatStateOf(3.7f) }
    val vong = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    if (dong && !canh.phang) LaunchedEffect(Unit) {
        // Động lúc vừa mở màn, sau đó đứng yên: để máy trên bàn cả buổi không tốn pin.
        vong.repeatOnLifecycle(Lifecycle.State.RESUMED) { val goc0 = t; nhipVe(45, DONG_MS) { t = goc0 + it / 1000f } }
    }
    Canvas(modifier) {
        val d = density
        drawIntoCanvas {
            val c = it.nativeCanvas
            NenTroi.veNen(c, size.width, size.height, canh, t, d, veMat)
            // Tuyết và lá rơi chậm hơn mưa.
            NenTroi.veHat(c, size.width, size.height, canh, if (canh.tuyet || canh.la) t * 0.14f else if (canh.bui > 0) t * 0.3f else t, d)
            NenTroi.veKinh(c, size.width, size.height, goc * d, d)
        }
    }
}

/** Thẻ kính trên nền trời: chữ bên trong màu trắng. */
@Composable
fun TheKinh(canh: Canh, modifier: Modifier = Modifier, veMat: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.clip(RoundedCornerShape(28.dp))) {
        NenTroiVe(canh, Modifier.matchParentSize(), veMat = veMat)
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) { content() }
    }
}

/** Màu kính của thẻ khi trang có nền trời, null khi nền phẳng. Không đổi màu chung của app: thực đơn và hộp thoại nổi phải đặc, trong là chữ phía sau lộ lên. */
val LocalKinh = androidx.compose.runtime.staticCompositionLocalOf<Color?> { null }

/** Nền cả trang lấy màu từ cảnh, và đổi các thẻ thành kính mờ để nhìn thấy nền phía sau. */
@Composable
fun TrangKinh(canh: Canh, content: @Composable () -> Unit) {
    if (canh.phang || LocalNenXuyen.current) { content(); return }
    val goc = MaterialTheme.colorScheme
    val toi = goc.background.luminance() < 0.5f
    val nen = goc.background
    val tren = lerp(Color(canh.mau[canh.mau.size - 1]), nen, if (toi) 0.62f else 0.60f)
    val giua = lerp(Color(canh.mau[1 % canh.mau.size]), nen, if (toi) 0.75f else 0.82f)
    val kinh = if (toi) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.66f)
    MaterialTheme(
        colorScheme = goc.copy(
            outlineVariant = Color.White.copy(alpha = if (toi) 0.16f else 0.85f),
        ),
        typography = MaterialTheme.typography, shapes = MaterialTheme.shapes,
    ) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.verticalGradient(0f to tren, 0.40f to giua, 0.72f to nen, 1f to nen))
                fun khoi(x: Float, y: Float, bk: Float, mau: Int) = drawCircle(
                    Brush.radialGradient(listOf(Color(mau).copy(alpha = if (toi) 0.20f else 0.34f), Color.Transparent), Offset(x, y), bk), bk, Offset(x, y),
                )
                khoi(size.width * 0.92f, size.height * 0.40f, size.width * 0.75f, canh.khoi[1])
                khoi(size.width * 0.05f, size.height * 0.52f, size.width * 0.75f, canh.khoi[0])
            },
        ) { CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides goc.onBackground, LocalKinh provides kinh) { content() } }
    }
}

/** Hộp chọn kiểu nền: mỗi kiểu có ảnh xem trước thật. */
@Composable
fun ChonNenDialog(troi: Troi, onDong: () -> Unit) {
    val context = LocalContext.current
    val gio = java.time.LocalTime.now().hour
    val mauChinh = MaterialTheme.colorScheme.primary
    AlertDialog(
        onDismissRequest = onDong,
        confirmButton = { TextButton(onDong) { Text("Xong") } },
        title = { Text("Kiểu nền") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KieuNen.entries.chunked(2).forEach { hang ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        hang.forEach { k ->
                            val chon = Look.nen == k
                            val canh = NenTroi.canh(k, troi, gio, argb(mauChinh))
                            Box(
                                Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(20.dp)).clickable { Look.pick(context, k) }
                                    .border(BorderStroke(if (chon) 3.dp else 0.dp, if (chon) mauChinh else Color.Transparent), RoundedCornerShape(20.dp)),
                            ) {
                                NenTroiVe(canh, Modifier.matchParentSize(), goc = 20f, dong = false)
                                Text(
                                    (if (chon) "✓ " else "") + k.label, Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(10.dp),
                                    color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                        if (hang.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text(KieuNen.of(Look.nen.id).note, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall)
                CongTacHieuUng("Hiệu ứng trong app", "Nền trời và robot chuyển động. Tắt nếu máy chậm hoặc muốn tiết kiệm pin.", Look.hieuUngApp) { Look.datHieuUngApp(context, it) }
            }
        },
    )
}

@Composable
private fun CongTacHieuUng(ten: String, moTa: String, bat: Boolean, doi: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { doi(!bat) }.padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(ten, style = MaterialTheme.typography.titleSmall)
            Text(moTa, style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.Switch(checked = bat, onCheckedChange = doi, modifier = Modifier.nhan(ten))
    }
}

private fun argb(c: Color): Int = android.graphics.Color.argb((c.alpha * 255).toInt(), (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())

/** Mặt trời / mặt trăng đặt trong bố cục (ô riêng cạnh chữ) để chữ không đè lên; đứng yên khi tắt chuyển động. */
@Composable
fun MatTroiTrang(canh: Canh, modifier: Modifier = Modifier, dong: Boolean = LocalAnimations.current) {
    if (canh.phang || !(canh.trang || canh.matTroi)) return
    var t by remember { mutableFloatStateOf(3.7f) }
    val vong = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    if (dong && canh.matTroi) LaunchedEffect(Unit) {
        vong.repeatOnLifecycle(Lifecycle.State.RESUMED) { val goc0 = t; nhipVe(90, DONG_MS) { t = goc0 + it / 1000f } }
    }
    Canvas(modifier) {
        drawIntoCanvas { NenTroi.veMat(it.nativeCanvas, size.width / 2, size.height / 2, canh, t, density, quang = size.minDimension / 2) }
    }
}
