package com.drtamphuc.aiteam.os.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.ai.Providers
import com.drtamphuc.aiteam.os.ai.SystemAi
import com.drtamphuc.aiteam.os.congdong.CongDong
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.NotSignedIn
import com.drtamphuc.aiteam.os.device.GoogleMay
import com.drtamphuc.aiteam.os.device.LichMay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Kết nối theo mục đích, giữ route Screen.TOOLS cho các lối tắt cũ. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var nangCao by rememberSaveable { mutableStateOf(false) }
    var danhMuc by rememberSaveable { mutableStateOf(false) }
    var dm by remember { mutableStateOf<JSONObject?>(null) }
    val nguoi = remember(refresh) { CongDong.nguoi(app) }
    val mayChu = remember(refresh) { WidgetApiClient.canCall(app) }
    val soKhoa = remember(refresh) { Providers.Nha.entries.count { KeyVault.co(app, it) } }
    var aiStatus by remember { mutableStateOf("Đang kiểm tra…") }
    var serverStatus by remember(refresh) { mutableStateOf<String?>(null) }
    var dangKiemTra by remember(refresh) { mutableStateOf(false) }
    var hoiThoat by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose {}
    }

    LaunchedEffect(refresh) {
        aiStatus = withContext(Dispatchers.IO) {
            when {
                ModelPack.installed(app, ModelPack.PRO) -> "Đã có " + ModelPack.tenBan(app, ModelPack.PRO)
                ModelPack.installed(app, ModelPack.BRAIN) -> "Đã có " + ModelPack.tenBan(app, ModelPack.BRAIN)
                else -> "Chưa cài, không bắt buộc"
            }
        }
    }

    LaunchedEffect(nangCao, danhMuc) {
        if (nangCao && danhMuc) dm = withContext(Dispatchers.IO) { danhMucCongCu(app) }
    }

    Page("Kết nối của tôi") {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Kết nối khi bạn cần", style = MaterialTheme.typography.titleLarge)
                    Text("Ghi chú, việc cần làm và ghi âm dùng được ngay. Chọn dịch vụ theo việc bạn muốn làm.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            TheKetNoi(R.drawable.lu_user, "Tài khoản PAOS", nguoi?.email ?: "Chưa đăng nhập",
                "Một tài khoản dùng cho mọi phần của PAOS. Không bắt buộc.") {
                OutlinedButton({ go(Screen.ACCOUNT) }) { Text(if (nguoi == null) "Đăng nhập PAOS" else "Quản lý tài khoản") }
            }
        }
        item {
            if (!Edition.congKhai(app) || mayChu) TheHeSinhThaiGoogle(refresh)
        }
        if (mayChu) item { // chưa ghép máy chủ thì khối này chỉ báo lỗi kết nối
            TheTrungTamPro(go, refresh)
        }
        if (!mayChu) item { TheMayChuChung { go(Screen.ACCOUNT) } }
        item { GoogleTrenMay() }
        item {
            TheKetNoi(R.drawable.lu_bot, "AI trên máy", aiStatus, "Trả lời thay khi mất mạng hoặc không AI nào trả lời được.") {
                OutlinedButton({ go(Screen.DEVICE) }) { Text("Quản lý mô hình") }
            }
        }
        if (!Edition.congKhai(app) || mayChu) item {
            TheKetNoi(
                R.drawable.lu_link,
                "Máy chủ PAOS",
                serverStatus ?: if (mayChu) "Có phiên trên máy · Chưa kiểm tra" else "Chưa ghép máy chủ",
                "Dùng cho việc chạy nền, tài liệu trên máy chủ và nhóm AI. Dùng tài khoản máy chủ đã được cấp quyền.",
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ openWeb(context, "/login") }) { Text(if (mayChu) "Mở trang máy chủ" else "Đăng nhập máy chủ") }
                    if (mayChu) TextButton({
                        dangKiemTra = true
                        serverStatus = "Đang kiểm tra…"
                        scope.launch {
                            serverStatus = withContext(Dispatchers.IO) { kiemTraMayChu(app) }
                            dangKiemTra = false
                        }
                    }, enabled = !dangKiemTra) { Text("Kiểm tra kết nối") }
                    if (mayChu && !hoiThoat) TextButton({ hoiThoat = true }, enabled = !dangKiemTra) { Text("Đăng xuất") }
                }
                if (hoiThoat) {
                    Text("Đăng xuất máy chủ trên máy này? Ghi chú và việc đã lưu trên máy vẫn còn; Trợ lý sẽ trả lời bằng AI trên máy.", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({
                            dangKiemTra = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { com.drtamphuc.aiteam.os.DangXuatMayChu.lam(app) }
                                hoiThoat = false; dangKiemTra = false; refresh++
                                android.widget.Toast.makeText(app, if (ok) "Đã đăng xuất máy chủ" else "Đã đăng xuất trên máy này. Máy chủ chưa phản hồi, phiên cũ sẽ tự hết hạn.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }, enabled = !dangKiemTra) { Text("Đăng xuất") }
                        TextButton({ hoiThoat = false }, enabled = !dangKiemTra) { Text("Ở lại") }
                    }
                }
            }
        }
        item {
            Panel(onClick = { nangCao = !nangCao }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Nâng cao", style = MaterialTheme.typography.titleMedium)
                        Text("Nhà cung cấp AI riêng và danh mục công cụ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Lu(if (nangCao) R.drawable.lu_chevron_down else R.drawable.lu_chevron_right, Modifier.size(20.dp))
                }
            }
        }
        if (nangCao) {
            item {
                TheKetNoi(R.drawable.lu_sparkles, "Khóa AI riêng",
                    if (soKhoa > 0) "Đã lưu khóa của $soKhoa nhà cung cấp" else "Chưa lưu khóa AI",
                    "Quản lý khóa do bạn tạo và thử kết nối với nhà cung cấp. Chi phí tính theo tài khoản của bạn.") {
                    OutlinedButton({ go(Screen.GUIDE_API) }) { Text("Quản lý khóa AI") }
                }
            }
            item {
                Panel {
                    Text("Công cụ AI và MCP", style = MaterialTheme.typography.titleMedium)
                    Text("Danh mục mở trang chính thức của các dịch vụ. MCP trên điện thoại phụ thuộc cấu hình của máy chủ.", style = MaterialTheme.typography.bodySmall)
                    TextButton({ danhMuc = !danhMuc }) { Text(if (danhMuc) "Ẩn danh mục" else "Mở danh mục") }
                }
            }
            if (danhMuc) {
                val nhom = dm?.optJSONArray("nhom")
                if (nhom == null) item { Text("Đang đọc danh mục…") }
                for (g in 0 until (nhom?.length() ?: 0)) {
                    val n = nhom?.optJSONObject(g) ?: continue
                    item { SectionLabel(n.optString("ten")) }
                    val muc = n.optJSONArray("muc")
                    for (k in 0 until (muc?.length() ?: 0)) {
                        val m = muc?.optJSONObject(k) ?: continue
                        item {
                            Panel(onClick = {
                                val url = m.optString("url")
                                if (url.startsWith("https://")) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }) {
                                Text(m.optString("ten"), style = MaterialTheme.typography.titleSmall)
                                Text(m.optString("moTa"), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun kiemTraMayChu(c: Context): String = try {
    val kq = Api(c).getObject("/api/widget/summary")
    if (kq.optBoolean("ok")) "Đã xác minh kết nối" else "Máy chủ chưa xác nhận kết nối"
} catch (_: NotSignedIn) {
    "Cần đăng nhập máy chủ lại"
} catch (_: Exception) {
    "Chưa liên lạc được máy chủ · Hãy thử lại"
}

private fun danhMucCongCu(c: Context): JSONObject {
    val prefs = c.getSharedPreferences("paos_cong_cu", Context.MODE_PRIVATE)
    return runCatching {
        Api(c).getObject("/api/cong-dong/danh-muc-cong-cu").also { j ->
            require((j.optJSONArray("nhom")?.length() ?: 0) > 0)
            prefs.edit().putString("dm", j.toString()).apply()
        }
    }.getOrElse {
        runCatching { JSONObject(requireNotNull(prefs.getString("dm", null))) }.getOrElse {
            c.assets.open("danh-muc-cong-cu.json").bufferedReader(Charsets.UTF_8).use { stream -> JSONObject(stream.readText()) }
        }
    }
}

@Composable
private fun TheKetNoi(icon: Int, tieuDe: String, trangThai: String, moTa: String, hanhDong: @Composable () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NenIcon(icon, Mau.theoTen(tieuDe), 44.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tieuDe, style = MaterialTheme.typography.titleMedium)
                Text(trangThai, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        Text(moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        hanhDong()
    }
}

/** PAOS đọc lịch Android khi được cấp quyền. Chọn lịch dùng chung cho Hôm nay và Trợ lý. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoogleTrenMay() {
    val context = LocalContext.current
    var daXinQuyen by rememberSaveable { mutableStateOf(false) }
    val xin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        daXinQuyen = true
        LichMayState.tick++
    }
    var duyetLich by rememberSaveable { mutableStateOf(false) }
    var ds by remember { mutableStateOf<List<LichMay.Lich>?>(null) }
    var dangDoc by remember { mutableStateOf(false) }
    var kiemTra by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        kiemTra++
        onPauseOrDispose {}
    }
    val tick = LichMayState.tick
    val coLich = remember(tick, kiemTra) { LichMay.coQuyen(context) }
    val idLich = remember(tick) { LichMay.lichDaChon(context) }
    LaunchedEffect(coLich, kiemTra, tick) {
        dangDoc = coLich
        ds = if (coLich) withContext(Dispatchers.IO) { LichMay.danhSachLich(context.applicationContext) } else null
        dangDoc = false
    }
    val trangThai = when {
        !coLich -> "Chưa cấp quyền đọc lịch"
        dangDoc -> "Đã cấp quyền · Đang đọc nguồn lịch"
        ds == null -> "Đã cấp quyền · Chưa đọc được nguồn lịch"
        ds?.isEmpty() == true -> "Đã cấp quyền · Chưa thấy nguồn lịch"
        idLich == null -> "Đang dùng các lịch hiện trên máy"
        else -> ds?.firstOrNull { it.id == idLich }?.ten ?: "Lịch đã chọn không còn khả dụng"
    }
    TheKetNoi(R.drawable.lu_calendar, "Lịch trên máy", trangThai,
        "Dùng lịch đã đồng bộ vào Android. Quyền đọc lịch áp dụng cho Hôm nay và Trợ lý.") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!coLich) Button({ xin.launch(Manifest.permission.READ_CALENDAR) }) { Text("Cho đọc lịch") }
            if (coLich) OutlinedButton({ duyetLich = true }, enabled = ds != null) { Text("Chọn lịch") }
            if (!coLich && daXinQuyen) TextButton({
                val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                runCatching { context.startActivity(intent) }
            }) { Text("Mở cài đặt quyền") }
            TextButton({ GoogleMay.themSuKien(context) }) { Text("Thêm sự kiện") }
        }
    }
    if (duyetLich && coLich) {
        fun chon(id: Long?) {
            LichMay.chonLich(context, id)
            LichMayState.tick++
            duyetLich = false
        }
        AlertDialog(
            onDismissRequest = { duyetLich = false },
            title = { Text("Lịch dùng trong PAOS") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton({ chon(null) }) { Text("Các lịch hiện trên máy" + if (idLich == null) " (đang chọn)" else "") }
                    ds.orEmpty().forEach { lich -> TextButton({ chon(lich.id) }) {
                        Column {
                            Text(lich.ten + if (idLich == lich.id) " (đang chọn)" else "")
                            if (lich.taiKhoan.isNotBlank()) Text(lich.taiKhoan, style = MaterialTheme.typography.bodySmall)
                        }
                    } }
                }
            },
            confirmButton = { TextButton({ duyetLich = false }) { Text("Đóng") } },
        )
    }
}
