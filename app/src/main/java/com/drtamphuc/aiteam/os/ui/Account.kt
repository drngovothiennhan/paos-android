package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.congdong.CongDong
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tài khoản PAOS (tùy chọn): đăng ký bằng thư hoặc Google để nhận cập nhật và thông báo. Không cần tài khoản để dùng app. */
@Composable
fun AccountScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    val nguoi = remember(tick) { CongDong.nguoi(context) }
    var email by remember { mutableStateOf("") }
    var mk by remember { mutableStateOf("") }
    var bao by remember { mutableStateOf<String?>(null) }
    var ban by remember { mutableStateOf(false) }
    var hoiXoa by remember { mutableStateOf(false) }
    var baoLoi by remember(tick) { mutableStateOf(CongDong.choPhepBaoLoi(context)) }
    var googleBat by remember { mutableStateOf<Boolean?>(null) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose {}
    }
    LaunchedEffect(nguoi == null) {
        if (nguoi == null) {
            googleBat = withContext(Dispatchers.IO) { CongDong.googleBat(context) }
        }
    }
    // Có tài khoản thì lấy thông báo mới ngay khi mở màn này.
    LaunchedEffect(nguoi?.email) {
        if (nguoi != null) {
            withContext(Dispatchers.IO) { CongDong.kiemTraThongBao(context) }
            tick++
        }
    }

    fun chay(viec: () -> Unit) {
        ban = true; bao = null
        scope.launch {
            val kq = withContext(Dispatchers.IO) { runCatching(viec) }
            ban = false
            kq.onSuccess { mk = ""; tick++ }.onFailure { bao = it.loiViet("Không thực hiện được. Kiểm tra mạng và thử lại.") }
        }
    }

    Page("Tài khoản PAOS") {
        if (nguoi == null) {
            item {
                Panel {
                    Text("Đăng nhập hoặc tạo tài khoản", style = MaterialTheme.typography.titleLarge)
                    Text("Một tài khoản cho cả PAOS. Chưa đăng nhập vẫn ghi chú, ghi âm, nhắc việc được.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (googleBat != false) Button({
                        if (!com.drtamphuc.aiteam.os.google.GoogleHeSinhThai.moDangNhapMotTaiKhoan(context)) bao = "Máy chưa có trình duyệt để đăng nhập Google."
                    }, Modifier.fillMaxWidth(), enabled = !ban) { Text("Tiếp tục với Google") }
                    Text("hoặc dùng thư điện tử", Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    val saiThu = email.takeIf { t -> t.any { it.code > 127 } }?.let { CongDong.loiThu(it) }
                    OutlinedTextField(email, { email = it.trim() }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Thư điện tử") }, isError = saiThu != null, supportingText = saiThu?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(autoCorrect = false, keyboardType = KeyboardType.Email))
                    OutlinedTextField(mk, { mk = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Mật khẩu, từ 8 ký tự") },
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(autoCorrect = false, keyboardType = KeyboardType.Password))
                    Button({ chay { CongDong.vaoHoacTao(context, email, mk) } }, Modifier.fillMaxWidth(), enabled = !ban && email.isNotBlank() && mk.isNotEmpty()) { Text(if (ban) "Đang xử lý…" else "Tiếp tục") }
                    bao?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                    Text("Thư chưa có tài khoản thì PAOS tạo luôn với mật khẩu này. Hãy nhớ mật khẩu, PAOS chưa gửi lại được qua thư.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { NoiHiuTmc { tick++ } }

        } else {
            item {
                Panel {
                    Text(nguoi.ten.ifBlank { "Bạn" }, style = MaterialTheme.typography.titleMedium)
                    Text(listOf(nguoi.thu, if (nguoi.google) "Google" else "", if (nguoi.hiu.isNotBlank()) "HIU TMC ${nguoi.hiu}" else "").filter { it.isNotBlank() }.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium)
                    Text("Bạn sẽ nhận thông báo và cập nhật của PAOS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ chay { CongDong.dangXuat(context) } }, enabled = !ban) { Text("Đăng xuất") }
                        TextButton({ hoiXoa = true }, enabled = !ban) { Text("Xoá tài khoản", color = MaterialTheme.colorScheme.error) }
                    }
                    bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            }
            item { NoiHiuTmc { tick++ } }
            item { SectionLabel("Tin từ PAOS") }
            val ds = CongDong.thongBaoDaLuu(context).distinctBy { it.tieu + it.noi }
            if (ds.isEmpty()) item { Text("Chưa có tin mới.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            ds.forEach { t ->
                item {
                    Panel(onClick = if (t.url.startsWith("https://")) ({ context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(t.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) else null) {
                        Text(t.tieu, style = MaterialTheme.typography.titleSmall)
                        Text(t.noi, style = MaterialTheme.typography.bodyMedium)
                        Text(t.ngay, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { GopY(nguoi?.thu.orEmpty()) }
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Gửi báo lỗi ẩn danh để PAOS sửa lỗi", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(baoLoi, { baoLoi = it; CongDong.datBaoLoi(context, it) }, Modifier.nhan("Gửi báo lỗi"))
                }
                Text("Chỉ gửi chữ báo lỗi, số bản và tên máy. Không gửi nội dung của bạn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            OutlinedButton({ OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.TOOLS) }, Modifier.fillMaxWidth()) {
                Text("Mở Kết nối của tôi")
            }
        }
    }
    if (hoiXoa) AlertDialog(onDismissRequest = { hoiXoa = false }, title = { Text("Xoá tài khoản PAOS?") },
        text = { Text("Thư, tên và mọi phiên đăng nhập của bạn sẽ bị xoá khỏi máy chủ và không khôi phục được. Dữ liệu trong máy bạn (ghi chú, khóa API) không bị ảnh hưởng.") },
        confirmButton = { Button({ hoiXoa = false; chay { CongDong.xoaTaiKhoan(context) } }) { Text("Xoá vĩnh viễn") } },
        dismissButton = { TextButton({ hoiXoa = false }) { Text("Giữ lại") } })
}

/** Nối và mở HIU TMC bằng tài khoản PAOS. Dùng ở màn Tài khoản và màn HIU TMC. */
@Composable
internal fun NoiHiuTmc(kiemMo: () -> Boolean = CongDong::hiuMo, onDoi: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var ban by remember { mutableStateOf(false) }
    var bao by remember { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose {} }
    val nguoi = remember(tick) { CongDong.nguoi(context) }
    fun mo(url: String) { if (!com.drtamphuc.aiteam.os.hoc.HiuTmc.mo(context, url)) bao = "Máy chưa có trình duyệt." }
    fun chay(viec: () -> Unit) {
        ban = true; bao = null
        scope.launch {
            val kq = withContext(Dispatchers.IO) { runCatching(viec) }
            ban = false; tick++
            kq.onSuccess { onDoi() }.onFailure { bao = it.loiViet("Chưa thực hiện được. Kiểm tra mạng và thử lại.") }
        }
    }
    val daNoi = nguoi?.hiu.orEmpty()
    val daMo by androidx.compose.runtime.produceState<Boolean?>(null, tick) { value = withContext(Dispatchers.IO) { kiemMo() } }
    Panel {
        Text("Tài khoản HIU TMC", style = MaterialTheme.typography.titleSmall)
        if (daMo != true) {
            Text(if (daMo == null) "Đang kiểm tra kết nối HIU TMC…" else "Chưa nối được tài khoản PAOS với hiutmc.com. Bạn vẫn vào HIU TMC bằng MSSV như bình thường.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button({ mo(com.drtamphuc.aiteam.os.hoc.HiuTmc.GOC + "/") }, Modifier.fillMaxWidth()) { Text("Mở HIU TMC") }
            bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            return@Panel
        }
        Text(when {
            daNoi.isNotBlank() -> "Đã nối: $daNoi. Một tài khoản dùng cho cả PAOS và hiutmc.com."
            nguoi != null -> "Vào hiutmc.com bằng tài khoản PAOS, không cần gõ mật khẩu. Đã có tài khoản HIU TMC thì nối vào đây."
            else -> "Có tài khoản hiutmc.com thì dùng luôn được trong PAOS."
        }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (nguoi != null) Button({ chay { val u = CongDong.veHiu(context); mo(u) } }, Modifier.fillMaxWidth(), enabled = !ban) {
            Text(if (ban) "Đang mở…" else if (daNoi.isBlank()) "Vào HIU TMC bằng tài khoản PAOS" else "Mở HIU TMC, đăng nhập sẵn")
        }
        if (daNoi.isBlank()) OutlinedButton({ mo(CongDong.trangNoiHiu(context)) }, Modifier.fillMaxWidth(), enabled = !ban) {
            Text(if (nguoi == null) "Dùng tài khoản HIU TMC" else "Tôi đã có tài khoản HIU TMC")
        } else TextButton({ chay { CongDong.ngatHiu(context) } }, enabled = !ban) { Text("Ngắt nối HIU TMC") }
        bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

/** Ô "Báo lỗi / góp ý": người dùng viết và tự bấm gửi, không cần tài khoản. */
@Composable
private fun GopY(email: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var noi by remember { mutableStateOf("") }
    var lienHe by remember(email) { mutableStateOf(email) }
    var bao by remember { mutableStateOf<String?>(null) }
    var ban by remember { mutableStateOf(false) }
    Panel {
        Text("Báo lỗi hoặc góp ý", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(noi, { noi = it.take(2000); bao = null }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("Bạn gặp lỗi gì, hoặc muốn thêm gì?") })
        OutlinedTextField(lienHe, { lienHe = it.take(100) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Thư để liên hệ lại (không bắt buộc)") })
        Button({
            ban = true; bao = null
            scope.launch {
                val ok = withContext(Dispatchers.IO) { com.drtamphuc.aiteam.os.Report.gopY(context, noi.trim(), lienHe.trim()) }
                ban = false
                if (ok) noi = ""
                bao = if (ok) "Đã gửi. Cảm ơn bạn." else "Chưa gửi được. Kiểm tra mạng và thử lại."
            }
        }, enabled = !ban && noi.isNotBlank()) { Text(if (ban) "Đang gửi…" else "Gửi") }
        bao?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text("Chỉ gửi nội dung bạn viết, thư liên hệ nếu có, số bản và tên máy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
