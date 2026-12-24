package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.brain.TuHoc

/** Hỏi câu đúng cho một câu PAOS làm sai. */
@Composable
fun DayLaiDialog(cauSai: String, onLuu: (String) -> Unit, onDong: () -> Unit) {
    var dung by remember(cauSai) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDong,
        title = { Text("Dạy lại PAOS") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Khi tôi nói: \"$cauSai\"", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(dung, { dung = it }, label = { Text("thì ý tôi là…") }, placeholder = { Text("ví dụ: mở ghi chú") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton({ onLuu(dung) }, enabled = dung.isNotBlank()) { Text("Nhớ và làm luôn") } },
        dismissButton = { TextButton(onDong) { Text("Thôi") } },
    )
}

/** Xem, xoá, bật tắt các câu đã học (chỉ lưu trên máy này). */
@Composable
fun DaHocDialog(onDong: () -> Unit) {
    val context = LocalContext.current
    var so by remember { mutableStateOf(TuHoc.tai(context)) }
    var bat by remember { mutableStateOf(TuHoc.bat(context)) }
    AlertDialog(
        onDismissRequest = onDong,
        title = { Text("PAOS đã học từ bạn") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dùng những điều đã học")
                    Switch(bat, { bat = it; TuHoc.datBat(context, it) })
                }
                if (so.isEmpty()) Text("Chưa có câu nào. Khi PAOS làm sai, bấm Dạy lại dưới câu trả lời, hoặc nói lại ý đúng bắt đầu bằng chữ ý tôi là.", style = MaterialTheme.typography.bodyMedium)
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(so.asReversed(), key = { it.sai }) { c ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("\"${c.sai}\"", style = MaterialTheme.typography.bodyMedium)
                                Text("→ ${c.dung}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            TextButton({ so = TuHoc.xoa(so, c.sai); TuHoc.luu(context, so) }) { Text("Xoá") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDong) { Text("Đóng") } },
    )
}
