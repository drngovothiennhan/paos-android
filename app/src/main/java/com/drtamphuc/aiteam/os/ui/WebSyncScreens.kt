package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

// ───────────────────────── Kho Y khoa & Mẫu NĐ30 ─────────────────────────

private data class RecallHit(val title: String, val snippet: String, val source: String)
private data class VaultFile(val name: String, val path: String, val category: String, val size: Long)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicalVaultScreen(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val api = remember { Api(context.applicationContext) }
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = tìm ngữ nghĩa, 2 = danh sách tài liệu
    var query by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var hits by remember { mutableStateOf(emptyList<RecallHit>()) }
    var files by remember { mutableStateOf(emptyList<VaultFile>()) }
    var indexInfo by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(tick) {
        runCatching {
            withContext(Dispatchers.IO) {
                val j = api.getObject("/api/kho-y-khoa/list")
                val its = j.optJSONArray("items") ?: JSONArray()
                val idx = j.optJSONObject("docIndex")
                val fList = (0 until its.length()).map { its.getJSONObject(it) }.map {
                    VaultFile(it.optString("name"), it.optString("path"), it.optString("category", "chung"), it.optLong("size"))
                }
                val info = if (idx != null && idx.optInt("files") > 0) "PAOS đã đọc ${idx.optInt("files")} tài liệu" else "${fList.size} tài liệu"
                fList to info
            }
        }.boQuaHuy().onSuccess { (f, info) -> files = f; indexInfo = info; error = null }
            .onFailure { error = it.loiViet("Không tải được Kho Y khoa") }
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) { hits = emptyList(); searching = false; return@LaunchedEffect }
        searching = true
        delay(220)
        runCatching {
            withContext(Dispatchers.IO) {
                val j = api.getObject("/api/memory/recall?limit=10&scope=medical&q=" + URLEncoder.encode(q, "UTF-8"))
                val arr = j.optJSONArray("items") ?: JSONArray()
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
                    // Bỏ tiền tố "[Tài liệu kho-y-khoa/nap/…md.docx]" và nhãn "tai-lieu": người dùng chỉ cần tên tài liệu dễ đọc.
                    val goc = it.optString("text").ifBlank { it.optString("snippet") }
                    val tep = Regex("^\\[Tài liệu ([^\\]]+)\\]\\s*").find(goc)
                    val tenTep = tep?.groupValues?.get(1)?.substringAfterLast('/')?.replace(Regex("(\\.(md|docx|pdf|txt|pptx))+$", RegexOption.IGNORE_CASE), "")
                        ?.replace(Regex("^y\\d-hk\\d-"), "")?.replace('-', ' ')?.replaceFirstChar { c -> c.uppercase() }
                    RecallHit(
                        title = it.optString("title").ifBlank { tenTep ?: "Kho Y khoa" },
                        snippet = if (tep != null) goc.substring(tep.range.last + 1) else goc,
                        source = "",
                    )
                }
            }
        }.onSuccess { hits = it }.onFailure { hits = emptyList() }
        searching = false
    }

    // Kho Y khoa: chip và ô tìm đứng yên, kết quả cuộn dọc trong khối.
    BlockPage(
        "Kho Y khoa",
        header = {
            if (indexInfo.isNotBlank()) Text(indexInfo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            ChipRow(listOf("0" to "Tìm theo nghĩa", "2" to "Tài liệu Y khoa · ${files.size}"), (if (tab == 2) "2" else "0")) { tab = it.toInt() }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(if (tab == 0) "Tra vị thuốc, bài thuốc, huyệt vị…" else "Lọc tên tài liệu Y khoa…") },
            )
            if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (tab == 0 && query.isNotBlank()) Button({
                Handoff.text = "Tra trong Kho Y khoa giúp tôi: $query"
                go(Screen.ASSISTANT)
            }) { Text("Hỏi PAOS theo nguồn chuẩn") }
        },
    ) {
        error?.let { err -> item { BlockRow("Không tải được Kho Y khoa", err, R.drawable.lu_circle_alert, onClick = { tick++ }) { Text("Thử lại", color = MaterialTheme.colorScheme.primary) } } }
        when (if (tab == 2) 2 else 0) {
            0 -> {
                // Chưa gõ gì thì bày sẵn các nhóm tài liệu để chạm vào xem, không để khối trống.
                if (query.trim().length < 2) {
                    item { BlockHeader("Hoặc chọn một nhóm tài liệu") }
                    items(files.groupBy { it.category }.entries.sortedByDescending { it.value.size }.toList()) { (nhom, ds) ->
                        BlockRow(tenNhomTaiLieu(nhom), "${ds.size} tài liệu", R.drawable.lu_book_open, onClick = { query = tenNhomTaiLieu(nhom); tab = 2 })
                    }
                }
                items(hits) { h ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(h.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        if (h.source.isNotBlank()) Text(h.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MarkdownText(h.snippet.take(700))
                        TextButton({
                            Handoff.text = "Giải thích rõ hơn đoạn này trong tài liệu “${h.title}”:\n\n${h.snippet.take(500)}"
                            go(Screen.ASSISTANT)
                        }) { Text("Đưa vào Trợ lý PAOS") }
                    }
                    androidx.compose.material3.HorizontalDivider()
                }
                if (query.trim().length >= 2 && !searching && hits.isEmpty()) {
                    item { BlockRow("Không thấy đoạn trích khớp", "Bấm Hỏi PAOS theo nguồn chuẩn để AI tìm sâu hơn.") }
                }
            }
            2 -> {
                val filtered = files.filter { khopTim(query, it.name, it.category, tenNhomTaiLieu(it.category)) }
                filtered.take(200).groupBy { it.category }.forEach { (cat, list) ->
                    item("c-$cat") { BlockHeader("${tenNhomTaiLieu(cat)} · ${list.size}") }
                    items(list, key = { it.path }) { f ->
                        BlockRow(tenTepDoc(f.name), "${"%.0f".format(f.size / 1024.0)} KB", R.drawable.lu_book_open) {
                            TextButton({
                                Handoff.text = "Tóm tắt ý chính của tài liệu “${f.path.substringAfterLast('/')}” trong Kho Y khoa."
                                go(Screen.ASSISTANT)
                            }) { Text("Tóm tắt") }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Lịch tự chạy & Nhắc việc ─────────────────────────

@Composable
fun SchedulesScreen() { if (com.drtamphuc.aiteam.os.Edition.chuan(LocalContext.current)) NhacTrenMay() else ManTuChay() }

/** Người không có máy chủ: hẹn giờ ngay trên máy, dùng chung với Sổ việc, không cần mạng hay đăng nhập. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NhacTrenMay() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = (context.applicationContext as com.drtamphuc.aiteam.os.OsApp).repository
    val viec by remember { repository.dao.openTasks() }.collectAsStateWithLifecycle(emptyList())
    var cau by rememberSaveable { mutableStateOf("") }
    val nay = java.time.LocalDateTime.now()
    val (ten, han) = remember(cau) { com.drtamphuc.aiteam.os.ngay.NoiNhanh.phanLoai("nhắc " + cau.trim().removePrefix("Nhắc ").removePrefix("nhắc "), nay).let { it.noiDung to it.han } }
    fun them() { val t = ten; val h = han; if (t.isBlank() || h.isBlank()) return; cau = ""; scope.launch { repository.addTask(t.replaceFirstChar { it.uppercase() }, h) } }
    Page("Lịch và nhắc") {
        item {
            Panel {
                OutlinedTextField(cau, { cau = it }, Modifier.fillMaxWidth(), label = { Text("Nhắc gì, lúc nào?") }, placeholder = { Text("uống thuốc lúc 8 giờ tối mai") })
                if (cau.isNotBlank()) Text(if (han.isBlank()) "Thêm ngày hoặc giờ để PAOS nhắc đúng lúc." else "$ten · ${com.drtamphuc.aiteam.os.ngay.NhoNhanh.ngayDoc(han)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button({ them() }, enabled = ten.isNotBlank() && han.isNotBlank()) { Text("Nhắc tôi") }
            }
        }
        val sap = viec.filter { !it.done && it.due.isNotBlank() }.sortedBy { it.due }
        if (sap.isEmpty()) item { TrongTrai("Chưa có lời nhắc nào. Gõ một câu như đang nói là được.") }
        val nhom = sap.groupBy { it.due.take(10) }
        sap.firstNotNullOfOrNull { v -> runCatching { java.time.LocalDateTime.parse(v.due.replace(' ', 'T')) }.getOrNull()?.takeIf { it.isAfter(nay) }?.let { v to it } }?.let { (v, den) -> item("ke") { TheKeTiep(v.title, nay, den) } }
        nhom.forEach { (ngay, ds) -> item("n-$ngay") { Panel {
            Text(runCatching { TuChay.tenNgay(java.time.LocalDate.parse(ngay), nay.toLocalDate()) }.getOrDefault(ngay), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            ds.forEach { v -> val tre = v.due.length > 10 && v.due < nay.toString().take(16).replace('T', ' ')
                HangGio(v.due.drop(11).ifBlank { "Cả ngày" }, "nhac", v.title, if (tre) "Đã quá giờ" else "") { TextButton({ scope.launch { repository.completeTask(v) } }) { Text("Xong") } } }
        } } }
    }
}

@Composable
internal fun Nd30Dialog(close: () -> Unit) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<VaultFile>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        runCatching {
            withContext(Dispatchers.IO) {
                val array = Api(context).getObject("/api/kho-y-khoa/list").optJSONArray("templates") ?: JSONArray()
                (0 until array.length()).mapNotNull { array.optJSONObject(it) }.mapNotNull {
                    val path = it.optString("path")
                    val name = it.optString("name")
                    if (nhomTepThongMinh(path, "tai-lieu") == "Văn bản hành chính") VaultFile(name, path, "mau", it.optLong("size"))
                    else null
                }
            }
        }.boQuaHuy().onSuccess { rows = it }.onFailure { error = it.loiViet("Không tải được mẫu.") }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close,
        title = { Text("Mẫu văn bản NĐ30") },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                if (rows == null) item { Text(error ?: "Đang tải danh sách mẫu…") }
                if (rows?.isEmpty() == true) item { Text("Chưa tìm thấy mẫu hành chính trên máy chủ.") }
                items(rows.orEmpty(), key = { it.path }) { file ->
                    BlockRow(file.name, icon = R.drawable.lu_file_text) {
                        TextButton({
                            Handoff.text = "Soạn văn bản theo mẫu “${file.path.substringAfterLast('/')}” (Nghị định 30). Nội dung: "
                            close()
                            OsNav.go?.invoke(Screen.ASSISTANT)
                        }) { Text("Soạn theo mẫu") }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Đóng") } },
    )
}
