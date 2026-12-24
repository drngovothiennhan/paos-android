package com.drtamphuc.aiteam.os.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.sign

/** Đọc luồng MJPEG của máy chủ (/api/pc/stream): mỗi khung có Content-Length nên tách chắc chắn, không dò byte. */
object Mjpeg {
    private fun readLine(s: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = s.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length < 512) sb.append(b.toChar())
        }
    }

    /** Gọi [onFrame] cho từng ảnh JPEG; trả về khi luồng hết hoặc [keepGoing] báo dừng. */
    fun read(input: InputStream, keepGoing: () -> Boolean = { true }, onFrame: (ByteArray) -> Unit) {
        val s = if (input is BufferedInputStream) input else BufferedInputStream(input, 64 * 1024)
        while (keepGoing()) {
            val line = readLine(s) ?: return
            if (!line.startsWith("--")) continue
            var len = -1
            while (true) {
                val h = readLine(s) ?: return
                if (h.isBlank()) break
                if (h.startsWith("content-length:", ignoreCase = true)) len = h.substringAfter(':').trim().toIntOrNull() ?: -1
            }
            if (len <= 0 || len > 8 * 1024 * 1024) continue
            val buf = ByteArray(len)
            var off = 0
            while (off < len) {
                val n = s.read(buf, off, len - off)
                if (n < 0) return
                off += n
            }
            onFrame(buf)
        }
    }
}

private enum class PcQuality(val label: String, val w: Int, val q: Int) {
    SAVE("Tiết kiệm mạng", 720, 50), SHARP("Nét", 1280, 65)
}

private val SHORTCUTS = listOf(
    "Enter" to "enter", "Esc" to "esc", "Tab" to "tab", "Xoá lùi" to "backspace", "Delete" to "delete",
    "↑" to "up", "↓" to "down", "←" to "left", "→" to "right",
    "Ctrl+C" to "ctrl+c", "Ctrl+V" to "ctrl+v", "Ctrl+Z" to "ctrl+z", "Ctrl+S" to "ctrl+s", "Ctrl+A" to "ctrl+a",
    "Alt+Tab" to "alt+tab", "Win" to "lwin", "Win+D" to "lwin+d", "F5" to "f5", "Âm lượng +" to "vol_up", "Âm lượng −" to "vol_down",
)

/**
 * Điều khiển máy tính ở nhà như bản web: xem trực tiếp ~25 khung/giây và thao tác thật.
 * Chạm = bấm chuột trái, chạm đúp = bấm đúp, nhấn giữ = chuột phải, hai ngón kéo dọc = cuộn,
 * hai ngón chụm/mở = phóng to (khi đã phóng, một ngón kéo để di khung nhìn).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PcRemoteScreen() {
    val context = LocalContext.current
    val keyboardOpen = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val slop = LocalViewConfiguration.current.touchSlop
    var quality by rememberSaveable { mutableStateOf(PcQuality.SHARP) }
    var all by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf("") } // "", "ban-phim", "phim-tat"
    var dragMode by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var frameSize by remember { mutableStateOf(IntSize(16, 9)) }
    // Con trỏ của bàn di chuột, tính theo tỉ lệ trên màn máy tính (0..1).
    var tro by remember { mutableStateOf(Offset(.5f, .5f)) }
    var them by remember { mutableStateOf(false) }
    val cauHinh = androidx.compose.ui.platform.LocalConfiguration.current
    var status by remember { mutableStateOf("Đang nối tới máy tính ở nhà…") }
    var active by remember { mutableStateOf(true) }
    var reconnect by remember { mutableIntStateOf(0) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var ping by remember { mutableStateOf<Offset?>(null) }
    var lastError by remember { mutableStateOf(0L) }
    // Hướng màn hình do nút "Xoay ngang" quyết định (HuongPc), OsActivity khoá hướng ở khung ngoài.
    // 21/12 (bản 2.36.2): trước đây khoá ở đây, xoay ngang làm app đổi bố cục rộng nên màn này bị gỡ ra
    // dựng lại -> onDispose trả hướng mặc định -> lật dọc -> lại xin ngang: lật qua lại liên tục, mất hình.
    var landscape by HuongPc::ngang

    // Đang xem thì giữ màn hình sáng; rời màn hoặc ẩn app thì ngắt luồng cho đỡ tốn pin và dữ liệu.
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) active = true
            if (e == Lifecycle.Event.ON_STOP) active = false
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(quality, all, active, reconnect) {
        if (!active) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            var wait = 1500L
            // Ba bộ đệm ảnh xoay vòng: giải mã vào bộ không đang hiển thị, tránh cấp phát mới mỗi khung.
            val pool = arrayOfNulls<Bitmap>(3)
            var slot = 0
            while (isActive) {
                var conn: HttpURLConnection? = null
                try {
                    val q = "/api/pc/stream?fps=25&w=${quality.w}&q=${quality.q}&all=${if (all) 1 else 0}&t=${System.currentTimeMillis()}"
                    conn = (URL(WidgetApiClient.getOrigin(context) + q).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8_000
                        readTimeout = 10_000
                        WidgetApiClient.auth(context, this)
                        setRequestProperty("X-Paos-App", "1")
                    }
                    val code = conn.responseCode
                    if (code == 401) { status = "Chưa đăng nhập máy chủ trên máy này (Cài đặt → Đăng nhập)"; delay(8_000); continue }
                    if (code != 200 || conn.contentType?.startsWith("multipart") != true) {
                        status = "Máy tính ở nhà đang tắt hoặc mất mạng. Tự thử lại…"
                        delay(wait); wait = (wait * 2).coerceAtMost(10_000); continue
                    }
                    status = ""
                    wait = 1500L
                    Mjpeg.read(conn.inputStream, { isActive }) { jpg ->
                        val opts = BitmapFactory.Options().apply { inMutable = true; inPreferredConfig = Bitmap.Config.ARGB_8888 }
                        val target = pool[slot]
                        val bmp = runCatching {
                            if (target != null) { opts.inBitmap = target; BitmapFactory.decodeByteArray(jpg, 0, jpg.size, opts) } else null
                        }.getOrNull() ?: runCatching {
                            BitmapFactory.decodeByteArray(jpg, 0, jpg.size, BitmapFactory.Options().apply { inMutable = true })
                        }.getOrNull()
                        if (bmp != null) {
                            pool[slot] = bmp
                            slot = (slot + 1) % pool.size
                            frameSize = IntSize(bmp.width, bmp.height)
                            frame = bmp.asImageBitmap()
                        }
                    }
                    if (isActive) { status = "Mất luồng hình, đang nối lại…"; delay(800) }
                } catch (e: Exception) {
                    if (!isActive) break
                    status = "Mất kết nối tới máy tính ở nhà, đang nối lại…"
                    delay(wait); wait = (wait * 2).coerceAtMost(10_000)
                } finally {
                    runCatching { conn?.disconnect() }
                }
            }
        }
    }

    // Vị trí khung hình PC trong ô xem (giữ tỉ lệ, có viền đen).
    fun imageRect(): Rect {
        if (box.width == 0 || frameSize.width == 0) return Rect(0f, 0f, 1f, 1f)
        val s = minOf(box.width.toFloat() / frameSize.width, box.height.toFloat() / frameSize.height)
        val w = frameSize.width * s
        val h = frameSize.height * s
        val l = (box.width - w) / 2
        val t = (box.height - h) / 2
        return Rect(l, t, l + w, t + h)
    }

    fun toPc(p: Offset): Pair<Float, Float>? {
        val c = (p - offset) / scale
        val r = imageRect()
        if (!r.contains(c)) return null
        return ((c.x - r.left) / r.width) to ((c.y - r.top) / r.height)
    }

    fun send(body: JSONObject) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { Api(context.applicationContext).post("/api/pc/action", body).optBoolean("ok", true) }.getOrDefault(false) }
            if (!ok && System.currentTimeMillis() - lastError > 4_000) {
                lastError = System.currentTimeMillis()
                Toast.makeText(context, "Máy tính chưa nhận lệnh (đang tắt hoặc mất mạng)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun mouse(p: Offset, kind: String, delta: Int = 0) {
        val (rx, ry) = toPc(p) ?: return
        ping = p; tro = Offset(rx, ry)
        send(JSONObject().put("type", "mouse").put("rx", rx.toDouble()).put("ry", ry.toDouble()).put("kind", kind).put("all", all).put("delta", delta))
    }

    fun clampOffset(o: Offset, s: Float): Offset {
        val maxX = box.width * (s - 1f)
        val maxY = box.height * (s - 1f)
        return Offset(o.x.coerceIn(-maxX, 0f), o.y.coerceIn(-maxY, 0f))
    }

    fun taiTro(kind: String, delta: Int = 0) =
        send(JSONObject().put("type", "mouse").put("rx", tro.x.toDouble()).put("ry", tro.y.toDouble()).put("kind", kind).put("all", all).put("delta", delta))

    fun choTro(): Offset { val r = imageRect(); return Offset(r.left + tro.x * r.width, r.top + tro.y * r.height) * scale + offset }

    /** Đang phóng to mà con trỏ ra gần mép thì khung nhìn trượt theo. */
    fun theoTro() {
        if (scale <= 1.02f) return
        val c = choTro(); val lx = box.width * .18f; val ly = box.height * .18f
        offset = clampOffset(offset + Offset(c.x.coerceIn(lx, box.width - lx) - c.x, c.y.coerceIn(ly, box.height - ly) - c.y), scale)
    }

    fun diTro(d: Offset) {
        val r = imageRect()
        val nhanh = (.8f + d.getDistance() / 26f).coerceAtMost(2.4f) // rê chậm thì chính xác, vuốt nhanh thì đi xa
        tro = Offset((tro.x + d.x * nhanh / (r.width * scale)).coerceIn(0f, .999f), (tro.y + d.y * nhanh / (r.height * scale)).coerceIn(0f, .999f))
        theoTro()
    }

    fun phong() {
        if (scale > 1.02f) { scale = 1f; offset = Offset.Zero; return }
        scale = 2.4f; offset = Offset.Zero
        offset = clampOffset(Offset(box.width / 2f, box.height / 2f) - choTro(), scale)
    }

    val thap = isThap()
    val coBan = !thap && !keyboardOpen && cauHinh.screenHeightDp > cauHinh.screenWidthDp
    LaunchedEffect(ping) { if (ping != null) { delay(450); ping = null } }

    Column(Modifier.fillMaxSize().imePadding().background(Color(0xFF0B1210))) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Máy tính ở nhà", color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                if (status.isNotEmpty()) "Đang nối…" else "Đang xem trực tiếp",
                color = if (status.isEmpty()) Color(0xFF7EE0C3) else Color(0xFFB8C4C0),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Box(
            Modifier.fillMaxWidth().weight(1f)
                .onSizeChanged { box = it }
                .pointerInput(all, quality) {
                    detectTapGestures(
                        onTap = { mouse(it, "click") },
                        onDoubleTap = { mouse(it, "dblclick") },
                        onLongPress = { mouse(it, "rclick") },
                    )
                }
                .pointerInput(all, quality, dragMode) {
                    awaitEachGesture {
                        val first = awaitFirstDown(requireUnconsumed = false)
                        var dragEnd: Offset? = null
                        var multiTouch = false
                        var scrollAcc = 0f
                        var moved = 0f
                        do {
                            val ev = awaitPointerEvent()
                            val down = ev.changes.count { it.pressed }
                            if (down >= 2) {
                                multiTouch = true
                                dragEnd = null
                                val zoom = ev.calculateZoom()
                                val pan = ev.calculatePan()
                                val c = ev.calculateCentroid()
                                if (abs(zoom - 1f) > 0.025f) {
                                    val ns = (scale * zoom).coerceIn(1f, 4f)
                                    offset = clampOffset((offset - c) * (ns / scale) + c + pan, ns)
                                    scale = ns
                                } else {
                                    // Hai ngón kéo xuống = cuộn lên (như vuốt trên điện thoại).
                                    scrollAcc += pan.y
                                    while (abs(scrollAcc) >= 70f) {
                                        val dir = sign(scrollAcc)
                                        mouse(c, "scroll", (dir * 240).toInt())
                                        scrollAcc -= dir * 70f
                                    }
                                }
                                ev.changes.forEach { it.consume() }
                            } else if (dragMode && !multiTouch) {
                                val change = ev.changes.firstOrNull { it.id == first.id }
                                if (change != null && (dragEnd != null || (change.position - first.position).getDistance() > slop)) {
                                    dragEnd = change.position
                                    change.consume()
                                }
                            } else if (down == 1 && scale > 1.02f) {
                                val pan = ev.calculatePan()
                                moved += pan.getDistance()
                                if (moved > slop) {
                                    offset = clampOffset(offset + pan, scale)
                                    ev.changes.forEach { it.consume() }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                        val start = toPc(first.position)
                        val end = dragEnd?.let(::toPc)
                        if (start != null && end != null) send(JSONObject()
                            .put("type", "mouse").put("kind", "drag").put("all", all)
                            .put("rx", start.first.toDouble()).put("ry", start.second.toDouble())
                            .put("endRx", end.first.toDouble()).put("endRy", end.second.toDouble()))
                    }
                },
        ) {
            frame?.let { img ->
                Image(
                    img, "Màn hình máy tính ở nhà",
                    Modifier.fillMaxSize().graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = scale; scaleY = scale
                        translationX = offset.x; translationY = offset.y
                    },
                    contentScale = ContentScale.Fit,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                )
            }
            if (coBan && frame != null) Canvas(Modifier.fillMaxSize()) {
                val c = choTro(); val u = 15.dp.toPx()
                val mui = androidx.compose.ui.graphics.Path().apply { moveTo(c.x, c.y); lineTo(c.x, c.y + u); lineTo(c.x + u * .28f, c.y + u * .74f); lineTo(c.x + u * .7f, c.y + u * .7f); close() }
                drawPath(mui, Color(0xFF0B6BFF)); drawPath(mui, Color.White, style = Stroke(1.5.dp.toPx()))
            }
            ping?.let { p ->
                Canvas(Modifier.fillMaxSize()) { drawCircle(Color(0xFF7EE0C3), 22f, p, style = Stroke(4f)) }
            }
            if (status.isNotEmpty()) {
                Surface(color = Color(0xCC10211F), shape = MaterialTheme.shapes.medium, modifier = Modifier.align(Alignment.Center).padding(24.dp)) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(status, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton({ reconnect++ }) { Text("Nối lại ngay", color = Color.White) }
                    }
                }
            }
        }
        if (coBan) BanDiChuot(Modifier.weight(1f), dragMode, ::diTro, { taiTro(it) }, { taiTro("scroll", it) }, { tro }) { a ->
            send(JSONObject().put("type", "mouse").put("kind", "drag").put("all", all).put("rx", a.x.toDouble()).put("ry", a.y.toDouble()).put("endRx", tro.x.toDouble()).put("endRy", tro.y.toDouble()))
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (thap) 2.dp else 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (panel) {
                    "ban-phim" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(text, { text = it }, Modifier.weight(1f), label = { Text("Nhập chữ trên máy tính") }, maxLines = 2)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button({ if (text.isNotEmpty()) { send(JSONObject().put("type", "text").put("text", text).put("enter", false)); text = "" } }) { Text("Gửi") }
                            OutlinedButton({ send(JSONObject().put("type", "text").put("text", text).put("enter", true)); text = "" }) { Text("+ Enter") }
                        }
                    }
                    "phim-tat" -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SHORTCUTS.forEach { (label, combo) -> AssistChip({ send(JSONObject().put("type", "key").put("combo", combo)) }, { Text(label) }) }
                    }
                }
                val nut: @Composable () -> Unit = {
                    FilterChip(panel == "ban-phim", { panel = if (panel == "ban-phim") "" else "ban-phim" }, { Text("Nhập chữ") })
                    FilterChip(scale > 1.02f, { phong() }, { Text("Phóng to") })
                    FilterChip(landscape, { landscape = !landscape }, { Text("Xoay ngang") })
                    FilterChip(dragMode, { dragMode = !dragMode }, { Text("Kéo chuột") })
                    FilterChip(panel == "phim-tat", { panel = if (panel == "phim-tat") "" else "phim-tat" }, { Text("Phím tắt") })
                    Box {
                        AssistChip({ them = true }, { Text("Thêm") })
                        androidx.compose.material3.DropdownMenu(them, { them = false }) {
                            androidx.compose.material3.DropdownMenuItem({ Text(if (all) "Chỉ xem màn chính" else "Xem mọi màn hình") }, { all = !all; them = false })
                            androidx.compose.material3.DropdownMenuItem({ Text(if (quality == PcQuality.SAVE) "Hình nét như thường" else "Tiết kiệm mạng") }, { quality = if (quality == PcQuality.SAVE) PcQuality.SHARP else PcQuality.SAVE; them = false })
                        }
                    }
                }
                // Điện thoại nằm ngang rất thấp: nút dồn một hàng vuốt ngang để nhường chỗ cho hình máy tính.
                if (!keyboardOpen) {
                    if (thap) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { nut() }
                    else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { nut() }
                }
                if (!keyboardOpen && !thap && !coBan) Text(
                    if (dragMode) "Vuốt một ngón để kéo chuột. Tắt Kéo chuột để di chuyển ảnh đã phóng to." else "Chạm để bấm, giữ để bấm chuột phải. Vuốt hai ngón để cuộn.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Bàn di chuột như máy tính xách tay: rê để đưa con trỏ, chạm để bấm, giữ để bấm chuột phải, hai ngón để cuộn. */
@Composable
internal fun BanDiChuot(modifier: Modifier, keo: Boolean, di: (Offset) -> Unit, bam: (String) -> Unit, cuon: (Int) -> Unit, dau: () -> Offset, tha: (Offset) -> Unit) {
    val slop = LocalViewConfiguration.current.touchSlop
    val rung = androidx.compose.ui.platform.LocalHapticFeedback.current
    val diM by androidx.compose.runtime.rememberUpdatedState(di)
    val bamM by androidx.compose.runtime.rememberUpdatedState(bam)
    val cuonM by androidx.compose.runtime.rememberUpdatedState(cuon)
    val thaM by androidx.compose.runtime.rememberUpdatedState(tha)
    Box(
        modifier.fillMaxWidth().padding(10.dp).background(Color(0xFF16211F), MaterialTheme.shapes.large).nhan("Bàn di chuột").pointerInput(keo) {
            awaitEachGesture {
                val ngon = awaitFirstDown(); val tu = dau(); var xa = 0f; var hai = false; var giu = false; var don = 0f
                while (true) {
                    val ev = if (xa <= slop && !hai && !giu) withTimeoutOrNull(500) { awaitPointerEvent() } else awaitPointerEvent()
                    if (ev == null) { // giữ yên một chỗ
                        giu = true
                        rung.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        if (!keo) bamM("rclick")
                        continue
                    }
                    val pan = ev.calculatePan()
                    if (ev.changes.count { it.pressed } >= 2) {
                        hai = true; don += pan.y
                        while (abs(don) >= 45f) { cuonM((sign(don) * 160).toInt()); don -= sign(don) * 45f }
                    } else if (!hai) {
                        xa += pan.getDistance()
                        if (xa > slop) diM(pan)
                    }
                    ev.changes.forEach { it.consume() }
                    if (ev.changes.none { it.pressed }) break
                }
                if (keo) { if (xa > slop && !hai) thaM(tu) } else if (!hai && !giu && xa <= slop) bamM("click")
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (keo) "Rê để kéo vật đang ở dưới con trỏ" else "Rê để di chuột, chạm để bấm\nGiữ để bấm chuột phải, hai ngón để cuộn",
            color = Color(0xFF8FA39D), style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Lựa chọn "Xoay ngang" của màn Xem máy tính, sống ngoài màn để đổi bố cục rộng/hẹp không làm mất. */
object HuongPc { var ngang by mutableStateOf(false) }

/** Hướng OsActivity cần khoá: đang ở Xem máy tính thì theo nút Xoay ngang, màn khác để hệ thống tự quyết. */
internal fun huongTheoMan(laManPc: Boolean, ngang: Boolean, manLon: Boolean = false): Int =
    // Máy tính bảng đủ rộng cho cả hai chiều: ép dọc làm app co lại giữa hai dải đen.
    if (laManPc && !(manLon && !ngang)) huongXemMayTinh(ngang) else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

/** Hướng khoá cho màn Xem máy tính: ngang (theo cảm biến 2 chiều ngang) khi bật "Xoay ngang", còn lại dọc. */
internal fun huongXemMayTinh(ngang: Boolean): Int =
    if (ngang) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
