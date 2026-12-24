package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

internal val DANG_DUNG = setOf("dang-dung", "xep-hang")
private val XONG = setOf("xong", "hoan-thanh", "da-xong")

internal fun videoCua(p: JSONObject): String {
    val files = p.optJSONObject("files") ?: JSONObject()
    return files.optString("gui").ifBlank { files.optString("video") }
}

/**
 * Video đã tạo gom trong một khối cao tối đa 420dp, cuộn ngay trong khối.
 * Xoá từng video hoặc dọn tất cả video đã xong; video đang dựng không xoá được.
 */
@Composable
internal fun KhoiVideo(
    projects: List<JSONObject>,
    onXem: (String, String) -> Unit,
    onXoa: (String) -> Unit,
    onDon: (List<String>) -> Unit,
    onHanhDong: (String, String) -> Unit,
    dangDon: Boolean = false,
    ketQuaDon: String? = null,
    tepDuAn: @Composable (JSONObject) -> Unit = {},
) {
    var hoiDon by remember { mutableStateOf(false) }
    var hoiXoa by remember { mutableStateOf<JSONObject?>(null) }
    val daXong = projects.filter { it.optString("trang_thai") in XONG }
    Card(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Video đã tạo", style = MaterialTheme.typography.titleSmall)
                    Text("${projects.size} video" + if (daXong.isNotEmpty()) " · ${daXong.size} đã xong" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton({ hoiDon = true }, enabled = daXong.isNotEmpty() && !dangDon) {
                    Text(if (dangDon) "Đang dọn…" else "Dọn video đã xong", color = if (daXong.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline)
                }
            }
            ketQuaDon?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            // Cuộn chung với cả trang, không có khung cuộn nhỏ bên trong.
            var hien by remember { mutableStateOf(5) }
            Column {
                projects.take(hien).forEachIndexed { i, p ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DongVideo(p, onXem, { hoiXoa = p }, onHanhDong)
                    tepDuAn(p)
                }
                if (projects.size > hien) TextButton({ hien += 10 }) { Text("Xem thêm ${projects.size - hien} video") }
            }
        }
    }
    hoiXoa?.let { p ->
        AlertDialog(
            onDismissRequest = { hoiXoa = null },
            title = { Text("Xoá video này?") },
            text = { Text("“${p.optString("tieu_de")}” và các tệp dựng của nó sẽ bị xoá khỏi máy chủ, không khôi phục được.") },
            confirmButton = { Button({ hoiXoa = null; onXoa(p.optString("id")) }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Xoá video") } },
            dismissButton = { TextButton({ hoiXoa = null }) { Text("Giữ lại") } },
        )
    }
    if (hoiDon) AlertDialog(
        onDismissRequest = { hoiDon = false },
        title = { Text("Dọn video đã xong?") },
        text = { Text("Xoá ${daXong.size} video đã dựng xong khỏi máy chủ, không khôi phục được. Video đang dựng, đang chờ duyệt hoặc bị lỗi được giữ lại.") },
        confirmButton = { Button({ hoiDon = false; onDon(daXong.map { it.optString("projectDir").ifBlank { it.optString("id") } }) }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Dọn ${daXong.size} video") } },
        dismissButton = { TextButton({ hoiDon = false }) { Text("Giữ lại") } },
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DongVideo(p: JSONObject, onXem: (String, String) -> Unit, onXoa: () -> Unit, onHanhDong: (String, String) -> Unit) {
    val video = videoCua(p)
    val st = p.optString("trang_thai")
    val nhan = when (st) {
        in XONG -> "Xong"; "dang-dung" -> "Đang dựng ${p.optInt("tien_do")}%"; "xep-hang" -> "Đang xếp hàng"
        "loi" -> "Lỗi"; "cho-duyet" -> "Chờ duyệt kịch bản"; "da-duyet" -> "Đã duyệt"; else -> st
    }
    val mau = when (st) {
        in XONG -> androidx.compose.ui.graphics.Color(0xFF2E9E5B)
        "loi" -> MaterialTheme.colorScheme.error
        "cho-duyet" -> androidx.compose.ui.graphics.Color(0xFFB7791F)
        else -> MaterialTheme.colorScheme.primary
    }
    val diem = if (p.has("diem") && !p.isNull("diem")) " · ${p.optDouble("diem")}/10" else ""
    val canh = if (p.optInt("so_canh") > 0) " · ${p.optInt("so_canh")} cảnh" else ""
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(p.optString("tieu_de"), style = MaterialTheme.typography.bodyLarge, maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(nhan, style = MaterialTheme.typography.labelLarge, color = mau)
            Text(" · ${p.optString("khung")}$canh$diem", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (st == "dang-dung") LinearProgressIndicator(progress = { p.optInt("tien_do") / 100f }, modifier = Modifier.fillMaxWidth())
        if (st == "loi") Text(p.optString("loi").take(240), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (video.isNotBlank()) Button({ onXem(p.optString("tieu_de"), video) }) { Text("Xem video") }
            if (st == "cho-duyet") OutlinedButton({ onHanhDong(p.optString("id"), "approve_and_build") }) { Text("Duyệt kịch bản") }
            if (st == "loi") OutlinedButton({ onHanhDong(p.optString("id"), "build") }) { Text("Dựng lại") }
            if (st !in DANG_DUNG) TextButton(onXoa) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
        }
    }
}
