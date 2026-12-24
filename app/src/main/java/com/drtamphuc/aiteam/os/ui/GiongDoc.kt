package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Locale

/** Giọng và tốc độ đọc người dùng đã chọn, dùng chung cho Trợ lý, Điểm tin, Dịch màn hình và Phụ đề. */
object GiongDoc {
    private fun sp(c: Context) = c.getSharedPreferences("giong_doc", Context.MODE_PRIVATE)
    val TOC = listOf("Chậm" to .8f, "Vừa" to 1f, "Nhanh" to 1.25f)
    fun toc(c: Context) = sp(c).getFloat("toc", 1f)
    fun datToc(c: Context, v: Float) = sp(c).edit().putFloat("toc", v).apply()
    fun chon(c: Context, ma: String): String? = sp(c).getString("giong_$ma", null)
    fun dat(c: Context, ma: String, ten: String) = sp(c).edit().putString("giong_$ma", ten).apply()

    /** Giọng của đúng thứ tiếng đã có sẵn trong máy, giọng không cần mạng đứng trước. */
    fun cua(ds: Collection<Voice>, ma: String): List<Voice> = ds.filter { v ->
        v.locale.language == ma && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty() && !v.name.endsWith("-language")
    }.distinctBy { it.name }.sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))

    /** Đặt giọng đã chọn cho bộ đọc; giọng đó đã bị gỡ thì giữ giọng mặc định của máy. */
    fun apDung(c: Context, t: TextToSpeech, ma: String, heSo: Float = 1f) {
        runCatching { t.setSpeechRate(toc(c) * heSo) }
        val ten = chon(c, ma) ?: return
        runCatching { t.voices?.firstOrNull { it.name == ten }?.let { t.voice = it } }
    }
}

@Composable
internal fun ChonGiongDoc() {
    val c = LocalContext.current.applicationContext
    var ma by remember { mutableStateOf("vi") }
    var ds by remember { mutableStateOf<Map<String, List<Voice>>>(emptyMap()) }
    var xong by remember { mutableStateOf(false) }
    var lan by remember { mutableStateOf(0) }
    val may = remember { arrayOfNulls<TextToSpeech>(1) }
    DisposableEffect(Unit) {
        val tay = android.os.Handler(android.os.Looper.getMainLooper())
        may[0] = TextToSpeech(c) { ok -> tay.post {
            if (ok == TextToSpeech.SUCCESS) ds = runCatching { may[0]?.voices.orEmpty() }.getOrDefault(emptySet()).let { v -> listOf("vi", "en", "zh").associateWith { GiongDoc.cua(v, it) } }
            xong = true
        } }
        onDispose { tay.removeCallbacksAndMessages(null); runCatching { may[0]?.shutdown() }; may[0] = null }
    }
    fun nghe() = may[0]?.let { t ->
        t.language = Locale.forLanguageTag(ma); GiongDoc.apDung(c, t, ma)
        t.speak(when (ma) { "en" -> "Hello, this is how I will read for you."; "zh" -> "你好，我会这样为你朗读。"; else -> "Chào bạn, từ giờ PAOS sẽ đọc bằng giọng này." }, TextToSpeech.QUEUE_FLUSH, null, "thu")
    }
    Panel {
        Text("Giọng đọc", style = MaterialTheme.typography.titleSmall)
        Text("Chạm một giọng để nghe thử. PAOS dùng giọng này khi đọc câu trả lời, điểm tin và bản dịch.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("vi" to "Tiếng Việt", "en" to "Tiếng Anh", "zh" to "Tiếng Trung").forEach { (m, t) -> FilterChip(ma == m, { ma = m }, { Text(t) }) } }
        val g = ds[ma].orEmpty(); val chon = remember(ma, lan) { GiongDoc.chon(c, ma) }
        if (xong && g.isEmpty()) Text("Máy chưa cài giọng cho thứ tiếng này.", style = MaterialTheme.typography.bodyMedium)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { g.take(12).forEachIndexed { i, v ->
            FilterChip(chon == v.name, { GiongDoc.dat(c, ma, v.name); lan++; nghe() }, { Text("Giọng ${i + 1}" + if (v.isNetworkConnectionRequired) ", cần mạng" else "") })
        } }
        Text("Tốc độ", style = MaterialTheme.typography.titleSmall)
        val toc = remember(lan) { GiongDoc.toc(c) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { GiongDoc.TOC.forEach { (t, v) -> FilterChip(toc == v, { GiongDoc.datToc(c, v); lan++; nghe() }, { Text(t) }) } }
    }
}

/** Dữ liệu đã rời máy: gộp theo nơi nhận, xuất được thành báo cáo. */
@Composable
internal fun DuLieuDaGui() {
    val c = LocalContext.current
    var mo by remember { mutableStateOf(false) }
    var lan by remember { mutableStateOf(0) }
    val N = com.drtamphuc.aiteam.os.data.NhatKyGui
    Panel(onClick = { mo = !mo; lan++ }) {
        Text("Dữ liệu đã gửi khỏi máy", style = MaterialTheme.typography.titleSmall)
        Text("Xem PAOS đã gửi gì, tới đâu. Sổ này chỉ nằm trên máy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (mo) {
            val ds = remember(lan) { N.doc(c) }
            if (ds.isEmpty()) Text("Chưa gửi gì kể từ khi có sổ này.", style = MaterialTheme.typography.bodyMedium)
            N.gop(ds).groupBy { it.noi }.forEach { (noi, v) ->
                Text(noi, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
                v.forEach { Text("${it.viec}: ${it.lan} lần, ${N.co(it.byte)}, gần nhất ${N.gio(it.cuoi)}", style = MaterialTheme.typography.bodyMedium) }
            }
            if (ds.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ c.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, N.banXuat(ds)), "Xuất báo cáo")) }) { Text("Xuất báo cáo") }
                TextButton({ N.xoa(c); lan++ }) { Text("Xoá sổ") }
            }
        }
    }
}
