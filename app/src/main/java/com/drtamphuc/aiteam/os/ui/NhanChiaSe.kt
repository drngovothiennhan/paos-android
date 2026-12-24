package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import com.drtamphuc.aiteam.os.ai.NhoAi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.drtamphuc.aiteam.os.ngay.ThuChiaSe
import com.drtamphuc.aiteam.os.ngay.HopLich
import com.drtamphuc.aiteam.os.ngay.Nhac
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.util.Docx
import com.drtamphuc.aiteam.os.util.Xlsx
import kotlinx.coroutines.launch

/** Chữ nhận từ app khác (câu trả lời của ChatGPT, Claude, Gemini…): biến thành Word, Excel hoặc ghi chú. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NhanChiaSeScreen(repository: Repository?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chu = Handoff.nhan.orEmpty()
    var bao by remember(chu) { mutableStateOf<String?>(null) }
    val ten = remember(chu) {
        chu.lineSequence().map { it.trim().trimStart('#', '*', '-', '|', ' ').replace("**", "") }
            .firstOrNull { it.isNotBlank() }?.take(60) ?: "PAOS"
    }
    val linkHop = remember(chu) { HopLich.linkHop(chu) }
    androidx.compose.runtime.LaunchedEffect(chu) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        com.drtamphuc.aiteam.os.ngay.KhongGian.themChu(context, chu)?.let { com.drtamphuc.aiteam.os.ngay.HieuAnh.docHet(context.applicationContext, it); com.drtamphuc.aiteam.os.ngay.HieuAnh.tuDong(context.applicationContext, it) } } }
    var dangVaoHop by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DauTrang("Nội dung vừa nhận")
        if (chu.isBlank()) {
            Text("Chưa có nội dung. Ở app AI, chép câu trả lời hoặc chia sẻ sang PAOS.")
            OutlinedButton({ Handoff.nhan = com.drtamphuc.aiteam.os.ai.NhoAi.dangChep(context) }) { Text("Dán từ bộ nhớ tạm") }
            return@Column
        }
        if (linkHop != null && HopLich.hoTroBot(linkHop) && !com.drtamphuc.aiteam.os.Edition.chuan(context)) {
            NutGhiHop(ten = HopLich.tenNenTang(linkHop), link = linkHop, ketThuc = null,
                dangVao = dangVaoHop, sanSang = !dangVaoHop,
                vao = {
                    if (dangVaoHop) return@NutGhiHop
                    dangVaoHop = true; bao = "Đang đưa PAOS vào phòng họp…"
                    scope.launch {
                        runCatching {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                com.drtamphuc.aiteam.os.data.Api(context).post("/api/hop-online/tham-gia", org.json.JSONObject().put("url", linkHop))
                            }
                        }.onSuccess { kq ->
                            val item = kq.optJSONObject("item")
                            bao = "🎥 PAOS đang vào phòng họp ${item?.optString("tenNenTang").orEmpty()}. Xong cuộc họp em sẽ tự xuất tóm tắt, Highlight và biên bản Word vào khung Trợ lý."
                        }.onFailure { bao = "Chưa vào được phòng họp: ${it.loiViet("lỗi kết nối")}" }
                        dangVaoHop = false
                    }
                },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ runCatching { Docx.chiaSe(context, ten, chu) }.onFailure { bao = "Chưa tạo được Word: ${it.loiViet()}" } }) { Text("Tạo Word") }
            Button({ runCatching { Xlsx.chiaSe(context, ten, chu) }.onFailure { bao = "Chưa tạo được Excel: ${it.loiViet()}" } }) { Text("Tạo Excel") }
            OutlinedButton({
                val r = repository ?: return@OutlinedButton
                scope.launch { r.saveNote(null, chu); SyncWorker.soon(context); bao = "Đã lưu vào Ghi chú." }
            }) { Text("Lưu vào Ghi chú") }
            // Máy đã ghép máy chủ riêng: vẫn giữ đường cũ là đưa chữ sang PAOS trên máy tính.
            if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) OutlinedButton({ guiMayTinh(context, chu) }) { Text("Giao cho PAOS máy tính") }
        }
        if (repository != null) androidx.compose.runtime.key(chu) { ViecTuThu(chu, repository) }
        bao?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        Panel { MarkdownText(chu.take(8000), Modifier.fillMaxWidth()) }
        if (chu.length > 8000) Text("Màn hình chỉ xem trước phần đầu; tệp tạo ra có đủ nội dung.", style = MaterialTheme.typography.bodySmall)
    }
}

/** Lịch và nội dung chia sẻ đều phải có xác nhận riêng cho từng lần ghi. */
@Composable
internal fun NutGhiHop(ten: String, link: String, ketThuc: Long?, dangVao: Boolean, sanSang: Boolean, vao: () -> Unit) {
    var hoi by remember(link, ten, ketThuc) { mutableStateOf(false) }
    TextButton({ hoi = true }, enabled = sanSang) {
        Text(when {
            dangVao -> "Đang vào…"
            ketThuc == null -> "🎥 Cho PAOS vào họp & ghi chú"
            else -> "Cho PAOS vào ghi chú"
        })
    }
    if (hoi && sanSang) {
        val han = if (ketThuc == null) "Tối đa 4 giờ." else
            "PAOS dự kiến rời phòng sau giờ kết thúc trong lịch 15 phút, tối đa 5 giờ từ lúc vào."
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { hoi = false },
            title = { Text("Cho phép ghi cuộc họp?") },
            text = { Text(ten.take(100) + "\n\nMáy ảo PAOS sẽ vào phòng ngay, ghi âm và chụp slide để lập biên bản. " +
                han + " Chỉ tiếp tục khi đã có sự đồng ý của người tham gia.") },
            confirmButton = { Button({ if (hoi) { hoi = false; vao() } }) { Text("Đã có đồng ý, bắt đầu ghi") } },
            dismissButton = { TextButton({ hoi = false }) { Text("Hủy") } },
        )
    }
}

@Composable
internal fun ViecTuThu(chu: String, repository: Repository, daThem: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mo by remember { mutableStateOf(false) }
    var dangLuu by remember { mutableStateOf(false) }
    var xong by remember { mutableStateOf(false) }
    var bao by remember { mutableStateOf("") }
    if (!mo) {
        OutlinedButton({ mo = true }) { Text(if (daThem == null) "Tìm việc trong thư trên máy" else "Xem và xác nhận hạn") }
        return
    }
    val nhap by androidx.compose.runtime.produceState<Pair<Boolean, ThuChiaSe.Nhap?>>(false to null, chu) {
        value = true to kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { ThuChiaSe.doc(chu) }
    }
    val goiY = nhap.second
    when {
        !nhap.first -> Text("Đang tìm việc trên máy…")
        goiY == null -> Text("Chưa thấy yêu cầu rõ ràng trong phần thư vừa chia sẻ.")
        xong -> Text("Đã thêm vào Việc.")
        else -> Panel {
            var ten by remember { mutableStateOf(goiY.cau) }
            var han by remember { mutableStateOf(goiY.han) }
            val due = ThuChiaSe.hanViec(han)
            Text("Kiểm tra trước khi thêm", style = MaterialTheme.typography.titleSmall)
            Text("“${goiY.cau}”")
            if (daThem != null) Text("Thông báo có thể bị cắt. Đối chiếu với thư gốc trước khi lưu.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(ten, { ten = it.take(180) }, Modifier.fillMaxWidth(), enabled = !dangLuu, label = { Text("Tên việc") })
            if (goiY.canXem) Text("Cần xác nhận lại hạn từ thư gốc. PAOS chưa chọn ngày.")
            OutlinedTextField(han, { han = it }, Modifier.fillMaxWidth(), enabled = !dangLuu, singleLine = true,
                label = { Text("Hạn · dd/MM/yyyy hoặc dd/MM/yyyy HH:mm") }, isError = han.isNotBlank() && due == null)
            Text(
                if (han.isBlank()) "Việc chưa có hạn chỉ lưu trên máy. Bạn có thể đặt hạn sau trong Việc cần làm."
                else "Tên việc và hạn đã duyệt có thể đồng bộ. PAOS không gửi thư.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = luu@{
                if (dangLuu || xong) return@luu
                dangLuu = true
                bao = ""
                val tieu = ten.trim()
                val ngay = due.orEmpty()
                scope.launch {
                    try {
                        if (!repository.addTaskFromMail(tieu, ngay)) {
                            bao = "Việc có cùng tên và hạn đã tồn tại."
                        } else {
                            xong = true
                            Nhac.henViec(context, tieu, ngay)
                            daThem?.invoke()
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        bao = "Chưa lưu được việc. Hãy kiểm tra danh sách trước khi thử lại."
                    } finally { dangLuu = false }
                }
            }, enabled = !dangLuu && ten.isNotBlank() && (han.isBlank() || due != null)) {
                Text(if (han.isBlank()) "Thêm việc không có hạn" else "Xác nhận thêm việc")
            }
            if (bao.isNotEmpty()) Text(bao)
            TextButton({ mo = false; bao = "" }, enabled = !dangLuu) { Text("Đóng") }
        }
    }
}

/**
 * Trợ lý: đang gõ câu hỏi thì hiện "Nhờ ChatGPT / Claude / Gemini" (app đã cài). Gửi xong hiện nút dán câu trả lời,
 * vì nhiều app AI chỉ cho chép chứ không cho chia sẻ chữ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NhoAiHang(cau: String, onDaGui: () -> Unit) {
    val context = LocalContext.current
    val apps = remember { NhoAi.daCai(context) }
    var cho by rememberSaveable { mutableStateOf<String?>(null) }
    var cauCho by rememberSaveable { mutableStateOf("") }
    var bao by remember { mutableStateOf<String?>(null) }
    if (cau.isNotBlank() && apps.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        apps.forEach { app ->
            AssistChip({
                if (NhoAi.gui(context, app, cau)) { cho = app.ten; cauCho = cau; bao = null; onDaGui() }
                else bao = "Chưa mở được ${app.ten}."
            }, label = { Text("Nhờ ${app.ten}") })
        }
    }
    cho?.let { ten ->
        Text("$ten trả lời xong thì chép câu trả lời, quay lại đây và chạm Dán.", style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                val chu = NhoAi.dangChep(context)
                if (chu.isBlank() || chu == cauCho) bao = "Chưa thấy câu trả lời. Hãy chép câu trả lời ở $ten trước."
                else { Handoff.nhan = chu; cho = null; bao = null; OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.NHAN) }
            }) { Text("Dán câu trả lời") }
            TextButton({ cho = null; bao = null }) { Text("Đóng") }
        }
    }
    bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
}

// Intent chỉ chở được khoảng vài trăm KB; cùng mức với chữ nhận qua Chia sẻ.
private const val TOI_DA_GIAO = 100_000

private fun guiMayTinh(c: android.content.Context, chu: String) {
    if (chu.length > TOI_DA_GIAO) android.widget.Toast.makeText(c, "Nội dung quá dài, chỉ gửi ${TOI_DA_GIAO / 1000} nghìn ký tự đầu.", android.widget.Toast.LENGTH_LONG).show()
    c.startActivity(yDinhGiaoMayTinh(c, chu))
}

internal fun yDinhGiaoMayTinh(c: android.content.Context, chu: String): android.content.Intent {
    val url = android.net.Uri.parse(com.drtamphuc.aiteam.WidgetApiClient.getOrigin(c) + "/").buildUpon().appendQueryParameter("chiaSe", "1").build()
    return android.content.Intent(c, com.drtamphuc.aiteam.MainWebActivity::class.java).setAction(android.content.Intent.ACTION_VIEW).setData(url)
        .putExtra("chiaSeChu", chu.take(TOI_DA_GIAO))
}
