package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Đọc bản dịch bằng giọng có sẵn của máy, đúng thứ tiếng. Tạo khi bấm lần đầu, nhả khi đóng màn. */
class DocNhanh(private val c: Context, private val bao: (String) -> Unit) {
    var dangDoc by mutableStateOf(false); private set
    private var may: TextToSpeech? = null
    private val tay = android.os.Handler(android.os.Looper.getMainLooper())

    fun bam(chu: String, ma: String, cham: Boolean = false) {
        if (dangDoc) { dung(); return }
        val doan = cat(chu); if (doan.isEmpty()) return
        dangDoc = true
        fun noi(t: TextToSpeech) {
            val kq = runCatching { t.setLanguage(Locale.forLanguageTag(MA[ma] ?: ma)) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (kq == TextToSpeech.LANG_MISSING_DATA || kq == TextToSpeech.LANG_NOT_SUPPORTED) { dangDoc = false; bao("Máy chưa có giọng đọc cho thứ tiếng này."); return }
            GiongDoc.apDung(c, t, ma, if (cham) .72f else 1f)
            doan.forEachIndexed { i, s -> t.speak(s, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, Bundle(), if (i == doan.lastIndex) "het" else "d$i") }
        }
        may?.let { noi(it); return }
        var t: TextToSpeech? = null
        t = TextToSpeech(c.applicationContext) { ok -> tay.post {
            val x = t
            if (ok != TextToSpeech.SUCCESS || x == null) { dangDoc = false; bao("Giọng đọc của máy chưa sẵn sàng.") }
            else { x.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) { if (id == "het") tay.post { dangDoc = false } }
                @Deprecated("Deprecated in Java") override fun onError(id: String?) { tay.post { dangDoc = false } }
            }); if (dangDoc) noi(x) }
        } }
        may = t
    }
    fun dung() { dangDoc = false; runCatching { may?.stop() } }
    fun nha() { dung(); runCatching { may?.shutdown() }; may = null }

    companion object {
        private val MA = mapOf("vi" to "vi-VN", "en" to "en-US", "zh" to "zh-CN")
        /** Giọng đọc của máy có giới hạn độ dài: cắt theo câu. */
        internal fun cat(s: String, toiDa: Int = 900): List<String> {
            val ra = ArrayList<String>(); val d = StringBuilder()
            s.split(Regex("(?<=[.!?。！？\\n])")).map { it.trim() }.filter { it.any(Char::isLetterOrDigit) }.flatMap { it.chunked(toiDa) }.forEach { if (d.length + it.length > toiDa) { ra.add(d.toString()); d.clear() }; if (d.isNotEmpty()) d.append(' '); d.append(it) }
            if (d.isNotEmpty()) ra.add(d.toString()); return ra
        }
    }
}
