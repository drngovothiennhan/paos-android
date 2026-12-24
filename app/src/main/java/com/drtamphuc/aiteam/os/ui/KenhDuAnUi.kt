package com.drtamphuc.aiteam.os.ui

import android.content.SharedPreferences
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Cập nhật cả khi một lượt trả lời xong mà số lượt trong chat không đổi. */
@Composable
internal fun nhoSoKenh(): Pair<KenhDuAn, List<LichSuTroLy.Cuoc>> {
    val ctx = LocalContext.current.applicationContext
    val prefs = remember(ctx) { LichSuTroLy.prefs(ctx) }
    var ds by remember(ctx) { mutableStateOf(LichSuTroLy.tai(ctx)) }
    var kenh by remember(ctx) { mutableStateOf(LichSuTroLy.kenh(ctx)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "ds") ds = LichSuTroLy.tai(ctx)
            if (key == null || key == "kenh") kenh = LichSuTroLy.kenh(ctx)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    // D03: mở Trợ lý/lịch sử thì kéo lượt mới từ máy chủ (cách nhau ≥ 60 giây); gộp xong, bộ nghe ở trên tự cập nhật.
    LaunchedEffect(ctx) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.drtamphuc.aiteam.os.data.DongBoTroLy.keo(ctx) } }
    }
    return kenh to ds
}

@Composable
private fun DatTenKenh(kenh: KenhDuAn, sua: String?, dong: () -> Unit, chon: (String) -> Unit) {
    val ctx = LocalContext.current
    var ten by remember(sua) { mutableStateOf(kenh.ten[sua].orEmpty()) }
    val hopLe = kenh.tenHopLe(ten, sua) != null
    // Lịch sử có thể đã ở trong hộp thoại. Nhập tại chỗ để không chồng hai cửa sổ.
    androidx.activity.compose.BackHandler(onBack = dong)
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(ten, { ten = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(if (sua == null) "Tên kênh" else "Tên kênh mới") },
            isError = ten.isNotBlank() && !hopLe)
        Text(if (!hopLe && ten.isNotBlank()) "Chọn tên khác, không trùng và tối đa 48 ký tự."
            else "Kênh chỉ gom lịch sử trên máy. AI không tự đọc các cuộc khác trong kênh.",
            style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(dong) { Text("Hủy") }
            TextButton({
                LichSuTroLy.datTenKenh(ctx, ten, sua)?.let { id -> chon(id); dong() }
            }, enabled = hopLe) { Text(if (sua == null) "Tạo kênh" else "Lưu") }
        }
    }
}

@Composable
private fun DanhSachKenh(kenh: KenhDuAn, loc: Boolean, dong: () -> Unit, chon: (String?) -> Unit) {
    fun bam(id: String?) { dong(); chon(id) }
    if (loc) DropdownMenuItem(text = { Text("Mọi thứ") }, onClick = { bam(null) })
    DropdownMenuItem(text = { Text(if (loc) "Chưa xếp" else "Bỏ khỏi kênh") }, onClick = { bam("") })
    kenh.ten.entries.sortedBy { it.value.lowercase() }.forEach { (id, ten) ->
        DropdownMenuItem(text = { Text(ten, maxLines = 2, overflow = TextOverflow.Ellipsis) }, onClick = { bam(id) })
    }
}

@Composable
internal fun LocKenh(kenh: KenhDuAn, loc: String?, chon: (String?) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var tao by remember { mutableStateOf(false) }
    var sua by remember { mutableStateOf(false) }
    if (tao || sua) {
        DatTenKenh(kenh, if (sua) loc else null, { tao = false; sua = false }, chon)
        return
    }
    val nhan = if (loc == "") "Chưa xếp" else kenh.ten[loc] ?: "Mọi thứ"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedButton({ menu = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                // Chữ và mũi tên đi liền nhau, nằm giữa khung.
                Text(nhan, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(" ▾")
            }
            DropdownMenu(menu, { menu = false }, modifier = Modifier.heightIn(max = 350.dp)) {
                if (loc != null && loc in kenh.ten) {
                    DropdownMenuItem(text = { Text("Đổi tên kênh") }, onClick = { menu = false; sua = true })
                }
                DanhSachKenh(kenh, true, { menu = false }, chon)
            }
        }
        TextButton({ tao = true }) { Text("+ Kênh") }
    }
}

/** Nút ⋯ ở mỗi cuộc: cho vào kênh hoặc xoá. Gom một chỗ để danh sách chỉ còn tên cuộc, dễ dò. */
@Composable
internal fun XepKenh(kenh: KenhDuAn, cuoc: LichSuTroLy.Cuoc, onXoa: () -> Unit) {
    val ctx = LocalContext.current
    var menu by remember(cuoc.id) { mutableStateOf(false) }
    var tao by remember(cuoc.id) { mutableStateOf(false) }
    if (tao) androidx.compose.material3.AlertDialog(
        onDismissRequest = { tao = false }, title = { Text("Kênh mới") },
        text = { DatTenKenh(kenh, null, { tao = false }) { id -> LichSuTroLy.xepKenh(ctx, cuoc, id) } }, confirmButton = {},
    )
    Box {
        androidx.compose.material3.IconButton({ menu = true }, Modifier.semantics { contentDescription = "Tuỳ chọn cho " + cuoc.tieuDe }) { ChuHinh("⋯", style = MaterialTheme.typography.titleMedium) }
        DropdownMenu(menu, { menu = false }, modifier = Modifier.heightIn(max = 350.dp)) {
            DropdownMenuItem(text = { Text("Xoá cuộc này", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onXoa() })
            androidx.compose.material3.HorizontalDivider()
            Text("Cho vào kênh", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (kenh.ten.isNotEmpty()) DanhSachKenh(kenh, false, { menu = false }) { id -> if (id != null) LichSuTroLy.xepKenh(ctx, cuoc, id) }
            DropdownMenuItem(text = { Text("Tạo kênh mới") }, onClick = { menu = false; tao = true })
        }
    }
}

/** Tên kênh của một cuộc để ghi cạnh giờ; chưa xếp thì trống. */
internal fun KenhDuAn.nhanCua(cuoc: LichSuTroLy.Cuoc) = ten[gan[cuoc.maGoc]]?.let { " · $it" }.orEmpty()

/**
 * Thanh Kênh dự án (Channel Pill Bar) kiểu Duet hiển thị ngay trên đầu màn Trợ lý:
 * cho phép chuyển nhanh giữa "Mọi thứ" và từng kênh dự án bằng 1 chạm hoặc tạo kênh mới ngay tại chỗ.
 */
@Composable
internal fun ThanhKenhNhanh(
    kenh: KenhDuAn,
    ds: List<LichSuTroLy.Cuoc>,
    loc: String?,
    chon: (String?) -> Unit,
    onMoLichSu: () -> Unit,
) {
    var tao by remember { mutableStateOf(false) }
    if (tao) {
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Box(Modifier.padding(12.dp)) {
                DatTenKenh(kenh, null, { tao = false }) { id -> chon(id); onMoLichSu() }
            }
        }
        return
    }
    val demTheoKenh = remember(ds, kenh) {
        ds.groupingBy { kenh.gan[it.maGoc].orEmpty() }.eachCount()
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = loc == null,
            onClick = { chon(null) },
            label = { Text("Mọi thứ (${ds.size})", style = MaterialTheme.typography.labelMedium) },
        )
        kenh.ten.entries.sortedBy { it.value.lowercase() }.forEach { (id, ten) ->
            val n = demTheoKenh[id] ?: 0
            FilterChip(
                selected = loc == id,
                onClick = { chon(id); onMoLichSu() },
                label = { Text(if (n > 0) "# $ten ($n)" else "# $ten", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
            )
        }
        AssistChip(
            onClick = { tao = true },
            label = { Text("+ Kênh", style = MaterialTheme.typography.labelMedium) },
        )
    }
}
