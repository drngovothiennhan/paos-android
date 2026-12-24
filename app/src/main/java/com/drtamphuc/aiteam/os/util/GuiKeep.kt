package com.drtamphuc.aiteam.os.util

import android.content.Context
import android.content.Intent

/**
 * Gửi ghi chú sang Google Keep (hoặc app ghi chú khác) bằng Chia sẻ của Android. Keep không có cổng đồng bộ hai chiều cho
 * tài khoản Gmail thường, nên đây là đường gửi một chiều đáng tin cậy; ghi chú chép lại từ Keep thì dùng Chia sẻ → PAOS.
 */
object GuiKeep {
    const val GOI_KEEP = "com.google.android.keep"

    /** Chữ thuần cho Keep: bỏ dấu đề mục và in đậm của Markdown, giữ gạch đầu dòng và dòng trống. */
    fun chuThuan(md: String): String = md.lineSequence().joinToString("\n") { d ->
        d.replace(Regex("^\\s{0,3}#{1,6}\\s*"), "").replace("**", "").replace(Regex("(?<!\\w)_(.+?)_(?!\\w)"), "$1").trimEnd()
    }.replace(Regex("\n{3,}"), "\n\n").trim()

    fun tieuDeNgan(tieuDe: String, noiDung: String): String =
        tieuDe.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ").trim().ifBlank { chuThuan(noiDung).lineSequence().firstOrNull().orEmpty().take(60) }

    fun mo(c: Context, tieuDe: String, noiDung: String): Boolean {
        val chu = chuThuan(noiDung)
        if (chu.isBlank()) return false
        val gui = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, tieuDeNgan(tieuDe, noiDung)).putExtra(Intent.EXTRA_TEXT, chu).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val coKeep = runCatching { c.packageManager.getPackageInfo(GOI_KEEP, 0); true }.getOrDefault(false)
        return runCatching {
            if (coKeep) c.startActivity(gui.setPackage(GOI_KEEP))
            else c.startActivity(Intent.createChooser(gui, "Gửi ghi chú sang").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
