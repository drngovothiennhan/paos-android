package com.drtamphuc.aiteam.os.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.drtamphuc.aiteam.os.launcher.DeviceApp
import com.drtamphuc.aiteam.os.launcher.DeviceApps
import com.drtamphuc.aiteam.os.launcher.PaosLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Đổi lần nào bấm ghim/bỏ ghim để Trang chủ và mục Ứng dụng cùng cập nhật. */
object PinTick { var value by mutableIntStateOf(0) }

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** Biểu tượng một ứng dụng trên máy; nạp ảnh ở luồng nền, lỗi thì hiện chữ cái đầu. Chạm: mở có hiệu ứng phóng từ biểu tượng. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceAppIcon(app: DeviceApp, modifier: Modifier = Modifier, iconSize: androidx.compose.ui.unit.Dp = 48.dp) {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    var menu by remember { mutableStateOf(false) }
    val khung = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val packVersion = com.drtamphuc.aiteam.os.launcher.IconPacks.version
    val sanCo = com.drtamphuc.aiteam.os.launcher.KhoUngDung.anh[app.key]
    val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(sanCo, app.key, packVersion, sanCo) { value = sanCo ?: withContext(Dispatchers.IO) { DeviceApps.icon(context, app)?.asImageBitmap() } }
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .onGloballyPositioned { khung[0] = it }
                .combinedClickable(onClick = { DeviceApps.launch(context, app, view, khungTrenMan(khung[0])) }, onLongClick = { menu = true })
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val bmp = icon
            if (bmp != null) Image(bmp, null, Modifier.size(iconSize))
            else Surface(Modifier.size(iconSize), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Box(contentAlignment = Alignment.Center) { Text(app.label.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
            }
            Text(app.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp))
        }
        DropdownMenu(menu, { menu = false }) {
            val pinned = DeviceApps.isPinned(context, app)
            DropdownMenuItem({ Text(if (pinned) "Bỏ ghim khỏi Trang chủ" else "Ghim lên Trang chủ PAOS") }, {
                DeviceApps.pin(context, app, !pinned); PinTick.value++; menu = false
            })
            val hiddenNow = app.key in DeviceApps.hidden(context)
            DropdownMenuItem({ Text(if (hiddenNow) "Hiện lại trong ngăn ứng dụng" else "Ẩn khỏi ngăn ứng dụng") }, {
                DeviceApps.hide(context, app, !hiddenNow); PinTick.value++; menu = false
            })
            DropdownMenuItem({ Text("Thông tin ứng dụng") }, { DeviceApps.openInfo(context, app); menu = false })
            DropdownMenuItem({ Text("Gỡ cài đặt…") }, { DeviceApps.uninstall(context, app); menu = false })
        }
    }
}

/** Khung biểu tượng trên màn hình để hiệu ứng mở app bắt đầu đúng chỗ. Chỉ tính lúc chạm, không tính theo từng khung hình khi cuộn. */
internal fun khungTrenMan(c: androidx.compose.ui.layout.LayoutCoordinates?): android.graphics.Rect? = c?.takeIf { it.isAttached }?.boundsInWindow()
    ?.let { r -> android.graphics.Rect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt()) }

/** Chữ cái đầu (không dấu) của danh sách đã xếp A–Z, kèm vị trí ứng dụng đầu tiên của chữ đó. Số và ký hiệu gom vào "#". */
internal fun chiMucChu(ten: List<String>): List<Pair<Char, Int>> = ten.mapIndexed { i, t -> (SkillFold.fold(t.trim().lowercase()).firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#') to i }.distinctBy { it.first }

/** Thanh chữ cái bên phải: chạm hay kéo tới chữ nào thì danh sách tới chữ đó. */
@Composable
private fun ThanhChu(chu: List<Pair<Char, Int>>, modifier: Modifier, toi: (Int) -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    var chon by remember { mutableIntStateOf(-1) }
    val toiMoi by androidx.compose.runtime.rememberUpdatedState(toi)
    Box(modifier.size(width = 30.dp, height = (chu.size * 18).dp)
        .semantics { contentDescription = "Kéo để tới chữ cái" }
        .pointerInput(chu) {
            awaitEachGesture {
                fun dat(y: Float) { val i = (y / size.height * chu.size).toInt().coerceIn(0, chu.lastIndex); if (i != chon) { chon = i; view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); toiMoi(chu[i].second) } }
                val d = awaitFirstDown(); d.consume(); dat(d.position.y)
                while (true) { val e = awaitPointerEvent(); val p = e.changes.firstOrNull { it.id == d.id } ?: break; if (!p.pressed) break; p.consume(); dat(p.position.y) }
                chon = -1
            }
        }) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            chu.forEachIndexed { i, (k, _) -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(k.toString(), fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { 11.dp.toSp() }, lineHeight = with(androidx.compose.ui.platform.LocalDensity.current) { 13.dp.toSp() }, color = if (i == chon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            } }
        }
        if (chon in chu.indices) Surface(Modifier.align(Alignment.CenterStart).offset(x = (-76).dp).requiredSize(64.dp), shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primary) {
            Box(contentAlignment = Alignment.Center) { Text(chu[chon].first.toString(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

@Composable
private fun AppRow(apps: List<DeviceApp>, columns: Int) {
    Row(Modifier.fillMaxWidth()) {
        apps.forEach { DeviceAppIcon(it, Modifier.weight(1f)) }
        repeat(columns - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Danh sách đã nạp lại khi quay về app (vừa cài/gỡ app khác). */
@Composable
private fun rememberDeviceApps(): List<DeviceApp>? {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reload++ }
    val apps by produceState(com.drtamphuc.aiteam.os.launcher.KhoUngDung.ds, reload) { value = withContext(Dispatchers.IO) { DeviceApps.list(context) } }
    return apps
}

private fun matches(app: DeviceApp, key: String) = key.isEmpty() || SkillFold.fold(app.label.lowercase()).contains(key) || app.pkg.contains(key)

/**
 * Trong màn Thêm chỉ giữ ô tìm ứng dụng trên máy (danh sách đầy đủ nằm ở Ngăn ứng dụng, vuốt lên ở Trang chủ).
 * Không gõ gì thì không đọc danh sách và không vẽ biểu tượng nào, nên cuộn trang nhẹ.
 */
fun LazyListScope.deviceAppsSection(columns: Int) {
    item("may-tieu-de") { SectionLabel("Tìm ứng dụng trên máy") }
    item("may-ds") { DeviceAppsSearch(columns) }
}

private const val TOI_DA_KET_QUA = 8

@Composable
private fun DeviceAppsSearch(columns: Int) {
    var q by remember { mutableStateOf("") }
    val dangTim = q.isNotBlank()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Tìm ứng dụng trên máy") },
            leadingIcon = { Lu(com.drtamphuc.aiteam.R.drawable.lu_search, Modifier.size(18.dp)) },
        )
        if (dangTim) KetQuaTimUngDung(q, columns) else
            Text("Gõ tên để tìm và mở. Xem tất cả ứng dụng ở mục Ngăn ứng dụng.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun KetQuaTimUngDung(q: String, columns: Int) {
    val context = LocalContext.current
    val apps = rememberDeviceApps()
    val tick = PinTick.value
    val hidden = remember(tick) { DeviceApps.hidden(context) }
    when {
        apps == null -> Text("Đang đọc danh sách ứng dụng…", style = MaterialTheme.typography.bodySmall)
        apps.isEmpty() -> Text("Máy không cho PAOS xem danh sách ứng dụng.", style = MaterialTheme.typography.bodySmall)
        else -> {
            val key = SkillFold.fold(q.trim().lowercase())
            val shown = apps.filter { it.key !in hidden && matches(it, key) }
            if (shown.isEmpty()) Text("Không thấy ứng dụng \"${q.trim()}\".", style = MaterialTheme.typography.bodyMedium)
            else shown.take(TOI_DA_KET_QUA).chunked(columns).forEach { AppRow(it, columns) }
            if (shown.size > TOI_DA_KET_QUA) Text("Còn ${shown.size - TOI_DA_KET_QUA} ứng dụng khác, gõ thêm để lọc.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Ngăn ứng dụng toàn màn hình (vuốt lên ở Trang chủ): ô tìm, hàng "Hay dùng", danh sách A–Z có chữ cái nhóm.
 * Tìm xong bấm Enter là mở app đầu tiên; không thấy thì hỏi PAOS.
 */
@Composable
fun AppDrawerScreen() {
    val context = LocalContext.current
    val apps = rememberDeviceApps()
    val tick = PinTick.value
    val hidden = remember(tick) { DeviceApps.hidden(context) }
    var q by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    val cols = if (isWide()) 8 else 4
    val visible = remember(apps, hidden, showHidden) { apps.orEmpty().filter { showHidden || it.key !in hidden } }
    val key = remember(q) { SkillFold.fold(q.trim().lowercase()) }
    val shown = remember(visible, key) { visible.filter { matches(it, key) } }
    // Mỗi lần về màn hình chính thì xếp lại theo khung giờ.
    val frequent = remember(visible, tick, com.drtamphuc.aiteam.os.launcher.ManChinh.veNha) { DeviceApps.frequent(context, visible, cols) }
    val luoi = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val cuon = androidx.compose.runtime.rememberCoroutineScope()
    val chu = remember(shown) { if (key.isEmpty() && shown.size > 24) chiMucChu(shown.map { it.label }) else emptyList() }
    Box(Modifier.fillMaxSize()) {
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        androidx.compose.foundation.lazy.grid.GridCells.Fixed(cols),
        Modifier.fillMaxWidth(),
        state = luoi,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = if (chu.isEmpty()) 12.dp else 30.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
        item("tim", span = full) {
            OutlinedTextField(
                q, { q = it }, Modifier.fillMaxWidth().padding(bottom = 6.dp), singleLine = true,
                placeholder = { Text("Tìm ứng dụng…") },
                leadingIcon = { Lu(com.drtamphuc.aiteam.R.drawable.lu_search, Modifier.size(18.dp)) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = {
                    shown.firstOrNull()?.let { DeviceApps.launch(context, it) } ?: run { Handoff.text = q; OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) }
                }),
            )
        }
        if (apps == null) item("dang-doc", span = full) { Text("Đang đọc danh sách ứng dụng…", style = MaterialTheme.typography.bodySmall) }
        if (key.isEmpty() && frequent.isNotEmpty()) {
            item("hay-dung", span = full) { SectionLabel("Hay dùng") }
            frequent.forEach { a -> item("f" + a.key, contentType = "app") { DeviceAppIcon(a) } }
        }
        if (key.isEmpty() && frequent.isNotEmpty()) item("tat-ca", span = full) { SectionLabel("Tất cả ứng dụng (A–Z)") }
        shown.forEach { a ->
            item(a.key, contentType = "app") { DeviceAppIcon(a) }
        }
        if (apps != null && shown.isEmpty()) item("khong-thay", span = full) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Không thấy ứng dụng \"$q\".", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton({ Handoff.text = q; OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) }) { Text("Hỏi PAOS") }
            }
        }
        if (hidden.isNotEmpty()) item("an", span = full) {
            androidx.compose.material3.TextButton({ showHidden = !showHidden }) { Text(if (showHidden) "Thôi hiện ${hidden.size} ứng dụng đã ẩn" else "Hiện ${hidden.size} ứng dụng đã ẩn") }
        }
    }
    val dau = 1 + if (frequent.isEmpty()) 0 else frequent.size + 2
    if (chu.isNotEmpty()) ThanhChu(chu, Modifier.align(Alignment.CenterEnd)) { i -> cuon.launch { luoi.scrollToItem(dau + i) } }
    }
}

/** Hàng ứng dụng đã ghim trên Trang chủ PAOS (ẩn khi chưa ghim gì). */
@Composable
fun PinnedAppsRow(columns: Int) {
    val context = LocalContext.current
    val tick = PinTick.value
    val apps = rememberDeviceApps() ?: return
    val keys = remember(tick, apps) { DeviceApps.pinned(context) }
    val pinned = keys.mapNotNull { k -> apps.firstOrNull { it.key == k } }
    if (pinned.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel("Ứng dụng ghim")
        pinned.chunked(columns).forEach { AppRow(it, columns) }
    }
}

/** Bật/tắt PAOS làm màn hình chính, mở launcher gốc. Dùng ở Cài đặt và Trang chủ (khi đang là launcher). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherCard(compact: Boolean = false) {
    val context = LocalContext.current
    val activity = context.activity()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val isDefault = remember(tick) { PaosLauncher.isDefault(context) }
    val autoOff = remember(tick) { PaosLauncher.autoTurnedOff(context) }
    if (compact) {
        if (!isDefault) return
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ PaosLauncher.openOriginal(context) }) { Text("Về chế độ thường") }
        }
        return
    }
    Panel {
        Text(if (isDefault) "Launcher PAOS đang bật" else "Launcher PAOS", style = MaterialTheme.typography.titleSmall)
        Text(
            if (isDefault) "Đang bật: mở khoá máy là vào PAOS. Ứng dụng khác của máy ở mục Ứng dụng → Ứng dụng trên máy."
            else "Bật để mở khoá máy là vào thẳng PAOS. Luôn có nút về launcher gốc; tắt lúc nào cũng được.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (autoOff) Text(
            "PAOS đã tự trả máy về launcher gốc vì gặp lỗi liên tiếp. Bản sửa lỗi sẽ được cập nhật; bạn có thể bật lại.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!isDefault) Button({ activity?.let { PaosLauncher.clearAutoTurnedOff(it); PaosLauncher.enable(it) } ?: PaosLauncher.openHomeSettings(context); tick++ }) { Text("Dùng PAOS làm màn hình chính") }
            else {
                Button({ com.drtamphuc.aiteam.os.launcher.NenMan.moBang = true; OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.HOME) }) { Text("Hình nền, độ mờ, độ trong suốt") }
                OutlinedButton({ PaosLauncher.openOriginal(context) }) { Text("Mở launcher gốc") }
                OutlinedButton({ activity?.let { PaosLauncher.disable(it) }; tick++ }) { Text("Thôi dùng PAOS (về chế độ thường)") }
            }
            if (PaosLauncher.aliasOn(context) && !isDefault) OutlinedButton({ PaosLauncher.openHomeSettings(context) }) { Text("Chọn trong Cài đặt máy") }
        }
        if (android.os.Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")) Text(
            "Máy Xiaomi/Redmi đời cũ có thể tắt cử chỉ vuốt toàn màn hình khi dùng launcher khác; nếu vậy dùng phím điều hướng hoặc bấm Thôi dùng PAOS.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Bỏ dấu tiếng Việt để tìm ứng dụng gõ không dấu. */
object SkillFold {
    fun fold(s: String): String = com.drtamphuc.aiteam.os.ai.SkillPack.fold(s)
}

/** Cử chỉ thay phím điều hướng + gói biểu tượng + sắp xếp Trang chủ (Cài đặt → Màn hình chính). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherExtrasCard() {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val a11y = remember(tick) { com.drtamphuc.aiteam.os.launcher.GestureBar.serviceOn() }
    var bar by remember { mutableStateOf(com.drtamphuc.aiteam.os.launcher.GestureBar.barOn(context)) }
    var edge by remember { mutableStateOf(com.drtamphuc.aiteam.os.launcher.GestureBar.edgeOn(context)) }
    var arrange by remember { mutableStateOf(false) }
    if (arrange) HomeLayoutDialog { arrange = false }
    Panel {
        val nav = com.drtamphuc.aiteam.os.launcher.SystemNav
        val gOn = remember(tick) { nav.gestureOn(context) }
        val can = remember(tick) { nav.canWrite(context) }
        Text("Điều hướng của máy", style = MaterialTheme.typography.titleSmall)
        Text(
            when (gOn) { true -> "Máy đang dùng cử chỉ toàn màn hình."; false -> "Máy đang dùng 3 phím (≡ ▢ ‹)."; null -> "Chưa đọc được chế độ điều hướng." } +
                if (android.os.Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")) " Khi PAOS làm màn hình chính, máy có thể tự về 3 phím; chọn lại trong trang dưới đây." else "",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton({ nav.openSettings(context) }) { Text("Mở trang Điều hướng của máy") }
        if (can) androidx.compose.material3.Button({
            val ok = nav.setGesture(context, gOn != true)
            android.widget.Toast.makeText(context, if (ok) "Đã đổi. Nếu chưa thấy, mở lại màn hình." else "Máy không cho đổi", android.widget.Toast.LENGTH_SHORT).show(); tick++
        }) { Text(if (gOn == true) "Về 3 phím" else "Ép bật cử chỉ (đã cấp quyền)") }
        var noSnap by remember { mutableStateOf(nav.noSnapshot(context)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Không lưu ảnh màn hình PAOS khi chuyển app", Modifier.weight(1f))
            androidx.compose.material3.Switch(noSnap, { noSnap = it; nav.setNoSnapshot(context, it); (context as? android.app.Activity)?.let { a -> nav.applySnapshot(a) } })
        }
    }
    val congKhai = com.drtamphuc.aiteam.os.Edition.congKhai(context)
    if (!congKhai) Panel {
        Text("Cử chỉ thay phím điều hướng", style = MaterialTheme.typography.titleSmall)
        Text(
            "Vạch dưới đáy: chạm hoặc vuốt lên = về màn hình chính · vuốt lên rồi giữ = ứng dụng gần đây · vuốt ngang = quay lại · giữ lâu = khoanh để tìm. " +
                "Trên Trang chủ: kéo xuống = rèm thông báo, vuốt lên = ngăn ứng dụng, chạm đúp = khoá màn hình.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!a11y) {
            Text("Cần bật Trợ năng PAOS: Cài đặt máy → Trợ năng → Ứng dụng đã tải → PAOS → Bật.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            OutlinedButton({ runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Mở cài đặt Trợ năng") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Thanh vuốt dưới đáy", Modifier.weight(1f).padding(end = 12.dp))
            androidx.compose.material3.Switch(bar, { bar = it; com.drtamphuc.aiteam.os.launcher.GestureBar.set(context, bar = it) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Vuốt từ mép trái/phải để quay lại", Modifier.weight(1f).padding(end = 12.dp))
            androidx.compose.material3.Switch(edge, { edge = it; com.drtamphuc.aiteam.os.launcher.GestureBar.set(context, edge = it) })
        }
    }
    Panel {
        val oem = com.drtamphuc.aiteam.os.launcher.OemTweaks
        val isHome = remember(tick) { PaosLauncher.isDefault(context) }
        val battery = remember(tick) { oem.batteryFree(context) }
        val autostart = remember(tick) { oem.hasAutostartScreen(context) }
        Text("Độ ổn định trên máy này (${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL})", style = MaterialTheme.typography.titleSmall)
        @Composable fun check(ok: Boolean, label: String, fix: String?, onFix: () -> Unit) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (ok) "✓" else "!", color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(end = 8.dp))
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (!ok && fix != null) androidx.compose.material3.TextButton(onFix) { Text(fix) }
            }
        }
        check(isHome, "PAOS là màn hình chính", "Đặt", { PaosLauncher.openHomeSettings(context) })
        if (!congKhai) check(a11y, "Trợ năng PAOS (cử chỉ, khoá màn hình)", "Bật", { runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } })
        check(battery, "Không bị tối ưu pin (máy không tự tắt PAOS)", "Cho phép", { oem.askBattery(context) })
        val pushAge = remember(tick) { (System.currentTimeMillis() - context.getSharedPreferences("aiteam_notify", android.content.Context.MODE_PRIVATE).getLong("ok_t", 0L)) / 1000 }
        check(pushAge in 0..120, if (pushAge in 0..120) "Thông báo đang nhận kịp thời (cập nhật $pushAge giây trước)" else "Thông báo đã im quá 2 phút — máy có thể đã tắt PAOS nền", "Sửa", { oem.openAutostart(context) })
        if (autostart) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tự khởi động / chạy nền của hãng: bật cho PAOS", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.TextButton({ oem.openAutostart(context) }) { Text("Mở") }
        }
    }
    Panel {
        Text("Biểu tượng ứng dụng", style = MaterialTheme.typography.titleSmall)
        val packs = remember(tick) { com.drtamphuc.aiteam.os.launcher.IconPacks.installed(context) }
        var cur by remember { mutableStateOf(com.drtamphuc.aiteam.os.launcher.IconPacks.current(context)) }
        var shape by remember { mutableStateOf(com.drtamphuc.aiteam.os.launcher.IconPacks.shape(context)) }
        Text("Gói biểu tượng (chuẩn ADW/Nova, vd. Lawnicons, Pixel Icon Pack — cài từ Play rồi chọn ở đây):", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.FilterChip(cur.isEmpty(), { cur = ""; com.drtamphuc.aiteam.os.launcher.IconPacks.choose(context, "") }, { Text("Mặc định") })
            packs.forEach { (pkg, label) -> androidx.compose.material3.FilterChip(cur == pkg, { cur = pkg; com.drtamphuc.aiteam.os.launcher.IconPacks.choose(context, pkg) }, { Text(label) }) }
        }
        if (packs.isEmpty()) Text("Máy chưa cài gói biểu tượng nào.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Khung biểu tượng (đồng bộ app khác hãng):", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.drtamphuc.aiteam.os.launcher.IconShape.entries.forEach { s ->
                androidx.compose.material3.FilterChip(shape == s, { shape = s; com.drtamphuc.aiteam.os.launcher.IconPacks.chooseShape(context, s) }, { Text(s.label) })
            }
        }
    }
    Panel {
        Text("Trang chủ PAOS", style = MaterialTheme.typography.titleSmall)
        Text("Đổi thứ tự và ẩn/hiện các khối trên Trang chủ.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton({ arrange = true }) { Text("Sắp xếp Trang chủ") }
    }
}
