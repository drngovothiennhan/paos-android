package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import android.annotation.SuppressLint
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.horizontalScroll
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.Report
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.Fetch
import com.drtamphuc.aiteam.os.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Đội AI, Trung tâm, Văn phòng, Studio chạy trực tiếp trong PAOS, đọc ghi chung dữ liệu với bản online.

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
private fun shortTime(ms: Long) = if (ms <= 0) "" else SimpleDateFormat("HH:mm dd/MM", Locale("vi")).format(Date(ms))

/** Tiêu đề xác thực (phiên đăng nhập + mã widget) để trình phát video, WebView dùng chung. */
private fun authHeaders(context: Context): Map<String, String> {
    val c = URL(WidgetApiClient.getOrigin(context) + "/").openConnection() as HttpURLConnection
    WidgetApiClient.auth(context, c)
    return c.requestProperties.mapValues { it.value.joinToString("; ") }
}

@Composable
private fun Loading(error: String?, loading: Boolean, retry: () -> Unit) {
    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    error?.let {
        Panel {
            Text(it, color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(retry) { Text("Thử lại") }
                if (it.contains("đăng nhập", true)) TextButton({ openWeb(LocalContextHolder.ctx!!, "/login") }) { Text("Đăng nhập") }
            }
        }
    }
}

private object LocalContextHolder { var ctx: Context? = null }

/** Tải dữ liệu từ máy chủ, có trạng thái đang tải và lỗi; [reload] tăng để tải lại. */
@Composable
private fun <T> remote(key: Any?, every: Long = 0, load: (Api) -> T): Triple<T?, String?, () -> Unit> {
    val context = LocalContext.current
    LocalContextHolder.ctx = context
    val api = remember { Api(context.applicationContext) }
    var data by remember { mutableStateOf<T?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(key, tick) {
        while (true) {
            runCatching { withContext(Dispatchers.IO) { load(api) } }.boQuaHuy()
                .onSuccess { data = it; error = null }
                .onFailure { error = it.loiViet("Không kết nối được máy chủ") }
            if (every <= 0) break
            delay(every)
        }
    }
    return Triple(data, error, { tick++ })
}

// ───────────────────────── Đội AI ─────────────────────────

private val runningJobStates = setOf("running", "working")
private val pendingJobStates = setOf("pending", "queued")
private val openJobStates = runningJobStates + pendingJobStates + setOf("await", "stale")

/** Việc nào đã xem, như hộp thư: chưa xem thì đậm, xem rồi thì thường, có kết quả mới thì đậm lại. Dùng chung sổ đã xem của mọi máy. */
internal object DaXemViec {
    private var tick by mutableIntStateOf(0)
    private fun p(c: android.content.Context) = c.applicationContext.getSharedPreferences("da_xem_viec", android.content.Context.MODE_PRIVATE)
    private fun khoa(t: ThreadRow) = "viec:${t.id}:${t.time}"
    /** Lần đầu có tính năng này: việc cũ coi như đã xem, không bắt người dùng mở lại hàng chục việc. */
    private fun moc(c: android.content.Context) = p(c).let { s -> s.getLong("moc", 0L).takeIf { it > 0 } ?: System.currentTimeMillis().also { s.edit().putLong("moc", it).apply() } }
    fun chua(c: android.content.Context, t: ThreadRow): Boolean { tick; return !t.dangMo && t.time > moc(c) && khoa(t) !in com.drtamphuc.aiteam.os.data.PrefSync.seenNotices(c) }
    fun xemHet(c: android.content.Context, ds: List<ThreadRow>) { ds.filter { chua(c, it) }.map { khoa(it) }.takeIf { it.isNotEmpty() }?.let { com.drtamphuc.aiteam.os.data.PrefSync.markSeenNotices(c, it); tick++ } }
    fun xem(c: android.content.Context, t: ThreadRow) { if (chua(c, t)) { com.drtamphuc.aiteam.os.data.PrefSync.markSeenNotices(c, listOf(khoa(t))); tick++ } }
}

internal class ThreadRow(val id: String, val title: String, val status: String, val time: Long, val count: Int, val nhan: String? = null, val troLy: Boolean = false, val buoc: String = "", val lon: Boolean = false) {
    val dangMo get() = status in openJobStates
    /** Dòng phụ khi đang làm: đang tới bước nào, chạy được bao lâu, giao từ đâu. */
    fun dongDangLam(nay: Long = System.currentTimeMillis()): String = listOf(buoc.trim().take(80), ((nay - time) / 60_000L).let { p -> if (time <= 0 || p < 0) "" else if (p < 1) "vừa bắt đầu" else if (p < 60) "$p phút" else "${p / 60} giờ ${p % 60} phút" }, if (troLy) "từ Trợ lý" else "").filter { it.isNotBlank() }.joinToString("  ·  ")

    /** Nhãn có lý do từ máy chủ (Chờ hạn mức: …, Cần thử lại: …); máy chủ cũ thì theo status. */
    val nhanHienThi get() = nhan ?: statusText(status)
}

/**
 * Gom việc trên máy chủ thành từng cuộc. Việc giao từ Trợ lý trước đây bị lọc bỏ hết, nên sang cuộc trò chuyện khác là mất dấu:
 * nay giữ khi đang chạy và trong một giờ sau khi xong; cũ hơn thì xem ở Lịch sử của Trợ lý.
 */
internal fun gomViec(list: List<JSONObject>, nay: Long = System.currentTimeMillis()): List<ThreadRow> =
        // Bài máy tự học, tự chấm là việc nội bộ, không phải việc người dùng giao.
        list.filterNot { it.optString("command").trimStart().startsWith("Chấm bài cho AI") }.groupBy { it.optString("thread").ifBlank { it.getString("id") } }
            .map { (id, jobs) ->
                val sorted = jobs.sortedBy { it.optLong("createdAt") }
                val troLy = jobs.all { it.optString("nguon") == "tro-ly" }
                val newest = sorted.last()
                val inProgress = sorted.lastOrNull { it.optString("status") in openJobStates } ?: newest
                // Cuộc trò chuyện có nhiều câu: tên là câu đang làm, không phải câu mở đầu.
                val cleanTitle = com.drtamphuc.aiteam.os.ngay.LichTrung.lamSach(
                    com.drtamphuc.aiteam.os.ngay.LichTrung.tenViec((if (troLy) inProgress else sorted.first()).optString("command"))
                ).take(120).ifBlank { "Việc PAOS" }
                val time = inProgress.optLong("finishedAt").takeIf { it > 0 } ?: inProgress.optLong("createdAt")
                val nhan = com.drtamphuc.aiteam.os.data.TrangThaiViec.nhan(inProgress)
                    ?: if (inProgress.optString("status") == "done" && com.drtamphuc.aiteam.os.data.TrangThaiViec.laTuDong(cleanTitle)) "Tin nhắc" else null
                // Máy chủ có chống treo thì tự chốt "Cần thử lại" đúng hạn: không tự đoán quá 2 giờ là treo.
                val status = inProgress.optString("status").let {
                    if (!com.drtamphuc.aiteam.os.data.TrangThaiViec.coChongTreo(inProgress) && it in runningJobStates && time > 0 && nay - time > 2 * 3_600_000L) "stale" else it
                }
                ThreadRow(id, cleanTitle, status, time, jobs.size, nhan, troLy, com.drtamphuc.aiteam.os.data.TrangThaiViec.pha(inProgress.optString("phase")),
                    // Việc thật (ra tệp hoặc làm từ 30 giây) giao qua Trợ lý thì giữ lại để xem; câu hỏi vặt thì thôi.
                    sorted.any { (it.optJSONArray("files")?.length() ?: 0) > 0 || it.optLong("finishedAt") - it.optLong("createdAt") >= 30_000L })
            }.filter { !it.troLy || it.dangMo || (it.nhan != "Tin nhắc" && nay - it.time < if (it.lon) 7 * 86_400_000L else 3_600_000L) }
            .sortedByDescending { it.time }.let { all -> all.filter { it.dangMo } + all.filterNot { it.dangMo }.take(60) }

@Composable
fun TeamScreen(repository: Repository) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var fresh by rememberSaveable { mutableStateOf(false) }
    var timKiem by rememberSaveable { mutableStateOf("") }
    // Chạm thông báo "Xong: …" → mở thẳng cuộc việc đó.
    val moViec = DichThongBao.moViec
    androidx.compose.runtime.LaunchedEffect(moViec) { if (moViec != null) { open = moViec; fresh = false; DichThongBao.moViec = null } }
    val wide = isWide()
    val (threads, error, retry) = remote("threads", every = 5_000) { api ->
        val list = api.getArray("/api/jobs?lite=1")
        gomViec((0 until list.length()).map { list.getJSONObject(it) })
    }

    val nguCanh = LocalContext.current
    // Đang mở việc nào, hoặc đang trò chuyện đúng việc đó ở Trợ lý, thì coi là đã xem.
    LaunchedEffect(threads, open) { threads?.forEach { t -> if (t.id == open || (t.troLy && t.id == HoiThoai.thread)) DaXemViec.xem(nguCanh, t) } }

    if (wide) {
        // Máy tính bảng: Master–Detail (trái 38% danh sách cuộc việc, phải 62% khung hội thoại & kết quả)
        Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(0.38f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DauTrang("Việc PAOS", mic = false) { Button({ open = null; fresh = true }) { Text("+ Giao") } }
                androidx.compose.material3.OutlinedTextField(
                    value = timKiem, onValueChange = { timKiem = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Tìm việc PAOS…") },
                )
                Loading(error, threads == null && error == null, retry)
                val locThreads = threads?.filter { khopTim(timKiem, it.title) && (timKiem.isNotBlank() || !it.nhanHienThi.startsWith("Tin nhắc")) }
                val dsViec = androidx.compose.foundation.lazy.rememberLazyListState(); CuonVeDau(dsViec)
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), state = dsViec, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (locThreads != null && locThreads.isEmpty()) item { Text(if (timKiem.isBlank()) "Chưa có việc nào. Bấm + Giao để bắt đầu." else "Không thấy việc nào khớp “${timKiem.trim()}”.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (locThreads != null) item("h-dang") { BlockHeader("Đang làm · ${locThreads.count { it.dangMo }}") }
                    if (locThreads != null && locThreads.none { it.dangMo }) item("k-dang") { Text("Không có việc nào đang chạy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    locThreads?.forEachIndexed { i, t ->
                        if (!t.dangMo && (i == 0 || locThreads[i - 1].dangMo)) item("h-xong") {
                            BlockHeader("Đã xong")
                            if (locThreads.any { DaXemViec.chua(nguCanh, it) }) TextButton({ DaXemViec.xemHet(nguCanh, locThreads) }) { Text("Đánh dấu đã xem hết") }
                        }
                        item(t.id) {
                            val selected = open == t.id && !fresh
                            androidx.compose.material3.Surface(
                                onClick = { fresh = false; open = t.id },
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ChuDaXem(t.title, DaXemViec.chua(nguCanh, t))
                                    Text(
                                        if (t.dangMo) listOf(t.nhanHienThi, t.dongDangLam()).filter { it.isNotBlank() }.joinToString("  ·  ") else listOf(t.nhanHienThi.takeIf { it != "Xong" }.orEmpty(), if (t.time > 0) ago(t.time) else "", if (t.count > 1) "${t.count} lượt" else "").filter { it.isNotBlank() }.joinToString("  ·  "),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val activeId = if (fresh) null else (open ?: threads?.firstOrNull { !it.nhanHienThi.startsWith("Tin nhắc") }?.id)
            TeamChat(repository, activeId, modifier = Modifier.weight(0.62f)) {
                Text(if (fresh || activeId == null) "Giao việc mới cho PAOS" else "Chi tiết cuộc việc",
                    style = MaterialTheme.typography.titleMedium)
            }
        }
        return
    }

    BackHandler(open != null || fresh) { open = null; fresh = false }
    if (open != null || fresh) {
        TeamChat(repository, open, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Column {
                Text(if (fresh) "Việc mới cho PAOS" else if (threads?.firstOrNull { it.id == open }?.dangMo == true) "Việc PAOS đang làm" else "Việc PAOS", style = MaterialTheme.typography.titleLarge)
                TextButton({ open = null; fresh = false }) { ChuHinh("‹ Danh sách cuộc việc") }
            }
        }
        return
    }
    // Danh sách việc cuộn dọc: thẻ lọc đúng thứ tự Đang làm · Xong · Hôm qua · Tất cả.
    var filter by rememberSaveable { mutableStateOf("tat-ca") }
    val khopHet = threads.orEmpty().filter { khopTim(timKiem, it.title) }
    // Tin máy tự nhắc (uống nước, bản tin) không phải việc đã giao: gom riêng, chỉ hiện khi bấm xem.
    val tinNhac = khopHet.filter { it.nhanHienThi.startsWith("Tin nhắc") }
    val filteredList = khopHet - tinNhac.toSet()
    val cal0 = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
    val homNayMs = cal0.timeInMillis
    val homQuaMs = homNayMs - 86_400_000L
    val dsDangLam = filteredList.filter { it.dangMo }
    val dsTroLyXong = filteredList.filter { it.troLy && !it.dangMo }
    val dsXong = filteredList.filter { it.status == "done" }
    val dsHomQua = filteredList.filter { it.time in homQuaMs until homNayMs }
    // "Đang làm" luôn đứng đầu, kể cả khi trống, để lúc nào cũng biết PAOS còn chạy việc gì.
    val groups = listOf("Đang làm" to dsDangLam, "Trợ lý vừa xong" to dsTroLyXong).filter { it.first == "Đang làm" || it.second.isNotEmpty() } + threadGroups(filteredList.filter { !it.dangMo && !it.troLy })
    BlockPage(
        "Việc PAOS",
        actions = { Button({ fresh = true }) { Text("+ Giao") } },
        header = {
            androidx.compose.material3.OutlinedTextField(
                value = timKiem, onValueChange = { timKiem = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Tìm cuộc việc theo nội dung…") },
            )
            ChipRow(
                listOf(
                    "dang-lam" to "Đang làm · ${dsDangLam.size}",
                    "chua-xem" to "Chưa xem · ${filteredList.count { DaXemViec.chua(nguCanh, it) }}",
                    "xong" to "Xong · ${dsXong.size}",
                    "hom-qua" to "Hôm qua · ${dsHomQua.size}",
                    "tat-ca" to "Tất cả · ${filteredList.size}",
                    "nhac" to "Tin nhắc · ${tinNhac.size}",
                ).filter { (k, t) -> k == filter || k == "tat-ca" || k == "dang-lam" || !t.endsWith("· 0") },
                filter,
            ) { filter = it }
            if (filteredList.any { DaXemViec.chua(nguCanh, it) }) TextButton({ DaXemViec.xemHet(nguCanh, filteredList) }) { Text("Đánh dấu đã xem hết") }
            Loading(error, threads == null && error == null, retry)
        },
    ) {
        val shown: List<Pair<String, List<ThreadRow>>> = when (filter) {
            "dang-lam" -> listOf("Đang làm" to dsDangLam).filter { it.second.isNotEmpty() }
            "chua-xem" -> listOf("Chưa xem" to filteredList.filter { DaXemViec.chua(nguCanh, it) || it.id == open }).filter { it.second.isNotEmpty() }
            "xong" -> listOf("Xong" to dsXong).filter { it.second.isNotEmpty() }
            "hom-qua" -> listOf("Hôm qua" to dsHomQua).filter { it.second.isNotEmpty() }
            "nhac" -> threadGroups(tinNhac)
            else -> groups
        }
        shown.forEach { (title, rows) ->
            item("h-$title") { BlockHeader("$title · ${rows.size}") }
            if (rows.isEmpty() && threads != null) item("k-$title") { Text("Không có việc nào đang chạy.", Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            rows.forEach { t ->
                item(t.id) {
                    BlockRow(
                        t.title,
                        // Lý do (Chờ hạn mức, Cần thử lại…) hiện đủ ở dòng phụ; nhãn ngắn ở huy hiệu.
                        if (t.dangMo) listOf(t.nhanHienThi.substringAfter(": ", ""), t.dongDangLam()).filter { it.isNotBlank() }.joinToString("  ·  ") else listOf(t.nhanHienThi.substringAfter(": ", ""), if (t.time > 0) ago(t.time) else "", if (t.count > 1) "${t.count} lượt" else "").filter { it.isNotBlank() }.joinToString("  ·  "),
                        com.drtamphuc.aiteam.R.drawable.lu_bot,
                        // Đa số việc đã xong: chỉ gắn nhãn cho việc khác thường để mắt thấy ngay
                        badge = t.nhanHienThi.substringBefore(": ").takeIf { it != "Xong" },
                        onClick = { open = t.id },
                        moi = DaXemViec.chua(nguCanh, t),
                    )
                }
            }
        }
        if (shown.isEmpty() && threads != null) item {
            BlockRow(
                when (filter) {
                    "dang-lam" -> "Không có việc đang làm"
                    "xong" -> "Chưa có việc đã xong"
                    "hom-qua" -> "Không có việc hôm qua"
                    "chua-xem" -> "Xem hết rồi"
                    else -> "Chưa có việc nào"
                },
                "Bấm + Giao để nhờ PAOS làm.",
            )
        }
    }
}

/** Chia các cuộc việc thành hàng: đang chạy/chờ duyệt, hôm nay, hôm qua, cũ hơn. */
private fun threadGroups(list: List<ThreadRow>): List<Pair<String, List<ThreadRow>>> {
    val cal = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
    val today = cal.timeInMillis
    val yesterday = today - 86_400_000L
    val live = openJobStates
    return listOf(
        "Đang chạy" to list.filter { it.status in runningJobStates },
        "Cần kiểm tra" to list.filter { it.status == "stale" },
        "Đang xếp hàng" to list.filter { it.status in pendingJobStates },
        "Chờ duyệt" to list.filter { it.status == "await" },
        "Hôm nay" to list.filter { it.status !in live && it.time >= today },
        "Hôm qua" to list.filter { it.status !in live && it.time in yesterday until today },
        "Cũ hơn" to list.filter { it.status !in live && it.time < yesterday },
    ).filter { it.second.isNotEmpty() }
}

private fun statusText(s: String) = when (s) {
    "stale" -> "Chạy hơn 2 giờ"
    "working" -> "Đang làm"
    "done" -> "Xong"; "error", "failed" -> "Lỗi"; "await" -> "Chờ sếp duyệt"
    "running" -> "Đang làm"; "queued", "pending" -> "Đang chờ"; else -> s
}

// ───────────────────────── Trung tâm ─────────────────────────

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CenterScreen(go: (com.drtamphuc.aiteam.os.Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bubbleOn by remember { mutableStateOf(com.drtamphuc.aiteam.FloatingBubbleService.isRunning) }
    var pcShot by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var pcBusy by remember { mutableStateOf(false) }

    val (data, error, retry) = remote("center", every = 15_000) { api ->
        val m = api.getObject("/api/trung-tam/mo-hinh")
        val jobs = api.getArray("/api/jobs?lite=1")
        val busy = (0 until jobs.length()).map { jobs.getJSONObject(it) }.filter { it.optString("status") !in setOf("done", "error", "failed", "await") }
        val waitCount = (0 until jobs.length()).count { jobs.getJSONObject(it).optString("status") == "await" }
        listOf(m, busy, waitCount)
    }
    // Máy ảo và máy tính hỏi riêng: máy tính trả lời chậm thì phần còn lại vẫn hiện ngay.
    val (vm, _, _) = remote("center-vm", every = 15_000) { it.getObject("/api/vm/services") }
    val (pc, loiPc, _) = remote("center-pc", every = 15_000) { it.getObject("/api/pc/state") }
    Page("Máy chủ & Đội AI") {
        // 1. Điều khiển tiện ích Android & Cửa sổ Web đầy đủ
        item("android-tools") {
            Panel {
                Text("Trên máy này", style = MaterialTheme.typography.titleSmall)
                Text("Bật bóng nổi thì đang ở Zalo hay Word vẫn gọi được em.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button({
                        if (bubbleOn) {
                            context.startService(Intent(context, com.drtamphuc.aiteam.FloatingBubbleService::class.java).setAction(com.drtamphuc.aiteam.FloatingBubbleService.ACTION_STOP))
                            bubbleOn = false
                        } else if (!android.provider.Settings.canDrawOverlays(context)) {
                            context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                        } else {
                            androidx.core.content.ContextCompat.startForegroundService(context, Intent(context, com.drtamphuc.aiteam.FloatingBubbleService::class.java))
                            bubbleOn = true
                        }
                    }) { Text(if (bubbleOn) "Tắt bóng nổi" else "Bật bóng nổi") }
                    OutlinedButton({ context.startActivity(Intent(context, com.drtamphuc.aiteam.PhoneSetupActivity::class.java)) }) {
                        Text("Điều khiển máy")
                    }
                    OutlinedButton({ openWeb(context, "/") }) {
                        Text("Mở bản web")
                    }
                }
            }
        }
        item { Loading(error, data == null && error == null, retry) }
        data?.let { raw ->
            val m = raw[0] as JSONObject
            @Suppress("UNCHECKED_CAST")
            val busy = raw[1] as List<JSONObject>
            val waiting = raw[2] as Int

            // 2. Máy ảo Oracle 24/7 & Máy tính PC ở nhà
            item("vm-pc") {
                Panel {
                    Text("Máy ảo Oracle 24/7 & Máy tính PC", style = MaterialTheme.typography.titleSmall)
                    vm?.let {
                        val ram = it.optJSONObject("ram")
                        val disk = it.optJSONObject("disk")
                        if (ram != null && disk != null) {
                            Text(
                                "Máy chủ chính: RAM ${"%.1f".format(ram.optDouble("usedMB") / 1024.0)}/${"%.1f".format(ram.optDouble("totalMB") / 1024.0)} GB (${ram.optInt("pct")}%)  ·  Ổ đĩa ${disk.optDouble("usedGB")}/${disk.optDouble("totalGB")} GB",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    val pcOn = pc?.optBoolean("pcOnline") == true
                    val winCount = pc?.optJSONArray("windows")?.length() ?: 0
                    Text(
                        if (pc == null && loiPc == null) "Đang hỏi máy tính ở nhà…" else if (pcOn) "Máy tính PC ở nhà: Đang trực tuyến ($winCount cửa sổ đang mở)" else "Máy tính PC ở nhà: Đang nghỉ / ngoại tuyến (Máy ảo 24/7 đang trực thay)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pcOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({
                            pcBusy = true
                            scope.launch {
                                val bmp = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val bytes = Api(context.applicationContext).getBytes("/api/pc/screen?t=${System.currentTimeMillis()}")
                                        val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                                    }.getOrNull()
                                }
                                pcShot = bmp
                                if (bmp == null) Toast.makeText(context, "Chưa chụp được màn hình PC (kiểm tra PC đang bật)", Toast.LENGTH_SHORT).show()
                                pcBusy = false
                            }
                        }, enabled = !pcBusy) { Text(if (pcBusy) "Đang chụp PC…" else "Xem màn hình PC") }
                        if (pcShot != null) TextButton({ pcShot = null }) { Text("Ẩn ảnh") }
                        Button({ go(com.drtamphuc.aiteam.os.Screen.PC) }) { Text("Điều khiển PC") }
                    }
                    pcShot?.let { bmp ->
                        androidx.compose.foundation.Image(
                            bmp.asImageBitmap(),
                            "Màn hình máy tính PC",
                            Modifier.fillMaxWidth(),
                            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                        )
                    }
                }
            }

            // 3. Tiến độ đang chạy
            item("running") {
                Panel {
                    Text("Tiến độ công việc", style = MaterialTheme.typography.titleSmall)
                    Text(if (busy.isEmpty()) "Không có việc nào đang chạy." else "${busy.size} việc đang chạy", style = MaterialTheme.typography.bodyMedium)
                    busy.take(6).forEach {
                        Text("• " + com.drtamphuc.aiteam.os.ngay.LichTrung.tenViec(it.optString("command")).take(90), style = MaterialTheme.typography.bodySmall)
                    }
                    if (waiting > 0) {
                        Text("$waiting việc chờ sếp duyệt", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleSmall)
                        Button({ go(com.drtamphuc.aiteam.os.Screen.APPROVALS) }) { Text("Mở Duyệt lệnh") }
                    }
                    TextButton({ go(com.drtamphuc.aiteam.os.Screen.TEAM) }) { Text("Xem toàn bộ cuộc việc") }
                }
            }

            // 4. Thành viên Đội AI
            item("members") {
                val items = m.optJSONArray("items") ?: JSONArray()
                val lead = m.optString("truongNhom")
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Thành viên Đội AI (${items.length()})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        TextButton({
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { Api(context.applicationContext).post("/api/team/reset", JSONObject()) } }
                                    .onSuccess { Toast.makeText(context, "Đã làm mới trạng thái Đội AI", Toast.LENGTH_SHORT).show(); retry() }
                            }
                        }) { Text("Làm mới") }
                    }
                    for (i in 0 until items.length()) {
                        val a = items.getJSONObject(i)
                        val state = when (a.optString("trangThai")) {
                            "VERIFIED" -> "Hoạt động tốt"; "CONFIGURED" -> "Sẵn sàng"; "BLOCKED" -> "Tạm hết hạn mức"; "TAT" -> "Đang tắt"; else -> a.optString("trangThai")
                        }
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(a.optString("ten") + if (a.optString("k") == lead) " · Trưởng nhóm" else "", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "$state  ·  7 ngày: ${a.optInt("xong")} xong, ${a.optInt("loi")} lỗi" + a.optString("vaiTro").let { if (it.isBlank()) "" else "\n$it" },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Văn phòng ─────────────────────────

private class Doc(val name: String, val size: Long, val time: Long, val local: File?)

internal fun suaDuocTrongPaos(name: String): Boolean =
    name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT) in setOf("docx", "xlsx", "pptx")

private val OFFICE = Regex("\\.(docx|xlsx|pptx|doc|xls|ppt|odt|ods|odp)$", RegexOption.IGNORE_CASE)

internal fun mime(name: String) = when (name.substringAfterLast('.').lowercase(Locale.ROOT)) {
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "pdf" -> "application/pdf"; "md", "txt" -> "text/plain"; "html" -> "text/html"
    "doc" -> "application/msword"; "xls" -> "application/vnd.ms-excel"; "ppt" -> "application/vnd.ms-powerpoint"
    else -> "application/octet-stream"
}

/** Thư mục tài liệu của PAOS trên máy (mở được bằng app khác qua FileProvider). */
fun localDocs(context: Context) = File(context.getExternalFilesDir(null) ?: context.filesDir, "PersonalAIOS/Documents").apply { mkdirs() }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun OfficeScreen(onEditorVisible: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<File?>(null) }
    var pendingDelete by remember { mutableStateOf<Doc?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var localTick by remember { mutableIntStateOf(0) }
    var showNd30 by remember { mutableStateOf(false) }
    var taoLoai by remember { mutableStateOf<String?>(null) }
    var timTaiLieu by remember { mutableStateOf("") }
    var phamViTaiLieu by rememberSaveable { mutableStateOf("tren-may") }
    var externalEditing by remember { mutableStateOf<Triple<File, Long, Long>?>(null) }
    val (server, error, retry) = remote(phamViTaiLieu) { api ->
        if (phamViTaiLieu == "tren-may") return@remote emptyList<Doc>()
        val a = api.getArray("/api/van-phong/list")
        (0 until a.length()).map { a.getJSONObject(it) }.map { Doc(it.getString("name"), it.optLong("size"), it.optLong("mtime"), null) }
    }
    // Tự động phát hiện khi sếp sửa xong bằng Google Docs / app ngoài rồi quay lại PAOS → đẩy bản mới lên máy chủ.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val tracked = externalEditing
                if (tracked != null) {
                    val (file, beforeMod, beforeLen) = tracked
                    if (file.exists() && (file.lastModified() > beforeMod || file.length() != beforeLen)) {
                        externalEditing = null
                        localTick++
                        if (WidgetApiClient.canCall(context)) {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val bytes = file.readBytes()
                                        val res = Api(context).postBytes("/api/van-phong/upload?name=${enc(file.name)}&overwrite=1", bytes)
                                        res.optBoolean("ok", true)
                                    }.getOrDefault(false)
                                }
                                if (ok) {
                                    retry()
                                    Toast.makeText(context, "Đã tự động lưu bản mới của ${file.name} lên Văn phòng máy chủ", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "Đã lưu bản sửa trên máy; chưa đẩy lên máy chủ do mất kết nối.", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "Đã lưu bản sửa của ${file.name} tại mục Trên máy", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val pickUpload = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "bản riêng trên máy"
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { TepDaChon.nhap(context, uri) }
            }.onSuccess {
                phamViTaiLieu = "tren-may"
                timTaiLieu = ""
                localTick++
                if (suaDuocTrongPaos(it.file.name)) editing = it.file
                val msg = if (it.daCoBan) "Đã giữ bản trước và tạo ${it.file.name}" else "Đã tạo bản riêng trên máy"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }.onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                val msg = if (it is IllegalArgumentException || it is IllegalStateException) it.message else null
                Toast.makeText(context, msg ?: "Chưa nhập được tệp. Kiểm tra quyền và kết nối rồi chọn lại.", Toast.LENGTH_LONG).show()
            }
            busy = null
        }
    }
    var xuatTen by rememberSaveable { mutableStateOf<String?>(null) }
    var xuatLuc by rememberSaveable { mutableStateOf(0L) }
    var xuatCo by rememberSaveable { mutableStateOf(0L) }
    val saveCopy = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val name = xuatTen ?: return@rememberLauncherForActivityResult
        xuatTen = null
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        if (result.resultCode != android.app.Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val modified = xuatLuc
        val length = xuatCo
        busy = name
        scope.launch {
            try {
                withContext(Dispatchers.IO) { TepDaChon.xuat(context, name, uri, modified, length) }
                Toast.makeText(context, "Đã ghi bản sao vào nơi bạn chọn", Toast.LENGTH_SHORT).show()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = if (e is IllegalStateException) e.message else null
                Toast.makeText(context, msg ?: "Chưa lưu xong bản sao. Bản trên máy vẫn còn.", Toast.LENGTH_LONG).show()
            } finally { busy = null }
        }
    }
    val local = remember(localTick) { localDocs(context).listFiles()?.filter { it.isFile && !it.name.startsWith(".paos-") }?.sortedByDescending { it.lastModified() }?.map { Doc(it.name, it.length(), it.lastModified(), it) } ?: emptyList() }
    val localLoc = local.filter { khopTim(timTaiLieu, it.name) }
    val serverLoc = server.orEmpty().filter { khopTim(timTaiLieu, it.name) }

    editing?.let { file ->
        androidx.compose.runtime.DisposableEffect(Unit) {
            onEditorVisible(true)
            onDispose { onEditorVisible(false) }
        }
        DeviceEditor(file) { phamViTaiLieu = "tren-may"; editing = null; localTick++ }
        return
    }

    suspend fun fetch(d: Doc): File = d.local ?: withContext(Dispatchers.IO) {
        val f = File(File(context.cacheDir, "van-phong").apply { mkdirs() }, d.name)
        f.delete()
        val path = if (OFFICE.containsMatchIn(d.name) || d.name.endsWith(".pdf", true)) "/api/van-phong/file?name=" else "/api/van-phong/doc?name="
        Fetch.resumable(WidgetApiClient.getOrigin(context) + path + enc(d.name), f, auth = { WidgetApiClient.auth(context, it) })
        f
    }

    fun openWithGoogle(d: Doc, f: File): Boolean {
        val ext = d.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val googlePkg = when (ext) {
            "docx", "doc", "rtf", "txt", "odt" -> "com.google.android.apps.docs.editors.docs"
            "xlsx", "xls", "csv", "ods" -> "com.google.android.apps.docs.editors.sheets"
            "pptx", "ppt", "odp" -> "com.google.android.apps.docs.editors.slides"
            "pdf" -> "com.google.android.apps.docs"
            else -> null
        }
        val uri = runCatching {
            androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
        }.getOrNull() ?: return false
        val m = mime(d.name)
        val pm = context.packageManager
        if (googlePkg != null) {
            for (act in listOf(Intent.ACTION_EDIT, Intent.ACTION_VIEW)) {
                val it = Intent(act).setDataAndType(uri, m).setPackage(googlePkg)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (pm.resolveActivity(it, 0) != null) {
                    return runCatching { context.startActivity(it); true }.getOrDefault(false)
                }
            }
        }
        // Fallback: mở bằng bất kỳ app chỉnh sửa văn phòng nào trên máy (hỗ trợ lưu ngược lại tệp).
        val edit = Intent(Intent.ACTION_EDIT).setDataAndType(uri, m)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (pm.resolveActivity(edit, 0) != null && runCatching { context.startActivity(Intent.createChooser(edit, "Mở và sửa bằng…").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) {
            return true
        }
        return OfficeSuite.moBangAppMienPhi(context, f, m)
    }

    var dangXem by remember { mutableStateOf<File?>(null) }
    dangXem?.let { f -> XemTepCoSan(f.name, f) { dangXem = null; localTick++ } }
    /** Chạm là xem trong PAOS, giống trong chat; [ngoai] mở bằng Google Tài liệu/Trang tính. */
    fun open(d: Doc, ngoai: Boolean = false) {
        if (busy != null) return
        busy = d.name
        scope.launch {
            try {
                require(File(d.name).name == d.name && d.name !in listOf(".", ".."))
                val existingLocal = File(localDocs(context), d.name).takeIf { it.isFile && it.length() > 0L }
                val localFile = when {
                    d.local != null -> d.local
                    existingLocal != null && existingLocal.lastModified() >= d.time -> existingLocal
                    else -> {
                        val f = fetch(d)
                        withContext(Dispatchers.IO) {
                            LocalOffice.copy(f, localDocs(context)).also { TepDaChon.tuMayChu(context, it) }
                        }
                    }
                }
                localTick++
                if (!ngoai && xemDuoc(d.name)) {
                    dangXem = localFile
                } else {
                    externalEditing = Triple(localFile, localFile.lastModified(), localFile.length())
                    if (!openWithGoogle(d, localFile)) {
                        externalEditing = null
                        if (suaDuocTrongPaos(d.name)) editing = localFile
                        else Toast.makeText(context, "Hãy cài Google Tài liệu / Trang tính trên máy để mở và sửa trực tiếp.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Không mở được tệp. Kiểm tra bản trên máy hoặc kết nối tải xuống.", Toast.LENGTH_LONG).show()
            } finally { busy = null }
        }
    }

    pendingDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Xoá bản trên thiết bị?") },
            text = { Text(doc.name) },
            confirmButton = { TextButton({
                if (doc.local?.delete() == true) {
                    TepDaChon.boNhan(context, doc.name)
                    localTick++
                }
                else Toast.makeText(context, "Không xoá được tệp", Toast.LENGTH_SHORT).show()
                pendingDelete = null
            }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ pendingDelete = null }) { Text("Giữ lại") } }
        )
    }
    taoLoai?.let { loai ->
        TaoTaiLieuDialog(
            loai = loai,
            dir = localDocs(context),
            onXong = { tep ->
                taoLoai = null
                editing = tep
                localTick++
                Toast.makeText(context, "Đã tạo ${tep.name}", Toast.LENGTH_SHORT).show()
            },
            onDong = { taoLoai = null },
        )
    }

    if (showNd30) { if (com.drtamphuc.aiteam.os.Edition.chuan(context)) MauTrenMay { showNd30 = false } else Nd30Dialog { showNd30 = false } }
    Page("Văn phòng") {
        item {
            // FlowRow phải tự đo chiều cao khi xuống hàng. Panel dùng IntrinsicSize.Min.
            androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Button({ taoLoai = "docx" }) { Text("+ Word") }
                    Button({ taoLoai = "xlsx" }) { Text("+ Excel") }
                    Button({ taoLoai = "pptx" }) { Text("+ PowerPoint") }
                    TextButton({ showNd30 = true }) { Text("Mẫu văn bản NĐ30") }
                    androidx.compose.material3.OutlinedButton({
                        pickUpload.launch(arrayOf(
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            "application/pdf",
                            "text/plain",
                            "*/*",
                        ))
                    }, enabled = busy == null) { Text("Mở từ máy") }
                }
            }
        }
        item {
            androidx.compose.material3.OutlinedTextField(
                    value = timTaiLieu,
                    onValueChange = { timTaiLieu = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Tìm tài liệu theo tên…") },
                )
        }
        busy?.let { item { Column { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Đang xử lý $it…", style = MaterialTheme.typography.bodySmall) } } }
        if (phamViTaiLieu != "tren-may") item { Loading(error, server == null && error == null, retry) }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "tren-may" to "Trên máy · ${localLoc.size}",
                    "may-chu" to "Máy chủ",
                ).filter { it.first == "tren-may" || !com.drtamphuc.aiteam.os.Edition.chuan(context) }.forEach { (id, label) ->
                    FilterChip(phamViTaiLieu == id, { phamViTaiLieu = id }, label = { Text(label, maxLines = 1) })
                }
            }
        }
        if (localLoc.isNotEmpty() && phamViTaiLieu != "may-chu") {
            localLoc.forEach { d ->
                item("l" + d.name) {
                    OfficeDocumentCard(d.name, "%.1f KB · %s".format(d.size / 1024.0, shortTime(d.time)), TepDaChon.nhan(context, d.name), { open(d) }) {
                        MenuThem(d.name, listOf(
                            Triple("Mở bằng app Google", false, { open(d, ngoai = true) }),
                            Triple("Chia sẻ", false, { chiaSeTep(context, d.local!!) }),
                            Triple("Lưu bản sao ra nơi khác", false, {
                                if (busy == null && xuatTen == null) {
                                    xuatTen = d.name
                                    xuatLuc = d.time
                                    xuatCo = d.size
                                    try { saveCopy.launch(TepDaChon.chonNoiLuu(d.name)) }
                                    catch (_: android.content.ActivityNotFoundException) {
                                        xuatTen = null
                                        Toast.makeText(context, "Không tìm thấy bộ chọn nơi lưu", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }),
                            Triple("Xoá", true, { if (busy == null) pendingDelete = d }),
                        ))
                    }
                }
            }
        }
        if (server != null && serverLoc.isNotEmpty() && phamViTaiLieu != "tren-may") {
            item { Text("Tài liệu máy chủ (${serverLoc.size})", style = MaterialTheme.typography.titleSmall) }
            serverLoc.forEach { d ->
                item("s" + d.name) {
                    OfficeDocumentCard(d.name, "%.0f KB · %s".format(d.size / 1024.0, shortTime(d.time)), "Máy chủ PAOS", { open(d) })
                }
            }
        }
        val visibleCount = (if (phamViTaiLieu != "may-chu") localLoc.size else 0) +
            (if (phamViTaiLieu != "tren-may") serverLoc.size else 0)
        if (server != null && visibleCount == 0) item {
            Panel {
                Text(if (timTaiLieu.isBlank()) "Chưa có tài liệu trong khu vực này" else "Không tìm thấy tài liệu", style = MaterialTheme.typography.titleSmall)
                Text("Tạo Word hoặc Excel, hoặc mở tài liệu trên máy để bắt đầu.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ taoLoai = "docx" }) { Text("Tạo Word") }
                    OutlinedButton({ taoLoai = "xlsx" }) { Text("Tạo Excel") }
                }
            }
        }
    }
}

@Composable
private fun OfficeDocumentCard(name: String, detail: String, source: String, onOpen: () -> Unit, actions: @Composable () -> Unit = {}) {
    Panel(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    name.substringAfterLast('.', "FILE").uppercase(Locale.ROOT).take(4),
                    Modifier.padding(horizontal = 9.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tenTepDoc(name), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            // Chạm cả thẻ là mở; việc phụ nằm trong ⋯.
            actions()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun OfficeWeb(url: String, modifier: Modifier, onProgress: (Int) -> Unit = {}, onError: (String?) -> Unit = {}) {
    val context = LocalContext.current
    val full = WidgetApiClient.getOrigin(context) + url
    var editor by remember(full) { mutableStateOf<WebView?>(null) }
    var editHint by remember(full) { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxWidth()) {
        if (editor != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({
                    editor?.evaluateJavascript(
                        """(function() {
                            var b = document.getElementById('mobile-edit-button');
                            if (!b || !b.getClientRects().length || getComputedStyle(b).visibility === 'hidden') return false;
                            b.click();
                            return true;
                        })()""".trimIndent()
                    ) { result ->
                        editHint = if (result == "true") null else "Chạm vào nội dung để sửa nếu thanh công cụ Office đã hiện. Nếu tài liệu còn đang tải, hãy thử lại sau khi mở xong."
                    }
                }) { Text("Chỉnh sửa") }
                editHint?.let { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall) }
            }
        }
        AndroidView(
        factory = {
            WebView(it).apply {
                editor = this
                settings.useWideViewPort = true
                isFocusableInTouchMode = true
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.loadsImagesAutomatically = true
                val cookies = android.webkit.CookieManager.getInstance()
                cookies.setAcceptCookie(true)
                cookies.setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                        onError(null)
                        onProgress(5)
                    }
                    override fun onPageFinished(view: WebView, url: String?) { onProgress(100) }
                    override fun onReceivedError(view: WebView, request: android.webkit.WebResourceRequest, error: android.webkit.WebResourceError) {
                        if (request.isForMainFrame) onError(error.description?.toString()?.take(240)?.ifBlank { "Không tải được trang Office. Kiểm tra kết nối rồi thử lại." } ?: "Không tải được trang Office. Kiểm tra kết nối rồi thử lại.")
                    }
                    override fun onReceivedHttpError(view: WebView, request: android.webkit.WebResourceRequest, response: android.webkit.WebResourceResponse) {
                        if (request.isForMainFrame && response.statusCode >= 400) onError("Máy chủ Office trả lỗi ${response.statusCode}. Hãy thử tải lại hoặc mở bằng ứng dụng khác.")
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean {
                        val origin = Uri.parse(full)
                        val target = request.url
                        return target.scheme != origin.scheme || target.authority != origin.authority ||
                            (request.isForMainFrame && target.path?.startsWith("/collabora/") != true)
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) { onProgress(newProgress) }
                }
                loadUrl(full)
            }
        },
        modifier = Modifier.fillMaxWidth().weight(1f),
        onRelease = { editor = null; it.destroy() },
        )
    }
}

// ───────────────────────── Studio ─────────────────────────

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun StudioScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var playing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var topic by rememberSaveable { mutableStateOf("") }
    var aspect by rememberSaveable { mutableStateOf("9:16") }
    var voice by rememberSaveable { mutableStateOf("nu") }
    var engine by rememberSaveable { mutableStateOf("yd") } // 12/12/2026: Studio Y Đạo (HyperFrames + Manim) là mặc định
    var sending by remember { mutableStateOf(false) }
    var cleaning by remember { mutableStateOf(false) }
    var cleaningResult by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val studioApi = remember { Api(context.applicationContext) }
    val (projects, error, retry) = remote("studio", every = 8_000) { api ->
        val o = JSONObject(api.get("/api/studio/projects"))
        val a = o.optJSONArray("projects") ?: JSONArray()
        (0 until a.length()).map { a.getJSONObject(it) }.sortedByDescending { it.optDouble("mtime") }
    }

    playing?.let { (title, path) ->
        BackHandler { playing = null }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ playing = null }) { ChuHinh("‹ Studio") }
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
            AndroidView(
                factory = {
                    VideoView(it).apply {
                        setMediaController(MediaController(it).also { mc -> mc.setAnchorView(this) })
                        setVideoURI(Uri.parse(WidgetApiClient.getOrigin(context) + "/f/" + path.split('/').joinToString("/") { s -> Uri.encode(s) }), authHeaders(context))
                        setOnPreparedListener { p -> p.isLooping = false; start() }
                        setOnErrorListener { _, what, extra ->
                            Report.send(context, "studio-phat", "loi video $what/$extra $path")
                            Toast.makeText(context, "Không phát được video này", Toast.LENGTH_LONG).show(); true
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().weight(1f),
                onRelease = { it.stopPlayback() },
            )
        }
        return
    }

    Page("Studio") {
        item {
            Panel {
                Text("Tạo video bằng AI", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(topic, { topic = it }, Modifier.fillMaxWidth(), label = { Text("Chủ đề hoặc kịch bản") }, minLines = 3)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(engine == "yd", { engine = "yd" }, { Text("Y Đạo (mới)") })
                    FilterChip(engine == "2d", { engine = "2d" }, { Text("Hoạt hình 2D") })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(aspect == "9:16", { aspect = "9:16" }, { Text("Dọc 9:16") })
                    FilterChip(aspect == "16:9", { aspect = "16:9" }, { Text("Ngang 16:9") })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(voice == "nu", { voice = "nu" }, { Text("Giọng nữ") })
                    FilterChip(voice == "nam", { voice = "nam" }, { Text("Giọng nam") })
                }
                Button({
                    sending = true
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                Api(context).post("/api/studio/video", JSONObject().put("mode", "ai_tao").put("text", topic.trim())
                                    .put("engine", engine).put("aspect", aspect).put("voice", voice))
                            }
                        }.onSuccess {
                            if (it.optBoolean("ok", true)) { note = "Đã giao Studio. Video hiện ở danh sách dưới khi dựng xong."; topic = ""; retry() }
                            else note = it.optString("error")
                        }.onFailure { note = it.loiViet(); Report.send(context, "studio-tao", it) }
                        sending = false
                    }
                }, enabled = topic.isNotBlank() && !sending) { Text(if (sending) "Đang gửi…" else "Tạo video") }
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
        item { Loading(error, projects == null && error == null, retry) }
        projects?.takeIf { it.isNotEmpty() }?.let { ds ->
            item {
                KhoiVideo(
                    ds,
                    onXem = { ten, v -> playing = ten to v },
                    onXoa = { id -> act(context, scope, id, "delete", retry) },
                    dangDon = cleaning,
                    ketQuaDon = cleaningResult,
                    tepDuAn = { project ->
                        val files = project.optJSONObject("files")
                        if (files != null) {
                            val extras = listOf("srt", "bao_cao", "bia").map { files.optString(it) }.filter { it.isNotBlank() }
                            DinhKemHienThi(studioApi, extras, "Tệp dự án")
                        }
                    },
                    onDon = { ids ->
                        if (!cleaning) {
                            cleaning = true
                            cleaningResult = null
                            scope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        Api(context).post("/api/studio/project/action", JSONObject()
                                            .put("action", "delete_finished")
                                            .put("ids", JSONArray(ids)))
                                    }
                                    val deleted = result.getInt("deleted")
                                    val kept = result.getJSONArray("kept").length()
                                    cleaningResult = if (kept == 0) "Đã dọn $deleted video."
                                    else "Đã dọn $deleted/${ids.size} video. $kept video còn lại vì trạng thái đã đổi hoặc máy chủ chưa xoá được."
                                    retry()
                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    cleaningResult = "Dọn video chưa hoàn tất. " + (error.message ?: "Máy chủ chưa trả kết quả.")
                                } finally {
                                    cleaning = false
                                }
                            }
                        }
                    },
                    onHanhDong = { id, hd -> act(context, scope, id, hd, retry) },
                )
            }
        }
        if (projects?.isEmpty() == true) item { Text(cleaningResult ?: "Chưa có video nào. Nhập chủ đề ở trên để tạo.") }
    }
}

private fun act(context: Context, scope: kotlinx.coroutines.CoroutineScope, id: String, action: String, done: () -> Unit) {
    scope.launch {
        runCatching { withContext(Dispatchers.IO) { Api(context).post("/api/studio/project/action", JSONObject().put("id", id).put("action", action)) } }
            .onSuccess { if (!it.optBoolean("ok", true)) Toast.makeText(context, it.optString("error"), Toast.LENGTH_LONG).show(); done() }
            .onFailure { Toast.makeText(context, it.loiViet(), Toast.LENGTH_LONG).show() }
    }
}
