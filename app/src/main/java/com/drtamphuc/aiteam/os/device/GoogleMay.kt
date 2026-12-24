package com.drtamphuc.aiteam.os.device

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract

/**
 * Tiện ích Google dùng qua tài khoản Google đã đăng nhập trên điện thoại: không cần khóa API, không qua máy chủ PAOS.
 * PAOS chỉ mở ứng dụng của Google hoặc đọc lịch trên máy; gửi thư, sửa tệp do người dùng tự làm trong app của Google.
 */
object GoogleMay {
    class UngDung(val ten: String, val goi: String, val moTa: String)

    val UNG_DUNG = listOf(
        UngDung("Lịch Google", "com.google.android.calendar", "Xem, thêm lịch hẹn"),
        UngDung("Gmail", "com.google.android.gm", "Đọc và soạn thư"),
        UngDung("Google Drive", "com.google.android.apps.docs", "Tệp lưu trên mạng"),
        UngDung("Tài liệu", "com.google.android.apps.docs.editors.docs", "Soạn văn bản"),
        UngDung("Trang tính", "com.google.android.apps.docs.editors.sheets", "Bảng tính"),
        UngDung("Keep", "com.google.android.keep", "Ghi chú Google"),
        UngDung("Ảnh", "com.google.android.apps.photos", "Ảnh và video"),
        UngDung("Bản đồ", "com.google.android.apps.maps", "Đường đi, địa điểm"),
    )

    fun daCai(c: Context, goi: String) = c.packageManager.getLaunchIntentForPackage(goi) != null

    /** Mở ứng dụng nếu đã cài; chưa cài thì mở trang của nó trên Cửa hàng Play. */
    fun mo(c: Context, goi: String) {
        val i = c.packageManager.getLaunchIntentForPackage(goi)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$goi"))
        runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Mở màn thêm sự kiện của ứng dụng lịch (người dùng tự bấm Lưu). */
    fun themSuKien(c: Context, tieu: String = "") {
        val i = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply { if (tieu.isNotBlank()) putExtra(CalendarContract.Events.TITLE, tieu) }
        runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { mo(c, "com.google.android.calendar") }
    }

    /** Mở một tệp người dùng vừa chọn (trên máy hoặc Google Drive) bằng ứng dụng phù hợp đã cài. */
    fun moTep(c: Context, uri: Uri) {
        val loai = c.contentResolver.getType(uri) ?: "*/*"
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, loai).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { c.startActivity(Intent.createChooser(i, "Mở bằng").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
