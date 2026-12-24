package com.drtamphuc.aiteam.os.ui.note

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.note.But
import com.drtamphuc.aiteam.os.note.CongCu
import com.drtamphuc.aiteam.os.note.KieuTay
import com.drtamphuc.aiteam.os.note.Net
import com.drtamphuc.aiteam.os.note.SoGhi
import com.drtamphuc.aiteam.os.note.VeTrang
import com.drtamphuc.aiteam.os.ui.Lu
import com.drtamphuc.aiteam.os.ui.Text
import kotlin.math.sin

internal fun hinh(cc: CongCu) = when (cc) { CongCu.CHU -> R.drawable.nt_chu; CongCu.BUT -> R.drawable.nt_but; CongCu.SANG -> R.drawable.nt_sang; CongCu.TAY -> R.drawable.nt_tay; CongCu.CHON -> R.drawable.nt_chon; CongCu.HINH -> R.drawable.nt_hinh; CongCu.XEM -> R.drawable.nt_trang }

@Composable
internal fun NutHinh(id: Int, ten: String, chon: Boolean = false, bat: Boolean = true, mau: Color? = null, lam: () -> Unit) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (chon) MaterialTheme.colorScheme.primaryContainer else Color.Transparent).clickable(enabled = bat, onClick = lam)
        .alpha(if (bat) 1f else 0.35f).semantics { contentDescription = ten; selected = chon }, contentAlignment = Alignment.Center) {
        Lu(id, Modifier.size(23.dp), tint = if (chon) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
        if (mau != null) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(16.dp, 4.dp).clip(CircleShape).background(Color(mau.value)).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
    }
}

/** Thanh công cụ dưới đáy. Chạm công cụ đang dùng lần nữa thì mở tuỳ chỉnh của nó. */
@Composable
internal fun ThanhBut(s: SoGhi, mo: CongCu?, datMo: (CongCu?) -> Unit, coChu: Boolean, daDoi: () -> Unit, tren: Boolean = false, duoi: @Composable () -> Unit = {}) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp, shape = if (tren) RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp) else RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp), modifier = Modifier.fillMaxWidth()) {
        Column {
            if (!tren && mo != null && mo == s.cc) TuyChinh(s, mo) { datMo(null) }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                listOfNotNull(CongCu.CHU.takeIf { coChu }, CongCu.BUT, CongCu.SANG, CongCu.TAY, CongCu.CHON).forEach { c ->
                    NutHinh(hinh(c), c.ten, s.cc == c, mau = when (c) { CongCu.BUT -> Color(s.mauBut.getValue(s.but)); CongCu.SANG -> Color(s.mauBut.getValue(s.butSang)); else -> null }) {
                        if (s.cc == c && c != CongCu.CHU) datMo(if (mo == c) null else c) else { daDoi(); s.boChon(); s.cc = c; datMo(null) }
                    }
                }
                Box(Modifier.padding(horizontal = 4.dp).size(1.dp, 26.dp).background(MaterialTheme.colorScheme.outlineVariant))
                NutHinh(R.drawable.nt_lui, "Hoàn tác", bat = s.luiDuoc) { daDoi(); s.hoanTac() }
                NutHinh(R.drawable.nt_toi, "Làm lại", bat = s.toiDuoc) { daDoi(); s.lamLai() }
                duoi()
            }
            if (tren && mo != null && mo == s.cc) TuyChinh(s, mo) { datMo(null) }
        }
    }
}

@Composable
internal fun OMau(m: Int, chon: Boolean, co: Int = 34, lam: () -> Unit) {
    Box(Modifier.size(co.dp).clip(CircleShape).border(if (chon) 3.dp else 1.dp, if (chon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(if (chon) 5.dp else 1.dp)
        .clip(CircleShape).background(Color(m)).clickable(onClick = lam).semantics { contentDescription = "Màu"; selected = chon })
}

/** Màu tự chọn: sắc, đậm nhạt, sáng tối. */
@Composable
internal fun MauRieng(dang: Int, chon: (Int) -> Unit) {
    var mo by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Box(Modifier.size(34.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))).clickable { mo = true }.semantics { contentDescription = "Màu tự chọn" })
    if (!mo) return
    val g = androidx.compose.runtime.remember { FloatArray(3).also { android.graphics.Color.colorToHSV(dang, it) } }
    var h by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(g[0]) }; var sa by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(g[1]) }; var v by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(g[2]) }
    val m = android.graphics.Color.HSVToColor(floatArrayOf(h, sa, v))
    androidx.compose.material3.AlertDialog({ mo = false }, title = { Text("Màu tự chọn") }, text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(m)))
        Text("Sắc màu"); Slider(h, { h = it }, Modifier.semantics { contentDescription = "Sắc màu" }, valueRange = 0f..359f); Text("Đậm nhạt"); Slider(sa, { sa = it }, Modifier.semantics { contentDescription = "Đậm nhạt" }); Text("Sáng tối"); Slider(v, { v = it }, Modifier.semantics { contentDescription = "Sáng tối" })
    } }, confirmButton = { TextButton({ chon(m); mo = false }) { Text("Dùng") } }, dismissButton = { TextButton({ mo = false }) { Text("Huỷ") } })
}

/** Nét mẫu vẽ bằng đúng bộ vẽ thật, nên thấy sao viết ra vậy. */
@Composable
internal fun NetMau(b: But, mau: Int, day: Float, modifier: Modifier) = Canvas(modifier) {
    val k = 0.5f * density; val w = size.width / k; val h = size.height / k; val n = 40
    val d = FloatArray(n * 2) { val t = (it / 2) / (n - 1f); if (it % 2 == 0) 14f + (w - 28f) * t else h / 2 - sin(t * 6.28f) * h * 0.24f }
    drawIntoCanvas { c -> c.nativeCanvas.save(); c.nativeCanvas.scale(k, k); VeTrang.net(c.nativeCanvas, Net("", b, mau, day, d)); c.nativeCanvas.restore() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TuyChinh(s: SoGhi, cc: CongCu, dong: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (cc) {
            CongCu.BUT, CongCu.SANG -> {
                val sang = cc == CongCu.SANG; val b = if (sang) s.butSang else s.but; val mau = s.mauBut.getValue(b); val day = s.dayBut.getValue(b)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    But.entries.filter { it.sang == sang }.forEach { x ->
                        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(if (x == b) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).clickable { if (sang) s.butSang = x else s.but = x }.padding(8.dp).semantics { selected = x == b }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White)) { NetMau(x, s.mauBut.getValue(x), s.dayBut.getValue(x), Modifier.size(78.dp, 34.dp)) }
                            Text(x.ten, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Độ dày", style = MaterialTheme.typography.labelLarge)
                    Slider(day, { s.dayBut[b] = it }, Modifier.weight(1f).semantics { contentDescription = "Độ dày" }, valueRange = if (sang) 8f..60f else 1.5f..(if (b == But.CO || b == But.THU_PHAP) 40f else 16f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { (if (sang) SoGhi.MAU_SANG else SoGhi.MAU).forEach { m -> OMau(m, m == mau) { s.mauBut[b] = m } }; MauRieng(mau) { s.mauBut[b] = it } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sang) FilterChip(s.netThang, { s.netThang = !s.netThang }, label = { Text("Kẻ thẳng") }) else FilterChip(s.nanHinh, { s.nanHinh = !s.nanHinh }, label = { Text("Giữ bút để thành hình") })
                    FilterChip(s.chiBut, { s.chiBut = !s.chiBut }, label = { Text("Bút viết, ngón tay cuộn") })
                    s.yeuThich.filter { it.first.sang == sang }.forEach { (x, m, d) -> Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)).clickable { if (sang) s.butSang = x else s.but = x; s.mauBut[x] = m; s.dayBut[x] = d }.semantics { contentDescription = "Bút đã lưu ${x.ten}" }) { NetMau(x, m, d, Modifier.size(52.dp, 32.dp)) } }
                    val co = Triple(b, mau, day) in s.yeuThich
                    TextButton({ if (co) s.yeuThich.remove(Triple(b, mau, day)) else s.yeuThich.add(Triple(b, mau, day)) }) { Text(if (co) "Bỏ lưu bút" else "Lưu bút này") }
                }
            }
            CongCu.TAY -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { KieuTay.entries.forEach { k -> FilterChip(s.kieuTay == k, { s.kieuTay = k }, label = { Text(k.ten) }) } }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Text("Cỡ tẩy", style = MaterialTheme.typography.labelLarge); Slider(s.coTay, { s.coTay = it }, Modifier.weight(1f).semantics { contentDescription = "Cỡ tẩy" }, valueRange = 8f..90f) }
                HangBat("Chỉ tẩy dạ quang", s.chiSang) { s.chiSang = it }
            }
            CongCu.CHON -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(!s.chonKhung, { s.chonKhung = false }, label = { Text("Khoanh tự do") }); FilterChip(s.chonKhung, { s.chonKhung = true }, label = { Text("Khung chữ nhật") }) }
                HangBat("Lấy cả phần chỉ chạm một ít", s.motPhan) { s.motPhan = it }
            }
            else -> {}
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

@Composable
internal fun HangBat(ten: String, bat: Boolean, dat: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().widthIn(max = 480.dp).clickable { dat(!bat) }, verticalAlignment = Alignment.CenterVertically) {
    Text(ten, Modifier.weight(1f)); Switch(bat, dat, Modifier.semantics { contentDescription = ten })
}
