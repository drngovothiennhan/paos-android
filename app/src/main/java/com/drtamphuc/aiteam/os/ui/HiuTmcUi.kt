package com.drtamphuc.aiteam.os.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.hoc.HiuTmc
import com.drtamphuc.aiteam.os.hoc.LichTruong
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.OneUni
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Một chỗ cho sinh viên HIU: lịch học và lịch thi 7 ngày tới, dịch vụ và tìm bài trên hiutmc.com. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HiuTmcScreen(@Suppress("UNUSED_PARAMETER") repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val nay = LocalDate.now()
    val nhip = remember(HocState.tick) { NhipHoc.tai(context) }
    val luc = remember(HocState.tick) { LichTruong.luc(context) }
    var cachKhac by rememberSaveable { mutableStateOf(false) }
    var moTkb by rememberSaveable { mutableStateOf(false) }
    var tim by rememberSaveable { mutableStateOf("") }
    val tin by produceState(emptyList<HiuTmc.Tin>()) { value = withContext(Dispatchers.IO) { HiuTmc.tin() } }
    if (moTkb) ThoiKhoaBieuDialog { moTkb = false }
    fun mo(url: String) { if (!HiuTmc.mo(context, url)) Toast.makeText(context, "Máy chưa có trình duyệt", Toast.LENGTH_SHORT).show() }
    fun timBai() { if (tim.isNotBlank()) mo(HiuTmc.timUrl(tim)) }

    Page("HIU TMC") {
        item("lich") {
            Panel {
                Text("Lịch 7 ngày tới", style = MaterialTheme.typography.titleSmall)
                val ngay = (0L..6L).map { nay.plusDays(it) }.map { it to nhip.ngay(it) }.filter { it.second.isNotEmpty() }
                if (ngay.isEmpty()) Text(if (nhip.trong) "Chưa có lịch. Có lịch rồi, PAOS nhắc trước giờ học 30 phút và nhắc thi từ tối hôm trước." else "7 ngày tới không có buổi học nào.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ngay.forEach { (n, ds) ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(if (n == nay) "Hôm nay" else "${ThoiKhoaBieu.tenThu(n.dayOfWeek.value)} ${n.dayOfMonth}/${n.monthValue}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        ds.forEach { b ->
                            Text((if (b.thi) "Thi " else "") + b.mon, style = MaterialTheme.typography.bodyLarge, color = if (b.thi) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            Text(listOf(b.gio(), b.cho()).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = mauHinhThuc(b))
                            if (b.truc && n == nay && b.kt > LocalDateTime.now().let { it.hour * 60 + it.minute }) NutVaoLop(b.mon, b.link)
                        }
                    }
                }
                nhip.thiKe(LocalDateTime.now())?.takeIf { it.second.toLocalDate() > nay.plusDays(6) }?.let { (b, den) ->
                    Text("Thi gần nhất: ${b.mon}, ${den.dayOfMonth}/${den.monthValue} · ${b.gio()}", style = MaterialTheme.typography.bodyMedium)
                }
                // Buổi hôm nay đã báo kết thúc, kể cả đã ẩn khỏi Trang chủ: bấm nhầm thì mở lại được.
                remember(HocState.tick) { com.drtamphuc.aiteam.os.hoc.KetThucLop.tai(context)
                    // Cùng một buổi có thể được ghi hai tên ("Noi co so 2", "Nội cơ sở II"): giữ tên đủ dấu.
                    .sortedByDescending { m -> m.mon.count { it.code > 127 } }.distinctBy { it.gio() } }.forEach { m ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("${m.mon} kết thúc lúc ${m.gio()}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        if (!m.tuBot) TextButton({ com.drtamphuc.aiteam.os.hoc.KetThucLop.moLai(context, m.khoa); lamMoiLich() }) { Text("Mở lại") }
                    }
                }
                if (luc > 0) {
                    val khi = Instant.ofEpochMilli(luc).atZone(ZoneId.systemDefault())
                    val cu = java.time.temporal.ChronoUnit.DAYS.between(khi.toLocalDate(), nay)
                    Text("Lịch trường cập nhật ${"%02d:%02d".format(khi.hour, khi.minute)} ngày ${khi.dayOfMonth}/${khi.monthValue}" + if (cu >= 7) ". Đã $cu ngày, nên lấy lại." else "",
                        style = MaterialTheme.typography.bodySmall, color = if (cu >= 7) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                NoiGoogleLich()
                TextButton({ cachKhac = !cachKhac }) { Text(if (cachKhac) "Ẩn cách khác" else "Cách khác") }
                if (cachKhac) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ moTkb = true }) { Text("Dán thời khoá biểu") }
                    TextButton({ go(Screen.SCAN) }) { Text("Lấy từ ảnh chụp lịch") }
                    if (luc > 0) TextButton({ LichTruong.xoa(context); lamMoiLich() }) { Text("Xoá lịch trường trên máy") }
                }
            }
        }
        item("tai-khoan") { NoiHiuTmc() }
        item("tim") {
            Panel {
                Text("Tìm trên hiutmc.com", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(tim, { tim = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Môn học, bài học, công cụ") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { timBai() }))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ timBai() }, enabled = tim.isNotBlank()) { Text("Tìm") }
                    // Trang HIU chỉ tìm theo tên môn, bài; từng huyệt, vị thuốc thì PAOS trả lời ngay.
                    OutlinedButton({ Handoff.text = "Giải thích giúp tôi: ${tim.trim()}"; go(Screen.ASSISTANT) }, enabled = tim.isNotBlank()) { Text("Hỏi PAOS") }
                    // Môn sắp học: ôn trước chỉ một chạm.
                    val mon = (nhip.dangHoc(LocalDateTime.now()) ?: nhip.keTiep(LocalDateTime.now())?.first)?.mon
                    if (mon != null) OutlinedButton({ mo(HiuTmc.timUrl(mon)) }) { Text("Ôn trước: $mon") }
                }
            }
        }
        if (tin.isNotEmpty()) item("tin") {
            Panel {
                Text("Tin từ HIU TMC", style = MaterialTheme.typography.titleSmall)
                tin.forEach { t -> TextButton({ mo(t.url) }) { Text(listOf(t.ten, t.phu).filter { it.isNotBlank() }.joinToString("\n")) } }
            }
        }
        HiuTmc.DS.chunked(2).forEach { hang ->
            item(hang[0].ten) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    hang.forEach { d ->
                        Panel(Modifier.weight(1f), onClick = { mo(HiuTmc.GOC + d.duong) }) {
                            Text(d.ten, style = MaterialTheme.typography.titleSmall)
                            Text(d.moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** Nối lịch One Uni qua Google Lịch: chỉ xin quyền đọc lịch, sau đó tự cập nhật. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoiGoogleLich() {
    val context = LocalContext.current
    var lan by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var tuChoi by rememberSaveable { mutableStateOf(false) }
    var chonLich by rememberSaveable { mutableStateOf(false) }
    val xin = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
        tuChoi = !it; lan++; LichMayState.tick++
    }
    // Mở màn này hoặc quay lại từ One Uni là đọc lại ngay.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { lan++; onPauseOrDispose {} }
    val coQuyen = remember(lan) { com.drtamphuc.aiteam.os.device.LichMay.coQuyen(context) }
    var so by remember { mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(lan) {
        val truoc = LichTruong.tai(context)
        so = withContext(Dispatchers.IO) { runCatching { com.drtamphuc.aiteam.os.hoc.LichGoogle.dongBo(context.applicationContext) }.getOrDefault(0) }
        if (LichTruong.tai(context) != truoc) lamMoiLich()
    }
    val nho = MaterialTheme.typography.bodySmall
    val mo = MaterialTheme.colorScheme.onSurfaceVariant
    if (!coQuyen) {
        Text("Bật đồng bộ Google Lịch trong One Uni, rồi cho PAOS đọc lịch trên máy. PAOS chỉ đọc, không sửa lịch.", style = nho, color = mo)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ xin.launch(android.Manifest.permission.READ_CALENDAR) }) { Text("Dùng Google Lịch") }
            if (tuChoi) TextButton({
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))) }
            }) { Text("Mở cài đặt quyền") }
        }
        return
    }
    when (so) {
        null -> Text("Đang đọc Google Lịch…", style = nho, color = mo)
        0 -> Text("Chưa thấy buổi học trong Google Lịch. Bật đồng bộ trong One Uni bằng đúng tài khoản Google đang dùng trên máy này. Đã bật rồi thì chọn đúng lịch của trường.", style = nho, color = mo)
        else -> Text("Đang lấy từ Google Lịch, tự cập nhật.", style = nho, color = mo)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (so == 0 && OneUni.coApp(context)) Button({ OneUni.mo(context) }) { Text("Mở One Uni") }
        if (so != null) TextButton({ chonLich = true }) { Text("Chọn lịch") }
        if (so == 0) TextButton({ so = null; lan++ }) { Text("Kiểm tra lại") }
    }
    if (chonLich) {
        val ds = remember { com.drtamphuc.aiteam.os.device.LichMay.danhSachLich(context).orEmpty() }
        val dang = com.drtamphuc.aiteam.os.hoc.LichGoogle.lichDaChon(context)
        fun chon(id: Long?) { com.drtamphuc.aiteam.os.hoc.LichGoogle.chon(context, id); chonLich = false; so = null; lan++ }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { chonLich = false },
            title = { Text("Lịch nào là của trường?") },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    TextButton({ chon(null) }) { Text("Tự nhận buổi học" + if (dang == null) " (đang chọn)" else "") }
                    ds.forEach { l -> TextButton({ chon(l.id) }) { Text(listOf(l.ten, l.taiKhoan).filter { it.isNotBlank() }.distinct().joinToString("\n") + if (l.id == dang) " (đang chọn)" else "") } }
                }
            },
            confirmButton = { TextButton({ chonLich = false }) { Text("Đóng") } },
        )
    }
}
