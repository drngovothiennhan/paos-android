package com.drtamphuc.aiteam.os.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.drtamphuc.aiteam.AIAccessibilityService
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ngay.NhoNhanh
import com.drtamphuc.aiteam.os.ngay.PhimNong

/** Công tắc "Chụp màn hình là PAOS nhớ": dùng chung ở Không gian và Cài đặt. Không cần Trợ năng, chỉ cần cho xem ảnh. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ChupLaNho() {
    val c = LocalContext.current
    var bat by remember { mutableStateOf(NhoNhanh.bat(c)) }
    var het by remember { mutableStateOf(NhoNhanh.giuHet(c)) }
    var tuChoi by remember { mutableStateOf(false) }
    val xin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (KhongGian.coQuyenAnh(c)) { NhoNhanh.datBat(c, true); bat = true; tuChoi = false } else tuChoi = true }
    fun doi(b: Boolean) {
        if (b && !KhongGian.coQuyenAnh(c)) { xin.launch(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE); return }
        NhoNhanh.datBat(c, b); bat = b
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Chụp màn hình là PAOS nhớ", style = MaterialTheme.typography.titleMedium)
                Text("Đọc chữ ngay trên máy. Có hạn nộp hay lịch hẹn thì mời thêm một chạm, có chữ nước ngoài thì mời dịch.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(bat, { doi(it) }, Modifier.nhan("Chụp màn hình là PAOS nhớ"))
        }
        if (tuChoi) Text("Cần cho PAOS xem tất cả ảnh thì mới đọc được ảnh chụp. Không cho thì vẫn dùng Chia sẻ, chọn Lưu vào PAOS.", style = MaterialTheme.typography.bodySmall)
        if (bat) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(het, { het = true; NhoNhanh.datGiuHet(c, true) }, { Text("Giữ mọi ảnh chụp") })
            FilterChip(!het, { het = false; NhoNhanh.datGiuHet(c, false) }, { Text("Chỉ giữ ảnh có việc") })
        }
    }
}

/** Trang phím riêng của máy, nếu máy có và cho app khác mở. */
private fun phimRieng(c: android.content.Context): Intent? = Intent("com.oplus.gesture.StartActionButtonSettingsActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    .takeIf { Build.MANUFACTURER.lowercase() in listOf("oppo", "oneplus", "realme") }

/** Cài đặt → Phím tắt: chọn phím âm lượng nào và mỗi nhịp nhấn làm gì. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ThePhimNong() {
    val c = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    if (Edition.congKhai(c)) { Panel {
        ChupLaNho()
        Text("Chép lời nhanh", style = MaterialTheme.typography.titleMedium)
        Text("Kéo rèm Cài đặt nhanh, bấm Sửa rồi thêm ô Chép lời.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton({ PhimNong.moNghe(c, false) }) { Text("Thử chép lời") }
    }; return }
    Panel {
        ChupLaNho()
        val rieng = remember { phimRieng(c) }
        Text(if (rieng != null) "Máy có phím riêng ở cạnh: đặt phím đó thành Chụp ảnh màn hình trong cài đặt của máy. Từ đó giữ phím là PAOS nhớ, không cần Trợ năng."
            else "Chụp như bình thường: nhấn Nguồn cùng Giảm âm lượng, hoặc cử chỉ chụp màn hình của máy. Không cần Trợ năng.", style = MaterialTheme.typography.bodyMedium)
        if (rieng != null) OutlinedButton({
            // Có máy không cho app khác mở thẳng trang phím: mở Cài đặt và chỉ chỗ.
            if (runCatching { c.startActivity(rieng) }.isFailure) {
                runCatching { c.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                android.widget.Toast.makeText(c, "Tìm Snap Key, chọn Chụp ảnh màn hình", android.widget.Toast.LENGTH_LONG).show()
            }
        }) { Text("Mở cài đặt phím") }
    }
    val coQuyen = remember(tick) { AIAccessibilityService.isOn() }
    val bat = remember(tick) { PhimNong.bat(c) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Phím âm lượng làm phím tắt", style = MaterialTheme.typography.titleMedium)
                Text("Tùy chọn thêm: nhấn 2 lần, 3 lần hoặc giữ lâu. Cần Trợ năng.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(bat, { PhimNong.datBat(c, it); tick++ }, Modifier.nhan("Phím âm lượng làm phím tắt"))
        }
        if (bat && !coQuyen) {
            Text("Còn một bước: bật Trợ năng PAOS để nhận được phím. PAOS chỉ nghe đúng phím đã chọn và chỉ chụp màn hình khi bấm phím.", style = MaterialTheme.typography.bodyMedium)
            Button({ runCatching { c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Mở cài đặt Trợ năng") }
        }
        if (bat) {
            val phim = remember(tick) { PhimNong.phim(c) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PhimNong.Phim.entries.forEach { p -> FilterChip(phim == p, { PhimNong.datPhim(c, p); tick++ }, { Text(p.nhan) }) } }
            PhimNong.Nhip.entries.forEach { n ->
                val v = remember(tick) { PhimNong.viec(c, n) }
                var mo by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.nhan, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    androidx.compose.foundation.layout.Box {
                        OutlinedButton({ mo = true }) { Text(v.nhan) }
                        DropdownMenu(mo, { mo = false }) { PhimNong.Viec.entries.forEach { x -> DropdownMenuItem({ Text(x.nhan) }, { mo = false; PhimNong.datViec(c, n, x); tick++ }) } }
                    }
                }
            }
            Text("Nhấn một lần vẫn chỉnh âm lượng. Khi đang gọi, đang khoá máy hoặc mở máy ảnh, phím chạy như bình thường.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
