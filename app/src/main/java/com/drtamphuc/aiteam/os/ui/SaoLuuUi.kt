package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.util.SaoLuu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Mở lại app để cơ sở dữ liệu và cài đặt vừa khôi phục được đọc lại từ đầu. */
private fun moLaiApp(c: Context) {
    c.packageManager.getLaunchIntentForPackage(c.packageName)?.let { c.startActivity(Intent.makeRestartActivityTask(it.component)) }
    Runtime.getRuntime().exit(0)
}

/** Thẻ "Giữ dữ liệu khi gỡ app": chọn thư mục một lần, app tự sao lưu; cài lại thì khôi phục từ thư mục đó. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TheSaoLuu() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cay by remember { mutableStateOf(SaoLuu.thuMuc(context)) }
    var bao by remember { mutableStateOf<String?>(null) }
    var dang by remember { mutableStateOf(false) }
    var hoiKhoiPhuc by remember { mutableStateOf<Uri?>(null) }

    fun chay(viec: () -> String) {
        dang = true; bao = "Đang làm…"
        scope.launch {
            bao = withContext(Dispatchers.IO) { runCatching(viec).getOrElse { "Chưa được: ${it.loiViet()}" } }
            dang = false
        }
    }
    val chonLuu = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { u ->
        if (u == null) return@rememberLauncherForActivityResult
        runCatching { SaoLuu.chonThuMuc(context, u); cay = u }.onFailure { bao = "Chưa dùng được thư mục này: ${it.loiViet()}"; return@rememberLauncherForActivityResult }
        // Thư mục đã có bản sao lưu (vừa cài lại app): hỏi khôi phục trước, đừng ghi đè bản cũ bằng dữ liệu trống.
        if (runCatching { SaoLuu.coDuLieu(SaoLuu.KhoTaiLieu(context, u)) }.getOrDefault(false)) hoiKhoiPhuc = u
        else chay { "Đã sao lưu ${SaoLuu.luu(context, SaoLuu.KhoTaiLieu(context, u))} tệp." }
    }

    Panel {
        Text("Giữ dữ liệu khi gỡ app", style = MaterialTheme.typography.titleSmall)
        Text(
            if (cay == null) "Chọn một thư mục trong máy (ví dụ Documents/PAOS). PAOS tự sao lưu ghi chú, việc, cuộc họp và ghi âm vào đó. Cài lại app, chọn đúng thư mục ấy là dùng tiếp."
            else "Đang tự sao lưu vào thư mục bạn chọn" + SaoLuu.lanCuoi(context).takeIf { it > 0 }?.let {
                ", lần gần nhất " + java.text.SimpleDateFormat("HH:mm dd/MM", java.util.Locale.US).format(java.util.Date(it))
            }.orEmpty() + ".",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ chonLuu.launch(null) }, enabled = !dang) { Text(if (cay == null) "Chọn thư mục" else "Đổi thư mục") }
            cay?.let { u ->
                OutlinedButton({ chay { "Đã sao lưu ${SaoLuu.luu(context, SaoLuu.KhoTaiLieu(context, u))} tệp." } }, enabled = !dang) { Text("Sao lưu ngay") }
                TextButton({ hoiKhoiPhuc = u }, enabled = !dang) { Text("Khôi phục") }
            }
        }
        bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
    hoiKhoiPhuc?.let { u ->
        AlertDialog(
            onDismissRequest = { hoiKhoiPhuc = null },
            title = { Text("Khôi phục dữ liệu đã sao lưu?") },
            text = { Text("Dữ liệu trên máy được thay bằng bản trong thư mục, rồi app tự mở lại.") },
            confirmButton = {
                Button({
                    hoiKhoiPhuc = null; dang = true; bao = "Đang khôi phục…"
                    scope.launch {
                        withContext(Dispatchers.IO) { runCatching { SaoLuu.khoiPhuc(context, SaoLuu.KhoTaiLieu(context, u)) } }
                            .onSuccess { moLaiApp(context) }.onFailure { bao = "Chưa khôi phục được: ${it.loiViet()}"; dang = false }
                    }
                }) { Text("Khôi phục") }
            },
            dismissButton = { TextButton({ hoiKhoiPhuc = null }) { Text("Để sau") } },
        )
    }
}

/** Nhắc ở Trang chủ khi chưa chọn thư mục sao lưu; bấm "Để sau" thì 3 ngày sau mới nhắc lại. */
@Composable
fun NhacSaoLuu() {
    val context = LocalContext.current
    val prefs = remember { context.applicationContext.getSharedPreferences("paos_nhac", Context.MODE_PRIVATE) }
    var an by remember { mutableStateOf(SaoLuu.thuMuc(context) != null || System.currentTimeMillis() - prefs.getLong("saoLuu", 0L) < 3 * 86_400_000L) }
    if (an) return
    androidx.compose.foundation.layout.Column {
        TheSaoLuu()
        TextButton({ prefs.edit().putLong("saoLuu", System.currentTimeMillis()).apply(); an = true }) { Text("Để sau") }
    }
}
