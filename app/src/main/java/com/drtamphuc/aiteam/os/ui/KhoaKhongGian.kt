package com.drtamphuc.aiteam.os.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R

/** Khoá Không gian bằng chính khoá màn hình của máy (vân tay, khuôn mặt, mã). PAOS không giữ mã nào. */
internal object KhoaKhongGian {
    /** Rời đi quá lâu thì khoá lại. */
    const val GIU_MS = 60_000L
    private var moLuc by mutableLongStateOf(0L)
    private fun so(c: Context) = c.applicationContext.getSharedPreferences("paos_khong_gian", Context.MODE_PRIVATE)
    fun bat(c: Context) = so(c).getBoolean("khoa", false)
    fun dat(c: Context, b: Boolean) { so(c).edit().putBoolean("khoa", b).apply(); if (b) moLuc = System.currentTimeMillis() }
    fun mayCoKhoa(c: Context) = c.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
    fun conMo(luc: Long, nay: Long) = luc > 0 && nay - luc in 0..GIU_MS
    fun dangKhoa(c: Context, nay: Long = System.currentTimeMillis()) = bat(c) && mayCoKhoa(c) && !conMo(moLuc, nay)
    /** Trí nhớ khoá sẵn từ đầu; máy có khoá màn hình là dùng, không cần đặt mã riêng. */
    fun batNho(c: Context) = so(c).getBoolean("khoa_nho", true)
    fun datNho(c: Context, b: Boolean) { so(c).edit().putBoolean("khoa_nho", b).apply(); moLuc = System.currentTimeMillis() }
    fun khoaNho(c: Context, nay: Long = System.currentTimeMillis()) = batNho(c) && mayCoKhoa(c) && !conMo(moLuc, nay)
    fun daMo() { moLuc = System.currentTimeMillis() }
    /** Rời màn đang khoá mà đã mở thì tính giờ từ lúc rời. Màn không khoá thì không được tính là đã mở khoá, kẻo mục khác mở theo. */
    fun roi(c: Context, nho: Boolean) { if (mayCoKhoa(c) && (if (nho) batNho(c) else bat(c))) daMo() }
    internal fun quenDaMo() { moLuc = 0L }
    @Suppress("DEPRECATION")
    fun yeuCau(c: Context, ten: String): Intent? = c.getSystemService(KeyguardManager::class.java)?.createConfirmDeviceCredentialIntent(ten, "Dùng khoá màn hình của máy")

    fun loiTat(c: Context): Boolean = runCatching {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("paos://os/khong-gian")).setClass(c, com.drtamphuc.aiteam.os.OsActivity::class.java)
        val s = androidx.core.content.pm.ShortcutInfoCompat.Builder(c, "khong-gian").setShortLabel("Ký Ức").setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(c, R.mipmap.ic_launcher)).setIntent(i).build()
        androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(c, s, null)
    }.getOrDefault(false)
}

@Composable
internal fun ManKhoa(ten: String = "Ký Ức", xong: () -> Unit) {
    val c = LocalContext.current
    val hoi = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == Activity.RESULT_OK) { KhoaKhongGian.daMo(); xong() } }
    fun mo() { KhoaKhongGian.yeuCau(c, "Mở $ten")?.let { runCatching { hoi.launch(it) } } }
    LaunchedEffect(Unit) { mo() }
    Page(ten) { item("khoa") {
        Column(Modifier.fillMaxWidth().padding(vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PaosRobot(RobotState.IDLE, 120.dp) {}
            Text("$ten đang khoá", style = MaterialTheme.typography.titleLarge)
            Text("Mở bằng vân tay, khuôn mặt hoặc mã của máy.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button({ mo() }) { Text("Mở khoá") }
        }
    } }
}

/** Công tắc khoá và lối tắt, nằm trong phần cách PAOS nhớ. */
@Composable
internal fun KhoaVaLoiTat() {
    val c = LocalContext.current
    var bat by remember { mutableStateOf(KhoaKhongGian.bat(c)) }
    val co = remember { KhoaKhongGian.mayCoKhoa(c) }
    val hoi = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == Activity.RESULT_OK) { KhoaKhongGian.dat(c, !bat); bat = !bat } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Khoá Ký Ức", style = MaterialTheme.typography.titleMedium)
            Text(if (co) "Mở bằng khoá màn hình của máy. Trợ lý vẫn trả lời được từ điều đã lưu." else "Cần đặt khoá màn hình cho máy trước.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Bật hay tắt đều phải qua khoá máy, để người khác cầm máy không tự gỡ khoá.
        Switch(bat, { KhoaKhongGian.yeuCau(c, if (bat) "Tắt khoá Ký Ức" else "Bật khoá Ký Ức")?.let { i -> runCatching { hoi.launch(i) } } }, Modifier.nhan("Khoá Ký Ức"), enabled = co)
    }
    var bao by remember { mutableStateOf(false) }
    OutlinedButton({ bao = !KhoaKhongGian.loiTat(c) }) { Text("Đưa Ký Ức ra màn hình chính") }
    if (bao) Text("Màn hình chính này không nhận lối tắt.", style = MaterialTheme.typography.bodySmall)
}
