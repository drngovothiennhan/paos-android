package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Lunar
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.launcher.BoTrang
import com.drtamphuc.aiteam.os.launcher.CellO
import com.drtamphuc.aiteam.os.launcher.DeviceApp
import com.drtamphuc.aiteam.os.launcher.DeviceApps
import com.drtamphuc.aiteam.os.launcher.GestureBar
import com.drtamphuc.aiteam.os.launcher.KhoUngDung
import com.drtamphuc.aiteam.os.launcher.LuoiMan
import com.drtamphuc.aiteam.os.launcher.ManChinh
import com.drtamphuc.aiteam.os.launcher.OApp
import com.drtamphuc.aiteam.os.launcher.WidgetPaos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private fun bong(chu: Color) = TextStyle(shadow = if (chu == Color.White) Shadow(Color.Black.copy(alpha = .55f), Offset(0f, 1.5f), 5f) else null)

/**
 * Màn hình chính khi PAOS làm launcher: trang "Hôm nay" bên trái, các trang ứng dụng và widget, hàng dưới cùng,
 * ngăn ứng dụng đi theo ngón tay. Mọi chuyển động chỉ đổi lớp vẽ (graphicsLayer/offset), không dựng lại giao diện khi đang vuốt.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ManHinhChinh(repository: Repository, go: (Screen) -> Unit, apps: List<AppEntry>, homNay: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ManChinh.nap(context)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scope.launch { KhoUngDung.nap(context); KhoUngDung.ds?.let { ManChinh.dungLanDau(context, it) } } }
    val theoTen = remember(apps) { apps.associateBy { it.label } }
    val may = remember(KhoUngDung.ds) { KhoUngDung.ds.orEmpty().associateBy { ManChinh.MAY + it.key } }
    ApNen()
    val chu = remember(com.drtamphuc.aiteam.os.launcher.NenMan.phienBan) { if (com.drtamphuc.aiteam.os.launcher.NenMan.chuToi(context)) Color(0xFF14201C) else Color.White }
    val rung = LocalHapticFeedback.current
    val mo = remember { Animatable(0f) }
    var san by remember { mutableStateOf(false) } // ngăn ứng dụng dựng sẵn sau khi màn chính đã hiện
    LaunchedEffect(Unit) { delay(500); san = true }
    var menu by remember { mutableStateOf<String?>(null) }
    var moNhom by remember { mutableStateOf<String?>(null) }
    var chinh by remember { mutableStateOf<Int?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cao = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val rong = maxWidth >= 600.dp
        val cot = if (maxWidth >= 840.dp) 8 else if (rong) 6 else 4
        val coChu = LocalDensity.current.fontScale
        val hang = ((maxHeight - 150.dp) / (92.dp + 14.dp * coChu)).toInt().coerceIn(3, 7)
        val keo = remember { KeoMan() }
        var chinhCo by remember { mutableStateOf<String?>(null) }
        // Kéo quá trang cuối thì có sẵn một trang trống; không thả vào đó thì trang này tự mất.
        val bo = remember(ManChinh.bo, cot, hang, keo.trangTam) { LuoiMan.don(ManChinh.bo, cot, hang, ManChinh::co).let { if (keo.trangTam) it.themTrang() else it } }
        // Ghi ở lần dựng đầu, hoặc khi trang không phải dồn sang trang khác: xoay máy không làm xáo bố cục.
        LaunchedEffect(bo) { val cu = ManChinh.bo; val moiDung = cu.trang.all { t -> t.o.all { it.cho.isEmpty() } }; if (!keo.trangTam && bo != cu && (moiDung || bo.trang.map { t -> t.o.map { it.app } } == cu.trang.map { t -> t.o.map { it.app } })) ManChinh.dat(context, bo) }
        val pager = rememberPagerState(1) { bo.trang.size + 1 }
        fun ve(dich: Float, v: Float = 0f) = scope.launch { mo.animateTo(dich, spring(.92f, 420f), v) }
        LaunchedEffect(ManChinh.veNha) { if (ManChinh.veNha > 0) { ve(0f); menu = null; moNhom = null; chinh = null; chinhCo = null; pager.animateScrollToPage(1) } }
        LaunchedEffect(com.drtamphuc.aiteam.os.launcher.NenMan.moBang) { if (com.drtamphuc.aiteam.os.launcher.NenMan.moBang) { ve(0f); chinh = null } }
        BackHandler(mo.targetValue > 0f) { ve(0f) }
        BackHandler(mo.targetValue == 0f && pager.currentPage != 1) { scope.launch { pager.animateScrollToPage(1) } }
        fun dat(b: BoTrang) = ManChinh.dat(context, b)
        BackHandler(chinhCo != null) { chinhCo = null }
        val boNay by rememberUpdatedState(bo); val rongMan = maxWidth; val caoMan = maxHeight - 150.dp
        DieuKhienKeo(keo, bo, cot, hang, pager, { laWidget(it) }, rung) { boNay }
        val hinhView = androidx.compose.ui.platform.LocalView.current
        fun moApp(k: String, cho: String = k) { theoTen[k]?.open?.invoke() ?: may[k]?.let { DeviceApps.launch(context, it, hinhView, khungTrenMan(com.drtamphuc.aiteam.os.launcher.ChoHinh.cua(cho))) } }

        var xuong by remember { mutableStateOf(0f) }
        val keoDoc = rememberDraggableState { d ->
            if (mo.value == 0f && (d > 0 || xuong > 0)) xuong = (xuong + d).coerceAtLeast(0f)
            else scope.launch { mo.snapTo((mo.value - d / (cao * .7f)).coerceIn(0f, 1f)) }
        }
        val nguong = with(LocalDensity.current) { 70.dp.toPx() }
        Column(
            Modifier.fillMaxSize()
                .graphicsLayer { val m = mo.value; val s = 1f - .07f * m; scaleX = s; scaleY = s; alpha = (1f - m * 1.6f).coerceIn(0f, 1f) }
                .draggable(keoDoc, Orientation.Vertical, onDragStopped = { v ->
                    if (xuong > nguong) { xuong = 0f; if (!GestureBar.openNotifications(context)) go(Screen.INBOX) }
                    else { xuong = 0f; ve(if (v < -900f) 1f else if (v > 900f) 0f else if (mo.value > .3f) 1f else 0f, -v / (cao * .7f)) }
                }),
        ) {
            // Đang kéo thì giữ sống mọi trang: ngón tay vẫn thuộc trang cũ dù đã lật sang trang khác.
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { keo.vung = it.boundsInRoot() }, beyondBoundsPageCount = if (keo.k != null) bo.trang.size else 1, key = { it }, userScrollEnabled = keo.k == null && chinhCo == null) { p ->
                if (p == 0) TrangXuyen(chu, homNay)
                else TrangLuoi(p - 1, bo, cot, hang, theoTen, may, chu, repository, go, keo, chinhCo,
                    moO = { x -> if (x.nhom && x.app.size > 1) moNhom = x.app[0] else moApp(x.app[0]) },
                    giuO = { if (laWidget(it)) chinhCo = it else menu = it }, thoiChinh = { chinhCo = null },
                    giuTrong = { rung.performHapticFeedback(HapticFeedbackType.LongPress); chinh = p - 1 },
                    dat = ::dat)
            }
            ChamTrang(pager, chu)
            if (!com.drtamphuc.aiteam.os.launcher.NenMan.moBang) HangDuoi(ManChinh.dock.filter { it in theoTen || it in may }, theoTen, may, keo, { moApp(it, "d:$it") }) { menu = it }
        }
        LopKeo(keo, chu) { k -> if (laWidget(k)) androidx.compose.runtime.CompositionLocalProvider(LocalChuNen provides chu) { OWidget(k, repository, go, chu) } else ODung(keo.x, theoTen, may, if (keo.gomVao != null) Color.Transparent else chu) {} }
        chinhCo?.let { k -> ThanhChinhCo(if (keo.hetCho) "Hết chỗ, dời bớt ô khác" else tenO(k, may), { keo.boO(context, k, false); chinhCo = null }) { chinhCo = null } }
        if (san) NganKeo(mo.let { a -> { a.value } }, cao, { d -> scope.launch { mo.snapTo((mo.value - d / (cao * .7f)).coerceIn(0f, 1f)) } }) { v ->
            ve(if (v > 900f) 0f else if (v < -900f) 1f else if (mo.value > .7f) 1f else 0f, -v / (cao * .7f))
        }

        if (com.drtamphuc.aiteam.os.launcher.NenMan.moBang) BangNen(Modifier.align(Alignment.BottomCenter)) { com.drtamphuc.aiteam.os.launcher.NenMan.moBang = false }
        menu?.let { k -> MenuO(k, bo, theoTen, may, ::dat, { menu = null }) { menu = null; moApp(k) } }
        moNhom?.let { k -> bo.trang.flatMap { it.o }.firstOrNull { k in it.app }?.takeIf { it.nhom }?.let { x ->
            HopNhom(x, theoTen, may, { dat(bo.datTenNhom(k, it)) }, { moNhom = null }) { moNhom = null; moApp(it) } } }
        chinh?.let { i -> HopChinhMan(i.coerceIn(0, bo.trang.lastIndex), bo, ::dat, { id, n ->
            // Cỡ ban đầu theo đúng cỡ ứng dụng đó khai báo, rồi mở khung để chỉnh tiếp.
            val k = "w:$id"; val m = context.resources.displayMetrics.density; val f = runCatching { HomeWidgets.manager(context).getAppWidgetInfo(id) }.getOrNull()
            val r = f?.let { kotlin.math.ceil(it.minWidth / m / (rongMan.value / cot)).toInt() } ?: 4; val c = f?.let { kotlin.math.ceil(it.minHeight / m / (caoMan.value / hang)).toInt() } ?: 2
            dat(ManChinh.bo.them(k, n).datCo(k, cot, r.coerceIn(1, cot), c.coerceIn(1, hang))); chinhCo = k
        }, { n -> scope.launch {
            // Trang vừa thêm chưa kịp vào bộ lật trang: chờ có đủ trang rồi mới lật, không thì đứng nguyên chỗ cũ.
            kotlinx.coroutines.withTimeoutOrNull(800) { while (pager.pageCount < n + 2) kotlinx.coroutines.delay(16) }
            pager.animateScrollToPage(n + 1)
        } }) { chinh = null } }
    }
}

/** Dấu chấm trang; đọc vị trí ở riêng đây để lật trang không kéo cả màn dựng lại. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ChamTrang(pager: PagerState, chu: Color) = Row(
    Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics { contentDescription = "Trang ${pager.currentPage} trong ${pager.pageCount - 1}" },
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
) {
    repeat(pager.pageCount) { i ->
        Box(Modifier.size(6.dp).graphicsLayer {
            val gan = (1f - kotlin.math.abs(pager.currentPage + pager.currentPageOffsetFraction - i)).coerceIn(0f, 1f)
            alpha = .4f + .6f * gan; scaleX = 1f + gan * .5f; scaleY = scaleX
        }.background(chu, CircleShape))
    }
}

@Composable
private fun HangDuoi(ds: List<String>, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, keo: KeoMan, mo: (String) -> Unit, giu: (String) -> Unit) {
    val dang = keo.k
    if (ds.isEmpty() && dang == null) return
    val hien = (if (dang != null) ds - dang else ds).let { l -> if (keo.vaoDock >= 0) l.toMutableList().apply { add(keo.vaoDock.coerceAtMost(l.size), "") } else l }
    var cho by remember { mutableStateOf<String?>(null) }; var goc by remember { mutableStateOf(Offset.Zero) }
    val oRong = with(LocalDensity.current) { 74.dp.toPx() }
    Row(Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .nenKinh(MaterialTheme.colorScheme.surface.copy(alpha = 1f - com.drtamphuc.aiteam.os.launcher.NenMan.trongDuoi / 100f))
        .onGloballyPositioned { keo.dock = it.boundsInRoot(); goc = it.positionInRoot() }
        .giuKeo(ds.hashCode(), { p -> cho = ds.getOrNull((p.x / (keo.dock.width / ds.size.coerceAtLeast(1))).toInt()); cho != null },
            { p -> cho?.let { keo.nhac(it, OApp(listOf(it)), true, goc + p - Offset(oRong / 2, oRong / 2), Size(oRong, oRong), 1, 1, goc + p) } }, keo::di, { keo.tha() }, { cho?.let(giu) })
        .padding(vertical = 10.dp).heightIn(min = 54.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        hien.forEach { k -> if (k.isEmpty()) Box(Modifier.size(54.dp).border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = .7f), RoundedCornerShape(16.dp)))
            else NutBieuTuong(tenO(k, may), { mo(k) }, null) { HinhMot(k, theoTen, may, 54.dp, "d:$k") } }
    }
}

/** Nút chỉ có hình, lún nhẹ khi chạm. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NutBieuTuong(ten: String, mo: () -> Unit, giu: (() -> Unit)?, hinh: @Composable () -> Unit) {
    val g = remember { MutableInteractionSource() }
    val lun by g.collectIsPressedAsState()
    val co = animateFloatAsState(if (lun) .9f else 1f, spring(.6f, 900f), label = "lun")
    Box(Modifier.semantics { contentDescription = ten }.graphicsLayer { scaleX = co.value; scaleY = co.value }
        .combinedClickable(g, null, onLongClick = giu, onClick = mo)) { hinh() }
}

/** Một lượt nhấn giữ rồi kéo trên màn hình chính. Mọi toạ độ tính theo cả màn, nên lật trang giữa chừng không lệch tay. */
internal class KeoMan {
    var k by mutableStateOf<String?>(null)
    var x = OApp(emptyList()); var tuDock = false; var rong = 1; var cao = 1
    var goc by mutableStateOf(Offset.Zero); var co by mutableStateOf(Size.Zero); var tay by mutableStateOf(Offset.Zero)
    /** Khung chứa các trang, khung hàng dưới, góc màn. */
    var vung = Rect.Zero; var dock by mutableStateOf(Rect.Zero); var man by mutableStateOf(Offset.Zero)
    /** Trang đang ở dưới tay (tính từ 0), chỗ sẽ đặt, và chỗ các ô khác khi đã nhường. */
    var trang by mutableStateOf(-1); var dich by mutableStateOf<CellO?>(null); var xep by mutableStateOf<Map<String, CellO>?>(null)
    var gomVao by mutableStateOf<String?>(null); var vungBo by mutableStateOf(false); var vaoDock by mutableStateOf(-1); var trangTam by mutableStateOf(false)
    var dangTha by mutableStateOf(false)
    /** Trang không còn đủ chỗ cho ô này. */
    var hetCho by mutableStateOf(false)
    var vuaBo by mutableStateOf<Triple<String, String, () -> Unit>?>(null)
    /** Gắn từ DieuKhienKeo. */
    var tinh: () -> Unit = {}; var xong: () -> Unit = {}; var batDau: () -> Unit = {}

    fun nhac(k: String, x: OApp, tuDock: Boolean, goc: Offset, co: Size, rong: Int, cao: Int, tay: Offset) {
        if (dangTha) return
        this.x = x; this.tuDock = tuDock; this.goc = goc; this.co = co; this.rong = rong; this.cao = cao; this.tay = tay
        dich = null; xep = null; gomVao = null; vungBo = false; vaoDock = -1; batDau(); this.k = k; tinh()
    }
    fun di(d: Offset) { if (k != null && !dangTha) { goc += d; tay += d; tinh() } }
    fun tha() { if (k != null && !dangTha) xong() }
    fun het() { k = null; dangTha = false; hetCho = false; trangTam = false; trang = -1; dich = null; xep = null; gomVao = null; vungBo = false; vaoDock = -1 }

    /** Bỏ khỏi màn hình, còn hoàn tác được trong vài giây; ứng dụng không bị gỡ. */
    fun boO(c: android.content.Context, k: String, tuDock: Boolean) {
        val ten = WidgetPaos.cua(k)?.ten ?: if (k.startsWith("w:")) "widget" else if (x.nhom && k in x.app) x.ten else KhoUngDung.ds?.firstOrNull { ManChinh.MAY + it.key == k }?.label ?: k
        if (tuDock) { val cu = ManChinh.dock; ManChinh.datDock(c, cu - k); vuaBo = Triple(k, ten) { ManChinh.datDock(c, cu) } }
        else { val cu = ManChinh.bo; val o = cu.trang.firstNotNullOfOrNull { t -> t.o.firstOrNull { k in it.app } } ?: return
            ManChinh.dat(c, o.app.fold(cu) { b, m -> b.bo(m) }); vuaBo = Triple(k, ten) { ManChinh.dat(c, cu) } }
    }
}

/** Nhấn giữ: thả tại chỗ là [giu], kéo đi là [nhac] rồi [di], [tha]. Tay run nhẹ lúc giữ không tính là kéo. */
@Composable
internal fun Modifier.giuKeo(khoa: Any?, tim: (Offset) -> Boolean, nhac: (Offset) -> Unit, di: (Offset) -> Unit, tha: () -> Unit, giu: () -> Unit): Modifier {
    val t by rememberUpdatedState(tim); val n by rememberUpdatedState(nhac); val d by rememberUpdatedState(di); val x by rememberUpdatedState(tha); val g by rememberUpdatedState(giu)
    val rung = LocalHapticFeedback.current; val dangGiu = remember { booleanArrayOf(false) }
    // Đã nhấn giữ thì cú nhả tay không được tính là chạm: nuốt trước khi tới ứng dụng hay widget bên trong.
    return pointerInput(khoa) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
        if (dangGiu[0]) e.changes.forEach { if (it.previousPressed && !it.pressed) it.consume() } } } }.pointerInput(khoa) {
        val yen = 10.dp.toPx(); var co = false; var dang = false; var di0 = Offset.Zero; var dau = Offset.Zero
        val het = { if (dang) x() else if (co) g(); co = false; dang = false; dangGiu[0] = false }
        detectDragGesturesAfterLongPress(
            onDragStart = { p -> dang = false; di0 = Offset.Zero; dau = p; co = t(p); dangGiu[0] = co; if (co) rung.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDragCancel = het, onDragEnd = het,
        ) { ch, v ->
            if (!co) return@detectDragGesturesAfterLongPress
            ch.consume(); di0 += v
            if (dang) d(v) else if (di0.getDistance() >= yen) { dang = true; n(dau); d(di0) }
        }
    }
}

/** Phần tính toán của lượt kéo: chỗ sẽ đặt, ô nhường, gom nhóm, lật trang ở mép, và việc cần làm khi thả. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DieuKhienKeo(keo: KeoMan, bo: BoTrang, cot: Int, hang: Int, pager: PagerState, laW: (String) -> Boolean, rung: androidx.compose.ui.hapticfeedback.HapticFeedback, boNay: () -> BoTrang) {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val d = LocalDensity.current
    val leX = with(d) { 10.dp.toPx() }; val leY = with(d) { 8.dp.toPx() }; val mep = with(d) { 26.dp.toPx() }
    fun luoi() = keo.vung.let { Rect(it.left + leX, it.top + leY, it.right - leX, it.bottom - leY) }
    fun choTrang(i: Int): Map<String, CellO> = boNay().trang.getOrNull(i)?.o.orEmpty().let { o -> LuoiMan.xepO(o, cot, hang, ManChinh::co).associate { o[it.n].app[0] to CellO(it.cot, it.hang, it.rong, it.cao) } }
        .filterKeys { keo.tuDock || it != keo.x.app.firstOrNull() }
    val laApp = { keo.k?.let { !laW(it) } == true }

    keo.batDau = { keo.trang = (pager.currentPage - 1).coerceAtLeast(0); if (pager.currentPage == 0) scope.launch { pager.animateScrollToPage(1) } }
    keo.tinh = {
        val l = luoi(); val oW = l.width / cot; val oH = l.height / hang
        keo.vaoDock = if (laApp() && !keo.x.nhom && keo.tay.y > keo.dock.top && keo.dock.height > 0f && (keo.tuDock || ManChinh.dock.size < 5 || keo.k in ManChinh.dock))
            ((keo.tay.x - keo.dock.left) / (keo.dock.width / ((ManChinh.dock - keo.k!!).size + 1))).toInt().coerceIn(0, (ManChinh.dock - keo.k!!).size) else -1
        val bo1 = keo.goc.y - l.top < -oH * .3f && keo.vaoDock < 0
        if (bo1 != keo.vungBo) { keo.vungBo = bo1; rung.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        val o = CellO(((keo.goc.x + keo.co.width / 2 - keo.rong * oW / 2 - l.left) / oW).roundToInt().coerceIn(0, (cot - keo.rong).coerceAtLeast(0)), ((keo.goc.y + keo.co.height / 2 - keo.cao * oH / 2 - l.top) / oH).roundToInt().coerceIn(0, (hang - keo.cao).coerceAtLeast(0)), keo.rong, keo.cao)
        val tam = keo.goc + Offset(keo.co.width / 2, keo.co.height / 2)
        // Đè gọn lên giữa một ứng dụng thì gom nhóm. Xét theo chỗ gốc của ô đó, chưa nhường.
        val gom = if (laApp() && !bo1 && keo.vaoDock < 0) choTrang(keo.trang).entries.firstOrNull { (k, x) -> !laW(k) && x.rong == 1 && x.cao == 1 && keo.k != k &&
            (Offset(l.left + (x.cot + .5f) * oW, l.top + (x.hang + .5f) * oH) - tam).getDistance() < minOf(oW, oH) * .3f && (keo.xep?.get(k) ?: x) == x }?.key else null
        if (gom != keo.gomVao) { keo.gomVao = gom; if (gom != null) rung.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        if (keo.dich != o) keo.dich = o
    }
    // Ô bị đè chỉ nhường khi tay dừng lại một nhịp: lướt ngang qua thì không xáo cả trang.
    LaunchedEffect(keo.k, keo.dich, keo.gomVao, keo.trang, keo.vungBo, keo.vaoDock) {
        val o = keo.dich ?: return@LaunchedEffect
        if (keo.k == null || keo.dangTha) return@LaunchedEffect
        if (keo.gomVao != null || keo.vungBo || keo.vaoDock >= 0) { keo.xep = null; return@LaunchedEffect }
        val goc = choTrang(keo.trang); val moi = LuoiMan.nhuong(goc, o, cot, hang)
        if (moi != goc) { delay(260) }
        keo.xep = moi; keo.hetCho = moi == null
    }
    // Giữ ở mép thì lật trang; quá trang cuối thì thêm trang trống.
    val phia by remember { androidx.compose.runtime.derivedStateOf { if (keo.k == null || keo.dangTha || keo.vaoDock >= 0) 0 else if (keo.tay.x > keo.vung.right - mep) 1 else if (keo.tay.x < keo.vung.left + mep) -1 else 0 } }
    LaunchedEffect(phia) {
        while (phia != 0) {
            delay(550)
            val toi = keo.trang + phia; val b = boNay()
            if (toi < 0) break
            if (toi > b.trang.lastIndex) {
                val conKhac = b.trang.last().o.any { it.app[0] != keo.x.app.firstOrNull() }
                if (keo.trangTam || b.trang.size >= BoTrang.TOI_DA || !conKhac && !keo.tuDock) break
                keo.trangTam = true; delay(40)
            }
            keo.xep = null; keo.trang = toi; rung.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pager.animateScrollToPage(toi + 1); keo.tinh()
        }
    }
    keo.xong = {
        val k = keo.k!!; val x = keo.x; val b0 = boNay(); val i = keo.trang; val o = keo.dich; val l = luoi(); val oW = l.width / cot; val oH = l.height / hang
        val b = if (keo.trangTam && i != b0.trang.lastIndex) b0.copy(trang = b0.trang.dropLast(1)) else b0
        val goc = choTrang(i); var toi: Offset? = null; var lam: () -> Unit = {}
        when {
            keo.vungBo -> lam = { keo.boO(c, k, keo.tuDock) }
            keo.vaoDock >= 0 -> { val n = keo.vaoDock; val tu = keo.tuDock; lam = { ManChinh.datDock(c, (ManChinh.dock - k).toMutableList().apply { add(n.coerceAtMost(size), k) }); if (!tu) ManChinh.dat(c, b.bo(k)) } }
            keo.gomVao != null -> { val v = keo.gomVao!!; val r = goc[v]; toi = r?.let { Offset(l.left + it.cot * oW, l.top + it.hang * oH) }
                val tu = keo.tuDock; lam = { ManChinh.dat(c, x.app.fold(b) { a, m -> (if (m in a.tatCa) a else a.them(m, i)).gom(m, v, x.ten) }); if (tu) ManChinh.datDock(c, ManChinh.dock - k) } }
            o != null -> LuoiMan.nhuong(goc, o, cot, hang)?.let { m -> val tu = keo.tuDock
                toi = Offset(l.left + o.cot * oW, l.top + o.hang * oH); lam = { ManChinh.dat(c, b.datCho(k, i, cot, m + (x.app[0] to o), rieng = tu)); if (tu) ManChinh.datDock(c, ManChinh.dock - k) } }
        }
        keo.dangTha = true
        scope.launch {
            try { toi?.let { d1 -> val d0 = keo.goc; androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(150)) { v, _ -> keo.goc = d0 + (d1 - d0) * v } } }
            finally { lam(); keo.het() }
            if (pager.currentPage > ManChinh.bo.trang.size) pager.animateScrollToPage(ManChinh.bo.trang.size)
        }
    }
    keo.vuaBo?.let { v -> LaunchedEffect(v) { delay(5000); if (v.first.startsWith("w:") && v.first !in ManChinh.bo.tatCa) HomeWidgets.boId(c, v.first); keo.vuaBo = null } }
}

/** Lớp trên cùng: ô đang kéo bám ngón tay, chỗ thả để bỏ, và nút hoàn tác. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.LopKeo(keo: KeoMan, chu: Color, noi: @Composable (String) -> Unit) {
    val d = LocalDensity.current; val m = MaterialTheme.colorScheme
    Box(Modifier.matchParentSize().onGloballyPositioned { keo.man = it.positionInRoot() })
    keo.k?.let { k ->
        Text(if (keo.hetCho && !keo.vungBo && keo.vaoDock < 0 && keo.gomVao == null) "Trang này hết chỗ, kéo sang trang khác" else "Kéo lên đây để bỏ khỏi màn hình", Modifier.align(Alignment.TopCenter).padding(top = 4.dp).clip(CircleShape).background(if (keo.vungBo) m.error else m.surface.copy(alpha = .9f)).padding(horizontal = 18.dp, vertical = 8.dp), color = if (keo.vungBo) m.onError else m.onSurface, style = MaterialTheme.typography.labelLarge)
        Box(Modifier.offset { (keo.goc - keo.man).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }.size(with(d) { keo.co.width.toDp() }, with(d) { keo.co.height.toDp() })
            .graphicsLayer { val s = if (keo.dangTha) 1f else if (keo.gomVao != null) .7f else 1.08f; scaleX = s; scaleY = s; alpha = if (keo.vungBo) .5f else .94f }, contentAlignment = Alignment.Center) { noi(k) }
    }
    if (keo.k == null) keo.vuaBo?.let { v -> Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 118.dp).clip(CircleShape).background(m.inverseSurface).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Đã bỏ ${v.second}", color = m.inverseOnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false)); TextButton({ v.third(); keo.vuaBo = null }) { Text("Hoàn tác", color = m.inversePrimary) } } }
}

/** Thanh nhỏ khi đang chỉnh cỡ một widget. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.ThanhChinhCo(ten: String, bo: () -> Unit, xong: () -> Unit) {
    val m = MaterialTheme.colorScheme
    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 112.dp).clip(CircleShape).background(m.surface).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ten, color = m.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false)); TextButton(bo) { Text("Bỏ", color = m.error) }; TextButton(xong) { Text("Xong") }
    }
}

/** Một trang lưới: ứng dụng, nhóm và widget. Đặt được vào bất kỳ ô nào, ô trống giữ nguyên là trống. */
@Composable
private fun TrangLuoi(i: Int, bo: BoTrang, cot: Int, hang: Int, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, chu: Color, repository: Repository, go: (Screen) -> Unit, keo: KeoMan, chinhCo: String?,
                      moO: (OApp) -> Unit, giuO: (String) -> Unit, thoiChinh: () -> Unit, giuTrong: () -> Unit, dat: (BoTrang) -> Unit) {
    val ds = bo.trang.getOrNull(i)?.o.orEmpty()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
        val oW = constraints.maxWidth / cot.toFloat(); val oH = constraints.maxHeight / hang.toFloat(); val d = LocalDensity.current
        val cho = remember(ds, cot, hang) { LuoiMan.xepO(ds, cot, hang, ManChinh::co).associate { ds[it.n].app[0] to CellO(it.cot, it.hang, it.rong, it.cao) } }
        var thu by remember(cho, chinhCo) { mutableStateOf<Pair<CellO, Map<String, CellO>>?>(null) } // cỡ đang kéo thử
        val dangKeo = keo.k?.takeIf { !keo.tuDock }?.let { keo.x.app[0] }
        val hien = thu?.let { it.second + (chinhCo!! to it.first) } ?: if (keo.k != null && keo.trang == i) (keo.xep ?: cho) else cho
        var goc by remember { mutableStateOf(Offset.Zero) }; var chon by remember { mutableStateOf<String?>(null) }
        fun co(x: OApp) = x.app.any { co(it, theoTen, may) }
        Box(Modifier.fillMaxSize().onGloballyPositioned { goc = it.positionInRoot() }.giuKeo(Triple(i, cot, hang), { p ->
            chon = cho.entries.firstOrNull { (k, c) -> p.x >= c.cot * oW && p.x < (c.cot + c.rong) * oW && p.y >= c.hang * oH && p.y < (c.hang + c.cao) * oH && ds.any { it.app[0] == k && co(it) } }?.key
            if (chon == null) giuTrong(); chon != null
        }, { p -> chon?.let { k -> val c = cho[k]; val x = ds.firstOrNull { it.app[0] == k }; if (c != null && x != null) keo.nhac(k, x, false, goc + Offset(c.cot * oW, c.hang * oH), Size(c.rong * oW, c.cao * oH), c.rong, c.cao, goc + p) } },
            keo::di, { keo.tha() }, { chon?.let(giuO) })) {
            // Bóng chỗ sẽ đặt.
            if (keo.k != null && keo.trang == i && !keo.dangTha && keo.gomVao == null && !keo.vungBo && keo.vaoDock < 0) keo.dich?.let { o ->
                Box(Modifier.offset { IntOffset((o.cot * oW).roundToInt(), (o.hang * oH).roundToInt()) }.size(with(d) { (o.rong * oW).toDp() }, with(d) { (o.cao * oH).toDp() }).padding(6.dp)
                    .border(2.dp, if (keo.hetCho) MaterialTheme.colorScheme.error else chu.copy(alpha = .75f), RoundedCornerShape(22.dp)).background(chu.copy(alpha = .12f), RoundedCornerShape(22.dp))) }
            ds.forEach { x -> val k = x.app[0]; val c = hien[k] ?: cho[k]
                if (c != null && k != dangKeo && co(x)) androidx.compose.runtime.key(k) { OTrenLuoi(c, oW, oH, keo.gomVao == k) {
                    if (laWidget(k)) androidx.compose.runtime.CompositionLocalProvider(LocalChuNen provides chu) { OWidget(k, repository, go, chu) } else ODung(x, theoTen, may, chu) { if (keo.k == null) moO(x) }
                } }
            }
            val c0 = chinhCo?.let { cho[it] }
            if (c0 != null) KhungCo(chinhCo, thu?.first ?: c0, c0, oW, oH, cot, hang, thoiChinh, { moi -> val n = LuoiMan.nhuong(cho - chinhCo, moi, cot, hang); keo.hetCho = n == null; if (n != null) thu = moi to n }) {
                keo.hetCho = false; thu?.let { dat(bo.datCho(chinhCo, i, cot, it.second + (chinhCo to it.first))) } }
        }
        if (ds.none { co(it) } && keo.k == null) Text("Trang trống. Giữ vào đây để thêm ứng dụng hoặc widget.", Modifier.align(Alignment.Center).padding(24.dp), color = chu, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge.merge(bong(chu)))
    }
}

/** Khung chỉnh cỡ: bốn nút ở bốn cạnh, kéo cạnh nào cạnh đó đi theo từng ô. Chạm ra ngoài là xong. */
@Composable
private fun KhungCo(k: String, c: CellO, goc: CellO, oW: Float, oH: Float, cot: Int, hang: Int, thoi: () -> Unit, thu: (CellO) -> Unit, xong: () -> Unit) {
    val d = LocalDensity.current; val mau = MaterialTheme.colorScheme.primary; val (nr, nc) = WidgetPaos.cua(k)?.nhoNhat ?: (1 to 1)
    val g = remember { MutableInteractionSource() }; val gocMoi by rememberUpdatedState(goc); val thuMoi by rememberUpdatedState(thu); val xongMoi by rememberUpdatedState(xong)
    Box(Modifier.fillMaxSize().clickable(g, null, onClickLabel = "Xong chỉnh cỡ", onClick = thoi))
    Box(Modifier.offset { IntOffset((c.cot * oW).roundToInt(), (c.hang * oH).roundToInt()) }.size(with(d) { (c.rong * oW).toDp() }, with(d) { (c.cao * oH).toDp() }).clickable(g, null) {}) {
        Box(Modifier.fillMaxSize().padding(3.dp).border(2.dp, mau, RoundedCornerShape(26.dp)))
        listOf(Alignment.CenterStart to "trái", Alignment.CenterEnd to "phải", Alignment.TopCenter to "trên", Alignment.BottomCenter to "dưới").forEach { (cho, ten) ->
            Box(Modifier.align(cho).size(44.dp).semantics { contentDescription = "Kéo cạnh $ten để đổi cỡ" }.pointerInput(k, ten, oW, oH, cot, hang) {
                var keoDi = Offset.Zero; var dau = gocMoi
                detectDragGestures(onDragStart = { keoDi = Offset.Zero; dau = gocMoi }, onDragEnd = { xongMoi() }, onDragCancel = { xongMoi() }) { ch, v ->
                    ch.consume(); keoDi += v
                    val x = (keoDi.x / oW).roundToInt(); val y = (keoDi.y / oH).roundToInt()
                    thuMoi(when (ten) {
                        "trái" -> x.coerceIn(-dau.cot, (dau.rong - nr).coerceAtLeast(0)).let { dau.copy(cot = dau.cot + it, rong = dau.rong - it) }
                        "phải" -> dau.copy(rong = (dau.rong + x).coerceIn(minOf(nr, dau.rong), cot - dau.cot))
                        "trên" -> y.coerceIn(-dau.hang, (dau.cao - nc).coerceAtLeast(0)).let { dau.copy(hang = dau.hang + it, cao = dau.cao - it) }
                        else -> dau.copy(cao = (dau.cao + y).coerceIn(minOf(nc, dau.cao), hang - dau.hang))
                    })
                }
            }, contentAlignment = cho) { Box(Modifier.offset(x = if (ten == "trái") (-4).dp else if (ten == "phải") 4.dp else 0.dp, y = if (ten == "trên") (-4).dp else if (ten == "dưới") 4.dp else 0.dp).size(16.dp).background(Color.White, CircleShape).border(3.dp, mau, CircleShape)) }
        }
    }
}


internal val LocalChuNen = androidx.compose.runtime.compositionLocalOf { Color.White }
internal fun laWidget(k: String) = k.startsWith("p:") || k.startsWith("w:")
private fun co(k: String, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>) = k in theoTen || k in may || WidgetPaos.cua(k) != null || k.startsWith("w:")
internal fun tenO(k: String, may: Map<String, DeviceApp>) = WidgetPaos.cua(k)?.ten ?: if (k.startsWith("w:")) "Widget của máy" else may[k]?.label ?: k.removePrefix(ManChinh.MAY)

/** Khung một ô: vị trí hay cỡ mới thì trượt tới bằng lò xo. */
@Composable
private fun OTrenLuoi(c: CellO, oW: Float, oH: Float, dich: Boolean, noi: @Composable () -> Unit) {
    val d = LocalDensity.current
    val vt = animateIntOffsetAsState(IntOffset((c.cot * oW).roundToInt(), (c.hang * oH).roundToInt()), spring(.82f, Spring.StiffnessMediumLow), label = "cho")
    val co = animateFloatAsState(if (dich) .86f else 1f, spring(.7f, 700f), label = "nhac")
    Box(Modifier.offset { vt.value }.size(with(d) { (c.rong * oW).toDp() }, with(d) { (c.cao * oH).toDp() })
        .graphicsLayer { scaleX = co.value; scaleY = co.value }
        .then(if (dich) Modifier.background(Color.White.copy(alpha = .28f), RoundedCornerShape(22.dp)).border(2.dp, Color.White.copy(alpha = .85f), RoundedCornerShape(22.dp)) else Modifier), contentAlignment = Alignment.Center) { noi() }
}

@Composable
private fun ODung(x: OApp, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, chu: Color, mo: () -> Unit) {
    val g = remember { MutableInteractionSource() }
    val lun by g.collectIsPressedAsState()
    val co = animateFloatAsState(if (lun) .9f else 1f, spring(.6f, 900f), label = "lun")
    val nhan = if (x.nhom) x.ten else tenO(x.app[0], may)
    Column(Modifier.fillMaxSize().clickable(g, null, onClickLabel = "Mở $nhan", onClick = mo).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.graphicsLayer { scaleX = co.value; scaleY = co.value }) { HinhO(x, theoTen, may, 56.dp) }
        Spacer(Modifier.height(5.dp))
        // Ô có bề rộng cố định nên nhãn có trần 13dp thật: chữ hệ thống lớn cỡ nào thì các nhãn vẫn bằng nhau và đọc đủ tên.
        val tran = with(LocalDensity.current) { 13.dp.toSp() }
        val kieuNhan = MaterialTheme.typography.labelMedium.let { if (it.fontSize.value > tran.value) it.copy(fontSize = tran) else it }
        Text(nhan, color = chu, style = kieuNhan.merge(bong(chu)), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
    }
}

/** Ngăn ứng dụng: đi theo ngón tay cả lúc kéo lên lẫn kéo xuống từ đầu danh sách. */
@Composable
private fun NganKeo(mo: () -> Float, cao: Float, keo: (Float) -> Unit, tha: (Float) -> Unit) {
    val noi = remember(cao) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (mo() < 1f && source == NestedScrollSource.Drag) { keo(available.y); Offset(0f, available.y) } else Offset.Zero
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0f && source == NestedScrollSource.Drag) { keo(available.y); Offset(0f, available.y) } else Offset.Zero
        override suspend fun onPreFling(available: Velocity): Velocity = if (mo() < 1f) { tha(available.y); available } else Velocity.Zero
    } }
    Box(Modifier.fillMaxSize().graphicsLayer { val m = mo(); translationY = (1f - m) * cao; alpha = if (m <= .001f) 0f else (m * 2.2f).coerceAtMost(1f) }
        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(MaterialTheme.colorScheme.background.copy(alpha = com.drtamphuc.aiteam.os.launcher.NenMan.dacNgan())).nestedScroll(noi)) { AppDrawerScreen() }
}

/** Bảng khi giữ một ô rồi thả tại chỗ. */
@Composable
private fun MenuO(k: String, bo: BoTrang, theoTen: Map<String, AppEntry>, may: Map<String, DeviceApp>, dat: (BoTrang) -> Unit, dong: () -> Unit, mo: () -> Unit) {
    val context = LocalContext.current
    val trongDock = k in ManChinh.dock; val app = may[k]
    if (laWidget(k) || k !in bo.tatCa) {
        AlertDialog(onDismissRequest = dong, title = { Text(tenO(k, may)) }, confirmButton = { TextButton(dong) { Text("Xong") } }, text = {
            Column {
                WidgetPaos.cua(k)?.let { Text(it.moTa, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (laWidget(k)) TextButton({ if (k.startsWith("w:")) HomeWidgets.boId(context, k); dat(bo.bo(k)); dong() }) { Text("Bỏ khỏi màn hình") }
                if (trongDock) TextButton({ ManChinh.datDock(context, ManChinh.dock - k); dong() }) { Text("Bỏ khỏi hàng dưới") }
                app?.let { TextButton({ DeviceApps.openInfo(context, it); dong() }) { Text("Thông tin ứng dụng") } }
            }
        })
        return
    }
    val laNhom = bo.trang.flatMap { it.o }.firstOrNull { k in it.app }?.nhom == true
    BangChon(k, bo, { tenO(it, may) }, { true }, dat, dong, mo, tuDo = true) {
        // Nhóm nhiều ứng dụng: không hiện nút gỡ cài đặt hay hàng dưới của riêng một ứng dụng trong nhóm.
        if (laNhom) return@BangChon
        if (trongDock) TextButton({ ManChinh.datDock(context, ManChinh.dock - k); dong() }) { Text("Bỏ khỏi hàng dưới") }
        else TextButton({ ManChinh.datDock(context, if (ManChinh.dock.size >= 5) ManChinh.dock.dropLast(1) + k else ManChinh.dock + k); dong() }) { Text("Đặt vào hàng dưới") }
        app?.let { a ->
            TextButton({ DeviceApps.openInfo(context, a); dong() }) { Text("Thông tin ứng dụng") }
            TextButton({ DeviceApps.uninstall(context, a); dong() }) { Text("Gỡ cài đặt…") }
        }
    }
}

/** Giữ chỗ trống: thêm widget, ứng dụng, trang, đổi hình nền. */
@Composable
private fun HopChinhMan(i: Int, bo: BoTrang, dat: (BoTrang) -> Unit, themMay: (Int, Int) -> Unit, toi: (Int) -> Unit, dong: () -> Unit) {
    val context = LocalContext.current
    var man by remember { mutableStateOf("") }
    when (man) {
        "app" -> { HopThemMay(bo, { dat(ManChinh.bo.them(it, i)) }, dong); return }
        "trang" -> { HopTrang(i, bo, dat, dong); return }
        "w" -> { AddWidgetDialog({ id -> themMay(id, i) }, dong); return }
    }
    AlertDialog(onDismissRequest = dong, title = { Text("Chỉnh màn hình chính") }, confirmButton = { TextButton(dong) { Text("Xong") } }, text = {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            TextButton({ dong(); com.drtamphuc.aiteam.os.launcher.NenMan.moBang = true }) { Text("Hình nền, độ mờ, độ trong suốt") }
            TextButton({ man = "app" }) { Text("Thêm ứng dụng vào trang này") }
            if (bo.trang.size < BoTrang.TOI_DA) TextButton({ dat(bo.themTrang()); toi(bo.trang.size); dong() }) { Text("Thêm trang mới") }
            TextButton({ man = "trang" }) { Text("Đổi chỗ hoặc bớt trang này") }
            Text("Widget của PAOS", style = MaterialTheme.typography.titleSmall)
            WidgetPaos.entries.forEach { w ->
                val dangCo = w.khoa in bo.tatCa
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(w.ten); Text(w.moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    TextButton({ dat(if (dangCo) bo.bo(w.khoa) else bo.them(w.khoa, i)) }) { Text(if (dangCo) "Bỏ" else "Thêm") }
                }
            }
            TextButton({ man = "w" }) { Text("Widget của ứng dụng khác") }
            if (ManChinh.lui) TextButton({ ManChinh.hoanTac(context) }) { Text("Hoàn tác") }
        }
    })
}

// ───────────────────────── Widget PAOS trên màn hình chính ─────────────────────────

@Composable
private fun OWidget(k: String, repository: Repository, go: (Screen) -> Unit, chu: Color) = when (WidgetPaos.cua(k)) {
    WidgetPaos.DONG_HO -> WDongHo(chu)
    WidgetPaos.RA_LENH -> WRaLenh(go)
    WidgetPaos.VIEC -> WViec(repository, go)
    WidgetPaos.TIN -> WTin(go)
    WidgetPaos.NHANH -> WNhanh(go)
    WidgetPaos.GOI_Y -> WGoiY()
    WidgetPaos.LICH -> WLich(go)
    WidgetPaos.THOI_TIET -> WThoiTiet()
    WidgetPaos.MAY -> WMay(go)
    WidgetPaos.DANG_LAM -> WDangLam(go)
    null -> Box(Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(24.dp))) { WidgetMay(k) }
}

@Composable
private fun The(onClick: (() -> Unit)? = null, noi: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) = ChuTrenThe(LocalChuNen.current) { Column(
    Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(24.dp)).nenKinh(nenThe())
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 14.dp, vertical = 12.dp), content = noi) }

/** Nền của thẻ và widget, theo độ trong suốt người dùng chọn. */
@Composable
private fun nenThe(goc: Float = .9f): Color {
    val n = com.drtamphuc.aiteam.os.launcher.NenMan
    // Kính trong mà chữ trắng thì phủ màu tối: phủ trắng làm chữ chìm trên hình nền sáng.
    if (n.trong >= n.NGUONG_CHU && LocalChuNen.current == Color.White) return Color(0xFF0E1A17).copy(alpha = (.42f - (n.trong - n.NGUONG_CHU) * .0077f).coerceIn(.12f, .42f))
    return MaterialTheme.colorScheme.surface.copy(alpha = n.dac(goc))
}

/** Việc Trợ lý đang làm: giao xong về màn hình chính vẫn thấy chạy tới đâu. */
@Composable
internal fun WDangLam(go: (Screen) -> Unit) {
    val ds = HoiThoai.cloudTurns.filter { !it.finished }
    The({ go(if (ds.isEmpty()) Screen.ASSISTANT else Screen.TEAM) }) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (ds.isEmpty()) HinhApp(R.drawable.ap_tro_ly, 34.dp) else androidx.compose.material3.CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(if (ds.isEmpty()) "Không có việc đang chạy" else "Đang làm ${ds.size} việc", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(ds.lastOrNull()?.command ?: "Chạm để giao việc cho PAOS", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Lúc chưa có gì để hiện: một câu ngắn và một việc bấm được ngay, không để khung trống. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Trong(chu: String, nut: String, lam: () -> Unit) = Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(chu, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(nut, Modifier.padding(top = 8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).clickable(onClick = lam).padding(horizontal = 14.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1)
}

@Composable
internal fun WLich(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val may = com.drtamphuc.aiteam.os.device.LichMay
    var duoc by remember { mutableStateOf(may.coQuyen(context)) }
    val xin = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { duoc = it }
    fun moLich() { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("content://com.android.calendar/time/" + System.currentTimeMillis())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { go(Screen.TASKS) } }
    val ds by produceState<List<com.drtamphuc.aiteam.os.device.LichMay.SuKien>?>(null, ManChinh.veNha, duoc) { while (true) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching {
            val nay = java.time.LocalDate.now(); val luc = System.currentTimeMillis()
            // Lịch học và thời khoá biểu có sẵn trong PAOS vẫn hiện dù chưa cấp quyền lịch của máy.
            (may.trongNgay(context, nay) + may.trongNgay(context, nay.plusDays(1))).distinct().filter { it.ketThuc > luc }.sortedBy { it.batDau }.take(3)
        }.getOrNull() }
        delay(300_000)
    } }
    The(::moLich) {
        Text("Lịch sắp tới", style = MaterialTheme.typography.titleSmall, maxLines = 1)
        val x = ds
        when {
            !duoc && x != null && x.isEmpty() -> Trong("PAOS chưa xem được lịch", "Cho xem lịch") { xin.launch(android.Manifest.permission.READ_CALENDAR) }
            x == null -> Unit
            x.isEmpty() -> Trong("Hai ngày tới trống lịch", "Đặt lịch") { Handoff.listen = true; go(Screen.ASSISTANT) }
            else -> Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.SpaceEvenly) { x.forEach { e ->
                val t = java.time.Instant.ofEpochMilli(e.batDau).atZone(java.time.ZoneId.systemDefault())
                val mai = t.toLocalDate() > java.time.LocalDate.now()
                Column {
                    Text(e.tieu, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((if (mai) "Mai " else "") + (if (e.caNgay) "cả ngày" else t.format(DateTimeFormatter.ofPattern("HH:mm"))) + (if (e.noi.isNotBlank()) " · ${e.noi}" else ""), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } }
        }
    }
}

@Composable
internal fun WThoiTiet() {
    val context = LocalContext.current
    var doi by remember { mutableStateOf<String?>(null) }; var chon by remember { mutableStateOf(false) }
    val g by produceState<com.drtamphuc.aiteam.os.ai.TinMoi.Gon?>(null, ManChinh.veNha, doi) { var moi = doi; while (true) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.drtamphuc.aiteam.os.ai.TinMoi.gon(context, moi) }; moi = null; delay(1_800_000)
    } }
    The({ chon = true }) { Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Text(g?.let { "${it.do_}°" } ?: "–°", style = MaterialTheme.typography.titleLarge.copy(fontSize = 30.sp, lineHeight = 34.sp), maxLines = 1)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(g?.troi?.replaceFirstChar { it.uppercase() } ?: "Thời tiết", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(g?.let { "Mưa ${it.mua}%" } ?: "Đang chờ mạng", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            g?.let { Text(it.noi, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    } }
    if (chon) AlertDialog(onDismissRequest = { chon = false }, title = { Text("Thời tiết ở đâu?") }, confirmButton = { TextButton({ chon = false }) { Text("Đóng") } }, text = {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) { com.drtamphuc.aiteam.os.ai.TinMoi.CAC_NOI.forEach { n -> TextButton({ doi = n; chon = false }) { Text(n) } } }
    })
}

/** Vòng phần trăm: nhìn là biết còn nhiều hay ít. */
@Composable
private fun Vong(phan: Float, giua: String, nhan: String, mau: Color) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    val nen = MaterialTheme.colorScheme.onSurface.copy(alpha = .12f)
    Box(Modifier.size(44.dp).drawBehind {
        val d = 5.dp.toPx(); val o = Offset(d / 2, d / 2); val s = androidx.compose.ui.geometry.Size(size.width - d, size.height - d); val net = androidx.compose.ui.graphics.drawscope.Stroke(d, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawArc(nen, 0f, 360f, false, o, s, style = net); drawArc(mau, -90f, 360f * phan.coerceIn(0f, 1f), false, o, s, style = net)
    }, contentAlignment = Alignment.Center) { Text(giua, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
    Text(nhan, style = MaterialTheme.typography.labelSmall, maxLines = 1)
}

@Composable
internal fun WDongHo(chu: Color) {
    val vi = remember { Locale.forLanguageTag("vi") }
    val nay by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(60_000L - System.currentTimeMillis() % 60_000L + 30) } }
    val ngay = nay.toLocalDate()
    val am = remember(ngay) { Lunar.label(Lunar.of(ngay.dayOfMonth, ngay.monthValue, ngay.year)) }
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalArrangement = Arrangement.Center) {
        Text(nay.format(DateTimeFormatter.ofPattern("HH:mm")), color = chu, style = TextStyle(fontSize = 68.sp, fontWeight = FontWeight.Light, lineHeight = 72.sp).merge(bong(chu)), maxLines = 1)
        Text(ngay.format(DateTimeFormatter.ofPattern("EEEE, d 'tháng' M", vi)).replaceFirstChar { it.uppercase() }, color = chu, style = MaterialTheme.typography.titleMedium.merge(bong(chu)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(am, color = chu, style = MaterialTheme.typography.bodyMedium.merge(bong(chu)), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun WRaLenh(go: (Screen) -> Unit) = ChuTrenThe(LocalChuNen.current) { Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(58.dp).clip(CircleShape).nenKinh(nenThe(.92f))
    .clickable(onClickLabel = "Gõ cho PAOS") { go(Screen.ASSISTANT) }.padding(start = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    HinhApp(R.drawable.ap_tro_ly, 34.dp)
    Text("Hỏi hoặc nhờ PAOS", Modifier.weight(1f).padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Box(Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClickLabel = "Nói với PAOS") { Handoff.listen = true; go(Screen.ASSISTANT) }, contentAlignment = Alignment.Center) {
        Lu(R.drawable.lu_mic, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimary, label = "Nói với PAOS")
    }
} }

@Composable
internal fun WViec(repository: Repository, go: (Screen) -> Unit) {
    val viec by remember { repository.dao.openTasks() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val ds = remember(viec) { viec.filter { !it.done }.sortedBy { it.due.ifBlank { "9999" } } }
    The({ go(Screen.TASKS) }) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Việc", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); if (ds.isNotEmpty()) Text("${ds.size}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        if (ds.isEmpty()) Trong("Không còn việc nào", "Nói để thêm") { Handoff.listen = true; go(Screen.ASSISTANT) }
        else Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            ds.take(3).forEach { v ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape).clickable(onClickLabel = "Xong việc ${v.title}") { scope.launch { repository.completeTask(v) } }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = .22f)))
                    }
                    Text(v.title, Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun WTin(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val d by produceState<com.drtamphuc.aiteam.os.widget.WidgetLiveData?>(null) { while (true) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.drtamphuc.aiteam.os.widget.OsWidget.cached(context) }; delay(60_000) } }
    The({ go(Screen.INBOX) }) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Tin mới", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); d?.moi?.takeIf { it > 0 }?.let { Text("$it", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) } }
        val ds = d?.rows.orEmpty()
        if (ds.isEmpty()) Trong("Đã xem hết", "Mở hộp tin") { go(Screen.INBOX) }
        else Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.SpaceEvenly) { ds.take(3).forEach { Text(it.tieuDe, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
    }
}

@Composable
internal fun WNhanh(go: (Screen) -> Unit) = ChuTrenThe(LocalChuNen.current) { Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).clip(RoundedCornerShape(24.dp)).nenKinh(nenThe()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
    listOf(Triple("Ghi chú", R.drawable.ap_ghi_chu, Screen.NOTES), Triple("Ghi âm", R.drawable.ap_ghi_am, Screen.RECORD), Triple("Quét chữ", R.drawable.ap_quet, Screen.SCAN), Triple("Buổi học", R.drawable.ap_cuoc_hop, Screen.LESSON)).forEach { (t, h, s) ->
        Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable { go(s) }.padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { HinhApp(h, 38.dp); Text(t, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
    }
} }

/** Bốn ứng dụng hay mở vào khung giờ này; tính trên máy, xếp lại mỗi khi về màn hình chính và mỗi mười phút. */
@Composable
internal fun WGoiY() {
    val context = LocalContext.current
    val ds by produceState(emptyList<DeviceApp>(), ManChinh.veNha) {
        while (true) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val an = DeviceApps.hidden(context); val may = (KhoUngDung.ds ?: DeviceApps.list(context)).filter { it.key !in an }
                ManChinh.chonQuen(may, DeviceApps.frequent(context, may, 4)).take(4)
            }
            delay(600_000)
        }
    }
    ChuTrenThe(LocalChuNen.current) { Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).clip(RoundedCornerShape(24.dp)).nenKinh(nenThe()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        ds.forEach { a ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Mở ${a.label}") { DeviceApps.launch(context, a) }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                HinhMot(ManChinh.MAY + a.key, emptyMap(), mapOf(ManChinh.MAY + a.key to a), 38.dp, "g:" + a.key)
                Text(a.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    } }
}

@Composable
internal fun WMay(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val s by produceState(Triple(0, 0L, 1f)) { while (true) { value = runCatching {
        (context.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager).getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }.let { it ?: 0 }.let { pin -> android.os.StatFs(android.os.Environment.getDataDirectory().path).let { f -> Triple(pin, f.availableBytes / 1_000_000_000L, f.availableBytes / f.totalBytes.coerceAtLeast(1L).toFloat()) } }
    }.getOrDefault(Triple(0, 0L, 1f)); delay(120_000) } }
    The({ go(Screen.DEVICE) }) { Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        Vong(s.first / 100f, if (s.first > 0) "${s.first}" else "…", "Pin %", if (s.first in 1..20) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        Vong(s.third, "${s.second}", "GB trống", if (s.third < .08f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    } }
}
