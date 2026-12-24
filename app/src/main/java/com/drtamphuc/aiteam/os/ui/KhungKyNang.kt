package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.brain.KyNangKho
import com.drtamphuc.aiteam.os.brain.PaosKho

private fun tenNhom(nhom: String): String = when (nhom) {
    "tu-duy" -> "Tư duy"
    "tinh-toan" -> "Tính toán"
    "hoc-hoi" -> "Học hỏi"
    "dieu-huong" -> "Điều hướng"
    "cong-cu" -> "Công cụ"
    else -> nhom.ifBlank { "Khác" }
}

/**
 * Trình quản lý Kỹ năng & gói `.paos` theo dạng thẻ trực quan (thay cho công tắc gạt & khung cuộn nhỏ):
 * - Tìm kiếm + lọc theo trạng thái / nguồn (Tất cả, Đang bật, Tự nạp)
 * - Thẻ kỹ năng có trạng thái màu rõ ràng, chạm để xem chi tiết (hướng dẫn, từ khóa, công cụ, ví dụ)
 * - Hỗ trợ bật/tắt nhanh và gỡ kỹ năng tự nạp lẻ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KhungKyNang(
    skills: List<KyNangKho.Muc>,
    goi: List<PaosKho.Muc>,
    thongBao: String?,
    onBat: (String, Boolean) -> Unit,
    onGoGoi: (PaosKho.Muc) -> Unit,
    onNap: () -> Unit,
    onGoKyNang: ((String) -> Unit)? = null,
) {
    var tim by remember { mutableStateOf("") }
    var boLoc by remember { mutableStateOf("tat-ca") }
    var xemChiTiet by remember { mutableStateOf<KyNangKho.Muc?>(null) }
    var choGo by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    choGo?.let { (ten, go) ->
        AlertDialog(
            onDismissRequest = { choGo = null },
            title = { Text("Gỡ mục này?") },
            text = { Text("Sẽ gỡ “$ten” khỏi thiết bị. Hành động này không thể hoàn tác.") },
            confirmButton = { TextButton({ choGo = null; go() }) { Text("Xác nhận gỡ") } },
            dismissButton = { TextButton({ choGo = null }) { Text("Huỷ") } },
        )
    }

    val hien = remember(skills, tim, boLoc) {
        val q = tim.trim()
        skills.filter { m ->
            val hopLoc = when (boLoc) {
                "dang-bat" -> m.bat
                "tu-nap" -> !m.loi
                else -> true
            }
            val hopTim = q.isEmpty() ||
                khopTim(q, m.kyNang.ten, m.kyNang.moTa, m.kyNang.nhom)
            hopLoc && hopTim
        }
    }

    xemChiTiet?.let { m ->
        AlertDialog(
            onDismissRequest = { xemChiTiet = null },
            title = { Text(m.kyNang.ten) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${tenNhom(m.kyNang.nhom)} · ${if (m.loi) "Kỹ năng lõi" else "Kỹ năng tự nạp"} · ${if (m.bat) "Đang bật" else "Đang tắt"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (m.kyNang.moTa.isNotBlank()) Text(m.kyNang.moTa, style = MaterialTheme.typography.bodyMedium)
                    if (m.kyNang.kichHoat.isNotEmpty()) {
                        Text("Từ khóa kích hoạt: " + m.kyNang.kichHoat.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (m.kyNang.congCu.isNotEmpty()) {
                        Text("Công cụ dùng: " + m.kyNang.congCu.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (m.kyNang.huongDan.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp)) {
                            Text(m.kyNang.huongDan.take(400), Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({
                    onBat(m.kyNang.id, !m.bat)
                    xemChiTiet = null
                }) { Text(if (m.bat) "Tạm tắt" else "Bật dùng") }
            },
            dismissButton = {
                Row {
                    if (!m.loi && onGoKyNang != null) {
                        TextButton({
                            choGo = m.kyNang.ten to { onGoKyNang?.invoke(m.kyNang.id) }
                            xemChiTiet = null
                        }) { Text("Gỡ kỹ năng", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton({ xemChiTiet = null }) { Text("Đóng") }
                }
            },
        )
    }

    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Kỹ năng cho AI trên máy", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${skills.count { it.bat }} đang hoạt động · Chạm thẻ để xem chi tiết hoặc bật/tắt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onNap) { Text("Nạp gói .paos hoặc kỹ năng") }
        }

        Fold("Kỹ năng đang có (${skills.size})", "${skills.count { it.bat }} đang hoạt động — chạm để thu gọn", startOpen = true) {
            if (skills.size > 3) {
                OutlinedTextField(
                    value = tim,
                    onValueChange = { tim = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Tìm kỹ năng theo tên, nhóm…") },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(boLoc == "tat-ca", { boLoc = "tat-ca" }, label = { Text("Tất cả (${skills.size})") })
                    FilterChip(boLoc == "dang-bat", { boLoc = "dang-bat" }, label = { Text("Đang bật (${skills.count { it.bat }})") })
                    FilterChip(boLoc == "tu-nap", { boLoc = "tu-nap" }, label = { Text("Tự nạp (${skills.count { !it.loi }})") })
                }
            }

            if (hien.isEmpty()) {
                Text(
                    if (skills.isEmpty()) "Chưa có kỹ năng nào." else "Không có kỹ năng nào khớp bộ lọc.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    hien.forEach { m ->
                        Surface(
                            onClick = { xemChiTiet = m },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (m.bat) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, if (m.bat) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            m.kyNang.ten,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "${tenNhom(m.kyNang.nhom)} · ${if (m.loi) "Lõi" else "Tự nạp"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    AssistChip(
                                        onClick = { onBat(m.kyNang.id, !m.bat) },
                                        label = { Text(if (m.bat) "● Đang bật" else "○ Đã tắt") },
                                    )
                                }
                                if (m.kyNang.moTa.isNotBlank()) {
                                    Text(
                                        m.kyNang.moTa,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!m.loi && onGoKyNang != null) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton({ choGo = m.kyNang.ten to { onGoKyNang?.invoke(m.kyNang.id) } }) {
                                            Text("Gỡ kỹ năng", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Phần Gói .paos đã nạp dạng thẻ gọn rõ ràng, thu gọn mặc định & đóng khung cuộn
        Fold("Gói .paos đã nạp (${goi.size})", if (goi.isEmpty()) "Chưa nạp gói nào" else "Chạm để thu gọn hoặc gỡ gói", startOpen = true) {
            if (goi.isEmpty()) {
                Text("Chưa nạp gói nào. Bấm Nạp gói .paos hoặc kỹ năng ở trên.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    goi.forEach { g ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(g.ten, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${g.soHat} hạt tri thức · ${g.soKyNang} kỹ năng" + if (g.phienBan.isBlank()) "" else " · v${g.phienBan}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton({ choGo = g.ten to { onGoGoi(g) } }) { Text("Gỡ", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
        thongBao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}
