package com.drtamphuc.aiteam.os.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lịch trên điện thoại (lịch Google của tài khoản đã đăng nhập máy, Samsung, Outlook…), đọc qua CalendarContract:
 * không cần khóa API hay máy chủ. Chỉ đọc, cần quyền READ_CALENDAR người dùng tự cấp.
 */
object LichMay {
    data class SuKien(val batDau: Long, val ketThuc: Long, val tieu: String, val caNgay: Boolean, val noi: String, val moTa: String = "")
    data class Lich(val id: Long, val ten: String, val taiKhoan: String)

    fun coQuyen(c: Context) = c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private const val CHON_LICH = "lich_id"
    private fun prefs(c: Context) = c.getSharedPreferences("paos_lich_tren_may", Context.MODE_PRIVATE)

    fun lichDaChon(c: Context): Long? = prefs(c).getLong(CHON_LICH, -1L).takeIf { it >= 0L }

    fun chonLich(c: Context, id: Long?) {
        val edit = prefs(c).edit()
        if (id == null) edit.remove(CHON_LICH) else edit.putLong(CHON_LICH, id)
        edit.apply()
    }

    fun danhSachLich(c: Context): List<Lich>? {
        if (!coQuyen(c)) return null
        val projection = arrayOf(CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.ACCOUNT_NAME)
        return runCatching {
            c.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI, projection,
                CalendarContract.Calendars.VISIBLE + " = ?", arrayOf("1"),
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " ASC",
            )?.use { cur ->
                buildList {
                    while (cur.moveToNext()) add(Lich(cur.getLong(0), cur.getString(1).orEmpty().ifBlank {
                        "Lịch"
                    }, cur.getString(2).orEmpty()))
                }
            }
        }.getOrNull()
    }

    /** Cùng giờ, cùng tên, cùng phòng là một buổi (đồng bộ lịch trường nhiều lần hay sinh bản sao). */
    fun gop(ds: List<SuKien>): List<SuKien> = ds.distinctBy { listOf(it.batDau, it.ketThuc, it.tieu.trim().lowercase(), it.noi.trim().lowercase()) }

    /** Lịch máy và thời khoá biểu trong ngày [ngay]. Chưa cấp quyền lịch thì vẫn có thời khoá biểu. */
    fun trongNgay(c: Context, ngay: LocalDate = LocalDate.now()): List<SuKien> =
        gop(com.drtamphuc.aiteam.os.hoc.LichGoogle.boTrung(trongKhoang(c, ngay, ngay.plusDays(1), lichDaChon(c), 50), com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(c).suKien(ngay, link = { com.drtamphuc.aiteam.os.hoc.VaoLop.link(c, it) })).sortedBy { it.batDau })

    /** Sự kiện từ [tuNgay] đến trước [denNgay]; [idDaChon] null là mọi lịch đang hiện trên máy. */
    internal fun trongKhoang(c: Context, tuNgay: LocalDate, denNgay: LocalDate, idDaChon: Long?, toiDa: Int = 1000): List<SuKien> {
        val ids = danhSachLich(c).orEmpty().filter { idDaChon == null || it.id == idDaChon }
        if (ids.isEmpty()) return emptyList()
        val z = ZoneId.systemDefault()
        val tu = tuNgay.atStartOfDay(z).toInstant().toEpochMilli()
        val den = denNgay.atStartOfDay(z).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, tu); android.content.ContentUris.appendId(it, den)
        }.build()
        val cot = arrayOf(CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.DESCRIPTION)
        val placeholders = ids.joinToString(",") { "?" }
        return runCatching {
            c.contentResolver.query(
                uri, cot, "calendar_id IN ($placeholders) AND (" + CalendarContract.Instances.STATUS + " IS NULL OR " + CalendarContract.Instances.STATUS + " != " + CalendarContract.Events.STATUS_CANCELED + ")", ids.map { it.id.toString() }.toTypedArray(),
                CalendarContract.Instances.BEGIN + " ASC",
            )?.use { cur ->
                buildList {
                    while (cur.moveToNext() && size < toiDa) add(SuKien(cur.getLong(0), cur.getLong(1), cur.getString(2).orEmpty().ifBlank { "(Không tiêu đề)" },
                        cur.getInt(3) == 1, cur.getString(4).orEmpty().takeUnless { it.trim().startsWith("Chưa có địa điểm", true) }.orEmpty(), cur.getString(5).orEmpty().take(2000)))
                }
            }.orEmpty()
        }.onFailure { android.util.Log.w("LichMay", "Đọc lịch lỗi", it) }.map(::gop).getOrDefault(emptyList())
    }

    /** Mấy dòng ngắn cho AI trên máy: "08:00–09:00 Họp khoa (Phòng B2)". */
    fun tomTat(c: Context, ngay: LocalDate = LocalDate.now()): String = trongNgay(c, ngay).joinToString("\n") { e ->
        val gio = if (e.caNgay) "Cả ngày" else {
            val f = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
            val z = ZoneId.systemDefault()
            java.time.Instant.ofEpochMilli(e.batDau).atZone(z).format(f) + "–" + java.time.Instant.ofEpochMilli(e.ketThuc).atZone(z).format(f)
        }
        "- $gio ${e.tieu}" + if (e.noi.isNotBlank()) " (${e.noi})" else ""
    }
}
