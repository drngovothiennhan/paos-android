package com.drtamphuc.aiteam.os.ngay

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.drtamphuc.aiteam.os.ui.DinhKem
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Không gian: ảnh chụp màn hình, ảnh lưu từ mạng, đoạn chữ hay liên kết người dùng đưa vào PAOS.
 * Chữ trong ảnh đọc ngay trên máy (ML Kit), không gửi đi đâu. Chia sẻ vào PAOS thì không cần quyền nào.
 */
object KhongGian {
    /** [app]: app nguồn. [link]: trang gốc. [ghiChu]: người dùng tự ghi thêm. [the]: thẻ PAOS lập sau khi đọc cả chữ lẫn hình. */
    data class Muc(val id: String, val luc: Long, val chu: String, val anh: String = "", val goc: String = "", val daDoc: Boolean = false,
        val app: String = "", val link: String = "", val ghiChu: String = "", val the: TheNho? = null, val bo: String = "") {
        val ngay: LocalDate get() = Instant.ofEpochMilli(luc).atZone(ZoneId.systemDefault()).toLocalDate()
        val tieu: String get() = the?.tieu?.takeIf { it.isNotBlank() } ?: if (anh.isNotBlank() && !daDoc) "Đang đọc ảnh…" else tieuDe(chu)
        val noi get() = app == NOI
        /** Phần chính, không kể thân bài báo đọc thêm từ liên kết: ngày, tiền, việc chỉ tìm ở đây. */
        val chinh: String get() = chu.substringBefore(BAI)
        /** Ngày trên biên lai là ngày đã trả tiền, không phải hẹn. */
        fun hen(nay: LocalDate): LocalDate? {
            val d = hanSapToi(chinh, nay) ?: return null; val g = gon(chinh)
            if (the?.loai == "Giao dịch" || TRA_TIEN.containsMatchIn(g)) return null
            // Ngày trùng ngày lưu thường là ngày đăng tin, ngày chụp: chỉ coi là hẹn khi có chữ nói về hẹn.
            return d.takeIf { it != ngay || CO_HEN.containsMatchIn(g) }
        }
        fun loaiMuc(nay: LocalDate) = if (hen(nay) != null) "Có ngày hẹn" else the?.loai?.takeIf { it.isNotBlank() } ?: loai(chinh, null)
        /** Chỉ cộng khi thẻ là giao dịch. */
        val tien: Long? get() = if (the?.loai == "Giao dịch") Tien.chinh(chinh) ?: the.chiTiet.firstNotNullOfOrNull { (k, v) -> if (gon(k).contains("tien") || gon(k).contains("tong")) Tien.chinh(v) else null } else null
        val laThu get() = Tien.laThu(chinh)
    }

    /** Ngăn giữa phần chính và thân bài đọc từ liên kết. */
    const val BAI = "\n\nNội dung bài:\n"

    /** Mục thuộc bộ khi người dùng xếp vào, hoặc nội dung có đủ các chữ trong tên bộ ("Dược liệu" tự gom mọi thứ về dược liệu). */
    fun thuocBo(m: Muc, ten: String): Boolean {
        if (m.bo.isNotBlank()) return m.bo.equals(ten, true)
        val tu = gon(ten).split(Regex("[^a-z0-9]+")).filter { it.length > 1 }; if (tu.isEmpty()) return false
        return Regex("(?<![a-z0-9])" + tu.joinToString("[^a-z0-9]+") + "(?![a-z0-9])").containsMatchIn(gon("${m.chu} ${m.ghiChu} ${m.the?.chuTim.orEmpty()}"))
    }
    private fun soBo(c: Context) = c.applicationContext.getSharedPreferences("paos_khong_gian", Context.MODE_PRIVATE)
    fun boTuDat(c: Context): List<String> = runCatching { JSONArray(soBo(c).getString("bo", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
    fun themBo(c: Context, ten: String): String? {
        val t = ten.trim().replace(Regex("\\s+"), " ").take(40); val co = boTuDat(c)
        if (gon(t).count(Char::isLetterOrDigit) < 2) return null
        co.firstOrNull { it.equals(t, true) }?.let { return it }
        soBo(c).edit().putString("bo", JSONArray(co + t).toString()).apply(); return t
    }
    /** Bỏ bộ, các mục trong bộ vẫn còn. */
    fun boBo(c: Context, ten: String) { soBo(c).edit().putString("bo", JSONArray(boTuDat(c).filter { it != ten }).toString()).apply(); sua(c) { ds -> ds.map { if (it.bo == ten) it.copy(bo = "") else it } } }

    const val NOI = "Giọng nói"; const val DAN = "Lời dặn"; const val CHUA_CHU = "Ảnh chưa có chữ"
    fun gon(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')

    private val RAC = Regex("""^[\d\s:.,%+\-/|•()]*$|^(?:\d{1,2}:\d{2}\b.{0,12}|lte|5g|4g|wifi)$""", RegexOption.IGNORE_CASE)

    /** Dòng đầu có nghĩa: bỏ giờ, pin, sóng ở mép trên ảnh chụp. */
    fun tieuDe(chu: String): String = chu.lineSequence().map { it.trim() }
        .firstOrNull { it.length >= 6 && !RAC.matches(it) && it.count(Char::isLetter) * 2 >= it.length }?.take(70) ?: CHUA_CHU

    private val TRA_TIEN = Regex("chuyen (khoan|tien) thanh cong|giao dich thanh cong|thanh toan thanh cong|bien lai|so du|ma giao dich")
    private val CO_HEN = Regex("\\b(han|hen|nop|hop|thi|lich|truoc ngay|den ngay|bat dau|khai mac|dien ra|tham du|tai kham|hoc|luc \\d|\\d{1,2}h\\d{0,2})\\b")
    private val NGAY = Regex("""(?<![\d/.])(\d{1,2})/(\d{1,2})(?:/(\d{4}))?(?![\d/])""")

    /** Ngày sắp tới gần nhất ghi trong nội dung (hạn nộp, lịch hẹn), trong 120 ngày. */
    fun hanSapToi(chu: String, nay: LocalDate): LocalDate? = NGAY.findAll(chu).mapNotNull { m ->
        val (d, t, n) = m.destructured
        val ngay = runCatching { LocalDate.of(n.toIntOrNull() ?: nay.year, t.toInt(), d.toInt()) }.getOrNull() ?: return@mapNotNull null
        // Không ghi năm mà đã qua lâu thì là năm sau (12 → 1).
        if (n.isEmpty() && ngay.isBefore(nay.minusDays(180))) ngay.plusYears(1) else ngay
    }.filter { !it.isBefore(nay) && !it.isAfter(nay.plusDays(120)) }.minOrNull()

    fun loai(chu: String, nay: LocalDate?): String {
        val g = gon(chu)
        fun co(r: String) = Regex("\\b($r)\\b").containsMatchIn(g)
        return when {
            nay != null && hanSapToi(chu, nay) != null -> "Có ngày hẹn"
            co("bai giang|giao trinh|on thi|de thi|hoc phan|trieu chung|chan doan|phap tri|bai thuoc|huyet|sinh vien") -> "Học tập"
            co("gia|giam|sale|mua ngay|vnd|dat hang|freeship") -> "Mua sắm"
            co("https?") || g.contains("www.") -> "Liên kết"
            else -> "Ghi nhận"
        }
    }

    fun tim(ds: List<Muc>, q: String): List<Muc> {
        val tu = gon(q).split(Regex("\\s+")).filter { it.isNotBlank() }
        return if (tu.isEmpty()) ds else ds.filter { m -> gon(m.chu + " " + m.ghiChu + " " + m.app + " " + m.the?.chuTim.orEmpty()).let { g -> tu.all { it in g } } }
    }

    /** Việc có ngày hẹn trong những gì đã lưu, gần nhất trước. */
    fun sapToi(ds: List<Muc>, nay: LocalDate): List<Pair<LocalDate, Muc>> =
        ds.mapNotNull { m -> m.hen(nay)?.let { it to m } }.sortedBy { it.first }.distinctBy { (d, m) -> d to m.tieu } // cùng một tin lưu nhiều lần chỉ nhắc một dòng

    // ── Lưu trên máy ──
    fun thuMuc(c: Context) = File(c.filesDir, "khong-gian").apply { mkdirs() }
    private fun so(c: Context) = File(thuMuc(c), "so.json")

    /** Ảnh chưa đọc chữ: lần trước app bị đóng giữa chừng thì lần sau đọc tiếp. */
    fun chuaDoc(ds: List<Muc>) = ds.filter { it.anh.isNotBlank() && !it.daDoc && it.chu.isBlank() }

    /** null: sổ có đó nhưng không đọc được (hỏng), khác với chưa có sổ. */
    internal fun docSo(f: File): List<Muc>? = if (!f.exists()) emptyList() else runCatching {
        val a = JSONArray(f.readText())
        (0 until a.length()).map { a.getJSONObject(it) }.map { Muc(it.getString("id"), it.getLong("luc"), it.optString("chu"), it.optString("anh"), it.optString("goc"), it.optBoolean("daDoc"),
            it.optString("app"), it.optString("link"), it.optString("ghiChu"), TheNho.doc(it.optJSONObject("the")), it.optString("bo")) }
    }.getOrNull()

    /** Ghi sổ rồi mới xoá ảnh của mục vừa bỏ. Ghi không được thì ném lỗi, không xoá gì. Sổ hỏng được cất riêng, ảnh cũ giữ nguyên. */
    internal fun ghiSo(thu: File, ds: List<Muc>) {
        val f = File(thu, "so.json")
        val cu = docSo(f)
        if (cu == null) f.copyTo(File(thu, "so.hong-${System.currentTimeMillis()}.json"), overwrite = true)
        val tam = File(thu, "so.tam")
        tam.writeText(JSONArray().apply { ds.forEach { put(JSONObject().put("id", it.id).put("luc", it.luc).put("chu", it.chu).put("anh", it.anh).put("goc", it.goc).put("daDoc", it.daDoc).put("app", it.app).put("link", it.link).put("ghiChu", it.ghiChu).put("bo", it.bo).put("the", it.the?.json())) } }.toString())
        Files.move(tam.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        val con = ds.map { it.anh }.toSet()
        cu.orEmpty().map { it.anh }.filter { it.isNotBlank() && it !in con }.forEach { File(thu, it).delete() }
    }

    @Synchronized fun doc(c: Context): List<Muc> = docSo(so(c)).orEmpty()

    /** Tăng sau mỗi lần sổ đổi, để màn đang mở tự hiện mục mới (chia sẻ từ app khác, chụp màn hình). */
    val doi = kotlinx.coroutines.flow.MutableStateFlow(0)

    @Synchronized internal fun sua(c: Context, f: (List<Muc>) -> List<Muc>) {
        ghiSo(thuMuc(c), f(doc(c)).sortedByDescending { it.luc }.take(500)); doi.value++
    }

    fun xoa(c: Context, id: String) = sua(c) { ds -> ds.filterNot { it.id == id } }

    fun suaMuc(c: Context, id: String, f: (Muc) -> Muc) = sua(c) { ds -> ds.map { if (it.id == id) f(it) else it } }
    fun lay(c: Context, id: String) = doc(c).firstOrNull { it.id == id }

    /** Chữ hoặc liên kết được chia sẻ sang; trùng nội dung thì chỉ giữ một. Trả mã mục. */
    fun themChu(c: Context, chu: String, app: String = ""): String? {
        val t = chu.trim().take(8000)
        if (t.isEmpty()) return null
        val moi = Muc(UUID.randomUUID().toString(), System.currentTimeMillis(), t, app = app, link = Regex("https?://\\S+").find(t)?.value?.trimEnd('.', ',', ')').orEmpty())
        var id = moi.id
        // Lưu lại đúng trang đã có: đưa mục cũ lên đầu, không đẻ thêm bản sao. Có ghi thêm lời khác thì vẫn là mục mới.
        val loi = t.replace(moi.link, "").trim()
        sua(c) { ds -> ds.firstOrNull { it.chu == t || (moi.link.isNotEmpty() && it.link == moi.link && (loi.isEmpty() || loi in it.chu)) }
            ?.let { cu -> id = cu.id; listOf(cu.copy(luc = moi.luc)) + (ds - cu) } ?: (listOf(moi) + ds) }
        return id
    }

    /** Tên app đã chụp, suy từ tên tệp ảnh. */
    private fun appTuTen(c: Context, ten: String): String = runCatching {
        val pm = c.packageManager
        val goi = pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0).map { it.activityInfo.packageName }.distinct()
        NguonAnh.goi(ten, goi)?.let { pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString() }
    }.getOrNull().orEmpty()

    /** Chép ảnh vào máy (gọi khi còn quyền đọc của lượt chia sẻ). Trả mã mục, null nếu không đọc được. */
    fun chepAnh(c: Context, uri: Uri, goc: String = ""): String? = runCatching {
        val r = c.contentResolver
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        o.inSampleSize = DinhKem.tinhSampleSize(o.outWidth, o.outHeight, 1800)
        o.inJustDecodeBounds = false
        val anh = requireNotNull(r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) })
        val id = UUID.randomUUID().toString()
        val tep = File(thuMuc(c), "$id.jpg")
        try {
            tep.outputStream().use { check(anh.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it)) }
            val app = appTuTen(c, goc)
            sua(c) { it + Muc(id, System.currentTimeMillis(), "", "$id.jpg", goc, app = app) }
        } catch (e: Exception) { tep.delete(); throw e } finally { anh.recycle() }
        id
    }.getOrNull()

    /** Lưu ảnh màn hình vừa chụp bằng phím tắt. */
    fun themAnh(c: Context, jpeg: ByteArray): String? = runCatching {
        val id = UUID.randomUUID().toString()
        val tep = File(thuMuc(c), "$id.jpg")
        try { tep.writeBytes(jpeg); sua(c) { it + Muc(id, System.currentTimeMillis(), "", "$id.jpg", "Phím tắt") } } catch (e: Exception) { tep.delete(); throw e }
        id
    }.getOrNull()

    /** Đọc chữ trong ảnh. Gọi ở luồng nền. */
    fun docChu(c: Context, id: String) {
        val m = doc(c).firstOrNull { it.id == id && it.anh.isNotBlank() } ?: return
        val anh = BitmapFactory.decodeFile(File(thuMuc(c), m.anh).path) ?: return
        val may = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val chu = com.google.android.gms.tasks.Tasks.await(may.process(InputImage.fromBitmap(anh, 0))).text
            sua(c) { ds -> ds.map { if (it.id == id) it.copy(chu = chu.take(8000), daDoc = true) else it } }
        } catch (_: Exception) {
        } finally { may.close(); anh.recycle() }
    }

    /** Đọc nốt ảnh còn dang dở. Gọi ở luồng nền; khoá riêng để hai nơi gọi không đọc trùng. */
    private val khoaDoc = Any()
    fun docConLai(c: Context) = synchronized(khoaDoc) {
        chuaDoc(doc(c)).take(20).forEach { HieuAnh.docHet(c, it.id) }
        doc(c).filter { it.the == null }.take(30).forEach { HieuAnh.lapThe(c, it.id) }
    }

    // ── Ảnh chụp màn hình và ảnh tải về trong ngày: chỉ xem khi người dùng đã cho quyền Ảnh ──
    fun coQuyenAnh(c: Context) = c.checkSelfPermission(
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** Tên tệp ảnh chụp màn hình của các hãng máy. */
    fun laAnhChup(ten: String) = gon(ten).let { "screenshot" in it || "screen_shot" in it || "anh chup man hinh" in it }

    /** Ảnh chụp màn hình / tải về hôm nay chưa có trong Không gian. */
    fun anhMoi(c: Context, nay: LocalDate = LocalDate.now()): List<Pair<Uri, String>> {
        if (!coQuyenAnh(c)) return emptyList()
        val daCo = doc(c).map { it.goc }.toSet()
        val tu = nay.atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
        val cot = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATA)
        return runCatching {
            c.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cot, "${MediaStore.Images.Media.DATE_ADDED}>=?", arrayOf(tu.toString()), "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { q ->
                buildList {
                    while (q.moveToNext() && size < 30) {
                        val ten = q.getString(1) ?: continue
                        val duong = gon(q.getString(2).orEmpty())
                        if (ten !in daCo && ("screenshot" in duong || "/download" in duong))
                            add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, q.getLong(0)) to ten)
                    }
                }
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }
}
