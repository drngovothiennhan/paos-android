package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.google.GoogleApi
import com.drtamphuc.aiteam.os.google.GoogleHeSinhThai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Dữ liệu tổng hợp của Trung tâm Kết nối PAOS Pro (AI, MCP, Agent, Máy ảo). */
internal data class ProHubSnap(
    val aiOnline: Int = 0,
    val aiTong: Int = 0,
    val soAgent: Int = 0,
    val soLichTuChay: Int = 0,
    val mcp: List<McpItem> = emptyList(),
    val mayAoTomTat: String = "",
) {
    data class McpItem(val id: String, val ten: String, val moTa: String, val kieu: String, val url: String, val bat: Boolean)

    companion object {
        fun parse(j: JSONObject): ProHubSnap {
            val aiArr = j.optJSONArray("ai") ?: JSONArray()
            var online = 0
            for (i in 0 until aiArr.length()) {
                val o = aiArr.optJSONObject(i) ?: continue
                if (o.optBoolean("ok", o.optString("status") == "ok")) online++
            }
            val agents = j.optJSONArray("agents") ?: JSONArray()
            val mcpArr = j.optJSONArray("mcp") ?: JSONArray()
            val mcpList = buildList {
                for (i in 0 until mcpArr.length()) {
                    val m = mcpArr.optJSONObject(i) ?: continue
                    add(
                        McpItem(
                            id = m.optString("id"),
                            ten = m.optString("ten"),
                            moTa = m.optString("moTa"),
                            kieu = m.optString("kieu", "mcp"),
                            url = m.optString("url"),
                            bat = m.optBoolean("bat", true),
                        ),
                    )
                }
            }
            val vm = j.optJSONObject("mayAo")
            val vmStr = if (vm != null) {
                "RAM ${vm.optDouble("ramDungGb", 0.0)}/${vm.optDouble("ramTongGb", 0.0)} GB · Chạy ${vm.optInt("chayLienTucGio", 0)} giờ"
            } else ""
            return ProHubSnap(online, aiArr.length(), agents.length(), j.optInt("soLichTuChay", 0), mcpList, vmStr)
        }
    }
}

/**
 * Thẻ Hệ sinh thái Google hợp nhất — "1 tài khoản Google cho tất cả" (dùng chung cho PAOS Chuẩn và PAOS Pro).
 * Hiển thị trạng thái 1 tài khoản Google + 5 dịch vụ cốt lõi (Gmail, Lịch, Drive, Docs/Sheets, Meet) + xem nhanh thư/tệp.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TheHeSinhThaiGoogle(refreshKey: Int = 0) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    val st = remember(refreshKey, tick) { GoogleHeSinhThai.trangThai(app) }
    val doThu = remember { GoogleHeSinhThai.xinDuocThu(app) }
    var dangTai by remember { mutableStateOf(false) }
    var ketQuaNhanh by remember { mutableStateOf<String?>(null) }
    var moSlideGemini by remember { mutableStateOf(false) }
    var coKhoaGemini by remember { mutableStateOf(com.drtamphuc.aiteam.os.ai.KeyVault.co(context, com.drtamphuc.aiteam.os.ai.Providers.Nha.GEMINI)) }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            ) {
                NenIcon(R.drawable.lu_sparkles, Mau.Lam, 44.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Google", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        st.email.isNotBlank() && st.coTokenOAuth -> "${st.email} · Đã nối Gmail, Lịch, Drive"
                        st.email.isNotBlank() -> "${st.email} · Dùng chung với Lịch & App Google"
                        st.coLichMay -> "Đang dùng Lịch Google trên máy"
                        else -> "Chưa nối"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            if (doThu) "Đăng nhập một lần để PAOS đọc thư mới, lịch và tệp Drive. PAOS chỉ đọc và soạn nháp, không tự gửi thư." else "Đăng nhập để có tài khoản PAOS, chỉ dùng tên và địa chỉ thư. Lịch học đọc thẳng từ lịch trên máy.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GoogleHeSinhThai.DichVu.entries.filter { doThu || st.coDichVu(it) }.forEach { dv ->
                val san = st.coDichVu(dv)
                FilterChip(
                    selected = san,
                    onClick = { GoogleHeSinhThai.moDichVu(context, dv) },
                    label = { Text(dv.ten + if (san) " ✓" else "", style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val dangNhap = {
                val ok = GoogleHeSinhThai.moDangNhapMotTaiKhoan(context, dayDu = true)
                if (!ok) ketQuaNhanh = "Máy chưa có trình duyệt để đăng nhập Google."
            }
            // Đã nối rồi thì nút đăng nhập chỉ là việc phụ, không mời bấm như chưa nối.
            if (st.coTokenOAuth) androidx.compose.material3.TextButton(dangNhap) { Text("Đăng nhập lại Google") }
            else if (doThu || st.email.isBlank()) Button(dangNhap, shape = RoundedCornerShape(14.dp)) { Text("Tiếp tục với Google") }
            FilledTonalButton(
                onClick = { moSlideGemini = true },
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(if (coKhoaGemini) "Đã có khóa Gemini" else "Lấy khóa Gemini miễn phí")
            }
            if (st.coTokenOAuth) {
                FilledTonalButton(
                    enabled = !dangTai,
                    onClick = {
                        dangTai = true; ketQuaNhanh = "Đang đọc Gmail & Drive…"
                        scope.launch {
                            ketQuaNhanh = withContext(Dispatchers.IO) {
                                runCatching {
                                    val tok = GoogleHeSinhThai.layTokenHopLe(app)
                                    if (tok.isBlank()) "Phiên Google đã hết hạn, bấm Đăng nhập lại Google."
                                    else {
                                        val thu = runCatching { GoogleApi.docThuMoi(tok, 3) }.getOrDefault(emptyList())
                                        val tep = runCatching { GoogleApi.timTepDrive(tok, "", 3) }.getOrDefault(emptyList())
                                        buildString {
                                            append("Gmail chưa đọc (${thu.size}): ")
                                            append(if (thu.isEmpty()) "không có thư mới." else thu.joinToString(" · ") { it.tieuDe.take(40) })
                                            append("\nDrive gần đây (${tep.size}): ")
                                            append(if (tep.isEmpty()) "trống." else tep.joinToString(" · ") { "${it.ten.take(32)} (${it.loai})" })
                                        }
                                    }
                                }.getOrElse { "Chưa đọc được Google: ${it.loiViet()}" }
                            }
                            dangTai = false
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                ) { Text(if (dangTai) "Đang đọc…" else "Kiểm tra Gmail & Drive") }
                TextButton({ GoogleHeSinhThai.ngatKetNoi(app); ketQuaNhanh = null; tick++ }) {
                    Text("Ngắt Google", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Text(
            "Lợi ích khóa Gemini miễn phí: dùng AI đám mây 0 đồng không cần máy chủ, đọc PDF/ảnh giáo trình & tra Google có nguồn, khóa lưu mã hóa riêng trên máy.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ketQuaNhanh?.let {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(it, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (moSlideGemini) {
        HopSlideGemini(
            onDong = { moSlideGemini = false },
            onDaLuu = { coKhoaGemini = com.drtamphuc.aiteam.os.ai.KeyVault.co(context, com.drtamphuc.aiteam.os.ai.Providers.Nha.GEMINI) },
        )
    }
}

/**
 * Trung tâm Kết nối PAOS Pro: AI Team, MCP & Webhook mở rộng, Agent/Lịch tự chạy và Máy ảo Oracle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TheTrungTamPro(go: (Screen) -> Unit, refreshKey: Int = 0) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var snap by remember { mutableStateOf<ProHubSnap?>(null) }
    var loi by remember { mutableStateOf<String?>(null) }
    var dangTai by remember { mutableStateOf(true) }
    var moThemMcp by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey, reload) {
        dangTai = true; loi = null
        val kq = withContext(Dispatchers.IO) {
            runCatching { ProHubSnap.parse(Api(app).getObject("/api/pro/ket-noi")) }
        }
        kq.onSuccess { snap = it }.onFailure { loi = "Chưa tải được trạng thái Pro Hub (kiểm tra kết nối máy chủ)." }
        dangTai = false
    }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                NenIcon(R.drawable.lu_hard_drive, Mau.Lam, 44.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Đội AI và máy chủ", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        dangTai && snap == null -> "Đang kiểm tra đội AI và máy chủ…"
                        snap != null -> "Đội AI ${snap!!.aiOnline}/${snap!!.aiTong} đang sẵn sàng · ${snap!!.mcp.count { it.bat }} công cụ đang bật"
                        else -> "Đội AI, công cụ và máy chủ"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            TextButton({ reload++ }, enabled = !dangTai) { Text("Làm mới") }
        }
        if (snap?.mayAoTomTat?.isNotBlank() == true) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)) {
                Text(
                    "Máy chủ đang chạy tốt",
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        loi?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton({ go(Screen.GUIDE_API) }, shape = RoundedCornerShape(14.dp)) { Text("Tài khoản AI") }
            FilledTonalButton({ go(Screen.SCHEDULES) }, shape = RoundedCornerShape(14.dp)) { Text("Lịch tự chạy (${snap?.soLichTuChay ?: 0})") }
            OutlinedButton({ go(Screen.CENTER) }, shape = RoundedCornerShape(14.dp)) { Text("Máy chủ") }
            OutlinedButton({ moThemMcp = true }, shape = RoundedCornerShape(14.dp)) { Text("+ Thêm công cụ") }
        }

        val dsMcp = snap?.mcp.orEmpty()
        var moMcp by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        if (dsMcp.isNotEmpty()) TextButton({ moMcp = !moMcp }) { Text(if (moMcp) "Thu gọn công cụ" else "Công cụ mở rộng (${dsMcp.count { it.bat }}/${dsMcp.size} đang bật)") }
        if (dsMcp.isNotEmpty() && moMcp) {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dsMcp.forEach { m ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(m.ten, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (m.moTa.isNotBlank()) Text(m.moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (m.url.isNotBlank()) Text(m.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Switch(
                                checked = m.bat, modifier = Modifier.nhan("Bật ${m.ten}"),
                                onCheckedChange = { batMoi ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            runCatching {
                                                Api(app).post("/api/pro/mcp", JSONObject().put("action", "toggle").put("id", m.id).put("bat", batMoi))
                                            }
                                        }
                                        reload++
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (moThemMcp) {
        HopThemMcp(
            dong = { moThemMcp = false },
            daThem = { moThemMcp = false; reload++ },
        )
    }
}

@Composable
private fun HopThemMcp(dong: () -> Unit, daThem: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var ten by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var moTa by remember { mutableStateOf("") }
    var bao by remember { mutableStateOf<String?>(null) }
    var dangLuu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = dong,
        shape = RoundedCornerShape(26.dp),
        title = { Text("Thêm kết nối MCP / Webhook") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(ten, { ten = it; bao = null }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tên kết nối (vd: Notion MCP)") })
                OutlinedTextField(url, { url = it.trim(); bao = null }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Địa chỉ URL (https://…)") })
                OutlinedTextField(moTa, { moTa = it }, Modifier.fillMaxWidth(), maxLines = 2, label = { Text("Mô tả công năng (không bắt buộc)") })
                bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                enabled = !dangLuu && ten.trim().length >= 2 && url.startsWith("http"),
                onClick = {
                    dangLuu = true; bao = null
                    scope.launch {
                        val kq = withContext(Dispatchers.IO) {
                            runCatching {
                                Api(app).post("/api/pro/mcp", JSONObject().put("action", "add").put("ten", ten.trim()).put("url", url.trim()).put("moTa", moTa.trim()))
                            }
                        }
                        dangLuu = false
                        kq.onSuccess { j ->
                            if (j.optBoolean("ok", true)) daThem()
                            else bao = j.optString("error", "Không thêm được kết nối.")
                        }.onFailure { bao = it.loiViet("Lỗi kết nối máy chủ.") }
                    }
                },
            ) { Text(if (dangLuu) "Đang lưu…" else "Lưu kết nối") }
        },
        dismissButton = { TextButton(dong) { Text("Hủy") } },
    )
}
