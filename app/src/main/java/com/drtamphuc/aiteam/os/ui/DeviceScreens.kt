package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import com.drtamphuc.aiteam.os.ai.LuongXuLy
import kotlin.coroutines.resume
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.NotifListener
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.device.Hardware
import com.drtamphuc.aiteam.os.record.RecorderService
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Đồng hồ ghi âm trong khung nhỏ cố định: chữ số đều độ rộng nên nhảy giây không làm xô lệch xung quanh. */
@Composable
fun KhungGio(giay: Int, lon: Boolean = false, mauChu: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified) {
    androidx.compose.material3.Surface(
        shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            if (giay >= 3600) "%d:%02d:%02d".format(giay / 3600, giay / 60 % 60, giay % 60) else clock(giay),
            Modifier.padding(horizontal = if (lon) 16.dp else 8.dp, vertical = if (lon) 6.dp else 2.dp)
                .widthIn(min = if (lon) 150.dp else 72.dp),
            style = (if (lon) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium).copy(
                fontFeatureSettings = "tnum", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            ),
            color = mauChu, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
        )
    }
}

fun clock(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RecorderScreen(repository: Repository) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val state by RecorderService.state.collectAsStateWithLifecycle()
    val ampLevel by RecorderService.level.collectAsStateWithLifecycle()
    val failure by RecorderService.failure.collectAsStateWithLifecycle()
    val recordings by remember { repository.dao.recordings() }.collectAsStateWithLifecycle(emptyList())
    var title by rememberSaveable { mutableStateOf("") }
    var meetingMode by rememberSaveable { mutableStateOf(false) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var playing by remember { mutableStateOf<Pair<String, MediaPlayer>?>(null) }
    LaunchedEffect(state != null) {
        while (state != null) {
            now = SystemClock.elapsedRealtime()
            delay(500)
        }
    }
    DisposableEffect(Unit) { onDispose { playing?.second?.release() } }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) RecorderService.start(context, title.ifBlank { if (meetingMode) "Cuộc họp" else "Ghi nhanh" })
        else RecorderService.failure.value = "Chưa được phép dùng micro."
    }

    Page("Ghi âm") {
        item {
            Panel {
                val s = state
                if (s == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.FilterChip(!meetingMode, { meetingMode = false }, label = { Text("Ghi nhanh", maxLines = 1) })
                        androidx.compose.material3.FilterChip(meetingMode, { meetingMode = true }, label = { Text("Ghi âm họp", maxLines = 1) })
                    }
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(if (meetingMode) "Tên cuộc họp" else "Tiêu đề (tuỳ chọn)") })
                    if (meetingMode) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(consent, { consent = it }, Modifier.nhan("Mọi người đã đồng ý ghi âm"))
                            Text("Mọi người trong cuộc họp đã được báo và đồng ý ghi âm.")
                        }
                    }
                    Button({
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                        val label = title.ifBlank { if (meetingMode) "Cuộc họp" else "Ghi nhanh" }
                        if (granted == PackageManager.PERMISSION_GRANTED) RecorderService.start(context, label)
                        else askMic.launch(Manifest.permission.RECORD_AUDIO)
                        consent = false
                    }, enabled = !meetingMode || consent) { Text(if (meetingMode) "Bắt đầu ghi họp" else "Bắt đầu ghi nhanh") }
                } else {
                    KhungGio(s.giay(now), lon = true)
                    LiveWaveform(ampLevel, Modifier.fillMaxWidth())
                    Text("${s.marks.size} mốc đánh dấu · tắt màn hình vẫn ghi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            RecorderService.mark(context)
                        }) { Text("Đánh dấu") }
                        Button({
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            RecorderService.stop(context)
                        }) { Text("Dừng và lưu") }
                    }
                }
                failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        items(recordings, key = { it.file }) { r ->
            val marks = remember(r.marks) {
                runCatching {
                    val arr = org.json.JSONArray(r.marks)
                    (0 until arr.length()).map { arr.optInt(it, -1) }.filter { it >= 0 }
                }.getOrDefault(emptyList())
            }
            var sua by remember { mutableStateOf(false) }
            var hoiXoa by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            if (sua) {
                var ten by remember { mutableStateOf(r.title) }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { sua = false }, title = { Text("Đổi tên bản ghi") },
                    text = { OutlinedTextField(ten, { ten = it }, singleLine = true) },
                    confirmButton = { TextButton({ scope.launch { repository.dao.put(r.copy(title = ten.trim().ifBlank { r.title })) }; sua = false }) { Text("Lưu") } },
                    dismissButton = { TextButton({ sua = false }) { Text("Huỷ") } },
                )
            }
            if (hoiXoa) androidx.compose.material3.AlertDialog(
                onDismissRequest = { hoiXoa = false }, title = { Text("Xoá bản ghi này?") },
                text = { Text("Xoá tệp ghi âm \"${r.title}\" khỏi máy, không khôi phục được. Ghi chú và tóm tắt đã tạo từ bản ghi vẫn giữ.") },
                confirmButton = { TextButton({
                    if (playing?.first == r.file) { playing?.second?.release(); playing = null }
                    scope.launch { repository.xoaGhiAm(r.file) }; hoiXoa = false
                }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } },
                dismissButton = { TextButton({ hoiXoa = false }) { Text("Huỷ") } },
            )
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton({ sua = true }) { Text("Sửa") }
                    TextButton({ hoiXoa = true }) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
                }
                Text("${SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(r.startedAt))} · ${clock(r.seconds)}")
                Text(
                    r.error ?: if (r.uploaded) "Đã gửi chép lời. Bản chữ nằm trong Ghi chú."
                    else "Đang nằm trên máy, sẽ gửi khi có mạng",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val file = repository.recordingFile(r.file)
                if (file.isFile) {
                    val isPlaying = playing?.first == r.file
                    fun startAt(sec: Int) {
                        val current = playing
                        if (current?.first == r.file) {
                            runCatching { current.second.seekTo(sec * 1000) }
                            return
                        }
                        current?.second?.release()
                        playing = runCatching {
                            r.file to MediaPlayer().apply {
                                setDataSource(file.absolutePath)
                                prepare()
                                if (sec > 0) seekTo(sec * 1000)
                                start()
                                setOnCompletionListener { playing = null; it.release() }
                            }
                        }.getOrNull()
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton({
                            if (isPlaying) { playing?.second?.release(); playing = null } else startAt(0)
                        }) { Text(if (isPlaying) "Dừng nghe" else "Nghe lại") }
                    }
                    if (marks.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            marks.forEach { sec ->
                                androidx.compose.material3.AssistChip(
                                    onClick = { startAt(sec) },
                                    label = { Text("Mốc ${clock(sec)}") },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val THERMAL = listOf("Mát", "Hơi ấm", "Ấm", "Nóng", "Rất nóng", "Nguy cấp", "Sắp tắt máy")

/** CPU, GPU, RAM, bộ nhớ, pin, nhiệt và cảm biến, đọc trực tiếp từ Android. */
@Composable
fun DeviceScreen() {
    val context = LocalContext.current
    var device by remember { mutableStateOf(Hardware.snapshot(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(device.profile.liveRefreshMs)
            device = Hardware.snapshot(context)
        }
    }
    val gpu by produceState("…") { value = withContext(Dispatchers.Default) { Hardware.gpu() } }
    val sensors = remember { Hardware.sensors(context) }
    var watching by remember { mutableStateOf<Sensor?>(null) }
    val reading by remember(watching) { watching?.let { Hardware.readings(context, it) } ?: emptyFlow() }
        .collectAsStateWithLifecycle("…")

    Page("Thiết bị") {
        item {
            Panel {
                Text(device.profile.tier.label, style = MaterialTheme.typography.titleMedium)
                Text(device.profile.modelHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Meter("RAM", "trống ${size(device.freeRam)} / ${size(device.totalRam)}", 1f - device.freeRam.toFloat() / device.totalRam.coerceAtLeast(1))
                Meter("Bộ nhớ", "trống ${size(device.freeStorage)} / ${size(device.totalStorage)}", 1f - device.freeStorage.toFloat() / device.totalStorage.coerceAtLeast(1))
                Text(
                    "Pin ${device.batteryText}, ${"%.0f".format(device.batteryTemp)} °C, máy ${THERMAL.getOrElse(device.thermal) { "không rõ" }.lowercase()}" +
                        (if (device.charging) ", đang sạc" else "") + (if (device.powerSave) ", tiết kiệm pin" else ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item { LocalAiPanel() }
        item {
            Panel {
                Fold("Vi xử lý và đồ hoạ", "${Hardware.cores} nhân, ${Hardware.chip}") {
                    Text("Kiến trúc: ${Hardware.abi}", style = MaterialTheme.typography.bodySmall)
                    Text("GPU: $gpu", style = MaterialTheme.typography.bodySmall)
                    if (device.coreMhz.isNotEmpty()) Text("Xung từng nhân (MHz): ${device.coreMhz.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                    Text("Số liệu làm mới mỗi ${device.profile.liveRefreshMs / 1000.0} giây, tự giãn khi máy nóng hoặc pin yếu.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Fold("Cảm biến", "${sensors.size} cảm biến. Mở để xem số đo trực tiếp") {
                    sensors.forEach { sn ->
                        Row(
                            Modifier.fillMaxWidth().clickable { watching = if (watching == sn) null else sn }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(sn.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (watching == sn) Text(reading, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Meter(label: String, value: String, used: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(progress = { used.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
    }
}

/** Thông báo mạng xã hội máy đã gom (chỉ đọc, không trả lời thay). Xem được khi mất mạng. */
/** Nhận chữ ngay trên máy bằng ML Kit: ảnh không rời điện thoại, không cần mạng. */
@Composable
fun ScanScreen(repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    /** Kết quả đến từ đâu (trên máy / máy chủ đọc lại và vì sao). */
    var nguon by rememberSaveable { mutableStateOf<String?>(null) }
    val shot = remember {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(context.cacheDir, "scan").apply { mkdirs() }.let { File(it, "scan.jpg") })
    }

    fun recognize(uri: Uri) {
        busy = true
        message = null
        nguon = null
        scope.launch {
            runCatching {
                // Đảm bảo MlKitContext luôn đã khởi tạo trước khi gọi getClient, và giải mã ảnh trên luồng IO
                runCatching { com.google.mlkit.common.sdkinternal.MlKitContext.zza(context.applicationContext) }
                val (image, thumb) = withContext(Dispatchers.IO) { scaledImageWithThumb(context, uri) }
                preview = thumb
                var chuLich = ""
                val (chuMay, tinCayMay) = kotlinx.coroutines.suspendCancellableCoroutine<Pair<String, Float?>> { cont ->
                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    cont.invokeOnCancellation { runCatching { recognizer.close() } }
                    recognizer.process(image)
                        .addOnSuccessListener { res ->
                            runCatching { recognizer.close() }
                            val dong = res.textBlocks.flatMap { it.lines }.map { it.text to runCatching { it.confidence }.getOrNull() }
                            chuLich = com.drtamphuc.aiteam.os.hoc.LichTruong.xepDong(res.textBlocks.flatMap { it.lines }.mapNotNull { l ->
                                l.boundingBox?.let { com.drtamphuc.aiteam.os.hoc.LichTruong.Dong(l.text, it.left, it.top, it.bottom) }
                            })
                            if (cont.isActive) cont.resume(res.text to com.drtamphuc.aiteam.os.ai.LuongXuLy.tinCay(dong))
                        }
                        .addOnFailureListener { err ->
                            runCatching { recognizer.close() }
                            if (cont.isActive) cont.cancel(err)
                        }
                }
                // Tự chọn luồng: ML Kit trên máy (tức thì) -> nếu tiếng Việt mất dấu / tin cậy thấp:
                // thử Gemma 4 E2B Vision trên máy (0 token, offline) -> nếu không ổn hoặc chưa cài thì nhờ máy chủ AI Team (Tesseract).
                // Ảnh lịch One Uni: giữ chữ xếp theo hàng, đọc xong ngay trên máy, không gửi lịch của người dùng lên máy chủ.
                val laLich = com.drtamphuc.aiteam.os.hoc.LichTruong.doc(listOf(chuLich), java.time.LocalDate.now()).isNotEmpty()
                var kq = LuongXuLy.KetQuaOcr(if (laLich) chuLich else chuMay, LuongXuLy.Nguon.MAY, tinCayMay)
                val lyDo = if (laLich) null else LuongXuLy.lyDoCanMayChu(chuMay, tinCayMay)
                if (lyDo != null) {
                    val imgBytes = withContext(Dispatchers.IO) { anhGuiMayChu(thumb, image.rotationDegrees) }
                    var gemmaOk = false
                    if (com.drtamphuc.aiteam.os.ai.ModelPack.installed(context, com.drtamphuc.aiteam.os.ai.ModelPack.PRO)) {
                        nguon = "Đang đọc chữ tiếng Việt trên máy bằng PAOS Brain Pro…"
                        val gRes = kotlinx.coroutines.withTimeoutOrNull(25_000L) {
                            runCatching { com.drtamphuc.aiteam.os.ai.LocalAi.ocrGemmaVision(context, imgBytes) }.getOrNull()
                        }
                        if (gRes != null && gRes.first.isNotBlank() && !LuongXuLy.matDauTiengViet(gRes.first)) {
                            kq = LuongXuLy.KetQuaOcr(gRes.first, LuongXuLy.Nguon.MAY, 0.90f)
                            nguon = "Đọc ngay trên máy, ảnh không gửi đi đâu."
                            gemmaOk = true
                        }
                    }
                    if (!gemmaOk && com.drtamphuc.aiteam.WidgetApiClient.canCall(context)) {
                        nguon = "Đang gửi ảnh nhờ AI Team đọc lại vì $lyDo…"
                        val chu = withContext(Dispatchers.IO) {
                            runCatching { com.drtamphuc.aiteam.os.data.Api(context).postBytes("/api/ocr-anh", imgBytes) }.getOrNull()
                        }
                        if (chu != null) kq = LuongXuLy.chon(kq, LuongXuLy.KetQuaOcr(chu.optString("text"), LuongXuLy.Nguon.MAY_CHU, chu.optDouble("tinCay", 0.0).toFloat()))
                        nguon = if (kq.nguon == LuongXuLy.Nguon.MAY_CHU) kq.nhan(lyDo)
                        else "Đã nhờ AI Team đọc lại nhưng " + (if (chu == null) "chưa được" else "không rõ hơn") + ", đây là bản đọc trên máy. Xem lại các chữ có dấu nhé."
                    } else if (!gemmaOk) {
                        nguon = kq.nhan() + " Muốn đọc dấu tiếng Việt chuẩn hơn, cài PAOS Brain Pro ở Bộ não trên máy."
                    }
                } else nguon = kq.nhan()
                text = kq.text
                if (kq.text.isBlank()) message = "Không thấy chữ trong ảnh."
            }.onFailure { err ->
                com.drtamphuc.aiteam.os.Report.send(context, "quet-chu", err)
                message = "Không đọc được chữ từ ảnh (${err.message ?: err.javaClass.simpleName})."
            }
            busy = false
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) recognize(shot) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { recognize(it) } }

    // Tự động chạy đối chiếu thực tế 3 bộ OCR (ML Kit vs Gemma 4 E2B Vision vs Máy chủ) nếu có tệp kiểm thử ocr_bench.png
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val testDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "PersonalAIOS/Tests")
        val benchImg = File(testDir, "ocr_bench.png")
        if (benchImg.isFile && benchImg.length() > 1000L) {
            busy = true
            nguon = "Đang đo thực tế 3 bộ OCR (ML Kit · Gemma 4 E2B · Máy chủ)…"
            val outJson = org.json.JSONObject()
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.fromFile(benchImg)
                    runCatching { com.google.mlkit.common.sdkinternal.MlKitContext.zza(context.applicationContext) }
                    val (image, thumb) = scaledImageWithThumb(context, uri)
                    val imgBytes = anhGuiMayChu(thumb, image.rotationDegrees)
                    // 1) ML Kit
                    val t1 = System.currentTimeMillis()
                    val mlText = kotlinx.coroutines.suspendCancellableCoroutine<String> { cont ->
                        val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                        rec.process(image)
                            .addOnSuccessListener { r -> runCatching { rec.close() }; if (cont.isActive) cont.resume(r.text) }
                            .addOnFailureListener { e -> runCatching { rec.close() }; if (cont.isActive) cont.resume("ERR:${e.message}") }
                    }
                    outJson.put("mlkit_ms", System.currentTimeMillis() - t1)
                    outJson.put("mlkit_mat_dau", LuongXuLy.matDauTiengViet(mlText))
                    outJson.put("mlkit_len", mlText.length)
                    outJson.put("mlkit_sample", mlText.take(300))
                    // 2) Gemma 4 E2B Vision
                    val t2 = System.currentTimeMillis()
                    val gOut = runCatching {
                        kotlinx.coroutines.withTimeout(35_000L) { com.drtamphuc.aiteam.os.ai.LocalAi.ocrGemmaVision(context, imgBytes) }
                    }
                    outJson.put("gemma_ms", System.currentTimeMillis() - t2)
                    outJson.put("gemma_ok", gOut.isSuccess)
                    outJson.put("gemma_err", gOut.exceptionOrNull()?.message ?: "")
                    val gTxt = gOut.getOrNull()?.first.orEmpty()
                    outJson.put("gemma_mat_dau", LuongXuLy.matDauTiengViet(gTxt))
                    outJson.put("gemma_len", gTxt.length)
                    outJson.put("gemma_sample", gTxt.take(300))
                    // 3) Server Tesseract
                    val t3 = System.currentTimeMillis()
                    val sRes = runCatching { com.drtamphuc.aiteam.os.data.Api(context).postBytes("/api/ocr-anh", imgBytes) }.getOrNull()
                    val sTxt = sRes?.optString("text").orEmpty()
                    outJson.put("server_ms", System.currentTimeMillis() - t3)
                    outJson.put("server_ok", sRes != null && sTxt.isNotBlank())
                    outJson.put("server_tin_cay", sRes?.optDouble("tinCay", 0.0) ?: 0.0)
                    outJson.put("server_len", sTxt.length)
                    outJson.put("server_sample", sTxt.take(300))
                    File(testDir, "ocr_bench_result.json").writeText(outJson.toString(2))
                    benchImg.delete()
                }.onFailure {
                    outJson.put("fatal", it.message ?: it.javaClass.simpleName)
                    File(testDir, "ocr_bench_result.json").writeText(outJson.toString(2))
                    benchImg.delete()
                }
            }
            text = outJson.optString("gemma_sample").ifBlank { outJson.optString("server_sample") }
            nguon = "Đo xong 3 bộ OCR: MLKit=${outJson.optLong("mlkit_ms")}ms · Gemma4=${outJson.optLong("gemma_ms")}ms (${outJson.optBoolean("gemma_ok")}) · Server=${outJson.optLong("server_ms")}ms"
            busy = false
        }
    }

    Page("Quét chữ") {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    { runCatching { camera.launch(shot) }.onFailure { message = "Không mở được máy ảnh: ${it.loiViet()}" } },
                    modifier = Modifier.weight(1f),
                ) { Text("Chụp tài liệu") }
                OutlinedButton(
                    { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f),
                ) { Text("Chọn ảnh") }
            }
        }
        if (!busy && text.isBlank() && preview == null) item {
            Panel {
                Text("Chụp gì cũng thành chữ", style = MaterialTheme.typography.titleSmall)
                Text("Bảng trong lớp, trang sách, slide, thời khoá biểu, giấy thông báo. Đọc xong bạn sửa được, lưu thành ghi chú hoặc nhờ PAOS tóm tắt. Ảnh lịch học thì lưu thẳng vào thời khoá biểu.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Mẹo: chụp thẳng góc, đủ sáng, chữ chiếm gần hết khung.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        nguon?.let { item { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        preview?.let { bmp ->
            item {
                Panel {
                    androidx.compose.foundation.Image(
                        bmp.asImageBitmap(),
                        "Ảnh vừa quét",
                        Modifier.fillMaxWidth().heightIn(max = 220.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    )
                }
            }
        }
        if (text.isNotBlank()) {
            item("tkb") {
                val so = remember(text) { com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.doc(text).buoi.size }
                var moTkb by remember { mutableStateOf(false) }
                if (so > 0) OutlinedButton({ moTkb = true }, Modifier.fillMaxWidth()) { Text("Đưa vào thời khoá biểu ($so buổi)") }
                if (moTkb) ThoiKhoaBieuDialog(text) { moTkb = false }
                val truong = remember(text) { com.drtamphuc.aiteam.os.hoc.LichTruong.let { it.nan(it.doc(listOf(text), java.time.LocalDate.now()), it.tai(context)) } }
                if (truong.isNotEmpty()) Panel {
                    Text("Lịch đọc được, kiểm tra trước khi nhận", style = MaterialTheme.typography.titleSmall)
                    truong.forEach { m ->
                        Text("${com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.tenThu(m.ngay.dayOfWeek.value)} ${m.ngay.dayOfMonth}/${m.ngay.monthValue} · ${m.buoi().gio()} · ${if (m.nghi) "Nghỉ: " else if (m.thi) "Thi " else ""}${m.mon} · ${m.noi.ifBlank { "chưa rõ phòng" }}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (truong.isNotEmpty()) Button({
                    com.drtamphuc.aiteam.os.hoc.LichTruong.nhap(context, truong); lamMoiLich(); go(Screen.HIU)
                }, Modifier.fillMaxWidth()) { Text("Nhận ${truong.size} ca từ lịch One Uni") }
            }
            // Nút đứng trước chữ: tài liệu dài không phải cuộn hết mới lưu được.
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({
                        val note = "# Tài liệu quét\n\n$text"
                        text = ""
                        preview = null
                        scope.launch {
                            repository.saveNote(null, note)
                            SyncWorker.soon(context)
                            go(Screen.NOTES)
                        }
                    }, modifier = Modifier.weight(1f)) { Text("Lưu Ghi chú") }
                    OutlinedButton({
                        Handoff.text = "Tóm tắt và rút ra việc cần làm từ đoạn này:\n\n$text"; Handoff.tuGui = true
                        text = ""
                        preview = null
                        go(Screen.ASSISTANT)
                    }, modifier = Modifier.weight(1f)) { Text("Nhờ PAOS tóm tắt") }
                }
            }
            item { OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 200.dp), label = { Text("Nội dung đã nhận dạng") }) }
        }
    }
}

/** Ảnh gửi máy chủ đọc lại: xoay đúng chiều, cạnh dài ≤ 2400 px, JPEG (Tesseract không tự xoay ảnh). */
private fun anhGuiMayChu(bmp: android.graphics.Bitmap, xoay: Int): ByteArray {
    val tiLe = minOf(1f, 2400f / maxOf(bmp.width, bmp.height))
    val m = android.graphics.Matrix().apply { postScale(tiLe, tiLe); postRotate(xoay.toFloat()) }
    val ra = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    return java.io.ByteArrayOutputStream().use { o -> ra.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, o); if (ra !== bmp) ra.recycle(); o.toByteArray() }
}

/** Đọc ảnh đã thu nhỏ (cạnh dài tối đa ~2400 px) và đúng chiều xoay EXIF, kèm ảnh xem trước gọn nhẹ. */
private fun scaledImageWithThumb(context: android.content.Context, uri: Uri): Pair<InputImage, android.graphics.Bitmap> {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 2400) sample *= 2
    val bmp = context.contentResolver.openInputStream(uri)!!.use {
        android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: throw java.io.IOException("Ảnh hỏng hoặc không hỗ trợ")
    val rotation = runCatching {
        context.contentResolver.openInputStream(uri)!!.use {
            when (androidx.exifinterface.media.ExifInterface(it).getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, 1)) {
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }
    }.getOrDefault(0)
    return InputImage.fromBitmap(bmp, rotation) to bmp
}
