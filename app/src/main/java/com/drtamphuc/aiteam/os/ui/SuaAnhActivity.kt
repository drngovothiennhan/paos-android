package com.drtamphuc.aiteam.os.ui

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.ngay.ChinhAnh
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ngay.LenhAnh
import com.drtamphuc.aiteam.os.ngay.MauAnh
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.google.mlkit.vision.text.Text as ChuAnh
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Sửa ảnh ngay trên máy: ảnh gốc luôn giữ nguyên, mỗi bước đều hoàn tác được. */
class SuaAnhActivity : ComponentActivity() {
    private enum class Che { XEM, XOA }

    private var anh by mutableStateOf<Bitmap?>(null)
    private var goc: Bitmap? = null
    /** Tối đa 6 bước lùi, giữ trên đĩa để không tốn bộ nhớ. */
    private val lui = mutableStateListOf<File>()
    private val toi = mutableStateListOf<File>()
    private var viec by mutableStateOf<String?>("Đang mở ảnh…")
    private var tien by mutableFloatStateOf(0f)
    private var che by mutableStateOf(Che.XEM)
    private var xemGoc by mutableStateOf(false)
    private var daLuu by mutableStateOf(true)
    private var hoiThoat by mutableStateOf(false)
    private var job: Job? = null
    /** Ảnh mới được chia sẻ tới trong lúc ảnh cũ còn sửa dở. */
    private var anhCho by mutableStateOf<Intent?>(null)
    internal val anhDangMo: Bitmap? get() = anh
    internal val dangHoiThay: Boolean get() = anhCho != null
    internal fun danhDauChuaLuu() { daLuu = false }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { OsTheme { Man() } }
        if (intent?.hasExtra("muc") != true && intent?.hasExtra(Intent.EXTRA_STREAM) != true && intent?.data == null) {
            viec = null
            if (savedInstanceState == null) chon.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else nap()
    }

    private val chon = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { u -> if (u == null) finish() else { intent = Intent(intent).setData(u); nap() } }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!intent.hasExtra("muc") && !intent.hasExtra(Intent.EXTRA_STREAM) && intent.data == null) return
        // Ảnh đang sửa chưa lưu thì hỏi trước, đừng làm mất.
        if (daLuu) nhan(intent) else anhCho = intent
    }

    /** Bỏ hẳn ảnh cũ, mở ảnh trong [i]. */
    private fun nhan(i: Intent) {
        anhCho = null; setIntent(i); job?.cancel()
        (lui + toi).forEach { it.delete() }; lui.clear(); toi.clear(); boDo(); nhom = Nhom.AI; che = Che.XEM; xemGoc = false; hoiThoat = false; daLuu = true; tien = 0f
        nap()
    }

    private fun nap() { viec = "Đang mở ảnh…"
        job = lifecycleScope.launch {
            val b = withContext(Dispatchers.IO) { DinhKem.moLai { mo() } }
            if (b == null) { bao("Chưa mở được ảnh này."); finish() } else { goc = b; anh = b; viec = null }
        }
    }

    override fun onDestroy() { (lui + toi).forEach { it.delete() }; super.onDestroy() }
    private fun bao(s: String) = Toast.makeText(applicationContext, s, Toast.LENGTH_SHORT).show()

    @Suppress("DEPRECATION")
    private fun mo(): Bitmap? {
        // Màn này mở được từ app khác: chỉ nhận ảnh được chia sẻ hoặc ảnh đã có trong Không gian.
        val muc = intent?.getStringExtra("muc")?.let { m -> KhongGian.lay(this, m)?.takeIf { it.anh.isNotBlank() } }
        val uri = if (muc != null) Uri.fromFile(File(KhongGian.thuMuc(this), muc.anh)) else (intent?.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: intent?.data)?.takeIf { it.scheme == "content" } ?: return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        if (o.outWidth <= 0) return null
        o.inSampleSize = DinhKem.tinhSampleSize(o.outWidth, o.outHeight, 4800); o.inJustDecodeBounds = false
        val b = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return null
        val quay = runCatching { contentResolver.openInputStream(uri)?.use { s -> when (android.media.ExifInterface(s).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f } } }.getOrNull() ?: 0f
        val k = min(1f, CANH / max(b.width, b.height).toFloat())
        val m = Matrix().apply { postScale(k, k); postRotate(quay) }
        val ra = if (k == 1f && quay == 0f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        return if (ra.config == Bitmap.Config.ARGB_8888) ra else ra.copy(Bitmap.Config.ARGB_8888, false)
    }

    /** Chạy một bước sửa ở nền; [f] trả null nghĩa là không làm được, ảnh giữ nguyên. */
    private fun lam(ten: String, hong: String, xong: () -> Unit = {}, f: suspend (Bitmap) -> Bitmap?) {
        val b = anh ?: return; if (viec != null) return
        viec = ten; tien = 0f
        job = lifecycleScope.launch {
            val kq = withContext(Dispatchers.Default) { runCatching { f(b) } }
            val ra = kq.getOrNull()
            if (!isActive) return@launch
            if (ra != null) {
                cat(b)?.let { lui += it; if (lui.size > 6) lui.removeAt(0).delete() }; toi.forEach { it.delete() }; toi.clear()
                anh = ra; daLuu = false
            } else bao(if (kq.exceptionOrNull() is OutOfMemoryError) "Ảnh này quá lớn so với bộ nhớ còn trống." else hong)
            viec = null; if (ra != null) xong()
        }
    }
    private suspend fun cat(b: Bitmap): File? = withContext(Dispatchers.IO) { val t = File(cacheDir, "sua-anh-${System.nanoTime()}.png"); t.takeIf { runCatching { t.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }.getOrDefault(false) } }

    /** Đổi qua lại giữa hai chồng: ảnh đang có cất vào [cat], ảnh lấy ra từ [tu]. */
    private fun doiAnh(tu: MutableList<File>, vao: MutableList<File>) { val b = anh ?: return; if (viec != null) return; val t = tu.removeLastOrNull() ?: return; viec = "Đang đổi…"
        lifecycleScope.launch { cat(b)?.let { vao += it }; withContext(Dispatchers.IO) { BitmapFactory.decodeFile(t.path).also { t.delete() } }?.let { anh = it }; daLuu = lui.isEmpty(); viec = null } }
    private fun hoanTac() = doiAnh(lui, toi)
    private fun lamLai() = doiAnh(toi, lui)
    private fun veGoc() { val g = goc ?: return; if (lui.isNotEmpty()) lam("Đang trả lại…", HONG) { g } }
    private fun tuDep(xong: () -> Unit = {}) = lam("Đang làm đẹp…", HONG, xong) { b -> diem(b, ChinhAnh::tuDep) }
    private fun net(xong: () -> Unit = {}) = lam("Đang làm nét…", HONG, xong) { b -> diem(b) { p, w, h -> ChinhAnh.lamNet(p, w, h) } }
    private fun giay(xong: () -> Unit = {}) = lam("Đang khử bóng trên giấy…", HONG, xong) { b -> diem(b, ChinhAnh::taiLieu) }

    private inline fun diem(b: Bitmap, f: (IntArray, Int, Int) -> IntArray?): Bitmap? {
        val p = IntArray(b.width * b.height); b.getPixels(p, 0, b.width, 0, 0, b.width, b.height)
        val r = f(p, b.width, b.height) ?: return null
        return Bitmap.createBitmap(r, b.width, b.height, Bitmap.Config.ARGB_8888)
    }

    private fun docChu(b: Bitmap): ChuAnh { val m = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS); return try { Tasks.await(m.process(InputImage.fromBitmap(b, 0)), 20, TimeUnit.SECONDS) } finally { m.close() } }

    private fun cheRieng(xong: () -> Unit = {}) = lam("Đang tìm số điện thoại, email, số tài khoản…", "Không thấy số điện thoại, email hay số tài khoản nào trong ảnh.", xong) { b ->
        val o = docChu(b).textBlocks.flatMap { it.lines }.flatMap { d ->
            if (!ChinhAnh.nenChe(d.text)) emptyList() else {
                // Chỉ che phần có số hoặc email, giữ lại chữ bên cạnh để vẫn hiểu ảnh nói gì.
                val e = d.elements.filter { x -> ChinhAnh.manhChe(d.text, x.text) }
                (e.mapNotNull { it.boundingBox }).ifEmpty { listOfNotNull(d.boundingBox) }
            }
        }
        if (o.isEmpty()) null else diem(b) { p, w, h -> o.fold(p) { a, r -> val le = r.height() / 8; ChinhAnh.che(a, w, h, r.left - le, r.top - le, r.right + le, r.bottom + le) } }
    }

    /** Điểm nào thuộc người hoặc vật chính, 0..1. */
    private suspend fun tachVat(b: Bitmap): FloatArray? {
        val s = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build())
        return try {
            // Lần đầu Google Play còn đang tải gói nhận vật thể: chờ rồi tự làm tiếp, không bắt bấm lại.
            var lan = 0; var kq: com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult? = null
            while (kq == null) try { kq = Tasks.await(s.process(InputImage.fromBitmap(b, 0)), 60, TimeUnit.SECONDS) } catch (e: java.util.concurrent.ExecutionException) {
                if ((e.cause as? com.google.mlkit.common.MlKitException)?.errorCode != com.google.mlkit.common.MlKitException.UNAVAILABLE || ++lan > 25) throw e
                viec = "Đang tải phần nhận vật thể, chỉ lần đầu…"; kotlinx.coroutines.delay(2000)
            }
            val m = kq.foregroundConfidenceMask ?: return null
            m.rewind(); FloatArray(b.width * b.height).also { m.get(it) }.takeIf { a -> a.count { it > .5f } > a.size / 400 } } finally { s.close() }
    }
    private val KHONG_VAT = "Chưa tách được. Cần ảnh có người hoặc vật rõ ràng, và mạng ở lần dùng đầu."
    private fun moNen(xong: () -> Unit = {}) = lam("Đang làm mờ nền…", KHONG_VAT, xong) { b -> tachVat(b)?.let { m -> diem(b) { p, w, h -> ChinhAnh.moNen(p, w, h, m) } } }
    private fun tachNen(xong: () -> Unit = {}) = lam("Đang tách khỏi nền…", KHONG_VAT, xong) { b -> tachVat(b)?.let { m -> diem(b) { p, _, _ -> ChinhAnh.tachNen(p, m) } } }

    private fun xoaVat(net: List<Offset>, co: Float) = lam("Đang xoá, có thể mất vài giây…", "Vùng chọn quá lớn. Tô hẹp hơn, sát vật cần xoá.") { b ->
        val m = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ALPHA_8); val c = Canvas(m)
        val d = android.graphics.Path().apply { moveTo(net[0].x, net[0].y); net.drop(1).forEach { lineTo(it.x, it.y) }; if (net.size == 1) lineTo(net[0].x + .1f, net[0].y) }
        val but = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = co; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; style = Paint.Style.STROKE }
        c.drawPath(d, but); if (khepVong(net, co)) { d.close(); but.style = Paint.Style.FILL_AND_STROKE; c.drawPath(d, but) }
        val a = ByteArray(m.rowBytes * m.height); m.copyPixelsToBuffer(java.nio.ByteBuffer.wrap(a)); val dong = m.rowBytes
        diem(b) { p, w, h -> ChinhAnh.xoaVat(p, w, h, BooleanArray(p.size) { a[(it / w) * dong + it % w].toInt() != 0 }) { t -> tien = t; job?.isActive != false } }
    }

    private fun thang(b: Bitmap, do_: Float): Bitmap {
        val (w, h) = ChinhAnh.khungSauXoay(b.width, b.height, do_)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { r -> Canvas(r).apply { translate(w / 2f, h / 2f); rotate(do_); drawBitmap(b, -b.width / 2f, -b.height / 2f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)) } }
    }

    private suspend fun ghi(b: Bitmap): Boolean = withContext(Dispatchers.IO) { runCatching {
        val trong = b.hasAlpha() && b.getPixel(0, 0) ushr 24 < 255 || coTrong(b)
        val ten = "PAOS_${java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())}" + if (trong) ".png" else ".jpg"
        fun viet(o: java.io.OutputStream) = b.compress(if (trong) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 94, o)
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, ten); put(MediaStore.Images.Media.MIME_TYPE, if (trong) "image/png" else "image/jpeg"); put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PAOS"); put(MediaStore.Images.Media.IS_PENDING, 1) }
            val u = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)!!
            val ok = contentResolver.openOutputStream(u)!!.use { viet(it) }
            contentResolver.update(u, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null); ok
        } else false
    }.getOrDefault(false) }
    private fun coTrong(b: Bitmap): Boolean { for (y in 0 until b.height step max(1, b.height / 40)) for (x in 0 until b.width step max(1, b.width / 40)) if (b.getPixel(x, y) ushr 24 < 250) return true; return false }

    private fun luu(xong: () -> Unit = {}) = gop { luuNgay(xong) }
    private fun luuNgay(xong: () -> Unit) { val b = anh ?: return; if (viec != null) return; viec = "Đang lưu…"
        lifecycleScope.launch { val ok = ghi(b); viec = null
            if (ok) { daLuu = true; bao("Đã lưu vào album PAOS. Ảnh gốc vẫn còn."); xong() } else if (Build.VERSION.SDK_INT < 29) chiaSe() else bao("Chưa lưu được. Kiểm tra bộ nhớ máy còn trống không.") } }

    private fun chiaSe() { val b = anh ?: return; if (viec != null) return; viec = "Đang chuẩn bị…"
        lifecycleScope.launch {
            val trong = coTrong(b)
            val f = withContext(Dispatchers.IO) { runCatching { File(cacheDir, "chia-se").apply { mkdirs() }.let { File(it, if (trong) "anh-paos.png" else "anh-paos.jpg") }.also { t -> t.outputStream().use { b.compress(if (trong) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 94, it) } } }.getOrNull() }
            viec = null
            runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(if (trong) "image/png" else "image/jpeg").putExtra(Intent.EXTRA_STREAM, uriTep(this@SuaAnhActivity, f!!)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Chia sẻ ảnh")) }.onFailure { bao("Chưa chia sẻ được ảnh này.") }
        } }

    private fun thoat() { if (daLuu && !coDo) finish() else hoiThoat = true }

    // ───────── Màn sửa ảnh: nền tối cho màu trung thực; ảnh chiếm phần lớn màn; công cụ gom theo nhóm ở đáy ─────────

    private enum class Nhom(val ten: String, val hinh: Int) { AI("Trợ lý", R.drawable.lu_wand_sparkles), CAT("Cắt xén", R.drawable.lu_cat), CHINH("Điều chỉnh", R.drawable.lu_chinh), KIEU("Kiểu", R.drawable.lu_layers), VE("Vẽ", R.drawable.lu_pen_line) }
    private class NetVe(val diem: List<Offset>, val mau: Color, val co: Float)

    private var nhom by mutableStateOf(Nhom.AI)
    private var mauDang by mutableStateOf(MauAnh())
    private var kieu by mutableStateOf("Gốc")
    private var lucKieu by mutableFloatStateOf(1f)
    /** Ma trận bắt chước ảnh mẫu, null khi không dùng. */
    private var maTranMau by mutableStateOf<FloatArray?>(null)
    private var gocNghieng by mutableFloatStateOf(0f)
    private var khung by mutableStateOf(Rect(0f, 0f, 1f, 1f))
    private val netVe = mutableStateListOf<NetVe>()

    private fun maTranDang(): FloatArray? = maTranMau ?: MauAnh.KIEU.first { it.first == kieu }.second.nhan(lucKieu).cong(mauDang).takeIf { !it.khong }?.maTran()
    private val coDo get() = maTranDang() != null || kotlin.math.abs(gocNghieng) > .1f || khung.width < .995f || khung.height < .995f || netVe.isNotEmpty()
    private fun boDo() { mauDang = MauAnh(); kieu = "Gốc"; lucKieu = 1f; maTranMau = null; gocNghieng = 0f; khung = Rect(0f, 0f, 1f, 1f); netVe.clear() }

    /** Phần đang chỉnh dở được gộp vào ảnh rồi mới làm [sau]; người dùng không phải bấm "Áp dụng". */
    private fun gop(sau: () -> Unit = {}) {
        if (viec != null) return
        if (!coDo) { sau(); return }
        val mt = maTranDang(); val g = gocNghieng; val r = khung; val net = netVe.toList()
        lam("Đang áp dụng…", HONG, { boDo(); sau() }) { b0 ->
            var b = if (kotlin.math.abs(g) > .1f) thang(b0, g) else b0
            if (r.width < .995f || r.height < .995f) { val x = (r.left * b.width).roundToInt().coerceIn(0, b.width - 1); val y = (r.top * b.height).roundToInt().coerceIn(0, b.height - 1); b = Bitmap.createBitmap(b, x, y, (r.width * b.width).roundToInt().coerceIn(1, b.width - x), (r.height * b.height).roundToInt().coerceIn(1, b.height - y)) }
            if (mt != null || net.isNotEmpty()) {
                val o = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888); val c = Canvas(o)
                c.drawBitmap(b, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { if (mt != null) colorFilter = android.graphics.ColorMatrixColorFilter(mt) })
                val canh = max(b.width, b.height)
                net.forEach { n -> val p = android.graphics.Path().apply { moveTo(n.diem[0].x * b.width, n.diem[0].y * b.height); n.diem.drop(1).forEach { lineTo(it.x * b.width, it.y * b.height) }; if (n.diem.size == 1) lineTo(n.diem[0].x * b.width + .1f, n.diem[0].y * b.height) }
                    c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb((n.mau.alpha * 255).toInt(), (n.mau.red * 255).toInt(), (n.mau.green * 255).toInt(), (n.mau.blue * 255).toInt()); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; strokeWidth = n.co * canh }) }
                b = o
            }
            b
        }
    }

    private fun quay90() = lam("Đang xoay…", HONG) { b -> Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(90f) }, true) }
    private fun lat() = lam("Đang lật…", HONG) { b -> Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postScale(-1f, 1f) }, true) }
    private fun thangTheoChu(xong: (() -> Unit)? = null) { val b = anh ?: return; if (viec != null) return; viec = "Đang tìm dòng chữ…"
        job = lifecycleScope.launch { val g = withContext(Dispatchers.IO) { runCatching { ChinhAnh.gocChu(docChu(b).textBlocks.flatMap { it.lines }.filter { it.text.length > 5 }.map { it.angle }) }.getOrNull() }
            viec = null; if (g == null) bao("Không thấy dòng chữ để dựa vào. Bạn kéo thước để chỉnh nhé.") else gocNghieng = -g; xong?.invoke() } }

    private val chonMau = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { u -> val b = anh
        if (u != null && b != null) lifecycleScope.launch { viec = "Đang xem ảnh mẫu…"
            val m = withContext(Dispatchers.IO) { runCatching {
                fun nho(x: Bitmap): IntArray { val s = Bitmap.createScaledBitmap(x, 96, 96, true); return IntArray(96 * 96).also { s.getPixels(it, 0, 96, 0, 0, 96, 96) } }
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, o) }
                o.inSampleSize = DinhKem.tinhSampleSize(o.outWidth, o.outHeight, 600); o.inJustDecodeBounds = false
                MauAnh.theoMau(nho(b), nho(contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, o) }!!)) }.getOrNull() }
            viec = null; if (m == null) bao("Chưa đọc được ảnh mẫu.") else maTranMau = m } }

    /** Làm lần lượt các bước hiểu được từ câu nói. Trả false khi không hiểu bước nào. */
    internal fun lamTheoLoi(cau: String): Boolean {
        val ds = LenhAnh.hieu(cau); if (ds.isEmpty()) return false
        fun di(i: Int) { val b = ds.getOrNull(i) ?: return; val tiep = { di(i + 1) }
            when (b) {
                is LenhAnh.Mau -> { mauDang = mauDang.cong(b.m); if (i + 1 < ds.size) gop(tiep) else nhom = Nhom.CHINH }
                is LenhAnh.Lam -> gop { when (b.viec) {
                    LenhAnh.Viec.TU_DEP -> tuDep(tiep); LenhAnh.Viec.NET -> net(tiep); LenhAnh.Viec.GIAY -> giay(tiep); LenhAnh.Viec.MO_NEN -> moNen(tiep); LenhAnh.Viec.TACH_NEN -> tachNen(tiep); LenhAnh.Viec.CHE -> cheRieng(tiep)
                    LenhAnh.Viec.XOAY -> lam("Đang xoay…", HONG, tiep) { x -> Bitmap.createBitmap(x, 0, 0, x.width, x.height, Matrix().apply { postRotate(90f) }, true) }
                    LenhAnh.Viec.LAT -> lam("Đang lật…", HONG, tiep) { x -> Bitmap.createBitmap(x, 0, 0, x.width, x.height, Matrix().apply { postScale(-1f, 1f) }, true) }
                    LenhAnh.Viec.THANG -> { if (i + 1 >= ds.size) nhom = Nhom.CAT; thangTheoChu { if (i + 1 < ds.size) gop(tiep) } }
                    LenhAnh.Viec.CAT -> { val a = anh; if (a != null && b.tiLe > 0f) khung = khungTiLe(a.width, a.height, b.tiLe); if (i + 1 < ds.size && b.tiLe > 0f) gop(tiep) else nhom = Nhom.CAT }
                    LenhAnh.Viec.XOA_VAT -> { nhom = Nhom.AI; che = Che.XOA; bao("Tô lên chỗ cần xoá, nhấc tay là em xoá.") }
                    LenhAnh.Viec.VE -> nhom = Nhom.VE
                    LenhAnh.Viec.TRA_LAI -> { boDo(); veGoc() }
                    LenhAnh.Viec.LUU -> luu(tiep); LenhAnh.Viec.CHIA_SE -> chiaSe()
                } }
            } }
        di(0); return true
    }

    @Composable
    private fun Man() {
        val chu = MaterialTheme.typography
        MaterialTheme(colorScheme = darkColorScheme(primary = NHAN, onPrimary = Color(0xFF06203F), secondaryContainer = Color(0xFF2A2C32), onSecondaryContainer = Color(0xFFF1F1F4), background = Color(0xFF0B0B0D), surface = Color(0xFF1B1C20), onSurface = Color(0xFFF1F1F4), onBackground = Color(0xFFF1F1F4), surfaceVariant = Color(0xFF2A2C32), onSurfaceVariant = Color(0xFFB9BCC6), primaryContainer = Color(0xFF1D3658), onPrimaryContainer = Color(0xFFD7E6FF)), typography = chu) { ManToi() }
    }

    @Composable
    private fun ManToi() {
        val cs = MaterialTheme.colorScheme
        var coBut by remember { mutableFloatStateOf(.05f) }; var mauBut by remember { mutableStateOf(MAU_BUT[0]) }; var coVe by remember { mutableFloatStateOf(.008f) }
        BackHandler { if (viec != null) { job?.cancel(); viec = null } else if (che != Che.XEM) che = Che.XEM else if (coDo) boDo() else thoat() }
        if (hoiThoat) AlertDialog({ hoiThoat = false }, confirmButton = { TextButton({ hoiThoat = false; luu { finish() } }) { Text("Lưu ảnh") } }, dismissButton = { TextButton({ finish() }) { Text("Bỏ thay đổi") } }, title = { Text("Ảnh đã sửa chưa lưu") }, text = { Text("Lưu thành ảnh mới, ảnh gốc vẫn giữ nguyên.") })
        anhCho?.let { moi -> AlertDialog({ anhCho = null }, confirmButton = { TextButton({ anhCho = null; luu { nhan(moi) } }, enabled = viec == null) { Text("Lưu rồi mở ảnh mới") } }, dismissButton = { TextButton({ nhan(moi) }) { Text("Bỏ thay đổi") } }, title = { Text("Mở ảnh mới?") }, text = { Text("Ảnh đang sửa chưa lưu.") }) }
        val nam = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp && it.screenWidthDp >= 600 }
        Surface(Modifier.fillMaxSize(), color = cs.background) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton({ if (coDo) boDo() else thoat() }) { Text("Huỷ") }
                    Spacer(Modifier.weight(1f))
                    IconButton({ gop { chiaSe() } }, enabled = viec == null) { Lu(R.drawable.lu_upload, Modifier.size(22.dp), label = "Chia sẻ") }
                    Spacer(Modifier.width(6.dp))
                    Button({ luu() }, enabled = viec == null && (!daLuu || coDo)) { Text("Lưu") }
                }
                if (nam) Row(Modifier.weight(1f)) {
                    Column(Modifier.weight(1f)) { VungAnh(Modifier.weight(1f).fillMaxWidth(), coBut, mauBut, coVe); HangLui() }
                    Column(Modifier.width(360.dp).fillMaxHeight().background(cs.surface), verticalArrangement = Arrangement.SpaceBetween) { Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CongCu(coBut, { coBut = it }, mauBut, { mauBut = it }, coVe, { coVe = it }) }; ThanhNhom() }
                } else {
                    VungAnh(Modifier.weight(1f).fillMaxWidth(), coBut, mauBut, coVe); HangLui()
                    Column(Modifier.fillMaxWidth().background(cs.surface)) { Box(Modifier.fillMaxWidth().heightIn(min = 156.dp).padding(vertical = 8.dp), contentAlignment = Alignment.Center) { CongCu(coBut, { coBut = it }, mauBut, { mauBut = it }, coVe, { coVe = it }) }; ThanhNhom() }
                }
            }
        }
    }

    @Composable
    private fun HangLui() = Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val co = viec == null
        IconButton({ if (netVe.isNotEmpty()) netVe.removeAt(netVe.lastIndex) else if (coDo) boDo() else hoanTac() }, enabled = co && (coDo || lui.isNotEmpty())) { Lu(R.drawable.lu_lam_lai, Modifier.size(22.dp).graphicsLayer { scaleX = -1f }, label = "Hoàn tác") }
        IconButton({ lamLai() }, enabled = co && toi.isNotEmpty() && !coDo) { Lu(R.drawable.lu_lam_lai, Modifier.size(22.dp), label = "Làm lại") }
        Spacer(Modifier.weight(1f))
        // Giữ để xem ảnh gốc, thả ra là về ảnh đang sửa.
        if (lui.isNotEmpty() || coDo) Row(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); xemGoc = true; waitForUpOrCancellation(); xemGoc = false } }.padding(horizontal = 14.dp).semantics { contentDescription = "Giữ để xem ảnh gốc" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Lu(R.drawable.lu_eye, Modifier.size(20.dp)); Text("Giữ để so", style = MaterialTheme.typography.labelLarge) }
    }

    @Composable
    private fun VungAnh(modifier: Modifier, coBut: Float, mauBut: Color, coVe: Float) {
        val cs = MaterialTheme.colorScheme
        var to by remember { mutableFloatStateOf(1f) }; var dich by remember { mutableStateOf(Offset.Zero) }
        LaunchedEffect(nhom) { if (nhom == Nhom.CAT) { to = 1f; dich = Offset.Zero } }
        BoxWithConstraints(modifier.padding(horizontal = 14.dp, vertical = 6.dp).clipToBounds().pointerInput(Unit) {
            // Hai ngón luôn là phóng to và dời ảnh, kể cả lúc đang tô hay vẽ.
            awaitPointerEventScope { while (true) {
                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); val an = e.changes.filter { it.pressed && it.previousPressed }
                val moi = if (an.size >= 2 && nhom != Nhom.CAT) { val a = an[0]; val b = an[1]; val cu = hypot(a.previousPosition.x - b.previousPosition.x, a.previousPosition.y - b.previousPosition.y); val nay = hypot(a.position.x - b.position.x, a.position.y - b.position.y); (if (cu > 1f) nay / cu else 1f) to (a.position + b.position - a.previousPosition - b.previousPosition) / 2f }
                    else if (an.size == 1 && to > 1.01f && che != Che.XOA && nhom != Nhom.VE && nhom != Nhom.CAT) 1f to (an[0].position - an[0].previousPosition) else null
                if (moi != null) { to = (to * moi.first).coerceIn(1f, 6f); val gx = size.width * (to - 1) / 2; val gy = size.height * (to - 1) / 2; dich = Offset((dich.x + moi.second.x).coerceIn(-gx, gx), (dich.y + moi.second.y).coerceIn(-gy, gy)); e.changes.forEach { it.consume() } }
            } }
        }, contentAlignment = Alignment.Center) {
            val b = (if (xemGoc) goc else anh)
            if (b != null) {
                val mat = androidx.compose.ui.platform.LocalDensity.current
                val k = min(constraints.maxWidth / b.width.toFloat(), constraints.maxHeight / b.height.toFloat())
                val rong = with(mat) { (b.width * k).toDp() }; val cao = with(mat) { (b.height * k).toDp() }
                val thang = nhom == Nhom.CAT && gocNghieng != 0f && !xemGoc
                val phong = if (thang) ChinhAnh.khungSauXoay(b.width, b.height, gocNghieng).let { b.width / it.first.toFloat() } else 1f
                val mt = if (xemGoc) null else maTranDang()
                Box(Modifier.size(rong, cao).graphicsLayer { scaleX = to; scaleY = to; translationX = dich.x; translationY = dich.y }.clip(RoundedCornerShape(if (to > 1f) 0.dp else 8.dp)).background(cs.surfaceVariant)) {
                    Image(remember(b) { b.asImageBitmap() }, if (xemGoc) "Ảnh gốc" else "Ảnh đang sửa", Modifier.fillMaxSize().graphicsLayer { if (thang) { rotationZ = gocNghieng; scaleX = phong; scaleY = phong } }, contentScale = ContentScale.FillBounds,
                        colorFilter = mt?.let { androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(it)) })
                    if (!xemGoc && viec == null) when {
                        nhom == Nhom.CAT -> KhungCat(khung, { khung = it }, Modifier.fillMaxSize(), luoi = true)
                        che == Che.XOA -> VungTo(coBut / to, Modifier.fillMaxSize(), Color(0xFFFF5A5F).copy(alpha = .5f)) { net, coNet -> xoaVat(net.map { Offset(it.x / k, it.y / k) }, coNet / k) }
                        nhom == Nhom.VE -> VungTo(coVe, Modifier.fillMaxSize(), mauBut) { net, _ -> netVe += NetVe(net.map { Offset(it.x / (b.width * k), it.y / (b.height * k)) }, mauBut, coVe) }
                    }
                    if (netVe.isNotEmpty() && !xemGoc) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { netVe.forEach { n -> val p = Path().apply { moveTo(n.diem[0].x * size.width, n.diem[0].y * size.height); n.diem.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }; if (n.diem.size == 1) lineTo(n.diem[0].x * size.width + .1f, n.diem[0].y * size.height) }
                        drawPath(p, n.mau, style = Stroke(n.co * max(size.width, size.height), cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
                }
                if (xemGoc) Text("Ảnh gốc", Modifier.align(Alignment.TopCenter).padding(10.dp).background(Color.Black.copy(alpha = .6f), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 5.dp), color = Color.White, style = MaterialTheme.typography.labelLarge)
                if (to > 1.01f) Surface({ to = 1f; dich = Offset.Zero }, Modifier.align(Alignment.BottomEnd).padding(6.dp), shape = RoundedCornerShape(20.dp), color = Color.Black.copy(alpha = .6f)) { Text("${(to * 100).roundToInt()}% · Vừa màn", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = Color.White, style = MaterialTheme.typography.labelMedium) }
            }
            viec?.let { v -> Surface(shape = RoundedCornerShape(20.dp), color = cs.surface, shadowElevation = 6.dp) { Column(Modifier.widthIn(max = 300.dp).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(v, textAlign = TextAlign.Center); if (tien > 0f) LinearProgressIndicator({ tien }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
                if (anh != null && tien > 0f) TextButton({ job?.cancel(); viec = null }) { Text("Dừng") } } } }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun CongCu(coBut: Float, doiBut: (Float) -> Unit, mauBut: Color, doiMau: (Color) -> Unit, coVe: Float, doiVe: (Float) -> Unit) {
        val mo = viec == null && anh != null; val chu = MaterialTheme.typography
        when {
            che == Che.XOA -> Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Tô lên vật hoặc khoanh quanh vật, nhấc tay là xoá.", style = chu.bodyMedium, textAlign = TextAlign.Center)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Text("Cỡ bút", style = chu.labelLarge); Slider(coBut, doiBut, Modifier.weight(1f).semantics { contentDescription = "Cỡ bút" }, valueRange = .015f.. .14f); TextButton({ che = Che.XEM }) { Text("Xong") } }
            }
            nhom == Nhom.AI -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                var cau by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; val phim = androidx.compose.ui.platform.LocalFocusManager.current
                fun di() { if (cau.isBlank() || !mo) return; if (lamTheoLoi(cau)) { cau = ""; phim.clearFocus() } else bao("Em chưa hiểu ý này. Thử \"sáng hơn, mờ nền rồi lưu\".") }
                OutlinedTextField(cau, { cau = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), placeholder = { Text("Nói muốn sửa gì, ví dụ sáng hơn, mờ nền") }, shape = RoundedCornerShape(26.dp), singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { di() }),
                    leadingIcon = { Lu(R.drawable.lu_sparkles, Modifier.size(20.dp), tint = NHAN) }, trailingIcon = if (cau.isBlank()) null else { { IconButton({ di() }, enabled = mo) { Lu(R.drawable.lu_send, Modifier.size(20.dp), tint = NHAN, label = "Sửa theo lời") } } })
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
                    Nut(R.drawable.lu_wand_sparkles, "Tự đẹp", mo) { tuDep() }; Nut(R.drawable.lu_tay, "Tẩy vật", mo) { che = Che.XOA }; Nut(R.drawable.lu_chan_dung, "Mờ nền", mo) { moNen() }; Nut(R.drawable.lu_layers, "Tách nền", mo) { tachNen() }
                    Nut(R.drawable.lu_file_text, "Sạch giấy", mo) { giay() }; Nut(R.drawable.lu_khien, "Che riêng tư", mo) { cheRieng() }; Nut(R.drawable.lu_zap, "Làm nét", mo) { net() }
                }
            }
            nhom == Nhom.CAT -> Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("%.1f°".format(gocNghieng).replace('.', ','), Modifier.width(52.dp), style = chu.labelLarge)
                    Slider(gocNghieng, { gocNghieng = if (kotlin.math.abs(it) < .4f) 0f else it }, Modifier.weight(1f).semantics { contentDescription = "Góc nghiêng" }, enabled = mo, valueRange = -20f..20f)
                    TextButton({ thangTheoChu() }, enabled = mo) { Text("Tự thẳng") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    val b = anh; AssistChip({ gop { quay90() } }, { Text("Xoay 90°") }, enabled = mo); AssistChip({ gop { lat() } }, { Text("Lật") }, enabled = mo)
                    listOf("Tự do" to 0f, "Vuông" to 1f, "3:4" to .75f, "4:3" to 4f / 3, "9:16" to 9f / 16, "16:9" to 16f / 9).forEach { (t, tl) -> AssistChip({ khung = if (tl == 0f || b == null) Rect(0f, 0f, 1f, 1f) else khungTiLe(b.width, b.height, tl) }, { Text(t) }, enabled = mo) }
                }
            }
            nhom == Nhom.CHINH -> {
                var muc by remember { mutableIntStateOf(0) }; val m = mauDang
                val ds = listOf(Triple("Sáng", m.sang) { v: Float -> mauDang = mauDang.copy(sang = v) }, Triple("Tương phản", m.tuongPhan) { v: Float -> mauDang = mauDang.copy(tuongPhan = v) }, Triple("Đậm màu", m.dam) { v: Float -> mauDang = mauDang.copy(dam = v) }, Triple("Ấm lạnh", m.am) { v: Float -> mauDang = mauDang.copy(am = v) }, Triple("Dịu", m.phai) { v: Float -> mauDang = mauDang.copy(phai = v) })
                val hinh = listOf(R.drawable.lu_sun, R.drawable.lu_circle, R.drawable.lu_giot, R.drawable.lu_moon, R.drawable.lu_cham)
                Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) { ds.forEachIndexed { i, (t, v, _) -> Nut(hinh[i], if (v == 0f) t else "$t ${if (v > 0) "+" else ""}${(v * 100).roundToInt()}", mo, chon = muc == i) { maTranMau = null; muc = i } } }
                    Slider(ds[muc].second, { v -> maTranMau = null; ds[muc].third(if (kotlin.math.abs(v) < .04f) 0f else v) }, Modifier.semantics { contentDescription = ds[muc].first }, enabled = mo, valueRange = -1f..1f)
                }
            }
            nhom == Nhom.KIEU -> Column {
                val b = anh; val nho = remember(b) { b?.let { x -> val k = 132f / min(x.width, x.height); runCatching { Bitmap.createScaledBitmap(x, max(1, (x.width * k).toInt()), max(1, (x.height * k).toInt()), true).asImageBitmap() }.getOrNull() } }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.width(76.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = mo, role = Role.Button) { chonMau.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(72.dp).background(if (maTranMau != null) NHAN.copy(alpha = .35f) else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Lu(R.drawable.lu_image, Modifier.size(24.dp), tint = NHAN) }
                        Text("Theo ảnh mẫu", style = chu.labelMedium, textAlign = TextAlign.Center) }
                    MauAnh.KIEU.forEach { (t, x) -> val chon = maTranMau == null && kieu == t
                        Column(Modifier.width(76.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = mo, role = Role.Button) { maTranMau = null; kieu = t; lucKieu = 1f }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(72.dp).background(if (chon) NHAN else Color.Transparent, RoundedCornerShape(14.dp)).padding(if (chon) 3.dp else 0.dp)) { if (nho != null) Image(nho, null, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop, colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(x.maTran()))) }
                            Text(t, style = chu.labelMedium, color = if (chon) NHAN else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center) } }
                }
                if (kieu != "Gốc" && maTranMau == null) Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Text("Độ đậm", style = chu.labelLarge); Slider(lucKieu, { lucKieu = it }, Modifier.weight(1f).semantics { contentDescription = "Độ đậm của kiểu" }, enabled = mo) }
            }
            else -> Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { MAU_BUT.forEachIndexed { i, m -> Box(Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(role = Role.RadioButton) { doiMau(m); if (m.alpha < 1f && coVe < .02f) doiVe(.03f) }.semantics { contentDescription = TEN_BUT[i] }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(if (m == mauBut) 38.dp else 28.dp).background(m, androidx.compose.foundation.shape.CircleShape).border(if (m == mauBut) 3.dp else 1.dp, if (m == mauBut) NHAN else Color.White.copy(alpha = .35f), androidx.compose.foundation.shape.CircleShape)) } } }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Text("Nét bút", style = chu.labelLarge); Slider(coVe, doiVe, Modifier.weight(1f).semantics { contentDescription = "Nét bút" }, valueRange = .003f.. .05f) }
            }
        }
    }

    @Composable
    private fun ThanhNhom() = Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).background(Color(0xFF26282E), RoundedCornerShape(30.dp)).padding(6.dp)) {
        Nhom.entries.forEach { n -> val chon = nhom == n; val m = if (chon) NHAN else MaterialTheme.colorScheme.onSurfaceVariant
            Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).clickable(enabled = viec == null && anh != null, role = Role.Tab) { if (!chon) gop { che = Che.XEM; nhom = n } }.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) { Lu(n.hinh, Modifier.size(22.dp), tint = m); Text(n.ten, style = MaterialTheme.typography.labelSmall, color = m, maxLines = 1) } }
    }

    @Composable
    private fun Nut(hinh: Int, ten: String, mo: Boolean, chon: Boolean = false, bam: () -> Unit) = Column(
        Modifier.width(86.dp).clip(RoundedCornerShape(16.dp)).clickable(enabled = mo, role = Role.Button, onClick = bam).padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(48.dp).background(if (chon) NHAN.copy(alpha = .3f) else MaterialTheme.colorScheme.surfaceVariant, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) { Lu(hinh, Modifier.size(22.dp), tint = if (chon) NHAN else MaterialTheme.colorScheme.onSurface) }
        Text(ten, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1, color = if (chon) NHAN else MaterialTheme.colorScheme.onSurface)
    }

    companion object {
        /** Cạnh dài tối đa khi sửa: đủ nét để in khổ A5, máy 4 GB vẫn chạy được. */
        private const val CANH = 2400
        private const val HONG = "Chưa sửa được ảnh này."
        private val NHAN = Color(0xFF8AB8FF)
        private val MAU_BUT = listOf(Color(0xFFFF4D4F), Color(0xFFFFC53D), Color(0xFF52C41A), Color(0xFF4096FF), Color.White, Color.Black, Color(0x66FFEB3B))
        private val TEN_BUT = listOf("Bút đỏ", "Bút vàng", "Bút xanh lá", "Bút xanh dương", "Bút trắng", "Bút đen", "Bút dạ quang")
        /** Nét vẽ kín hoặc gần kín: hiểu là khoanh quanh vật, xoá cả bên trong. */
        internal fun khepVong(net: List<Offset>, co: Float): Boolean {
            if (net.size < 8) return false
            val dai = net.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()
            return dai > co * 5 && hypot(net.last().x - net[0].x, net.last().y - net[0].y) < max(co * 1.5f, dai * .14f)
        }
        internal fun khungTiLe(w: Int, h: Int, tl: Float): Rect {
            val rw = min(1f, h * tl / w); val rh = min(1f, w / tl / h); return Rect(Offset((1 - rw) / 2, (1 - rh) / 2), Size(rw, rh))
        }
        internal fun keoCat(r: Rect, bat: Int, dx: Float, dy: Float): Rect {
            val n = .08f
            if (bat == 4) return r.translate(dx.coerceIn(-r.left, 1 - r.right), dy.coerceIn(-r.top, 1 - r.bottom))
            val t = if (bat % 2 == 0) (r.left + dx).coerceIn(0f, r.right - n) else r.left; val p = if (bat % 2 == 1) (r.right + dx).coerceIn(r.left + n, 1f) else r.right
            val tr = if (bat < 2) (r.top + dy).coerceIn(0f, r.bottom - n) else r.top; val d = if (bat >= 2) (r.bottom + dy).coerceIn(r.top + n, 1f) else r.bottom
            return Rect(t, tr, p, d)
        }
    }
}

@Composable
private fun VungTo(co: Float, modifier: Modifier, mau: Color, xong: (List<Offset>, Float) -> Unit) {
    val net = remember { mutableStateListOf<Offset>() }
    val xongMoi by rememberUpdatedState(xong); val coMoi by rememberUpdatedState(co)
    androidx.compose.foundation.Canvas(modifier.pointerInput(Unit) {
        awaitEachGesture {
            val d = awaitFirstDown(); net.clear(); net += d.position; d.consume()
            while (true) { val e = awaitPointerEvent(); val c = e.changes.firstOrNull { it.id == d.id } ?: break; if (c.isConsumed) { net.clear(); break }; if (!c.pressed) break; if (hypot(c.position.x - net.last().x, c.position.y - net.last().y) > 3f) net += Offset(c.position.x.coerceIn(0f, size.width.toFloat()), c.position.y.coerceIn(0f, size.height.toFloat())); c.consume() }
            val r = net.toList(); net.clear(); if (r.isNotEmpty()) xongMoi(r, coMoi * max(size.width, size.height))
        }
    }) {
        if (net.isNotEmpty()) { val p = Path().apply { moveTo(net[0].x, net[0].y); net.drop(1).forEach { lineTo(it.x, it.y) }; if (net.size == 1) lineTo(net[0].x + .1f, net[0].y) }
            drawPath(p, mau, style = Stroke(co * max(size.width, size.height), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}

@Composable
private fun KhungCat(r: Rect, doi: (Rect) -> Unit, modifier: Modifier, luoi: Boolean = false) {
    val rm by rememberUpdatedState(r); val dm by rememberUpdatedState(doi); var bat by remember { mutableIntStateOf(4) }
    androidx.compose.foundation.Canvas(modifier.pointerInput(Unit) {
        detectDragGestures(onDragStart = { o -> val g = listOf(rm.topLeft, rm.topRight, rm.bottomLeft, rm.bottomRight).map { hypot(it.x * size.width - o.x, it.y * size.height - o.y) }; bat = g.indices.minBy { g[it] }.takeIf { g[it] < 44.dp.toPx() } ?: 4 }) { c, d -> c.consume(); dm(SuaAnhActivity.keoCat(rm, bat, d.x / size.width, d.y / size.height)) }
    }) {
        val a = Rect(r.left * size.width, r.top * size.height, r.right * size.width, r.bottom * size.height); val toi = Color.Black.copy(alpha = .5f)
        drawRect(toi, Offset.Zero, Size(size.width, a.top)); drawRect(toi, Offset(0f, a.bottom), Size(size.width, size.height - a.bottom)); drawRect(toi, Offset(0f, a.top), Size(a.left, a.height)); drawRect(toi, Offset(a.right, a.top), Size(size.width - a.right, a.height))
        drawRect(Color.White, a.topLeft, a.size, style = Stroke(1.5.dp.toPx()))
        if (luoi) for (i in 1..2) { val m = Color.White.copy(alpha = .4f); drawLine(m, Offset(a.left + a.width * i / 3, a.top), Offset(a.left + a.width * i / 3, a.bottom), 1.dp.toPx()); drawLine(m, Offset(a.left, a.top + a.height * i / 3), Offset(a.right, a.top + a.height * i / 3), 1.dp.toPx()) }
        listOf(a.topLeft, a.topRight, a.bottomLeft, a.bottomRight).forEach { drawCircle(Color.White, 8.dp.toPx(), it) }
    }
}
