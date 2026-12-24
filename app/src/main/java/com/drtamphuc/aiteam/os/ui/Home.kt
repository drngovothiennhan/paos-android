package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.DueDates
import com.drtamphuc.aiteam.os.Lunar
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.ota.Updater
import com.drtamphuc.aiteam.os.record.RecorderService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class RecentJob(val id: String, val title: String, val status: String, val nhan: String? = null, val xongLuc: Long = 0L)
private data class WellnessSnap(val water: Int, val screenMin: Int, val breaks: Int, val steps: String, val sleep: String)

/** Mọi ứng dụng của PAOS: đồng bộ đầy đủ với bản Web/PWA + mở bản Web đầy đủ khi cần. */
@Composable
internal fun appEntries(go: (Screen) -> Unit): List<AppEntry> {
    val context = LocalContext.current
    val chuan = com.drtamphuc.aiteam.os.Edition.chuan(context)
    // Bản chuẩn: tính năng cần máy chủ/AI nối ngoài vẫn hiện, nhưng mờ đi và giải thích rõ khi chạm.
    fun chiMay(ten: String, mo: () -> Unit): () -> Unit = if (chuan) ({ CanKetNoi.ten = ten }) else mo
    return listOfNotNull(
        if (chuan) AppEntry("Máy chủ riêng", R.drawable.ap_ha_tang) { go(Screen.MAY_CHU) } else null,
        AppEntry("Trợ lý", R.drawable.ap_tro_ly) { go(Screen.ASSISTANT) },
        AppEntry("Việc PAOS", R.drawable.ap_viec) { go(Screen.TEAM) },
        AppEntry("Văn phòng", R.drawable.ap_van_phong, open = { go(Screen.OFFICE) }),
        AppEntry("Thư mục", R.drawable.ap_thu_muc, open = { go(Screen.FOLDER) }),
        AppEntry("HIU TMC", R.drawable.ap_hiu) { go(Screen.HIU) },
        AppEntry("Kho Y khoa", R.drawable.ap_y_khoa, open = { go(if (chuan) Screen.KNOWLEDGE else Screen.MEDICAL) }),
        AppEntry("Ghi chú", R.drawable.ap_ghi_chu) { go(Screen.NOTES) },
        AppEntry("Ký Ức", R.drawable.ap_ky_uc) { go(Screen.KHONG_GIAN) },
        AppEntry("Việc hôm nay", R.drawable.ap_viec_hom_nay) { go(Screen.TASKS) },
        AppEntry("Trí nhớ", R.drawable.ap_tri_nho) { go(Screen.MEMORY) },
        AppEntry("Tự học", R.drawable.ap_tu_hoc, cho = chuan, open = chiMay("Tự học") { go(Screen.NAO) }),
        AppEntry("Ghi âm", R.drawable.ap_ghi_am) { go(Screen.RECORD) },
        AppEntry("Cuộc họp", R.drawable.ap_cuoc_hop) { go(Screen.LESSON) },
        AppEntry("Quét chữ", R.drawable.ap_quet) { go(Screen.SCAN) },
        AppEntry("Sửa ảnh", R.drawable.ap_sua_anh) { runCatching { context.startActivity(android.content.Intent(context, SuaAnhActivity::class.java)) } },
        AppEntry("Studio Video", R.drawable.ap_studio, cho = chuan, open = chiMay("Studio Video") { go(Screen.STUDIO) }),
        AppEntry("Thông báo", R.drawable.ap_thong_bao, cho = chuan, open = chiMay("Thông báo") { go(Screen.INBOX) }),
        AppEntry("Điều khiển PC", R.drawable.ap_pc, cho = chuan, open = chiMay("Điều khiển PC") { go(Screen.PC) }),
        AppEntry("Ngăn ứng dụng", R.drawable.ap_ngan) { go(Screen.DRAWER) },
        AppEntry("Chợ kỹ năng", R.drawable.ap_cho) { go(Screen.CHO) },
        AppEntry("Thiết bị & AI", R.drawable.ap_thiet_bi) { go(Screen.DEVICE) },
        AppEntry("Quản lý tài khoản", R.drawable.ap_tai_khoan) { go(Screen.ACCOUNT) },
        AppEntry("Cài đặt", R.drawable.ap_cai_dat) { go(Screen.SETTINGS) },
        AppEntry("Bản Web đầy đủ", R.drawable.ap_web, web = true, cho = chuan, open = chiMay("Bản Web đầy đủ") { openWeb(context, "/") }),
    )
}

/**
 * Trang chủ PAOS — Không gian làm việc thống nhất (Unified Bento Workspace):
 * - Không chia 2 thanh cuộn lệch nhau trên máy tính bảng; mọi khu cuộn liền mạch chung 1 luồng.
 * - Đồng bộ với bản Web: Lối tắt chuyên môn (Y khoa, Mẫu NĐ30, Word/Excel, Studio, Lịch), Sức khoẻ (Uống nước, Nghỉ mắt),
 *   Việc cần làm hôm nay (bấm xong tại chỗ) và Việc Đội AI vừa làm / đang chạy.
 */
/** Giữ vị trí cuộn Trang chủ khi sang tab khác rồi quay lại (không nhảy về đầu). */
/** Lời nhắc khi Android hỏi lúc cài bản cập nhật (không bao giờ bảo tắt bảo mật). */
internal fun soCotLoiTat(widthDp: Int): Int = if (widthDp >= 900) 8 else 4

const val MEO_CAI = "Nếu máy hỏi, chọn Cập nhật. Nếu Play Protect đề nghị quét, chọn Quét ứng dụng rồi Cập nhật; không cần tắt Play Protect."

/** PAOS làm launcher: màn hình chính riêng, Trang chủ PAOS nằm ở trang bên trái. */
@Composable
fun ManHinhChinhPaos(repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val ds = appEntries(go).filterNot { it.cho && com.drtamphuc.aiteam.os.Edition.congKhai(context) }
    ManHinhChinh(repository, go, ds) { HomeScreen(repository, go) }
}

object HomeScroll { val state = androidx.compose.foundation.lazy.LazyListState() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dangDocBriefing by remember { mutableStateOf<String?>(null) }
    val loaBriefing = remember { TtsSpeaker(context) { dangDocBriefing = it } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { loaBriefing.release() } }
    val tasks by remember { repository.dao.openTasks() }.collectAsStateWithLifecycle(emptyList())
    val notes by remember { repository.dao.notes() }.collectAsStateWithLifecycle(emptyList())
    val recordings by remember { repository.dao.recordings() }.collectAsStateWithLifecycle(emptyList())
    val recording by RecorderService.state.collectAsStateWithLifecycle()
    val update by Updater.state.collectAsStateWithLifecycle()
    var tick by remember { mutableLongStateOf(0) }
    var brain by remember { mutableStateOf(Brain.cached(context)) }
    var floating by remember { mutableStateOf(com.drtamphuc.aiteam.FloatingBubbleService.isRunning) }
    LaunchedEffect(Unit) {
        while (true) {
            floating = com.drtamphuc.aiteam.FloatingBubbleService.isRunning
            delay(2000)
        }
    }
    var trackingOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var brainRevision by remember { mutableStateOf(0) }
    fun respond(id: String, action: String, step: String = "", onSaved: () -> Unit = {}) {
        if (saving) return
        saving = true
        brainRevision++
        scope.launch {
            try {
                brain = Brain.feedback(context, id, action, step)
                onSaved()
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: com.drtamphuc.aiteam.os.data.Rejected) {
                runCatching { Brain.load(context) }.onSuccess { brain = it }
                android.widget.Toast.makeText(context, "Việc đã thay đổi. Giữ lại nội dung và mở lại việc mới nhất.", android.widget.Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "Chưa lưu được. Kiểm tra kết nối và tải lại danh sách.", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                saving = false
            }
        }
    }
    val localMode = com.drtamphuc.aiteam.os.Edition.chuan(context)
    var localRevision by remember { mutableIntStateOf(0) }
    val trackingDate = LocalDate.now()
    val tracked = if (localMode) remember(tasks, localRevision, trackingDate) {
        LocalTracking.rows(context, tasks, trackingDate)
    } else brain?.tracking.orEmpty()
    if (trackingOpen) TrackingDialog(tracked, saving, localMode, { trackingOpen = false }) { row, action, step, onSaved ->
        if (action == "open") {
            trackingOpen = false
            Handoff.text = row.prompt; Handoff.tuGui = true
            go(Screen.ASSISTANT)
        } else if (action == "xong" || action == "xoa") {
            // Hộp này đọc từ não trung tâm (mã riêng), việc thật nằm trong sổ việc: tìm theo tên, ưu tiên đúng mã.
            val viec = tasks.firstOrNull { it.id == row.id } ?: tasks.firstOrNull { it.title.trim() == row.title.trim() }
            if (viec == null) android.widget.Toast.makeText(context, "Việc này vừa thay đổi, đang tải lại.", android.widget.Toast.LENGTH_SHORT).show()
            else scope.launch {
                if (action == "xong") repository.completeTask(viec) else repository.xoaViec(viec)
                SyncWorker.soon(context)
            }
            // Ẩn ngay, không chờ máy chủ tính lại.
            brain = brain?.let { b -> b.copy(tracking = b.tracking.filter { it.id != row.id }) }
            brainRevision++
            onSaved()
        } else if (localMode) {
            if (tracked.any { it.id == row.id }) {
                LocalTracking.update(context, row, action, step)
                localRevision++
            }
            onSaved()
        } else respond(row.id, action, step, onSaved)
    }
    var gateCount by remember { mutableIntStateOf(0) }
    var councilCount by remember { mutableIntStateOf(0) }
    val gates = gateCount + councilCount
    var recentJobs by remember { mutableStateOf(emptyList<RecentJob>()) }
    var wellness by remember { mutableStateOf<WellnessSnap?>(null) }
    var unread by remember { mutableIntStateOf(0) }

    // Buổi học đặt ở AI Team về máy ngay khi mở app, để hỏi lịch và nhắc giờ không phụ thuộc mạng.
    if (!localMode) LaunchedEffect(Unit) {
        while (true) {
            runCatching { withContext(Dispatchers.IO) { com.drtamphuc.aiteam.os.hoc.LichNhac.dongBo(context) { com.drtamphuc.aiteam.os.data.Api(context.applicationContext).getArray("/api/schedules") }.let { a -> com.drtamphuc.aiteam.os.hoc.LichChung.dongBo(context) || a } } }.onSuccess { if (it) lamMoiLich() }
            delay(600_000)
        }
    }

    LaunchedEffect(tick, localMode) {
        if (localMode) {
            brain = Brain.cached(context)
            return@LaunchedEffect
        }
        while (true) {
            val revision = brainRevision
            if (!saving) runCatching { Brain.load(context) }
                .onSuccess { if (revision == brainRevision) brain = it }
                .onFailure { if (it is com.drtamphuc.aiteam.os.data.NotSignedIn) brain = null }
            delay(45_000)
        }
    }
    LaunchedEffect(tick) {
        while (true) {
            val api = Api(context.applicationContext)
            runCatching {
                withContext(Dispatchers.IO) {
                    val feed = api.getObject("/api/cong/ds")
                    val a = feed.optJSONArray("ds")
                    feed.optInt("pendingCount", (0 until (a?.length() ?: 0)).count {
                        a?.optJSONObject(it)?.optString("trangThai") == "cho-duyet"
                    })
                }
            }.onSuccess { gateCount = it }
            runCatching {
                withContext(Dispatchers.IO) {
                    val list = api.getArray("/api/jobs?lite=1")
                    val all = (0 until list.length()).map { list.getJSONObject(it) }
                    val now = System.currentTimeMillis()
                    // Lệnh chờ duyệt quá 24 giờ là lệnh mồ côi (máy chủ khởi động lại): không đếm, tránh số treo mãi.
                    val awaitCount = all.count { it.optString("status") == "await" && now - it.optLong("createdAt") < 24L * 3600_000 }
                    val top = all.filterNot { it.optString("status") == "done" && com.drtamphuc.aiteam.os.data.TrangThaiViec.laTuDong(it.optString("command")) }.groupBy { it.optString("thread").ifBlank { it.getString("id") } }
                        .map { (id, js) ->
                            val sorted = js.sortedBy { it.optLong("createdAt") }
                            val rawTitle = com.drtamphuc.aiteam.os.ngay.LichTrung.tenViec(sorted.first().optString("command"))
                                .replace(Regex("\\(node\\s+[^)]+\\)"), "").trim().take(90)
                            val last = sorted.last()
                            Triple(Triple(id, rawTitle.ifBlank { "Việc PAOS" }, com.drtamphuc.aiteam.os.data.TrangThaiViec.nhan(last, now)), last.optString("status").let { st -> if (com.drtamphuc.aiteam.os.data.TrangThaiViec.coChongTreo(last)) "$st|ct" else st }, last.optLong("finishedAt").takeIf { it > 0 } ?: last.optLong("createdAt"))
                        }
                        .sortedByDescending { it.third }
                        .take(8)
                        .map { t ->
                            // Việc "đang làm" mà quá 2 giờ không cập nhật là việc đã đứt (máy chủ khởi động lại): coi là đã dừng.
                            // Máy chủ có chống treo (trangThai/lyDo) thì tin nhãn máy chủ, không tự đoán "Đã dừng".
                            val st = t.second.removeSuffix("|ct")
                            val stale = !t.second.endsWith("|ct") && st in setOf("running", "working", "queued", "pending") && now - t.third > 2L * 3600_000
                            RecentJob(t.first.first, com.drtamphuc.aiteam.os.ngay.LichTrung.lamSach(t.first.second), if (stale) "stale" else st, t.first.third, t.third)
                        }
                    awaitCount to top
                }
            }.onSuccess { (aw, top) ->
                councilCount = aw
                recentJobs = top.filterNot { com.drtamphuc.aiteam.os.data.TrangThaiViec.laTuDong(it.title) } // máy tự làm, không phải việc đã giao
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    val w = api.getObject("/api/wellness")
                    val m = w.optJSONObject("metrics")
                    WellnessSnap(
                        water = w.optInt("water", 0),
                        screenMin = w.optInt("effectiveScreenMin", w.optInt("screenMinutes", 0)),
                        breaks = w.optInt("breaksTaken", 0),
                        steps = m?.optString("steps").orEmpty(),
                        sleep = m?.optString("sleepHours").orEmpty(),
                    )
                }
            }.onSuccess { wellness = it }
            runCatching {
                withContext(Dispatchers.IO) {
                    // Cùng cách đếm với màn Thông báo: bỏ cái đã xoá, đã xem (máy chủ ghi mốc thời gian) và đã ẩn ở máy nào đó.
                    val a = api.getObject("/api/notify/feed?after=0&all=1").optJSONArray("items")
                    val hidden = InboxStore.hidden(context)
                    (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it) }
                        .count { !it.has("xem") && !it.has("xoa") && "p:${it.optLong("id")}" !in hidden }
                }
            }.onSuccess { unread = it }
            delay(45_000)
        }
    }

    val today = LocalDate.now()
    val waiting = notes.count { it.dirty } + tasks.count { it.pendingSync } + recordings.count { !it.uploaded }
    val chuanMay = com.drtamphuc.aiteam.os.Edition.chuan(context)
    val donGian = com.drtamphuc.aiteam.os.launcher.CheDo.doc(context)
    val error = repository.lastError.takeIf { !chuanMay }
    val weekday = today.format(DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("vi"))).replaceFirstChar { it.uppercase() }
    val dayMonth = today.format(DateTimeFormatter.ofPattern("d 'tháng' M", Locale.forLanguageTag("vi")))
    val lunar = remember(today) { Lunar.of(today.dayOfMonth, today.monthValue, today.year) }
    val term = remember(today) { Lunar.term(today.dayOfMonth, today.monthValue, today.year) }
    val hour = java.time.LocalTime.now().hour
    val greeting = brain?.greeting?.takeIf { it.isNotBlank() && !com.drtamphuc.aiteam.os.Edition.chuan(context) } ?: com.drtamphuc.aiteam.os.Edition.loiChao(context, hour)
    val hiddenHints = remember(brain) { com.drtamphuc.aiteam.os.data.PrefSync.hiddenHints(context) }
    val cards = brain?.cards.orEmpty().filter { it.id !in hiddenHints }
    val wide = isWide()
    val troi = NenTroi.troiTu(brain?.weather)
    val canh = remember(Look.nen, Look.skin, troi, hour) { NenTroi.canh(Look.nen, troi, hour, Look.skin.main.toArgb()) }
    var chonNen by remember { mutableStateOf(false) }
    if (chonNen) ChonNenDialog(troi) { chonNen = false }

    fun quickPrompt(prompt: String) {
        Handoff.text = prompt
        go(Screen.ASSISTANT)
    }

    var deskOpen by remember { mutableStateOf(false) }
    var deviceDesk by remember { mutableStateOf(Desk()) }
    if (localMode) LaunchedEffect(localRevision, tracked, notes, today, LichMayState.tick) {
        while (true) {
            deviceDesk = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val event = com.drtamphuc.aiteam.os.device.LichMay.trongNgay(context, LocalDate.now())
                    .filter { !it.caNgay && it.batDau - now in 0L..21600000L }.minByOrNull { it.batDau }?.tieu
                DeviceDesk.load(context, tracked, notes.filterNot { it.deleted }.map { it.text }, event)
            }
            delay(60000)
        }
    }
    val desk = if (localMode) deviceDesk else brain?.desk
    if (deskOpen && desk != null) DeskDialog(desk, localMode, saving, { deskOpen = false }, {
        deskOpen = false
        quickPrompt(it)
    }) { id, action, text, done ->
        if (!localMode) respond(id, action, text, done)
        else if (!saving) {
            saving = true
            scope.launch {
                try {
                    if (withContext(Dispatchers.IO) { DeviceDesk.update(context, action, id, text) }) {
                        localRevision++
                        done()
                    } else android.widget.Toast.makeText(context, "Chưa lưu được sổ tay", android.widget.Toast.LENGTH_SHORT).show()
                } finally { saving = false }
            }
        }
    }

    val running = recentJobs.count { it.status in setOf("running", "working", "queued", "pending") }

    var edit by remember { mutableStateOf(false) }
    var addWidget by remember { mutableStateOf(false) }
    if (addWidget) AddWidgetDialog { addWidget = false }
    WidgetHostLifecycle()
    LaunchedEffect(Unit) { HomeLayout.load(context); HomeProfile.load(context); BriefingPrefs.load(context) }
    var moHoSo by remember { mutableStateOf(false) }
    if (moHoSo) HomeProfileDialog { moHoSo = false }
    val launcher = remember { com.drtamphuc.aiteam.os.launcher.PaosLauncher.isDefault(context) }
    // Cử chỉ Trang chủ (như launcher): kéo xuống ở đầu trang = rèm thông báo, vuốt lên ở cuối trang = ngăn ứng dụng.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pullLimit = with(density) { 90.dp.toPx() }
    val gestures = remember(launcher) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var pull = 0f
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.Drag) { if (consumed.y != 0f) pull = 0f else pull += available.y }
                return androidx.compose.ui.geometry.Offset.Zero
            }
            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                val p = pull; pull = 0f
                if (p > pullLimit) { if (!com.drtamphuc.aiteam.os.launcher.GestureBar.openNotifications(context)) go(Screen.INBOX) }
                else if (p < -pullLimit) go(Screen.DRAWER)
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    CuonVeDau(HomeScroll.state)
    TrangKinh(canh) {
    Column(Modifier.fillMaxSize()) {
        val phutNay by androidx.compose.runtime.produceState(java.time.LocalDateTime.now()) { while (true) { kotlinx.coroutines.delay(60_000); value = java.time.LocalDateTime.now() } }
        val lopNay = remember(HocState.tick, phutNay) { com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(context).dangHoc(phutNay) }
        val tanHoc = remember(HocState.tick, phutNay) { com.drtamphuc.aiteam.os.hoc.KetThucLop.tai(context).filter { it.tuBot && !it.an } }
        TheoDoiTanHoc()
        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.weight(1f).fillMaxWidth().nestedScroll(gestures),
            state = HomeScroll.state,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = if (wide) 24.dp else 16.dp, vertical = 12.dp),
        ) {
            // Mỗi khối tự mang khoảng cách của nó: khối đang không có gì để hiện thì không để lại chỗ trống.
            fun khoi(key: String, noi: @Composable () -> Unit) = item(key) { KhoiTrang(noi) }
            val chuan = com.drtamphuc.aiteam.os.Edition.chuan(context)
            val xung = if (chuan) "bạn" else "sếp"
            // Chưa chọn nơi sao lưu thì gỡ app là mất dữ liệu: nhắc ngay đầu trang, để sau được.
            // 1. Tờ lịch bloc: ngày dương thật lớn, âm lịch, tiết khí, lời chào và trợ lý. Đây là điểm nhấn duy nhất của trang.
            val hero: @Composable () -> Unit = {
                // Lịch Google/lịch máy của người dùng (đọc trên máy, không cần API) ghép với việc trong sổ.
                val lichMay = remember(today, com.drtamphuc.aiteam.os.ui.LichMayState.tick, HocState.tick) {
                    com.drtamphuc.aiteam.os.hoc.KetThucLop.let { it.conLai(com.drtamphuc.aiteam.os.device.LichMay.trongNgay(context, today), it.khoaXong(context, today)) }
                }
                val dl = remember(tasks, today, lichMay) {
                    val goc = DayLine.events(tasks, today)
                    val z = java.time.ZoneId.systemDefault()
                    val them = lichMay.filter { !it.caNgay }.map { e -> java.time.Instant.ofEpochMilli(e.batDau).atZone(z).let { val bd = it.hour * 60 + it.minute; DayEvent(bd, com.drtamphuc.aiteam.os.hoc.LichTruong.tach(e.tieu).mon, bd + ((e.ketThuc - e.batDau) / 60_000).toInt().coerceAtLeast(15)) } }
                    (goc.first + them).sortedBy { it.minutes } to goc.second
                }
                val denHan = DayLine.hanHomNay(tasks, today)
                DayLineHero(
                    weekday = weekday,
                    dateLine = dayMonth,
                    lunar = Lunar.label(lunar) + " · Tiết " + term,
                    // Sắp vào lớp mà chào "nghỉ ngơi chút nhé" thì vô duyên: có buổi học thì nói buổi học trước.
                    greeting = lopNay?.let { b -> if (phutNay.toLocalTime().let { it.hour * 60 + it.minute } < b.bd) "Chuẩn bị vào lớp nhé" else "Đang giờ học, tập trung nhé" } ?: greeting,
                    status = when {
                        running > 0 -> "Em đang làm $running việc cho $xung."
                        denHan > 0 -> "Hôm nay có $denHan việc đến hạn."
                        tasks.isNotEmpty() -> "Còn ${tasks.size} việc chưa hoàn thành."
                        else -> "${xung.replaceFirstChar { it.uppercase() }} cần gì cứ nói với em."
                    } + (brain?.weather?.takeIf { it.isNotBlank() }?.let { " Trời $it." } ?: ""),
                    events = dl.first, allDay = dl.second, lichCaNgay = lichMay.count { it.caNgay },
                    unread = unread, online = error == null, wide = wide,
                    weather = brain?.weather.orEmpty(),
                    robot = {
                        PaosRobot(
                            if (error != null) RobotState.OFFLINE
                            else if (update is Updater.State.Downloading || recording != null || running > 0) RobotState.THINKING
                            else RobotState.IDLE,
                            if (wide) 60.dp else 46.dp,
                        ) { go(Screen.ASSISTANT) }
                    },
                    onBell = { go(Screen.INBOX) },
                    onSettings = { go(Screen.SETTINGS) },
                    canh = canh, onNen = { chonNen = true },
                )
            }
            val approvalsRow: @Composable () -> Unit = { if (gates > 0 || edit) ApprovalBar(gates) { go(Screen.APPROVALS) } }
            val statsRow: @Composable () -> Unit = {
                if (tasks.isNotEmpty() || running > 0 || unread > 0 || edit) DaiSo(listOf(
                    Triple(tasks.size, "việc") { go(Screen.TASKS) }, Triple(running, "đang làm") { go(Screen.TEAM) }, Triple(unread, "tin mới") { go(Screen.INBOX) }))
            }
            val recentJobsCard: @Composable () -> Unit = {
                Panel {
                    WidgetTitle(R.drawable.lu_bot, "Đội AI vừa làm", "")
                    recentJobs.take(3).forEach { j ->
                        val stLabel = j.nhan?.let { com.drtamphuc.aiteam.os.data.TrangThaiViec.gon(it, 34) } ?: when (j.status) { "done" -> "Xong"; "running", "working" -> "Đang làm"; "await" -> "Chờ duyệt"; "error", "failed" -> "Lỗi"; "stale" -> "Đã dừng"; else -> "Đang chờ" }
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(j.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(stLabel, style = MaterialTheme.typography.labelMedium,
                                color = if (j.status == "done") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (recentJobs.isEmpty()) Text("Việc PAOS làm trên máy chủ sẽ hiện ở đây.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ go(Screen.TEAM) }) { Text("Xem tất cả việc") }
                }
            }
            // Chạm đúp vào vùng trống của tờ lịch = khoá màn hình (khi PAOS là launcher và Trợ năng đang bật).
            val heroBox: @Composable (Modifier) -> Unit = { m ->
                Box(m.pointerInput(launcher) {
                    detectTapGestures(onLongPress = { edit = true }, onDoubleTap = {
                        if (launcher && !com.drtamphuc.aiteam.os.launcher.GestureBar.lockScreen())
                            android.widget.Toast.makeText(context, "Bật Trợ năng PAOS (Cài đặt → Cử chỉ) để chạm đúp khoá màn hình", android.widget.Toast.LENGTH_SHORT).show()
                    })
                }) { hero() }
            }
            if (wide) {
                // Máy tính bảng: tờ lịch bên trái, cột việc chờ duyệt và ba thẻ số bên phải; không dùng IntrinsicSize.Min để tránh cắt đáy đồng hồ khi lời chào xuống 2 dòng.
                khoi("almanac-wide") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        heroBox(Modifier.weight(1.15f))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (chuan) StartCard(go) else {
                                if (HomeLayout.on(HomeBlock.DUYET)) approvalsRow()
                                if (HomeLayout.on(HomeBlock.SO)) statsRow()
                                recentJobsCard()
                            }
                        }
                    }
                }
            } else khoi("almanac") { heroBox(Modifier) }
            if (!donGian && HomeProfile.showCard && HomeProfile.selected != null) khoi("ho-so") {
                Panel(onClick = { moHoSo = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NenIcon(R.drawable.lu_layout_grid, Mau.Lam, 46.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("KHÔNG GIAN CỦA BẠN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(HomeProfile.displayName(HomeProfile.selected), style = MaterialTheme.typography.titleMedium)
                            Text(HomeProfile.description(HomeProfile.selected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton({ moHoSo = true }) { Text("Đổi") }
                    }
                }
            }
            if (hour in 4..10 || (hour >= 20 && !com.drtamphuc.aiteam.os.ngay.Ngay.daKhep(context, today))) khoi("nhipNgay") { TheNhipNgay(go) }
            val viecTiep = tasks.filter { !it.done && it.due.isNotBlank() }
                .minByOrNull { it.due }
            // Sắp vào lớp hoặc đang học thì thẻ học lên đầu, có nút Vào lớp / Ghi bài ngay tay.
            if (tanHoc.isNotEmpty()) khoi("tan-hoc") { TheTanHoc(tanHoc, go) }
            if (lopNay != null && HomeLayout.on(HomeBlock.HOC)) khoi("nhip-hoc") { TheHoc(tasks, go) }
            // PAOS Briefing: một thẻ đầu trang gom chờ duyệt, việc gần hạn, việc AI + nghe điểm tin 45 giây.
            if (BriefingPrefs.hien(today.toString())) khoi("paos-briefing") {
                // Việc đã xong chỉ hiện trong 3 giờ và tự ẩn khi sếp bấm "✕ Ẩn" (21/12: việc xong cũ nằm mãi trên thẻ).
                val xong = chonVuaXong(recentJobs.filter { it.status == "done" && it.nhan == null }.map { ViecXong(it.id, it.title, it.xongLuc) }.filterNot { com.drtamphuc.aiteam.os.data.TrangThaiViec.laTuDong(it.ten) }, System.currentTimeMillis(), BriefingPrefs.anAi)
                val vuaXong = xong?.ten
                val hanDep = viecTiep?.let { com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(it.due) }
                val triage = briefingTriage(gates, viecTiep?.title, hanDep, running, vuaXong)
                ThePaosBriefing(
                    triage = triage,
                    dangDoc = dangDocBriefing != null,
                    onNghe = {
                        val lich = com.drtamphuc.aiteam.os.hoc.KetThucLop.let { it.conLai(com.drtamphuc.aiteam.os.device.LichMay.trongNgay(context, today), it.khoaXong(context, today)) }
                        val loi = LoiNoi.diemTin(com.drtamphuc.aiteam.os.Edition.loiChao(context, hour), com.drtamphuc.aiteam.os.Edition.xung(context), today,
                            java.time.LocalTime.now().let { it.hour * 60 + it.minute }, LoiNoi.buoiHomNay(tasks, lich, today), lich.filter { it.caNgay }.map { it.tieu },
                            gates, tasks.filter { !it.done }.map { it.title to it.due }, running, vuaXong, brain?.weather)
                        loaBriefing.toggle("briefing", loi)
                    },
                    onMic = { Handoff.listen = true; go(Screen.ASSISTANT) },
                    onDuyet = { go(Screen.APPROVALS) },
                    onXongViec = viecTiep?.let { v -> { scope.launch { repository.completeTask(v) } } },
                    onMoViec = { go(Screen.TASKS) },
                    onXemAi = { go(Screen.TEAM) },
                    onAnDongAi = xong?.let { x -> { BriefingPrefs.anViecAi(context, x.id) } },
                    onAnHomNay = { BriefingPrefs.anHomNay(context, today.toString()) },
                    onTatThe = { BriefingPrefs.datTat(context, true) },
                    sapHoc = lopNay?.let { b -> java.time.LocalTime.now().let { it.hour * 60 + it.minute }.let { p -> if (p < b.bd) "Còn ${b.bd - p} phút vào lớp ${b.mon}" else "Đang học ${b.mon}" } },
                )
            }
            // Chủ động có chừng mực: đúng một đề xuất mỗi lúc.
            if (HomeLayout.on(HomeBlock.NHAC) && !donGian) khoi("de-xuat") { TheDeXuat(repository, tasks, cards, { id, action -> respond(id, action) }, go) }
            // U02 lịch trùng giờ + C04 việc phát hiện có đoạn nguồn (tự ẩn khi không có)
            if (!chuan && !donGian) khoi("may-chu-hom-nay") {
                TheMayChuHomNay(onXuLy = { prompt -> Handoff.text = prompt; go(Screen.ASSISTANT) })
            }
            if (chuan && !wide) khoi("bat-dau") { StartCard(go) }
            if (edit) khoi("edit-bar") {
                Panel {
                    Text("Đang sắp xếp Trang chủ", style = MaterialTheme.typography.titleSmall)
                    Text("Kéo ⠿ lên/xuống hoặc dùng mũi tên để đổi chỗ. Chọn Gọn / Vừa / Rộng để đổi cỡ thẻ. Giữ tờ lịch để vào lại chế độ này.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!BriefingPrefs.hien(today.toString())) androidx.compose.material3.OutlinedButton({ BriefingPrefs.datTat(context, false) }) { Text("Hiện lại thẻ PAOS Briefing") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton({ addWidget = true }) { Text("Thêm widget") }
                        androidx.compose.material3.Button({ edit = false }) { Text("Xong") }
                    }
                }
            }

            // 4. Cập nhật / ghi âm nền (chỉ khi có)
            when (val u = update) {
                is Updater.State.Available -> khoi("upd") { UpdateCard(u.release) }
                is Updater.State.Failed -> khoi("upd-err") { UpdateCard(u.release, u.reason) }
                is Updater.State.Downloading -> khoi("upd-dl") {
                    Panel {
                        Text("Đang tải PAOS ${u.release.version}  ${u.percent}%", style = MaterialTheme.typography.titleSmall)
                        LinearProgressIndicator(progress = { u.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                }
                is Updater.State.Installing -> khoi("upd-ins") { Panel { Text("Đang cài PAOS ${u.release.version}…", style = MaterialTheme.typography.titleSmall); Text(MEO_CAI, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                Updater.State.Idle -> Unit
            }
            if (recording != null) khoi("rec-active") {
                Panel(onClick = { go(Screen.RECORD) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Dot(Brand.Seal)
                        Text("Đang ghi âm nền · Chạm để mở hoặc đánh dấu mốc", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            // 7. Việc hôm nay + Đội AI vừa làm (ngắn, tối đa 3 dòng mỗi khối)
            val tasksCard: @Composable () -> Unit = {
                Panel {
                    WidgetTitle(R.drawable.lu_list_todo, "Việc hôm nay", if (tasks.size > 3) "+${tasks.size - 3}" else "")
                    tasks.take(3).forEach { task ->
                        val late = (DueDates.daysLeft(task.due, today) ?: 1) < 0
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(false, { scope.launch { repository.completeTask(task); SyncWorker.soon(context) } }, Modifier.nhan("Đánh dấu xong ${task.title}"))
                            Text(task.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(DueDates.label(task.due, today), style = MaterialTheme.typography.bodySmall,
                                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (tasks.isEmpty()) Text("Chưa có việc mở.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ go(Screen.TASKS) }) { Text("Mở sổ việc") }
                        if (tracked.isNotEmpty()) TextButton({ trackingOpen = true }) { Text("Theo dõi từng bước (${tracked.size})") }
                    }
                }
            }
            // Các khối theo thứ tự sếp xếp (Cài đặt → Sắp xếp Trang chủ, hoặc nút cuối trang)
            (if (edit) HomeLayout.order else HomeLayout.visible().filter(com.drtamphuc.aiteam.os.launcher.CheDo::hienKhoi)).forEachIndexed { idx, bid ->
                if (edit) khoi("edit-$bid") { EditStrip(bid, idx, HomeLayout.order.lastIndex) }
                if (!HomeLayout.on(bid)) return@forEachIndexed
                val sz = HomeLayout.size(bid)
                if (sz == 0 && !edit && !bid.startsWith("w:")) {
                    khoi("gon-$bid") { CollapsedCard(HomeLayout.label(bid)) { HomeLayout.setSize(context, bid, 1) } }
                    return@forEachIndexed
                }
                val b = HomeLayout.block(bid)
                if (b == null) { khoi("w-$bid") { WidgetCard(bid, sz) }; return@forEachIndexed }
                when (b) {
                    HomeBlock.HOC -> if (lopNay == null) khoi("nhip-hoc") { TheHoc(tasks, go) }
                    HomeBlock.DUYET -> if (!wide && !chuan) khoi("approvals") { approvalsRow() }
                    HomeBlock.SO -> if (!wide && !chuan) khoi("stats") { statsRow() }
                    HomeBlock.NHAC -> {
                    if (desk != null) khoi("nhac-nhom") {
                        Column(Modifier.fillMaxWidth().animateContentSize()) {
                            if (desk != null) {
                                val cs = MaterialTheme.colorScheme
                                val spec = Look.spec
                                val isDarkCard = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
                                val cardBg = if (isDarkCard) Color(0xFF121A17) else Color(0xFFFFFFFF)
                                val badgeBg = cs.primary.copy(alpha = if (isDarkCard) 0.22f else 0.12f)
                                val borderCol = if (isDarkCard) Color.White.copy(alpha = 0.09f) else cs.outlineVariant.copy(alpha = 0.55f)
                                Box(Modifier.fillMaxWidth()) {
                                    if (desk.notes.isEmpty()) {
                                        Surface(
                                            onClick = { deskOpen = true },
                                            shape = RoundedCornerShape(spec.cardDp.dp),
                                            color = cardBg,
                                            shadowElevation = 0.dp,
                                            border = if (spec.borderDp <= 0f) null else BorderStroke(spec.borderDp.dp, borderCol),
                                            modifier = Modifier.fillMaxWidth().paosPressScale(haptic = true),
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                PaosIconBadge(icon = R.drawable.lu_wand_sparkles, size = 32.dp, iconSize = 16.dp, tint = cs.primary)
                                                Text(
                                                    desk.plans.firstOrNull()?.let { "Chuẩn bị · ${it.title}" } ?: "Sổ tay trợ lý",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = cs.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Surface(shape = CircleShape, color = badgeBg) {
                                                    Text(
                                                        "+ Ghi nhớ",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = cs.primary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Panel(onClick = { deskOpen = true }) {
                                            WidgetTitle(R.drawable.lu_wand_sparkles, "Sổ tay trợ lý", "${desk.notes.size} ghi nhớ  ›")
                                            Text(desk.plans.firstOrNull()?.let { "Chuẩn bị · " + it.title } ?: "Lập kế hoạch hoặc thêm điều cần nhớ", maxLines = 2)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    }
                    HomeBlock.GHIM -> khoi("ghim-app") { PinnedAppsRow(if (sz == 2) (if (wide) 12 else 8) else if (wide) 8 else 5) }
                    HomeBlock.LOI_TAT -> {
                    // 6. Lối tắt dùng nhiều
                    khoi("quick-tiles") {
                        // Chưa nối máy chủ thì không bày ô chỉ gặp lời "chưa đăng nhập".
                        val chuaNoi = com.drtamphuc.aiteam.os.Edition.chuan(LocalContext.current)
                        val defaultTiles = if (chuaNoi) listOf(
                            Triple(R.drawable.ap_ghi_am, "Ghi âm", Screen.RECORD), Triple(R.drawable.ap_ghi_chu, "Ghi chú", Screen.NOTES),
                            Triple(R.drawable.ap_cuoc_hop, "Buổi học", Screen.LESSON), Triple(R.drawable.ap_quet, "Quét chữ", Screen.SCAN),
                            Triple(R.drawable.ap_ky_uc, "Ký Ức", Screen.KHONG_GIAN), Triple(R.drawable.ap_y_khoa, "Y khoa", Screen.KNOWLEDGE),
                            Triple(R.drawable.ap_hiu, "HIU TMC", Screen.HIU), Triple(R.drawable.ap_cho, "Kỹ năng", Screen.CHO),
                        ) else listOf(
                            Triple(R.drawable.ap_ghi_am, "Ghi âm", Screen.RECORD), Triple(R.drawable.ap_ghi_chu, "Ghi chú", Screen.NOTES),
                            Triple(R.drawable.ap_van_phong, "Văn phòng", Screen.OFFICE), Triple(R.drawable.ap_thu_muc, "Thư mục", Screen.FOLDER),
                            Triple(R.drawable.ap_quet, "Quét chữ", Screen.SCAN), Triple(R.drawable.ap_y_khoa, "Y khoa", Screen.MEDICAL),
                            Triple(R.drawable.ap_studio, "Studio", Screen.STUDIO), Triple(R.drawable.ap_pc, "Máy tính", Screen.PC),
                        )
                        // Đã tự xếp trang ứng dụng thì lối tắt theo đúng trang đầu của người dùng.
                        val tuXep = com.drtamphuc.aiteam.os.launcher.TrangApp.run { nap(context); bo.takeIf { it != com.drtamphuc.aiteam.os.launcher.BoTrang.MAC_DINH } }
                        if (donGian || (tuXep != null && HomeProfile.selected == null)) {
                            val ds = appEntries(go).filterNot { it.cho && com.drtamphuc.aiteam.os.Edition.congKhai(context) }
                            val ten = if (donGian) com.drtamphuc.aiteam.os.launcher.CheDo.APP.filter { it != "Cài đặt" } else tuXep!!.trang[0].o.flatMap { it.app }
                            val per = soCotLoiTat(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ten.mapNotNull { t -> ds.firstOrNull { it.label == t } }.take(8).chunked(per).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        row.forEach { a -> QuickTile(a.icon, a.label, Modifier.weight(1f).paosPressScale(enabled = true, haptic = true), a.open) }
                                        repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            return@khoi
                        }
                        val tiles = if (HomeProfile.selected == null) defaultTiles else HomeProfile.pins.mapNotNull { id ->
                            HomeProfile.tools.firstOrNull { it.id == id }?.let { tool ->
                                val icon = defaultTiles.firstOrNull { it.third == tool.screen }?.first ?: when (tool.screen) {
                                    Screen.TASKS -> R.drawable.ap_viec_hom_nay
                                    Screen.TEAM -> R.drawable.ap_viec
                                    Screen.LESSON -> R.drawable.ap_cuoc_hop
                                    Screen.SCHEDULES -> R.drawable.ap_tu_chay
                                    else -> R.drawable.ap_tro_ly
                                }
                                Triple(icon, tool.label, tool.screen)
                            }
                        }
                        val per = soCotLoiTat(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            tiles.chunked(per).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEach { (ic, lb, sc) -> QuickTile(ic, lb, Modifier.weight(1f).paosPressScale(enabled = true, haptic = true)) { go(sc) } }
                                }
                            }
                        }
                    }

                    }
                    HomeBlock.VIEC -> {
                    if (wide) khoi("tasks-card") { PaosStaggerItem(1) { tasksCard() } }
                    else {
                        khoi("tasks-card") { PaosStaggerItem(1) { tasksCard() } }
                        // Chưa có việc nào thì đừng để một thẻ trống chiếm nửa màn.
                        if (recentJobs.isNotEmpty() || edit) khoi("jobs-card") { PaosStaggerItem(2) { recentJobsCard() } }
                    }

                    }
                    HomeBlock.SUC_KHOE -> {
                    // 8. Sức khoẻ hôm nay
                    wellness?.let { w ->
                        khoi("wellness-card") {
                            Panel {
                                WidgetTitle(R.drawable.lu_activity, "Sức khoẻ hôm nay", "Nước ${w.water}/8 cốc")
                                Text(buildList {
                                    add("Màn hình ${w.screenMin} phút"); add("Nghỉ mắt ${w.breaks} lần")
                                    if (w.steps.isNotBlank()) add("${w.steps} bước"); if (w.sleep.isNotBlank()) add("Ngủ ${w.sleep} giờ")
                                }.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton({
                                        wellness = w.copy(water = (w.water + 1).coerceAtMost(24))
                                        scope.launch(Dispatchers.IO) { runCatching { Api(context.applicationContext).post("/api/wellness", JSONObject().put("action", "water").put("delta", 1)) } }
                                    }) { Text("+1 cốc nước") }
                                    OutlinedButton({
                                        wellness = w.copy(breaks = w.breaks + 1)
                                        scope.launch(Dispatchers.IO) { runCatching { Api(context.applicationContext).post("/api/wellness", JSONObject().put("action", "break_done")) } }
                                    }) { Text("Đã nghỉ mắt") }
                                }
                            }
                        }
                    }

                    }
                    HomeBlock.CHIP -> Unit
                }
            }
            if (!donGian) { khoi("nhacSaoLuu") { NhacSaoLuu() }
            khoi("launcher-thuong") { LauncherCard(compact = true) } }
            khoi("sap-xep") {
                val soDaLam = remember(phutNay) { com.drtamphuc.aiteam.os.ngay.NhatKy.homNay(context).size }
                val xuyen = LocalNenXuyen.current
                FlowRow(Modifier.fillMaxWidth().then(if (xuyen) Modifier.clip(RoundedCornerShape(24.dp)).nenKinh(MaterialTheme.colorScheme.surface.copy(alpha = com.drtamphuc.aiteam.os.launcher.NenMan.dac(.9f).coerceAtLeast(.5f))) else Modifier), horizontalArrangement = Arrangement.Center) {
                    if (soDaLam > 0) TextButton({ go(Screen.NHAT_KY) }) { Text("PAOS đã làm gì hôm nay ($soDaLam)") }
                    if (!donGian) TextButton({ edit = !edit }) { Text(if (edit) "Xong sắp xếp" else "Sắp xếp Trang chủ") }
                    if (!edit) TextButton({ com.drtamphuc.aiteam.os.launcher.CheDo.dat(context, !donGian) }) { Text(if (donGian) "Chế độ đầy đủ" else "Chế độ đơn giản") }
                    TextButton({ go(Screen.DRAWER) }) { Text("Tất cả ứng dụng") }
                }
            }

            // 9. Đồng bộ ngoại tuyến (chỉ hiện khi có mục chờ gửi hoặc lỗi)
            if (waiting > 0 || error != null) khoi("sync-status") {
                Panel {
                    WidgetTitle(R.drawable.lu_upload, if (waiting > 0) "$waiting mục chờ gửi" else "Chưa nối được máy chủ", "")
                    Text(
                        if (error?.contains("đăng nhập") == true) "Cần đăng nhập lại một lần để đồng bộ." else "Dữ liệu vẫn an toàn trên máy, có mạng sẽ tự gửi.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row {
                        TextButton({ scope.launch { repository.sync(); tick++ } }) { Text("Đồng bộ ngay") }
                        if (error?.contains("đăng nhập") == true) TextButton({ openWeb(context, "/") }) { Text("Đăng nhập") }
                    }
                }
            }
        }

        // 10. Ô hỏi + mic luôn nằm sẵn trong tầm chạm (ghim dưới cùng, gọn thoáng không che nội dung; tối ưu màn ngoài điện thoại gập)
        val hep = isHep()
        val xuyen = LocalNenXuyen.current
        Surface(color = if (xuyen) Color.Transparent else MaterialTheme.colorScheme.background, shadowElevation = 0.dp) {
            Column(Modifier.fillMaxWidth()) {
            if (!xuyen) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Column(Modifier.fillMaxWidth().padding(horizontal = when { wide -> 24.dp; hep -> 10.dp; else -> 16.dp }, vertical = if (hep) 8.dp else 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (hep) 8.dp else 10.dp)) {
                    Surface(
                        onClick = { go(Screen.ASSISTANT) },
                        shape = CircleShape, modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (xuyen) com.drtamphuc.aiteam.os.launcher.NenMan.dac(.9f).coerceAtLeast(.5f) else 1f),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    ) {
                        Row(Modifier.padding(horizontal = if (hep) 14.dp else 18.dp, vertical = if (hep) 11.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Lu(R.drawable.lu_sparkles, Modifier.size(if (hep) 18.dp else 20.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(if (hep) 8.dp else 10.dp))
                            Text(
                                if (hep) "Hỏi PAOS…" else "Hỏi hoặc giao việc…",
                                style = if (hep) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        onClick = { Handoff.listen = true; go(Screen.ASSISTANT) },
                        shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) { Lu(R.drawable.lu_mic, Modifier.padding(if (hep) 11.dp else 14.dp).size(if (hep) 20.dp else 24.dp), label = "Nói với PAOS") }
                }
            }
            }
        }
    }
    }
}

/** Xếp dọc nội dung một khối và chỉ thêm khoảng cách khi khối thật sự có gì để hiện. */
@Composable
internal fun KhoiTrang(noi: @Composable () -> Unit) = androidx.compose.ui.layout.Layout(noi) { do_, c ->
    val ps = do_.map { it.measure(c.copy(minHeight = 0)) }
    val cao = ps.sumOf { it.height }
    layout(c.maxWidth, if (cao == 0) 0 else cao + 12.dp.roundToPx()) { var y = 0; ps.forEach { it.placeRelative(0, y); y += it.height } }
}

/** Ba con số trong ngày trên một dải mỏng; chạm số nào mở đúng nơi đó. */
@Composable
internal fun DaiSo(ds: List<Triple<Int, String, () -> Unit>>) = Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(Look.spec.cardDp.dp), color = MaterialTheme.colorScheme.surface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ds.forEach { (so, ten, mo) ->
            Row(Modifier.weight(1f).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = mo).heightIn(min = 52.dp).padding(horizontal = 6.dp), Arrangement.Center, Alignment.CenterVertically) {
                Text("$so", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (so > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(" $ten", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Hàng duyệt đồng bộ ColorOS 15 / One UI 7: bề mặt đục 100%, không bóng đục, huy hiệu icon rõ ràng. */
@Composable
private fun ApprovalBar(count: Int, open: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val spec = Look.spec
    val isDark = scheme.background.red < 0.15f && scheme.background.green < 0.15f && scheme.background.blue < 0.15f
    val hot = count > 0
    val cardBg = if (hot) Brand.Seal else if (isDark) Color(0xFF121A17) else Color(0xFFFFFFFF)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.55f)
    Surface(
        onClick = open,
        modifier = Modifier.fillMaxWidth().paosPressScale(haptic = true),
        shape = RoundedCornerShape(spec.cardDp.dp),
        color = cardBg,
        shadowElevation = 0.dp,
        contentColor = if (hot) Color.White else scheme.onSurface,
        border = if (hot || spec.borderDp <= 0f) null else BorderStroke(spec.borderDp.dp, borderCol),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = if (hot) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (hot) {
                Box(
                    Modifier.size(34.dp).background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(count.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
            } else {
                PaosIconBadge(icon = R.drawable.lu_circle_check, size = 34.dp, iconSize = 18.dp, tint = scheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (hot) "$count việc chờ duyệt" else "Không có việc chờ duyệt",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (hot) Color.White else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimatedVisibility(
                    visible = hot,
                    enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                ) {
                    Text("Lệnh và phương án đang chờ duyệt", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
                }
            }
            if (hot) {
                Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.2f)) {
                    Text(
                        "Duyệt",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Lu(R.drawable.lu_chevron_right, Modifier.size(18.dp), tint = if (hot) Color.White.copy(alpha = 0.85f) else scheme.onSurfaceVariant)
        }
    }
}

/**
 * Tờ lịch bloc của PAOS: ngày dương thật lớn bên trái như lịch treo tường xé từng tờ,
 * thứ, âm lịch và tiết khí bên phải, dưới là lời chào. Robot ngồi góc phải.
 */
@Composable
private fun AlmanacHero(
    day: Int, weekday: String, month: String, lunar: String, term: String,
    greeting: String, status: String, online: Boolean, wide: Boolean,
    robot: @Composable () -> Unit, settings: () -> Unit,
) {
    val deep = Color(0xFF084C3F)
    val soft = Color.White.copy(alpha = 0.86f)
    Surface(
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 26.dp, bottomEnd = 26.dp),
        color = Brand.Jade, contentColor = Color.White,
    ) {
        Column {
            // Gáy lịch: dải tối có hai lỗ ghim, trạng thái máy chủ và nút cài đặt
            Row(Modifier.fillMaxWidth().background(deep).padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(Brand.Paper, CircleShape))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(9.dp).background(Brand.Paper, CircleShape))
                Spacer(Modifier.weight(1f))
                Dot(if (online) Color(0xFF7FE0B0) else Brand.Warn)
                Spacer(Modifier.width(6.dp))
                Text(LoiPaos.trangThai(com.drtamphuc.aiteam.os.Edition.chuan(LocalContext.current), online), style = MaterialTheme.typography.labelMedium, color = soft)
                IconButton(settings, Modifier.size(40.dp)) { Lu(R.drawable.lu_settings, Modifier.size(18.dp), tint = soft, label = "Cài đặt") }
            }
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    day.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (wide) 108.sp else 80.sp,
                        lineHeight = if (wide) 108.sp else 80.sp,
                        letterSpacing = (-2).sp,
                    ),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(weekday, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    Text(month, style = MaterialTheme.typography.bodyMedium, color = soft)
                    Text(lunar, style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(term, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFFF6D9A8))
                }
                robot()
            }
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.22f)))
                Spacer(Modifier.height(6.dp))
                Text(greeting, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text(status, style = MaterialTheme.typography.bodyMedium, color = soft)
            }
        }
    }
}

/** Lối tắt lớn (cao 80dp): dễ bấm trên cả điện thoại và máy tính bảng. */
@Composable
private fun QuickTile(@DrawableRes icon: Int, label: String, modifier: Modifier, open: () -> Unit) {
    Column(modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = open).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HinhApp(icon, 60.dp)
        Spacer(Modifier.height(7.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
    }
}

/** Khu ứng dụng đầy đủ: 17 phân hệ đồng bộ toàn diện với bản Web. */
@Composable
fun AppsScreen(go: (Screen) -> Unit) {
    val cot = if (isWide()) 8 else 4
    val donGian = com.drtamphuc.aiteam.os.launcher.CheDo.doc(LocalContext.current)
    var sap by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(sap) { sap = false }
    Page(
        title = "Ứng dụng",
        headerActions = {
            IconButton(onClick = { go(Screen.ACCOUNT) }, modifier = Modifier.size(40.dp)) {
                Lu(R.drawable.lu_user, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant, label = "Tài khoản")
            }
            IconButton(onClick = { go(Screen.SETTINGS) }, modifier = Modifier.size(40.dp)) {
                Lu(R.drawable.lu_settings, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant, label = "Cài đặt")
            }
        },
    ) {
        item {
            val ctx = LocalContext.current
            // Bản phổ thông không có máy chủ riêng: ô bấm vào chỉ gặp lời từ chối thì đừng bày ra.
            val ds = appEntries(go).filterNot { it.cho && com.drtamphuc.aiteam.os.Edition.congKhai(ctx) }
            CacTrangApp(ds, sap) { sap = it }
        }
        if (!donGian && !sap) deviceAppsSection(cot)
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun UpdateCard(r: Updater.Release, error: String? = null) {
    val context = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Lu(R.drawable.lu_rocket, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Có PAOS ${r.version}", style = MaterialTheme.typography.titleSmall)
            }
            Text(r.notes, style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Button(
                { Updater.start(context, r) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onPrimary, contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                val ready = remember(r.code) { Updater.readyFile(context, r.code) != null }
                Text(if (error != null) "Thử lại" else if (ready) "Cài ngay" else "Cập nhật" + (if (r.size > 0) " (${"%.0f".format(r.size / 1e6)} MB)" else ""))
            }
        }
    }
}

@Composable
private fun WidgetTitle(@DrawableRes icon: Int, title: String, trailing: String) {
    val mau = Mau.theoTen(title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        NenIcon(icon, mau, 30.dp)
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (trailing.isNotEmpty()) Text(trailing, style = MaterialTheme.typography.labelLarge, color = mau)
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(4.dp).height(16.dp).background(Mau.theoTen(text), RoundedCornerShape(2.dp)))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(8.dp).background(color, CircleShape))

