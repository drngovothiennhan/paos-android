package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.util.loiViet
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tệp đính kèm trong khung Trợ lý và Việc: đưa lên máy chủ trước, rồi gửi kèm đường dẫn trong lệnh. */
object DinhKem {
    /** Giới hạn một tệp, khớp với máy chủ (/api/upload nhận tối đa 50 MB; để dư cho an toàn). */
    const val GIOI_HAN_BYTE = 45L * 1024 * 1024

    /** [duong] là đường dẫn tương đối trong thư mục làm việc của máy chủ, ví dụ uploads/anh.jpg. [uriCucBo] chỉ để vẽ ảnh nhỏ trên ô nhập. */
    data class Tep(val ten: String, val duong: String, val uriCucBo: String? = null, val chu: String? = null)

    private val DUOI_ANH = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val MIME = mapOf(
        "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "webp" to "image/webp", "gif" to "image/gif",
        "bmp" to "image/bmp", "heic" to "image/heic", "heif" to "image/heif",
        "pdf" to "application/pdf", "txt" to "text/plain", "md" to "text/markdown", "csv" to "text/csv", "json" to "application/json",
        "doc" to "application/msword", "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel", "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint", "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "mp3" to "audio/mpeg", "m4a" to "audio/mp4", "wav" to "audio/wav", "mp4" to "video/mp4", "zip" to "application/zip",
    )

    private fun duoi(ten: String): String = ten.substringAfterLast('.', "").lowercase()

    fun laAnh(ten: String): Boolean = duoi(ten) in DUOI_ANH

    fun mime(ten: String): String = MIME[duoi(ten)] ?: "*/*"

    /** Hệ số thu nhỏ (lũy thừa của 2) để cạnh dài nhất không vượt quá [canh] điểm ảnh. */
    /** Ảnh vừa chép hay vừa chụp xong có lúc máy còn đang ghi: thử lại vài nhịp rồi mới báo không mở được. */
    suspend fun <T : Any> moLai(lan: Int = 4, nghi: Long = 350, mo: () -> T?): T? {
        repeat(lan) { i ->
            try { mo()?.let { return it } } catch (e: SecurityException) { return null } catch (_: Exception) {}
            if (i < lan - 1) kotlinx.coroutines.delay(nghi)
        }
        return null
    }

    fun tinhSampleSize(rong: Int, cao: Int, canh: Int): Int {
        if (rong <= 0 || cao <= 0 || canh <= 0) return 1
        var s = 1
        while (maxOf(rong, cao) / s > canh) s *= 2
        return s
    }

    /** Tên ảnh chụp từ camera, theo giờ chụp. */
    fun tenAnhChup(mocMs: Long = System.currentTimeMillis()): String =
        "anh-chup-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(mocMs)) + ".jpg"

    /** Tên ngắn để hiện trên chip, giữ phần đuôi tệp. */
    fun tenNgan(ten: String, toi: Int = 28): String {
        if (ten.length <= toi) return ten
        val dot = ten.lastIndexOf('.')
        val duoi = if (dot > 0 && ten.length - dot <= 6) ten.substring(dot) else ""
        return ten.take(toi - duoi.length - 1).trimEnd() + "…" + duoi
    }

    /** Nhãn rõ chế độ xử lý để người dùng nhận biết tệp được giữ trên máy. */
    fun nhanChip(tep: Tep, guiAi: Boolean = false): String =
        (if (tep.chu != null) (if (guiAi) "📄 Đọc trên máy, gửi AI của bạn · " else "🔒 Chỉ trên máy · ") else "📎 ") + tenNgan(tep.ten)

    /** Lệnh hiện trong lịch sử: liệt kê tệp đã gửi trước câu lệnh. */
    fun ghepLenh(lenh: String, tep: List<Tep>): String =
        if (tep.isEmpty()) lenh else (tep.joinToString("\n") { "📎 ${it.ten}" } + (if (lenh.isBlank()) "" else "\n" + lenh)).trim()

    /** Lệnh mặc định khi chỉ đính kèm tệp mà không gõ gì. */
    fun lenhMacDinh(tep: List<Tep>): String = if (tep.isEmpty()) "" else "Xem tệp đính kèm và giúp tôi"

    /** Mảng đường dẫn đưa vào trường attachments của /api/jobs. */
    fun mangDuongDan(tep: List<Tep>): JSONArray = JSONArray().also { a -> tep.forEach { a.put(it.duong) } }

    /** Đọc tên và cỡ tệp rồi tải lên máy chủ (chạy ở luồng nền). Ném lỗi có lời người đọc được. */
    suspend fun tai(context: Context, api: Api, uri: Uri): Tep = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var ten = "tep"
        var co = -1L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    ten = c.getString(0)?.takeIf { it.isNotBlank() } ?: "tep"
                    co = if (c.isNull(1)) -1L else c.getLong(1)
                }
            }
        }
        if (co > GIOI_HAN_BYTE) error("$ten: quá ${GIOI_HAN_BYTE / (1024 * 1024)} MB, hãy chia nhỏ hoặc để lên Drive")
        val input: java.io.InputStream = if (laAnh(ten) && (co < 0L || co > 900_000L)) {
            val raw = resolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Không đọc được $ten")
            val bmp = runCatching { giaiMaAnh(raw, 1600) }.getOrNull()
            if (bmp != null) {
                val bos = java.io.ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, bos)
                if (!ten.endsWith(".jpg", true) && !ten.endsWith(".jpeg", true)) ten = ten.substringBeforeLast('.') + ".jpg"
                ByteArrayInputStream(bos.toByteArray())
            } else {
                ByteArrayInputStream(raw)
            }
        } else {
            resolver.openInputStream(uri) ?: error("Không đọc được $ten")
        }
        val kq: JSONObject = api.upload("/api/upload?name=" + URLEncoder.encode(ten, "UTF-8"), input)
        val duong = kq.optString("path")
        if (duong.isBlank()) error("Máy chủ chưa nhận được $ten")
        Tep(ten, duong, if (laAnh(ten)) uri.toString() else null)
    }

    private val boNho = object : LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 24
    }

    @Synchronized fun anhNho(khoa: String): Bitmap? = boNho[khoa]
    @Synchronized fun nhoAnh(khoa: String, anh: Bitmap) { boNho[khoa] = anh }

    /** Giải mã ảnh thu nhỏ vừa [canh] điểm và xoay đúng chiều theo EXIF (ảnh chụp từ camera). */
    fun giaiMaAnh(bytes: ByteArray, canh: Int): Bitmap? {
        val kich = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, kich)
        val opt = BitmapFactory.Options().apply { inSampleSize = tinhSampleSize(kich.outWidth, kich.outHeight, canh) }
        val anh = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opt) ?: return null
        val goc = runCatching {
            when (android.media.ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (goc == 0f) return anh
        return runCatching { Bitmap.createBitmap(anh, 0, 0, anh.width, anh.height, Matrix().apply { postRotate(goc) }, true) }.getOrDefault(anh)
    }

    /** Tệp tạm trong bộ nhớ đệm để camera ghi ảnh vào (đã khai trong filepaths.xml). */
    fun tepChup(context: Context): Pair<File, Uri> {
        val thu = File(context.cacheDir, "camera").apply { mkdirs() }
        val f = File(thu, tenAnhChup())
        return f to FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
    }

    /** Đường dẫn tệp AI ghi trần hoặc trong dấu ` trong câu trả lời. */
    internal val TEP_RE = Regex("(?:ketqua|uploads)/(?:[^\\s`*\"'<>|()\\[\\]]+/)*[^\\s`*\"'<>|()\\[\\]/]+\\.(?:docx?|xlsx?|pptx?|pdf|txt|md|csv|srt|png|jpe?g|webp|mp4|mp3|m4a|wav|zip)(?![\\p{L}\\d])", RegexOption.IGNORE_CASE)
    private val MD_LINK_RE = Regex("!?\\[[^\\]]*]\\(([^)\\r\\n]+)\\)")

    /** Trích đường dẫn ketqua/... hoặc uploads/... từ Markdown ảnh/link trong câu trả lời AI. */
    fun trichTepTuMarkdown(md: String): List<String> {
        if (md.isBlank()) return emptyList()
        val out = LinkedHashSet<String>()
        for (m in MD_LINK_RE.findAll(md)) {
            var s = m.groupValues[1].trim().substringBefore('?').substringBefore('#')
            s = runCatching { java.net.URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
            s = s.replace('\\', '/').removePrefix("/").removePrefix("f/").removePrefix("/")
            if (s.split('/').any { it == ".." }) continue
            if (s.startsWith("ketqua/") || s.startsWith("uploads/")) out += s
        }
        TEP_RE.findAll(MD_LINK_RE.replace(md, " ")).map { it.value }.filter { ".." !in it }.forEach { out += it }
        return out.toList()
    }

    private val LIEN_KET = Regex("\\[[^\\]]*\\]\\(([^)]+)\\)")
    private val NOI_BO = Regex("^[\\s\\-*•#]*(?:Phân công thực hiện\\b|Vấn đề tồn đọng\\W{0,6}(?:Không|Chưa có|$))", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    private val VAN_PHONG = setOf("docx", "xlsx", "pptx", "pdf"); private val NHAP = setOf("md", "txt", "json", "html", "py", "js")
    /** Đã có tệp văn phòng thì giấu các tệp nháp AI dùng lúc làm (dàn ý, bảng đối chiếu); câu trả lời có nhắc tên thì vẫn hiện. */
    fun boTepNhap(ds: List<String>, answer: String): List<String> {
        fun duoi(s: String) = s.substringAfterLast('.', "").lowercase()
        if (ds.none { duoi(it) in VAN_PHONG }) return ds
        return ds.filter { duoi(it) !in NHAP || it.substringAfterLast('/') in answer }
    }

    /** Tệp đã có thẻ bấm được ngay bên dưới: bỏ dòng chỉ ghi mỗi đường dẫn, người dùng không cần đọc. */
    fun boDongTep(answer: String): String {
        val noiBo = NOI_BO.containsMatchIn(answer)
        if (!noiBo && !answer.contains("ketqua/") && !answer.contains("uploads/") && !answer.contains(com.drtamphuc.aiteam.os.ai.TaoTep.TREN_MAY)) return answer
        // Ai làm phần nào, "vấn đề tồn đọng: không có": chuyện nội bộ của đội AI, người dùng không cần đọc. Bỏ cả các gạch đầu dòng nằm dưới mục đó.
        var boDuoi = false
        val gon = answer.lines().filterNot { d ->
            val x = LIEN_KET.replace(d.trim()) { it.groupValues[1] }.trim('-', '*', '`', '_', ' ', '•', '.').replace(Regex("^(?:Tệp|File)(?: kết quả)?\\W{0,4}:\\W*", RegexOption.IGNORE_CASE), "").trim(' ', '*', '`', '.')
            if (NOI_BO.containsMatchIn(d)) { boDuoi = true; return@filterNot true }
            if (boDuoi && Regex("^\\s*[-*•]\\s").containsMatchIn(d)) return@filterNot true
            if (d.isNotBlank()) boDuoi = false
            x.isNotEmpty() && (TEP_RE.matches(x) || x.startsWith(com.drtamphuc.aiteam.os.ai.TaoTep.TREN_MAY))
        }.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
        return gon.ifBlank { "Em làm xong rồi, tệp ở ngay dưới." }
    }

    /** Gộp tệp máy chủ trả về với tệp AI nhắc trong câu trả lời (không trùng). */
    fun gopTepHienThi(files: List<String>, answer: String): List<String> {
        val out = LinkedHashSet<String>()
        files.forEach { if (it.isNotBlank()) out += it }
        trichTepTuMarkdown(answer).forEach { out += it }
        // Tệp làm ngay trên máy: ghi thành một dòng riêng để mở lại lịch sử vẫn còn thẻ tệp.
        answer.lineSequence().map { it.trim() }.filter { it.startsWith(com.drtamphuc.aiteam.os.ai.TaoTep.TREN_MAY) }.forEach { out += it }
        return boTepNhap(out.toList(), answer)
    }
}

/** Danh sách đường dẫn tệp trong một JSON (attachments, files) của lượt hội thoại. */
fun JSONObject.danhSachTep(khoa: String): List<String> =
    optJSONArray(khoa)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty()

/** Tải một tệp của cuộc trò chuyện về bộ nhớ đệm. Ném lỗi có lời người đọc được. */
suspend fun tepCuocVeMay(context: Context, api: Api, duong: String, choBanCu: Boolean = false): File {
    if (duong.startsWith(com.drtamphuc.aiteam.os.ai.TaoTep.TREN_MAY))
        return com.drtamphuc.aiteam.os.ai.TaoTep.tep(localDocs(context), duong) ?: throw java.io.IOException("Tệp này không còn trên máy.")
    val ten = duong.substringAfterLast('/')
    // Mỗi đường dẫn một thư mục riêng (tránh trùng tên giữa ketqua/ và uploads/); luôn tải mới để không mở nhầm bản cũ.
    val thu = File(File(context.cacheDir, "tep-cuoc"), Integer.toHexString(duong.hashCode())).apply { mkdirs() }
    val file = File(thu, ten.replace(Regex("[\\\\/:*?\"<>|]"), "_"))
    val bytes = try { withContext(Dispatchers.IO) { api.getBytes("/api/tep-cuoc-tro-chuyen?path=" + URLEncoder.encode(duong, "UTF-8")) } } catch (e: java.io.IOException) {
        if (choBanCu && file.length() > 0) return file // mất mạng: xem lại bản đã tải
        throw e
    }
    withContext(Dispatchers.IO) { file.writeBytes(bytes) }
    return file
}

internal fun uriTep(context: Context, file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

/** Mở bằng app phù hợp trên máy. */
fun moTepNgoai(context: Context, file: File) {
    val y = Intent(Intent.ACTION_VIEW).setDataAndType(uriTep(context, file), DinhKem.mime(file.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(y, "Mở ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Chia sẻ sang Zalo, Gmail, Drive... */
fun chiaSeTep(context: Context, file: File) {
    val y = Intent(Intent.ACTION_SEND).setType(DinhKem.mime(file.name)).putExtra(Intent.EXTRA_STREAM, uriTep(context, file))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(y, "Chia sẻ ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Tải một tệp của cuộc trò chuyện về bộ nhớ đệm rồi mở bằng app phù hợp trên máy. Ném lỗi có lời người đọc được. */
suspend fun moTepCuocTroChuyen(context: Context, api: Api, duong: String) = moTepNgoai(context, tepCuocVeMay(context, api, duong))

/** Trạng thái đính kèm của một khung nhập: danh sách tệp đã đưa lên máy chủ, ba đường chọn (chụp, ảnh, tệp). */
internal inline fun <T> docTheoCheDo(lucChon:Boolean, hienTai:Boolean, doc:()->T, taiLen:()->T):T =
    if (lucChon || hienTai) doc() else taiLen()

class BoDinhKem(private val context: Context, private val api: Api, private val scope: CoroutineScope) {
    var tep by mutableStateOf(emptyList<DinhKem.Tep>())
    var dang by mutableStateOf(false)
    var baoLoi: (String?) -> Unit = {}
    var chonTep: () -> Unit = {}
    var chonAnh: () -> Unit = {}
    var chup: () -> Unit = {}
    internal var dangChup: File? = null

    fun bo(t: DinhKem.Tep) { tep = tep - t }

    var local = false
    var pickedLocal = false
    /** Bản chuẩn có khóa API: tệp đọc trên máy rồi gửi chữ cho AI của người dùng (không phải "chỉ trên máy"). */
    var guiAi = false
    fun nap(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val offline = pickedLocal || local
        dang = true
        scope.launch {
            val loi = mutableListOf<String>()
            for (u in uris) {
                runCatching {
                    docTheoCheDo(offline,local,
                        { com.drtamphuc.aiteam.os.ai.DocTepCucBo.doc(context,u) },
                        { DinhKem.tai(context, api, u) })
                }
                    .onSuccess { tep = tep + it }
                    .onFailure { loi += it.loiViet("Không tải được tệp") }
            }
            baoLoi(if (loi.isEmpty()) null else loi.joinToString("; "))
            dang = false
        }
    }
}

@Composable
fun rememberBoDinhKem(api: Api, baoLoi: (String?) -> Unit): BoDinhKem {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bo = remember(api) { BoDinhKem(context, api, scope) }
    bo.baoLoi = baoLoi
    val tepL = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { bo.nap(it) }
    val anhL = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { bo.nap(it) }
    val chupL = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = bo.dangChup
        bo.dangChup = null
        if (ok && f != null && f.length() > 0) bo.nap(listOf(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)))
    }
    bo.chonTep = {
        bo.pickedLocal = bo.local
        tepL.launch(if (bo.local) arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain", "text/markdown") else arrayOf("*/*"))
    }
    bo.chonAnh = { bo.pickedLocal = bo.local; anhL.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    bo.chup = {
        bo.pickedLocal = bo.local
        runCatching {
            val (f, uri) = DinhKem.tepChup(context)
            bo.dangChup = f
            chupL.launch(uri)
        }.onFailure { bo.baoLoi("Không mở được máy ảnh: ${it.loiViet("lỗi")}") }
    }
    return bo
}

/** Nút "+ Đính kèm" mở menu: chụp ảnh, ảnh trong máy, tệp. */
@Composable
fun NutDinhKem(bo: BoDinhKem, enabled: Boolean = true) {
    var mo by remember { mutableStateOf(false) }
    Box {
        TextButton({ mo = true }, enabled = enabled && !bo.dang) { Text(if (bo.dang) "Đang tải tệp…" else "+ Đính kèm") }
        DropdownMenu(mo, { mo = false }) {
            DropdownMenuItem(text = { Text(if (bo.local) "Chụp ảnh · nhận chữ trên máy" else "Chụp ảnh") }, leadingIcon = { Lu(R.drawable.lu_may_anh, Modifier.size(22.dp)) }, onClick = { mo = false; bo.chup() })
            DropdownMenuItem(text = { Text(if (bo.local) "Ảnh · nhận chữ trên máy" else "Ảnh trong máy") }, leadingIcon = { Lu(R.drawable.lu_image, Modifier.size(22.dp)) }, onClick = { mo = false; bo.chonAnh() })
            DropdownMenuItem(text = { Text(if (bo.local) "PDF, DOCX, TXT, MD · chỉ trên máy" else "Tệp (PDF, Word, Excel…)") }, leadingIcon = { Lu(R.drawable.lu_file_text, Modifier.size(22.dp)) }, onClick = { mo = false; bo.chonTep() })
        }
    }
}

/** Hàng tệp đã chọn trên ô nhập: ảnh hiện ảnh nhỏ, tệp khác hiện chip; chạm ✕ để bỏ. */
@Composable
fun HangTepDaChon(bo: BoDinhKem) {
    if (bo.tep.isEmpty() && !bo.dang) return
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        bo.tep.forEach { t ->
            androidx.compose.runtime.key(t.duong) {
                if (t.uriCucBo != null) {
                    Box {
                        val daNho = remember(t.uriCucBo) { DinhKem.anhNho("local:" + t.uriCucBo) }
                        val anh by produceState<Bitmap?>(daNho, t.uriCucBo) {
                            if (value == null) value = withContext(Dispatchers.IO) {
                                DinhKem.anhNho("local:" + t.uriCucBo) ?: runCatching {
                                    context.contentResolver.openInputStream(Uri.parse(t.uriCucBo))?.use { it.readBytes() }?.let { DinhKem.giaiMaAnh(it, 256) }
                                }.getOrNull()?.also { DinhKem.nhoAnh("local:" + t.uriCucBo, it) }
                            }
                        }
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            anh?.let { Image(it.asImageBitmap(), t.ten, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: Lu(R.drawable.lu_image, Modifier.size(24.dp))
                            if (t.chu != null) Text("🔒 Chỉ trên máy", Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xCC000000)).padding(vertical = 2.dp), color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        Box(
                            Modifier.align(Alignment.TopEnd).size(48.dp).semantics { contentDescription = "Bỏ tệp ${DinhKem.tenNgan(t.ten)}" }.clickable { bo.bo(t) },
                            contentAlignment = Alignment.Center,
                        ) { Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
                            Lu(R.drawable.lu_x, Modifier.size(13.dp), tint = Color.White)
                        } }
                    }
                } else {
                    AssistChip(onClick = { bo.bo(t) }, label = { Text(DinhKem.nhanChip(t, bo.guiAi) + "  ✕", maxLines = 1) })
                }
            }
        }
        if (bo.dang) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
    }
}

/** Xem ảnh toàn màn hình: chụm hai ngón để phóng, kéo để di chuyển; có nút Chia sẻ và Mở bằng app khác. */
@Composable
internal fun XemAnh(api: Api, duong: String, onDong: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loi by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    val anh by produceState<Bitmap?>(null, duong) {
        value = runCatching {
            val f = tepCuocVeMay(context, api, duong)
            file = f
            withContext(Dispatchers.IO) { DinhKem.giaiMaAnh(f.readBytes(), 2048) }
        }.onFailure { loi = it.loiViet("Không tải được ảnh") }.getOrNull()
    }
    var phong by remember { mutableStateOf(1f) }
    var dx by remember { mutableStateOf(0f) }
    var dy by remember { mutableStateOf(0f) }
    Dialog(onDismissRequest = onDong, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val a = anh
            if (a != null) {
                Image(
                    a.asImageBitmap(), duong.substringAfterLast('/'),
                    Modifier.fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                phong = (phong * zoom).coerceIn(1f, 6f)
                                if (phong == 1f) { dx = 0f; dy = 0f } else { dx += pan.x; dy += pan.y }
                            }
                        }
                        .graphicsLayer(scaleX = phong, scaleY = phong, translationX = dx, translationY = dy),
                    contentScale = ContentScale.Fit,
                )
            } else if (loi == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
            loi?.let { Text(it, color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp)) }
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Color(0x99000000)).then(Modifier.statusBarsPadding()).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(DinhKem.tenNgan(duong.substringAfterLast('/'), 22), color = Color.White, modifier = Modifier.weight(1f).padding(start = 8.dp))
                TextButton({ file?.let { f -> runCatching { chiaSeTep(context, f) } } }, enabled = file != null) { Text("Chia sẻ", color = Color.White) }
                TextButton({ file?.let { f -> runCatching { moTepNgoai(context, f) } } }, enabled = file != null) { Text("Mở bằng…", color = Color.White) }
                TextButton(onDong) { Text("Đóng", color = Color.White) }
            }
        }
    }
}

internal fun loaiTep(ten: String) = when (duoi(ten)) {
    "docx", "doc" -> "Word"; "xlsx", "xls", "csv" -> "Bảng tính"; "pptx", "ppt" -> "Trình chiếu"; "pdf" -> "PDF"; "mp4", "mov", "webm" -> "Video"
    "mp3", "m4a", "wav", "ogg" -> "Âm thanh"; "txt", "md", "srt" -> "Văn bản"; "zip" -> "Tệp nén"; else -> "Tệp " + duoi(ten).uppercase(Locale.ROOT)
}

/** Tệp dưới một lượt hội thoại: ảnh hiện ảnh nhỏ (chạm để xem lớn), tệp khác là chip (chạm để mở, kèm nút Chia sẻ). */
@Composable
fun DinhKemHienThi(api: Api, tep: List<String>, nhan: String) {
    if (tep.isEmpty()) return
    val context = LocalContext.current
    var editing by remember { mutableStateOf<File?>(null) }
    var opening by remember { mutableStateOf(false) }
    editing?.let { path ->
        androidx.compose.ui.window.Dialog(onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
            androidx.compose.material3.Surface { DeviceEditor(path) { editing = null } }
        }
    }
    val scope = rememberCoroutineScope()
    var loi by remember { mutableStateOf<String?>(null) }
    var xem by remember { mutableStateOf<String?>(null) }
    xem?.let { XemTep(api, it) { xem = null } }
    val (anhs, khac) = tep.partition { DinhKem.laAnh(it) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(nhan, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (anhs.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            anhs.forEach { d ->
                val anh by produceState<Bitmap?>(null, d) {
                    value = DinhKem.anhNho("srv:$d") ?: runCatching {
                        val f = tepCuocVeMay(context, api, d)
                        withContext(Dispatchers.IO) { DinhKem.giaiMaAnh(f.readBytes(), 512) }
                    }.onFailure { loi = "Không tải được ${d.substringAfterLast('/')}: ${it.loiViet("lỗi")}" }.getOrNull()?.also { DinhKem.nhoAnh("srv:$d", it) }
                }
                Box(
                    Modifier.size(120.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable { xem = d },
                    contentAlignment = Alignment.Center,
                ) {
                    anh?.let { Image(it.asImageBitmap(), d.substringAfterLast('/'), Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        ?: CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
        }
        khac.forEach { d ->
            val name = d.substringAfterLast('/')
            // Chạm vào thẻ là xem ngay như Claude, ChatGPT; Sửa và Chia sẻ là việc phụ.
            androidx.compose.material3.Surface(
                onClick = { loi = null; if (xemDuoc(name)) xem = d else scope.launch { opening = true; runCatching { moTepCuocTroChuyen(context, api, d) }.onFailure { loi = "Không mở được $name. " + it.loiViet("Thử lại nhé.") }; opening = false } },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), enabled = !opening,
            ) {
                Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(name.substringBeforeLast('.').replace('_', ' '), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        Text(loaiTep(name) + (if (xemDuoc(name)) " · chạm để xem" else " · chạm để mở") + (if (com.drtamphuc.aiteam.os.data.LuuVeMay.daLuu(context, d)) " · đã lưu trên máy" else ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (suaDuocTrongPaos(name)) TextButton({
                        loi = null; opening = true
                        scope.launch {
                            runCatching { val f = tepCuocVeMay(context, api, d); if (f.parentFile == localDocs(context)) f else withContext(Dispatchers.IO) { LocalOffice.copy(f, localDocs(context)) } }
                                .onSuccess { editing = it }.onFailure { loi = "Không mở được $name. " + it.loiViet("Thử lại nhé.") }
                            opening = false
                        }
                    }, enabled = !opening) { Text("Sửa") }
                    TextButton({
                        loi = null
                        scope.launch { runCatching { chiaSeTep(context, tepCuocVeMay(context, api, d)) }.onFailure { loi = "Không chia sẻ được $name" } }
                    }) { Text("Chia sẻ") }
                }
            }
        }
        if (opening) Text("Đang mở tệp…", style = MaterialTheme.typography.labelMedium)
        loi?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
internal fun OfficeAttachDialog(name: String, url: String, close: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { confirm = true },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        androidx.compose.material3.Surface {
            Column(Modifier.fillMaxSize().imePadding()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ confirm = true }) { ChuHinh("‹ Đóng") }
                    Text(name, Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                OfficeWeb(url, Modifier.weight(1f))
            }
        }
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Đóng tài liệu?") },
        text = { Text("Hãy kiểm tra tài liệu đã lưu xong trước khi đóng.") },
        confirmButton = { TextButton(close) { Text("Đóng tài liệu") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Tiếp tục sửa") } },
    )
}
