package com.drtamphuc.aiteam.os.ui

import android.app.SearchManager
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ngay.HieuAnh
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ngay.NhoNhanh
import com.drtamphuc.aiteam.os.ngay.Tien
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val GIO = DateTimeFormatter.ofPattern("HH:mm")
private fun lucNgan(m: KhongGian.Muc, nay: LocalDate): String = when (m.ngay) {
    nay -> Instant.ofEpochMilli(m.luc).atZone(ZoneId.systemDefault()).format(GIO)
    nay.minusDays(1) -> "Hôm qua"
    else -> "${m.ngay.dayOfMonth}/${m.ngay.monthValue}"
}

/** Ảnh đã lưu, giải mã ngoài luồng vẽ để cuộn không khựng. */
@Composable
private fun anhMuc(ten: String, canh: Int): ImageBitmap? {
    val context = LocalContext.current
    val a by produceState<ImageBitmap?>(DinhKem.anhNho("kg:$ten:$canh")?.asImageBitmap(), ten, canh) {
        if (value == null && ten.isNotBlank()) value = withContext(Dispatchers.IO) { runCatching {
            val f = File(KhongGian.thuMuc(context), ten).path
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(f, o)
            // Theo cạnh ngắn: ảnh chụp màn hình rất dài, thu theo cạnh dài thì chữ mờ.
            o.inSampleSize = DinhKem.tinhSampleSize(minOf(o.outWidth, o.outHeight), minOf(o.outWidth, o.outHeight), canh * 2); o.inJustDecodeBounds = false
            BitmapFactory.decodeFile(f, o)?.also { DinhKem.nhoAnh("kg:$ten:$canh", it) }?.asImageBitmap()
        }.getOrNull() }
    }
    return a
}

private data class Bo(val ten: String, val phu: String, val hinh: Int, val loc: String, val mau: Color)

private val MAU_BO = listOf(Color(0xFFFF7A1A), Color(0xFFFFB300), Color(0xFF12B886), Color(0xFF5B5BF6), Color(0xFFE64980), Color(0xFF1C9CF0))

/** Nút tròn nổi ở góc màn, dùng chung cho màn chính và màn chi tiết. */
@Composable
private fun NutTron(hinh: Int, ten: String, bam: () -> Unit) = Surface(bam, Modifier.size(48.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
    Box(contentAlignment = Alignment.Center) { Lu(hinh, Modifier.size(22.dp), label = ten) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KhongGianScreen(repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    var khoa by remember { mutableStateOf(KhoaKhongGian.dangKhoa(context)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) { if (!khoa) KhoaKhongGian.roi(context, nho = false) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START) { khoa = KhoaKhongGian.dangKhoa(context) }
    if (khoa) { ManKhoa { khoa = false }; return }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val nay = LocalDate.now()
    var lan by remember { mutableIntStateOf(0) }
    var ds by remember { mutableStateOf(emptyList<KhongGian.Muc>()) }
    var napXong by remember { mutableStateOf(false) }
    var moi by remember { mutableStateOf(emptyList<Pair<Uri, String>>()) }
    var tim by rememberSaveable { mutableStateOf("") }
    var moTim by rememberSaveable { mutableStateOf(false) }
    var loc by rememberSaveable { mutableStateOf("") }
    var mo by rememberSaveable { mutableStateOf<String?>(null) }
    var dangLuu by remember { mutableStateOf(false) }
    var hienCaiDat by rememberSaveable { mutableStateOf(false) }
    var hetBo by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var boRieng by remember { mutableStateOf(KhongGian.boTuDat(context)) }
    var datTen by rememberSaveable { mutableStateOf<String?>(null) }
    var chon by remember { mutableStateOf<Set<String>?>(null) }
    var hoiXoa by remember { mutableStateOf(false) }
    val dangDoc by HieuAnh.dang.collectAsState()
    val cuon = rememberLazyListState()
    LaunchedEffect(lan, dangDoc) {
        ds = withContext(Dispatchers.IO) { KhongGian.doc(context) }; napXong = true
        moi = withContext(Dispatchers.IO) { KhongGian.anhMoi(context) }
        // Ảnh còn dang dở (vừa chia sẻ, hoặc app từng bị đóng) thì đọc nốt.
        if (ds.any { it.the == null }) {
            withContext(Dispatchers.IO) { KhongGian.docConLai(context) }
            ds = withContext(Dispatchers.IO) { KhongGian.doc(context) }
        }
        withContext(Dispatchers.IO) { HieuAnh.docLaiTrang(context, ds); KhongGian.doc(context) }.let { ds = it }
    }
    val ban by KhongGian.doi.collectAsState()
    LaunchedEffect(ban) { if (napXong) ds = withContext(Dispatchers.IO) { KhongGian.doc(context) } }
    ds.firstOrNull { it.id == mo }?.let { m ->
        BackHandler { mo = null }
        ChiTietNho(m, m.id in dangDoc, go, dong = { mo = null }, doi = { lan++ })
        return
    }
    fun luuAnh(a: List<Pair<Uri, String>>) { if (dangLuu || a.isEmpty()) return; dangLuu = true
        scope.launch { withContext(Dispatchers.IO) { a.forEach { (uri, ten) -> KhongGian.chepAnh(context, uri, ten)?.let { HieuAnh.docHet(context, it); lan++ } } }; dangLuu = false; lan++ } }
    val chonAnh = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { u -> luuAnh(u.map { it to "" }) }

    val lui = LocalBack.current
    fun veDau() { loc = ""; tim = ""; moTim = false }
    BackHandler(chon != null || loc.isNotEmpty() || moTim) { if (chon != null) chon = null else veDau() }

    val hien = remember(ds, tim, loc, boRieng) { KhongGian.tim(ds, tim).filter { m -> when {
        loc.isBlank() -> true
        loc.startsWith("app:") -> m.app == loc.drop(4)
        loc == "hen" -> m.hen(nay) != null
        loc == "tien" -> m.tien != null
        loc.startsWith("bo:") -> KhongGian.thuocBo(m, loc.drop(3))
        else -> m.loaiMuc(nay) == loc
    } } }
    // Cùng một nội dung lưu nhiều lần trong ngày chỉ chiếm một thẻ; chạm để xem các bản còn lại.
    var moNhom by remember { mutableStateOf(emptySet<String>()) }
    fun khoaNhom(m: KhongGian.Muc) = m.app + "|" + m.ngay + "|" + m.tien + "|" + if (m.anh.isNotBlank() && !m.daDoc) m.id else KhongGian.gon(m.tieu)
    val nhom = remember(hien) { hien.groupBy { khoaNhom(it) } }
    val gonLai = remember(hien, moNhom, chon == null) { if (chon != null) hien else hien.filter { m -> khoaNhom(m).let { k -> k in moNhom || nhom[k]?.first()?.id == m.id } } }
    val bo = remember(ds, boRieng) { buildList {
        ds.filter { it.tien != null && !it.laThu }.takeIf { it.isNotEmpty() }?.let { g -> add(Bo("Giao dịch", Tien.doc(g.sumOf { it.tien!! }), R.drawable.lu_store, "tien", MAU_BO[0])) }
        ds.count { it.hen(nay) != null }.takeIf { it > 0 }?.let { add(Bo("Sắp tới", "$it ngày hẹn", R.drawable.lu_calendar, "hen", MAU_BO[2])) }
        ds.count { it.noi }.takeIf { it > 0 }?.let { add(Bo("Giọng nói", "$it bản ghi nhớ", R.drawable.lu_mic, "app:" + KhongGian.NOI, MAU_BO[3])) }
        ds.count { it.app == KhongGian.DAN }.takeIf { it > 0 }?.let { add(Bo("Lời dặn", "$it điều", R.drawable.lu_message_square, "app:" + KhongGian.DAN, MAU_BO[4])) }
        boRieng.forEachIndexed { i, b -> add(Bo(b, "${ds.count { KhongGian.thuocBo(it, b) }} mục", R.drawable.lu_folder_open, "bo:$b", MAU_BO[(i + 5) % MAU_BO.size])) }
    } }
    val boMo = bo.firstOrNull { it.loc == loc }
    val rong = LocalConfiguration.current.screenWidthDp
    val cot = if (rong >= 1000) 3 else if (rong >= 600) 2 else 1
    val le = if (rong > 1168) ((rong - 1120) / 2).dp else if (rong >= 600) 24.dp else 16.dp

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), cuon, PaddingValues(le, 12.dp, le, 112.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item("dau") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (loc.isNotEmpty() || moTim) NutTron(R.drawable.lu_arrow_left, "Quay lại") { veDau() } else if (lui != null) NutTron(R.drawable.lu_arrow_left, "Quay lại", lui)
                    if (moTim) {
                        val f = remember { FocusRequester() }; LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
                        OutlinedTextField(tim, { tim = it }, Modifier.weight(1f).focusRequester(f), placeholder = { Text("Tìm trong Ký Ức") }, singleLine = true, shape = CircleShape,
                            trailingIcon = if (tim.isBlank()) null else { { IconButton({ tim = "" }) { Lu(R.drawable.lu_x, Modifier.size(18.dp), label = "Xoá chữ tìm") } } })
                    } else {
                        Spacer(Modifier.weight(1f))
                        if (ds.isNotEmpty()) NutTron(R.drawable.lu_search, "Tìm") { moTim = true }
                        Box {
                            NutTron(R.drawable.lu_ellipsis, "Tuỳ chọn") { menu = true }
                            DropdownMenu(menu, { menu = false }) {
                                @Composable fun M(chu: String, hinh: Int, f: () -> Unit) = DropdownMenuItem({ Text(chu) }, { menu = false; f() }, leadingIcon = { Lu(hinh, Modifier.size(20.dp)) })
                                M("Thêm ảnh có sẵn", R.drawable.lu_image) { chonAnh.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                                M("Tạo bộ sưu tập", R.drawable.lu_plus) { datTen = "" }
                                if (ds.isNotEmpty()) M("Chọn nhiều mục", R.drawable.lu_circle_check) { chon = emptySet() }
                                if (loc.startsWith("bo:")) M("Bỏ bộ này, giữ các mục", R.drawable.lu_trash) { val b = loc.drop(3); loc = ""; scope.launch { withContext(Dispatchers.IO) { KhongGian.boBo(context, b) }; boRieng = KhongGian.boTuDat(context); lan++ } }
                                M(if (hienCaiDat) "Ẩn cách ghi nhớ" else "Cách PAOS ghi nhớ", R.drawable.lu_settings) { hienCaiDat = !hienCaiDat }
                            }
                        }
                    }
                }
            }
            if (!moTim) item("ten") { Column(Modifier.padding(horizontal = 4.dp)) {
                Text(boMo?.ten ?: "Ký Ức", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text(when { boMo != null -> boMo.phu; ds.isEmpty() -> "Nơi giữ những gì bạn thấy"; else -> "${ds.size} điều đã nhớ" }, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
            } }
            if (hienCaiDat || (napXong && ds.isEmpty() && !NhoNhanh.bat(context))) item("nho") { Panel { ChupLaNho(); TuTomTat(); KhoaVaLoiTat() } }
            // Linh vật nói đúng điều đáng làm ngay, chạm vào là làm.
            if (loc.isEmpty() && tim.isBlank() && !moTim && napXong) item("loi") {
                val hen = ds.filter { it.hen(nay) != null }.minByOrNull { it.hen(nay)!! }
                val homNay = ds.count { it.ngay == nay }
                val (chu, lam) = when {
                    dangLuu -> "Em đang đọc ảnh…" to null
                    moi.isNotEmpty() -> "Hôm nay có ${moi.size} ảnh chưa lưu. Chạm để em giữ giúp nhé." to { luuAnh(moi) }
                    hen != null -> "${NhoNhanh.ngayDoc(hen.hen(nay)!!.toString())}: ${hen.tieu}" to { mo = hen.id }
                    homNay > 0 -> "Hôm nay bạn đã lưu $homNay điều. Cần nhớ lại gì cứ hỏi em." to null
                    ds.isEmpty() -> "Ở app khác, bấm Chia sẻ rồi chọn Lưu vào PAOS. Hoặc chạm đây để thêm ảnh có sẵn." to { chonAnh.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    else -> "Quên gì cứ hỏi, em tìm trong mọi thứ bạn đã lưu." to null
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaosRobot(if (dangLuu) RobotState.THINKING else RobotState.IDLE, 56.dp) { lam?.invoke() }
                    Surface({ lam?.invoke() }, Modifier.weight(1f, fill = false), enabled = lam != null, shape = RoundedCornerShape(6.dp, 22.dp, 22.dp, 22.dp), color = cs.surface) {
                        Text(chu, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (ds.isNotEmpty() && loc.isEmpty() && tim.isBlank() && !moTim) item("bo") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Bộ sưu tập", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (bo.size > 2) TextButton({ hetBo = !hetBo }) { Text(if (hetBo) "Thu gọn" else "Tất cả ${bo.size}"); Lu(if (hetBo) R.drawable.lu_chevron_up else R.drawable.lu_chevron_right, Modifier.size(18.dp)) }
                    }
                    val o: @Composable () -> Unit = { bo.forEach { b -> OBo(b) { loc = b.loc; scope.launch { cuon.scrollToItem(0) } } }; OBo(Bo("Tạo bộ", "Tự gom theo tên", R.drawable.lu_plus, "", cs.primary)) { datTen = "" } }
                    if (hetBo) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { o() }
                    else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) { o() }
                }
            }
            if (ds.isNotEmpty() && loc.isEmpty() || loc.isNotEmpty() && boMo == null) item("loc") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (tim.isBlank()) Text("Kỷ niệm", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val apps = ds.filter { it.app.isNotBlank() && !it.noi && it.app != KhongGian.DAN }.groupingBy { it.app }.eachCount().entries.sortedByDescending { it.value }.take(8)
                    val loais = ds.groupingBy { it.loaiMuc(nay) }.eachCount().entries.filter { it.key != "Có ngày hẹn" && it.key != "Giao dịch" }.sortedByDescending { it.value }.take(6)
                    if (ds.size >= 3) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VienLoc("Tất cả", null, loc.isEmpty()) { loc = "" }
                        apps.forEach { (a, n) -> VienLoc(a, n, loc == "app:$a") { loc = if (loc == "app:$a") "" else "app:$a" } }
                        loais.forEach { (l, n) -> VienLoc(l, n, loc == l) { loc = if (loc == l) "" else l } }
                    }
                }
            }
            if (napXong && hien.isEmpty() && ds.isNotEmpty()) item("rong") { Text("Không thấy mục nào khớp. Thử hỏi bằng câu ở nút bên dưới.", Modifier.padding(8.dp), color = cs.onSurfaceVariant) }
            items(gonLai.chunked(cot), key = { h -> h.first().id }) { hang ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    hang.forEach { m -> Column(Modifier.weight(1f)) { TheNhoUi(m, nay, m.id in dangDoc, chon?.contains(m.id), Modifier.fillMaxWidth(), giu = { chon = (chon ?: emptySet()) + m.id }) {
                        chon?.let { c -> chon = if (m.id in c) c - m.id else c + m.id } ?: run { mo = m.id }
                    }
                        val k = khoaNhom(m); val n = nhom[k].orEmpty()
                        if (chon == null && n.size > 1 && n.first().id == m.id) TextButton({ moNhom = if (k in moNhom) moNhom - k else moNhom + k }) { Text(if (k in moNhom) "Thu gọn" else "Còn ${n.size - 1} mục giống vậy") }
                    } }
                    repeat(cot - hang.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        chon?.let { c -> Surface(Modifier.align(Alignment.BottomCenter).padding(16.dp).widthIn(max = 520.dp), shape = RoundedCornerShape(28.dp), color = cs.surface, shadowElevation = 10.dp) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ chon = null }) { Text("Huỷ") }
                Text("Đã chọn ${c.size}", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                if (boRieng.isNotEmpty()) { var xep by remember { mutableStateOf(false) }
                    Box { TextButton({ xep = true }, enabled = c.isNotEmpty()) { Text("Xếp vào bộ") }
                        DropdownMenu(xep, { xep = false }) { boRieng.forEach { b -> DropdownMenuItem({ Text(b) }, { xep = false; scope.launch { withContext(Dispatchers.IO) { c.forEach { id -> KhongGian.suaMuc(context, id) { it.copy(bo = b) } } }; chon = null; lan++ } }) } } } }
                TextButton({ hoiXoa = true }, enabled = c.isNotEmpty()) { Text("Xoá", color = if (c.isEmpty()) cs.onSurfaceVariant else cs.error) }
            }
        } } ?: if (ds.isNotEmpty()) HoiKyUc(null, Modifier.align(Alignment.BottomCenter), { mo = it }) { ds } else Unit
    }
    if (hoiXoa) AlertDialog({ hoiXoa = false }, confirmButton = { TextButton({ val c = chon.orEmpty(); hoiXoa = false; chon = null; scope.launch { withContext(Dispatchers.IO) { c.forEach { KhongGian.xoa(context, it) } }; lan++ } }) { Text("Xoá", color = cs.error) } },
        dismissButton = { TextButton({ hoiXoa = false }) { Text("Giữ lại") } }, title = { Text("Xoá ${chon.orEmpty().size} mục?") }, text = { Text("Các mục này mất khỏi Ký Ức trên máy này. Ảnh gốc trong Bộ sưu tập ảnh không bị đụng tới.") })
    datTen?.let { t -> AlertDialog({ datTen = null }, confirmButton = { TextButton({ KhongGian.themBo(context, t)?.let { b -> boRieng = KhongGian.boTuDat(context); datTen = null; loc = "bo:$b" } }, enabled = t.trim().length >= 2) { Text("Tạo") } },
        dismissButton = { TextButton({ datTen = null }) { Text("Huỷ") } }, title = { Text("Bộ sưu tập mới") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(t, { datTen = it }, Modifier.fillMaxWidth(), label = { Text("Tên bộ sưu tập") }, placeholder = { Text("Ví dụ: Dược liệu") }, singleLine = true)
            Text("PAOS tự gom mọi thứ có nhắc tới tên này.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } }) }
}

/** Ô bộ sưu tập vuông lớn: tên, số liệu và hình minh hoạ xếp chồng. */
@Composable
private fun OBo(b: Bo, bam: () -> Unit) = Surface(bam, Modifier.size(158.dp).paosPressScale(enabled = true, haptic = true), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface) {
    Column(Modifier.padding(16.dp)) {
        Text(b.ten, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(b.phu, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
            listOf(.28f, .55f).forEach { a -> Box(Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).background(b.mau.copy(alpha = a))) }
            Box(Modifier.size(46.dp).clip(CircleShape).background(b.mau), contentAlignment = Alignment.Center) { Lu(b.hinh, Modifier.size(24.dp), tint = Color.White) }
        }
    }
}

@Composable
private fun VienLoc(ten: String, so: Int?, chon: Boolean, bam: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(bam, Modifier.semantics { selected = chon }, shape = CircleShape, color = if (chon) cs.onSurface else cs.surface, contentColor = if (chon) cs.surface else cs.onSurface) {
        Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(ten, style = MaterialTheme.typography.titleSmall, maxLines = 1); if (so != null) Text("$so", style = MaterialTheme.typography.labelLarge, color = LocalContentColor.current.copy(alpha = .6f))
        }
    }
}

private fun hinhLoai(m: KhongGian.Muc) = when { m.noi -> R.drawable.lu_mic; m.app == KhongGian.DAN -> R.drawable.lu_message_square; m.link.isNotBlank() -> R.drawable.lu_link; m.anh.isNotBlank() -> R.drawable.lu_image; else -> R.drawable.lu_file_text }

/** Thẻ rộng: tiêu đề, hai dòng tóm tắt đọc được ngay, ảnh nhỏ bên phải. Giữ để chọn nhiều mục. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TheNhoUi(m: KhongGian.Muc, nay: LocalDate, dang: Boolean, chon: Boolean?, modifier: Modifier, giu: () -> Unit, mo: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val viec = remember(m.chu, m.the) { if (m.the?.loai == "Giao dịch") 0 else NhoNhanh.viec(m.chinh).size }
    val tom = remember(m.chu, m.the) { m.the?.tom?.ifBlank { null } ?: m.the?.hinh?.ifBlank { null } ?: m.chinh.replace(Regex("\\s+"), " ").trim().removePrefix(m.tieu).trim().take(200) }
    Surface(modifier.clip(RoundedCornerShape(26.dp)).combinedClickable(onLongClickLabel = "Chọn nhiều mục", onLongClick = giu, onClick = mo), color = cs.surface) {
        Column {
            if (dang) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
            Row(Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 92.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(m.tieu, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (tom.isNotBlank()) Text(tom, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Lu(if (viec > 0) R.drawable.lu_calendar else hinhLoai(m), Modifier.size(16.dp), tint = if (viec > 0) cs.primary else cs.onSurfaceVariant)
                        Text(if (dang) "Đang đọc…" else listOf(if (viec > 0) "$viec việc có hẹn" else m.app.ifBlank { m.loaiMuc(nay) }, lucNgan(m, nay)).joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = if (viec > 0) cs.primary else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (chon != null) Lu(if (chon) R.drawable.lu_circle_check else R.drawable.lu_circle, Modifier.size(26.dp), tint = if (chon) cs.primary else cs.outline, label = if (chon) "Đã chọn" else "Chưa chọn")
                else if (m.anh.isNotBlank()) anhMuc(m.anh, 240).let { a ->
                    Box(Modifier.size(76.dp, 96.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceVariant)) { if (a != null) Image(a, m.the?.hinh?.ifBlank { null } ?: "Ảnh đã lưu", Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop) }
                }
            }
        }
    }
}

/** Nút "Đặt câu hỏi" nổi ở đáy; chạm là bung ô hỏi kèm câu gợi ý. [muc] khác null: hỏi riêng về mục đó. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HoiKyUc(muc: KhongGian.Muc?, modifier: Modifier, moMuc: (String) -> Unit, lay: () -> List<KhongGian.Muc>) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); val cs = MaterialTheme.colorScheme; val nay = LocalDate.now()
    val noi = remember { HieuAnh.noiDoc(context) }
    var mo by rememberSaveable(muc?.id) { mutableStateOf(false) }
    var cau by rememberSaveable(muc?.id) { mutableStateOf("") }
    var dap by rememberSaveable(muc?.id) { mutableStateOf<String?>(null) }
    var goiY by rememberSaveable(muc?.id) { mutableStateOf(emptyList<String>()) }
    var nguon by remember(muc?.id) { mutableStateOf(emptyList<KhongGian.Muc>()) }
    var dang by remember(muc?.id) { mutableStateOf(false) }
    fun hoi(c0: String) { val c = c0.trim(); if (c.isEmpty() || dang) return; cau = c; dang = true; dap = null; nguon = emptyList()
        scope.launch {
            val ds = lay()
            if (muc != null) {
                val t = withContext(Dispatchers.IO) { HieuAnh.hoi(context, muc.id, c) }
                dap = t?.first ?: if (noi.isEmpty()) "Nối một AI để hỏi về nội dung này. Vào Cài đặt, Nối AI của bạn." else "Chưa hỏi được $noi lúc này. Thử lại sau ít phút."
                goiY = t?.second.orEmpty()
            } else {
                // Câu trả lời được từ dữ liệu trên máy thì trả ngay, không cần mạng.
                val may = withContext(Dispatchers.Default) { com.drtamphuc.aiteam.os.brain.NhoLai.traLoi(c, ds, nay) ?: com.drtamphuc.aiteam.os.brain.NhoLai.chiTieu(c, ds, nay) }
                if (may != null) dap = may
                else {
                    val t = if (noi.isEmpty()) null else withContext(Dispatchers.IO) { HieuAnh.hoiTatCa(context, c) }
                    val gan = if (t == null) KhongGian.tim(ds, c).take(4) else t.second
                    dap = t?.first ?: when { gan.isNotEmpty() -> "Em thấy các mục này gần với câu hỏi:"; noi.isEmpty() -> "Chưa thấy mục nào khớp. Nối một AI trong Cài đặt để em hiểu câu hỏi khó hơn."; else -> "Chưa hỏi được $noi lúc này. Thử lại sau ít phút." }
                    nguon = gan
                }
            }
            dang = false
        } }
    BackHandler(mo) { mo = false }
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).animateContentSize(), contentAlignment = Alignment.BottomCenter) {
        if (!mo) Surface({ mo = true }, Modifier.paosPressScale(enabled = true, haptic = true), shape = CircleShape, color = cs.surface, shadowElevation = 10.dp) {
            Row(Modifier.heightIn(min = 58.dp).padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Lu(R.drawable.lu_sparkles, Modifier.size(26.dp), tint = cs.primary); Text("Đặt câu hỏi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        } else Surface(Modifier.widthIn(max = 640.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = cs.surface, shadowElevation = 14.dp) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (dang) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Đang xem lại…", style = MaterialTheme.typography.bodySmall) }
                dap?.let { d -> Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MarkdownText(d, Modifier.fillMaxWidth())
                    nguon.forEach { m -> TextButton({ moMuc(m.id) }, contentPadding = PaddingValues(vertical = 4.dp)) { Lu(hinhLoai(m), Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("${m.tieu}, ${lucNgan(m, nay)}", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                    TextButton({ context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("PAOS", stripMarkdownForSpeech(d))) }) { Text("Chép câu trả lời") }
                } }
                if (!dang && (dap == null || goiY.isNotEmpty())) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (if (muc != null) goiY.ifEmpty { if (noi.isEmpty()) emptyList() else HieuAnh.goiY(muc.loaiMuc(nay), muc.hen(nay) != null) } else listOf("Tôi sắp có hẹn gì?", "Tháng này tôi đã chi bao nhiêu?", "Hôm nay tôi đã lưu gì?")).take(3).forEach { g -> AssistChip({ hoi(g) }, { Text(g) }, shape = CircleShape) }
                }
                val f = remember { FocusRequester() }; LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton({ mo = false }) { Lu(R.drawable.lu_x, Modifier.size(20.dp), label = "Đóng ô hỏi") }
                    OutlinedTextField(cau, { cau = it }, Modifier.weight(1f).focusRequester(f), placeholder = { Text(if (muc == null) "Hỏi về điều đã lưu" else "Hỏi về nội dung này") }, maxLines = 3, shape = RoundedCornerShape(24.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { hoi(cau) }))
                    IconButton({ hoi(cau) }, Modifier.size(48.dp).clip(CircleShape).background(if (cau.isBlank()) cs.surfaceVariant else cs.primary), enabled = cau.isNotBlank() && !dang) { Lu(R.drawable.lu_arrow_up, Modifier.size(22.dp), tint = if (cau.isBlank()) cs.onSurfaceVariant else cs.onPrimary, label = "Hỏi") }
                }
            }
        }
    }
}

/** Công tắc cho AI tóm tắt ngay; nói rõ nội dung đi đâu trước khi bật. */
@Composable
fun TuTomTat() {
    val c = LocalContext.current
    var bat by remember { mutableStateOf(HieuAnh.tuTom(c)) }
    val noi = remember { HieuAnh.noiDoc(c) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Để AI tóm tắt ngay", style = MaterialTheme.typography.titleMedium)
            Text(when (noi) {
                "" -> "Nối một AI (Gemini có mức miễn phí) để PAOS hiểu cả hình và tự viết tóm tắt. Chưa nối thì PAOS vẫn đọc chữ và nhận ra hình trên máy."
                "AI trên máy" -> "Lưu xong là tự tóm tắt, đọc hoàn toàn trên máy."
                else -> "Lưu xong là tự tóm tắt. Ảnh được gửi tới $noi để đọc. Ảnh có mật khẩu, mã xác minh, số thẻ, hồ sơ bệnh thì không gửi."
            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (noi.isNotEmpty()) androidx.compose.material3.Switch(bat, { bat = it; HieuAnh.datTuTom(c, it) }, Modifier.nhan("Để AI tóm tắt ngay"))
    }
}

/** Chi tiết: ảnh nằm sau, tấm nội dung bo tròn kéo đè lên; tóm tắt đọc trước, thao tác một hàng, câu hỏi luôn ở đáy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChiTietNho(m: KhongGian.Muc, dang: Boolean, go: (Screen) -> Unit, dong: () -> Unit, doi: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val nay = LocalDate.now()
    val noi = remember { HieuAnh.noiDoc(context) }
    var to by rememberSaveable(m.id) { mutableStateOf(false) }
    var hetChu by rememberSaveable(m.id) { mutableStateOf(false) }
    var hoiXoa by remember(m.id) { mutableStateOf(false) }
    var menu by remember(m.id) { mutableStateOf(false) }
    var bao by remember(m.id) { mutableStateOf<String?>(null) }
    var ghi by rememberSaveable(m.id) { mutableStateOf(m.ghiChu) }
    var moGhi by rememberSaveable(m.id) { mutableStateOf(m.ghiChu.isNotBlank()) }
    val viec = remember(m.chu, m.the) { if (m.the?.loai == "Giao dịch") emptyList() else NhoNhanh.viec(m.chinh) }
    val the = m.the
    fun chay(i: Intent, loi: String) { runCatching { context.startActivity(i) }.onFailure { bao = loi } }
    fun chiaSe() {
        val chu = listOf(m.tieu, the?.tom.orEmpty(), the?.chiTiet.orEmpty().joinToString("\n") { "${it.first}: ${it.second}" }, m.link).filter { it.isNotBlank() }.joinToString("\n\n")
        val i = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, chu)
        if (m.anh.isNotBlank()) i.setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uriTep(context, File(KhongGian.thuMuc(context), m.anh))).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) else i.setType("text/plain")
        chay(Intent.createChooser(i, "Chia sẻ"), "Máy chưa có ứng dụng nhận chia sẻ.")
    }
    val rong = LocalConfiguration.current.screenWidthDp; val haiCot = rong >= 840 && m.anh.isNotBlank()
    val anh = if (m.anh.isBlank()) null else anhMuc(m.anh, 1100)
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            if (haiCot) Box(Modifier.weight(.8f).fillMaxHeight().padding(start = 24.dp, top = 76.dp, bottom = 24.dp), contentAlignment = Alignment.TopCenter) {
                if (anh != null) Image(anh, "Ảnh đã lưu", Modifier.clip(RoundedCornerShape(26.dp)).fillMaxSize(), contentScale = ContentScale.Fit)
            }
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(top = if (haiCot || m.anh.isBlank()) 76.dp else 0.dp, bottom = 112.dp)) {
                if (!haiCot && m.anh.isNotBlank()) item("anh") {
                    Box(Modifier.fillMaxWidth().background(cs.surfaceVariant).clickable { to = !to }.then(if (to) Modifier else Modifier.height(330.dp)).padding(start = if (to) 0.dp else 64.dp, end = if (to) 0.dp else 64.dp, top = 76.dp)) {
                        if (anh != null) Image(anh, "Ảnh đã lưu, chạm để phóng to hoặc thu nhỏ", Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)), alignment = Alignment.TopCenter, contentScale = ContentScale.FillWidth)
                        if (!to && m.link.isNotBlank()) Surface({ chay(Intent(Intent.ACTION_VIEW, Uri.parse(m.link)), "Máy chưa mở được liên kết này.") }, Modifier.align(Alignment.BottomStart).offset((-44).dp, (-44).dp), shape = RoundedCornerShape(20.dp), color = Color(0xE6555A60), contentColor = Color.White) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { Text("Mở trang gốc", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = .75f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Lu(R.drawable.lu_link, Modifier.size(18.dp)); Text(m.app.ifBlank { "Liên kết" }, style = MaterialTheme.typography.titleSmall, maxLines = 1) } } }
                    }
                }
                item("tam") {
                    Surface(Modifier.fillMaxWidth().then(if (!haiCot && m.anh.isNotBlank()) Modifier.offset(y = (-24).dp) else Modifier.padding(horizontal = 16.dp)), shape = if (!haiCot && m.anh.isNotBlank()) RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) else RoundedCornerShape(28.dp), color = cs.surface) {
                        Column(Modifier.padding(horizontal = 22.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(m.tieu, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Lu(hinhLoai(m), Modifier.size(17.dp), tint = cs.onSurfaceVariant)
                                    Text(listOf(m.app, m.loaiMuc(nay), lucNgan(m, nay)).filter { it.isNotBlank() }.distinct().joinToString(" · "), style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant) }
                            }
                            bao?.let { Text(it, color = cs.primary) }
                            if (viec.isNotEmpty()) Surface(shape = RoundedCornerShape(20.dp), color = cs.primaryContainer) { Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                NenIcon(R.drawable.lu_calendar, Mau.Lam, 36.dp)
                                Column(Modifier.weight(1f)) { viec.take(3).forEach { Text("${NhoNhanh.ngayDoc(it.han)}: ${it.ten}", color = cs.onPrimaryContainer) } }
                                Button({ scope.launch { val n = NhoNhanh.them(context, viec); bao = if (n == 0) "Đã có sẵn trong Việc." else "Đã thêm $n việc, tới lúc PAOS nhắc." } }) { Text("Nhắc tôi") }
                            } }
                            if (dang) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("$noi đang đọc cả hình lẫn chữ…", style = MaterialTheme.typography.bodySmall) }
                            if (!the?.tom.isNullOrBlank() || !the?.hinh.isNullOrBlank() || the?.chiTiet.orEmpty().isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Lu(R.drawable.lu_sparkles, Modifier.size(22.dp), tint = cs.primary); Text("Tóm tắt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                                if (!the?.tom.isNullOrBlank()) Text(the!!.tom, style = MaterialTheme.typography.bodyLarge)
                                if (!the?.hinh.isNullOrBlank() && the!!.hinh != the.tom) Text(the.hinh, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
                                the?.chiTiet.orEmpty().forEach { (k, v) -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { Text("•", color = cs.primary); Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("$k: ") }; append(v) }, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge) } }
                                if (the != null && the.tu != "may") Text("Viết bởi ${the.tu}. Nên xem lại số liệu trước khi dùng.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            if (!dang && (the == null || the.tu == "may")) {
                                if (noi.isNotEmpty()) FilledTonalButton({ scope.launch { val ok = withContext(Dispatchers.IO) { HieuAnh.tom(context, m.id) }; if (!ok) bao = "Lúc này em chưa viết được tóm tắt nào chắc đúng, nên giữ nguyên thông tin đọc từ ảnh."; doi() } }) { Lu(R.drawable.lu_sparkles, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Tóm tắt bằng AI") }
                                else TextButton({ go(Screen.GUIDE_API) }) { Text("Nối AI để tóm tắt cả hình") }
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (m.anh.isNotBlank()) NutLam(R.drawable.lu_wand_sparkles, "Sửa ảnh") { chay(Intent(context, SuaAnhActivity::class.java).putExtra("muc", m.id), "Chưa mở được màn sửa ảnh.") }
                                if (m.link.isNotBlank()) NutLam(R.drawable.lu_link, "Trang gốc") { chay(Intent(Intent.ACTION_VIEW, Uri.parse(m.link)), "Máy chưa mở được liên kết này.") }
                                if (the?.loai == "Địa điểm") NutLam(R.drawable.lu_pin, "Chỉ đường") { chay(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(the.chiTiet.firstOrNull { KhongGian.gon(it.first).contains("dia chi") }?.second ?: m.tieu))), "Máy chưa có ứng dụng bản đồ.") }
                                if (m.anh.isNotBlank() && NhoNhanh.nenDich(m.chu)) NutLam(R.drawable.lu_message_square, "Dịch") { chay(Intent(context, DichManActivity::class.java).putExtra("muc", m.id), "Chưa mở được bản dịch.") }
                                NutLam(R.drawable.lu_pen_line, "Ghi chú") { moGhi = !moGhi }
                                NutLam(R.drawable.lu_search, "Tìm thêm") { chay(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, m.tieu), "Máy chưa có ứng dụng tìm kiếm.") }
                                if (m.chu.isNotBlank()) NutLam(R.drawable.lu_copy, "Chép chữ") { context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("PAOS", HieuAnh.deDoc(m))); bao = "Đã chép chữ." }
                            }
                            if (moGhi) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(ghi, { ghi = it }, Modifier.fillMaxWidth(), label = { Text("Ghi chú của bạn") }, minLines = 2, shape = RoundedCornerShape(20.dp))
                                if (ghi.trim() != m.ghiChu) Button({ KhongGian.suaMuc(context, m.id) { it.copy(ghiChu = ghi.trim()) }; doi(); bao = "Đã lưu ghi chú." }) { Text("Lưu") }
                            }
                            val bo = remember { KhongGian.boTuDat(context) }
                            if (bo.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { bo.forEach { b -> val trong = KhongGian.thuocBo(m, b); FilterChip(trong, { KhongGian.suaMuc(context, m.id) { it.copy(bo = if (trong) "" else b) }; doi() }, { Text(b) }, shape = CircleShape) } }
                            if (m.chu.isNotBlank()) Column(Modifier.clickable { hetChu = !hetChu }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (m.noi || m.app == KhongGian.DAN) "Lời đã nói" else "Chữ trong nội dung", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(remember(m.chu) { HieuAnh.deDoc(m) }, style = MaterialTheme.typography.bodyMedium, maxLines = if (hetChu) Int.MAX_VALUE else 5, overflow = TextOverflow.Ellipsis)
                                if (!hetChu && m.chu.length > 260) Text("Chạm để xem hết", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NutTron(R.drawable.lu_arrow_left, "Quay lại", dong); Spacer(Modifier.weight(1f)); NutTron(R.drawable.lu_upload, "Chia sẻ") { chiaSe() }
            Box { NutTron(R.drawable.lu_ellipsis, "Tuỳ chọn") { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    if (m.anh.isNotBlank() && noi.isNotEmpty()) DropdownMenuItem({ Text("Viết chú thích để đăng") }, { menu = false; scope.launch { bao = "Đang viết chú thích…"; bao = withContext(Dispatchers.IO) { HieuAnh.hoi(context, m.id, "Viết 3 chú thích ngắn, tự nhiên để đăng bài kèm ảnh này") }?.first ?: "Chưa viết được lúc này." } }, leadingIcon = { Lu(R.drawable.lu_pen_line, Modifier.size(20.dp)) })
                    DropdownMenuItem({ Text("Xoá mục này", color = cs.error) }, { menu = false; hoiXoa = true }, leadingIcon = { Lu(R.drawable.lu_trash, Modifier.size(20.dp), tint = cs.error) })
                } }
        }
        HoiKyUc(m, Modifier.align(Alignment.BottomCenter), {}) { listOf(m) }
    }
    if (hoiXoa) AlertDialog({ hoiXoa = false }, confirmButton = { TextButton({ hoiXoa = false; KhongGian.xoa(context, m.id); doi(); dong() }) { Text("Xoá", color = cs.error) } }, dismissButton = { TextButton({ hoiXoa = false }) { Text("Giữ lại") } }, title = { Text("Xoá mục này khỏi Ký Ức?") })
}

/** Nút thao tác dạng ô tròn có chữ dưới, nhìn là biết làm gì. */
@Composable
private fun NutLam(hinh: Int, ten: String, bam: () -> Unit) = Column(Modifier.width(78.dp).clip(RoundedCornerShape(20.dp)).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = bam).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = .1f)), contentAlignment = Alignment.Center) { Lu(hinh, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary) }
    Text(ten, style = MaterialTheme.typography.labelMedium, maxLines = 1)
}

/** Khép ngày: những gì người dùng đã quan tâm hôm nay. */
@Composable
internal fun TheDaLuu(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val nay = LocalDate.now()
    val ban by KhongGian.doi.collectAsState()
    val ds = remember(ban) { KhongGian.doc(context).filter { it.ngay == nay } }
    if (ds.isEmpty()) return
    Panel {
        Text("Hôm nay bạn đã lưu ${ds.size} mục", style = MaterialTheme.typography.titleSmall)
        ds.groupingBy { it.loaiMuc(nay) }.eachCount().let { n -> Text(n.entries.joinToString(" · ") { "${it.key}: ${it.value}" }, style = MaterialTheme.typography.bodySmall) }
        if (!KhoaKhongGian.bat(context)) ds.take(5).forEach { Text("• " + it.tieu, style = MaterialTheme.typography.bodyMedium, maxLines = 1) }
        TextButton({ go(Screen.KHONG_GIAN) }) { Text("Mở Ký Ức") }
    }
}
