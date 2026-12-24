package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.ai.Providers
import com.drtamphuc.aiteam.os.congdong.MayChuChung
import com.drtamphuc.aiteam.os.util.loiViet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Thẻ máy chủ AI cho người chưa có máy chủ riêng: đăng ký, cam kết 18 tuổi, hỏi cách dùng, giao việc chạy nền. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TheMayChuChung(dangNhap: () -> Unit = {}) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var nhip by remember { mutableIntStateOf(0) }
    var ve by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { ve++; onPauseOrDispose {} }
    val daVao = remember(nhip, ve) { MayChuChung.daVao(app) }
    val coPaos = remember(nhip, ve) { com.drtamphuc.aiteam.os.congdong.CongDong.daDangNhap(app) }
    var ban by remember { mutableStateOf(false) }
    var bao by remember { mutableStateOf<String?>(null) }
    var camKet by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var coKhoa by remember { mutableStateOf(false) }
    var viec by remember { mutableStateOf(emptyList<MayChuChung.Viec>()) }
    val mo = moThe()
    var song by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(mo.value) { if (mo.value) song = withContext(Dispatchers.IO) { MayChuChung.song() } }

    fun chay(viecLam: () -> String?) {
        if (ban) return
        ban = true; bao = null
        scope.launch {
            val kq = withContext(Dispatchers.IO) { runCatching(viecLam) }
            ban = false
            kq.onSuccess { bao = it; nhip++ }.onFailure { e ->
                if (e is MayChuChung.CanCamKet) camKet = false to e.noiDung
                bao = e.loiViet("Không nối được máy chủ. Kiểm tra mạng rồi thử lại.") }
        }
    }
    LaunchedEffect(nhip, daVao, mo.value) {
        if (!daVao || !mo.value) return@LaunchedEffect
        withContext(Dispatchers.IO) { runCatching { Triple(MayChuChung.camKet(app), MayChuChung.daGuiKhoaGemini(app), MayChuChung.dsViec(app)) } }
            .onSuccess { camKet = it.first; coKhoa = it.second; viec = it.third }
            .onFailure { bao = it.loiViet("Không nối được máy chủ. Kiểm tra mạng rồi thử lại.") }
        // Còn việc đang làm thì xem lại vài giây một lần, chỉ khi thẻ đang mở.
        while (viec.any { it.dangChay }) { delay(4000); withContext(Dispatchers.IO) { runCatching { MayChuChung.dsViec(app) } }.onSuccess { viec = it } }
    }

    Panel {
        Text("AI chạy nền miễn phí", style = MaterialTheme.typography.titleMedium)
        Text(if (daVao) "Đã đăng nhập · ${MayChuChung.thu(app)}" else "Giao việc dài cho máy chủ làm, tắt màn hình vẫn chạy tiếp. Hỏi cách dùng PAOS thì không cần khoá AI.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (mo.value) Text(when (song) { null -> "Đang kiểm tra máy chủ…"; true -> "Đã kết nối máy chủ"; else -> "Chưa nối được máy chủ" }, style = MaterialTheme.typography.labelLarge,
            color = if (song == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        if (!daVao && !coPaos) Button(dangNhap) { Text("Đăng nhập để bật") }
        else if (!mo.value) Button({ mo.value = true; if (!daVao) chay { MayChuChung.vaoBangPaos(app); null } }) { Text(if (daVao) "Mở" else "Bật") }
        else {
            val ck = camKet
            when {
                !daVao -> if (!ban) OutlinedButton({ chay { MayChuChung.vaoBangPaos(app); null } }) { Text("Thử lại") }
                ck == null -> Text("Đang mở…", style = MaterialTheme.typography.bodySmall)
                !ck.first -> CamKet18(ck.second, ban) { chay { MayChuChung.dongYCamKet(app); null } }
                else -> {
                    HoiVaGiao(ban, coKhoa, { cau -> chay { MayChuChung.hoiHuongDan(app, cau).let { if (it.coAi || it.chu.startsWith("AI hướng dẫn đang bận")) it.chu else "AI hướng dẫn đang bận, đây là các bước có sẵn:\n\n" + it.chu } } }, { cau -> chay { MayChuChung.giaoViec(app, cau); "Đã nhận việc. Kết quả hiện ở dưới." } })
                    if (!coKhoa) {
                        val khoa = remember(nhip) { KeyVault.khoa(app, Providers.Nha.GEMINI) }
                        Text(if (khoa.isNullOrBlank()) "Muốn giao việc, hãy lưu khoá Gemini miễn phí ở mục Nâng cao trước." else "Muốn giao việc, máy chủ cần khoá Gemini của bạn. Khoá được mã hoá, chỉ dùng cho tài khoản này và gỡ được bất cứ lúc nào.", style = MaterialTheme.typography.bodySmall)
                        if (!khoa.isNullOrBlank()) OutlinedButton({ chay { MayChuChung.guiKhoaGemini(app, khoa); "Đã gửi khoá. Bạn giao việc được rồi." } }, enabled = !ban) { Text("Gửi khoá Gemini của tôi") }
                    }
                    viec.take(5).forEach { v ->
                        Text("${v.nhan}: ${v.cau.take(90)}", style = MaterialTheme.typography.titleSmall)
                        if (v.kq.isNotBlank()) Text(v.kq, style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (v.kq.length >= 300) TextButton({ chay { MayChuChung.xemViec(app, v.id).kq } }, enabled = !ban) { Text("Xem hết") }
                            TextButton({ chay { MayChuChung.xoaViec(app, v.id); null } }, enabled = !ban) { Text(if (v.dangChay) "Dừng" else "Xoá") }
                        }
                    }
                    QuanLyChung(ban, coKhoa, MayChuChung.laPaos(app), { chay { MayChuChung.goKhoaGemini(app); "Đã gỡ khoá khỏi máy chủ." } }, { cu, moi -> chay { MayChuChung.doiMatKhau(app, cu, moi); "Đã đổi mật khẩu." } },
                        { chay { MayChuChung.ra(app); null } }, { chay { MayChuChung.xoaTaiKhoan(app); "Đã xoá tài khoản cùng khoá và việc trên máy chủ." } })
                }
            }
            if (ban) Text("Đang làm…", style = MaterialTheme.typography.bodySmall)
        }
        bao?.takeIf { it.isNotBlank() }?.let { androidx.compose.foundation.text.selection.SelectionContainer { Text(it, style = MaterialTheme.typography.bodyMedium) } }
    }
}

@Composable
private fun moThe() = rememberSaveable { mutableStateOf(false) }

@Composable
private fun CamKet18(noiDung: String, ban: Boolean, dongY: () -> Unit) {
    var tich by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.Top) {
        Checkbox(tich, { tich = it }, Modifier.nhan("Cam kết đủ 18 tuổi"))
        Text(noiDung.ifBlank { "Tôi cam kết đã đủ 18 tuổi." }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
    Button(dongY, Modifier.fillMaxWidth(), enabled = tich && !ban) { Text("Đồng ý và tiếp tục") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HoiVaGiao(ban: Boolean, coKhoa: Boolean, hoi: (String) -> Unit, giao: (String) -> Unit) {
    var cau by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(cau, { cau = it }, Modifier.fillMaxWidth(), label = { Text("Bạn cần gì?") }, minLines = 2)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (coKhoa) Button({ giao(cau.trim()); cau = "" }, enabled = !ban && cau.isNotBlank()) { Text("Giao việc chạy nền") }
        OutlinedButton({ hoi(cau.trim()) }, enabled = !ban && cau.isNotBlank()) { Text("Hỏi cách dùng PAOS") }
    }
    Text("Đừng nhập thông tin người bệnh hay chuyện riêng tư.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuanLyChung(ban: Boolean, coKhoa: Boolean, paos: Boolean, goKhoa: () -> Unit, doi: (String, String) -> Unit, ra: () -> Unit, xoa: () -> Unit) {
    var mo by rememberSaveable { mutableStateOf(false) }
    var hoiXoa by remember { mutableStateOf(false) }
    var cu by remember { mutableStateOf("") }
    var moi by remember { mutableStateOf("") }
    TextButton({ mo = !mo }) { Text(if (mo) "Ẩn tuỳ chọn" else "Tuỳ chọn") }
    if (!mo) return
    val mk = KeyboardOptions(keyboardType = KeyboardType.Password)
    if (!paos) OutlinedTextField(cu, { cu = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Mật khẩu hiện tại") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = mk)
    if (!paos) OutlinedTextField(moi, { moi = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Mật khẩu mới (từ 8 ký tự)") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = mk)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!paos) OutlinedButton({ doi(cu, moi); cu = ""; moi = "" }, enabled = !ban && cu.isNotEmpty() && moi.length >= 8) { Text("Đổi mật khẩu") }
        if (coKhoa) TextButton(goKhoa, enabled = !ban) { Text("Gỡ khoá Gemini") }
        TextButton(ra, enabled = !ban) { Text("Tắt AI chạy nền") }
        TextButton({ if (hoiXoa) xoa() else hoiXoa = true }, enabled = !ban) { Text(if (hoiXoa) "Bấm lần nữa để xoá hẳn" else "Xoá dữ liệu trên máy chủ", color = MaterialTheme.colorScheme.error) }
    }
}
