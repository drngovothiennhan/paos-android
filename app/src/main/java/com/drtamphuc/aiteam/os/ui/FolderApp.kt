package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalConfiguration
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
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Khung trang "cuộn trong khối": tiêu đề và phần điều khiển đứng yên, danh sách dài cuộn dọc bên trong một khối.
 * Dùng cho Việc, Ghi chú, Kho Y khoa, Thư mục — trang không bị kéo dài, không phải vuốt ngang.
 */
@Composable
fun BlockPage(
    title: String,
    actions: @Composable () -> Unit = {},
    header: @Composable ColumnScope.() -> Unit = {},
    moiNhat: Any? = null,
    list: LazyListScope.() -> Unit,
) = BlockFrame(title, actions) {
    header()
    // Ít dòng thì khung ôm vừa nội dung, không để một mảng trắng lớn.
    ScrollBlock(Modifier.weight(1f, fill = false), moiNhat, list)
}

/** Khung trang cố định: tiêu đề (có nút Quay lại khi cần) + phần thân tự bố trí, không cuộn cả trang. */
@Composable
fun BlockFrame(title: String, actions: @Composable () -> Unit = {}, body: @Composable ColumnScope.() -> Unit) {
    val width = LocalConfiguration.current.screenWidthDp
    val side = if (width > 1168) ((width - 1120) / 2).dp else if (isWide()) 20.dp else 16.dp
    Column(Modifier.fillMaxSize().padding(start = side, end = side, top = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Ghi chú có ô nhập kèm micro riêng thì không lặp micro trên đầu.
        DauTrang(title, mic = title != "Ghi chú") { actions() }
        body()
    }
}

/** Khối có viền, nội dung cuộn dọc bên trong. */
@Composable
/** [moiNhat]: mã mục đầu danh sách; đổi (vừa lưu mục mới) thì cuộn về đầu để thấy ngay. */
fun ScrollBlock(modifier: Modifier = Modifier, moiNhat: Any? = null, list: LazyListScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
    Surface(
        modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        color = if (isDark) androidx.compose.ui.graphics.Color(0xFF121A17) else androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, if (isDark) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.09f) else cs.outlineVariant.copy(alpha = 0.55f)),
    ) {
        val ds = androidx.compose.foundation.lazy.rememberLazyListState()
        if (moiNhat != null) androidx.compose.runtime.LaunchedEffect(moiNhat) { ds.scrollToItem(0) }
        LazyColumn(Modifier.fillMaxWidth(), state = ds, contentPadding = PaddingValues(vertical = 4.dp), content = list)
    }
}

/** Một dòng trong khối cuộn: biểu tượng, tên, dòng phụ, phần đuôi. */
@Composable
fun BlockRow(
    title: String,
    sub: String = "",
    @DrawableRes icon: Int? = null,
    badge: String? = null,
    onClick: (() -> Unit)? = null,
    moi: Boolean? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) NenIcon(icon, Mau.TaiLieu, 38.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (moi != null) ChuDaXem(title, moi) else Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (badge != null) Text(badge, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        trailing()
    }
    HorizontalDivider(Modifier.padding(start = if (icon != null) 66.dp else 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun nenChamMoi(): Modifier { val m = MaterialTheme.colorScheme.primary; return Modifier.drawBehind { drawRect(m) }.semantics { contentDescription = "Chưa xem" } }

/** Chữ kiểu hộp thư: chưa xem thì đậm kèm chấm, xem rồi thì chữ thường. */
@Composable
internal fun ChuDaXem(chu: String, moi: Boolean, dong: Int = 2) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(chu, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, maxLines = dong, overflow = TextOverflow.Ellipsis,
        fontWeight = if (moi) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
        color = if (moi) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    if (moi) androidx.compose.foundation.layout.Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).then(nenChamMoi()))
}

/** Tiêu đề nhóm bên trong khối cuộn. */
@Composable
fun BlockHeader(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp))

/** Hàng chip chọn nhanh; không đủ chỗ thì xuống dòng để không thẻ nào bị cắt nửa. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ChipRow(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) -> FilterChip(selected == id, { onPick(id) }, label = { Text(label, maxLines = 1) }) }
    }
}

// ───────────────────────── Thư mục (trình quản lý tệp) ─────────────────────────

/** Tệp phục vụ cập nhật ứng dụng, không phải tài liệu của người dùng. */
internal fun laTepKyThuat(ten: String) = ten == "apk-version.json" || Regex("""\.(apk|exe)(\.(tai|moi|cu|part|tmp|bak))$|\.(part|tmp)$""", RegexOption.IGNORE_CASE).containsMatchIn(ten)

private class FileEntry(
    val name: String, val label: String, val path: String, val dir: Boolean, val size: Long, val mtime: Long,
    val group: String, val count: Int, val url: String, val readOnly: Boolean,
)

private class TrashEntry(val id: String, val name: String, val from: String, val at: Long)

private class FileKind(val id: String, val title: String, @param:DrawableRes val icon: Int, val linkLabel: String?, val link: Screen?)

/** Năm loại tệp, mỗi loại nối đúng ứng dụng xử lý nó. */
private val KINDS = listOf(
    FileKind("tai-lieu", "Tài liệu", R.drawable.lu_file_text, "Mở Văn phòng", Screen.OFFICE),
    FileKind("ung-dung", "Ứng dụng", R.drawable.lu_smartphone, "Cập nhật & phiên bản", Screen.SETTINGS),
    FileKind("am-thanh", "Âm thanh", R.drawable.lu_mic, "Mở Ghi âm", Screen.RECORD),
    FileKind("video", "Video", R.drawable.lu_video, "Mở Studio", Screen.STUDIO),
    FileKind("hinh-anh", "Hình ảnh", R.drawable.lu_image, "Mở Quét chữ", Screen.SCAN),
)

@DrawableRes
private fun iconOf(e: FileEntry): Int = when {
    e.dir -> R.drawable.lu_folder
    e.name.endsWith(".xlsx", true) || e.name.endsWith(".xls", true) || e.name.endsWith(".csv", true) -> R.drawable.lu_file_spreadsheet
    e.name.endsWith(".pptx", true) || e.name.endsWith(".ppt", true) -> R.drawable.lu_presentation
    else -> KINDS.firstOrNull { it.id == e.group }?.icon ?: R.drawable.lu_paperclip
}

private fun fileSize(b: Long): String = when {
    b >= 1_073_741_824 -> "%.1f GB".format(b / 1_073_741_824.0)
    b >= 1_048_576 -> "%.1f MB".format(b / 1_048_576.0)
    b >= 1024 -> "%.0f KB".format(b / 1024.0)
    else -> "$b B"
}

private fun fileDate(ms: Long) = if (ms <= 0) "" else SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi")).format(Date(ms))

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

private fun parseEntries(j: JSONObject): List<FileEntry> {
    val arr = j.optJSONArray("items") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
        FileEntry(
            it.optString("name"), it.optString("label"), it.optString("path"), it.optBoolean("dir"), it.optLong("size"), it.optLong("mtime"),
            it.optString("group"), it.optInt("count"), it.optString("url"), it.optBoolean("chiXem"),
        )
    }
}

/** Đường dẫn → các mảnh có nhãn dễ đọc (ketqua → Kết quả). */
internal fun nhomTepThongMinh(path: String, group: String): String {
    val folded = java.text.Normalizer.normalize(path.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('đ', 'd')
    val root = folded.substringBefore('/')
    val words = folded.substringAfterLast('/').replace(Regex("[^a-z0-9]+"), " ")
    return when {
        root == "ban-cai" -> "Bản cài"
        Regex("\\b(nd30|nd 30|nghi dinh 30|cong van|to trinh|quyet dinh|hanh chinh)\\b").containsMatchIn(words) -> "Văn bản hành chính"
        root == "kho-y-khoa" || Regex("\\b(y khoa|yhct|duoc dien|vi thuoc|benh an)\\b").containsMatchIn(words) -> "Y khoa"
        Regex("\\b(bai giang|giao trinh|on tap|de thi|de cuong)\\b").containsMatchIn(words) -> "Dạy và học"
        group == "video" || group == "anh" || group == "am-thanh" || group == "media" -> "Ảnh, âm thanh và video"
        else -> "Tệp khác"
    }
}

private val ROOT_LABELS = mapOf(
    "ketqua" to "Kết quả", "van-phong" to "Văn phòng", "kho-y-khoa" to "Kho Y khoa", "mau" to "Mẫu", "uploads" to "Tải lên",
    "ghi-chu" to "Ghi chú", "studio" to "Studio", "studio-anh" to "Studio ảnh", "studio-tai-nguyen" to "Tài nguyên Studio", "ban-cai" to "Bản cài",
)

/**
 * App Thư mục: trình quản lý tệp đầy đủ trên các thư mục làm việc của PAOS.
 * Duyệt thư mục, tìm, lọc theo 5 loại (nối đúng app), sắp xếp, tạo thư mục, tải lên, đổi tên, chuyển, xoá vào Thùng rác và khôi phục.
 */
@Composable
fun FolderScreen(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val api = remember { Api(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var dir by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf("tu-gom") } // tu-gom | duyet | loại tệp | thung-rac
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("moi") } // moi | ten | lon
    var entries by remember { mutableStateOf<List<FileEntry>?>(null) }
    var trash by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var renaming by remember { mutableStateOf<FileEntry?>(null) }
    var deleting by remember { mutableStateOf<FileEntry?>(null) }
    var moving by remember { mutableStateOf<FileEntry?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    val readOnlyDir = dir.isEmpty() || dir.startsWith("ban-cai")

    LaunchedEffect(dir, mode, query, tick) {
        val q = query.trim()
        if (q.length == 1) return@LaunchedEffect
        if (q.isNotEmpty()) delay(250)
        busy = true
        runCatching {
            withContext(Dispatchers.IO) {
                when {
                    mode == "thung-rac" -> {
                        val arr = api.getObject("/api/tep/thung-rac").optJSONArray("items")
                        trash = (0 until (arr?.length() ?: 0)).mapNotNull { arr?.optJSONObject(it) }
                            .map { TrashEntry(it.optString("id"), it.optString("name"), it.optString("from"), it.optLong("at")) }
                        emptyList()
                    }
                    q.length >= 2 || mode != "duyet" ->
                        parseEntries(api.getObject("/api/tep/tim?q=" + enc(q) + (if (mode != "duyet" && mode != "tu-gom") "&loai=" + enc(mode) else "")))
                    else -> parseEntries(api.getObject("/api/tep/ds?dir=" + enc(dir)))
                }
            }
        }.boQuaHuy().onSuccess { entries = it.filterNot { f -> laTepKyThuat(f.name) }; error = null }.onFailure { error = it.loiViet("Không kết nối được máy chủ") }
        busy = false
    }

    fun act(path: String, body: JSONObject, ok: String) {
        busy = true
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { api.post(path, body) } }
            busy = false
            val j = r.getOrNull()
            if (j?.optBoolean("ok") == true) { Toast.makeText(context, ok, Toast.LENGTH_SHORT).show(); tick++ }
            else Toast.makeText(context, j?.optString("error")?.ifBlank { null } ?: r.exceptionOrNull()?.message ?: "Chưa được", Toast.LENGTH_LONG).show()
        }
    }

    var dangXem by remember { mutableStateOf<FileEntry?>(null) }
    dangXem?.let { XemTepUrl(api, it.name, it.url) { dangXem = null } }
    fun open(e: FileEntry) {
        if (e.dir) { dir = e.path; mode = "duyet"; query = ""; return }
        // Cùng một cách mở với chat và Văn phòng: xem ngay, muốn sửa thì bấm Sửa trong khung xem.
        if (xemDuoc(e.name) && e.size < 40_000_000L) dangXem = e else openWeb(context, e.url)
    }

    val upload = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = dir
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()?.replace(Regex("[<>:\"|?*\\\\/]"), "_")?.ifBlank { null } ?: "tep-${System.currentTimeMillis()}"
        busy = true
        scope.launch {
            val r = runCatching {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: error("Không đọc được tệp")
                    api.upload("/api/tep/tai-len?dir=" + enc(target) + "&ten=" + enc(name), input)
                }
            }
            busy = false
            if (r.getOrNull()?.optBoolean("ok") == true) { Toast.makeText(context, "Đã tải lên $name", Toast.LENGTH_SHORT).show(); tick++ }
            else Toast.makeText(context, r.exceptionOrNull()?.message ?: r.getOrNull()?.optString("error") ?: "Chưa tải lên được", Toast.LENGTH_LONG).show()
        }
    }

    BackHandler(mode == "duyet" && query.isBlank() && dir.isNotEmpty()) { dir = dir.substringBeforeLast('/', "") }

    val sorted = entries?.let { list ->
        val folders = list.filter { it.dir }
        val files = list.filter { !it.dir }
        val by: (List<FileEntry>) -> List<FileEntry> = { l ->
            when (sort) { "ten" -> l.sortedBy { it.name.lowercase() }; "lon" -> l.sortedByDescending { it.size }; else -> l.sortedByDescending { it.mtime } }
        }
        if (dir.isEmpty() && mode == "duyet" && query.isBlank()) list else by(folders) + by(files)
    }
    val kind = KINDS.firstOrNull { it.id == mode }
    val wide = isWide()

    val places: @Composable (Boolean) -> Unit = { vertical ->
        val opts = listOf("tu-gom" to "Tự gom", "duyet" to "Theo thư mục") + KINDS.map { it.id to it.title } + listOf("thung-rac" to "Thùng rác")
        if (vertical) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                opts.forEach { (id, label) ->
                    val sel = mode == id
                    Surface(
                        onClick = { mode = id; if (id == "duyet") dir = "" },
                        shape = MaterialTheme.shapes.small,
                        color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Lu(KINDS.firstOrNull { it.id == id }?.icon ?: if (id == "thung-rac") R.drawable.lu_trash else R.drawable.lu_folder_open, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(label, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        } else ChipRow(opts, mode) { mode = it; if (it == "duyet") dir = "" }
    }

    val main: @Composable ColumnScope.() -> Unit = {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            leadingIcon = { Lu(R.drawable.lu_search, Modifier.size(18.dp)) },
            placeholder = { Text("Tìm tệp trong mọi thư mục…") },
        )
        if (!wide) places(false)
        // Một dòng: đường dẫn (hoặc tên loại tệp) bên trái, nối app + sắp xếp bên phải.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                if (mode == "duyet" && query.isBlank()) {
                    TextButton({ dir = "" }) { Text("Thư mục") }
                    var acc = ""
                    dir.split('/').filter { it.isNotBlank() }.forEach { part ->
                        acc = if (acc.isEmpty()) part else "$acc/$part"
                        val target = acc
                        Lu(R.drawable.lu_chevron_right, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton({ dir = target }) { Text(ROOT_LABELS[part]?.takeIf { target == part } ?: part, maxLines = 1) }
                    }
                } else Text(
                    when {
                        mode == "thung-rac" -> "${trash.size} tệp đã xoá"
                        kind != null -> "${kind.title} · ${sorted?.size ?: 0}"
                        else -> "${sorted?.size ?: 0} kết quả"
                    },
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (kind?.link != null) TextButton({ go(kind.link) }) { Text(kind.linkLabel ?: "", maxLines = 1) }
            if (mode == "tu-gom") TextButton({ tick++ }, enabled = !busy) { Text("Gom lại") }
            if (mode != "thung-rac") {
                var sortOpen by remember { mutableStateOf(false) }
                Box {
                    TextButton({ sortOpen = true }) { Text(when (sort) { "ten" -> "Tên A–Z"; "lon" -> "Lớn nhất"; else -> "Mới nhất" }, maxLines = 1) }
                    DropdownMenu(sortOpen, { sortOpen = false }) {
                        listOf("moi" to "Mới nhất", "ten" to "Tên A–Z", "lon" to "Lớn nhất").forEach { (id, label) ->
                            DropdownMenuItem({ Text(label) }, { sort = id; sortOpen = false })
                        }
                    }
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        ScrollBlock(Modifier.weight(1f, fill = false)) {
            error?.let { msg -> item { BlockRow("Không tải được", msg, R.drawable.lu_circle_alert, onClick = { tick++ }) { Text("Thử lại", color = MaterialTheme.colorScheme.primary) } } }
            if (mode == "thung-rac") {
                if (trash.isEmpty()) item { BlockRow("Thùng rác trống", "Tệp xoá trong Thư mục nằm ở đây, khôi phục được về chỗ cũ.") }
                items(trash, key = { it.id }) { t ->
                    BlockRow(t.name, "Từ ${t.from} · xoá ${fileDate(t.at)}", R.drawable.lu_trash) {
                        TextButton({ act("/api/tep/khoi-phuc", JSONObject().put("id", t.id), "Đã khôi phục ${t.name}") }) { Text("Khôi phục") }
                    }
                }
            } else {
                val list = sorted.orEmpty()
                if (entries != null && list.isEmpty()) item { BlockRow(if (query.isNotBlank()) "Không thấy tệp khớp" else "Thư mục trống", if (!readOnlyDir) "Bấm Tải lên hoặc Thư mục mới ở trên." else "") }
                val sections = if (mode == "tu-gom") list.groupBy { nhomTepThongMinh(it.path, it.group) }.toSortedMap()
                    else mapOf("" to list)
                sections.forEach { (label, files) ->
                if (label.isNotBlank()) item(key = "nhom-$label") { BlockHeader("$label · ${files.size}") }
                items(files, key = { it.path }) { e ->
                    val sub = when {
                        e.dir -> "${e.count} mục" + if (e.mtime > 0) " · ${fileDate(e.mtime)}" else ""
                        mode != "duyet" || query.isNotBlank() -> "${fileSize(e.size)} · ${e.path.substringBeforeLast('/', "").let { p -> ROOT_LABELS[p.substringBefore('/')]?.let { l -> if (p.contains('/')) "$l/${p.substringAfter('/')}" else l } ?: p }}"
                        else -> "${fileSize(e.size)} · ${fileDate(e.mtime)}"
                    }
                    BlockRow(e.label.ifBlank { tenTepDoc(e.name) }, sub, iconOf(e), onClick = { open(e) }) {
                        var menu by remember { mutableStateOf(false) }
                        if (!(e.dir && e.path.indexOf('/') < 0)) Box {
                            IconButton({ menu = true }, Modifier.size(36.dp)) { Lu(R.drawable.lu_ellipsis, Modifier.size(18.dp), label = "Thao tác") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem({ Text(if (e.dir) "Mở thư mục" else "Mở") }, { menu = false; open(e) })
                                if (!e.dir) DropdownMenuItem({ Text("Tải về máy") }, { menu = false; openWeb(context, e.url + (if (e.url.contains('?')) "&" else "?") + "dl=1") })
                                if (!e.readOnly) {
                                    DropdownMenuItem({ Text("Đổi tên") }, { menu = false; renaming = e })
                                    DropdownMenuItem({ Text("Chuyển tới…") }, { menu = false; moving = e })
                                    DropdownMenuItem({ Text("Xoá (vào Thùng rác)", color = MaterialTheme.colorScheme.error) }, { menu = false; deleting = e })
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    BlockFrame("Thư mục", actions = {
        if (mode == "duyet" && query.isBlank() && !readOnlyDir) {
            IconButton({ newFolder = true }) { Lu(R.drawable.lu_plus, Modifier.size(22.dp), label = "Thư mục mới") }
            IconButton({ upload.launch("*/*") }) { Lu(R.drawable.lu_upload, Modifier.size(22.dp), label = "Tải lên") }
        }
    }) {
        if (wide) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.width(220.dp).fillMaxHeight()) { places(true) }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp), content = main)
            }
        } else Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), content = main)
    }

    renaming?.let { e ->
        var name by remember(e.path) { mutableStateOf(e.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Đổi tên") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = { TextButton({ renaming = null; act("/api/tep/doi-ten", JSONObject().put("path", e.path).put("ten", name.trim()), "Đã đổi tên") }, enabled = name.isNotBlank() && name != e.name) { Text("Lưu") } },
            dismissButton = { TextButton({ renaming = null }) { Text("Huỷ") } },
        )
    }
    if (newFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFolder = false },
            title = { Text("Thư mục mới") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text("Tên thư mục") }) },
            confirmButton = { TextButton({ newFolder = false; act("/api/tep/thu-muc-moi", JSONObject().put("dir", dir).put("ten", name.trim()), "Đã tạo thư mục") }, enabled = name.isNotBlank()) { Text("Tạo") } },
            dismissButton = { TextButton({ newFolder = false }) { Text("Huỷ") } },
        )
    }
    deleting?.let { e ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Xoá ${if (e.dir) "thư mục" else "tệp"}?") },
            text = { Text("\"${e.name}\" sẽ vào Thùng rác của Thư mục, khôi phục được về chỗ cũ.") },
            confirmButton = { TextButton({ deleting = null; act("/api/tep/xoa", JSONObject().put("path", e.path), "Đã chuyển vào Thùng rác") }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ deleting = null }) { Text("Huỷ") } },
        )
    }
    moving?.let { e -> MoveDialog(api, e, onDismiss = { moving = null }) { den -> moving = null; act("/api/tep/di-chuyen", JSONObject().put("path", e.path).put("den", den), "Đã chuyển") } }
}

/** Chọn thư mục đích: đi vào từng thư mục rồi bấm "Chuyển vào đây". */
@Composable
private fun MoveDialog(api: Api, e: FileEntry, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var at by remember { mutableStateOf("") }
    var folders by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    LaunchedEffect(at) {
        folders = runCatching { withContext(Dispatchers.IO) { parseEntries(api.getObject("/api/tep/ds?dir=" + enc(at))) } }.getOrDefault(emptyList())
            .filter { it.dir && !it.readOnly && it.path != e.path }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chuyển \"${e.name}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (at.isEmpty()) "Chọn thư mục" else at.split('/').mapIndexed { i, p -> if (i == 0) ROOT_LABELS[p] ?: p else p }.joinToString(" › "), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (at.isNotEmpty()) TextButton({ at = at.substringBeforeLast('/', "") }) { ChuHinh("‹ Lên một cấp") }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(folders, key = { it.path }) { f -> BlockRow(f.label.ifBlank { tenTepDoc(f.name) }, "${f.count} mục", R.drawable.lu_folder, onClick = { at = f.path }) }
                    if (folders.isEmpty()) item { Text("Không còn thư mục con.", style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = { TextButton({ onPick(at) }, enabled = at.isNotEmpty()) { Text("Chuyển vào đây") } },
        dismissButton = { TextButton(onDismiss) { Text("Huỷ") } },
    )
}
