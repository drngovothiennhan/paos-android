package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.security.MessageDigest

/** Bản làm việc riêng. Không giữ quyền đọc dài hạn, đường dẫn, URI hoặc tài khoản của người chọn. */
internal object TepDaChon {
    private fun so(ctx: Context) = ctx.getSharedPreferences("paos_nguon_van_phong", Context.MODE_PRIVATE)
    private fun ma(uri: Uri): String {
        require(uri.scheme == "content" && !uri.authority.isNullOrBlank()) { "Cần chọn tệp qua bộ chọn Android" }
        val bytes = MessageDigest.getInstance("SHA-256").digest(uri.toString().toByteArray())
        return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    }

    private fun tuDrive(uri: Uri) = uri.authority == "com.google.android.apps.docs.storage"
    fun nhan(ctx: Context, name: String): String = when (so(ctx).getString(name, null)?.substringBefore(':')) {
        "drive" -> "Trên thiết bị · Bản riêng từ Google Drive"
        "chon" -> "Trên thiết bị · Bản riêng từ tệp đã chọn"
        "chu" -> "Trên thiết bị · Bản riêng từ máy chủ PAOS"
        else -> "Trên thiết bị"
    }

    fun tuMayChu(ctx: Context, file: File) = so(ctx).edit().putString(file.name, "chu:").apply()
    fun boNhan(ctx: Context, name: String) = so(ctx).edit().remove(name).apply()

    data class BanNhap(val file: File, val daCoBan: Boolean)
    fun nhap(ctx: Context, uri: Uri): BanNhap {
        val id = ma(uri)
        val cr = ctx.contentResolver
        val type = cr.getType(uri)
        require(type?.startsWith("application/vnd.google-apps.") != true) {
            "Đây là tệp Google gốc. Hãy chọn bản xuất Word, Excel, PowerPoint hoặc PDF."
        }
        var name: String? = null
        var size: Long? = null
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 && !c.isNull(it) }?.let { name = c.getString(it) }
                c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { size = c.getLong(it) }
            }
        }
        val ext = listOf("docx","xlsx","pptx","pdf","txt").firstOrNull { mime(it) == type }
        val base = name ?: "tai-lieu-" + System.currentTimeMillis()
        val full = if (ext != null && '.' !in base) "$base.$ext" else base
        val dir = localDocs(ctx)
        val source = (if (tuDrive(uri)) "drive:" else "chon:") + id
        val f = LocalOffice.importCopy(dir, full, size) {
            cr.openInputStream(uri) ?: error("Không đọc được tệp đã chọn")
        }
        val prefs = so(ctx)
        val existing = prefs.all.any { (key, value) -> value == source && key != f.name && File(dir, key).isFile }
        prefs.edit().putString(f.name, source).apply()
        return BanNhap(f, existing)
    }

    fun chonNoiLuu(name: String) = Intent(Intent.ACTION_CREATE_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE).setType(mime(name)).putExtra(Intent.EXTRA_TITLE, name)

    /** Chỉ gọi sau khi người dùng chọn nơi tạo bản sao. Không giữ URI để tự ghi về sau. */
    fun xuat(ctx: Context, name: String, uri: Uri, modified: Long, length: Long) {
        val id = ma(uri)
        val file = File(localDocs(ctx), name)
        require(file.name == name && file.isFile && !name.startsWith(".paos-")) { "Không còn bản đã chọn" }
        fun conNguyen() = file.lastModified() == modified && file.length() == length
        check(conNguyen()) { "Tệp đã thay đổi. Chọn lại bản cần lưu." }
        check(so(ctx).all.values.none { it == "drive:$id" || it == "chon:$id" }) {
            "Đây là tệp nguồn. Hãy chọn tên mới để lưu bản sao."
        }
        val cr = ctx.contentResolver
        cr.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            val col = c.getColumnIndex(OpenableColumns.SIZE)
            if (col >= 0 && c.moveToFirst() && !c.isNull(col)) {
                check(c.getLong(col) <= 0) { "Tệp đích đã có nội dung. Hãy tạo tệp mới." }
            }
        }
        val sent = file.inputStream().use { input ->
            val out = cr.openOutputStream(uri, "w") ?: error("Không ghi được bản sao")
            out.use { input.copyTo(it) }
        }
        check(sent == length && conNguyen()) { "Tệp thay đổi khi đang lưu. Hãy kiểm tra lại bản sao." }
    }
}
