package com.drtamphuc.aiteam.os.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.brain.DeXuatKyNang

/** PAOS thấy bạn hay hỏi một kiểu và đề nghị gói lại thành kỹ năng. Chỉ lưu khi bạn bấm đồng ý. */
@Composable
fun DeXuatKyNangCard(d: DeXuatKyNang.DeXuat, onXong: () -> Unit) {
    val context = LocalContext.current
    var ten by remember(d.id) { mutableStateOf(d.ten) }
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Bạn đã hỏi kiểu này ${d.soLan} lần. Lưu thành kỹ năng cho PAOS nhớ?", style = MaterialTheme.typography.titleSmall)
            Text("Từ khoá: ${d.kichHoat.joinToString(", ")}. Kỹ năng chỉ nhớ cách trả lời, nằm trên máy này, tắt hoặc xoá được ở Cài đặt → Kỹ năng.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(ten, { ten = it }, label = { Text("Tên kỹ năng") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    val loi = DeXuatKyNang.luuKyNang(context, d, ten)
                    Toast.makeText(context, loi?.let { "Không lưu được: $it" } ?: "Đã lưu kỹ năng.", Toast.LENGTH_SHORT).show()
                    if (loi == null) onXong()
                }, enabled = ten.isNotBlank()) { Text("Lưu kỹ năng") }
                TextButton({ onXong() }) { Text("Để sau") }
                TextButton({ DeXuatKyNang.tuChoi(context, d.id); onXong() }) { Text("Đừng gợi ý việc này") }
            }
            TextButton({ DeXuatKyNang.datBat(context, false); onXong() }) { Text("Tắt mọi gợi ý kỹ năng", style = MaterialTheme.typography.bodySmall) }
        }
    }
}
