package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.ngay.LichTrung
import com.drtamphuc.aiteam.os.ngay.NguonViec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import org.json.JSONObject

/**
 * Thẻ máy chủ trên màn Hôm nay: "Lịch trùng giờ" (U02) và "Việc PAOS phát hiện" (C04, có đoạn nguồn và "chưa nêu").
 * Một lần đọc `/api/today` mỗi 2 phút cho cả hai thẻ. Không có dữ liệu thì không hiện gì; bản chuẩn không gọi máy chủ.
 */
@Composable
fun TheMayChuHomNay(onXuLy: ((String) -> Unit)? = null) {
    val context = LocalContext.current
    if (com.drtamphuc.aiteam.os.Edition.chuan(context)) return
    val prefs = remember { context.applicationContext.getSharedPreferences("paos_lich_trung", android.content.Context.MODE_PRIVATE) }
    val homNay = remember { java.time.LocalDate.now().toString() }
    var daAn by remember { mutableStateOf(prefs.getStringSet("an_$homNay", emptySet())?.toSet() ?: emptySet()) }
    var xung by remember { mutableStateOf(emptyList<LichTrung.XungDot>()) }
    var phat by remember { mutableStateOf(emptyList<NguonViec.Muc>()) }
    var lan by remember { mutableIntStateOf(0) }
    LaunchedEffect(lan) {
        while (true) {
            runCatching { withContext(Dispatchers.IO) { Api(context.applicationContext).getObject("/api/today") } }
                .onSuccess { j -> xung = LichTrung.doc(j); phat = NguonViec.phatHien(j) }
            delay(120_000)
        }
    }
    val xungHien = xung.filter { LichTrung.khoa(it) !in daAn }
    if (xungHien.isEmpty() && phat.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (xungHien.isNotEmpty()) TheLichTrung(
            xungHien,
            onXuLy = onXuLy,
            onAn = {
                val moi = daAn + xungHien.map { LichTrung.khoa(it) }
                daAn = moi
                prefs.edit().putStringSet("an_$homNay", moi).apply()
            },
        )
        if (phat.isNotEmpty()) TheViecPhatHien(phat) { id -> phat = phat.filterNot { it.id == id }; lan++ }
    }
}

/** U02: nêu đúng cặp lịch chồng giờ và phương án hành động thật (chạm phương án hoặc Nhờ PAOS xử lý để mở Trợ lý ngay). */
@Composable
internal fun TheLichTrung(
    ds: List<LichTrung.XungDot>,
    onXuLy: ((String) -> Unit)? = null,
    onAn: (() -> Unit)? = null,
) {
    var moRong by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val spec = Look.spec
    val isDark = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
    val cardBg = if (isDark) Color(0xFF121A17) else Color(0xFFFFFFFF)
    val tileBg = if (isDark) Color(0xFF1A2420) else Color(0xFFF3F6F4)
    val mutedBg = if (isDark) Color(0xFF212D28) else Color(0xFFE7ECE9)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaosIconBadge(icon = R.drawable.lu_calendar, size = 34.dp, iconSize = 17.dp, tint = cs.error)
            Column(Modifier.weight(1f)) {
                Text("Lịch trùng giờ hôm nay (${ds.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = cs.error)
                Text("Chạm phương án để PAOS soạn nháp xử lý.", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            if (onAn != null) {
                Surface(onClick = onAn, shape = CircleShape, color = mutedBg, modifier = Modifier.size(30.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        ChuHinh("✕", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
        HorizontalDivider(color = cs.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f))
        ds.forEach { x ->
            val aText = LichTrung.dong(x.a)
            val bText = LichTrung.dong(x.b)
            val tatCaGoiY = x.phuongAn.ifEmpty { listOf(LichTrung.goiY(x)) }
            val goiY = if (moRong) tatCaGoiY else tatCaGoiY.take(1)
            Surface(shape = RoundedCornerShape(spec.tileDp.dp), color = tileBg, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(LichTrung.tomTat(x), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                    Text("• $aText", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text("• $bText", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    goiY.forEach { pa ->
                        val lenh = "Lịch hôm nay bị trùng giữa ($aText) và ($bText). Hãy xử lý theo phương án: $pa (chỉ soạn nháp tin nhắn/email xin dời lịch hoặc đề xuất khung giờ thay thế để tôi duyệt, tuyệt đối không tự gửi)."
                        Surface(
                            onClick = { onXuLy?.invoke(lenh) },
                            shape = RoundedCornerShape((spec.tileDp - 4).coerceAtLeast(8).dp),
                            color = cardBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().paosPressScale(haptic = true),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Lu(R.drawable.lu_sparkles, Modifier.size(15.dp), tint = cs.primary)
                                Text(
                                    pa,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = cs.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                Lu(R.drawable.lu_chevron_right, Modifier.size(15.dp), tint = cs.primary)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            if (ds.any { it.phuongAn.size > 1 }) {
                TextButton({ moRong = !moRong }) { Text(if (moRong) "Thu gọn" else "Xem thêm phương án") }
            } else {
                Text("Chỉ soạn nháp, không tự gửi.", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            if (onXuLy != null) {
                val dau = ds.first()
                val lenhNhanh = "Tôi có ${ds.size} cặp lịch trùng giờ hôm nay (đầu tiên là ${LichTrung.dong(dau.a)} trùng với ${LichTrung.dong(dau.b)}). Hãy phân tích ưu tiên và soạn nháp xử lý để tôi duyệt."
                Surface(
                    onClick = { onXuLy(lenhNhanh) },
                    shape = CircleShape,
                    color = cs.primary,
                    contentColor = cs.onPrimary,
                    modifier = Modifier.paosPressScale(haptic = true),
                ) {
                    Text(
                        "✦ Nhờ PAOS xử lý",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

/** C04: việc PAOS rút từ thư/tin nhắn/ghi chú đang chờ Sếp xác nhận; đồng bộ chuẩn ColorOS 15 / One UI 7. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun TheViecPhatHien(ds: List<NguonViec.Muc>, daXu: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
    val tileBg = if (isDark) Color(0xFF1A2420) else Color(0xFFF3F6F4)
    val mutedBg = if (isDark) Color(0xFF212D28) else Color(0xFFE7ECE9)
    var dang by remember { mutableStateOf<String?>(null) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(34.dp).background(cs.primary.copy(alpha = if (isDark) 0.22f else 0.12f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Lu(R.drawable.lu_sparkles, Modifier.size(17.dp), tint = cs.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(if (ds.size == 1) "Em thấy một việc trong tin nhắn" else "Em thấy ${ds.size} việc trong tin nhắn", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                Text("Đúng thì em theo dõi và nhắc sớm.", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = cs.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f))
        ds.forEach { m ->
            androidx.compose.runtime.key(m.id, m.viec) {
                Surface(shape = RoundedCornerShape(16.dp), color = tileBg, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(m.viec, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface, maxLines = 3)
                        DongNguonViec(m)
                        if (m.chuanBi.isNotBlank()) Text("Cần chuẩn bị: ${m.chuanBi}", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        fun gui(act: String, han: LocalDate? = null) {
                            if (dang != null) return
                            dang = m.id
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { Api(context.applicationContext).let { api ->
                                    if (han != null) api.post("/api/cam-ket", JSONObject().put("action", "update").put("id", m.id).put("han", han.toString()))
                                    api.post("/api/cam-ket", JSONObject().put("action", act).put("id", m.id)) } } }
                                    .onSuccess { daXu(m.id); if (act == "xac-nhan") com.drtamphuc.aiteam.os.data.SyncWorker.soon(context) }
                                    .onFailure { android.widget.Toast.makeText(context, "Chưa lưu được: ${it.loiViet("lỗi kết nối")}", android.widget.Toast.LENGTH_SHORT).show() }
                                dang = null
                            }
                        }
                        // Tin không nói ngày thì hỏi một câu, không đoán.
                        if (m.id.isNotBlank() && m.hanChuaNeu) FlowRow(verticalArrangement = Arrangement.spacedBy(0.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Hạn khi nào ạ?", Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodyMedium)
                            listOf("Hôm nay" to 0L, "Mai" to 1L, "3 ngày nữa" to 3L, "Tuần sau" to 7L).forEach { (chu, n) -> androidx.compose.material3.TextButton({ gui("xac-nhan", LocalDate.now().plusDays(n)) }) { Text(chu) } }
                        }
                        if (m.id.isNotBlank()) FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NguonViec.lamGiup(m)?.let { (nhan, cau) ->
                                Surface(onClick = { Handoff.text = cau; OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) }, shape = CircleShape, color = cs.primary) {
                                    Text(nhan, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = cs.onPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                            listOf("xac-nhan" to "Đúng", "bo-qua" to "Bỏ qua").forEach { (act, chu) ->
                                val ok = act == "xac-nhan"
                                Surface(
                                    onClick = { gui(act) },
                                    shape = CircleShape,
                                    color = if (ok) cs.primary.copy(alpha = if (isDark) 0.24f else 0.14f) else mutedBg,
                                ) {
                                    Text(
                                        chu,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (ok) cs.primary else cs.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Hai dòng nhỏ dưới tên việc: hạn/người giao và đoạn nguồn nguyên văn. Dùng chung cho thẻ phát hiện và danh sách Đang theo dõi. */
@Composable
internal fun DongNguonViec(m: NguonViec.Muc) {
    val chuaNeu = NguonViec.hanHienThi(m) == NguonViec.CHUA_NEU || NguonViec.nguoiHienThi(m) == NguonViec.CHUA_NEU
    Text(NguonViec.dongHan(m), style = MaterialTheme.typography.labelSmall,
        color = if (chuaNeu) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
    NguonViec.nguonHienThi(m).takeIf { it.isNotBlank() }?.let {
        Text("Nguồn: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4)
    }
}
