package com.drtamphuc.aiteam.os.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.brain.BanDoTinhNang
import com.drtamphuc.aiteam.os.ota.Updater
import kotlinx.coroutines.launch

/**
 * Người dùng nối AI bằng khoá API (Gemini, Claude…) thì PAOS đề nghị nâng lên bản Pro (cài đè, giữ nguyên dữ liệu).
 * Việc nào cần máy ảo thì vẫn phải có máy ảo đã ghép; sau khi nâng, app nói rõ những gì chưa dùng được.
 */
object NangPro {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_nang_pro", Context.MODE_PRIVATE)

    /** Đề nghị nâng khi: đang là bản công khai, đã nối khoá API, và chưa từ chối. */
    fun nenDeNghi(congKhai: Boolean, daGhepMayChu: Boolean, daTuChoi: Boolean) = congKhai && daGhepMayChu && !daTuChoi

    /** Báo "đã lên Pro, chưa dùng được…" một lần: là bản Pro, chưa ghép máy ảo, và vừa nâng từ lời đề nghị này. */
    fun nenBaoSauNang(congKhai: Boolean, daGhepMayChu: Boolean, choBao: Boolean) = !congKhai && !daGhepMayChu && choBao

    /** Tên các tính năng cần máy ảo (lấy từ bản đồ tính năng, không tự gõ lại để khỏi lệch). */
    fun viecCanMayAo(): List<String> = BanDoTinhNang.DS.filter { it.chiMay }.map { it.ten }

    /** Tính năng bản Pro có thêm khi chưa cần máy ảo. */
    val DUOC_THEM = listOf(
        "Điều khiển máy qua Trợ năng: mở ứng dụng, chạm, gõ thay bạn",
        "Đọc thông báo Zalo, Facebook, thư để tóm tắt trong Hộp thông báo",
        "Nhắc việc từ thông báo và cảm biến",
    )

    fun daTuChoi(c: Context) = prefs(c).getBoolean("tu_choi", false)
    fun datTuChoi(c: Context) = prefs(c).edit().putBoolean("tu_choi", true).apply()
    fun choBao(c: Context) = prefs(c).getBoolean("cho_bao", false)
    fun datChoBao(c: Context, v: Boolean) = prefs(c).edit().putBoolean("cho_bao", v).apply()
}

@Composable
fun NangProHop(
    congKhai: Boolean = Edition.congKhai(LocalContext.current),
    daGhepMayChu: Boolean = !Edition.chuan(LocalContext.current),
    /** Lấy bản Pro và cài (thay được trong test). */
    layBanPro: suspend (Context) -> Updater.Release? = { Updater.banPro(it) },
    nang: suspend (Context, Updater.Release) -> Unit = { c, r -> Updater.nangLenPro(c, r) },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tuChoi by remember { mutableStateOf(NangPro.daTuChoi(context)) }
    var choBao by remember { mutableStateOf(NangPro.choBao(context)) }
    val update by Updater.state.collectAsStateWithLifecycle()
    var loi by remember { mutableStateOf<String?>(null) }
    if (NangPro.nenDeNghi(congKhai, daGhepMayChu, tuChoi) && !context.resources.getBoolean(com.drtamphuc.aiteam.R.bool.paos_play)) {
        val dang = update as? Updater.State.Downloading
        AlertDialog(
            onDismissRequest = { NangPro.datTuChoi(context); tuChoi = true },
            title = { Text("Nâng lên PAOS Pro?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Thiết bị đã ghép với máy chủ riêng. Bản Pro cài đè lên PAOS hiện tại, giữ nguyên ghi chú và cài đặt, và dùng được thêm:")
                    NangPro.DUOC_THEM.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Text("Việc cần máy ảo (máy chủ riêng) vẫn chưa dùng được cho tới khi bạn dựng và ghép máy ảo:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    NangPro.viecCanMayAo().forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    dang?.let { Text("Đang tải bản Pro… ${it.percent}%", color = MaterialTheme.colorScheme.primary) }
                    loi?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    (update as? Updater.State.Failed)?.let { Text(it.reason, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(enabled = dang == null, onClick = {
                    loi = null
                    scope.launch {
                        val r = layBanPro(context)
                        if (r == null) { loi = "Chưa lấy được bản Pro từ máy chủ, hãy thử lại khi có mạng."; return@launch }
                        NangPro.datChoBao(context, true)
                        nang(context, r)
                    }
                }) { Text("Nâng lên Pro") }
            },
            dismissButton = { TextButton({ NangPro.datTuChoi(context); tuChoi = true }) { Text("Để sau") } },
        )
    }

    if (NangPro.nenBaoSauNang(congKhai, daGhepMayChu, choBao)) {
        AlertDialog(
            onDismissRequest = { NangPro.datChoBao(context, false); choBao = false },
            title = { Text("Đã nâng lên PAOS Pro") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bản Pro đã sẵn sàng. Những việc dưới đây cần máy ảo nên chưa dùng được, vì máy này chưa ghép máy ảo nào:")
                    NangPro.viecCanMayAo().forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Text("Khi dựng xong máy ảo, ghép ở Cài đặt → Máy chủ; các mục trên sẽ tự mở.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { Button({ NangPro.datChoBao(context, false); choBao = false }) { Text("Đã hiểu") } },
        )
    }
}
