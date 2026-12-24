package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.Report
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/** Một ô sửa được: đoạn văn (docx/pptx) hoặc ô bảng tính (xlsx). */
private data class Piece(val id: String, val text: String, val label: String, val heading: Boolean, val readOnly: Boolean, val row: Int = 0, val col: Int = 0, val images: List<String> = emptyList())

/**
 * Sửa nhanh tài liệu AI đã làm: chỉ chữ và số, giữ nguyên định dạng gốc (mẫu ND30, bảng, kiểu chữ).
 * Dữ liệu là tệp trên máy chủ, nên bản online và mọi máy khác thấy ngay sau khi lưu.
 */
@Composable
fun QuickEditor(name: String, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf("") }
    var mtime by remember { mutableStateOf(0.0) }
    var sheets by remember { mutableStateOf(listOf<Pair<String, List<Piece>>>()) }
    var sheet by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember(name) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val edits = remember { mutableStateMapOf<String, String>() }

    var confirmExit by remember(name) { mutableStateOf(false) }
    fun leave() {
        if (saving) return
        if (edits.isEmpty()) close() else confirmExit = true
    }
    androidx.activity.compose.BackHandler { leave() }
    if (confirmExit) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("Bạn còn thay đổi chưa lưu") },
        text = { Text("Nếu đóng bây giờ, các chỉnh sửa trong $name sẽ mất.") },
        confirmButton = { TextButton({ confirmExit = false }) { Text("Tiếp tục sửa") } },
        dismissButton = { TextButton(close) { Text("Bỏ thay đổi", color = MaterialTheme.colorScheme.error) } }
    )
    LaunchedEffect(name, reload) {
        error = null
        runCatching {
            withContext(Dispatchers.IO) { Api(context).getObject("/api/van-phong/sua-nhanh?name=" + URLEncoder.encode(name, "UTF-8")) }
        }.onSuccess { j ->
            if (!j.optBoolean("ok")) { error = j.optString("error", "Không đọc được tệp"); return@onSuccess }
            kind = j.optString("kind"); mtime = j.optDouble("mtime", 0.0); edits.clear()
            sheets = if (kind == "xlsx") {
                val arr = j.optJSONArray("sheets") ?: JSONArray()
                (0 until arr.length()).map { i ->
                    val s = arr.getJSONObject(i)
                    val cells = s.optJSONArray("cells") ?: JSONArray()
                    s.optString("name") to (0 until cells.length()).map { cells.getJSONObject(it) }.map {
                        Piece(it.getString("id"), it.optString("text"), it.optString("ref"), it.optInt("row") == 1, it.optBoolean("ro"), it.optInt("row"), it.optInt("col"))
                    }
                }
            } else {
                val arr = j.optJSONArray("blocks") ?: JSONArray()
                listOf("" to (0 until arr.length()).map { arr.getJSONObject(it) }.map {
                    val style = it.optString("style")
                    val im = it.optJSONArray("img")
                    Piece(
                        it.getString("id"), it.optString("text"), it.optString("label"), style.contains("Heading", true) || style.contains("Title", true), it.optBoolean("ro"),
                        images = (0 until (im?.length() ?: 0)).map { k -> im!!.getString(k) },
                    )
                })
            }
        }.onFailure { error = "Không tải được tệp. Kiểm tra mạng rồi thử lại." }
    }

    fun save() {
        if (edits.isEmpty()) { close(); return }
        saving = true
        scope.launch {
            val body = JSONObject().put("name", name).put("mtime", mtime)
                .put("edits", JSONArray(edits.map { (id, t) -> JSONObject().put("id", id).put("text", t) }))
            runCatching { withContext(Dispatchers.IO) { Api(context).post("/api/van-phong/sua-nhanh", body) } }
                .onSuccess { r ->
                    if (r.optBoolean("ok")) {
                        saved = true
                        edits.clear(); mtime = r.optDouble("mtime", mtime); reload++
                    } else error = r.optString("error", "Chưa lưu được")
                }
                .onFailure { Report.send(context, "sua-nhanh", it); error = "Chưa lưu được: ${it.loiViet()}" }
            saving = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(::leave, enabled = !saving) { ChuHinh("‹ Văn phòng") }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    if (edits.isEmpty()) (if (saved) "Sửa nhanh · Đã lưu" else "Sửa nhanh") else "${edits.size} chỗ chưa lưu",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(::save, enabled = !saving && edits.isNotEmpty()) { Text(if (saving) "Đang lưu…" else "Lưu") }
        }
        if (saving || (sheets.isEmpty() && error == null)) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let {
            Panel(Modifier.padding(12.dp)) {
                Text(it, color = MaterialTheme.colorScheme.error)
                if (edits.isEmpty()) TextButton({ reload++ }) { Text("Mở lại") }
            }
        }
        if (kind == "xlsx" && sheets.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sheets.forEachIndexed { i, (n, _) -> FilterChip(sheet == i, { sheet = i }, { Text(n) }) }
            }
        }
        val pieces = sheets.getOrNull(sheet)?.second ?: emptyList()
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (kind == "xlsx") {
                // Bảng tính: mỗi dòng là một thẻ, các ô xếp dọc có nhãn cột (dễ sửa trên điện thoại).
                val header = pieces.filter { it.row == 1 }.associateBy { it.col }
                pieces.groupBy { it.row }.toSortedMap().forEach { (row, cells) ->
                    item("r$row") {
                        Panel {
                            Text("Dòng $row", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            cells.sortedBy { it.col }.forEach { c ->
                                val label = c.label + (header[c.col]?.takeIf { row > 1 && it.text.isNotBlank() }?.let { " · " + it.text } ?: "")
                                OutlinedTextField(
                                    edits[c.id] ?: c.text, { edits[c.id] = it }, Modifier.fillMaxWidth(),
                                    label = { Text(label, maxLines = 1) }, enabled = !saving && !c.readOnly,
                                    supportingText = if (c.readOnly) ({ Text("Ô công thức, tự tính") }) else null,
                                )
                            }
                        }
                    }
                }
            } else {
                var lastLabel = ""
                items(pieces.filter { it.text.isNotBlank() || it.images.isNotEmpty() || edits.containsKey(it.id) }, key = { it.id }) { p ->
                    Column {
                        if (p.label.isNotEmpty() && p.label != lastLabel) {
                            Text(p.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                        }
                        lastLabel = p.label
                        p.images.forEach { path -> DocImage(name, path, mtime) { m -> mtime = m } }
                        if (p.text.isNotBlank() || edits.containsKey(p.id)) OutlinedTextField(
                            edits[p.id] ?: p.text, { edits[p.id] = it }, Modifier.fillMaxWidth(), enabled = !saving && !p.readOnly,
                            textStyle = if (p.heading) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            if (sheets.isNotEmpty() && pieces.isEmpty()) item { Text("Tệp này không có chữ để sửa nhanh. Mở bằng app khác để sửa.") }
        }
    }
}

/** Ảnh nằm trong tài liệu (trang chiếu, văn bản): xem được và thay bằng ảnh cùng loại, bố cục giữ nguyên. */
@Composable
private fun DocImage(name: String, path: String, mtime: Double, changed: (Double) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var loadError by remember(name, path, version) { mutableStateOf(false) }
    val bitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, name, path, version) {
        loadError = false
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val q = "/api/van-phong/sua-nhanh/anh?name=" + URLEncoder.encode(name, "UTF-8") + "&p=" + URLEncoder.encode(path, "UTF-8")
                val bytes = Api(context).getBytes(q)
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1400) sample *= 2
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }
        if (decoded == null) loadError = true
        value = decoded
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; note = null
        scope.launch {
            val r = runCatching {
                withContext(Dispatchers.IO) {
                    val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Không đọc được ảnh")
                    Api(context).postBytes("/api/van-phong/sua-nhanh/thay-anh?name=" + URLEncoder.encode(name, "UTF-8") + "&p=" + URLEncoder.encode(path, "UTF-8"), data)
                }
            }
            busy = false
            r.onSuccess { j -> if (j.optBoolean("ok")) { changed(j.optDouble("mtime", mtime)); version++; note = "Đã thay ảnh" } else note = j.optString("error", "Chưa thay được") }
                .onFailure { note = it.loiViet("Chưa thay được ảnh") }
        }
    }
    Panel {
        val b = bitmap
        if (b != null) androidx.compose.foundation.Image(
            b.asImageBitmap(), "Ảnh trong tài liệu",
            Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(MaterialTheme.shapes.small), contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        ) else Text(
            if (loadError) "Không tải được ảnh xem trước." else "Đang tải ảnh…",
            style = MaterialTheme.typography.bodySmall,
            color = if (loadError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.OutlinedButton({ pick.launch("image/*") }, enabled = !busy) { Text(if (busy) "Đang thay…" else "Thay ảnh") }
            note?.let { Text(it, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }
    }
}
