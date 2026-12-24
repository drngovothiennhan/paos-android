package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import android.content.Context
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class AwaitingJob(val id: String, val command: String, val report: String)

internal data class Gate(
    val id: String, val status: String, val kind: String, val project: String, val note: String,
    val remote: String, val branch: String, val steps: Int, val commits: String, val stat: String, val result: String,
    val canRollback: Boolean, val uncommitted: Int,
)

internal fun JSONObject.toGate() = Gate(
    optString("id"), optString("trangThai"), optString("loai"), optString("tenDuAn"), optString("ghiChu"),
    optString("remote"), optString("nhanh"), optInt("buoc", 1), optString("commits"), optString("stat"), optString("ketQua"),
    optBoolean("canQuayLui"), optInt("chuaCommit"),
)

/**
 * Cổng duyệt ngay trong PAOS: việc PAOS xin đưa lên bản thật. Duyệt hai lần và tự nhập mã duyệt
 * của sếp; PAOS không bao giờ tự duyệt hay tự điền mã.
 */
@Composable
fun ApprovalsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Gate>?>(null) }
    var awaitJobs by remember { mutableStateOf<List<AwaitingJob>>(emptyList()) }
    var moHet by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    var allowed by remember { mutableStateOf("") }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(tick) {
        while (true) {
            runCatching {
                withContext(Dispatchers.IO) {
                    com.drtamphuc.aiteam.os.data.PrefSync.pullSync(context)
                    val approved = com.drtamphuc.aiteam.os.data.PrefSync.approvedIds(context)
                    val api = Api(context)
                    val j = api.getObject("/api/cong/ds")
                    val a = j.optJSONArray("ds")
                    val dp = j.optJSONArray("duocPhep")
                    val gates = (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it)?.toGate() }
                        .map { g -> if (g.status == "cho-duyet" && g.id in approved) g.copy(status = "da-duyet") else g }
                    val allowStr = (0 until (dp?.length() ?: 0)).joinToString(", ") { dp?.optString(it).orEmpty() }
                    val jobsArr = runCatching { api.getArray("/api/jobs?lite=0") }.getOrNull()
                    val aw = (0 until (jobsArr?.length() ?: 0))
                        .mapNotNull { jobsArr?.optJSONObject(it) }
                        .filter { it.optString("status") == "await" && it.optString("id") !in approved }
                        .map { AwaitingJob(it.getString("id"), com.drtamphuc.aiteam.os.ngay.LichTrung.tenViec(it.optString("command")), it.optString("report")) }
                    Triple(gates, allowStr, aw)
                }
            }.boQuaHuy().onSuccess { (g, al, aw) -> items = g; allowed = al; awaitJobs = aw; error = null }
                .onFailure { error = it.loiViet("Không tải được") }
            delay(8_000)
        }
    }

    val waiting = items.orEmpty().filter { it.status == "cho-duyet" }
    val done = items.orEmpty().filter { it.status != "cho-duyet" }

    Page("Duyệt lệnh") {
        error?.let { e ->
            item {
                Panel {
                    Text("Chưa tải được: $e", color = MaterialTheme.colorScheme.error)
                    // Phiên đăng nhập cũ không còn hiệu lực trên máy chủ chính (máy ảo): đăng nhập lại một lần trong app.
                    if (e.contains("đăng nhập")) Button({ openWeb(context, "/login") }) { Text("Đăng nhập máy chủ một lần") }
                }
            }
        }
        if (awaitJobs.isNotEmpty()) {
            item { SectionLabel("Phương án chờ chốt (${awaitJobs.size})") }
            awaitJobs.forEach { aj ->
                item("aj" + aj.id) {
                    var note by remember { mutableStateOf("") }
                    Panel {
                        Text(aj.command.lineSequence().firstOrNull().orEmpty().take(120), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        if (aj.report.isNotBlank()) MarkdownText(aj.report.take(900))
                        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Ghi chú chỉ đạo thêm (tuỳ chọn)") })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button({
                                scope.launch {
                                    com.drtamphuc.aiteam.os.data.PrefSync.markApproved(context, aj.id)
                                    withContext(Dispatchers.IO) {
                                        runCatching { Api(context).post("/api/jobs/approve", JSONObject().put("id", aj.id).put("ok", true).put("note", note)) }
                                    }
                                    tick++
                                }
                            }) { Text("Duyệt thực hiện") }
                            TextButton({
                                scope.launch {
                                    com.drtamphuc.aiteam.os.data.PrefSync.markApproved(context, aj.id)
                                    withContext(Dispatchers.IO) {
                                        runCatching { Api(context).post("/api/jobs/approve", JSONObject().put("id", aj.id).put("ok", false).put("note", note)) }
                                    }
                                    tick++
                                }
                            }) { Text("Huỷ bỏ", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        item { SectionLabel("Việc chờ sếp duyệt (${waiting.size})") }
        if (items == null && error == null) item { Text("Đang tải…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (items != null && waiting.isEmpty()) item {
            Panel {
                Text("Không có việc nào chờ duyệt.", style = MaterialTheme.typography.bodyLarge)
                if (allowed.isNotBlank()) Text("Dự án được phép đưa lên: $allowed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        waiting.forEach { g -> item("g" + g.id) { GateCard(g) { tick++ } } }
        if (done.isNotEmpty()) {
            item { SectionLabel("Đã xử lý (${done.size})") }
            done.take(if (moHet) 30 else 2).forEach { g -> item("d" + g.id) { GateCard(g) { tick++ } } }
            if (done.size > 2) item("mo-het") { TextButton({ moHet = !moHet }) { Text(if (moHet) "Thu gọn" else "Xem các việc cũ hơn") } }
        }
    }
}

@Composable
internal fun GateCard(g: Gate, reload: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember(g.id) { mutableStateOf("") }
    var remote by remember(g.id) { mutableStateOf("") }
    var branch by remember(g.id) { mutableStateOf("") }
    var busy by remember(g.id) { mutableStateOf(false) }
    var msg by remember(g.id) { mutableStateOf<String?>(null) }
    var details by remember(g.id) { mutableStateOf(false) }
    val waiting = g.status == "cho-duyet"
    val real = g.kind == "deploy-that"

    fun call(path: String, body: JSONObject, ok: String) {
        busy = true; msg = null
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { Api(context).post(path, body) } }
            busy = false
            r.onSuccess { j ->
                val okRes = j.optBoolean("ok", true)
                msg = if (okRes) ok else j.optString("error", "Chưa được")
                if (okRes && (path.contains("huy") || body.optInt("buoc", 2) >= 2 || real)) {
                    com.drtamphuc.aiteam.os.data.PrefSync.markApproved(context, g.id)
                }
                code = ""; reload()
            }
                .onFailure { msg = it.loiViet("Chưa được") }
        }
    }

    Panel {
        // Nói thẳng việc đang xin làm (đẩy mã hay chạy bản thật), để sếp không phải đoán từ thuật ngữ
        Text(
            if (real) "Xin ĐƯA BẢN MỚI LÊN CHẠY THẬT" else "Xin lưu mã nguồn lên kho",
            style = MaterialTheme.typography.titleSmall, color = if (real) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        Text(g.project, style = MaterialTheme.typography.titleMedium)
        // Việc đã xử lý chỉ cần biết là gì và kết quả; đích và lệnh nằm trong chi tiết.
        if (waiting) Text(
            if (real) "Sau khi sếp duyệt, máy chủ sẽ chạy các lệnh triển khai và người dùng sẽ thấy bản mới ngay. Có nút quay lui nếu lỗi."
            else "Sau khi sếp duyệt (2 lần xác nhận), các commit bên dưới sẽ được đẩy lên kho ${g.remote}. Chưa duyệt thì không có gì được đẩy.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (g.note.isNotBlank()) Text(g.note.replace(Regex("^Xin ĐẨY MÃ LÊN KHO \\(git push\\)[: ]*"), "").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (g.kind == "git-push" && (waiting || details)) {
            Text("Kho đích: ${g.remote} · nhánh: ${g.branch}" + if (g.uncommitted > 0) " · ${g.uncommitted} tệp chưa commit (sẽ không được đẩy)" else "", style = MaterialTheme.typography.bodySmall)
        }
        TextButton({ details = !details }) { Text(if (details) "Ẩn chi tiết kỹ thuật" else "Xem chi tiết kỹ thuật") }
        if (details) {
            Text((g.commits + "\n\n" + g.stat + (if (g.result.isNotBlank()) "\n\n" + g.result else "")).trim(), style = MaterialTheme.typography.bodySmall, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        }
        if (waiting && g.kind == "git-push" && g.steps <= 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ call("/api/cong/duyet", JSONObject().put("id", g.id).put("buoc", 1), "Đã duyệt lần 1") }, enabled = !busy) { Text("Duyệt lần 1") }
                OutlinedButton({ call("/api/cong/huy", JSONObject().put("id", g.id), "Đã hủy") }, enabled = !busy) { Text("Hủy") }
            }
        } else if (waiting && g.kind == "git-push") {
            Text("Xác nhận lần 2: gõ lại đúng kho đích và nhánh, rồi nhập mã duyệt của sếp.", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(remote, { remote = it }, Modifier.fillMaxWidth(), label = { Text("Kho đích") }, placeholder = { Text(g.remote) }, singleLine = true)
            OutlinedTextField(branch, { branch = it }, Modifier.fillMaxWidth(), label = { Text("Nhánh") }, placeholder = { Text(g.branch) }, singleLine = true)
            CodeField(code) { code = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    { call("/api/cong/duyet", JSONObject().put("id", g.id).put("buoc", 2).put("ma", code).put("remote", remote).put("nhanh", branch), "Đã đẩy lên") },
                    enabled = !busy && code.isNotBlank(),
                ) { Text("Đẩy lên") }
                OutlinedButton({ call("/api/cong/huy", JSONObject().put("id", g.id), "Đã hủy") }, enabled = !busy) { Text("Hủy") }
            }
        } else if (waiting) {
            CodeField(code) { code = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ call("/api/cong/duyet", JSONObject().put("id", g.id).put("ma", code), "Đã chạy") }, enabled = !busy && code.isNotBlank()) { Text("Duyệt 1 chạm") }
                OutlinedButton({ call("/api/cong/huy", JSONObject().put("id", g.id), "Đã hủy") }, enabled = !busy) { Text("Hủy") }
            }
        } else {
            Text(
                when (g.status) { "xong" -> "Đã xong"; "huy" -> "Đã hủy"; "loi" -> "Bị lỗi"; else -> g.status },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (g.canRollback) {
            CodeField(code) { code = it }
            OutlinedButton(
                { call("/api/cong/quay-lui", JSONObject().put("id", g.id).put("ma", code), "Đã quay lui") },
                enabled = !busy && code.isNotBlank(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Quay lui bản trước") }
        }
        msg?.let { m ->
            Text(m, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            if (m.contains("đăng nhập")) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Button({ openWeb(ctx, "/login") }) { Text("Đăng nhập máy chủ một lần") }
            }
        }
    }
}

@Composable
private fun CodeField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text("Mã duyệt của sếp") }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
}

/** Chọn mục cần hỏi trước: cổng duyệt chờ trước, rồi việc chờ chốt; bỏ những mục sếp đã chọn "Để sau". */
internal object DuyetNoi {
    sealed interface Muc { val id: String }
    data class MucCong(val g: Gate) : Muc { override val id get() = "g" + g.id }
    data class MucViec(val j: AwaitingJob) : Muc { override val id get() = "j" + j.id }

    fun chon(gates: List<Gate>, jobs: List<AwaitingJob>, daBo: Set<String>): Muc? =
        (gates.filter { it.status == "cho-duyet" }.map { MucCong(it) } + jobs.map { MucViec(it) }).firstOrNull { it.id !in daBo }
}

internal suspend fun taiDuyetTuMayChu(context: Context): Pair<List<Gate>, List<AwaitingJob>> = withContext(Dispatchers.IO) {
    val api = Api(context)
    val a = api.getObject("/api/cong/ds").optJSONArray("ds")
    val g = (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it)?.toGate() }
    val arr = runCatching { api.getArray("/api/jobs?lite=0") }.getOrNull()
    val aw = (0 until (arr?.length() ?: 0)).mapNotNull { arr?.optJSONObject(it) }
        .filter { it.optString("status") == "await" }
        .map { AwaitingJob(it.getString("id"), com.drtamphuc.aiteam.os.ngay.LichTrung.tenViec(it.optString("command")), it.optString("report")) }
    g to aw
}

/**
 * Hộp thoại xin duyệt nổi lên ở mọi màn hình khi PAOS cần sếp duyệt, để khỏi phải chuyển sang mục Duyệt lệnh.
 * Chỉ hiện trên máy đã ghép máy chủ; ở màn Duyệt lệnh thì không hiện trùng. "Để sau" ẩn mục đó tới lần mở app kế.
 */
@Composable
internal fun DuyetNoiHop(
    dangODuyet: Boolean,
    chuan: Boolean = com.drtamphuc.aiteam.os.Edition.chuan(LocalContext.current),
    /** Nguồn dữ liệu (thay được trong test); mặc định hỏi máy chủ đã ghép. */
    tai: suspend (Context) -> Pair<List<Gate>, List<AwaitingJob>> = ::taiDuyetTuMayChu,
    /** Ô ghi chú chỉ đạo; test tắt vì ô nhập trong hộp thoại làm Robolectric không bao giờ rảnh. */
    coGhiChu: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (chuan) return
    var gates by remember { mutableStateOf<List<Gate>>(emptyList()) }
    var jobs by remember { mutableStateOf<List<AwaitingJob>>(emptyList()) }
    var daBo by remember { mutableStateOf(setOf<String>()) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        while (true) {
            runCatching { tai(context) }.onSuccess { (g, aw) -> gates = g; jobs = aw }
            delay(20_000)
        }
    }
    if (dangODuyet) return
    val muc = DuyetNoi.chon(gates, jobs, daBo) ?: return
    // Nút Duyệt/Huỷ đặt ở hàng nút của hộp thoại, luôn thấy kể cả khi nội dung dài phải cuộn (trước đây nằm cuối vùng cuộn, sếp chỉ thấy "Để sau").
    var note by remember(muc.id) { mutableStateOf("") }
    var dangGui by remember(muc.id) { mutableStateOf(false) }
    var loi by remember(muc.id) { mutableStateOf<String?>(null) }
    fun gui(aj: AwaitingJob, ok: Boolean) = scope.launch {
        dangGui = true; loi = null
        val r = withContext(Dispatchers.IO) { runCatching { Api(context).post("/api/jobs/approve", JSONObject().put("id", aj.id).put("ok", ok).put("note", note)) } }
        dangGui = false
        if (r.isSuccess) { jobs = jobs.filterNot { it.id == aj.id }; tick++ } else loi = "Chưa gửi được tới máy chủ. Sếp thử lại."
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { daBo = daBo + muc.id },
        title = { Text("PAOS xin sếp duyệt") },
        text = {
            androidx.compose.foundation.layout.Column(
                Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (muc) {
                    is DuyetNoi.MucCong -> GateCard(muc.g) { tick++ }
                    is DuyetNoi.MucViec -> {
                        val aj = muc.j
                        Text(aj.command.lineSequence().firstOrNull().orEmpty().take(160), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        if (aj.report.isNotBlank()) MarkdownText(aj.report.take(900))
                        if (coGhiChu) OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Ghi chú chỉ đạo thêm (tuỳ chọn)") })
                    }
                }
                loi?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (muc is DuyetNoi.MucViec) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ gui(muc.j, false) }, enabled = !dangGui) { Text("Huỷ bỏ", color = MaterialTheme.colorScheme.error) }
                Button({ gui(muc.j, true) }, enabled = !dangGui) { Text("Duyệt") }
            }
        },
        dismissButton = { TextButton({ daBo = daBo + muc.id }) { Text("Để sau") } },
    )
}
