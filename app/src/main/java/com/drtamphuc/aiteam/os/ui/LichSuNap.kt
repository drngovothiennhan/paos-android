package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import org.json.JSONObject

/** Rút gọn đường dẫn dài để mỗi lần nạp chỉ chiếm một dòng. */
internal fun tenLanNap(j: JSONObject): String {
    val t = j.optString("ten").ifBlank { j.optString("nguon") }
    return if (t.startsWith("http")) t.substringAfter("//").substringBefore('?').let { if (it.length > 44) it.take(30) + "…" + it.takeLast(10) else it } else t
}

/**
 * Lịch sử nạp tri thức: nằm trong một khung cao tối đa 320dp, cuộn bên trong, không kéo dài cả trang.
 * Xoá từng lần hoặc xoá tất cả (việc đang chạy được giữ lại).
 */
@Composable
internal fun LichSuNap(jobs: List<JSONObject>, onXoa: (String) -> Unit, onXoaHet: () -> Unit) {
    var hoi by remember { mutableStateOf(false) }
    val xoaDuoc = jobs.count { it.optString("trangThai") !in setOf("cho", "dang-chay") }
    Card(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Lịch sử nạp", style = MaterialTheme.typography.titleSmall)
                    Text("${jobs.size} lần gần đây", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton({ hoi = true }, enabled = xoaDuoc > 0) { Text("Xoá lịch sử", color = if (xoaDuoc > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline) }
            }
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                jobs.forEach { j -> DongLanNap(j, onXoa) }
            }
        }
    }
    if (hoi) AlertDialog(
        onDismissRequest = { hoi = false },
        title = { Text("Xoá lịch sử nạp?") },
        text = { Text("Chỉ xoá danh sách này ($xoaDuoc lần). Tài liệu đã nạp vào Kho vẫn giữ nguyên, các lần đang chạy cũng không bị xoá.") },
        confirmButton = { Button({ hoi = false; onXoaHet() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Xoá lịch sử") } },
        dismissButton = { TextButton({ hoi = false }) { Text("Giữ lại") } },
    )
}

@Composable
private fun DongLanNap(j: JSONObject, onXoa: (String) -> Unit) {
    val st = j.optString("trangThai")
    val chay = st == "dang-chay" || st == "cho"
    val mau = when (st) {
        "xong" -> androidx.compose.ui.graphics.Color(0xFF2E9E5B)
        "loi" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val nhan = when (st) { "xong" -> "Xong"; "loi" -> "Lỗi"; "cho" -> "Chờ"; else -> "Đang nạp" }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tenLanNap(j), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                Text(
                    if (st == "loi") "Lỗi: " + j.optString("loi") else j.optString("buoc"),
                    style = MaterialTheme.typography.bodySmall, maxLines = 2,
                    color = if (st == "loi") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(nhan, style = MaterialTheme.typography.labelMedium, color = mau, modifier = Modifier.padding(horizontal = 6.dp))
            if (!chay) IconButton({ onXoa(j.optString("id")) }, Modifier.size(36.dp)) {
                Lu(R.drawable.lu_x, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant, label = "Xoá lần nạp này")
            }
        }
        if (chay) {
            val tong = j.optInt("tong"); val xong = j.optInt("xong")
            if (tong > 0) LinearProgressIndicator(progress = { xong / tong.toFloat() }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        val bo = j.optJSONArray("boQua")
        if (bo != null && bo.length() > 0) Text("Bỏ qua ${bo.length()}: " + (0 until minOf(2, bo.length())).joinToString("; ") { bo.optString(it).take(60) },
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}
