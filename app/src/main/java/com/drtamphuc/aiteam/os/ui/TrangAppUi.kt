package com.drtamphuc.aiteam.os.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.launcher.BoTrang
import com.drtamphuc.aiteam.os.launcher.CheDo
import com.drtamphuc.aiteam.os.launcher.DeviceApp
import com.drtamphuc.aiteam.os.launcher.DeviceApps
import com.drtamphuc.aiteam.os.launcher.OApp
import com.drtamphuc.aiteam.os.launcher.TrangApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class AppEntry(val label: String, @param:DrawableRes val icon: Int, val web: Boolean = false, val cho: Boolean = false, val open: () -> Unit)

/** Ứng dụng của máy đặt chung trang với ứng dụng PAOS: khoá có tiền tố này. */
private const val MAY = "m:"

/**
 * Các trang ứng dụng: vuốt ngang để đổi trang, giữ một biểu tượng để vào chế độ sắp xếp.
 * Đang sắp xếp: giữ rồi kéo để đổi chỗ, thả lên ứng dụng khác để gom nhóm, thả sát mép để sang trang bên; chạm để mở bảng chọn.
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun CacTrangApp(apps: List<AppEntry>, sap: Boolean, datSap: (Boolean) -> Unit) {
    val context = LocalContext.current
    val cot = if (isWide()) 6 else 4
    if (CheDo.doc(context)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CheDo.APP.mapNotNull { t -> apps.firstOrNull { it.label == t } }.chunked(if (isWide()) 4 else 3).forEach { hang ->
                Row(Modifier.fillMaxWidth()) { hang.forEach { a -> OBieuTuong(OApp(listOf(a.label)), mapOf(a.label to a), emptyMap(), 72.dp, Modifier.weight(1f), a.open) }
                    repeat((if (isWide()) 4 else 3) - hang.size) { Spacer(Modifier.weight(1f)) } }
            }
            TextButton({ CheDo.dat(context, false) }) { Text("Mở chế độ đầy đủ") }
        }
        return
    }
    TrangApp.nap(context)
    val theoTen = remember(apps) { apps.associateBy { it.label } }
    val coMay = TrangApp.bo.tatCa.any { it.startsWith(MAY) }
    val may by produceState(emptyMap<String, DeviceApp>(), coMay) { if (coMay) value = withContext(Dispatchers.IO) { DeviceApps.list(context).associateBy { MAY + it.key } } }
    val bo = remember(TrangApp.bo, apps) { TrangApp.bo.bu(apps.map { it.label }) }
    val pager = rememberPagerState { bo.trang.size }
    val scope = rememberCoroutineScope()
    var chon by remember { mutableStateOf<String?>(null) }
    var moNhom by remember { mutableStateOf<String?>(null) }
    var suaTrang by remember { mutableStateOf(false) }
    var themMay by remember { mutableStateOf(false) }
    fun dat(b: BoTrang) = TrangApp.dat(context, b)
    val hinhView = androidx.compose.ui.platform.LocalView.current
    fun moApp(k: String) { theoTen[k]?.open?.invoke() ?: may[k]?.let { DeviceApps.launch(context, it, hinhView, khungTrenMan(com.drtamphuc.aiteam.os.launcher.ChoHinh.cua(k))) } }
    fun hien(x: OApp) = x.copy(app = x.app.filter { it in theoTen || it in may }).takeIf { it.app.isNotEmpty() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HangTrang(bo.trang.map { it.ten }, pager.currentPage, sap, { datSap(!sap) }, { scope.launch { pager.animateScrollToPage(it) } }, if (sap && bo.trang.size < BoTrang.TOI_DA) ({ dat(bo.themTrang()); scope.launch { pager.animateScrollToPage(bo.trang.size) } }) else null)
        if (sap) Text("Giữ rồi kéo để đổi chỗ. Thả lên ứng dụng khác để gom nhóm, thả sát mép để sang trang bên. Chạm để xem thêm cách chỉnh.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalPager(pager, Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, pageSpacing = 16.dp, userScrollEnabled = true, key = { it }) { i ->
            val ds = bo.trang.getOrNull(i)?.o.orEmpty()
            LuoiKeo(i, ds, bo, ::hien, theoTen, may, cot, sap,
                moO = { x -> if (sap) chon = x.app[0] else if (x.nhom && x.app.size > 1) moNhom = x.app[0] else moApp(x.app[0]) },
                giuO = { x -> if (!sap) datSap(true); chon = x.app[0].takeIf { !sap } }, dat = ::dat)
        }
        if (sap) FlowRowNut {
            FilledTonalButton({ suaTrang = true }) { Text("Sửa trang này") }
            FilledTonalButton({ themMay = true }) { Text("Thêm ứng dụng của máy") }
            if (TrangApp.lui) TextButton({ TrangApp.hoanTac(context) }) { Text("Hoàn tác") }
            TextButton({ dat(BoTrang.MAC_DINH) }) { Text("Về mặc định") }
        }
        val an = bo.an.filter { it in theoTen }
        if (sap && an.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Đang ẩn, chạm để hiện lại", style = MaterialTheme.typography.titleSmall)
            FlowRowNut { an.forEach { k -> FilterChip(false, { dat(bo.hienLai(k)) }, { Text(k) }) } }
        }
    }
    chon?.takeIf { it in bo.tatCa }?.let { k -> BangChon(k, bo, { ten(it, may) }, { may[it] != null }, { dat(it) }, { chon = null }, { chon = null; moApp(k) }) }
    moNhom?.let { k -> bo.trang.flatMap { it.o }.firstOrNull { k in it.app }?.let { hien(it) }?.takeIf { it.nhom }?.let { x -> HopNhom(x, theoTen, may, { dat(bo.datTenNhom(k, it)) }, { moNhom = null }) { moNhom = null; moApp(it) } } }
    if (suaTrang) HopTrang(pager.currentPage.coerceAtMost(bo.trang.lastIndex), bo, { dat(it) }) { suaTrang = false }
    if (themMay) HopThemMay(bo, { dat(bo.them(it, pager.currentPage.coerceAtMost(bo.trang.lastIndex))) }) { themMay = false }
}

private fun ten(k: String, may: Map<String, DeviceApp>) = if (k.startsWith(MAY)) may[k]?.label ?: "Ứng dụng" else k

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowNut(noi: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { noi() }

/** Tên các trang: chạm để tới; trang đang mở đậm lên. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HangTrang(ds: List<String>, dang: Int, sap: Boolean, doiSap: () -> Unit, toi: (Int) -> Unit, them: (() -> Unit)?) = FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    // Thẻ tự xuống dòng, nút đứng sau thẻ cuối: không thẻ nào bị cắt hay bị nút đè.
    val giua = Modifier.align(Alignment.CenterVertically)
    ds.forEachIndexed { i, t -> FilterChip(i == dang, { toi(i) }, { Text(t, maxLines = 1) }, giua) }
    if (them != null) FilterChip(false, them, { Text("+ Trang", maxLines = 1) }, giua)
    if (sap) androidx.compose.material3.Button(doiSap, giua) { Text("Xong", maxLines = 1) } else TextButton(doiSap, giua) { Text("Sắp xếp", maxLines = 1) }
}

@Composable
private fun LuoiKeo(i: Int, ds: List<OApp>, bo: BoTrang, hien: (OApp) -> OApp?, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, cot: Int, sap: Boolean,
                    moO: (OApp) -> Unit, giuO: (OApp) -> Unit, dat: (BoTrang) -> Unit) {
    val o = ds.withIndex().mapNotNull { (n, x) -> hien(x)?.let { n to it } }
    val cho = remember(i) { mutableStateMapOf<Int, Rect>() }
    var keo by remember(ds) { mutableStateOf<Int?>(null) }
    var lech by remember(ds) { mutableStateOf(Offset.Zero) }
    val rung = LocalHapticFeedback.current
    val boMoi by rememberUpdatedState(bo); val oMoi by rememberUpdatedState(o)
    val rongMan = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    fun tha(n: Int) {
        val r = cho[n] ?: return; val tam = r.center + lech; val b = boMoi
        when {
            tam.x > rongMan - r.width * .3f -> { dat(b.chuyenO(i, n, i + 1)); return }
            tam.x < r.width * .3f && i > 0 -> { dat(b.chuyenO(i, n, i - 1)); return }
        }
        val dich = oMoi.map { it.first }.filter { it != n }.mapNotNull { m -> cho[m]?.let { m to it } }.minByOrNull { (it.second.center - tam).getDistance() } ?: return
        if ((r.center - tam).getDistance() < (dich.second.center - tam).getDistance()) return
        val x = b.trang.getOrNull(i)?.o ?: return
        // Thả gọn vào giữa ô khác: gom nhóm. Lệch sang bên: chen vào chỗ đó.
        if ((dich.second.center - tam).getDistance() < r.width * .24f) { val vao = x[dich.first].app[0]; dat(x[n].app.fold(b) { a, k -> a.gom(k, vao, x[n].ten) }) }
        else dat(b.doiCho(i, n, dich.first))
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp)) {
        if (o.isEmpty()) Text(if (sap) "Trang trống. Kéo ứng dụng từ trang khác sang, hoặc chạm một ứng dụng rồi chọn trang này." else "Trang trống. Giữ một ứng dụng để sắp xếp.",
            Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        o.chunked(cot).forEach { hang ->
            Row(Modifier.fillMaxWidth().zIndex(if (hang.any { it.first == keo }) 1f else 0f)) {
                hang.forEach { (n, x) ->
                    val dang = keo == n
                    val to by animateFloatAsState(if (dang) 1.12f else 1f, label = "nhac")
                    val nut = if (!sap) Modifier else Modifier.pointerInput(i, n, ds) {
                        detectDragGesturesAfterLongPress(onDragStart = { keo = n; lech = Offset.Zero; rung.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragCancel = { keo = null; lech = Offset.Zero }, onDragEnd = { tha(n); keo = null; lech = Offset.Zero }) { ch, d -> ch.consume(); lech += d }
                    }
                    OBieuTuong(x, theoTen, may, 60.dp, Modifier.weight(1f).zIndex(if (dang) 2f else 0f).onGloballyPositioned { if (keo == null) cho[n] = it.boundsInRoot() }.then(nut) // đo cử chỉ ngoài lớp phóng to, không thì quãng kéo bị hụt
                        .graphicsLayer { if (dang) { translationX = lech.x; translationY = lech.y }; scaleX = to; scaleY = to }, { moO(x) }, if (sap) null else ({ rung.performHapticFeedback(HapticFeedbackType.LongPress); giuO(x) }), sap)
                }
                repeat(cot - hang.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OBieuTuong(x: OApp, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, co: Dp, modifier: Modifier, mo: () -> Unit, giu: (() -> Unit)? = null, sap: Boolean = false) {
    val nhan = if (x.nhom) x.ten else ten(x.app[0], may)
    Column(modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(14.dp))
        .then(if (sap) Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)) else Modifier)
        .combinedClickable(onClick = mo, onLongClick = giu, onLongClickLabel = if (giu != null) "Sắp xếp" else null).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HinhO(x, theoTen, may, co)
        Spacer(Modifier.height(6.dp))
        Text(nhan, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Hình của một ô: một biểu tượng, hoặc bốn hình nhỏ của nhóm. */
@Composable
internal fun HinhO(x: OApp, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, co: Dp) {
        if (x.nhom && x.app.size > 1) Column(Modifier.size(co).clip(RoundedCornerShape(co * .28f)).background(MaterialTheme.colorScheme.secondaryContainer).padding(co * .1f), verticalArrangement = Arrangement.spacedBy(co * .06f)) {
            x.app.take(4).chunked(2).forEach { h -> Row(horizontalArrangement = Arrangement.spacedBy(co * .06f)) { h.forEach { HinhMot(it, theoTen, may, co * .36f) } } }
        } else HinhMot(x.app[0], theoTen, may, co)
}

@Composable
internal fun HinhMot(k: String, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, co: Dp, cho: String = k, cham: Boolean = true) {
    val a = theoTen[k]
    if (a != null) { HinhApp(a.icon, co, if (a.cho) Modifier.alpha(.45f) else Modifier); return }
    val m = may[k] ?: return
    Box(Modifier.size(co).onPlaced { com.drtamphuc.aiteam.os.launcher.ChoHinh.ghi(cho, it) }) {
        HinhMay(m, co)
        if (cham && m.pkg in com.drtamphuc.aiteam.os.launcher.ChamTin.goi) Box(Modifier.align(Alignment.TopEnd).size(co * .24f).background(Color.White, CircleShape).padding(co * .03f).background(Color(0xFFE5484D), CircleShape).semantics { contentDescription = "Có tin mới" })
    }
}

/** Ảnh biểu tượng của một ứng dụng trên máy. */
@Composable
private fun HinhMay(m: DeviceApp, co: Dp) {
    val context = LocalContext.current
    // Ảnh đã nạp sẵn thì vẽ ngay khung hình đầu, không nháy.
    com.drtamphuc.aiteam.os.launcher.KhoUngDung.anh[m.key]?.let { Image(it, null, Modifier.size(co)); return }
    val anh by produceState<android.graphics.Bitmap?>(null, m.key) { value = withContext(Dispatchers.IO) { DeviceApps.icon(context, m) } }
    anh?.let { Image(it.asImageBitmap(), null, Modifier.size(co)) } ?: Box(Modifier.size(co).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape))
}

/** Mọi cách chỉnh một ứng dụng, dùng được cả khi không kéo thả. */
@Composable
internal fun BangChon(k: String, bo: BoTrang, ten: (String) -> String, laMay: (String) -> Boolean, dat: (BoTrang) -> Unit, dong: () -> Unit, mo: () -> Unit, tuDo: Boolean = false, them: @Composable () -> Unit = {}) {
    val i = bo.trangCua(k); val o = bo.trang[i].o; val n = bo.viTri(k); val x = o[n]
    var gom by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = dong, title = { Text(if (x.nhom) x.ten else ten(k)) }, confirmButton = { TextButton(dong) { Text("Xong") } }, dismissButton = { if (!x.nhom) TextButton(mo) { Text("Mở") } }, text = {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            them()
            Text("Chuyển sang trang", style = MaterialTheme.typography.labelLarge)
            FlowRowNut {
                bo.trang.forEachIndexed { j, t -> FilterChip(j == i, { if (j != i) { dat(bo.chuyen(k, j)); dong() } }, { Text(t.ten) }) }
                if (bo.trang.size < BoTrang.TOI_DA) FilterChip(false, { dat(bo.chuyen(k, bo.trang.size)); dong() }, { Text("+ Trang mới") })
            }
            // Màn hình chính kéo thả tự do nên không cần nút đổi thứ tự.
            if (!tuDo) Text("Vị trí", style = MaterialTheme.typography.labelLarge)
            if (!tuDo) FlowRowNut {
                FilledTonalButton({ dat(bo.doiCho(i, n, n - 1)) }, enabled = n > 0) { Text("Lên trước") }
                FilledTonalButton({ dat(bo.doiCho(i, n, n + 1)) }, enabled = n < o.lastIndex) { Text("Ra sau") }
            }
            if (x.nhom) x.app.forEach { a -> TextButton({ dat(bo.tach(a)); dong() }) { Text("Đưa ${ten(a)} ra khỏi nhóm") } }
            TextButton({ gom = !gom }) { Text(if (gom) "Thôi gom" else "Gom với ứng dụng khác") }
            if (gom) FlowRowNut { o.filterIndexed { m, _ -> m != n }.forEach { y -> FilterChip(false, { dat(x.app.fold(bo) { b, a -> b.gom(a, y.app[0]) }); dong() }, { Text(if (y.nhom) y.ten else ten(y.app[0])) }) } }
            if (laMay(k)) TextButton({ dat(x.app.fold(bo) { b, a -> b.bo(a) }); dong() }) { Text(if (x.nhom) "Bỏ cả nhóm khỏi trang" else "Bỏ khỏi trang") }
            else if (k != "Cài đặt") TextButton({ dat(bo.anDi(k)); dong() }) { Text("Ẩn khỏi trang") }
        }
    })
}

@Composable
internal fun HopNhom(x: OApp, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, datTen: (String) -> Unit, dong: () -> Unit, mo: (String) -> Unit) {
    var t by remember { mutableStateOf(x.ten) }
    var sua by remember { mutableStateOf(false) } // mở nhóm là để vào ứng dụng: chạm vào tên mới hiện ô nhập, không bật bàn phím
    val xong = { if (t.isNotBlank() && t != x.ten) datTen(t); dong() }
    AlertDialog(onDismissRequest = xong, confirmButton = { TextButton(xong) { Text("Xong") } },
        title = { if (sua) OutlinedTextField(t, { t = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tên nhóm") })
            else Row(verticalAlignment = Alignment.CenterVertically) { Text(t, Modifier.weight(1f)); TextButton({ sua = true }) { Text("Đổi tên") } } },
        text = { Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            x.app.chunked(3).forEach { h -> Row(Modifier.fillMaxWidth()) { h.forEach { k -> OBieuTuong(OApp(listOf(k)), theoTen, may, 56.dp, Modifier.weight(1f), { mo(k) }) }; repeat(3 - h.size) { Spacer(Modifier.weight(1f)) } } }
        } })
}

@Composable
internal fun HopTrang(i: Int, bo: BoTrang, dat: (BoTrang) -> Unit, dong: () -> Unit) {
    var t by rememberSaveable { mutableStateOf(bo.trang[i].ten) }
    AlertDialog(onDismissRequest = dong, title = { Text("Trang ${i + 1}") }, confirmButton = { TextButton({ dat(bo.doiTen(i, t)); dong() }) { Text("Lưu") } }, dismissButton = { TextButton(dong) { Text("Huỷ") } }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(t, { t = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tên trang") })
            FlowRowNut {
                FilledTonalButton({ dat(bo.doiTen(i, t).doiTrang(i, -1)); dong() }, enabled = i > 0) { Text("Đưa trang lên trước") }
                FilledTonalButton({ dat(bo.doiTen(i, t).doiTrang(i, 1)); dong() }, enabled = i < bo.trang.lastIndex) { Text("Đưa trang ra sau") }
            }
            if (bo.trang.size > 1) TextButton({ dat(bo.botTrang(i)); dong() }) { Text("Bớt trang này, dồn ứng dụng sang trang bên", color = MaterialTheme.colorScheme.error) }
        }
    })
}

@Composable
internal fun HopThemMay(bo: BoTrang, them: (String) -> Unit, dong: () -> Unit) {
    val context = LocalContext.current
    var q by remember { mutableStateOf("") }
    val ds by produceState<List<DeviceApp>?>(null) { value = withContext(Dispatchers.IO) { DeviceApps.list(context) } }
    AlertDialog(onDismissRequest = dong, title = { Text("Thêm ứng dụng của máy") }, confirmButton = { TextButton(dong) { Text("Xong") } }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Tìm tên ứng dụng") })
            val key = SkillFold.fold(q.trim().lowercase())
            val hien = ds.orEmpty().filter { (MAY + it.key) !in bo.tatCa && (key.isEmpty() || SkillFold.fold(it.label.lowercase()).contains(key)) }
            if (ds == null) Text("Đang đọc danh sách ứng dụng…") else if (hien.isEmpty()) Text("Không thấy ứng dụng nào.")
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 340.dp)) {
                items(hien.size, key = { hien[it].key }) { n -> val a = hien[n]
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HinhMot(MAY + a.key, emptyMap(), mapOf(MAY + a.key to a), 36.dp)
                        Text(a.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TextButton({ them(MAY + a.key) }) { Text("Thêm") }
                    } }
            }
        }
    })
}
