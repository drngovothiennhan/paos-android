package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.ai.PhapLy
import com.drtamphuc.aiteam.os.ai.Providers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Khóa API của chính người dùng (tự trả phí), lưu trong Keystore của máy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAccountsPanel(nhaBanDau: Providers.Nha = Providers.Nha.CLAUDE) {
    val context = LocalContext.current.applicationContext
    var daDongY by remember { mutableStateOf(PhapLy.daDongY(context)) }
    if (!daDongY) {
        var xemDieuKhoan by remember { mutableStateOf(false) }
        Panel {
            Text("Kết nối AI bên ngoài", style = MaterialTheme.typography.titleMedium)
            Text("Đọc điều khoản về dữ liệu và chi phí để dùng khóa của bạn.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton({ xemDieuKhoan = true }) { Text("Đọc điều khoản") }
        }
        if (xemDieuKhoan) AlertDialog(
            onDismissRequest = { xemDieuKhoan = false },
            title = { Text(PhapLy.TIEU_DE) },
            text = { Text(PhapLy.NOI_DUNG, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { Button({ PhapLy.dongY(context); daDongY = true }) { Text("Tôi hiểu và đồng ý") } },
            dismissButton = { TextButton({ xemDieuKhoan = false }) { Text("Để sau") } },
        )
        return
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var dangThu by remember { mutableStateOf(false) }
    var nha by remember(nhaBanDau) { mutableStateOf(nhaBanDau) }
    var khoa by remember { mutableStateOf("") }
    var model by remember(nhaBanDau) { mutableStateOf(KeyVault.model(context, nhaBanDau)) }
    var tick by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf<String?>(null) }
    val co = remember(nha, tick) { KeyVault.co(context, nha) }
    Panel {
        Text("Khóa của nhà cung cấp AI", style = MaterialTheme.typography.titleMedium)
        Text("Dán khóa do bạn tạo ở trang của hãng. PAOS lưu khóa mã hóa trên máy. Khi dùng dịch vụ AI này, hãng nhận nội dung yêu cầu và tính phí theo tài khoản của bạn.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Providers.Nha.entries.forEach { n ->
                FilterChip(nha == n, { nha = n; khoa = ""; model = KeyVault.model(context, n); msg = null },
                    { Text(n.ten + if (KeyVault.co(context, n)) " ✓" else "") })
            }
        }
        if (nha == Providers.Nha.GEMINI) Button({
            val cm = context.getSystemService(android.content.ClipboardManager::class.java)
            val chep = KeyVault.khoaGemini(cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty())
            if (chep == null) msg = "Chưa thấy khóa Gemini trong bộ nhớ tạm. Ở trang của Google, bấm chép khóa rồi quay lại đây."
            else runCatching { KeyVault.luu(context, nha, chep, model) }.onSuccess { msg = "Đã lưu khóa Gemini. Bấm Thử khóa để kiểm tra."; tick++ }.onFailure { msg = "Không lưu được khóa: ${it.loiViet()}" }
        }, Modifier.fillMaxWidth()) { Text("Dán khóa Gemini vừa chép (một chạm)") }
        if (nha == Providers.Nha.DEEPSEEK) Button({
            val cm = context.getSystemService(android.content.ClipboardManager::class.java)
            val chep = KeyVault.khoaDeepSeek(cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty())
            if (chep == null) msg = "Chưa thấy khóa DeepSeek (sk-...) trong bộ nhớ tạm. Ở trang của DeepSeek, bấm chép khóa rồi quay lại đây."
            else runCatching { KeyVault.luu(context, nha, chep, model) }.onSuccess { msg = "Đã lưu khóa DeepSeek V4.1 Flash. Bấm Thử khóa để kiểm tra."; tick++ }.onFailure { msg = "Không lưu được khóa: ${it.loiViet()}" }
        }, Modifier.fillMaxWidth()) { Text("Dán khóa DeepSeek vừa chép (một chạm)") }
        OutlinedTextField(khoa, { khoa = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(if (co) "Thay khóa đã lưu" else "Dán khóa API") },
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        var moModel by remember(nha) { mutableStateOf(false) }
        TextButton({ moModel = !moModel }) { Text(if (moModel) "Ẩn cấu hình mô hình" else "Đổi mô hình (tùy chọn)") }
        if (moModel) OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tên mô hình") })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                if (khoa.isBlank() && !co) { msg = "Chưa nhập khóa."; return@Button }
                if (khoa.isNotBlank()) { runCatching { KeyVault.luu(context, nha, khoa, model) }.onFailure { msg = "Không lưu được khóa: ${it.loiViet()}" }.onSuccess { msg = "Đã lưu khóa ${nha.ten}." } }
                else { KeyVault.khoa(context, nha)?.let { KeyVault.luu(context, nha, it, model); msg = "Đã lưu tên mô hình." } }
                khoa = ""; tick++
            }) { Text("Lưu") }
            if (co) OutlinedButton({
                val hangDaChon = nha
                dangThu = true
                msg = "Đang thử khóa ${hangDaChon.ten}…"
                scope.launch {
                    val kq = withContext(Dispatchers.IO) {
                        runCatching { com.drtamphuc.aiteam.os.ai.AiCuaToi.hoiMot(hangDaChon, com.drtamphuc.aiteam.os.ai.AiCuaToi.Viec.NHANH, KeyVault.model(context, hangDaChon), "Trả lời đúng một chữ.", "Nói: OK", KeyVault.khoa(context, hangDaChon).orEmpty()) }
                    }
                    if (nha == hangDaChon) msg = kq.fold(
                        { "Khóa ${hangDaChon.ten} đã phản hồi." },
                        { it.loiViet("Chưa kết nối được ${hangDaChon.ten}. Kiểm tra mạng rồi thử lại.") },
                    )
                    dangThu = false
                }
            }, enabled = !dangThu) { Text("Thử khóa") }
            if (co) OutlinedButton({ KeyVault.xoa(context, nha); msg = "Đã xoá khóa ${nha.ten}."; tick++ }) { Text("Xoá khóa") }
        }
        msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        TinhNangAiCuaBan(remember(tick) { com.drtamphuc.aiteam.os.ai.AiCuaToi.daNoi(context) })
    }
}

/** Nối được khóa nào thì mở tính năng AI tương ứng; cần máy chủ thì chỉ cách tự dựng (quy định 21/12/2026). */
@Composable
fun TinhNangAiCuaBan(co: Set<Providers.Nha>) {
    val AC = com.drtamphuc.aiteam.os.ai.AiCuaToi
    var moMayChu by remember { mutableStateOf(false) }
    Text("Tính năng AI của bạn", style = MaterialTheme.typography.titleMedium)
    Text(if (co.isEmpty()) "Chưa nối AI nào. Nối khóa nào thì mở tính năng tương ứng." else "Đã nối: " + co.joinToString(", ") { AC.tenNgan(it) } + ". Nối thêm để mở thêm tính năng.",
        style = MaterialTheme.typography.bodySmall)
    AC.bang(co).forEach { d ->
        Text((if (d.nha != null) "✓ " else "🔒 ") + d.tinhNang.ten, style = MaterialTheme.typography.bodyMedium,
            color = if (d.nha != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (d.nha != null) "Dùng ${AC.tenNgan(d.nha)}. ${d.tinhNang.moTa}" else "Cần khóa ${d.canKhoa}. ${d.tinhNang.moTa}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    TextButton({ moMayChu = !moMayChu }) { Text(if (moMayChu) "Ẩn tính năng cần máy chủ riêng" else "Tính năng cần máy chủ riêng (${AC.CAN_MAY_CHU.size})") }
    if (moMayChu) {
        Text("Bản PAOS chuẩn không kèm máy chủ. Các tính năng dưới đây bạn tự đăng ký, tự dựng nếu cần:", style = MaterialTheme.typography.bodySmall)
        AC.CAN_MAY_CHU.forEach { m ->
            Text("• ${m.ten}", style = MaterialTheme.typography.bodyMedium)
            Text("${m.viSao} ${m.tuDung}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
