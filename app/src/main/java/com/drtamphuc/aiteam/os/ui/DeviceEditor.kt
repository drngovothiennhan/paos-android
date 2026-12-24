package com.drtamphuc.aiteam.os.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File

@Composable
internal fun DeviceEditor(file: File, close: () -> Unit) = key(file.absolutePath) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var book by remember { mutableStateOf<LocalBook?>(null) }
    val changes = remember { mutableStateMapOf<String,String>() }
    var error by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var discard by remember { mutableStateOf(false) }
    var read by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var confirmAi by remember { mutableStateOf(false) }
    fun back() { if (!busy) { if (changes.isEmpty()) close() else discard = true } }
    BackHandler { back() }
    LaunchedEffect(file) {
        try { book = withContext(Dispatchers.IO) { LocalOffice.open(file) } }
        catch (_: Exception) { error = "Không đọc được tài liệu. Kiểm tra định dạng, dung lượng hoặc mật khẩu." }
        finally { busy = false }
    }
    fun save(copy: Boolean) {
        val source = book ?: return
        val snapshot = changes.toMap()
        busy = true
        error = ""
        scope.launch {
            try {
                val (target,result) = withContext(Dispatchers.IO) {
                    val dest = if (copy) LocalOffice.copy(file,localDocs(context)) else file
                    try {
                        dest to if (snapshot.isEmpty()) source else LocalOffice.save(dest, if (copy) LocalOffice.open(dest).stamp else source.stamp,snapshot)
                    } catch (e:Exception) { if (copy) dest.delete(); throw e }
                }
                if (copy) message = "Đã tạo ${target.name} · bản gốc vẫn mở"
                else { book = result; changes.clear(); message = "Đã lưu trên máy và đọc lại" }
            } catch (e:Exception) { error = "Chưa lưu được. " + e.message.orEmpty().take(110) }
            finally { busy = false }
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Còn thay đổi chưa lưu") },
        confirmButton = { TextButton({ discard = false }) { Text("Tiếp tục sửa") } },
        dismissButton = { TextButton(close) { Text("Bỏ thay đổi") } })
    if (confirmAi) AlertDialog(onDismissRequest = { confirmAi = false }, title = { Text("Giao tệp cho trợ lý?") },
        text = { Text("Chế độ AI máy chủ sẽ tải bản đã lưu lên khi đính kèm. AI trên máy chỉ đọc tại thiết bị. Yêu cầu sẽ ở dạng nháp.") },
        confirmButton = { TextButton({
            confirmAi = false
            Handoff.office = file
            close()
            OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT)
        }) { Text("Đính kèm cho AI") } }, dismissButton = { TextButton({confirmAi=false}) { Text("Hủy") } })
    val lines = remember(book,query) { book?.lines.orEmpty().filter { query.isBlank() || it.text.contains(query,true) || it.label.contains(query,true) } }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal=12.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            TextButton({back()},enabled=!busy) { ChuHinh("‹ Đóng") }
            Text(file.name,Modifier.weight(1f),maxLines=2,style=MaterialTheme.typography.titleSmall)
            Button({save(false)},enabled=!busy && changes.isNotEmpty()) { Text("Lưu") }
        }
        Text(if (changes.isEmpty()) "Trên máy · ${book?.lines?.size ?: 0} mục" else "${changes.size} thay đổi chưa lưu", style=MaterialTheme.typography.labelMedium)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        if (message.isNotBlank()) Text(message,style=MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton({read=!read}) { Text(if(read) "Chỉnh sửa" else "Đọc") }
            TextButton({find=!find; query=""}) { Text("Tìm") }
            TextButton({
                val content = lines.joinToString("\n") { changes[it.key] ?: it.text }
                if (content.length <= 80000) {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText(file.name,content))
                    message = "Đã chép nội dung đang hiển thị"
                } else message = "Hãy tìm phần ngắn hơn để sao chép"
            }, enabled = lines.isNotEmpty()) { Text("Sao chép") }
            TextButton({save(true)},enabled=book!=null&&!busy) { Text("Lưu bản sao") }
            TextButton({confirmAi=true},enabled=book!=null&&!busy&&changes.isEmpty()) { Text("Giao AI") }
        }
        if (find) OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Tìm trong tài liệu")},singleLine=true)
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=10.dp)) {
            if (lines.isEmpty() && book != null) item { Text(if(find) "Không tìm thấy" else "Không có văn bản có thể chỉnh sửa.") }
            items(lines,key={it.key}) { line ->
                val value = changes[line.key] ?: line.text
                if (read || line.locked) {
                    if (line.label.isNotBlank()) Text(line.label,style=MaterialTheme.typography.labelMedium)
                    SelectionContainer { Text(value) }
                } else OutlinedTextField(value,{
                    if (it==line.text) changes.remove(line.key) else changes[line.key]=it
                    message=""
                },Modifier.fillMaxWidth(),enabled=!busy,
                    label=if(line.label.isNotBlank()) ({Text(line.label)}) else null,
                    placeholder={ Text("Nhập nội dung") })
            }
        }
    }
}
