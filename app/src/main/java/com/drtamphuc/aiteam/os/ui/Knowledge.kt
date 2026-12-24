package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

private enum class Source(val id: String, val label: String, val hint: String) {
    PHONE("tai-len", "Tệp trên máy", "PDF (cả bản scan), Word, Excel, PowerPoint, TXT hoặc ZIP chứa các tệp đó — tối đa 95 MB mỗi tệp."),
    DRIVE("drive", "Drive của tôi", "Dán link thư mục hoặc tệp Google Drive (đã để \"Bất kỳ ai có đường liên kết\") và nạp cả thư mục, tối đa 80 tệp. Với Drive riêng tư, để máy chủ đọc được thì dùng mục Link hoặc Tệp trên máy."),
    LINK("link", "Link chia sẻ", "Link thư mục/tệp Google Drive, Docs, Sheets, Slides (đã để \"Bất kỳ ai có đường liên kết\") hoặc link tải trực tiếp PDF/ZIP."),
    SERVER("may-chu", "Trên máy chủ", "Đường dẫn trong thư mục làm việc của máy chủ, vd. uploads/giao-trinh.zip hoặc kho-y-khoa/bai-giang."),
}

/**
 * Nạp tri thức cho AI — một cửa cho mọi nguồn: tệp trên điện thoại, Drive, link chia sẻ, thư mục máy chủ.
 * Máy chủ tự giải nén ZIP, OCR PDF scan, lập chỉ mục; xong thì gói AI trên máy cập nhật để hỏi được cả khi mất mạng.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { Api(context.applicationContext) }
    var source by rememberSaveable { mutableStateOf(Source.PHONE) }
    var path by rememberSaveable { mutableStateOf("") }
    var folder by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var jobs by remember { mutableStateOf(emptyList<JSONObject>()) }
    var kho by remember { mutableStateOf<JSONObject?>(null) }
    var kick by remember { mutableIntStateOf(0) }
    var pack by remember { mutableStateOf(SkillPack.load(context.applicationContext)) }
    var packBusy by remember { mutableStateOf(false) }
    var packMsg by remember { mutableStateOf<String?>(null) }
    var packSync by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(kick, pack?.version) { packSync = withContext(Dispatchers.IO) { SkillPack.khopMayChu(context.applicationContext) } }
    var skills by remember { mutableStateOf(com.drtamphuc.aiteam.os.brain.KyNangKho.danhSach(context.applicationContext)) }
    var skillMsg by remember { mutableStateOf<String?>(null) }
    var paosList by remember { mutableStateOf(com.drtamphuc.aiteam.os.brain.PaosKho.danhSach(context.applicationContext)) }
    val pickSkill = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val app = context.applicationContext
        val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        skillMsg = when {
            bytes == null -> "Không đọc được tệp"
            // Gói .paos là ZIP (bắt đầu bằng "PK"); tệp JSON thuần là một kỹ năng lẻ (paos-kynang/1).
            bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() -> {
                val ram = (app.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).let { am -> android.app.ActivityManager.MemoryInfo().also(am::getMemoryInfo).totalMem }
                com.drtamphuc.aiteam.os.brain.PaosKho.nap(app, bytes, com.drtamphuc.aiteam.os.brain.HatNao.capMay(ram).hat)
            }
            else -> com.drtamphuc.aiteam.os.brain.KyNangKho.nap(app, bytes.toString(Charsets.UTF_8))?.let { "Không nạp được: $it" } ?: "Đã nạp kỹ năng."
        }
        skills = com.drtamphuc.aiteam.os.brain.KyNangKho.danhSach(app)
        paosList = com.drtamphuc.aiteam.os.brain.PaosKho.danhSach(app)
        pack = SkillPack.load(app)
    }

    LaunchedEffect(kick) {
        while (true) {
            val running = runCatching {
                withContext(Dispatchers.IO) {
                    val j = api.getObject("/api/tri-thuc/ds")
                    val a = j.optJSONArray("jobs")
                    jobs = (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it) }
                    kho = j.optJSONObject("kho")
                    jobs.any { it.optString("trangThai") in setOf("cho", "dang-chay") }
                }
            }.getOrDefault(false)
            delay(if (running) 3_000 else 20_000)
        }
    }

    fun start(body: JSONObject) {
        busy = true; message = null
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { api.post("/api/tri-thuc/nap", body) } }
                .onSuccess { if (it.optBoolean("ok")) { message = "Đã bắt đầu nạp. Theo dõi tiến độ ở dưới."; path = "" } else message = it.optString("error") }
                .onFailure { message = it.loiViet("Không gửi được") }
            busy = false; kick++
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busy = true; message = "Đang gửi ${uris.size} tệp lên máy chủ…"
        scope.launch {
            var ok = 0; val errs = mutableListOf<String>()
            for (u in uris) {
                val (name, size) = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                            if (c.moveToFirst()) (c.getString(0) ?: "tep") to c.getLong(1) else "tep" to 0L
                        } ?: ("tep" to 0L)
                    }.getOrDefault("tep" to 0L)
                }
                if (size > 95L * 1024 * 1024) { errs += "$name: quá 95 MB (hãy để lên Drive rồi dùng mục Drive)"; continue }
                runCatching {
                    withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(u) ?: error("Không đọc được tệp")
                        api.upload("/api/tri-thuc/tai-len?name=" + URLEncoder.encode(name, "UTF-8") + "&thuMuc=" + URLEncoder.encode(folder, "UTF-8"), input)
                    }
                }.onSuccess { if (it.optBoolean("ok")) ok++ else errs += "$name: ${it.optString("error")}" }
                    .onFailure { errs += "$name: ${it.loiViet()}" }
            }
            message = "Đã gửi $ok/${uris.size} tệp." + if (errs.isNotEmpty()) " Lỗi: " + errs.joinToString("; ") else " Máy chủ đang nạp."
            busy = false; kick++
        }
    }

    var tab by rememberSaveable { mutableStateOf(KnowledgeTab.moTab?.also { KnowledgeTab.moTab = null } ?: "kho") }
    var timTriThuc by rememberSaveable { mutableStateOf("") }
    var xemNguon by remember { mutableStateOf<Pair<String, List<com.drtamphuc.aiteam.os.ai.Passage>>?>(null) }

    xemNguon?.let { (tenNguon, doanList) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { xemNguon = null },
            title = { Text(tenNguon, maxLines = 2) },
            text = {
                androidx.compose.foundation.layout.Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${doanList.size} đoạn tri thức đã lập chỉ mục", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(doanList.size.coerceAtMost(30)) { idx ->
                            androidx.compose.material3.Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            ) {
                                Text(doanList[idx].text, Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({ xemNguon = null }) { Text("Đóng") } },
        )
    }

    Page("Tri thức") {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tab == "kho", { tab = "kho" }, label = { Text("Kho") })
                FilterChip(tab == "kynang", { tab = "kynang" }, label = { Text("Kỹ năng (${skills.size})") })
                FilterChip(tab == "nap", { tab = "nap" }, label = { Text("Nạp thêm") })
            }
        }
        if (tab == "kho") {
            item {
                Panel {
                    val k = kho
                    val tongDoanMay = pack?.passages?.size ?: 0
                    val nguonMap = remember(pack) { pack?.passages.orEmpty().groupBy { it.src.ifBlank { "Khác" } } }
                    Text("Tổng quan Kho tri thức", style = MaterialTheme.typography.titleSmall)
                    var chiTiet by remember { mutableStateOf(false) }
                    Text("PAOS dùng kho này để trả lời câu hỏi chuyên môn, kể cả khi mất mạng." + when (packSync) { true -> " Đã mới nhất."; false -> " Có bản mới hơn, bấm cập nhật."; null -> "" },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (chiTiet) Text(
                        (if (k != null) "Máy chủ: ${k.optInt("tep")} tệp · ${k.optInt("doan")} đoạn đã lập chỉ mục.\n" else "") +
                            (pack?.let { "Trên máy: ${nguonMap.size} nguồn · ${com.drtamphuc.aiteam.os.brain.HatNao.hienThi(tongDoanMay.toLong())} + ${it.skills.size} kỹ năng (bản ${it.version.take(8).ifBlank { "cục bộ" }})." } ?: "Máy này chưa có gói AI ngoại tuyến.") +
                            when (packSync) { true -> "\nTrạng thái: đã đồng bộ với máy chủ."; false -> "\nTrạng thái: máy chủ có bản mới hơn — bấm cập nhật."; null -> "" },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (chiTiet) SkillPack.giaiThichChenh(pack?.thongKe)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    OutlinedButton({
                        packBusy = true
                        scope.launch {
                            val before = pack?.version
                            packMsg = "Đang tải gói AI từ máy chủ…"
                            val np = withContext(Dispatchers.IO) { SkillPack.refresh(context.applicationContext) }
                            pack = np; packBusy = false
                            packMsg = when {
                                SkillPack.lastError != null -> "Chưa tải được gói mới: ${SkillPack.lastError}. Đang dùng gói cũ (${np?.passages?.size ?: 0} đoạn)."
                                np == null -> "Chưa tải được gói AI. Kiểm tra mạng rồi thử lại."
                                np.version == before -> "Gói AI trên máy đã khớp bản mới nhất của máy chủ (${np.passages.size} đoạn)."
                                else -> "Đã cập nhật: ${np.passages.size} đoạn + ${np.skills.size} kỹ năng. Dùng được khi mất mạng."
                            }
                        }
                    }, enabled = !packBusy) { Text(if (packBusy) "Đang cập nhật…" else "Cập nhật kho trên máy") }
                    androidx.compose.material3.TextButton({ chiTiet = !chiTiet }) { Text(if (chiTiet) "Ẩn chi tiết" else "Xem chi tiết") }
                    packMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
            item {
                val tongDoan = pack?.passages?.size ?: 0
                val tongNguon = remember(pack) { pack?.passages.orEmpty().map { it.src.ifBlank { "Tri thức chung" } }.distinct().size }
                Panel {
                    Fold("Tra cứu & Quản lý nguồn đã nạp", if (tongDoan > 0) "$tongNguon nguồn PAOS dùng để trả lời" else "Chưa có nguồn nào trên máy") {
                        OutlinedTextField(
                            value = timTriThuc,
                            onValueChange = { timTriThuc = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("Tìm nhanh theo tên tài liệu hoặc nội dung tri thức…") },
                        )
                        val nguonList = remember(pack, timTriThuc) {
                            val q = timTriThuc.trim()
                            val grouped = pack?.passages.orEmpty().groupBy { it.src.ifBlank { "Tri thức chung" } }
                            grouped.entries.mapNotNull { (src, ds) ->
                                if (q.isEmpty()) src to ds
                                else {
                                    val khop = ds.filter { khopTim(q, it.src, it.text) }
                                    if (khop.isEmpty()) null else src to khop
                                }
                            }.sortedByDescending { it.second.size }
                        }
                        if (nguonList.isEmpty()) {
                            Text(
                                if (pack == null || pack!!.passages.isEmpty()) "Chưa có tri thức nào trên máy. Chuyển sang mục Nạp thêm hoặc bấm Cập nhật gói AI trên máy." else "Không tìm thấy đoạn tri thức nào khớp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text("Hiển thị ${nguonList.size} nguồn (${nguonList.sumOf { it.second.size }} đoạn). Chạm để xem chi tiết.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            androidx.compose.foundation.layout.Column(
                                Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                nguonList.take(40).forEach { (src, ds) ->
                                    androidx.compose.material3.Surface(
                                        onClick = { xemNguon = src to ds },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    ) {
                                        androidx.compose.foundation.layout.Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(src, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                            Text("${ds.size} đoạn · ${ds.first().text.take(90).replace('\n', ' ')}…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (tab == "kynang") {
            item {
                KhungKyNang(
                    skills, paosList, skillMsg,
                    onBat = { id, on ->
                        com.drtamphuc.aiteam.os.brain.KyNangKho.datBat(context.applicationContext, id, on)
                        skills = com.drtamphuc.aiteam.os.brain.KyNangKho.danhSach(context.applicationContext)
                    },
                    onGoGoi = { g ->
                        com.drtamphuc.aiteam.os.brain.PaosKho.go(context.applicationContext, g.id)
                        paosList = com.drtamphuc.aiteam.os.brain.PaosKho.danhSach(context.applicationContext)
                        pack = SkillPack.load(context.applicationContext)
                        skillMsg = "Đã gỡ tri thức của gói “${g.ten}”."
                    },
                    onNap = { pickSkill.launch(arrayOf("*/*")) },
                    onGoKyNang = { id ->
                        com.drtamphuc.aiteam.os.brain.KyNangKho.go(context.applicationContext, id)
                        skills = com.drtamphuc.aiteam.os.brain.KyNangKho.danhSach(context.applicationContext)
                        skillMsg = "Đã gỡ kỹ năng."
                    },
                )
            }
        }
        if (tab == "nap") {
            item {
                Panel {
                    Text("Nạp từ đâu?", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Source.entries.forEach { s -> FilterChip(source == s, { source = s; message = null }, { Text(s.label) }) }
                    }
                    Text(source.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (source != Source.PHONE) OutlinedTextField(
                        path, { path = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(if (source == Source.LINK) "Link" else "Đường dẫn") },
                        placeholder = { Text(when (source) { Source.DRIVE -> "https://drive.google.com/drive/folders/…"; Source.LINK -> "https://drive.google.com/file/d/…"; else -> "uploads/giao-trinh.zip" }) },
                    )
                    OutlinedTextField(folder, { folder = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Xếp vào mục trong Kho (tuỳ chọn)") }, placeholder = { Text("vd. bai-giang, duoc-lieu, cham-cuu") })
                    if (source == Source.PHONE) Button({ pick.launch(arrayOf("application/pdf", "application/zip", "application/x-zip-compressed",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation", "text/plain", "text/markdown", "application/octet-stream")) }, enabled = !busy) { Text("Chọn tệp để nạp") }
                    else Button({
                        start(JSONObject().put("nguon", source.id).put("thuMuc", folder).put(if (source == Source.LINK) "link" else "duongDan", path.trim()))
                    }, enabled = !busy && path.isNotBlank()) { Text("Nạp vào Kho") }
                    message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
            if (jobs.isNotEmpty()) item {
                LichSuNap(
                    jobs,
                    onXoa = { id -> scope.launch { runCatching { withContext(Dispatchers.IO) { api.post("/api/tri-thuc/xoa-lich-su", JSONObject().put("id", id)) } }; kick++ } },
                    onXoaHet = { scope.launch { runCatching { withContext(Dispatchers.IO) { api.post("/api/tri-thuc/xoa-lich-su", JSONObject().put("tatCa", true)) } }; kick++ } },
                )
            }
            item {
                Text(
                    "Sau khi nạp, mọi AI của PAOS (máy chủ, Trợ lý, AI trên máy) đều tra được tài liệu mới. Tài liệu chỉ được thêm vào Kho, PAOS không sửa hay xoá bản gốc trên Drive.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
/** Trợ lý "mở kỹ năng" chọn sẵn tab Kỹ năng khi mở màn Kho tri thức (ca thật 21/12). */
object KnowledgeTab { @Volatile var moTab: String? = null }
