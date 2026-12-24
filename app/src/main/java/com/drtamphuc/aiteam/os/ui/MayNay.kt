package com.drtamphuc.aiteam.os.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Các ứng dụng của bản thường: chạy ngay trên máy bằng tài khoản PAOS và khoá AI của người dùng, không cần máy chủ
 * (sếp dặn 24/12: có tài khoản, có khoá thì các ứng dụng phải dùng được).
 */

/** Việc PAOS trên máy: việc trợ lý đang làm và các cuộc đã xong, chạm để mở lại đúng cuộc. */
@Composable
internal fun ViecTrenMay(go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    // Nạp phiên trước khi mở lại một cuộc: để Trợ lý nạp sau thì nó xoá mất cuộc vừa mở (OPPO 24/12).
    remember { HoiThoai.nap(ctx); 0 }
    var tim by rememberSaveable { mutableStateOf("") }
    val dang = HoiThoai.cloudTurns.filter { !it.finished }
    val cho = HoiThoai.hang
    val ds = remember(HoiThoai.phienHienThi, dang.size, HoiThoai.localBusy) { LichSuTroLy.tai(ctx) }
    val xong = ds.distinctBy { it.maGoc }.filter { c -> khopTim(tim, c.tieuDe, c.luot.lastOrNull()?.hoi.orEmpty()) }
    fun dong(c: LichSuTroLy.Cuoc) = ThreadRow("may-" + c.maGoc, c.tieuDe, "done", c.luc, c.luot.size)
    BlockPage(
        "Việc PAOS",
        actions = { Button({ go(Screen.ASSISTANT) }) { Text("+ Giao") } },
        header = {
            if (ds.size >= 6) OutlinedTextField(tim, { tim = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Tìm việc theo nội dung…") })
            if (xong.any { DaXemViec.chua(ctx, dong(it)) }) TextButton({ DaXemViec.xemHet(ctx, xong.map(::dong)) }) { Text("Đánh dấu đã xem hết") }
        },
    ) {
        item("h-dang") { BlockHeader("Đang làm · ${dang.size + cho.size}") }
        if (dang.isEmpty() && cho.isEmpty()) item("k-dang") {
            Text("Không có việc nào đang chạy.", Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        dang.forEach { t -> item("d-" + t.id) { BlockRow(t.command, t.phase.ifBlank { "Đang làm" }, R.drawable.lu_bot, onClick = { go(Screen.ASSISTANT) }) } }
        cho.forEachIndexed { i, t -> item("c-$i") { BlockRow(t.cau, "Đang chờ tới lượt", R.drawable.lu_bot, onClick = { go(Screen.ASSISTANT) }) } }
        item("h-xong") { BlockHeader("Đã xong · ${xong.size}") }
        if (xong.isEmpty()) item("k-xong") {
            Text(if (tim.isBlank()) "Giao việc cho Trợ lý, kết quả sẽ nằm ở đây để mở lại." else "Không thấy việc nào khớp.",
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        xong.forEach { c ->
            item("x-" + c.maGoc) {
                val r = dong(c)
                BlockRow(c.tieuDe, listOf(ago(c.luc), if (c.luot.size > 1) "${c.luot.size} lượt" else "").filter { it.isNotBlank() }.joinToString(" · "), R.drawable.lu_bot,
                    moi = DaXemViec.chua(ctx, r), onClick = {
                        if (HoiThoai.localBusy || HoiThoai.sending) Toast.makeText(ctx, "PAOS đang trả lời, xong rồi mở việc này nhé.", Toast.LENGTH_SHORT).show()
                        else { DaXemViec.xem(ctx, r); HoiThoai.mo(c, ds); HoiThoai.lanCuoi = System.currentTimeMillis(); go(Screen.ASSISTANT) }
                    })
            }
        }
    }
}

/** Nhóm tệp theo đuôi, để lọc nhanh. */
internal fun nhomTepMay(ten: String): String = when (duoi(ten)) {
    "docx", "doc", "odt", "rtf" -> "Word"
    "xlsx", "xls", "csv", "ods" -> "Excel"
    "pptx", "ppt", "odp" -> "PowerPoint"
    "pdf" -> "PDF"
    "jpg", "jpeg", "png", "webp", "gif" -> "Ảnh"
    "mp3", "m4a", "wav", "ogg", "opus" -> "Âm thanh"
    else -> "Khác"
}

/** Hình theo loại tệp, nhìn là biết. */
private fun hinhTep(ten: String) = when (nhomTepMay(ten)) {
    "Excel" -> R.drawable.lu_file_spreadsheet; "PowerPoint" -> R.drawable.lu_presentation; "Ảnh" -> R.drawable.lu_image; "Âm thanh" -> R.drawable.lu_mic
    else -> R.drawable.lu_file_text
}

/** Tên mới giữ nguyên đuôi, bỏ ký tự hệ thống không nhận, không đè tệp đang có. null là tên không dùng được. */
internal fun tenMoi(thu: File, cu: String, moi: String): File? {
    val d = duoi(cu)
    val sach = moi.trim().removeSuffix(".$d").replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().trimStart('.').take(80)
    if (sach.isBlank()) return null
    return File(thu, if (d.isBlank()) sach else "$sach.$d").takeIf { it.name == cu || !it.exists() }
}

private const val DA_BO = ".paos-xoa-"

/** Bỏ tệp vào thùng rác của PAOS (đổi tên, chưa xoá thật) để hoàn tác được. */
internal fun boTep(f: File): File? = File(f.parentFile, DA_BO + System.currentTimeMillis() + "-" + f.name).takeIf { f.renameTo(it) }
internal fun tenGocDaBo(ten: String) = ten.removePrefix(DA_BO).substringAfter('-')
internal fun traTep(f: File): File? {
    val ten = tenGocDaBo(f.name); val d = duoi(ten); val than = if (d.isBlank()) ten else ten.removeSuffix(".$d")
    val dich = generateSequence(1) { it + 1 }.map { File(f.parentFile, if (it == 1) ten else "$than ($it)" + (if (d.isBlank()) "" else ".$d")) }.first { !it.exists() }
    return dich.takeIf { f.renameTo(it) }
}

/** Thư mục trên máy: mọi tệp PAOS giữ, lọc theo loại, mở, sửa, đổi tên, chia sẻ, bỏ và lấy lại. */
@Composable
internal fun ThuMucMay(go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val thu = remember { localDocs(ctx) }
    var lan by remember { mutableIntStateOf(0) }
    var loai by rememberSaveable { mutableStateOf("tat-ca") }
    var tim by rememberSaveable { mutableStateOf("") }
    var xem by remember { mutableStateOf<File?>(null) }
    var doi by remember { mutableStateOf<File?>(null) }
    var vuaBo by remember { mutableStateOf<File?>(null) }
    val het = remember(lan) { thu.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty() }
    val tep = het.filter { !it.name.startsWith(".") }
    val rac = het.filter { it.name.startsWith(DA_BO) }
    val nhap = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { TepDaChon.nhap(ctx, uri) } }
                .onSuccess { lan++; xem = it.file }
                .onFailure { Toast.makeText(ctx, "Chưa mở được tệp này. Bạn chọn lại nhé.", Toast.LENGTH_LONG).show() }
        }
    }
    xem?.let { f -> XemTepCoSan(f.name, f) { xem = null; lan++ } }
    doi?.let { f ->
        var ten by remember(f) { mutableStateOf(f.name.removeSuffix("." + duoi(f.name))) }
        val dich = tenMoi(thu, f.name, ten)
        AlertDialog({ doi = null }, title = { Text("Đổi tên") },
            text = { OutlinedTextField(ten, { ten = it }, singleLine = true, isError = dich == null, supportingText = if (dich == null) ({ Text("Tên trống hoặc đã có tệp trùng tên.") }) else null) },
            confirmButton = { TextButton({ if (dich != null) { f.renameTo(dich); lan++ }; doi = null }, enabled = dich != null) { Text("Đổi") } },
            dismissButton = { TextButton({ doi = null }) { Text("Thôi") } })
    }
    val nhom = tep.groupBy { nhomTepMay(it.name) }
    val hien = when (loai) { "tat-ca" -> tep; "da-bo" -> rac; else -> nhom[loai].orEmpty() }.filter { khopTim(tim, it.name) }
    BlockPage(
        "Thư mục",
        actions = { Button({ runCatching { nhap.launch(arrayOf("*/*")) } }) { Text("+ Mở") } },
        header = {
            if (tep.size >= 6) OutlinedTextField(tim, { tim = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Tìm tệp theo tên…") })
            if (tep.isNotEmpty() || rac.isNotEmpty()) ChipRow(
                listOf("tat-ca" to "Tất cả · ${tep.size}") + nhom.map { (k, v) -> k to "$k · ${v.size}" }.sortedBy { it.first } + (if (rac.isNotEmpty()) listOf("da-bo" to "Đã bỏ · ${rac.size}") else emptyList()),
                loai) { loai = it }
            vuaBo?.let { f ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Đã bỏ “${tenGocDaBo(f.name)}”", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton({ traTep(f); vuaBo = null; lan++ }) { Text("Hoàn tác") }
                }
            }
        },
    ) {
        if (hien.isEmpty()) item("trong") {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (tim.isNotBlank()) "Không thấy tệp nào khớp." else if (loai == "da-bo") "Thùng rác trống." else "Chưa có tệp nào. Nhờ Trợ lý soạn Word, Excel, PowerPoint, hoặc mở tệp có sẵn trong máy, trong Google Drive.",
                    style = MaterialTheme.typography.bodyMedium)
                if (tim.isBlank() && loai != "da-bo") OutlinedButton({ go(Screen.OFFICE) }) { Text("Tạo tài liệu mới") }
            }
        }
        hien.forEach { f ->
            item(f.name) {
                val bo = f.name.startsWith(DA_BO)
                BlockRow(tenTepDoc(if (bo) tenGocDaBo(f.name) else f.name), "%.0f KB · %s".format(maxOf(1.0, f.length() / 1024.0), ago(f.lastModified())), hinhTep(f.name), onClick = { if (!bo) xem = f }) {
                    if (bo) TextButton({ traTep(f); if (vuaBo == f) vuaBo = null; lan++ }) { Text("Lấy lại") }
                    else MenuThem(f.name, listOf(
                        Triple("Chia sẻ", false, { runCatching { chiaSeTep(ctx, f) }; Unit }),
                        Triple("Mở bằng app khác", false, { runCatching { moTepNgoai(ctx, f) }; Unit }),
                        Triple("Đổi tên", false, { doi = f }),
                        Triple("Bỏ vào thùng rác", true, { vuaBo = boTep(f); lan++ }),
                    ))
                }
            }
        }
    }
}

private val MAU_ND30 = listOf(
    "Công văn" to "Gửi cơ quan khác để đề nghị, trả lời, phối hợp",
    "Tờ trình" to "Xin cấp trên duyệt một việc",
    "Báo cáo" to "Tổng kết việc đã làm",
    "Kế hoạch" to "Nêu mục tiêu, việc làm, người làm, thời hạn",
    "Thông báo" to "Báo cho nhiều người cùng biết",
    "Quyết định" to "Ban hành, bổ nhiệm, thành lập",
    "Biên bản cuộc họp" to "Ghi lại người dự, nội dung, kết luận",
    "Đơn xin nghỉ phép" to "Đơn cá nhân, một trang",
)

/** Mẫu văn bản trên máy: chọn loại là Trợ lý soạn bằng khoá của người dùng. */
@Composable
internal fun MauTrenMay(dong: () -> Unit) = AlertDialog(dong, title = { Text("Mẫu văn bản") }, text = {
    androidx.compose.foundation.lazy.LazyColumn {
        MAU_ND30.forEach { (ten, moTa) ->
            item(ten) {
                BlockRow(ten, moTa, R.drawable.lu_file_text, onClick = {
                    Handoff.text = "Tạo file Word: soạn ${ten.replaceFirstChar { it.lowercase() }} theo thể thức Nghị định 30, chỗ thiếu thì để trống cho tôi điền"
                    dong(); OsNav.go?.invoke(Screen.ASSISTANT)
                })
            }
        }
    }
}, confirmButton = { TextButton(dong) { Text("Đóng") } })

/** Mục nào cần máy chủ thì tới đây: dùng Google là đủ cho phần lớn việc; muốn chạy 24/7 thì tự đăng ký máy ảo của mình. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MayChuRiengScreen(go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    fun mo(url: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    @Composable fun nut(vararg ds: Pair<String, () -> Unit>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ds.forEachIndexed { i, (t, l) -> if (i == 0) Button(l) { Text(t) } else OutlinedButton(l) { Text(t) } } }
    Page("Máy chủ riêng") {
        item {
            Panel {
                Text("Cách 1. Dùng Google, không cần máy chủ", style = MaterialTheme.typography.titleMedium)
                Text("Hợp với hầu hết mọi người. Tài khoản PAOS cùng khoá Gemini của bạn là đủ để hỏi đáp, soạn Word, Excel, PowerPoint, ghi chú, nhắc việc và chép lời buổi học.", style = MaterialTheme.typography.bodyMedium)
                nut("Nối khoá Gemini" to { go(Screen.GUIDE_API) }, "Tài khoản PAOS" to { go(Screen.ACCOUNT) })
            }
        }
        item {
            Panel {
                Text("Cách 2. Máy ảo của riêng bạn", style = MaterialTheme.typography.titleMedium)
                Text("Dành cho việc phải chạy cả khi điện thoại tắt. Máy ảo do bạn đăng ký, đứng tên và tự trả phí nếu vượt mức miễn phí.", style = MaterialTheme.typography.bodyMedium)
                Text("1. Tạo tài khoản ở nhà cung cấp. Nơi nào cũng cần email và thường cần thẻ để xác minh; đọc kỹ mức miễn phí hiện hành trên trang của họ.", style = MaterialTheme.typography.bodyMedium)
                nut("Oracle Cloud" to { mo("https://www.oracle.com/cloud/free/") }, "Google Cloud" to { mo("https://cloud.google.com/free") })
                Text("2. Tạo một máy ảo Ubuntu, vùng gần Việt Nam như Singapore. Tải khoá đăng nhập về và giữ riêng, không gửi cho ai.", style = MaterialTheme.typography.bodyMedium)
                Text("3. Đặt cảnh báo chi phí ngay trong trang quản lý để không bị trừ tiền bất ngờ.", style = MaterialTheme.typography.bodyMedium)
                Text("4. Cài công cụ bạn cần, ví dụ n8n để tự chạy việc theo giờ.", style = MaterialTheme.typography.bodyMedium)
                nut("Hướng dẫn cài n8n" to { mo("https://docs.n8n.io/hosting/") })
                Text("PAOS hiện chưa ghép thẳng với máy ảo của bạn. Các công cụ trên chạy độc lập, mở bằng trình duyệt.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Panel {
                Text("Chỉ cần xem máy tính ở nhà?", style = MaterialTheme.typography.titleMedium)
                Text("Dùng Chrome Remote Desktop, miễn phí, đăng nhập bằng Google trên cả máy tính và điện thoại.", style = MaterialTheme.typography.bodyMedium)
                nut("Mở Chrome Remote Desktop" to { mo("https://remotedesktop.google.com/") })
            }
        }
    }
}

/** Câu hỏi từ bóng nổi, ô hỏi nhanh ngoài app: đưa vào đúng Trợ lý của PAOS. */
object HoiTuNgoai {
    @JvmStatic fun hoi(c: android.content.Context, cau: String) {
        Handoff.text = cau
        c.startActivity(Intent(c, com.drtamphuc.aiteam.os.OsActivity::class.java).setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse("aiteam://os/assistant")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
