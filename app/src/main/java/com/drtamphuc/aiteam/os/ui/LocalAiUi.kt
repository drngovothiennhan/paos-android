package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.os.ai.LocalAi
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.ai.ModelDownloads
import com.drtamphuc.aiteam.os.Report
import android.widget.Toast
import com.drtamphuc.aiteam.os.ai.SystemAi
import com.drtamphuc.aiteam.os.device.Hardware
import com.drtamphuc.aiteam.os.ai.ModelBench
import kotlinx.coroutines.sync.withLock
import androidx.compose.material3.OutlinedTextField
import kotlinx.coroutines.launch

fun SystemAi.Status.label() = when (this) {
    SystemAi.Status.AVAILABLE -> "Sẵn sàng, không cần tải"
    SystemAi.Status.DOWNLOADING -> "Android đang tải Gemini Nano"
    SystemAi.Status.DOWNLOADABLE -> "Máy hỗ trợ, Android chưa tải Gemini Nano"
    SystemAi.Status.UNAVAILABLE -> "Máy này không có Gemini Nano"
}


/**
 * AI trên máy: chỉ hai lựa chọn, PAOS Brain lite và PAOS Brain Pro. Bộ định tuyến là một phần của app (tự tải ngầm) nên không hiện ở đây;
 * phần đo và phân luồng chỉ có ở bản Pro.
 */
@Composable
fun LocalAiPanel() {
    val context = LocalContext.current
    val gate = remember { Hardware.aiGate(context) }
    val lite = remember { Hardware.liteGate(context) }
    Panel {
        Text("AI trên máy", style = MaterialTheme.typography.titleMedium)
        Text("Không bắt buộc. Khi mất mạng hoặc không AI nào khác trả lời được, PAOS dùng AI này để trả lời tiếp. PAOS tự chọn bản hợp câu hỏi và tự cập nhật.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Máy đã có PAOS A.I. thì chỉ còn một bộ não; bản nhỏ cũ (nếu còn) chỉ để lại lối dọn.
        var conBanCu by remember { mutableStateOf(ModelPack.installed(context, ModelPack.BRAIN)) }
        val motNao = remember { ModelPack.laAI(context) }
        if (!motNao) PackRow(ModelPack.BRAIN, lite.ok, lite.reason)
        PackRow(ModelPack.PRO, gate.ok, gate.reason)
        if (motNao && conBanCu) Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Máy còn giữ bản nhỏ cũ, PAOS không dùng tới nữa.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton({
                if (LocalAi.dangGiu(ModelPack.BRAIN)) LocalAi.release()
                ModelPack.delete(context, ModelPack.BRAIN); ModelDownloads.markRemoved(context, ModelPack.BRAIN); conBanCu = false
            }) { Text("Xoá, lấy lại " + ModelDownloads.mb(ModelPack.BRAIN.modelBytes)) }
        }
        if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) Fold("Nâng cao", "Nạp sẵn, phân luồng, đo mô hình") {
            var napSan by remember { mutableStateOf(LocalAi.napSanBat(context)) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Nạp sẵn AI khi mở app", style = MaterialTheme.typography.bodyLarge)
                    Text("Trả lời nhanh hơn. Tốn khoảng 1 GB RAM khi app đang mở, thêm khoảng 3 GB khi dùng cả PAOS Brain Pro. Rời app lâu, PAOS tự trả lại bộ nhớ.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(napSan, { napSan = it; LocalAi.datNapSan(context, it) }, Modifier.nhan("Nạp sẵn AI"))
            }
            // Bảng phân luồng: một nguồn duy nhất ai/PhanLuong.kt.
            com.drtamphuc.aiteam.os.ai.PhanLuong.Noi.entries.forEach { noi ->
                Text(noi.nhan, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                com.drtamphuc.aiteam.os.ai.PhanLuong.BANG.filter { it.noi == noi }.forEach { v ->
                    Text("• " + v.ten + ": " + (if (noi == com.drtamphuc.aiteam.os.ai.PhanLuong.Noi.MAY_AO) v.mayAo else v.trenMay) +
                        (if (noi == com.drtamphuc.aiteam.os.ai.PhanLuong.Noi.MAY_TRUOC) ". Nhờ máy ảo: " + v.mayAo else ""), style = MaterialTheme.typography.bodySmall)
                }
            }
            RoutingLab()
            FeatureAuditLab()
        }
    }
}

/** Audit thực tế 14 kịch bản vòng lặp tính năng AI trên máy (Ghi chú, Việc, Lịch, Văn phòng, Tri thức, An toàn). */
@Composable
private fun FeatureAuditLab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var ketQua by remember { mutableStateOf<String?>(null) }
    val brainSanSang = remember { ModelPack.installed(context, ModelPack.BRAIN) || ModelPack.installed(context, ModelPack.PRO) }

    Fold("Kiểm nghiệm vòng lặp 14 tính năng AI trên máy", if (brainSanSang) "Đo hiệu quả thực thi công cụ thực tế" else "Cài PAOS Brain lite hoặc Pro để chạy") {
        Text(
            "Chạy trọn vòng 14 kịch bản thực tế (Ghi chú, Tìm ghi chú, Thêm/Xem/Xong việc, Lịch, Tính toán, Tạo Word/Excel, Soạn nháp an toàn, Tra tri thức, Chống gọi nhầm) thay vì chỉ đo tốc độ.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = {
                running = true; ketQua = "Đang chạy kiểm nghiệm 14 kịch bản thực tế…"
                scope.launch {
                    val want = if (ModelPack.installed(context, ModelPack.BRAIN) && !ModelPack.laAI(context)) ModelPack.BRAIN else ModelPack.PRO
                    val repo = com.drtamphuc.aiteam.os.data.Repository(context.applicationContext)
                    val bc = runCatching {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            com.drtamphuc.aiteam.os.ai.AuditAiLocal.chayTrenMayThat(context.applicationContext, repo, want)
                        }
                    }
                    ketQua = bc.fold(
                        onSuccess = { it.baoCaoMarkdown() },
                        onFailure = { "Chưa chạy được audit: ${it.loiViet()}" },
                    )
                    running = false
                }
            },
            enabled = !running && brainSanSang,
        ) { Text(if (running) "Đang kiểm nghiệm…" else "Chạy Audit 14 tính năng") }
        ketQua?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PackRow(pack: ModelPack, allowed: Boolean, lyDo: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var askMobile by remember { mutableStateOf(false) }
    var dangHoi by remember { mutableStateOf(false) } // đang hỏi máy chủ: phải hiện ngay khi bấm, không im lặng vài giây
    var trial by remember { mutableStateOf<String?>(null) }
    val states by ModelDownloads.state.collectAsStateWithLifecycle()
    val st = states[pack] ?: ModelDownloads.State.Idle
    val installed = remember(refresh, st) { ModelPack.installed(context, pack) }
    val size = ModelDownloads.mb(pack.modelBytes)

    fun begin() {
        if (dangHoi) return
        askMobile = false
        dangHoi = true
        scope.launch {
            val p = ModelDownloads.probe(context, pack)
            dangHoi = false
            when (p) {
                is ModelDownloads.Probe.Ready ->
                    if (ModelDownloads.onWifi(context)) ModelDownloads.start(context, pack, false) else askMobile = true
                ModelDownloads.Probe.NeedLogin -> ModelDownloads.cancel(context, pack).also {
                    Toast.makeText(context, "Cần đăng nhập trước khi tải", Toast.LENGTH_LONG).show()
                }
                is ModelDownloads.Probe.Problem -> Toast.makeText(context, p.text, Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(ModelPack.tenBan(context, pack), style = MaterialTheme.typography.titleSmall)
        Text("${pack.note} $size.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Đang tải / hỏi dữ liệu di động phải hiện trước "Đã cài": khi cập nhật gói đã cài, các trạng thái này từng bị che, bấm Cập nhật như không chạy.
        val busy = dangHoi || st is ModelDownloads.State.Checking || st is ModelDownloads.State.Running || st is ModelDownloads.State.NeedNetwork || askMobile
        when {
            installed && !busy -> {
                Text("Đã cài vào máy và kiểm tra toàn vẹn.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                (st as? ModelDownloads.State.Failed)?.let { Text("Cập nhật chưa xong: ${it.text}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (ModelPack.updateAvailable(context, pack)) {
                    Text("Có bản mới${if (pack.catVer > 0) " (v${pack.catVer})" else ""}: ${pack.catNote.take(160).ifBlank { "AI local đã được huấn luyện thêm" }}", style = MaterialTheme.typography.bodySmall)
                    Button(::begin, enabled = allowed) { Text("Cập nhật ($size)") }
                }
                trial?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({
                        trial = "Đang nạp mô hình và chạy thử…"
                        scope.launch {
                            val t0 = System.currentTimeMillis()
                            trial = runCatching {
                                val router = pack == ModelPack.PAOS
                                val q = if (router) "Viết mã Python tính tổng hai số." else "Thủ đô của Việt Nam là gì? Chỉ ghi tên thành phố."
                                val sys = if (router) ModelBench.DEFAULT_SYSTEM else "Trả lời ngắn gọn bằng tiếng Việt."
                                val out = ModelBench.ask(context, ModelBench.Eng(pack.id, pack.label, pack), sys, q)
                                val result = if (router) ModelBench.ketQuaThuDinhTuyen(out)
                                    else out.take(160).ifBlank { "Chưa nhận được câu trả lời" }
                                "${LocalAi.backend ?: "Trên máy"} · ${(System.currentTimeMillis() - t0) / 1000} giây · $result"
                            }.getOrElse { Report.send(context, "chay-thu-${pack.id}", it); "Chưa chạy được: ${it.loiViet()}" }
                        }
                    }) { Text("Chạy thử") }
                    TextButton({
                        if (LocalAi.dangGiu(pack)) LocalAi.release()
                        ModelPack.delete(context, pack)
                        ModelDownloads.markRemoved(context, pack)
                        trial = null
                        refresh++
                    }) { Text("Xoá khỏi máy") }
                }
            }
            dangHoi || st is ModelDownloads.State.Checking -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Đang kết nối máy chủ…", style = MaterialTheme.typography.bodySmall)
            }
            st is ModelDownloads.State.Running -> {
                when (st.step) {
                    "tai" -> {
                        LinearProgressIndicator(progress = { if (st.total > 0) st.done.toFloat() / st.total else 0f }, modifier = Modifier.fillMaxWidth())
                        Text("Đang tải ${if (st.total > 0) st.done * 100 / st.total else 0}%: ${ModelDownloads.mb(st.done)} / ${ModelDownloads.mb(st.total)}" + (if (st.bytesGiay > 0) " · ${ModelDownloads.mb(st.bytesGiay)}/giây" else ""))
                    }
                    "bung" -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Đã tải xong, đang cài vào máy…") }
                    "kiem" -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Đang cài: kiểm tra toàn vẹn (SHA-256)…") }
                    else -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Mạng chập chờn, đang thử lại (đã có ${ModelDownloads.mb(st.done)})…") }
                }
                Text("Có thể dùng app khác trong lúc tải; nếu đóng app, lần mở sau tải tiếp.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton({ ModelDownloads.cancel(context, pack) }) { Text("Dừng tải (giữ phần đã tải)") }
            }
            st is ModelDownloads.State.NeedNetwork || askMobile -> {
                Text(
                    (st as? ModelDownloads.State.NeedNetwork)?.text ?: "Máy đang dùng dữ liệu di động. Gói nặng $size.${if (installed) " Bản đang dùng vẫn chạy trong lúc tải." else ""}",
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button({ askMobile = false; ModelDownloads.start(context, pack, true) }) { Text("Tải bằng dữ liệu di động") }
                    TextButton({ askMobile = false; ModelDownloads.cancel(context, pack) }) { Text("Huỷ") }
                }
            }
            else -> {
                val failed = st as? ModelDownloads.State.Failed
                if (!allowed) { Text(lyDo + ".", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); return@Column }
                failed?.let { Text(it.text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val label = if (failed != null) "Tải lại ($size)" else "Tải về máy ($size)"
                    if (pack == ModelPack.PRO) OutlinedButton(::begin, enabled = allowed) { Text(label) }
                    else Button(::begin, enabled = allowed) { Text(label) }
                    if (failed?.login == true) TextButton({ openWeb(context, "/login") }) { Text("Đăng nhập") }
                }
            }
        }
    }
}


/** Thử định tuyến và bộ test chung cho các mô hình trên máy (kết quả gửi về máy chủ để cải tiến). */
@Composable
private fun RoutingLab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    val engines by produceState<List<ModelBench.Eng>>(emptyList(), refresh) { value = ModelBench.engines(context) }
    var sel by remember { mutableStateOf<String?>(null) }
    var q by remember { mutableStateOf("") }
    var out by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<String?>(null) }
    val cur = engines.firstOrNull { it.key == sel } ?: engines.firstOrNull { it.pack == ModelPack.PAOS } ?: engines.firstOrNull()

    fun runSet(list: List<ModelBench.Eng>) {
        if (busy != null) return
        busy = "Đang chuẩn bị bộ test…" // bật ngay khi bấm: nút thứ hai không lọt vào được
        scope.launch {
            report = null
            val results = mutableListOf<ModelBench.Result>()
            try {
                val items = runCatching { ModelBench.loadSet(context) }.getOrElse { busy = null; report = "Chưa tải được bộ câu test: ${it.loiViet()}"; return@launch }
                for (e in list) {
                    busy = "${e.ten}: 0/${items.size}"
                    results += ModelBench.run(context, e, items) { i, n -> busy = "${e.ten}: $i/$n" }
                }
                busy = if (com.drtamphuc.aiteam.os.Edition.chuan(context)) "Đang lưu kết quả…" else "Đang gửi kết quả…"
                val sent = ModelBench.save(context, results)
                report = results.joinToString("\n\n") { ModelBench.report(it) } +
                    if (sent) "\n\nĐã gửi kết quả về máy chủ để cải tiến." else if (com.drtamphuc.aiteam.os.Edition.chuan(context)) "\n\nĐã lưu kết quả trong máy (thư mục PersonalAIOS/Tests)." else "\n\nChưa gửi được về máy chủ (đã lưu trên máy)."
            } catch (t: Throwable) {
                Report.send(context, "bo-test-ai", t); report = "Lỗi khi chạy bộ test: ${t.message}"
            } finally { busy = null }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Thử định tuyến & bộ test", style = MaterialTheme.typography.titleSmall)
        Text(
            "Chọn mô hình, gõ một lệnh để xem nó chọn trợ lý nào, hoặc chạy bộ câu test chung. Kết quả gửi về máy chủ để so sánh các mô hình và cải tiến huấn luyện.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (engines.isEmpty()) {
            Text("Chưa có mô hình nào sẵn sàng. Tải một gói ở trên trước.", style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        engines.forEach { e ->
            val on = e.key == cur?.key
            if (on) Button({ sel = e.key }, enabled = busy == null) { ChuHinh("● ${e.ten}") }
            else OutlinedButton({ sel = e.key }, enabled = busy == null) { Text(e.ten) }
        }
        Text("Bộ câu test", style = MaterialTheme.typography.labelLarge)
        ModelBench.TestSet.entries.forEach { ts ->
            val on = ModelBench.set == ts
            if (on) Button({ ModelBench.set = ts; refresh++ }, enabled = busy == null) { ChuHinh("● ${ts.label}") }
            else OutlinedButton({ ModelBench.set = ts; refresh++ }, enabled = busy == null) { Text(ts.label) }
        }
        Text("PAOS Brain lite chạy CPU ổn định; PAOS Brain Pro thử GPU trên máy đạt chuẩn và tự chuyển CPU nếu GPU lỗi.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(q, { q = it }, label = { Text("Gõ một lệnh để thử") }, modifier = Modifier.fillMaxWidth(), enabled = busy == null)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                val e = cur ?: return@Button
                if (busy != null) return@Button
                busy = "Đang chạy ${e.ten}…"; out = null
                scope.launch {
                    val t0 = System.currentTimeMillis()
                    out = runCatching {
                        val raw = ModelBench.ask(context, e, if (e.pack == ModelPack.PAOS) ModelBench.DEFAULT_SYSTEM else ModelBench.LONG_SYSTEM, q.trim())
                        "Nhãn: ${ModelBench.predict(raw)} · ${System.currentTimeMillis() - t0} ms · ${LocalAi.backend ?: ""}\nTrả lời thô: ${raw.take(120)}"
                    }.getOrElse { Report.send(context, "thu-dinh-tuyen", it); "Lỗi: ${it.loiViet()}" }
                    busy = null
                }
            }, enabled = busy == null && q.isNotBlank()) { Text("Thử") }
        }
        out?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ cur?.let { runSet(listOf(it)) } }, enabled = busy == null) { Text("Chạy bộ test (mô hình đã chọn)") }
        }
        if (engines.size > 1) OutlinedButton({ runSet(engines) }, enabled = busy == null) { Text("So sánh tất cả ${engines.size} mô hình") }
        busy?.let {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(it, style = MaterialTheme.typography.bodySmall)
        }
        report?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
