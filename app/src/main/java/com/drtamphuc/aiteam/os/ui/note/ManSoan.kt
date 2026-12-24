package com.drtamphuc.aiteam.os.ui.note

import com.drtamphuc.aiteam.os.ui.ChuHinh
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.note.CAO
import com.drtamphuc.aiteam.os.note.CongCu
import com.drtamphuc.aiteam.os.note.Hinh
import com.drtamphuc.aiteam.os.note.HopChu
import com.drtamphuc.aiteam.os.note.KhoAnh
import com.drtamphuc.aiteam.os.note.KhoGhi
import com.drtamphuc.aiteam.os.note.KhungNhin
import com.drtamphuc.aiteam.os.note.MauGiay
import com.drtamphuc.aiteam.os.note.SoGhi
import com.drtamphuc.aiteam.os.note.Trang
import com.drtamphuc.aiteam.os.note.VeTrang
import com.drtamphuc.aiteam.os.ui.ButVe
import com.drtamphuc.aiteam.os.ui.GhiChuNhanh
import com.drtamphuc.aiteam.os.ui.Lu
import com.drtamphuc.aiteam.os.ui.PdfDoc
import com.drtamphuc.aiteam.os.ui.Text
import com.drtamphuc.aiteam.os.ui.Vat
import com.drtamphuc.aiteam.os.ui.hoiAiChung
import com.drtamphuc.aiteam.os.util.loiViet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

/** Thói quen soạn, nhớ chung cho mọi ghi chú: bút, cách mở, mẫu giấy mặc định. */
object ThoiQuen {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("ghi_chu_moi", Context.MODE_PRIVATE)
    fun chu(c: Context, k: String, d: String) = p(c).getString(k, d) ?: d
    fun dat(c: Context, k: String, v: String) = p(c).edit().putString(k, v).apply()
    fun co(c: Context, k: String, d: Boolean) = p(c).getBoolean(k, d)
    fun dat(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()
    fun giay(c: Context) = MauGiay.entries.firstOrNull { it.name == chu(c, "giay", "") } ?: MauGiay.TRON
    fun nen(c: Context) = chu(c, "nen", "").toIntOrNull() ?: com.drtamphuc.aiteam.os.note.TRANG_NEN
    fun doc(c: Context, s: SoGhi) {
        fun <T : Enum<T>> tim(ds: List<T>, k: String) = ds.firstOrNull { it.name == chu(c, k, "") }
        tim(com.drtamphuc.aiteam.os.note.But.entries, "but")?.let { s.but = it }; tim(com.drtamphuc.aiteam.os.note.But.entries, "sang")?.let { s.butSang = it }
        com.drtamphuc.aiteam.os.note.But.entries.forEach { b -> chu(c, "b_" + b.name, "").split(',').takeIf { it.size == 2 }?.let { (m, d) -> m.toIntOrNull()?.let { s.mauBut[b] = it }; d.toFloatOrNull()?.let { s.dayBut[b] = it } } }
        chu(c, "luu", "").split(';').mapNotNull { x -> x.split(',').takeIf { it.size == 3 }?.let { (a, m, d) -> runCatching { Triple(com.drtamphuc.aiteam.os.note.But.valueOf(a), m.toInt(), d.toFloat()) }.getOrNull() } }.let { s.yeuThich.clear(); s.yeuThich.addAll(it) }
        s.coTay = chu(c, "coTay", "22").toFloatOrNull() ?: 22f; tim(com.drtamphuc.aiteam.os.note.KieuTay.entries, "tay")?.let { s.kieuTay = it }; s.nanHinh = co(c, "nan", true); s.chiBut = co(c, "chiBut", ButVe.mayCoBut(c))
    }
    fun luu(c: Context, s: SoGhi) = p(c).edit().putString("but", s.but.name).putString("sang", s.butSang.name).putString("coTay", s.coTay.toString()).putString("tay", s.kieuTay.name).putBoolean("nan", s.nanHinh).putBoolean("chiBut", s.chiBut)
        .putString("luu", s.yeuThich.joinToString(";") { "${it.first.name},${it.second},${it.third}" }).also { e -> s.mauBut.forEach { (b, m) -> e.putString("b_" + b.name, "$m,${s.dayBut[b]}") } }.apply()
}

private enum class NhoAi(val ten: String, val lenh: String) {
    TOM("Tóm tắt", "Tóm tắt ghi chú sau thành 3 đến 6 gạch đầu dòng, chỉ dùng thông tin trong ghi chú."),
    SUA("Sửa lỗi chính tả", "Sửa lỗi chính tả, dấu câu trong ghi chú sau. Giữ nguyên ý, số liệu, xuống dòng và mọi ký hiệu định dạng. Chỉ trả về bản đã sửa."),
    DEP("Sắp xếp lại cho gọn", "Sắp xếp ghi chú sau thành tiêu đề nhỏ (##) và gạch đầu dòng cho dễ đọc. Giữ đủ mọi ý và số liệu, không thêm ý mới. Chỉ trả về ghi chú đã sắp xếp."),
    DICH("Dịch sang tiếng Anh", "Dịch ghi chú sau sang tiếng Anh, giữ định dạng. Chỉ trả về bản dịch."),
    DICH_VIET("Dịch sang tiếng Việt", "Dịch ghi chú sau sang tiếng Việt, giữ định dạng. Chỉ trả về bản dịch."),
    VIEC("Tìm việc cần làm", GhiChuNhanh.LOI_BOC_TACH),
}

/** Màn soạn của app Ghi chú. [id] null là ghi chú mới; chưa viết gì mà thoát thì không để lại ghi chú trống. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManSoan(r: Repository, id: String?, chu: String, thuMuc: String = "", pdf: String = "", chup: SoGhi? = null, dong: () -> Unit) {
    val c = LocalContext.current; val app = c.applicationContext; val sc = rememberCoroutineScope()
    var ma by remember { mutableStateOf(id) }
    val doc = remember { (pdf.ifBlank { id?.let { KhoGhi.muc(c, it).pdf }.orEmpty() }).takeIf { it.isNotBlank() }?.let { t -> runCatching { PdfDoc(KhoGhi.tepPdf(c, t)) }.getOrNull() } }
    DisposableEffect(doc) { onDispose { doc?.close() } }
    val s = remember { chup ?: KhoGhi.mo(c, id, chu, ThoiQuen.giay(c), ThoiQuen.co(c, "voTan", true), ThoiQuen.nen(c)).also { s ->
        ThoiQuen.doc(c, s); s.cc = when (ThoiQuen.chu(c, "moBang", "tu")) { "but" -> CongCu.BUT; "chu" -> CongCu.CHU; else -> if (s.chiBut || s.trang.any { t -> t.vat.any { it is com.drtamphuc.aiteam.os.note.Net } }) CongCu.BUT else CongCu.CHU }
        if (id == null && doc != null) { s.trang.clear(); repeat(doc.pages) { s.trang += Trang(s.ma(), cao = doc.cao(it), pdf = it) }; s.cc = CongCu.BUT }
    } }
    var ten by remember { mutableStateOf(KhoGhi.tieuDe(chu)) }
    val kn = remember { KhungNhin().apply { ngang = ThoiQuen.co(c, "ngang", false) } }
    val kho = remember { KhoAnh(doc?.let { d -> { i, w -> d.render(i, w) } }) { KhoGhi.anh(c, it) } }
    var chiDoc by remember { mutableStateOf(false) }; var menu by remember { mutableStateOf(false) }; var chen by remember { mutableStateOf(false) }; var ai by remember { mutableStateOf(false) }
    var bang by remember { mutableStateOf("") }; var bao by remember { mutableStateOf<String?>(null) }; var ket by remember { mutableStateOf<KetAi?>(null) }; var viecAi by remember { mutableStateOf<NhoAi?>(null) }
    var luuLan by remember { mutableStateOf(chu) }
    fun muc() = ma?.let { KhoGhi.muc(c, KhoGhi.ma(it)) }
    /** Ghi vào kho ngay khi có gì đó; ghi chú trống hoàn toàn thì bỏ qua. */
    suspend fun ghi() {
        val t = KhoGhi.chuGop(ten.ifBlank { "Ghi chú " + java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(java.util.Date()) }.takeIf { ten.isNotBlank() || ma == null } ?: "", s)
        if (ma == null) {
            if (!s.coNet() && ten.isBlank()) return
            val m = r.saveNote(null, t); s.tep = KhoGhi.tepNet(app, m); ma = m; luuLan = t
            KhoGhi.sua(app, m) { it.copy(thuMuc = thuMuc, voTan = s.voTan, pdf = pdf, chuCuoi = KhoGhi.bam(t), ghi = emptyList()) }; s.luu(); return
        }
        val m = KhoGhi.ma(ma!!); s.tep = KhoGhi.tepNet(app, m); s.luu()
        if (t.trimEnd() == luuLan.trimEnd()) { return }
        luuLan = t; r.saveNote(m, t); KhoGhi.sua(app, m) { it.copy(chuCuoi = KhoGhi.bam(t), voTan = s.voTan) }
    }
    val khoa = remember { kotlinx.coroutines.sync.Mutex() }
    fun luuNen() { ThoiQuen.luu(app, s); KhoGhi.nen.launch { khoa.lock(); try { ghi(); runCatching { SyncWorker.soon(app) } } finally { khoa.unlock() } } }
    if (chup == null) { LaunchedEffect(s.ban, ten) { delay(700); khoa.lock(); try { withContext(Dispatchers.IO) { ghi() } } finally { khoa.unlock() } } }
    fun ra() { if (chup == null) luuNen(); dong() }

    // ---- Ghi âm trong ghi chú: nét nhớ giây viết, nghe lại thì nét hiện dần, chạm nét thì nghe đúng đoạn đó ----
    var thu by remember { mutableStateOf<MediaRecorder?>(null) }; var tepThu by remember { mutableStateOf("") }; var bat by remember { mutableStateOf(0L) }; var giayThu by remember { mutableStateOf(0) }
    var may by remember { mutableStateOf<MediaPlayer?>(null) }; var nghe by remember { mutableStateOf("") }; var viTri by remember { mutableFloatStateOf(0f) }; var chay by remember { mutableStateOf(false) }
    s.giay = { if (thu != null) (android.os.SystemClock.elapsedRealtime() - bat) / 1000f else -1f }; s.tepGhi = { tepThu }
    fun dungThu() { val m = thu ?: return; val g = s.giay().toInt(); thu = null; val ok = runCatching { m.stop() }.isSuccess; m.release(); if (ok) { s.them(kn.trangGiua(s.trang), Hinh(s.ma(), 40f, 24f, 300f, 60f, tepThu, "am", "Ghi âm ${g / 60}:${"%02d".format(g % 60)}")) } }
    fun batThu() { val t = "am-${System.currentTimeMillis()}.m4a"; runCatching { @Suppress("DEPRECATION") (if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(app) else MediaRecorder()).apply { setAudioSource(MediaRecorder.AudioSource.MIC); setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); setAudioEncoder(MediaRecorder.AudioEncoder.AAC); setAudioEncodingBitRate(96_000); setAudioSamplingRate(44_100); setOutputFile(Vat.tep(app, t).path); prepare(); start() } }.onSuccess { tepThu = t; bat = android.os.SystemClock.elapsedRealtime(); thu = it }.onFailure { bao = "Chưa ghi âm được: micro đang bận." } }
    fun moNghe(t: String, giay: Float = 0f) { if (nghe != t || may == null) { may?.release(); may = runCatching { MediaPlayer().apply { setDataSource(Vat.tep(app, t).path); prepare() } }.getOrNull(); nghe = t }; may?.let { it.seekTo((giay * 1000).toInt()); it.start(); chay = true } ?: run { bao = "Không còn tệp ghi âm này trên máy." } }
    fun dongNghe() { may?.release(); may = null; chay = false; nghe = "" }
    val xinMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) batThu() else bao = "Chưa được phép dùng micro." }
    LaunchedEffect(thu) { while (thu != null) { giayThu = s.giay().toInt(); delay(500) } }
    LaunchedEffect(chay, may) { while (chay) { may?.let { viTri = it.currentPosition / 1000f; if (!it.isPlaying) chay = false }; delay(120) } }
    val nho = androidx.lifecycle.compose.LocalLifecycleOwner.current
    // Rời app giữa chừng vẫn lưu; máy cũng tự ngắt micro ở nền nên chốt đoạn ghi luôn.
    DisposableEffect(nho) { val q = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) { dungThu(); if (chup == null) luuNen() } }; nho.lifecycle.addObserver(q); onDispose { nho.lifecycle.removeObserver(q); dungThu(); may?.release(); if (chup == null) luuNen() } }

    // ---- Chèn và xuất ----
    fun datAnh(t: String?) { if (t == null) { bao = "Không đọc được hình này."; return }; val b = KhoGhi.anh(c, t); val i = kn.trangGiua(s.trang); val w = 560f; val h = if (b != null) w * b.height / b.width else 400f; val y = ((kn.cao * 0.25f - kn.goc(s.trang, i).y) / kn.k).coerceIn(20f, (s.trang[i].cao - h - 20f).coerceAtLeast(20f)); val v = Hinh(s.ma(), 220f, y, w, h, t); s.them(i, v); s.cc = CongCu.CHON; s.boChon(); s.chon.add(v.id); s.trangChon = i }
    val anh = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) sc.launch { datAnh(withContext(Dispatchers.IO) { Vat.chepAnh(c, u) }) } }
    // Chụp thẳng vào ghi chú bằng ứng dụng máy ảnh của máy.
    val oChup = remember { File(File(c.cacheDir, "scan").apply { mkdirs() }, "ghi-chup.jpg") }; val uChup = remember { runCatching { androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", oChup) }.getOrNull() }
    val chupAnh = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok && uChup != null) sc.launch { datAnh(withContext(Dispatchers.IO) { Vat.chepAnh(c, uChup) }) } }
    fun moMayAnh() { if (uChup != null) runCatching { chupAnh.launch(uChup) }.onFailure { bao = "Không mở được máy ảnh." } }
    val nenAnh = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) sc.launch { withContext(Dispatchers.IO) { Vat.chepAnh(c, u) }?.let { s.datGiay(kn.trangGiua(s.trang), MauGiay.TRON, com.drtamphuc.aiteam.os.note.TRANG_NEN, true, it) } } }
    val am = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) sc.launch { withContext(Dispatchers.IO) { Vat.chepAm(c, u) }?.let { (t, n) -> s.them(kn.trangGiua(s.trang), Hinh(s.ma(), 40f, 24f, 300f, 60f, t, "am", n)) } ?: run { bao = "Không đọc được âm thanh này." } } }
    fun tenTep() = ten.ifBlank { "Ghi chú" }.replace(Regex("[\\\\/:*?\"<>|]"), " ").take(60)
    fun nenPdf(i: Int, w: Int): Bitmap? = doc?.let { d -> runBlocking { d.render(i, w) } }
    fun chiaSe(f: File, kieu: String) { val u = androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", f); c.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType(kieu).putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "Chia sẻ ghi chú")) }
    fun tam(t: String) = File(File(c.cacheDir, "scan").apply { mkdirs() }, t)
    fun xuat(k: String) = sc.launch { runCatching {
        val van = KhoGhi.chuGop(tenTep(), s); val tr = s.trang.toList()
        when (k) {
            "PDF" -> chiaSe(withContext(Dispatchers.IO) { tam(tenTep() + ".pdf").also { f -> f.outputStream().use { o -> KhoGhi.xuatPdf(tr, o, ::nenPdf) { KhoGhi.anh(c, it) } } } }, "application/pdf")
            "Ảnh trang này" -> { val i = kn.trangGiua(tr); chiaSe(withContext(Dispatchers.IO) { tam(tenTep() + ".png").also { f -> f.outputStream().use { o -> VeTrang.anhNho(tr[i], 1600, if (tr[i].pdf >= 0) nenPdf(tr[i].pdf, 1600) else null) { KhoGhi.anh(c, it) }.compress(Bitmap.CompressFormat.PNG, 95, o) } } }, "image/png") }
            "Word" -> com.drtamphuc.aiteam.os.util.Docx.chiaSe(c, tenTep(), van)
            "Excel" -> com.drtamphuc.aiteam.os.util.Xlsx.chiaSe(c, tenTep(), van)
            "Google Keep" -> if (!com.drtamphuc.aiteam.os.util.GuiKeep.mo(c, tenTep(), van)) bao = "Không mở được Google Keep hoặc ghi chú đang trống."
            else -> c.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, van), "Chia sẻ ghi chú"))
        } }.onFailure { bao = "Chưa xuất được: ${it.loiViet()}" } }
    fun nhoAi(v: NhoAi) {
        val goc = KhoGhi.than(KhoGhi.chuGop(tenTep(), s)).trim(); if (goc.isBlank()) { bao = "Ghi chú chưa có chữ. Nét viết tay thì khoanh lại rồi chọn Thành chữ trước."; return }
        ket = KetAi(v.ten, null); viecAi = v
        sc.launch { val k = runCatching { hoiAiChung(c, "Bạn là trợ lý ghi chú. Trả lời tiếng Việt trừ khi được bảo dịch. Không thêm lời dẫn.", v.lenh + "\n\n" + goc.take(30_000), v.lenh + "\n\n" + goc.take(30_000), 180_000) }; if (ket?.ten != v.ten) return@launch
            ket = k.fold({ if (it == null) KetAi(v.ten, null, loi = "Chưa có AI: nối AI của bạn ở Cài đặt.") else KetAi(v.ten, it.first.trim(), it.second) }, { KetAi(v.ten, null, loi = "AI chưa làm được: ${it.loiViet()}") }) }
    }

    BackHandler { if (bang.isNotEmpty()) bang = "" else ra() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            NutHinh(R.drawable.lu_arrow_left, "Quay lại") { ra() }
            BasicTextField(ten, { ten = it.replace("\n", " ") }, Modifier.weight(1f).padding(horizontal = 6.dp).semantics { contentDescription = "Tiêu đề" }, singleLine = true, readOnly = chiDoc,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold), cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { f -> Box { if (ten.isEmpty()) Text("Tiêu đề", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)); f() } })
            if (chiDoc) TextButton({ chiDoc = false }) { Text("Sửa") }
            else {
                Box { NutHinh(R.drawable.nt_dua, "Trợ lý ghi chú") { ai = true }; DropdownMenu(ai, { ai = false }) { NhoAi.entries.forEach { v -> DropdownMenuItem({ Text(v.ten) }, { ai = false; nhoAi(v) }) } } }
                Box { NutHinh(R.drawable.lu_plus, "Chèn") { chen = true }; DropdownMenu(chen, { chen = false }) {
                    DropdownMenuItem({ Text("Ảnh") }, { chen = false; anh.launch("image/*") })
                    DropdownMenuItem({ Text("Chụp ảnh") }, { chen = false; moMayAnh() })
                    DropdownMenuItem({ Text(if (thu == null) "Ghi âm" else "Dừng ghi âm") }, { chen = false; if (thu != null) dungThu() else if (androidx.core.content.ContextCompat.checkSelfPermission(c, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) batThu() else xinMic.launch(android.Manifest.permission.RECORD_AUDIO) })
                    DropdownMenuItem({ Text("Tệp âm thanh") }, { chen = false; am.launch("audio/*") })
                    DropdownMenuItem({ Text("Hộp chữ") }, { chen = false; val i = kn.trangGiua(s.trang); val h = HopChu(s.ma(), 200f, ((kn.cao * 0.3f - kn.goc(s.trang, i).y) / kn.k).coerceIn(20f, s.trang[i].cao - 100f), 600f, "Chữ", 0xFF1B1B1F.toInt(), s.coChu); s.cc = CongCu.CHON; s.them(i, h); s.boChon(); s.chon.add(h.id); s.trangChon = i })
                } }
            }
            NutHinh(R.drawable.nt_trang, "Các trang") { bang = "trang" }
            Box { NutHinh(R.drawable.lu_ellipsis, "Tuỳ chọn khác") { menu = true }; DropdownMenu(menu, { menu = false }) {
                val m = muc()
                @Composable fun d(t: String, f: () -> Unit) = DropdownMenuItem({ Text(t) }, { menu = false; f() })
                d(if (chiDoc) "Sửa" else "Chế độ đọc") { chiDoc = !chiDoc }; d("Mẫu giấy") { bang = "giay" }; d(if (kn.ngang) "Lật trang dọc" else "Lật trang ngang") { kn.ngang = !kn.ngang; kn.x = 0f; kn.y = 0f; ThoiQuen.dat(c, "ngang", kn.ngang); kn.kep(s.trang) }
                d("Tìm trong ghi chú") { bang = "tim" }
                if (m != null) { d(if (m.sao) "Bỏ yêu thích" else "Yêu thích") { KhoGhi.sua(c, KhoGhi.ma(ma!!)) { it.copy(sao = !it.sao) } }; d("Thẻ") { bang = "the" } }
                d("Chia sẻ, lưu thành tệp") { bang = "xuat" }
            } }
        }
        if (thu != null) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { Text("Đang ghi âm ${giayThu / 60}:${"%02d".format(giayThu % 60)}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer); TextButton({ dungThu() }) { Text("Dừng") } }
        if (may != null) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            NutHinh(if (chay) R.drawable.nt_tamdung else R.drawable.nt_phat, if (chay) "Tạm dừng" else "Nghe") { may?.let { if (chay) it.pause() else it.start(); chay = !chay } }
            Slider(viTri, { viTri = it; may?.seekTo((it * 1000).toInt()) }, Modifier.weight(1f).semantics { contentDescription = "Vị trí nghe" }, valueRange = 0f..((may?.duration ?: 1000) / 1000f).coerceAtLeast(1f)); TextButton({ dongNghe() }) { Text("Đóng") }
        }
        bao?.let { b -> Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { Text(b, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary); TextButton({ bao = null }) { Text("Ẩn") } } }
        if (bang == "tim") TimTrong(s, kn) { bang = "" }
        SoanGhi(s, kn, kho, Modifier.weight(1f), than = doc == null, chiDoc = chiDoc, toiGiay = if (may != null) viTri else -1f, tepNghe = nghe, moc = { n -> if (n.giay >= 0 && n.ghi.isNotEmpty() && (chiDoc || may != null)) moNghe(n.ghi, n.giay) }, phat = { moNghe(it.tep) })
    }
    when (bang) {
        "trang" -> BangTrang(s, kn, kho, ::nenPdf) { bang = "" }
        "giay" -> BangGiay(s, kn, { nenAnh.launch("image/*") }) { bang = "" }
        "xuat" -> AlertDialog({ bang = "" }, title = { Text("Chia sẻ, lưu thành tệp") }, text = { Column { listOf("PDF", "Ảnh trang này", "Word", "Excel", "Chữ", "Google Keep").forEach { t -> TextButton({ bang = ""; xuat(t) }, Modifier.fillMaxWidth()) { Text(t, Modifier.fillMaxWidth()) } } } }, confirmButton = { TextButton({ bang = "" }) { Text("Đóng") } })
        "the" -> { val m = KhoGhi.ma(ma!!); var o by remember { mutableStateOf(KhoGhi.muc(c, m).the.joinToString(" ") { "#$it" }) }
            AlertDialog({ bang = "" }, title = { Text("Thẻ") }, text = { OutlinedTextField(o, { o = it }, placeholder = { Text("#nội khoa #ôn thi") }) }, confirmButton = { TextButton({ KhoGhi.sua(c, m) { x -> x.copy(the = o.split(Regex("[#,;]+")).map { it.trim() }.filter { it.isNotEmpty() }.distinct()) }; bang = "" }) { Text("Lưu") } }, dismissButton = { TextButton({ bang = "" }) { Text("Huỷ") } }) }
    }
    ket?.let { k -> HopKetQua(k, { ket = null }, buildList {
        val t = k.chu; if (t != null) {
            if (viecAi == NhoAi.VIEC) GhiChuNhanh.viec(t).forEach { v -> add("Thêm việc: ${v.take(60)}" to { KhoGhi.nen.launch { r.addTask(v.take(200), java.time.LocalDate.now().toString()) }; bao = "Đã thêm vào Việc cần làm." }) }
            if (viecAi in listOf(NhoAi.SUA, NhoAi.DEP) && doc == null) add("Thay chữ trong ghi chú" to { thayThan(s, t) })
            add("Thêm vào cuối" to { if (doc == null) thayThan(s, ((s.trang[0].vat.firstOrNull { it.id == KhoGhi.THAN } as? HopChu)?.chu.orEmpty() + "\n\n" + t).trim()) else { val h = HopChu(s.ma(), 60f, 60f, 880f, t, 0xFF1565C0.toInt()); val i = s.trangMoi(); s.them(i, h.copy(cao = VeTrang.caoChu(h))) } })
        } }) }
}

/** Thay phần thân gõ, hoàn tác được. */
private fun thayThan(s: SoGhi, t: String) { val cu = s.trang[0].vat.firstOrNull { it.id == KhoGhi.THAN } as? HopChu ?: HopChu(KhoGhi.THAN, 56f, 48f, 888f, "", 0xFF1B1B1F.toInt(), s.coChu); s.hetGop(); val h = cu.copy(chu = t); s.ghiChu(0, h.copy(cao = VeTrang.caoChu(h))); s.hetGop() }

@Composable
private fun TimTrong(s: SoGhi, kn: KhungNhin, dong: () -> Unit) {
    var o by remember { mutableStateOf("") }; var k by remember { mutableStateOf(0) }
    val ds = remember(o, s.ban) { if (o.isBlank()) emptyList() else s.trang.flatMapIndexed { i, t -> t.vat.filterIsInstance<HopChu>().flatMap { h -> val l = VeTrang.boChu(h); val x = l.text.toString(); generateSequence(x.indexOf(o, ignoreCase = true)) { p -> x.indexOf(o, p + 1, true) }.takeWhile { it >= 0 }.take(200).map { p -> i to h.y + l.getLineTop(l.getLineForOffset(p)) }.toList() } + if (s.chuNet[t.id]?.contains(o, true) == true) listOf(i to 0f) else emptyList() } }
    LaunchedEffect(ds, k) { ds.getOrNull(k.mod(ds.size.coerceAtLeast(1)))?.let { (i, y) -> kn.denTrang(s.trang, i); kn.y += y * kn.k - kn.cao * 0.3f; kn.kep(s.trang) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(o, { o = it; k = 0 }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Tìm trong ghi chú") }); Text(if (o.isBlank()) "" else if (ds.isEmpty()) "0" else "${k.mod(ds.size) + 1}/${ds.size}", Modifier.padding(horizontal = 8.dp))
        TextButton({ k-- }, enabled = ds.size > 1) { ChuHinh("▲") }; TextButton({ k++ }, enabled = ds.size > 1) { ChuHinh("▼") }; TextButton(dong) { Text("Đóng") }
    }
}

/** Mọi trang dạng lưới: chạm để tới, thêm, chép, xoá, đánh dấu, đổi chỗ. */
@Composable
internal fun BangTrang(s: SoGhi, kn: KhungNhin, kho: KhoAnh, nen: (Int, Int) -> Bitmap?, dong: () -> Unit) {
    var chiDau by remember { mutableStateOf(false) }; val dang = kn.trangGiua(s.trang)
    AlertDialog(dong, title = { Text("Các trang") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(!chiDau, { chiDau = false }, label = { Text("Tất cả ${s.trang.size}") }); FilterChip(chiDau, { chiDau = true }, label = { Text("Đã đánh dấu") }) }
        LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.heightIn(max = 440.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(s.trang.toList(), key = { _, t -> t.id }) { i, t -> if (!chiDau || t.dau) Column {
                val b by produceState<Bitmap?>(null, t) { value = withContext(Dispatchers.IO) { runCatching { VeTrang.anhNho(t, 240, if (t.pdf >= 0) nen(t.pdf, 240) else null) { kho.a["a$it"] } }.getOrNull() } }
                var m by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(if (i == dang) 2.dp else 1.dp, if (i == dang) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)).clickable { kn.denTrang(s.trang, i); dong() }.semantics { contentDescription = "Trang ${i + 1}" }) {
                    b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 150.dp), contentScale = ContentScale.FillWidth, alignment = Alignment.TopCenter) } ?: Box(Modifier.size(100.dp, 140.dp))
                    if (t.dau) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(12.dp).background(Color(0xFFD32F2F), RoundedCornerShape(3.dp)))
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("${i + 1}", Modifier.weight(1f)); Box { TextButton({ m = true }, Modifier.semantics { contentDescription = "Tuỳ chọn trang ${i + 1}" }) { ChuHinh("⋮") }; DropdownMenu(m, { m = false }) {
                    @Composable fun d(x: String, f: () -> Unit) = DropdownMenuItem({ Text(x) }, { m = false; f() })
                    d(if (t.dau) "Bỏ đánh dấu" else "Đánh dấu") { s.danhDau(i) }; d("Thêm trang sau") { s.trangMoi(i) }; d("Nhân đôi") { s.saoTrang(i) }; if (i > 0) d("Lên trước") { s.doiCho(i, i - 1) }; if (i < s.trang.size - 1) d("Xuống sau") { s.doiCho(i, i + 1) }; d("Xoá nét và chữ") { s.xoaTrang(i) }; if (s.trang.size > 1) d("Xoá trang") { s.boTrang(i) }
                } } }
            } }
        } } }, confirmButton = { TextButton({ val i = s.trangMoi(); kn.denTrang(s.trang, i); dong() }) { Text("Thêm trang") } }, dismissButton = { TextButton(dong) { Text("Đóng") } })
}

/** Mẫu giấy và màu nền, xem trước bằng đúng bộ vẽ thật. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BangGiay(s: SoGhi, kn: KhungNhin, tuAnh: (() -> Unit)?, dong: () -> Unit) {
    val c = LocalContext.current; val i = kn.trangGiua(s.trang); var g by remember { mutableStateOf(s.trang[i].giay) }; var n by remember { mutableStateOf(s.trang[i].nen) }; var het by remember { mutableStateOf(true) }; var mac by remember { mutableStateOf(false) }
    AlertDialog(dong, title = { Text("Mẫu giấy") }, text = { Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { SoGhi.NEN.forEach { m -> OMau(m, m == n) { n = m } } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { MauGiay.entries.forEach { k ->
            val b = remember(k, n) { VeTrang.anhNho(Trang("", giay = k, nen = n, cao = CAO), 160, null) { null } }
            Column(Modifier.width(78.dp).clickable { g = k }, horizontalAlignment = Alignment.CenterHorizontally) { Image(b.asImageBitmap(), k.ten, Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(if (k == g) 3.dp else 1.dp, if (k == g) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)), contentScale = ContentScale.FillWidth); Text(k.ten, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
        } }
        if (tuAnh != null) TextButton({ tuAnh(); dong() }) { Text("Dùng ảnh của tôi làm giấy") }
        HangBat("Áp cho mọi trang", het) { het = it }; HangBat("Dùng cho ghi chú mới", mac) { mac = it }
    } }, confirmButton = { TextButton({ s.datGiay(i, g, n, het); if (mac) { ThoiQuen.dat(c, "giay", g.name); ThoiQuen.dat(c, "nen", n.toString()) }; dong() }) { Text("Dùng") } }, dismissButton = { TextButton(dong) { Text("Huỷ") } })
}
