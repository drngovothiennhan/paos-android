package com.drtamphuc.aiteam.os.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.launcher.NenMan
import kotlinx.coroutines.launch

/** Màu chữ trên thẻ: thẻ còn đặc thì theo thẻ; thẻ gần trong thì theo hình nền phía sau, để lúc nào cũng đọc được. */
@Composable
internal fun ChuTrenThe(chuNen: Color, noi: @Composable () -> Unit) {
    val m = MaterialTheme.colorScheme
    if (NenMan.trong < NenMan.NGUONG_CHU) CompositionLocalProvider(LocalContentColor provides m.onSurface, content = noi)
    else MaterialTheme(m.copy(onSurface = chuNen, onSurfaceVariant = chuNen.copy(alpha = .82f)), MaterialTheme.shapes, MaterialTheme.typography) { CompositionLocalProvider(LocalContentColor provides chuNen, content = noi) }
}

/** Đang nằm trên hình nền của màn hình chính: thẻ phải trong theo mức đã chọn, không trải mảng nền riêng. */
internal val LocalNenXuyen = androidx.compose.runtime.compositionLocalOf { false }

/** Trang Hôm nay đặt thẳng trên hình nền. [chu] là màu chữ đọc được trên hình. */
@Composable
internal fun TrangXuyen(chu: Color, noi: @Composable () -> Unit) {
    val nen = MaterialTheme.colorScheme.background; val t = NenMan.trongTrang
    Box(Modifier.fillMaxSize().background(nen.copy(alpha = 1f - t / 100f))) {
        CompositionLocalProvider(LocalNenXuyen provides (t > 0), LocalChuNen provides chu, LocalContentColor provides if (t >= 50) chu else MaterialTheme.colorScheme.onBackground, content = noi)
    }
}

/** Nền kính của widget và thanh dưới: phần hình nền ngay phía sau được làm mờ, rồi phủ [mau] lên. Hình mờ tính sẵn một lần nên vuốt trang không phải tính lại. */
@Composable
internal fun Modifier.nenKinh(mau: Color): Modifier {
    val b = NenMan.hinhMo ?: return background(mau)
    var cho by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val cua = androidx.compose.ui.platform.LocalView.current.rootView; val toi = NenMan.toi
    return onGloballyPositioned { cho = it.positionInWindow() }.drawBehind {
        val r = NenMan.cat(b.width, b.height, cua.width, cua.height)
        drawImage(b, androidx.compose.ui.unit.IntOffset(r.left, r.top), androidx.compose.ui.unit.IntSize(r.width(), r.height()), androidx.compose.ui.unit.IntOffset(-cho.x.toInt(), -cho.y.toInt()), androidx.compose.ui.unit.IntSize(cua.width, cua.height))
        if (toi > 0) drawRect(Color.Black.copy(alpha = toi / 100f))
        drawRect(mau)
    }
}

/** Bảng chỉnh nằm dưới màn hình, không che phần trên: kéo tới đâu thấy thay đổi tới đó. */
@Composable
internal fun BangNen(modifier: Modifier = Modifier, dong: () -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var loi by remember { mutableStateOf(false) }
    val chon = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) scope.launch { loi = !NenMan.chonAnh(c, u) } }
    BackHandler { dong() }
    Column(modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = .97f)).clickable(enabled = false) {}.heightIn(max = 440.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Text("Hình nền", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ONen("Ảnh của tôi", NenMan.kieu == NenMan.ANH, { chon.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Box(Modifier.size(58.dp, 88.dp).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) { Lu(R.drawable.lu_plus, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                }
                ONen("Của máy", NenMan.kieu == NenMan.CUA_MAY, { NenMan.datKieu(c, NenMan.CUA_MAY) }) {
                    Box(Modifier.size(58.dp, 88.dp).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { Lu(R.drawable.lu_smartphone, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                NenMan.SAN.forEach { s ->
                    val h = remember(s.ma) { NenMan.ve(s, 58, 88).asImageBitmap() }
                    ONen(s.ten, NenMan.kieu == s.ma, { NenMan.datKieu(c, s.ma) }) { Image(h, null, Modifier.size(58.dp, 88.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                }
            }
            if (loi) Text("Em chưa mở được ảnh này, bạn thử ảnh khác nhé.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (NenMan.kieu != NenMan.CUA_MAY || NenMan.mayMoDuoc(c)) ThanhKeo("Độ mờ hình nền", NenMan.mo, 100) { NenMan.datMo(c, it) }
            ThanhKeo("Độ tối hình nền", NenMan.toi, 70) { NenMan.datToi(c, it) }
            ThanhKeo("Widget trong suốt", NenMan.trong, 90, NenMan::xemTrong) { NenMan.datTrong(c, it) }
            ThanhKeo("Trang Hôm nay trong suốt", NenMan.trongTrang, 100, NenMan::xemTrang) { NenMan.datTrongTrang(c, it) }
            ThanhKeo("Thanh dưới trong suốt", NenMan.trongDuoi, 100, NenMan::xemDuoi) { NenMan.datTrongDuoi(c, it) }
            if (NenMan.kieu != NenMan.CUA_MAY) ThanhKeo("Kính mờ sau widget và thanh dưới", NenMan.kinh, 100) { NenMan.datKinh(c, it) }
            else Text("Muốn có kính mờ sau widget, chọn Ảnh của tôi hoặc một hình có sẵn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton({ NenMan.macDinh(c) }) { Text("Về ban đầu") }; TextButton(dong) { Text("Xong") } }
        }
    }
}

@Composable
private fun ONen(ten: String, dang: Boolean, chon: () -> Unit, hinh: @Composable () -> Unit) = Column(Modifier.widthIn(min = 66.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Chọn $ten", onClick = chon).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.border(if (dang) 3.dp else 1.dp, if (dang) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))) { hinh() }
    Text(ten, Modifier.padding(top = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = if (dang) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

/** Kéo thì thấy số chạy ngay; hình chỉ tính lại khi buông tay cho mượt. Mục nào nhẹ thì [xem] đổi luôn theo ngón tay. */
@Composable
private fun ThanhKeo(ten: String, v: Int, tran: Int, xem: (Int) -> Unit = {}, dat: (Int) -> Unit) {
    var tam by remember(v) { mutableStateOf(v.toFloat()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(ten, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); Text("${tam.toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    Slider(tam, { tam = it; xem(it.toInt()) }, Modifier.fillMaxWidth().semantics { contentDescription = ten }, valueRange = 0f..tran.toFloat(), onValueChangeFinished = { dat(tam.toInt()) })
}

/** Áp hình nền vào cửa sổ mỗi khi người dùng đổi. */
@Composable
internal fun ApNen() {
    val a = LocalContext.current.let { c -> generateSequence(c) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<android.app.Activity>().firstOrNull() } ?: return
    NenMan.nap(a); val cauHinh = androidx.compose.ui.platform.LocalConfiguration.current
    LaunchedEffect(NenMan.kieu, NenMan.mo, NenMan.toi, NenMan.kinh, cauHinh.orientation, cauHinh.screenWidthDp) { NenMan.apDung(a) }
}
