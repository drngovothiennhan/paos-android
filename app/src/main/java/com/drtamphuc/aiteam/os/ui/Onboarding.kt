package com.drtamphuc.aiteam.os.ui

import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.util.loiViet
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.ai.PhapLy

/** Cài xong có thể bắt đầu dùng công cụ cơ bản. Điều khoản AI vẫn cần được đồng ý trước khi dùng AI ngoài. */
@Composable
fun OnboardingGate(go: (Screen) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    var show by remember { mutableStateOf(Edition.chuan(ctx) && !Edition.daXemGioiThieu(ctx)) }
    var dieuKhoan by remember { mutableStateOf(false) }
    if (!show) return
    fun vaoPAOS() {
        Edition.datDaXem(ctx)
        show = false
    }
    // Đăng nhập Google chỉ để có tài khoản PAOS; quyền đọc thư và tệp là việc riêng, ai cần mới nối.
    fun quaGoogle() {
        vaoPAOS()
        if (!com.drtamphuc.aiteam.os.google.GoogleHeSinhThai.moDangNhapMotTaiKhoan(ctx))
            android.widget.Toast.makeText(ctx, "Máy chưa có trình duyệt để đăng nhập Google.", android.widget.Toast.LENGTH_LONG).show()
    }
    Dialog(
        onDismissRequest = { if (dieuKhoan) dieuKhoan = false else vaoPAOS() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        GioiThieuTrang(
            dieuKhoan = dieuKhoan,
            vaoPAOS = ::vaoPAOS,
            xemDieuKhoan = { if (PhapLy.daDongY(ctx)) quaGoogle() else dieuKhoan = true },
            dongY = { PhapLy.dongY(ctx); quaGoogle() },
            quayLai = { dieuKhoan = false },
        )
    }
}

@Composable
internal fun GioiThieuTrang(
    dieuKhoan: Boolean,
    vaoPAOS: () -> Unit,
    xemDieuKhoan: () -> Unit,
    dongY: () -> Unit,
    quayLai: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (dieuKhoan) {
                    Text(PhapLy.TIEU_DE, style = MaterialTheme.typography.headlineMedium)
                    Text(PhapLy.NOI_DUNG, style = MaterialTheme.typography.bodyMedium)
                } else {
                    var preview by remember { mutableStateOf(RobotLook.face) }
                    val tint = Look.skin.robot
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            Modifier.clickable(onClickLabel = "Xem robot tiếp theo") {
                                preview = RobotFace.entries[(preview.ordinal + 1) % RobotFace.entries.size]
                            }.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Canvas(Modifier.size(116.dp)) { drawRobot(preview, Expr.YEU, tint) }
                            Text("${preview.label}  ·  Chạm để gặp bạn khác", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text("Chào bạn, đây là PAOS", style = MaterialTheme.typography.headlineMedium)
                    Text("Hỏi, ghi chú, đặt việc, ghi âm bài giảng, xem lịch học. Dùng ngay, không cần tài khoản.", style = MaterialTheme.typography.bodyLarge)
                    Text("Tiếp tục với Google để PAOS đọc giúp lịch, thư mới và tệp Drive của bạn. PAOS không tự gửi thư.", style = MaterialTheme.typography.bodyMedium)
                    Text("Có Wi-Fi, app tự tải phần cài đặt bổ sung Brain mặc định cho app (khoảng 340 MB). Bạn không phải làm gì thêm.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    var khoiPhuc by remember { mutableStateOf(false) }
                    TextButton({ khoiPhuc = !khoiPhuc }) { Text(if (khoiPhuc) "Ẩn khôi phục" else "Khôi phục dữ liệu cũ") }
                    if (khoiPhuc) TheSaoLuu()
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dieuKhoan) {
                    Button(dongY, Modifier.fillMaxWidth().height(52.dp)) { Text("Đồng ý và tiếp tục với Google") }
                    TextButton(quayLai, Modifier.fillMaxWidth()) { Text("Quay lại") }
                } else {
                    Button(vaoPAOS, Modifier.fillMaxWidth().height(52.dp)) { Text("Dùng ngay") }
                    OutlinedButton(xemDieuKhoan, Modifier.fillMaxWidth().height(48.dp)) { Text("Tiếp tục với Google") }
                }
            }
        }
    }
}

/** Việc nên làm tiếp theo ở bản chuẩn: mỗi lúc chỉ một việc, làm ngay tại chỗ, không đưa sang màn cài đặt. */
internal enum class BuocTiep { LICH, GOOGLE, AI, XONG }

internal fun buocTiep(coLich: Boolean, coGoogle: Boolean, coAi: Boolean): BuocTiep =
    if (!coAi) BuocTiep.AI else if (!coLich) BuocTiep.LICH else if (!coGoogle) BuocTiep.GOOGLE else BuocTiep.XONG

@Composable
fun StartCard(go: (Screen) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    var an by remember { mutableStateOf(Edition.daAnThe(ctx)) }
    var lan by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { lan++; onPauseOrDispose {} }
    val xinLich = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
        lan++; LichMayState.tick++
    }
    if (an || !Edition.chuan(ctx)) return
    val buoc = remember(lan) {
        buocTiep(com.drtamphuc.aiteam.os.device.LichMay.coQuyen(ctx), Edition.congKhai(ctx) || com.drtamphuc.aiteam.os.google.GoogleHeSinhThai.trangThai(ctx).coTokenOAuth, // Google chưa duyệt quyền đọc thư cho người ngoài: bản phổ thông không mời
            com.drtamphuc.aiteam.os.ai.KeyVault.nhaDangCo(ctx) != null)
    }
    if (buoc == BuocTiep.XONG) return
    Panel {
        val (ten, moTa, nut) = when (buoc) {
            BuocTiep.AI -> Triple("Để PAOS trả lời mọi câu hỏi", "Lấy khóa Gemini miễn phí trên trang của Google rồi dán vào PAOS. Làm một lần.", "Lấy khóa miễn phí")
            BuocTiep.LICH -> Triple("Để PAOS nhắc đúng lịch của bạn", "Cho PAOS đọc lịch trên máy. PAOS chỉ đọc, không sửa lịch.", "Cho đọc lịch")
            else -> Triple("Để PAOS báo thư quan trọng", "Đăng nhập Google một lần, PAOS đọc thư mới và tệp Drive. Không tự gửi thư.", "Tiếp tục với Google")
        }
        Text(ten, style = MaterialTheme.typography.titleMedium)
        Text(moTa, style = MaterialTheme.typography.bodySmall)
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                when (buoc) {
                    BuocTiep.AI -> go(Screen.GUIDE_API)
                    BuocTiep.LICH -> xinLich.launch(android.Manifest.permission.READ_CALENDAR)
                    else -> if (PhapLy.daDongY(ctx)) com.drtamphuc.aiteam.os.google.GoogleHeSinhThai.moDangNhapMotTaiKhoan(ctx, dayDu = true) else go(Screen.TOOLS)
                }
            }) { Text(nut) }
            TextButton({ Edition.anThe(ctx); an = true }) { Text("Để sau") }
        }
    }
}

/** Đổi khi người dùng cấp quyền lịch, để Trang chủ đọc lại lịch máy. */
object LichMayState { var tick by androidx.compose.runtime.mutableIntStateOf(0) }

/** Tính năng cần máy chủ hoặc AI nối ngoài: bản chuẩn giải thích rõ thay vì mở màn lỗi. */
object CanKetNoi { var ten by androidx.compose.runtime.mutableStateOf<String?>(null) }

@Composable
fun CanKetNoiDialog(go: (Screen) -> Unit) {
    val ten = CanKetNoi.ten ?: return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { CanKetNoi.ten = null },
        title = { Text(ten) },
        text = { Text("Mục này cần một máy chủ chạy riêng. Bạn có thể tự đăng ký máy ảo của mình, hoặc dùng tài khoản Google cùng khoá Gemini cho các việc còn lại. PAOS chỉ cách làm từng bước.") },
        confirmButton = { Button({ CanKetNoi.ten = null; go(Screen.MAY_CHU) }) { Text("Xem cách làm") } },
        dismissButton = { TextButton({ CanKetNoi.ten = null }) { Text("Đóng") } },
    )
}

/** Quay lại PAOS mà trình duyệt chưa đưa kết quả Google về: hỏi mã đang hiện trên trang, khỏi đăng nhập lại từ đầu. */
@Composable
fun NhapMaGoogle() {
    val ctx = LocalContext.current.applicationContext
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var hien by remember { mutableStateOf(false) }
    var ma by remember { mutableStateOf("") }
    var bao by remember { mutableStateOf<String?>(null) }
    var ban by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        // Chờ một nhịp: nếu trang tự mở lại được PAOS thì kết quả về ngay sau đó, không cần hỏi.
        val cho = scope.launch { kotlinx.coroutines.delay(1500); hien = com.drtamphuc.aiteam.os.congdong.CongDong.dangChoGoogle(ctx) }
        onPauseOrDispose { cho.cancel() }
    }
    if (!hien) return
    fun dong() { com.drtamphuc.aiteam.os.congdong.CongDong.xongGoogle(ctx); hien = false; ma = ""; bao = null }
    fun gui() {
        if (ban) return; ban = true; bao = null
        scope.launch {
            val kq = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.drtamphuc.aiteam.os.congdong.CongDong.nhanMaGoogle(ctx, ma) } }
            ban = false
            kq.onSuccess { dong(); android.widget.Toast.makeText(ctx, "Đã đăng nhập PAOS.", android.widget.Toast.LENGTH_LONG).show() }.onFailure { ma = ""; bao = it.loiViet("Chưa nối được máy chủ. Kiểm tra mạng rồi thử lại.") }
        }
    }
    androidx.compose.material3.AlertDialog(::dong, title = { Text("Chưa vào được PAOS?") }, text = {
        androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Không thấy mã nào thì chọn lại tài khoản Google. Trang Google có hiện mã 6 số thì nhập vào đây.")
            androidx.compose.material3.OutlinedTextField(ma, { t -> ma = t.filter { it.isDigit() }.take(6); if (ma.length == 6) gui() }, Modifier.fillMaxWidth(), singleLine = true, enabled = !ban, isError = bao != null, label = { Text("Mã 6 số") }, supportingText = bao?.let { { Text(it) } },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        }
    }, confirmButton = {
        if (ma.isEmpty() && !ban) TextButton({ dong(); com.drtamphuc.aiteam.os.google.GoogleHeSinhThai.moDangNhapMotTaiKhoan(ctx) }) { Text("Chọn lại tài khoản") }
        else TextButton({ gui() }, enabled = !ban && ma.length == 6) { Text(if (ban) "Đang vào…" else "Vào PAOS") }
    }, dismissButton = { TextButton(::dong) { Text("Để sau") } })
}
