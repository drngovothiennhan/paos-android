package com.drtamphuc.aiteam.os.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Mượn app AI người dùng đã đăng nhập sẵn (không cần khóa API): gửi câu hỏi sang app đó, câu trả lời chia sẻ/dán về PAOS. */
object NhoAi {
    data class App(val ten: String, val goi: String)

    private val DS = listOf(App("ChatGPT", "com.openai.chatgpt"), App("Claude", "com.anthropic.claude"), App("Gemini", "com.google.android.apps.bard"))

    fun daCai(c: Context): List<App> = DS.filter { c.packageManager.getLaunchIntentForPackage(it.goi) != null }

    /** Intent mở app và cờ "cần chép câu hỏi trước" (app không nhận chữ chia sẻ). */
    fun lenh(c: Context, app: App, cau: String): Pair<Intent, Boolean>? {
        val gui = Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(app.goi).putExtra(Intent.EXTRA_TEXT, cau)
        if (gui.resolveActivity(c.packageManager) != null) return gui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) to false
        val mo = c.packageManager.getLaunchIntentForPackage(app.goi) ?: return null
        return mo.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) to true
    }

    fun gui(c: Context, app: App, cau: String): Boolean = runCatching {
        val (i, chep) = lenh(c, app, cau) ?: return false
        if (chep) {
            (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("PAOS", cau))
            Toast.makeText(c, "Đã chép câu hỏi. Dán vào ${app.ten} rồi bấm gửi.", Toast.LENGTH_LONG).show()
        }
        c.startActivity(i)
    }.isSuccess

    /** Chữ đang nằm trong bộ nhớ tạm (chỉ đọc khi người dùng chạm "Dán"). */
    fun dangChep(c: Context): String = (c.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
        ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(c)?.toString().orEmpty().trim()
}
