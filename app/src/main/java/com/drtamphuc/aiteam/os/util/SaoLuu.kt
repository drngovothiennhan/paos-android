package com.drtamphuc.aiteam.os.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.drtamphuc.aiteam.os.data.OsDb
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Sao lưu dữ liệu của người dùng ra một thư mục NGOÀI app (người dùng tự chọn), nên gỡ app vẫn còn;
 * cài lại, chọn đúng thư mục đó là dùng tiếp. Gồm: ghi chú, việc, cuộc họp, PDF, bản ghi âm, tri thức tự nạp, giao diện.
 * Không gồm khóa API và phiên đăng nhập (nhập lại sau khi cài), cũng không gồm gói mô hình AI (tải lại được).
 *
 * Dữ liệu nhỏ nén chung một tệp, ghi đè mỗi lần. Bản ghi âm lớn nên chép từng tệp, tệp đã có thì bỏ qua.
 */
object SaoLuu {
    const val TEP = "PAOS-du-lieu.zip"
    private const val AM = "ghiam-"
    private val THU_MUC = listOf("lesson", "kynang", "paos")
    private val PREFS = listOf("buoi_hoc", "buoi_hoc_ui", "giao_dien", "trang_chu", "paos_launcher", "cu_chi", "paos_tro_ly", "robot_mat")

    /** Nơi chứa bản sao lưu: thư mục người dùng chọn (hoặc thư mục thường khi kiểm thử). */
    interface Kho {
        /** Tên tệp → kích thước. */
        fun ds(): Map<String, Long>
        fun ghi(ten: String, viet: (OutputStream) -> Unit)
        fun doc(ten: String): InputStream?
    }

    class KhoThuMuc(private val d: File) : Kho {
        override fun ds() = d.listFiles().orEmpty().filter { it.isFile }.associate { it.name to it.length() }
        override fun ghi(ten: String, viet: (OutputStream) -> Unit) {
            d.mkdirs()
            val tam = File(d, "$ten.tmp")
            tam.outputStream().use(viet)
            File(d, ten).delete(); check(tam.renameTo(File(d, ten))) { "Không ghi được $ten" }
        }
        override fun doc(ten: String) = File(d, ten).takeIf { it.isFile }?.inputStream()
    }

    /** Thư mục chọn qua trình chọn tệp của Android (quyền được giữ lại cho các lần sau). */
    class KhoTaiLieu(private val c: Context, private val cay: Uri) : Kho {
        private fun con(): Map<String, Pair<Uri, Long>> {
            val goc = DocumentsContract.getTreeDocumentId(cay)
            val ds = DocumentsContract.buildChildDocumentsUriUsingTree(cay, goc)
            val kq = linkedMapOf<String, Pair<Uri, Long>>()
            c.contentResolver.query(ds, arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_SIZE,
            ), null, null, null)?.use { q ->
                while (q.moveToNext()) kq[q.getString(1)] = DocumentsContract.buildDocumentUriUsingTree(cay, q.getString(0)) to q.getLong(2)
            }
            return kq
        }
        override fun ds() = con().mapValues { it.value.second }
        override fun ghi(ten: String, viet: (OutputStream) -> Unit) {
            // Ghi ra tệp tạm trước rồi mới thay, để mất điện giữa chừng không hỏng bản cũ.
            val goc = DocumentsContract.buildDocumentUriUsingTree(cay, DocumentsContract.getTreeDocumentId(cay))
            con()["$ten.tmp"]?.let { DocumentsContract.deleteDocument(c.contentResolver, it.first) }
            val tam = DocumentsContract.createDocument(c.contentResolver, goc, "application/octet-stream", "$ten.tmp")
                ?: error("Không tạo được tệp trong thư mục sao lưu")
            c.contentResolver.openOutputStream(tam)?.use(viet) ?: error("Không ghi được thư mục sao lưu")
            con()[ten]?.let { DocumentsContract.deleteDocument(c.contentResolver, it.first) }
            DocumentsContract.renameDocument(c.contentResolver, tam, ten)
        }
        override fun doc(ten: String): InputStream? = (con()[ten] ?: con()["$ten.tmp"])?.let { c.contentResolver.openInputStream(it.first) }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("sao_luu", Context.MODE_PRIVATE)
    private fun duLieu(c: Context) = c.filesDir.parentFile!!
    private fun prefsDir(c: Context) = File(duLieu(c), "shared_prefs")

    fun thuMuc(c: Context): Uri? = prefs(c).getString("cay", null)?.let(Uri::parse)
    fun lanCuoi(c: Context): Long = prefs(c).getLong("luc", 0)

    fun chonThuMuc(c: Context, cay: Uri) {
        c.contentResolver.takePersistableUriPermission(cay, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs(c).edit().putString("cay", cay.toString()).apply()
    }

    fun coDuLieu(k: Kho): Boolean = k.ds().keys.any { it == TEP || it == "$TEP.tmp" }

    /** Sao lưu vào thư mục đã chọn (nếu có). Không làm gì khi chưa chọn. */
    @Synchronized
    fun tuDong(c: Context): Boolean {
        val cay = thuMuc(c) ?: return false
        luu(c, KhoTaiLieu(c.applicationContext, cay))
        return true
    }

    /** Trả về số tệp đã đưa vào bản sao lưu. */
    @Synchronized
    fun luu(c: Context, k: Kho): Int {
        // Đẩy phần còn nằm trong nhật ký vào tệp cơ sở dữ liệu trước khi chép.
        runCatching { OsDb.get(c).openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() } }
        var so = 0
        k.ghi(TEP) { ra ->
            ZipOutputStream(ra.buffered()).use { z ->
                fun them(ten: String, f: File) {
                    if (!f.isFile) return
                    z.putNextEntry(ZipEntry(ten)); f.inputStream().use { it.copyTo(z) }; z.closeEntry(); so++
                }
                c.getDatabasePath("personalaios.db").let { db -> listOf("", "-wal").forEach { s -> them("db/${db.name}$s", File(db.path + s)) } }
                THU_MUC.forEach { d ->
                    val goc = File(c.filesDir, d)
                    goc.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { them("files/$d/" + it.relativeTo(goc).invariantSeparatorsPath, it) }
                }
                PREFS.forEach { them("prefs/$it.xml", File(prefsDir(c), "$it.xml")) }
            }
        }
        val co = k.ds()
        File(c.filesDir, "recordings").listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".m4a") }.forEach { f ->
            if (co[AM + f.name] != f.length()) k.ghi(AM + f.name) { o -> f.inputStream().use { it.copyTo(o) } }
            so++
        }
        prefs(c).edit().putLong("luc", System.currentTimeMillis()).apply()
        return so
    }

    /** Khôi phục đè lên dữ liệu hiện có. Sau khi gọi phải mở lại app. */
    @Synchronized
    fun khoiPhuc(c: Context, k: Kho): Int {
        val vao = k.doc(TEP) ?: error("Thư mục này không có bản sao lưu PAOS")
        OsDb.reset()
        val db = c.getDatabasePath("personalaios.db")
        var so = 0
        ZipInputStream(vao.buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val (goc, con) = when {
                    e.name.startsWith("db/") -> db.parentFile!! to e.name.removePrefix("db/")
                    e.name.startsWith("files/") -> c.filesDir to e.name.removePrefix("files/")
                    e.name.startsWith("prefs/") -> prefsDir(c) to e.name.removePrefix("prefs/")
                    else -> continue
                }
                val f = File(goc, con)
                // Tên tệp trong bản sao lưu không được trỏ ra ngoài thư mục của app.
                if (e.isDirectory || !f.canonicalPath.startsWith(goc.canonicalPath + File.separator)) continue
                if (e.name == "db/${db.name}") listOf("-wal", "-shm").forEach { File(db.path + it).delete() }
                f.parentFile?.mkdirs()
                f.outputStream().use { z.copyTo(it) }; so++
            }
        }
        val am = File(c.filesDir, "recordings").apply { mkdirs() }
        k.ds().keys.filter { it.startsWith(AM) && it.endsWith(".m4a") }.forEach { ten ->
            val f = File(am, ten.removePrefix(AM))
            if (f.canonicalPath.startsWith(am.canonicalPath + File.separator)) k.doc(ten)?.use { i -> f.outputStream().use { i.copyTo(it) }; so++ }
        }
        return so
    }
}
