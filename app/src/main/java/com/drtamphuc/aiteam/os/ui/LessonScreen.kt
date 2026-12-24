package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.size
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.util.loiViet
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.OsApp
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.LessonStore.dong
import com.drtamphuc.aiteam.os.lesson.PhanTichBuoiHoc
import com.drtamphuc.aiteam.os.lesson.TroGiang
import com.drtamphuc.aiteam.os.lesson.TrongTam
import com.drtamphuc.aiteam.os.lesson.DocPdf
import com.drtamphuc.aiteam.os.lesson.TheOn
import com.drtamphuc.aiteam.os.lesson.TimBuoi
import com.drtamphuc.aiteam.os.record.RecorderService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/** Trình đọc PDF: vẽ từng trang bằng PdfRenderer (mỗi lúc chỉ mở được một trang nên xếp hàng bằng Mutex). */
internal class PdfDoc(file: File) {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    private val lock = Mutex()
    val pages get() = renderer.pageCount
    private val khoTrang = List(renderer.pageCount) { i -> renderer.openPage(i).use { p -> com.drtamphuc.aiteam.os.note.RONG * p.height / p.width.coerceAtLeast(1) } }
    /** Chiều cao trang theo đơn vị của trình ghi chú. */
    fun cao(i: Int) = khoTrang.getOrElse(i) { com.drtamphuc.aiteam.os.note.CAO }
    suspend fun render(index: Int, width: Int): Bitmap = lock.withLock {
        withContext(Dispatchers.IO) {
            renderer.openPage(index).use { p ->
                val h = (width.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
                Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.WHITE); p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
            }
        }
    }
    fun close() { runCatching { renderer.close() }; runCatching { fd.close() } }
}

private fun khoDuLieu(c: android.content.Context) = (c.applicationContext as? OsApp)?.repository ?: com.drtamphuc.aiteam.os.data.Repository(c.applicationContext)

private val NGAY = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")
private fun ngay(t: Long) = NGAY.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))

/**
 * Cuộc họp: ghi âm + PDF (vẽ, ghi chú trên trang) + ghi nhanh có mốc giờ + ghi chú tay, trong một màn hình.
 * Mọi thứ lưu ngay vào máy: thoát ra vào lại vẫn đúng PDF, trang và ghi chú. Kết thúc xong cuộc họp nằm ở tab "Đã lưu":
 * nghe lại theo mốc, xem PDF đã ghi, phân tích trên máy, tóm tắt AI (máy chủ của chủ app, hoặc AI người dùng tự nối).
 */
@Composable
fun LessonScreen() {
    val context = LocalContext.current
    val state by RecorderService.state.collectAsStateWithLifecycle()
    val recording = state != null
    // Chỗ đang xem được nhớ trên máy: sang màn khác, tắt app rồi mở lại vẫn đúng buổi và tab.
    var tab by remember { mutableIntStateOf(LessonStore.so(context, "tab")) }
    var xem by remember { mutableStateOf(LessonStore.buoiDangXem(context)) }
    var vuaXong by rememberSaveable { mutableStateOf<String?>(null) }
    fun doiTab(t: Int) { tab = t; LessonStore.nho(context, "tab", t) }
    fun moBuoi(tk: String?) { xem = tk; LessonStore.nhoChu(context, "xem", tk) }

    LaunchedEffect(recording) { if (recording && xem != null) moBuoi(null) }
    if (!recording) xem?.let { tk ->
        BackHandler { moBuoi(null) }
        LessonDetail(tk) { moBuoi(null) }
        return
    }
    Column(Modifier.fillMaxSize()) {
        if (!recording) TieuDeHop(tab, remember(xem, vuaXong) { LessonStore.all(context).size }) { doiTab(it) }
        if (recording || tab == 0) LessonLive(vuaXong, onXong = { vuaXong = it }, onXem = { moBuoi(it) })
        else LessonLibrary { moBuoi(it) }
    }
}

/** Ghi tiếp một buổi (đang dở hoặc đã lưu): xin quyền micro nếu cần rồi nối thêm vào đúng buổi đó. */
@Composable
private fun rememberGhiTiep(): (LessonStore.Meta) -> Unit {
    val context = LocalContext.current
    var cho by remember { mutableStateOf<String?>(null) }
    fun batDau(tk: String) {
        val m = LessonStore.get(context, tk) ?: return
        LessonStore.save(context, m.copy(ketThuc = false, done = false))
        LessonStore.datDangHoc(context, tk)
        RecorderService.start(context, m.title)
    }
    val xin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val tk = cho ?: return@rememberLauncherForActivityResult
        if (ok) batDau(tk) else RecorderService.failure.value = "Chưa được phép dùng micro."
    }
    return { m ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) batDau(m.token)
        else { cho = m.token; xin.launch(Manifest.permission.RECORD_AUDIO) }
    }
}

/** Chốt một buổi đang dở (app bị tắt giữa chừng): ghép phần đã ghi và đưa vào Đã lưu. */
private suspend fun chotBuoiDo(context: android.content.Context, m: LessonStore.Meta) = withContext(Dispatchers.IO) {
    LessonStore.save(context, m.copy(ketThuc = true)); LessonStore.datDangHoc(context, null)
    RecorderService.luuBuoi(context.applicationContext as OsApp, m.copy(ketThuc = true), "[]")
}

@Composable
private fun LessonLive(vuaXong: String?, onXong: (String) -> Unit, onXem: (String) -> Unit) {
    val context = LocalContext.current
    val state by RecorderService.state.collectAsStateWithLifecycle()
    val failure by RecorderService.failure.collectAsStateWithLifecycle()
    val canhBao by RecorderService.canh.collectAsStateWithLifecycle()
    var cheDo by remember { mutableStateOf(com.drtamphuc.aiteam.os.record.CheDoThu.dang(context)) }
    var kieuGiay by remember { mutableStateOf(GiayTrang.Kieu.entries.firstOrNull { it.name == LessonStore.chu(context, "kieuGiay") } ?: GiayTrang.Kieu.KE) }
    val recording = state != null
    // Bản nháp trước khi bắt đầu (tên, PDF đã chọn) cũng nhớ trên máy, đọc bài trước rồi quay lại vẫn còn.
    var title by remember { mutableStateOf(LessonStore.chu(context, "nhapTen") ?: com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(context).dangHoc(java.time.LocalDateTime.now())?.mon.orEmpty()) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var pdfChon by remember { mutableStateOf(LessonStore.chu(context, "nhapPdf")?.takeIf { LessonStore.pdf(context, it).isFile }) }
    val ghiTiep = rememberGhiTiep()
    val scope = rememberCoroutineScope()
    var token by rememberSaveable { mutableStateOf(UUID.randomUUID().toString().take(8)) }
    // Cuộc họp đang diễn ra: đọc lại từ máy mỗi khi vào màn hình (không phụ thuộc trạng thái màn hình cũ).
    var m by remember { mutableStateOf(LessonStore.dangHoc(context)) }
    LaunchedEffect(recording) { if (recording) m = LessonStore.dangHoc(context) ?: m }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(recording) { while (recording) { now = SystemClock.elapsedRealtime(); delay(500) } }

    // Đang học thì giữ màn hình sáng, khỏi phải mở khoá lại mỗi lần ghi.
    val view = LocalView.current
    DisposableEffect(recording) { view.keepScreenOn = recording; onDispose { view.keepScreenOn = false } }

    fun capNhat(f: (LessonStore.Meta) -> LessonStore.Meta) {
        val cu = m ?: return
        // Đọc bản mới nhất trên máy trước khi sửa: dịch vụ ghi âm cũng đang ghi vào buổi này.
        val moi = f(LessonStore.get(context, cu.token) ?: cu); m = moi; LessonStore.save(context, moi)
    }

    val pdfName = if (recording) m?.pdfFile else pdfChon
    val doc = remember(pdfName) { pdfName?.let { n -> runCatching { PdfDoc(LessonStore.pdf(context, n)) }.getOrNull() } }
    DisposableEffect(doc) { onDispose { doc?.close() } }
    val ghi = remember(pdfName, doc) { pdfName?.takeIf { doc != null || laGiayTrang(it) }?.let { n -> com.drtamphuc.aiteam.os.ui.note.GhiBuoi(context, n, doc, ((m?.pages?.lastOrNull()?.second ?: 1) - 1).coerceAtLeast(0)) } }
    // Nét viết lúc đang ghi âm nhớ giây, để nghe lại đúng đoạn giảng ấy.
    ghi?.s?.let { s -> s.giay = { RecorderService.state.value?.giay()?.toFloat() ?: -1f }; s.tepGhi = { m?.token.orEmpty() } }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val tk = m?.token ?: token
        val name = "$tk-${System.currentTimeMillis() % 100000}.pdf"
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { i -> LessonStore.pdf(context, name).outputStream().use { o -> i.copyTo(o) } }
            if (recording) capNhat { it.copy(pdfFile = name) } else { pdfChon = name; LessonStore.nhoChu(context, "nhapPdf", name) }
        }.onFailure { Toast.makeText(context, "Không mở được tệp: ${it.loiViet()}", Toast.LENGTH_LONG).show() }
    }
    /** Giấy trắng thay cho PDF: viết, vẽ, gõ được ngay; viết tới cuối thì trình ghi chú tự thêm trang. */
    fun taoGiayTrang(): String {
        val name = "${if (recording) m?.token ?: token else token}-giay-${System.currentTimeMillis() % 100000}.pdf"
        GiayTrang.tao(LessonStore.pdf(context, name), 1, kieuGiay)
        return name
    }
    fun begin() {
        // Còn buổi dở chưa chốt thì lưu nó trước, không bỏ mất.
        LessonStore.dangHoc(context)?.let { cuDo -> scope.launch { RecorderService.luuBuoi(context.applicationContext as OsApp, cuDo.copy(ketThuc = true), "[]") } }
        val tk = UUID.randomUUID().toString().take(8); token = tk
        val ten = "Cuộc họp: " + title.trim().ifBlank { "Cuộc họp " + ngay(System.currentTimeMillis()) }
        val moi = LessonStore.Meta(tk, ten, System.currentTimeMillis(), pdfChon ?: taoGiayTrang(), emptyList(), "", ketThuc = false)
        LessonStore.save(context, moi); LessonStore.datDangHoc(context, tk); m = moi
        RecorderService.start(context, ten)
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) begin() else RecorderService.failure.value = "Chưa được phép dùng micro."
    }

    // Ghi lại trang đang xem theo giây ghi âm.
    LaunchedEffect(recording, ghi) {
        if (!recording || ghi == null) return@LaunchedEffect
        snapshotFlow { (ghi?.trang ?: 0) + 1 }.collect { p ->
            val s = RecorderService.state.value ?: return@collect
            if (m?.pages?.lastOrNull()?.second != p) capNhat { it.copy(pages = it.pages + (s.giay() to p)) }
        }
    }
    fun ghiMoc(loai: String, chu: String = "") {
        val s = RecorderService.state.value ?: return
        val p = ghi?.let { it.trang + 1 }
        capNhat { it.copy(ghi = it.ghi + LessonStore.GhiNhanh(s.giay(), p, loai, chu.trim())) }
        if (loai != "ghi") RecorderService.mark(context)
        Toast.makeText(context, LessonStore.tenLoai(loai) + " lúc " + LessonStore.moc(s.giay()), Toast.LENGTH_SHORT).show()
    }
    fun finish() {
        val tk = m?.token ?: return
        RecorderService.stop(context) // dịch vụ ghi âm chốt cuộc họp (tệp âm thanh, độ dài) rồi xếp lượt gửi
        SyncWorker.soon(context.applicationContext)
        onXong(tk); m = null; pdfChon = null; title = ""
        LessonStore.nhoChu(context, "nhapTen", null); LessonStore.nhoChu(context, "nhapPdf", null)
    }

    val rong = isWide()
    val boiCanh = (m?.title ?: title).removePrefix("Cuộc họp: ").removePrefix("Buổi học: ").ifBlank { "cuộc họp" } + (if (ghi != null) ", đang xem trang ${ghi.trang + 1}" else "")
    val onGhiTraCuu: ((String) -> Unit)? = if (recording) { t -> ghiMoc("ghi", "🔎 $t") } else null
    // Các vùng phụ ẩn/hiện được và nhớ lựa chọn: hộp công cụ PDF, tra cứu, ghi chú. Ẩn hết thì PDF chiếm gần trọn màn hình.
    val ui = remember { context.getSharedPreferences("buoi_hoc_ui", android.content.Context.MODE_PRIVATE) }
    var moTraCuu by remember { mutableStateOf(ui.getBoolean("traCuuMo", false)) }
    var moGhi by remember { mutableStateOf(ui.getBoolean("ghi", false)) }
    fun dat(k: String, v: Boolean) = ui.edit().putBoolean(k, v).apply()
    val hienGhi = recording && (moGhi || ghi == null)

    // Màn chuẩn bị cuộn được (xoay ngang điện thoại chỉ cao ~360dp); lúc ghi thì PDF chiếm phần còn lại nên không cuộn.
    val cuonChuanBi = rememberScrollState()
    // Vào là thấy giấy: ô tra cứu trước giờ học chỉ mở khi bấm.
    var traTruoc by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxHeight().then(if (recording) Modifier else Modifier.verticalScroll(cuonChuanBi))
        .padding(horizontal = if (recording) 8.dp else 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!recording) {
            var daXuLy by remember { mutableStateOf(false) }
            m?.takeIf { !it.ketThuc && !daXuLy }?.let { buoiDo ->
                Panel {
                    Text("Cuộc họp đang dở: " + buoiDo.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: "), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Đã ghi ${LessonStore.moc(buoiDo.dur)} · ${buoiDo.ghi.size} mốc. Ghi tiếp sẽ nối vào đúng cuộc họp này.", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ ghiTiep(buoiDo) }) { Text("Ghi tiếp") }
                        OutlinedButton({ daXuLy = true; scope.launch { chotBuoiDo(context, buoiDo); m = null; onXong(buoiDo.token) } }) { Text("Kết thúc & lưu") }
                    }
                }
            }
            vuaXong?.let { tk -> KetQuaVuaXong(tk) { onXem(tk) } }
            OutlinedTextField(title, { title = it; LessonStore.nhoChu(context, "nhapTen", it) }, Modifier.fillMaxWidth(), label = { Text("Tên môn học hoặc cuộc họp") }, singleLine = true)
            // Mở ra là ghi được ngay; kiểu thu và giấy đã nhớ từ lần trước, chỉ mở khi muốn đổi.
            var hoiYkien by remember { mutableStateOf(false) }
            fun ghi() { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin() else askMic.launch(Manifest.permission.RECORD_AUDIO) }
            if (hoiYkien) AlertDialog(
                onDismissRequest = { hoiYkien = false }, title = { Text("Mọi người đã biết được ghi âm?") },
                text = { Text("Báo giảng viên và người trong lớp hoặc phòng họp trước khi ghi.") },
                confirmButton = { Button({ hoiYkien = false; consent = true; ghi() }) { Text("Đã đồng ý, ghi") } },
                dismissButton = { TextButton({ hoiYkien = false }) { Text("Để sau") } },
            )
            Button({ if (consent) ghi() else hoiYkien = true }, Modifier.fillMaxWidth().height(56.dp)) { Text("Bắt đầu ghi", style = MaterialTheme.typography.titleMedium) }
            var tuyChon by rememberSaveable { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ tuyChon = !tuyChon }) { Text((if (tuyChon) "▴ " else "▾ ") + "Giấy ghi, PDF, kiểu thu") }
                if (!rong) TextButton({ traTruoc = !traTruoc }) { Text(if (traTruoc) "Ẩn tra cứu" else "Tra cứu") }
            }
            if (tuyChon) {
            Text("Kiểu thu âm", style = MaterialTheme.typography.labelLarge)
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.drtamphuc.aiteam.os.record.CheDoThu.entries.forEach { c ->
                    androidx.compose.material3.FilterChip(cheDo == c, { cheDo = c; com.drtamphuc.aiteam.os.record.CheDoThu.dat(context, c) }, label = { Text(c.nhan) })
                }
            }
            Text(cheDo.goiY, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Giấy ghi", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                val laGiay = pdfChon?.contains("-giay-") == true
                GiayTrang.Kieu.entries.forEach { k ->
                    OGiay("Giấy ${k.nhan.lowercase()}", k, laGiay && kieuGiay == k) {
                        kieuGiay = k; LessonStore.nhoChu(context, "kieuGiay", k.name)
                        val name = taoGiayTrang(); pdfChon = name; LessonStore.nhoChu(context, "nhapPdf", name)
                    }
                }
                OGiay(if (pdfChon != null && !laGiay) "Đổi PDF" else "Mở PDF", null, pdfChon != null && !laGiay) { pick.launch(arrayOf("application/pdf")) }
            }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    // Chỉ viết, vẽ, gõ: không ghi âm, không cần ai đồng ý ghi âm.
                    val tk = UUID.randomUUID().toString().take(8); token = tk
                    val giay = pdfChon ?: taoGiayTrang()
                    val ten = "Cuộc họp: " + title.trim().ifBlank { "Ghi chú " + ngay(System.currentTimeMillis()) }
                    LessonStore.save(context, LessonStore.Meta(tk, ten, System.currentTimeMillis(), giay, emptyList(), "", ketThuc = true))
                    LessonStore.nho(context, "tab_$tk", 2)
                    pdfChon = null; title = ""; LessonStore.nhoChu(context, "nhapTen", null); LessonStore.nhoChu(context, "nhapPdf", null)
                    onXong(tk); onXem(tk)
                }) { Text("Chỉ ghi chú, không ghi âm") }
            }
            if (doc == null) Text(
                "Tắt màn hình vẫn ghi. Nghe chỗ quan trọng thì chạm ngôi sao để đánh dấu. Kết thúc là có tóm tắt ở tab Đã lưu.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val s = state
            val dung = s?.paused == true
            // Một hàng điều khiển gọn: giờ · tạm dừng · 4 mốc · bật/tắt công cụ, tra cứu, ghi chú · kết thúc.
            // Giờ, tạm dừng và Dừng & lưu luôn đứng yên bên trái; các nút còn lại cuộn ngang phía sau.
            var hoiDung by remember { mutableStateOf(false) }
            if (hoiDung) AlertDialog(
                onDismissRequest = { hoiDung = false }, title = { Text("Dừng ghi âm và lưu cuộc họp?") },
                text = { Text("Bản ghi, mốc, ghi chú và PDF được lưu vào tab Đã lưu.") },
                confirmButton = { Button({ hoiDung = false; finish() }) { Text("Dừng & lưu") } },
                dismissButton = { TextButton({ hoiDung = false }) { Text("Ghi tiếp") } },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                ChamGhi(!dung)
                KhungGio(s?.giay(now) ?: 0, mauChu = if (dung) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                SongAm(!dung)
                if (android.os.Build.VERSION.SDK_INT >= 24) NutGon(if (dung) "▶" else "⏸", if (dung) "Tiếp tục ghi âm" else "Tạm dừng ghi âm") { RecorderService.pause(context, !dung) }
                Button({ hoiDung = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Lu(R.drawable.lu_square, Modifier.size(15.dp)); Text(" Dừng & lưu", maxLines = 1) }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("│", color = MaterialTheme.colorScheme.outlineVariant)
                LessonStore.LOAI.filterKeys { it != "ghi" }.forEach { (k, ten) -> NutGon(ten.substringBefore(' '), ten.substringAfter(' '), enabled = !dung) { ghiMoc(k) } }
                Text("│", color = MaterialTheme.colorScheme.outlineVariant)
                NutBat("🔎", "Tra cứu", moTraCuu) { moTraCuu = !moTraCuu; dat("traCuuMo", moTraCuu) }
                if (ghi != null) NutBat("✏️", "Ghi nhanh", moGhi) { moGhi = !moGhi; dat("ghi", moGhi) }
                NutGon("📄", if (pdfName == null) "Mở PDF" else "Đổi PDF") { pick.launch(arrayOf("application/pdf")) }
                if (pdfName == null) NutGon("🗒", "Dùng giấy trắng") { val name = taoGiayTrang(); capNhat { it.copy(pdfFile = name) } }
            }
            }
            if (dung) Text("Đang tạm dừng ghi âm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            canhBao?.let { c ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small) {
                    Text(
                        if (c == com.drtamphuc.aiteam.os.record.DoMic.Canh.NHO) "Tiếng thu rất nhỏ. Đưa máy lại gần người nói, hoặc đổi sang \"Người nói xa\" ở lần ghi sau."
                        else "Phòng đang ồn. Đặt máy gần người nói, tránh quạt và máy lạnh; bản chép lời sẽ được lọc ồn trước khi gửi AI.",
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            if (ghi == null) Text("Chưa có giấy: chọn giấy trắng hoặc mở PDF ở trên để viết, vẽ.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            m?.ghi?.lastOrNull()?.let { g ->
                Text("Mốc ${m?.ghi?.size}: " + g.dong().removePrefix("- "), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        // Điện thoại: tra cứu nằm trên PDF, thu gọn được.
        if (!rong && (if (recording) moTraCuu else traTruoc)) TraCuuHoc(boiCanh, Modifier.fillMaxWidth(), gonGang = true, onGhi = onGhiTraCuu, onAn = if (recording) ({ moTraCuu = false; dat("traCuuMo", false) }) else null)
        if (ghi != null) com.drtamphuc.aiteam.os.ui.note.GhiTrenBuoi(ghi, if (recording) Modifier.weight(1f) else Modifier.fillMaxWidth().height(460.dp), (m?.title ?: title).removePrefix("Cuộc họp: ").removePrefix("Buổi học: "),
            tepNghe = m?.token.orEmpty())
        else if (pdfName != null) Text("Không mở được PDF này.", color = MaterialTheme.colorScheme.error)
        if (hienGhi) {
            var nhanh by rememberSaveable { mutableStateOf("") }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(nhanh, { nhanh = it }, Modifier.weight(1f), placeholder = { Text("Ghi nhanh, gắn đúng giờ và trang…") }, singleLine = true)
                Button({ ghiMoc("ghi", nhanh); nhanh = "" }, enabled = nhanh.isNotBlank()) { Text("Gắn") }
            }
            // Ghi chú gõ ở bản cũ vẫn còn thì hiện để sửa; buổi mới viết thẳng lên trang.
            if (ghi == null || !m?.notes.isNullOrBlank()) OutlinedTextField(
                m?.notes.orEmpty(), { v -> capNhat { it.copy(notes = v) } }, Modifier.fillMaxWidth().let { if (ghi == null) it.weight(1f) else it },
                label = { Text("Ghi chú của bạn (định nghĩa, điều cần hỏi…)") }, minLines = 2, maxLines = if (ghi != null) 3 else 30,
            )
        }
    }
    // Máy tính bảng: vùng tra cứu đứng cố định bên phải, cạnh PDF; ẩn được bằng nút 🔎.
    if (rong && (moTraCuu || !recording)) TraCuuHoc(boiCanh, Modifier.width(340.dp).fillMaxHeight().padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
        onGhi = onGhiTraCuu, onAn = if (recording) ({ moTraCuu = false; dat("traCuuMo", false) }) else null)
    }
}

internal fun laGiayTrang(tenTep: String?): Boolean = tenTep?.contains("-giay-") == true

/** Nút nhỏ một biểu tượng (ít tốn chỗ); nhãn đầy đủ đọc được bằng trình đọc màn hình. */
@Composable
private fun NutGon(bieuTuong: String, nhan: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick, enabled = enabled, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
        modifier = Modifier.semantics { contentDescription = nhan }) {
        val hinh = hinhKyTu(bieuTuong); if (hinh != null) Lu(hinh, Modifier.size(24.dp)) else Text(bieuTuong, style = MaterialTheme.typography.titleMedium)
    }
}

/** Nút bật/tắt một vùng phụ: biểu tượng + nhãn ngắn, tô nền khi đang mở. */
@Composable
private fun NutBat(bieuTuong: String, nhan: String, bat: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.FilterChip(bat, onClick, label = { Text(nhan, style = MaterialTheme.typography.labelMedium) }, leadingIcon = { hinhKyTu(bieuTuong)?.let { Lu(it, Modifier.size(19.dp)) } })
}

/** Thông báo ngay sau khi kết thúc: cuộc họp lưu ở đâu, AI xử lý thế nào. */
@Composable
private fun KetQuaVuaXong(token: String, onXem: () -> Unit) {
    val context = LocalContext.current
    val chuan = com.drtamphuc.aiteam.os.Edition.chuan(context)
    Panel(onClick = onXem) {
        Text("Đã lưu cuộc họp", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            "Nằm ở tab Đã lưu (Cuộc họp › Đã lưu), gồm ghi âm, PDF đã ghi, các mốc và ghi chú. " +
                if (chuan) "Phân tích theo mốc có ngay trên máy; nếu đã nối AI của bạn, bấm Tóm tắt bằng AI trong cuộc họp."
                else "Máy chủ đang chép lời và để AI tóm tắt (định nghĩa, ý chính, điểm đánh dấu, câu ôn); vài phút tùy độ dài, xong tự hiện trong cuộc họp.",
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onXem) { Text("Xem cuộc họp") }
    }
}

private enum class TrangThai(val chu: String) { TREN_MAY("Lưu trên máy"), CHO_GUI("Chờ gửi lên máy chủ"), DANG_XU_LY("Đang chép lời và tóm tắt"), CO_TOM_TAT("Đã có tóm tắt AI"), LOI("Gửi lỗi, sẽ thử lại") }

private fun tomTatMayChu(note: com.drtamphuc.aiteam.os.data.Note?): String? =
    note?.text?.let { t -> Regex("## Tóm tắt buổi học[\\s\\S]*").find(t)?.value?.substringBefore("\n## Lời chép")?.trim() }

private fun loiChep(note: com.drtamphuc.aiteam.os.data.Note?): String? =
    note?.text?.substringAfter("## Lời chép\n", "")?.substringBefore("\n## Tóm tắt buổi học")?.trim()?.ifBlank { null }

@Composable
private fun LessonLibrary(onXem: (String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { khoDuLieu(context) }
    val notes by remember { repo.dao.notes() }.collectAsStateWithLifecycle(emptyList())
    val recs by remember { repo.dao.recordings() }.collectAsStateWithLifecycle(emptyList())
    var ds by remember { mutableStateOf(emptyList<LessonStore.Meta>()) }
    LaunchedEffect(notes, recs) { ds = withContext(Dispatchers.IO) { LessonStore.all(context).filter { it.ketThuc } } }
    val chuan = com.drtamphuc.aiteam.os.Edition.chuan(context)
    var hoi by rememberSaveable { mutableStateOf("") }
    val ket = remember(ds, hoi) { TimBuoi.tim(ds, hoi) { DocPdf.daDoc(context, it.pdfFile) } }
    val moiThe = remember(ds) { ds.flatMap { m -> m.tomTat?.let { md -> TheOn.tach(md).map { m.token to it } }.orEmpty() } }
    LazyVerticalGrid(GridCells.Adaptive(340.dp), Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("Cuộc họp đã lưu trên máy này. Chạm để nghe lại theo mốc, xem PDF đã ghi, phân tích và tóm tắt.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (ds.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Text("Chưa có cuộc họp nào. Bắt đầu ở tab Buổi mới.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(hoi, { hoi = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { ChuHinh("🔎 Tìm trong mọi cuộc họp (gõ không dấu cũng được)") })
                if (hoi.isBlank()) BangTheOn(moiThe, "Ôn từ mọi buổi")
                else if (ket.isEmpty() && hoi.trim().length >= 2) Text("Không thấy trong cuộc họp nào.", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (hoi.trim().length >= 2) gridItems(ket, key = { "tim" + it.buoi.token }) { k ->
            Panel(onClick = { onXem(k.buoi.token) }) {
                Text(k.buoi.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: "), style = MaterialTheme.typography.titleSmall)
                Text("…" + k.trich + "…", style = MaterialTheme.typography.bodySmall)
            }
        }
        gridItems(if (hoi.trim().length >= 2) emptyList() else ds, key = { it.token }) { m ->
            val tt = trangThai(m, chuan, notes.firstOrNull { it.id == m.noteId }, recs.firstOrNull { it.file == m.audio })
            Panel(onClick = { onXem(m.token) }) {
                Text(m.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: "), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(ngay(m.t0), if (m.dur > 0) LessonStore.moc(m.dur) else null, if (m.pdfFile != null) "có PDF" else null,
                        if (m.ghi.isNotEmpty()) "${m.ghi.size} mốc" else null).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(tt.chu + if (m.tomTat != null && tt != TrangThai.CO_TOM_TAT) " · có tóm tắt trên máy" else "", style = MaterialTheme.typography.labelSmall,
                    color = if (tt == TrangThai.LOI) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun trangThai(m: LessonStore.Meta, chuan: Boolean, note: com.drtamphuc.aiteam.os.data.Note?, rec: com.drtamphuc.aiteam.os.data.Recording?): TrangThai = when {
    chuan -> TrangThai.TREN_MAY
    tomTatMayChu(note) != null -> TrangThai.CO_TOM_TAT
    rec?.error != null -> TrangThai.LOI
    !m.done -> TrangThai.CHO_GUI
    else -> TrangThai.DANG_XU_LY
}

/**
 * Xem lại một cuộc họp: nghe theo mốc, trợ giảng, chạm vào từng đoạn để giảng lại/giải nghĩa/đánh dấu.
 * Màn rộng: PDF (hoặc mốc) bên trái, nội dung bên phải. Thoát ra vào lại đúng tab, trang, chỗ đang nghe.
 */
@Composable
private fun LessonDetail(token: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { khoDuLieu(context) }
    val scope = rememberCoroutineScope()
    var m by remember { mutableStateOf(LessonStore.get(context, token)) }
    val meta = m ?: run { Text("Không còn cuộc họp này.", Modifier.padding(16.dp)); return }
    fun luu(moi: LessonStore.Meta) { m = LessonStore.luuNoiDung(context, moi) }
    val notes by remember { repo.dao.notes() }.collectAsStateWithLifecycle(emptyList())
    val recs by remember { repo.dao.recordings() }.collectAsStateWithLifecycle(emptyList())
    // Bản ghi ghép xong sau khi vừa kết thúc thì đọc lại buổi để hiện trình phát.
    val ViecNen = com.drtamphuc.aiteam.os.nen.ViecNen
    LaunchedEffect(recs, ViecNen.xong) { LessonStore.get(context, token)?.let { m = it } }
    com.drtamphuc.aiteam.os.nen.DangXem("bai:$token")
    val note = notes.firstOrNull { it.id == meta.noteId }
    val rec = recs.firstOrNull { it.file == meta.audio }
    val chuan = com.drtamphuc.aiteam.os.Edition.chuan(context)
    val tt = trangThai(meta, chuan, note, rec)
    var tab by remember { mutableIntStateOf(LessonStore.so(context, "tab_$token")) }
    fun doiTab(t: Int) { tab = t; LessonStore.nho(context, "tab_$token", t) }
    var hoiXoa by remember { mutableStateOf(false) }
    var suaTT by remember { mutableStateOf(false) }
    var bao by remember { mutableStateOf<String?>(null) }
    val doc = remember(meta.pdfFile) { meta.pdfFile?.let { n -> runCatching { PdfDoc(LessonStore.pdf(context, n)) }.getOrNull() } }
    DisposableEffect(doc) { onDispose { doc?.close() } }
    val ghiPdf = remember(doc, meta.pdfFile) { meta.pdfFile?.takeIf { doc != null || laGiayTrang(it) }?.let { com.drtamphuc.aiteam.os.ui.note.GhiBuoi(context, it, doc, LessonStore.so(context, "trang_$token")) } }
    val danhDauKhac = remember(rec, meta.ghi) {
        val gio = meta.ghi.map { it.s }.toSet()
        rec?.marks?.let { runCatching { org.json.JSONArray(it) }.getOrNull() }?.let { a -> (0 until a.length()).map { a.getInt(it) } }.orEmpty().filter { it !in gio }
    }
    val ghiTiep = rememberGhiTiep()

    // Trình phát: mở tệp ghi âm của cuộc họp, đứng đúng chỗ nghe dở.
    val tep = meta.audio?.let { repo.recordingFile(it) }?.takeIf { it.isFile && it.length() > 0 }
    val player = remember(tep) { tep?.let { f -> runCatching { MediaPlayer().apply { setDataSource(f.absolutePath); prepare() } }.getOrNull() } }
    var dangPhat by remember { mutableStateOf(false) }
    var viTri by remember(player) { mutableFloatStateOf(0f) }
    DisposableEffect(player) {
        LessonStore.so(context, "giay_$token").takeIf { it > 0 && player != null }?.let { g -> runCatching { player!!.seekTo(g * 1000); viTri = g.toFloat() } }
        onDispose { if (player != null) LessonStore.nho(context, "giay_$token", viTri.toInt()); runCatching { player?.release() } }
    }
    LaunchedEffect(dangPhat, player) {
        while (dangPhat && player != null) { viTri = player.currentPosition / 1000f; if (!player.isPlaying) dangPhat = false; delay(300) }
    }
    LaunchedEffect(ghiPdf) { snapshotFlow { ghiPdf?.trang ?: 0 }.collect { if (it > 0 || LessonStore.so(context, "trang_$token") > 0) LessonStore.nho(context, "trang_$token", it) } }
    fun nhay(s: Int, p: Int?) {
        player?.let { it.seekTo(s * 1000); it.start(); dangPhat = true; viTri = s.toFloat() }
        if (p != null && meta.pdfFile != null) ghiPdf?.den(p - 1)
    }

    // Văn bản lời giảng: bản chép trên máy (sửa được) hoặc bản máy chủ chép.
    // Buổi cũ đã lỡ dính câu mời đăng ký kênh thì lọc lúc đọc, không phải chép lại.
    val vanBan = remember(meta.loiChep, note?.text) { (meta.loiChep ?: loiChep(note))?.let { com.drtamphuc.aiteam.os.lesson.LocAoGiac.loc(it) }?.ifBlank { null } }
    // Chép lời và phân tích chạy nền: rời màn vẫn làm tiếp, quay lại thấy đúng trạng thái.
    val dangChep = ViecNen.dang("chep:$token")
    var tienDo by remember { mutableStateOf("") }
    var tienDoPdf by remember { mutableStateOf("") }
    val dangPhanTich = ViecNen.dang("phanTich:$token")
    val nhaChep = remember { com.drtamphuc.aiteam.os.lesson.ChepLoi.nhaChep(context.applicationContext) }
    var tuPhanTich by remember(token) { mutableStateOf(false) }
    fun chuyenVanBan() {
        val f = tep ?: run { bao = "Không còn tệp ghi âm của cuộc họp này."; return }
        bao = null; tienDo = "Đang chuẩn bị…"
        ViecNen.chay(context, "chep:$token", "bai:$token", "Chép lời: " + meta.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: "), Screen.LESSON, token) {
            val kq = withContext(Dispatchers.IO) {
                runCatching { com.drtamphuc.aiteam.os.lesson.ChepLoi.chep(context.applicationContext, f) { xong, tong -> tienDo = "Đang chuyển đoạn ${minOf(xong + 1, tong)}/$tong…" } }
            }
            kq.onSuccess { t -> luu((LessonStore.get(context, token) ?: meta).copy(loiChep = t)); bao = "Đã chuyển thành văn bản, đang tóm tắt…"; tuPhanTich = true }
                .onFailure { bao = "Chưa chuyển được: ${it.loiViet()}" }
            tienDo = ""
            kq.isSuccess
        }
    }
    fun phanTich() {
        bao = null
        ViecNen.chay(context, "phanTich:$token", "bai:$token", "Phân tích: " + meta.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: "), Screen.LESSON, token) {
            var ok = false
            val cu = LessonStore.get(context, token) ?: meta
            // Có PDF thì đọc chữ trong đó trước (slide chỉ là ảnh cũng đọc được).
            val slide = cu.pdfFile?.takeIf { !laGiayTrang(it) }?.let { ten -> runCatching { DocPdf.doc(context.applicationContext, ten, { a, b -> tienDoPdf = "Đang đọc trang $a/$b…" }) }.getOrNull() }
            if (!com.drtamphuc.aiteam.os.lesson.TomTatHoc.duDuLieu(vanBan, cu, ghiPdf?.tomLuoc().orEmpty(), slide)) {
                bao = com.drtamphuc.aiteam.os.lesson.TomTatHoc.lyDoThieu(vanBan); return@chay false
            }
            runCatching {
                val sys = "Bạn là trợ lý học tập cho người học y khoa. Trả lời tiếng Việt, Markdown, đúng các mục được yêu cầu."
                val ten = cu.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ")
                val ghi = com.drtamphuc.aiteam.os.lesson.TomTatHoc.ghiCuaToi(cu, ghiPdf?.tomLuoc().orEmpty())
                val bao2 = { a: Int, b: Int -> tienDo = "AI đang đọc phần $a/$b…" }
                class ChuaCoAi : Exception()
                // Mất mạng hoặc chưa nối AI thì dùng AI trong máy: đoạn ngắn hơn cho vừa sức máy.
                suspend fun may() = com.drtamphuc.aiteam.os.lesson.TomTatHoc.tomTatDu(ten, vanBan, slide, ghi, com.drtamphuc.aiteam.os.lesson.TomTatHoc.DAI_MAY, soat = false, toiDaCot = 2_000, tienDo = bao2) { c ->
                    withContext(Dispatchers.IO) { TroGiang.trongMay(context, sys, c) }?.first ?: throw ChuaCoAi()
                }
                val mang = runCatching { com.drtamphuc.aiteam.os.lesson.TomTatHoc.tomTatDu(ten, vanBan, slide, ghi, tienDo = bao2) { c -> hoiAiChung(context, sys, c, c, choToiDa = 300_000)?.first ?: throw ChuaCoAi() } }
                mang.getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; try { may() } catch (x: ChuaCoAi) { if (e is ChuaCoAi) null else throw e } }
            }.onSuccess { r ->
                if (r == null) bao = "Chưa có AI để phân tích: nối AI của bạn ở Cài đặt › Hướng dẫn nối AI."
                else com.drtamphuc.aiteam.os.lesson.TomTatHoc.lamGon(r.md).let { gon ->
                    if (gon.isBlank()) bao = "AI không rút ra được kiến thức nào từ dữ liệu cuộc họp này."
                    else { luu((LessonStore.get(context, token) ?: meta).copy(tomTat = gon)); ok = true }
                }
            }.onFailure { bao = "AI chưa phân tích được: ${it.loiViet()}" }
            tienDo = ""
            ok
        }
    }
    // Chép xong thì tóm tắt luôn, người học không phải bấm thêm.
    LaunchedEffect(tuPhanTich, vanBan) { if (tuPhanTich && vanBan != null) { tuPhanTich = false; phanTich() } }
    val tenBai = meta.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ")
    val chuPdf = remember(meta.pdfFile, ViecNen.xong) { DocPdf.daDoc(context, meta.pdfFile) }
    val dangDocPdf = ViecNen.dang("pdf:$token")
    fun docPdf() {
        val ten = meta.pdfFile ?: return
        bao = null
        ViecNen.chay(context, "pdf:$token", "bai:$token", "Đọc PDF: $tenBai", Screen.LESSON, token) {
            runCatching { DocPdf.doc(context.applicationContext, ten, { a, b -> tienDoPdf = "Đang đọc trang $a/$b…" }) }
                .onFailure { bao = "Chưa đọc được PDF: ${it.loiViet()}" }.isSuccess
        }
    }
    fun nhacOn() {
        scope.launch {
            val viec = "Ôn buổi: $tenBai"
            val co = repo.dao.allTasks().filter { it.title == viec && !it.done }.map { it.due }.toSet()
            TroGiang.lichOn(java.time.LocalDate.now()).filter { it !in co }.forEach { repo.addTask(viec, it) }
            SyncWorker.soon(context.applicationContext)
            bao = "Đã đặt nhắc ôn sau 1, 3 và 7 ngày (xem ở Việc hôm nay)."
        }
    }
    val phien = remember(token) { PhienGiang(context.applicationContext, { m ?: meta }, { luu(it) }) }

    val rong = isWide()
    val y = rememberLazyListState(initialFirstVisibleItemIndex = LessonStore.so(context, "y_$token"))
    LaunchedEffect(y) { snapshotFlow { y.firstVisibleItemIndex }.collect { if (it > 0 || LessonStore.so(context, "y_$token") > 0) LessonStore.nho(context, "y_$token", it) } }
    var doanMo by rememberSaveable { mutableStateOf<String?>(null) }
    var moLoiChep by remember { mutableStateOf(LessonStore.so(context, "loi_$token") == 1) }

    @Composable
    fun Moc(modifier: Modifier) {
        LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (meta.ghi.isEmpty() && danhDauKhac.isEmpty()) item { Text("Cuộc họp này chưa gắn mốc nào.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(meta.ghi.withIndex().sortedBy { it.value.s }.toList(), key = { "${it.index}-${it.value.s}" }) { (idx, g) ->
                var sua by remember { mutableStateOf(false) }
                Panel(onClick = { nhay(g.s, g.p) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(LessonStore.moc(g.s) + (g.p?.let { " · trang $it" } ?: "") + " · " + LessonStore.tenLoai(g.loai), Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        TextButton({ sua = !sua }) { Text(if (sua) "Xong" else "Sửa") }
                        TextButton({ luu(meta.copy(ghi = meta.ghi.filterIndexed { i, _ -> i != idx })) }) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
                    }
                    if (sua) {
                        var chu by remember { mutableStateOf(g.chu) }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            LessonStore.LOAI.forEach { (k, ten) ->
                                androidx.compose.material3.FilterChip(g.loai == k, { luu(meta.copy(ghi = meta.ghi.mapIndexed { i, x -> if (i == idx) x.copy(loai = k) else x })) }, label = { Text(ten) })
                            }
                        }
                        OutlinedTextField(chu, { chu = it; luu((m ?: meta).let { cu -> cu.copy(ghi = cu.ghi.mapIndexed { i, x -> if (i == idx) x.copy(chu = it) else x }) }) },
                            Modifier.fillMaxWidth(), label = { Text("Nội dung mốc") })
                    } else if (g.chu.isNotBlank()) Text(g.chu, style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(danhDauKhac) { s -> Panel(onClick = { nhay(s, null) }) { Text(LessonStore.moc(s) + " · Đánh dấu", style = MaterialTheme.typography.labelMedium) } }
            item {
                if (meta.notes.isNotBlank()) Panel {
                    Text("Ghi chú tay", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(meta.notes, { v -> luu((m ?: meta).copy(notes = v)) }, Modifier.fillMaxWidth(), minLines = 3, placeholder = { Text("Chưa có ghi chú, gõ để thêm…") })
                }
            }
        }
    }

    @Composable
    fun Pdf(modifier: Modifier) {
        if (ghiPdf != null) com.drtamphuc.aiteam.os.ui.note.GhiTrenBuoi(ghiPdf, modifier, tenBai, toiGiay = if (dangPhat) viTri else -1f, tepNghe = token, nghe = { g -> if (player != null) nhay(g, null) })
        else if (meta.pdfFile == null) androidx.compose.foundation.layout.Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Button({
            val ten = "$token-giay-${System.currentTimeMillis() % 100000}.pdf"; GiayTrang.tao(LessonStore.pdf(context, ten), 1, GiayTrang.Kieu.KE); luu((LessonStore.get(context, token) ?: meta).copy(pdfFile = ten))
        }) { Text("Viết ghi chú cho buổi này") } }
        else Text("Không mở được PDF của cuộc họp này.", modifier, color = MaterialTheme.colorScheme.error)
    }

    val phienNhan = remember(token) { PhienNhan(context.applicationContext, token, { m ?: meta }, { luu(it) }) }

    @Composable
    fun Giang(modifier: Modifier) {
        val thayThe = meta.tomTat ?: tomTatMayChu(note) ?: meta.ghiChuDayDu()
        GiangBaiChat(phienNhan, meta, chuPdf.takeIf { !laGiayTrang(meta.pdfFile) }, vanBan, thayThe, doc.takeIf { !laGiayTrang(meta.pdfFile) }, dangDocPdf, ::docPdf, ::nhacOn, modifier)
    }

    @Composable
    fun NoiDung(modifier: Modifier) {
        val mayChu = tomTatMayChu(note)
        val tomTat = meta.tomTat ?: mayChu?.takeIf { !it.substringAfter('\n').trimStart().startsWith("_") }
        // Trợ giảng đọc lời giảng; chưa chép lời thì đọc bản tóm tắt, rồi tới mốc và ghi chú.
        val choAi = vanBan ?: tomTat ?: chuPdf ?: listOf(meta.ghiChuDayDu(), ghiPdf?.tomLuoc().orEmpty()).filter { it.isNotBlank() }.joinToString("\n\n")
        val doanTomTat = remember(tomTat) { tomTat?.let { TroGiang.chiaDoan(it) }.orEmpty() }
        val doanLoi = remember(vanBan) { vanBan?.let { TroGiang.chiaDoan(it) }.orEmpty() }
        val trongTam = meta.ghi.filter { it.loai != "ghi" }.sortedBy { it.s }
        val doanPdf = remember(chuPdf) { chuPdf?.let { TroGiang.chiaDoan(it) }.orEmpty() }
        val the = remember(tomTat) { tomTat?.let { md -> TheOn.tach(md).map { token to it } }.orEmpty() }
        var moPdf by remember { mutableStateOf(false) }
        // Trợ giảng chủ động: luật trên máy có kết quả ngay; AI đọc cả bài ở nền ngay khi bài có nội dung, không đợi người học chạm.
        val doanChinh = remember(choAi) { TroGiang.chiaDoan(choAi) }
        val ketLuat = remember(choAi, meta.ghi) { TrongTam.theoLuat(doanChinh, meta.ghi) }
        val ketAi = phien.ketAi(choAi, doanChinh.size)
        val ket = TrongTam.gop(ketLuat, ketAi)
        val dangPhanTichTuDong = phien.dang(phien.khoaTuPhanTich(choAi))
        androidx.compose.runtime.LaunchedEffect(choAi, meta.ketThuc) {
            if (meta.ketThuc && choAi.length >= 400) phien.tuPhanTich(choAi)
        }
        fun diemCua(d: TroGiang.Doan): TrongTam.Diem? {
            val i = doanChinh.indexOfFirst { it.md == d.md }
            return if (i >= 0) ket.diem.firstOrNull { it.so == i } else null
        }

        @Composable
        fun Doan(d: TroGiang.Doan, khoa: String) {
            val chu = d.md.take(200)
            val daDau = meta.ghi.any { it.loai == "quan-trong" && it.chu == chu }
            DoanBai(phien, d, doanMo == khoa, daDau, onMo = { doanMo = if (doanMo == khoa) null else khoa }, onDanhDau = {
                val cu = m ?: meta
                luu(cu.copy(ghi = if (daDau) cu.ghi.filterNot { it.loai == "quan-trong" && it.chu == chu }
                else cu.ghi + LessonStore.GhiNhanh(d.giay ?: 0, null, "quan-trong", chu)))
            }, onNghe = d.giay?.takeIf { player != null }?.let { g -> { nhay(g, null) } }, diem = diemCua(d))
        }

        @Composable
        fun BuocChep() {
            Panel {
                Text("① Chuyển ghi âm thành văn bản", style = MaterialTheme.typography.titleSmall)
                when {
                    vanBan != null -> {
                        var mo by remember { mutableStateOf(false) }
                        Text("Đã có văn bản (${vanBan.length} ký tự${if (meta.loiChep == null) ", máy chủ chép" else ""}).", style = MaterialTheme.typography.bodySmall)
                        Row {
                            TextButton({ mo = !mo }) { Text(if (mo) "Thu gọn" else "Sửa văn bản") }
                            if (tep != null && nhaChep != null) TextButton({ chuyenVanBan() }, enabled = !dangChep) { Text("Chuyển lại") }
                        }
                        if (mo) OutlinedTextField(vanBan, { v -> luu((m ?: meta).copy(loiChep = v)) }, Modifier.fillMaxWidth().heightIn(max = 420.dp), textStyle = MaterialTheme.typography.bodySmall)
                    }
                    tep == null -> Text("Không còn tệp ghi âm để chuyển.", style = MaterialTheme.typography.bodySmall)
                    nhaChep != null -> {
                        Text("Dùng ${nhaChep.ten} của bạn để nghe và chép lời giảng (cắt từng đoạn 15 phút).", style = MaterialTheme.typography.bodySmall)
                        Button({ chuyenVanBan() }, enabled = !dangChep) { Text(if (dangChep) tienDo.ifBlank { "Đang chuyển…" } else "Chuyển thành văn bản") }
                    }
                    !chuan -> {
                        Text(when (tt) {
                            TrangThai.CHO_GUI -> "Đang chờ gửi lên máy chủ (cần mạng); gửi xong máy chủ tự chép lời."
                            TrangThai.LOI -> "Lần gửi trước lỗi: ${rec?.error}. App tự thử lại khi có mạng."
                            else -> "Máy chủ đang chép lời (buổi dài có thể 10–30 phút)."
                        }, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton({ SyncWorker.soon(context.applicationContext); bao = "Đang lấy bản mới từ máy chủ…" }) { Text("Làm mới") }
                    }
                    else -> Text("Để chuyển giọng nói thành văn bản, nối khóa ChatGPT (OpenAI) hoặc Gemini ở Cài đặt › Hướng dẫn nối AI.", style = MaterialTheme.typography.bodySmall)
                }
                if (dangChep) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }

        @Composable
        fun BuocPhanTich() {
            Panel {
                Text("② AI phân tích ý chính", style = MaterialTheme.typography.titleSmall)
                Text(if (vanBan != null) "AI đọc từng phần của bài rồi soát lại: ý cốt lõi đứng đầu, toàn bộ nội dung theo bài ở dưới."
                    else "Chưa có văn bản: AI chỉ phân tích dựa trên mốc và ghi chú. Nên làm bước ① trước.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button({ phanTich() }, enabled = !dangPhanTich && !dangChep) {
                    Text(if (dangPhanTich) tienDo.ifBlank { "AI đang phân tích…" } else if (meta.tomTat != null) "Phân tích lại" else "Giao AI phân tích")
                }
                if (dangPhanTich) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }

        LazyColumn(modifier, state = y, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            bao?.let { item("bao") { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) } }
            // Chưa có bản tóm tắt: hai bước chuẩn bị đứng đầu. Có rồi: nội dung đứng đầu.
            if (tomTat == null) { item("b1") { BuocChep() }; item("b2") { BuocPhanTich() } }
            if (ket.diem.isNotEmpty() || dangPhanTichTuDong) item("tuTimTrongTam") {
                TrongTamPanel(ket, doanChinh, dangPhanTichTuDong) { phien.tuPhanTich(choAi, lan = true) }
            }
            if (the.isNotEmpty()) item("theOn") { BangTheOn(the) }
            if (trongTam.isNotEmpty()) item("trongTam") {
                Panel {
                    Text("Trọng tâm bạn đã đánh dấu (${trongTam.size})", style = MaterialTheme.typography.titleSmall)
                    trongTam.forEach { g ->
                        Text(LessonStore.moc(g.s) + "  " + LessonStore.tenLoai(g.loai) + (if (g.chu.isNotBlank()) ": " + g.chu else ""),
                            Modifier.fillMaxWidth().clickable { nhay(g.s, g.p) }.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (doanTomTat.isNotEmpty()) {
                item("tieuDeTomTat") { Text("Ý chính của bài · chạm một đoạn để hỏi", style = MaterialTheme.typography.titleMedium) }
                itemsIndexed(doanTomTat, key = { i, _ -> "t$i" }) { i, d -> Doan(d, "t$i") }
                item("xuat") {
                    Row {
                        Button({ runCatching { com.drtamphuc.aiteam.os.util.Docx.chiaSe(context, tenBai, com.drtamphuc.aiteam.os.lesson.TomTatHoc.banWord(meta, tomTat!!, vanBan)) }
                            .onFailure { bao = "Chưa tạo được Word: ${it.loiViet()}" } }) { Text("Xuất Word") }
                        TextButton({ if (!com.drtamphuc.aiteam.os.util.GuiKeep.mo(context, tenBai, listOf(tomTat!!, meta.notes, ghiPdf?.tomLuoc().orEmpty()).filter { it.isNotBlank() }.joinToString("\n\n")))
                            bao = "Không mở được Google Keep." }) { Text("Gửi sang Keep") }
                        if (meta.tomTat != null) TextButton({ luu(meta.copy(tomTat = null)) }) { Text("Xoá bản phân tích", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            if (doanLoi.isNotEmpty()) {
                item("tieuDeLoi") {
                    TextButton({ moLoiChep = !moLoiChep; LessonStore.nho(context, "loi_$token", if (moLoiChep) 1 else 0) }) {
                        Text((if (moLoiChep) "▾ " else "▸ ") + "Lời giảng theo đoạn (${doanLoi.size})", style = MaterialTheme.typography.titleSmall)
                    }
                }
                if (moLoiChep) itemsIndexed(doanLoi, key = { i, _ -> "l$i" }) { i, d -> Doan(d, "l$i") }
            }
            if (meta.pdfFile != null) {
                if (chuPdf == null) item("docPdf") {
                    Panel {
                        Text("Chữ trong PDF bài giảng", style = MaterialTheme.typography.titleSmall)
                        Text("Máy đọc chữ từng trang (slide là ảnh cũng đọc được) để tóm tắt, trợ giảng và tìm kiếm dùng.", style = MaterialTheme.typography.bodySmall)
                        Button({ docPdf() }, enabled = !dangDocPdf) { Text(if (dangDocPdf) tienDoPdf.ifBlank { "Đang đọc…" } else "Đọc chữ trong PDF") }
                        if (dangDocPdf) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                } else {
                    item("tieuDePdf") { TextButton({ moPdf = !moPdf }) { Text((if (moPdf) "▾ " else "▸ ") + "Chữ trong PDF theo đoạn (${doanPdf.size})", style = MaterialTheme.typography.titleSmall) } }
                    if (moPdf) itemsIndexed(doanPdf, key = { i, _ -> "p$i" }) { i, d -> Doan(d, "p$i") }
                }
            }
            if (tomTat != null) { item("b1") { BuocChep() }; item("b2") { BuocPhanTich() } }
            item("thongKe") {
                var mo by remember { mutableStateOf(false) }
                Panel(onClick = { mo = !mo }) {
                    Text((if (mo) "▾ " else "▸ ") + "Thống kê nhanh trên máy (theo mốc và ghi chú)", style = MaterialTheme.typography.titleSmall)
                    if (mo) MarkdownText(PhanTichBuoiHoc.markdown(meta, ghiPdf?.tomLuoc().orEmpty(), danhDauKhac))
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onBack) { ChuHinh("‹ Đã lưu") }
            Text(tenBai, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton({ suaTT = true }) { Text("Sửa") }
            TextButton({ hoiXoa = true }) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(listOfNotNull(ngay(meta.t0), if (meta.dur > 0) LessonStore.moc(meta.dur) else null, tt.chu).joinToString(" · "),
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton({ player?.let { if (it.isPlaying) it.pause() }; ghiTiep(meta) }) { ChuHinh("● Ghi tiếp cuộc họp này") }
        }
        if (player != null) Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ if (player.isPlaying) { player.pause(); dangPhat = false; LessonStore.nho(context, "giay_$token", viTri.toInt()) } else { player.start(); dangPhat = true } }) { Text(if (dangPhat) "⏸" else "▶") }
                Slider(viTri, { viTri = it; player.seekTo((it * 1000).toInt()) }, Modifier.weight(1f), valueRange = 0f..(player.duration / 1000f).coerceAtLeast(1f))
                KhungGio(viTri.toInt())
            }
        } else Text(if (meta.audio == null) "Không có bản ghi âm." else "Bản ghi âm đã bị xoá hoặc chưa mở được.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        val tenMoc = "Mốc (${meta.ghi.size + danhDauKhac.size})"
        if (rong) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Trái: tài liệu đang học (PDF, không có thì các mốc). Phải: nội dung và trợ giảng.
            Pdf(Modifier.weight(1.1f).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val coMoc = true
                if (coMoc) TabRow(when (tab) { 3 -> 1; 1 -> 2; else -> 0 }) {
                    Tab(tab != 1 && tab != 3, { doiTab(0) }, text = { Text("Ý chính") })
                    Tab(tab == 3, { doiTab(3) }, text = { Text("Trợ giảng") })
                    Tab(tab == 1, { doiTab(1) }, text = { Text(tenMoc) })
                }
                if (coMoc && tab == 1) Moc(Modifier.weight(1f)) else if (tab == 3) Giang(Modifier.weight(1f)) else NoiDung(Modifier.weight(1f))
            }
        } else {
            val t = tab.coerceIn(0, 3)
            ScrollableTabRow(listOf(2, 0, 3, 1).indexOf(t), edgePadding = 0.dp) {
                Tab(t == 2, { doiTab(2) }, text = { Text(if (meta.pdfFile == null || laGiayTrang(meta.pdfFile)) "Ghi chú" else "PDF, ghi chú") })
                Tab(t == 0, { doiTab(0) }, text = { Text("Ý chính") })
                Tab(t == 3, { doiTab(3) }, text = { Text("Trợ giảng") })
                Tab(t == 1, { doiTab(1) }, text = { Text(tenMoc) })
            }
            when (t) { 3 -> Giang(Modifier.weight(1f)); 1 -> Moc(Modifier.weight(1f)); 2 -> Pdf(Modifier.weight(1f)); else -> NoiDung(Modifier.weight(1f)) }
        }
    }
    if (suaTT) {
        var ten by remember { mutableStateOf(tenBai) }
        AlertDialog(
            onDismissRequest = { suaTT = false }, title = { Text("Đổi tên cuộc họp") },
            text = { OutlinedTextField(ten, { ten = it }, singleLine = true) },
            confirmButton = { TextButton({ if (ten.isNotBlank()) luu(meta.copy(title = "Cuộc họp: " + ten.trim())); suaTT = false }) { Text("Lưu") } },
            dismissButton = { TextButton({ suaTT = false }) { Text("Huỷ") } },
        )
    }
    if (hoiXoa) {
        var caGhiAm by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { hoiXoa = false },
            title = { Text("Xoá cuộc họp này?") },
            text = {
                Column {
                    Text("Xoá PDF, nét vẽ, mốc, ghi chú, văn bản và phân tích của cuộc họp này trên máy; không khôi phục được.")
                    if (meta.audio != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(caGhiAm, { caGhiAm = it }, Modifier.nhan("Xoá cả bản ghi âm")); Text("Xoá cả bản ghi âm")
                    }
                }
            },
            confirmButton = { TextButton({
                runCatching { player?.release() }
                val a = meta.audio
                LessonStore.xoa(context, meta)
                if (caGhiAm && a != null) scope.launch { repo.xoaGhiAm(a) }
                hoiXoa = false; onBack()
            }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ hoiXoa = false }) { Text("Huỷ") } },
        )
    }
}

@Composable
private fun produceBitmap(doc: PdfDoc, index: Int, width: Int) = androidx.compose.runtime.produceState<Bitmap?>(null, doc, index, width) {
    value = runCatching { doc.render(index, width) }.getOrNull()
}
