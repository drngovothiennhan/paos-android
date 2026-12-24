package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.lesson.TheOn
import java.time.LocalDate

/** Ôn thẻ lật ngay trên trang: xem câu, lật đáp án, tự chấm Nhớ hoặc Quên. [the] = (mã buổi, thẻ). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BangTheOn(the: List<Pair<String, TheOn.The>>, tieuDe: String = "Thẻ ôn") {
    if (the.isEmpty()) return
    val context = LocalContext.current
    var hang by remember { mutableStateOf<List<Pair<String, TheOn.The>>?>(null) }
    var lat by remember { mutableStateOf(false) }
    var cham by remember { mutableStateOf(0) }
    val denHan = remember(the, cham) { the.filter { TheOn.denHan(context, it.first, it.second, LocalDate.now()) } }
    Panel {
        Text("$tieuDe · ${the.size} thẻ, ${denHan.size} đến hạn", style = MaterialTheme.typography.titleSmall)
        val dang = hang
        if (dang == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (denHan.isNotEmpty()) Button({ hang = denHan; lat = false }) { Text("Ôn ngay") }
                OutlinedButton({ hang = the; lat = false }) { Text("Ôn tất cả") }
            }
        } else if (dang.isEmpty()) {
            Text("Xong lượt ôn. Thẻ nhớ được sẽ hỏi lại sau, giãn dần.", style = MaterialTheme.typography.bodyMedium)
            TextButton({ hang = null }) { Text("Đóng") }
        } else {
            val (token, t) = dang.first()
            Surface({ lat = true }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(t.truoc, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Text(if (lat) t.sau else "Chạm để lật đáp án", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        style = if (lat) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall)
                }
            }
            fun tra(nho: Boolean) {
                TheOn.cham(context, token, t, nho, LocalDate.now())
                // Quên thì đưa thẻ xuống cuối để hỏi lại ngay trong lượt này.
                hang = if (nho) dang.drop(1) else dang.drop(1) + dang.first()
                lat = false; cham++
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (lat) {
                    OutlinedButton({ tra(false) }) { Text("Quên") }
                    Button({ tra(true) }) { Text("Nhớ") }
                }
                TextButton({ hang = null }) { Text("Dừng (còn ${dang.size})") }
            }
        }
    }
}
