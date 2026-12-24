package com.drtamphuc.aiteam.os.ui.note

import com.drtamphuc.aiteam.os.ui.ChuHinh
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.Note
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.note.KhoGhi
import com.drtamphuc.aiteam.os.note.SoGhi
import com.drtamphuc.aiteam.os.note.VeTrang
import com.drtamphuc.aiteam.os.ui.DauTrang
import com.drtamphuc.aiteam.os.ui.GhiChuNhanh
import com.drtamphuc.aiteam.os.ui.Handoff
import com.drtamphuc.aiteam.os.ui.KhoaKhongGian
import com.drtamphuc.aiteam.os.ui.Lu
import com.drtamphuc.aiteam.os.ui.PdfDoc
import com.drtamphuc.aiteam.os.ui.Text
import com.drtamphuc.aiteam.os.ui.khopTim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAT = "*"; private const val SAO = "*sao"; private const val KHOA = "*khoa"; private const val RAC = "*rac"
private data class Mo(val id: String?, val chu: String, val pdf: String = "")
private enum class Kieu(val ten: String) { LUOI("Lưới"), TO("Lưới lớn"), DS("Danh sách") }

/** App Ghi chú: trang đầu là lưới ảnh các ghi chú, thư mục, yêu thích, khoá, thùng rác; chạm là vào trang viết. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ManGhiChu(r: Repository) {
    val c = LocalContext.current; val sc = rememberCoroutineScope()
    val notes by remember { r.dao.notes() }.collectAsStateWithLifecycle(emptyList()); val doi by KhoGhi.doi.collectAsStateWithLifecycle(); val so = remember(doi) { KhoGhi.so(c) }
    var o by rememberSaveable { mutableStateOf(TAT) }; var tim by rememberSaveable { mutableStateOf("") }; var dangTim by rememberSaveable { mutableStateOf(false) }; var loai by rememberSaveable { mutableStateOf(GhiChuNhanh.Loai.TAT_CA) }
    var xep by remember { mutableStateOf(KhoGhi.Xep.entries.firstOrNull { it.name == ThoiQuen.chu(c, "xep", "") } ?: KhoGhi.Xep.SUA) }; var kieu by remember { mutableStateOf(Kieu.entries.firstOrNull { it.name == ThoiQuen.chu(c, "kieu", "") } ?: Kieu.LUOI) }; var ghim by remember { mutableStateOf(ThoiQuen.co(c, "ghim", true)) }
    var mo by remember { mutableStateOf<Mo?>(null) }; val chon = remember { mutableStateListOf<String>() }; var bang by remember { mutableStateOf("") }; var menu by remember { mutableStateOf(false) }; var suaTm by remember { mutableStateOf<KhoGhi.ThuMuc?>(null) }
    var cho by remember { mutableStateOf<(() -> Unit)?>(null) }
    val mk = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == android.app.Activity.RESULT_OK) { KhoaKhongGian.daMo(); cho?.invoke() }; cho = null }
    /** Ghi chú khoá: mở bằng vân tay, khuôn mặt hoặc mã của máy. */
    fun quaKhoa(ten: String, f: () -> Unit) { val i = if (KhoaKhongGian.mayCoKhoa(c)) KhoaKhongGian.yeuCau(c, "Mở $ten") else null; if (i == null) f() else { cho = f; runCatching { mk.launch(i) } } }
    fun moGhi(n: Note) { val m = so.muc[n.id]; if (m?.khoa == true) quaKhoa("ghi chú khoá") { mo = Mo(n.id, n.text) } else mo = Mo(n.id, n.text) }
    LaunchedEffect(notes, Handoff.moGhiChu) { val can = Handoff.moGhiChu ?: return@LaunchedEffect; notes.firstOrNull { it.id == can || it.id == KhoGhi.ma(can) }?.let { Handoff.moGhiChu = null; moGhi(it) } }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { KhoGhi.quaHan(c).forEach { KhoGhi.xoaHan(c, it) } } }
    mo?.let { m -> key(m) { ManSoan(r, m.id, m.chu, if (o.startsWith("*")) "" else o, m.pdf) { mo = null } }; return }

    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? -> if (u != null) sc.launch {
        val t = "pdf-${System.currentTimeMillis()}.pdf"; val ten = withContext(Dispatchers.IO) { runCatching { c.contentResolver.openInputStream(u)!!.use { i -> KhoGhi.tepPdf(c, t).outputStream().use { i.copyTo(it) } }; PdfDoc(KhoGhi.tepPdf(c, t)).close(); c.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }?.substringBeforeLast('.') ?: "PDF" }.getOrNull() }
        if (ten == null) { KhoGhi.tepPdf(c, t).delete(); android.widget.Toast.makeText(c, "Không mở được PDF này", android.widget.Toast.LENGTH_LONG).show() } else mo = Mo(null, "# $ten", t) } }
    val noi = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { x -> x.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { raw -> val t = com.drtamphuc.aiteam.os.record.LamSachGiongNoi.chuanHoa(raw, choGhiChu = true); if (t.isNotBlank()) sc.launch { r.saveNote(null, GhiChuNhanh.taoGhiNhanh(t)); SyncWorker.soon(c); android.widget.Toast.makeText(c, "Đã ghi", android.widget.Toast.LENGTH_SHORT).show() } } }
    fun batNoi() = runCatching { noi.launch(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")) }.onFailure { android.widget.Toast.makeText(c, "Máy chưa có nhận giọng nói", android.widget.Toast.LENGTH_SHORT).show() }

    fun muc(id: String) = so.muc[id] ?: KhoGhi.Muc(id)
    val rac = so.muc.values.filter { it.xoa > 0 }.sortedByDescending { it.xoa }.map { Note(it.id, it.chuLuu, null, false, false, it.xoa) }
    val hien = remember(notes, so, o, tim, loai, xep, ghim) { (if (o == RAC) rac else notes).filter { n -> val m = muc(n.id)
        (when (o) { TAT, RAC -> true; SAO -> m.sao; KHOA -> m.khoa; else -> m.thuMuc in KhoGhi.conChau(so, o) }) && (loai == GhiChuNhanh.Loai.TAT_CA || GhiChuNhanh.loai(n.text) == loai) && (tim.isBlank() || khopTim(tim, if (m.khoa) n.title else n.text, m.the.joinToString(" "))) }
        .let { ds -> when (xep) { KhoGhi.Xep.SUA -> ds.sortedByDescending { it.updatedAt }; KhoGhi.Xep.TAO -> ds.sortedByDescending { muc(it.id).tao.takeIf { t -> t > 0 } ?: it.updatedAt }; KhoGhi.Xep.TEN -> ds.sortedBy { it.title.lowercase() } } }.let { ds -> if (ghim && o != RAC) ds.sortedByDescending { muc(it.id).sao } else ds } }
    BackHandler(chon.isNotEmpty() || dangTim || o != TAT) { if (chon.isNotEmpty()) chon.clear() else if (dangTim) { dangTim = false; tim = "" } else o = TAT }
    val rongDp = LocalConfiguration.current.screenWidthDp; val rong = rongDp >= 840
    val tenO = when (o) { TAT -> "Ghi chú"; SAO -> "Yêu thích"; KHOA -> "Đã khoá"; RAC -> "Thùng rác"; else -> so.thuMuc.firstOrNull { it.id == o }?.ten ?: "Ghi chú" }

    @Composable fun ThuMucs(mod: Modifier, dong: () -> Unit) = Column(mod.verticalScroll(rememberScrollState())) {
        @Composable fun h(k: String, ten: String, hinh: Int, mau: Color?, so_: Int, sau: Int = 0, them: (@Composable () -> Unit)? = null) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (o == k) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent).clickable { o = k; chon.clear(); dong() }.heightIn(min = 48.dp).padding(start = (12 + sau * 16).dp, end = 4.dp).semantics { selected = o == k }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Lu(hinh, Modifier.size(22.dp), tint = mau ?: MaterialTheme.colorScheme.onSurface); Text(ten, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text("$so_", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); them?.invoke() }
        h(TAT, "Tất cả ghi chú", R.drawable.nt_trang, null, notes.size); h(SAO, "Yêu thích", R.drawable.nt_sao, null, notes.count { muc(it.id).sao }); h(KHOA, "Đã khoá", R.drawable.nt_khoa, null, notes.count { muc(it.id).khoa }); h(RAC, "Thùng rác", R.drawable.lu_trash, null, rac.size)
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) { Text("Thư mục", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant); TextButton({ suaTm = KhoGhi.ThuMuc("", "", SoGhi.MAU[7], if (o.startsWith("*")) "" else o) }) { Text("Thêm") } }
        KhoGhi.cay(so).forEach { (t, sau) -> val con = KhoGhi.conChau(so, t.id); h(t.id, t.ten, R.drawable.lu_folder, Color(t.mau), notes.count { muc(it.id).thuMuc in con }, sau) { var m by remember { mutableStateOf(false) }; Box { TextButton({ m = true }, Modifier.semantics { contentDescription = "Tuỳ chọn thư mục ${t.ten}" }) { ChuHinh("⋮") }; DropdownMenu(m, { m = false }) {
            DropdownMenuItem({ Text("Đổi tên, màu") }, { m = false; suaTm = t }); DropdownMenuItem({ Text("Thêm thư mục con") }, { m = false; suaTm = KhoGhi.ThuMuc("", "", t.mau, t.id) }); DropdownMenuItem({ Text("Xoá thư mục", color = MaterialTheme.colorScheme.error) }, { m = false; suaTm = t; bang = "xoatm" }) } } } }
    }

    Row(Modifier.fillMaxSize()) {
        if (rong) ThuMucs(Modifier.width(280.dp).fillMaxHeight().padding(12.dp)) {}
        Box(Modifier.weight(1f).fillMaxHeight()) { Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            if (chon.isNotEmpty()) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { Text("Đã chọn ${chon.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); TextButton({ if (chon.size == hien.size) chon.clear() else { chon.clear(); chon.addAll(hien.map { it.id }) } }) { Text(if (chon.size == hien.size) "Bỏ hết" else "Chọn hết") }; TextButton({ chon.clear() }) { Text("Xong") } }
            else DauTrang(tenO, mic = false) {
                if (!rong) NutHinh(R.drawable.lu_folder, "Thư mục") { bang = "thumuc" }
                NutHinh(R.drawable.lu_search, "Tìm ghi chú", dangTim) { dangTim = !dangTim; if (!dangTim) tim = "" }
                Box { NutHinh(R.drawable.lu_ellipsis, "Tuỳ chọn danh sách") { menu = true }; DropdownMenu(menu, { menu = false }) {
                    KhoGhi.Xep.entries.forEach { x -> DropdownMenuItem({ Text((if (x == xep) "✓ " else "") + "Xếp theo ${x.ten.lowercase()}") }, { menu = false; xep = x; ThoiQuen.dat(c, "xep", x.name) }) }
                    Kieu.entries.forEach { x -> DropdownMenuItem({ Text((if (x == kieu) "✓ " else "") + x.ten) }, { menu = false; kieu = x; ThoiQuen.dat(c, "kieu", x.name) }) }
                    DropdownMenuItem({ Text((if (ghim) "✓ " else "") + "Yêu thích lên đầu") }, { menu = false; ghim = !ghim; ThoiQuen.dat(c, "ghim", ghim) })
                    DropdownMenuItem({ Text("Mở PDF để ghi") }, { menu = false; pdf.launch(arrayOf("application/pdf")) }); DropdownMenuItem({ Text("Cài đặt ghi chú") }, { menu = false; bang = "cai" })
                    if (o == RAC && rac.isNotEmpty()) DropdownMenuItem({ Text("Dọn sạch thùng rác", color = MaterialTheme.colorScheme.error) }, { menu = false; bang = "donrac" })
                } }
            }
            if (dangTim) { OutlinedTextField(tim, { tim = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Tìm tên, nội dung, thẻ") })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { GhiChuNhanh.Loai.entries.forEach { l -> FilterChip(loai == l, { loai = l }, label = { Text(l.ten) }) } } }
            if (o == RAC) Text("Ghi chú ở đây tự xoá hẳn sau ${KhoGhi.NGAY_RAC} ngày.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyVerticalGrid(if (kieu == Kieu.DS) GridCells.Fixed(1) else GridCells.Adaptive(if (kieu == Kieu.TO) 220.dp else if (rongDp < 600) 150.dp else 170.dp), Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(hien, key = { it.id }) { n -> val m = muc(n.id); val duoc = n.id in chon
                    val mod = Modifier.fillMaxWidth().combinedClickable(onLongClick = { if (!duoc) chon.add(n.id) }) { if (chon.isNotEmpty()) { if (duoc) chon.remove(n.id) else chon.add(n.id) } else if (o == RAC) chon.add(n.id) else moGhi(n) }.semantics { contentDescription = "Ghi chú ${n.title}"; selected = duoc }
                    if (kieu == Kieu.DS) Row(mod.clip(RoundedCornerShape(16.dp)).background(if (duoc) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { AnhGhi(n, m, Modifier.size(52.dp, 68.dp)); Column(Modifier.weight(1f)) { Ten(n, m); if (!m.khoa) Text(tomTat(n), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(ngay(n), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                    else Column(mod, horizontalAlignment = Alignment.CenterHorizontally) { AnhGhi(n, m, Modifier.fillMaxWidth().aspectRatio(0.78f), duoc); Ten(n, m); Text(ngay(n) + if (n.dirty && !com.drtamphuc.aiteam.os.Edition.chuan(LocalContext.current)) " · chờ gửi" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (hien.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(if (tim.isNotBlank()) "Không có ghi chú khớp" else if (o == RAC) "Thùng rác trống" else "Chưa có ghi chú", style = MaterialTheme.typography.titleMedium); if (o != RAC && tim.isBlank()) Text("Chạm bút ở góc dưới để viết.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            }
        }
            if (chon.isEmpty() && o != RAC) Row(Modifier.align(Alignment.BottomEnd).padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(onClick = { batNoi() }, shape = CircleShape, shadowElevation = 4.dp, color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(48.dp).semantics { contentDescription = "Nói để ghi chú" }) { Box(contentAlignment = Alignment.Center) { Lu(R.drawable.lu_mic, Modifier.size(22.dp)) } }
                Surface(shape = CircleShape, shadowElevation = 6.dp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(60.dp).clip(CircleShape).combinedClickable(onLongClick = { pdf.launch(arrayOf("application/pdf")) }, onLongClickLabel = "Mở PDF để ghi") { mo = Mo(null, "") }.semantics { contentDescription = "Ghi chú mới" }) { Box(contentAlignment = Alignment.Center) { Lu(R.drawable.nt_but, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onPrimary) } }
            }
            if (chon.isNotEmpty()) Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) { Row(Modifier.horizontalScroll(rememberScrollState()).padding(6.dp), horizontalArrangement = Arrangement.Center) {
                val ds = chon.toList(); val het = { chon.clear() }
                if (o == RAC) { TextButton({ KhoGhi.nen.launch { ds.forEach { KhoGhi.khoiPhuc(c.applicationContext, r, it) } }; het() }) { Text("Khôi phục") }; TextButton({ bang = "xoahan" }) { Text("Xoá hẳn", color = MaterialTheme.colorScheme.error) } }
                else {
                    TextButton({ bang = "dời" }) { Text("Di chuyển") }
                    val khoaHet = ds.all { muc(it).khoa }; TextButton({ if (khoaHet) quaKhoa("ghi chú khoá") { ds.forEach { i -> KhoGhi.sua(c, i) { it.copy(khoa = false) } }; het() } else if (!KhoaKhongGian.mayCoKhoa(c)) android.widget.Toast.makeText(c, "Máy chưa đặt khoá màn hình nên chưa khoá được ghi chú", android.widget.Toast.LENGTH_LONG).show() else { ds.forEach { i -> KhoGhi.sua(c, i) { it.copy(khoa = true) } }; het() } }) { Text(if (khoaHet) "Mở khoá" else "Khoá") }
                    val saoHet = ds.all { muc(it).sao }; TextButton({ ds.forEach { i -> KhoGhi.sua(c, i) { it.copy(sao = !saoHet) } }; het() }) { Text(if (saoHet) "Bỏ yêu thích" else "Yêu thích") }
                    TextButton({ KhoGhi.nen.launch { ds.forEach { nhanDoi(c.applicationContext, r, it) } }; het() }) { Text("Nhân đôi") }
                    TextButton({ KhoGhi.nen.launch { ds.forEach { KhoGhi.vaoRac(c.applicationContext, r, it) } }; het(); android.widget.Toast.makeText(c, "Đã đưa vào thùng rác", android.widget.Toast.LENGTH_SHORT).show() }) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
                }
            } }
        }
    }
    when (bang) {
        "thumuc" -> AlertDialog({ bang = "" }, title = { Text("Thư mục") }, text = { ThuMucs(Modifier.heightIn(max = 460.dp)) { bang = "" } }, confirmButton = { TextButton({ bang = "" }) { Text("Đóng") } })
        "dời" -> AlertDialog({ bang = "" }, title = { Text("Di chuyển tới") }, text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) { (listOf(KhoGhi.ThuMuc("", "Không thư mục", 0xFF6B7280.toInt()) to 0) + KhoGhi.cay(so)).forEach { (t, sau) -> TextButton({ chon.toList().forEach { i -> KhoGhi.sua(c, i) { it.copy(thuMuc = t.id) } }; chon.clear(); bang = "" }, Modifier.fillMaxWidth().padding(start = (sau * 16).dp)) { Lu(R.drawable.lu_folder, Modifier.size(20.dp), tint = Color(t.mau)); Text(t.ten, Modifier.weight(1f).padding(start = 10.dp)) } } } }, confirmButton = { TextButton({ suaTm = KhoGhi.ThuMuc("", "", SoGhi.MAU[7]) }) { Text("Thư mục mới") } }, dismissButton = { TextButton({ bang = "" }) { Text("Huỷ") } })
        "xoahan", "donrac" -> { val ds = if (bang == "donrac") rac.map { it.id } else chon.toList(); AlertDialog({ bang = "" }, title = { Text("Xoá hẳn ${ds.size} ghi chú?") }, text = { Text("Không lấy lại được nữa.") }, confirmButton = { TextButton({ ds.forEach { KhoGhi.xoaHan(c, it) }; chon.clear(); bang = "" }) { Text("Xoá hẳn", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ bang = "" }) { Text("Giữ lại") } }) }
        "xoatm" -> suaTm?.let { t -> AlertDialog({ bang = ""; suaTm = null }, title = { Text("Xoá thư mục ${t.ten}?") }, text = { Text("Ghi chú bên trong được đưa vào thùng rác, giữ ${KhoGhi.NGAY_RAC} ngày.") }, confirmButton = { TextButton({ val ds = KhoGhi.xoaThuMuc(c, t.id); KhoGhi.nen.launch { ds.forEach { KhoGhi.vaoRac(c.applicationContext, r, it) } }; if (o == t.id) o = TAT; bang = ""; suaTm = null }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ bang = ""; suaTm = null }) { Text("Giữ lại") } }) }
        "cai" -> { var bk by remember { mutableStateOf(ThoiQuen.chu(c, "moBang", "tu")) }; var vt by remember { mutableStateOf(ThoiQuen.co(c, "voTan", true)) }; AlertDialog({ bang = "" }, title = { Text("Cài đặt ghi chú") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mở ghi chú bằng", style = MaterialTheme.typography.labelLarge); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("tu" to "Tự chọn", "but" to "Bút", "chu" to "Gõ chữ").forEach { (k, t) -> FilterChip(bk == k, { bk = k; ThoiQuen.dat(c, "moBang", k) }, label = { Text(t) }) } }
            Text("Kiểu trang của ghi chú mới", style = MaterialTheme.typography.labelLarge); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(vt, { vt = true; ThoiQuen.dat(c, "voTan", true) }, label = { Text("Cuộn không hết") }); FilterChip(!vt, { vt = false; ThoiQuen.dat(c, "voTan", false) }, label = { Text("Từng trang") }) }
            Text("Nét vẽ, thư mục và khoá hiện chỉ lưu trên máy này. Phần chữ được đồng bộ sang máy khác.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }, confirmButton = { TextButton({ bang = "" }) { Text("Xong") } }) }
    }
    if (bang != "xoatm") suaTm?.let { t -> var ten by remember(t) { mutableStateOf(t.ten) }; var mau by remember(t) { mutableStateOf(t.mau) }
        AlertDialog({ suaTm = null }, title = { Text(if (t.id.isEmpty()) "Thư mục mới" else "Sửa thư mục") }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedTextField(ten, { ten = it }, singleLine = true, placeholder = { Text("Tên thư mục") }); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { SoGhi.MAU.dropLast(1).forEach { m -> OMau(m, m == mau, 32) { mau = m } } } } },
            confirmButton = { TextButton({ if (t.id.isEmpty()) KhoGhi.taoThuMuc(c, ten, mau, t.cha) else KhoGhi.suaThuMuc(c, t.id, ten, mau); suaTm = null }, enabled = ten.isNotBlank()) { Text("Lưu") } }, dismissButton = { TextButton({ suaTm = null }) { Text("Huỷ") } }) }
}

private suspend fun nhanDoi(c: android.content.Context, r: Repository, id: String) {
    val n = r.dao.note(id) ?: return; val m = KhoGhi.muc(c, id); val ten = n.title + " (bản sao)"; val t = if (n.text.startsWith("# ")) "# $ten" + n.text.substring(n.text.indexOf('\n').let { if (it < 0) n.text.length else it }) else n.text
    val moi = r.saveNote(null, t); KhoGhi.cho(); KhoGhi.tepNet(c, id).takeIf { it.isFile }?.copyTo(KhoGhi.tepNet(c, moi), true); KhoGhi.sua(c, moi) { m.copy(id = moi, sao = false, tao = System.currentTimeMillis(), chuCuoi = KhoGhi.bam(t)) }
}

@Composable private fun Ten(n: Note, m: KhoGhi.Muc) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { if (m.sao) Lu(R.drawable.nt_sao, Modifier.size(14.dp), tint = Color(0xFFF9A825), label = "Yêu thích"); Text(n.title.ifBlank { "Chưa đặt tên" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
private fun ngay(n: Note) = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(n.updatedAt))
private fun tomTat(n: Note) = VeTrang.dinhDang(GhiChuNhanh.xemTruoc(GhiChuNhanh.tachLoiChep(n.text).first).lines().drop(1).filter { it.isNotBlank() }.joinToString(" ").take(200), 1f).toString()

/** Ảnh trang đầu, vẽ bằng đúng bộ vẽ của trang viết; giữ lại theo lần sửa cuối. */
private val khoNho = android.util.LruCache<String, Bitmap>(60)
@Composable
private fun AnhGhi(n: Note, m: KhoGhi.Muc, mod: Modifier, chon: Boolean = false) {
    val c = LocalContext.current; val k = "${n.id}-${n.updatedAt}-${KhoGhi.tepNet(c, n.id).lastModified()}"
    val b by produceState(khoNho.get(k), k, m.khoa) { if (value == null && !m.khoa) value = withContext(Dispatchers.IO) { runCatching {
        val s = KhoGhi.mo(c, n.id, n.text); s.hang = { }; val t = s.trang[0]; val nen = if (t.pdf >= 0 && m.pdf.isNotEmpty()) PdfDoc(KhoGhi.tepPdf(c, m.pdf)).let { d -> try { d.render(t.pdf, 360) } finally { d.close() } } else null
        // Ghi chú chỉ có chữ: thu nhỏ cả trang thì không đọc được, nên lấy nửa trên cho chữ to rõ.
        val chi = t.vat.size == 1 && (t.vat[0] as? com.drtamphuc.aiteam.os.note.HopChu)?.id == KhoGhi.THAN
        VeTrang.anhNho(if (t.pdf < 0) t.copy(cao = minOf(t.cao, 1290f), vat = if (chi) listOf((t.vat[0] as com.drtamphuc.aiteam.os.note.HopChu).let { it.copy(co = 62f, chu = GhiChuNhanh.xemTruoc(it.chu)) }) else t.vat) else t, 360, nen) { KhoGhi.anh(c, it) } }.getOrNull() }?.also { khoNho.put(k, it) } }
    Box(mod.clip(RoundedCornerShape(16.dp)).background(Color.White).border(if (chon) 3.dp else 1.dp, if (chon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        if (m.khoa) Lu(R.drawable.nt_khoa, Modifier.size(34.dp), tint = Color(0xFF6B7280), label = "Đã khoá") else b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter) }
    }
}
