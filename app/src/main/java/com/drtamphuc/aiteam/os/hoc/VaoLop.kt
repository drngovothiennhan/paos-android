package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.drtamphuc.aiteam.os.ngay.HopLich

/** Liên kết lớp trực tuyến theo môn. Lịch thường có sẵn phòng Teams; buổi nào lịch không ghi thì dùng liên kết người học đã dán cho môn đó. */
object VaoLop {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_link_lop", Context.MODE_PRIVATE)
    private fun khoa(mon: String) = mon.trim().lowercase()
    private val HTTPS = Regex("""https://[^\s<>"')\]]+""", RegexOption.IGNORE_CASE)

    /** Phòng Zoom/Meet/Teams trong đoạn dán; không có thì liên kết https đầu tiên. */
    fun locLink(chu: String): String = (HopLich.linkHop(chu) ?: HTTPS.find(chu)?.value?.trimEnd('.', ',', ';')).orEmpty().takeIf { it.startsWith("https://", true) }.orEmpty()

    fun link(c: Context, mon: String): String = prefs(c).getString(khoa(mon), "").orEmpty()
    fun luu(c: Context, mon: String, link: String) = prefs(c).edit().apply { if (link.isBlank()) remove(khoa(mon)) else putString(khoa(mon), link) }.apply()

    fun intent(c: Context, mon: String, san: String = ""): Intent? = (san.ifBlank { link(c, mon) }.takeIf { it.isNotBlank() }?.let { Intent(Intent.ACTION_VIEW, Uri.parse(it)) }
        ?: c.packageManager.getLaunchIntentForPackage(OneUni.GOI))?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun mo(c: Context, mon: String, san: String = ""): Boolean = intent(c, mon, san)?.let { y -> runCatching { c.startActivity(y) }.isSuccess } ?: false
}
