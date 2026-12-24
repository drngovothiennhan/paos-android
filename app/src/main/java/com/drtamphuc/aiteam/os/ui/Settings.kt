package com.drtamphuc.aiteam.os.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.ota.Updater
import kotlinx.coroutines.launch

/** Cài đặt PAOS: giao diện (màu, sáng/tối, cỡ chữ), thông tin phiên bản và cập nhật, tình trạng thông báo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val update by Updater.state.collectAsStateWithLifecycle()
    var checked by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var daXinThongBao by rememberSaveable { mutableStateOf(false) }
    val xinThongBao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        daXinThongBao = true
        refresh++
    }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose {}
    }
    val code = remember { Updater.installedCode(context) }
    val version = remember { Updater.installedVersion(context) }
    LaunchedEffect(context) { RobotLook.load(context.applicationContext) }

    var moGiaoDien by rememberSaveable { mutableStateOf(false) }
    var moAi by rememberSaveable { mutableStateOf(false) }
    var moPhim by rememberSaveable { mutableStateOf(false) }
    var moMan by rememberSaveable { mutableStateOf(false) }

    var moKhongGian by rememberSaveable { mutableStateOf(false) }
    var moDock by rememberSaveable { mutableStateOf(false) }
    if (moKhongGian) HomeProfileDialog { moKhongGian = false }
    if (moDock) DockDialog { moDock = false }
    LaunchedEffect(context) { HomeProfile.load(context) }

    Page("Cài đặt") {
        item("che-do") { Panel {
            val don = com.drtamphuc.aiteam.os.launcher.CheDo.doc(context)
            Text("Cách dùng PAOS", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.FilterChip(don, { com.drtamphuc.aiteam.os.launcher.CheDo.dat(context, true) }, { Text("Đơn giản") })
                androidx.compose.material3.FilterChip(!don, { com.drtamphuc.aiteam.os.launcher.CheDo.dat(context, false) }, { Text("Đầy đủ") })
            }
            Text(if (don) "Chỉ hiện những mục dùng hằng ngày." else "Hiện mọi tính năng, tự sắp xếp theo ý bạn ở mục Thêm.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        item("ket-noi") { HangCai(R.drawable.lu_web, "Kết nối của tôi", "Tài khoản, lịch, AI và máy chủ") { go(Screen.TOOLS) } }
        item("kho-tri-thuc") { HangCai(R.drawable.lu_book_open, "Kho tri thức và kỹ năng", "Nguồn để AI trả lời theo tài liệu của bạn") { go(Screen.KNOWLEDGE) } }
        item("paos-preview") {
            Panel(onClick = { moGiaoDien = !moGiaoDien }) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PaosRobot(RobotState.IDLE, 52.dp) {}
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Dấu ấn PAOS", style = MaterialTheme.typography.titleMedium)
                        Text("${Look.skin.label} · ${Look.spec.iconStyle.label} · ${Look.spec.motionStyle.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${Look.mode.label} · chữ ${Look.size.label} · robot ${RobotLook.face.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton({ moGiaoDien = !moGiaoDien }) { Text(if (moGiaoDien) "Thu gọn" else "Tuỳ biến") }
                }
            }
        }
        item("nhom-giao-dien") { NhomMo("Giao diện, thông báo và robot", "Màu, sáng tối, cỡ chữ, thông báo, bóng chat, mặt robot", moGiaoDien) { moGiaoDien = !moGiaoDien } }
        if (moGiaoDien) {
            item { TheSaoLuu() }
            item { SectionLabel("Giao diện") }
            item {
                Panel {
                    Text("Bộ giao diện", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Skin.entries.forEach { s ->
                            val on = Look.skin == s
                            val sp = s.spec()
                            val cardShape = androidx.compose.foundation.shape.RoundedCornerShape(sp.cardDp.coerceIn(10, 22).dp)
                            Column(
                                Modifier.weight(1f).widthIn(min = 100.dp).clip(cardShape).clickable { Look.pick(context, s) }
                                    .paosPressScale(haptic = true)
                                    .background(if (on) s.soft else s.paper)
                                    .border(if (on) 2.dp else 1.dp, if (on) s.main else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), cardShape)
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                PaosIconBadge(
                                    icon = R.drawable.lu_sparkles,
                                    size = 40.dp,
                                    iconSize = 20.dp,
                                    tint = s.main,
                                    style = sp.iconStyle,
                                    accent2 = sp.accent2,
                                )
                                Text(s.label, style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color(0xFF15201D), maxLines = 1)
                                Text(
                                    "${sp.iconStyle.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = s.main,
                                    maxLines = 1,
                                )
                                Text(
                                    if (on) "Đang dùng" else sp.motionStyle.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (on) s.main else androidx.compose.ui.graphics.Color(0xFF5D6B66),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Text(Look.skin.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text("Sáng hay tối", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Mode.entries.forEach { m -> FilterChip(Look.mode == m, { Look.pick(context, m) }, label = { Text(m.label) }) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Cỡ chữ", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextSize.entries.forEach { t -> FilterChip(Look.size == t, { Look.pick(context, t) }, label = { Text(t.label) }) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Hiệu ứng chuyển động", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(Look.hieuUngApp, { Look.datHieuUngApp(context, !Look.hieuUngApp) }, label = { Text("Trong app và robot widget") })
                    }
                }
            }

            item { SectionLabel("Thông báo") }
            item {
                val enabled = remember(refresh) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
                val battery = remember(refresh) { ignoringBatteryOptimizations(context) }
                Panel {
                    InfoRow("Thông báo của PAOS", if (enabled) "Đang bật" else "Đang tắt")
                    InfoRow("Chạy nền không bị dừng", if (battery) "Đã cho phép" else "Chưa. Máy có thể dừng PAOS khi tắt màn hình")
                    Text(
                        "PAOS giữ kết nối với máy chủ: có tin là hiện ngay (thường dưới 1–2 giây khi có mạng). Hai mục trên cần bật thì thông báo mới đến đúng lúc.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!enabled) OutlinedButton({
                            if (Build.VERSION.SDK_INT >= 33 && !daXinThongBao) xinThongBao.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else openNotificationSettings(context)
                        }) { Text("Bật thông báo") }
                        if (!battery) OutlinedButton({ askBattery(context); refresh++ }) { Text("Cho chạy nền") }
                        OutlinedButton({ com.drtamphuc.aiteam.NotifyPollService.sendTest(context) }, enabled = enabled) { Text("Gửi thử một thông báo") }
                        if (com.drtamphuc.aiteam.os.launcher.OemTweaks.hasAutostartScreen(context)) OutlinedButton({ openAutostart(context) }) { Text("Tự khởi động") }
                    }
                    var nhanh by remember { mutableStateOf(com.drtamphuc.aiteam.NotifyPollService.nhanh(context)) }
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                            Text("Giữ máy luôn thức để nhận tin", style = MaterialTheme.typography.bodyLarge)
                            Text("Chỉ bật khi tin hay tới chậm lúc tắt màn hình. Máy sẽ ấm hơn và hao pin hơn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        androidx.compose.material3.Switch(nhanh, { nhanh = it; com.drtamphuc.aiteam.NotifyPollService.datNhanh(context, it) })
                    }
                }
            }
            item("giong-doc") { ChonGiongDoc() }
            item { SectionLabel("Bóng chat robot") }
            item {
                var cheDo by remember { mutableStateOf(com.drtamphuc.aiteam.FloatingBubbleService.cheDo(context)) }
                var canOverlay by remember(refresh) { mutableStateOf(android.provider.Settings.canDrawOverlays(context)) }
                Panel {
                    Text("Robot nổi trên màn hình, giống robot trong app. Có thông báo là robot nhảy lên kèm nội dung; chạm vào để trả lời hoặc ra lệnh ngay.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("luon" to "Luôn hiện", "khi_co_tb" to "Chỉ khi có thông báo", "tat" to "Tắt").forEach { (id, ten) ->
                            androidx.compose.material3.FilterChip(cheDo == id, {
                                cheDo = id; com.drtamphuc.aiteam.FloatingBubbleService.datCheDo(context, id)
                                val i = Intent(context, com.drtamphuc.aiteam.FloatingBubbleService::class.java)
                                when {
                                    id == "luon" && canOverlay -> androidx.core.content.ContextCompat.startForegroundService(context, i)
                                    else -> context.startService(i.setAction(com.drtamphuc.aiteam.FloatingBubbleService.ACTION_STOP))
                                }
                            }, { Text(ten) })
                        }
                    }
                    if (!canOverlay && cheDo != "tat") {
                        Text("Cần cho phép “Hiển thị trên ứng dụng khác” để robot nổi được.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        OutlinedButton({
                            context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); refresh++
                        }) { Text("Cho phép hiển thị") }
                    }
                    OutlinedButton({ com.drtamphuc.aiteam.FloatingBubbleService.incoming(context, "PAOS: thử bóng robot", "Thấy robot nhảy lên và dòng này nghĩa là bóng đang hoạt động. Chạm để ra lệnh.", false) }) { Text("Thử bóng robot") }
                }
            }
            item { SectionLabel("Mặt robot") }
            item { RobotPickerPanel() }
        }
        item("nhom-phim") { NhomMo("Phím nhanh và trợ lý", "Chụp là nhớ, phím tắt", moPhim) { moPhim = !moPhim } }
        if (moPhim) {
            item("phim-nong") { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { ThePhimNong() } }
        }
        if (com.drtamphuc.aiteam.os.data.LuuVeMay.hoTro()) item("luu-ve-may") {
            var luu by remember { mutableStateOf(com.drtamphuc.aiteam.os.data.LuuVeMay.bat(context)) }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tự lưu tệp và ảnh về máy", style = MaterialTheme.typography.titleSmall)
                        Text("Word, Excel, PowerPoint, PDF vào Tải xuống › PAOS; ảnh vào album PAOS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Switch(luu, { luu = it; com.drtamphuc.aiteam.os.data.LuuVeMay.datBat(context, it) }, Modifier.nhan("Tự lưu tệp và ảnh về máy"))
                }
            }
        }
        item("nhom-man") { NhomMo("Màn hình chính", "Các khối, thanh điều hướng, dùng PAOS làm màn hình chính", moMan) { moMan = !moMan } }
        if (moMan) {
        item("khong-gian") {
            Panel(onClick = { moKhongGian = true }) {
                Text("Không gian Trang chủ", style = MaterialTheme.typography.titleMedium)
                Text(HomeProfile.selected?.let(HomeProfile::displayName) ?: "Đang tắt", style = MaterialTheme.typography.bodySmall)
            }
        }
        item("dock") {
            Panel(onClick = { moDock = true }) {
                Text("Thanh điều hướng", style = MaterialTheme.typography.titleMedium)
                Text("Chọn và sắp xếp các mục giữa Hôm nay và Thêm", style = MaterialTheme.typography.bodySmall)
            }
        }
            item("launcher") { LauncherCard() }
            item("launcher-them") { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { LauncherExtrasCard() } }
        }
        item("nhom-ai") { NhomMo("Tính năng AI", "Khóa AI riêng, học thói quen, điều khoản và công cụ", moAi) { moAi = !moAi } }
        if (moAi) {
            item("slide-gemini") {
                var mo by remember { mutableStateOf(false) }
                HangCai(R.drawable.lu_sparkles, "Lấy khóa Gemini miễn phí", "5 bước có hình, khoảng 30 giây") { mo = true }
                if (mo) HopSlideGemini(onDong = { mo = false })
            }
            item {
                val ctx = LocalContext.current.applicationContext
                var open by remember { mutableStateOf(false) }
                Panel(onClick = { open = true }) {
                    Text(com.drtamphuc.aiteam.os.ai.PhapLy.TIEU_DE, style = MaterialTheme.typography.titleSmall)
                    Text(if (com.drtamphuc.aiteam.os.ai.PhapLy.daDongY(ctx)) "Đã đồng ý. Chạm để đọc lại." else "Chưa đồng ý. Chạm để đọc.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (open) androidx.compose.material3.AlertDialog(onDismissRequest = { open = false }, title = { Text(com.drtamphuc.aiteam.os.ai.PhapLy.TIEU_DE) }, text = { Text(com.drtamphuc.aiteam.os.ai.PhapLy.NOI_DUNG) },
                    confirmButton = { Button({ com.drtamphuc.aiteam.os.ai.PhapLy.dongY(ctx); open = false }) { Text("Tôi đồng ý") } }, dismissButton = { androidx.compose.material3.TextButton({ open = false }) { Text("Đóng") } })
            }
            item {
                Panel(onClick = { go(Screen.GUIDE_API) }) {
                    Text("Hướng dẫn nối AI của bạn", style = MaterialTheme.typography.titleSmall)
                    Text("Từng bước, kèm hình: lấy khóa API và dán vào PAOS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Panel(onClick = { go(Screen.TOOLS) }) {
                    Text("Công cụ AI mở rộng", style = MaterialTheme.typography.titleSmall)
                    Text("Mở danh mục công cụ trong Kết nối của tôi.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) item("tu-hoc") { TheTuHoc { OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.NAO) } }
            item("hoc-thoi-quen") { TheHocThoiQuen() }
            item("du-lieu-gui") { DuLieuDaGui() }
        }
        item { SectionLabel("Phiên bản PAOS") }
        item {
            Panel {
                InfoRow("Đang dùng", "PAOS $version (bản $code)")
                InfoRow("Hệ điều hành", "Android ${Build.VERSION.RELEASE} · ${Build.MODEL}")
                when (val u = update) {
                    is Updater.State.Available -> {
                        InfoRow("Bản mới", "PAOS ${u.release.version} đã sẵn sàng")
                        Text(u.release.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button({ Updater.start(context, u.release) }) { Text("Cập nhật ngay") }
                    }
                    is Updater.State.Downloading -> InfoRow("Đang tải", "PAOS ${u.release.version} · ${u.percent}%")
                    is Updater.State.Installing -> { InfoRow("Đang cài", "PAOS ${u.release.version}"); Text(MEO_CAI, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    is Updater.State.Failed -> {
                        InfoRow("Cập nhật lỗi", u.reason)
                        Button({ Updater.start(context, u.release) }) { Text("Thử lại") }
                    }
                    Updater.State.Idle -> {
                        InfoRow("Trạng thái", checked ?: "Chưa kiểm tra bản mới")
                        OutlinedButton({
                            checked = "Đang hỏi máy chủ…"
                            scope.launch { checked = if (Updater.check(context) != null) "Có bản mới" else "Đang là bản mới nhất" }
                        }) { Text("Kiểm tra bản mới") }
                    }
                }
            }
        }

        item {
            val ed = com.drtamphuc.aiteam.os.Edition
            val tk = com.drtamphuc.aiteam.os.congdong.CongDong.nguoi(context)?.ten.orEmpty().trim()
            // Ô hiện tên đang dùng (tự đặt, hoặc tên tài khoản PAOS/Google); sửa xong bấm Lưu.
            var ten by remember { mutableStateOf(ed.tenGoi(context)) }
            var daLuu by remember { mutableStateOf(ed.tenGoi(context)) }
            Panel {
                Text("Tên PAOS gọi bạn", style = MaterialTheme.typography.titleSmall)
                androidx.compose.material3.OutlinedTextField(ten, { ten = it.take(40) },
                    Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Ví dụ: Lan, anh Minh, cô Hoa") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button({
                        // Trùng tên tài khoản thì không ghi đè, để đổi tên tài khoản sau này vẫn theo kịp.
                        ed.datTenGoi(context, if (ten.trim() == tk) "" else ten)
                        daLuu = ed.tenGoi(context); ten = daLuu
                        android.widget.Toast.makeText(context, if (daLuu.isEmpty()) "Đã lưu: PAOS sẽ gọi là \"${ed.xung(context)}\"" else "Đã lưu: PAOS sẽ gọi bạn là $daLuu", android.widget.Toast.LENGTH_SHORT).show()
                    }, enabled = ten.trim() != daLuu) { Text("Lưu") }
                    if (tk.isNotEmpty() && ed.tenTuDat(context).isNotBlank()) androidx.compose.material3.TextButton({
                        ed.datTenGoi(context, ""); daLuu = ed.tenGoi(context); ten = daLuu
                    }) { Text("Dùng tên tài khoản") }
                }
                Text(
                    when {
                        daLuu.isNotEmpty() && ed.tenTuDat(context).isBlank() -> "Đang dùng tên tài khoản: $daLuu. Sửa rồi bấm Lưu nếu muốn gọi khác."
                        daLuu.isNotEmpty() -> "PAOS đang gọi bạn là: $daLuu."
                        else -> "Chưa đăng nhập và chưa đặt tên: PAOS gọi là \"${ed.xung(context)}\". Đăng nhập tài khoản PAOS hoặc Google thì tên tài khoản sẽ được dùng."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            val ctx1 = LocalContext.current.applicationContext
            Panel(onClick = { com.drtamphuc.aiteam.os.Edition.datDaXem(ctx1, false); com.drtamphuc.aiteam.os.Edition.anThe(ctx1, false); android.widget.Toast.makeText(ctx1, "Phần giới thiệu sẽ hiện lại khi mở lại app.", android.widget.Toast.LENGTH_LONG).show() }) {
                Text("Xem lại phần giới thiệu", style = MaterialTheme.typography.titleSmall)
                Text("Hiện lại các bước làm quen khi bạn mở lại PAOS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) item {
            Panel(onClick = { go(Screen.APPROVALS) }) {
                Text("Duyệt lệnh", style = MaterialTheme.typography.titleSmall)
                Text("Xem và duyệt các việc PAOS xin đưa lên bản thật.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Một hàng dẫn sang màn khác. */
@Composable
private fun HangCai(hinh: Int, ten: String, moTa: String, mo: () -> Unit) {
    Panel(onClick = mo) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NenIcon(hinh, Mau.Lam, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(ten, style = MaterialTheme.typography.titleMedium)
                Text(moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Lu(R.drawable.lu_chevron_right, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Hàng tiêu đề của một nhóm cài đặt: chạm để mở hoặc gập. */
@Composable
private fun NhomMo(ten: String, moTa: String, mo: Boolean, doi: () -> Unit) {
    Panel(onClick = doi) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HinhApp(when (ten) { "Giao diện, thông báo và robot" -> R.drawable.ap_sua_anh; "Phím nhanh và trợ lý" -> R.drawable.ap_cong_cu; "Màn hình chính" -> R.drawable.ap_hom_nay; else -> R.drawable.ap_tro_ly }, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(ten, style = MaterialTheme.typography.titleMedium)
                Text(moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Lu(if (mo) R.drawable.lu_chevron_up else R.drawable.lu_chevron_down, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.45f))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.55f))
    }
}

private fun ignoringBatteryOptimizations(context: Context): Boolean =
    runCatching { (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)

private fun askBattery(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun openNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** Mở trang "Tự khởi động" của Xiaomi/HyperOS (nếu có), không có thì mở thông tin ứng dụng. */
private fun openAutostart(context: android.content.Context) {
    val ok = runCatching {
        context.startActivity(Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    }.getOrDefault(false)
    if (!ok) runCatching {
        context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
