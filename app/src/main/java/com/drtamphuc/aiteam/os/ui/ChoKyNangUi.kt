package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.brain.KyNang
import com.drtamphuc.aiteam.os.brain.KyNangKho
import com.drtamphuc.aiteam.os.brain.SoanKyNang
import com.drtamphuc.aiteam.os.congdong.ChoKyNang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TEN_NHOM = mapOf("tu-duy" to "Tư duy", "tinh-toan" to "Tính toán", "hoc-hoi" to "Học hỏi", "dieu-huong" to "Điều hướng", "cong-cu" to "Công cụ")

/** Màn "Tạo kỹ năng": soạn, thử, lưu vào máy và xuất .paos để chia sẻ lên Chợ kỹ năng. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaoKyNangPanel(onDaLuu: () -> Unit) {
    val context = LocalContext.current
    var ten by remember { mutableStateOf("") }
    var nhom by remember { mutableStateOf("tu-duy") }
    var moTa by remember { mutableStateOf("") }
    var huongDan by remember { mutableStateOf("") }
    var kichHoat by remember { mutableStateOf("") }
    var hoi by remember { mutableStateOf("") }
    var tra by remember { mutableStateOf("") }
    var tacGia by remember { mutableStateOf("") }
    var cauThu by remember { mutableStateOf("") }
    var ketQua by remember { mutableStateOf<String?>(null) }
    fun ban() = SoanKyNang.Ban(ten, nhom, moTa, huongDan, kichHoat, listOf(hoi to tra), tacGia)
    val xuat = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        ketQua = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(SoanKyNang.dongGoi(ban(), tacGia)) } ?: error("Không ghi được tệp")
            "Đã xuất gói .paos. Gửi lên Kho theo mục Chia sẻ trong hướng dẫn."
        }.getOrElse { "Không xuất được: ${it.loiViet()}" }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tạo kỹ năng", style = MaterialTheme.typography.titleSmall)
        Text("Dạy PAOS cách trả lời một kiểu việc. Kỹ năng nằm trên máy bạn; chỉ chia sẻ khi bạn xuất gói và gửi lên Kho.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(ten, { ten = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tên kỹ năng") })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KyNang.NHOM.sorted().forEach { n -> FilterChip(nhom == n, { nhom = n }, { Text(TEN_NHOM[n] ?: n) }) }
        }
        OutlinedTextField(moTa, { moTa = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Mô tả ngắn") })
        OutlinedTextField(huongDan, { huongDan = it }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("Hướng dẫn cho AI (tối đa ${KyNang.MAX_HUONG_DAN} ký tự)") })
        OutlinedTextField(kichHoat, { kichHoat = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Từ khóa kích hoạt, ngăn bằng dấu phẩy") })
        OutlinedTextField(hoi, { hoi = it }, Modifier.fillMaxWidth(), label = { Text("Ví dụ: câu người dùng hỏi") })
        OutlinedTextField(tra, { tra = it }, Modifier.fillMaxWidth(), minLines = 2, label = { Text("Ví dụ: câu trả lời mẫu") })
        OutlinedTextField(cauThu, { cauThu = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Thử: gõ một câu hỏi") })
        TextButton({
            val loi = SoanKyNang.kiem(ban())
            ketQua = loi ?: SoanKyNang.thu(ban(), cauThu).let { t ->
                if (t.hop) "Kỹ năng này sẽ được chọn. Hướng dẫn đưa cho AI:\n${t.chiDan}" else "Câu này chưa chứa từ khóa nào nên kỹ năng sẽ không được chọn."
            }
        }, enabled = cauThu.isNotBlank()) { Text("Thử") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                val loi = SoanKyNang.kiem(ban()) ?: KyNangKho.nap(context.applicationContext, SoanKyNang.json(ban()))
                ketQua = loi?.let { "Không lưu được: $it" } ?: "Đã lưu kỹ năng “${ten.trim()}”. Bật/tắt ở danh sách kỹ năng phía trên."
                if (loi == null) onDaLuu()
            }) { Text("Lưu vào máy") }
            OutlinedButton({
                val loi = SoanKyNang.kiemChiaSe(ban().copy(tacGia = tacGia))
                if (loi != null) ketQua = loi else xuat.launch(SoanKyNang.taoId(ten) + ".paos")
            }) { Text("Xuất .paos") }
        }
        OutlinedTextField(tacGia, { tacGia = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tên tác giả khi chia sẻ (giấy phép CC0)") })
        ketQua?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}
