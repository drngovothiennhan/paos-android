package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.ai.Providers
import com.drtamphuc.aiteam.os.brain.TraMang
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Gọi AI nhanh nhất đang có: khóa của người dùng (gọi thẳng) → máy chủ PAOS riêng (bản pro, lệnh "quick") → null.
 * Trả về (trả lời, tên nguồn).
 */
internal suspend fun hoiAiChung(context: android.content.Context, sys: String, cauHoi: String, lenhMayChu: String, choToiDa: Long = 90_000): Pair<String, String>? = withContext(Dispatchers.IO) {
    val app = context.applicationContext
    KeyVault.nhaDangCo(app)?.let { nha ->
        val khoa = KeyVault.khoa(app, nha) ?: return@let null
        return@withContext com.drtamphuc.aiteam.os.ai.AiCuaToi.hoiMot(nha, com.drtamphuc.aiteam.os.ai.AiCuaToi.Viec.NHANH, KeyVault.model(app, nha), sys, cauHoi, khoa) to "AI ${nha.ten}"
    }
    if (Edition.chuan(app)) return@withContext null
    val api = Api(app)
    val id = api.post("/api/jobs", JSONObject().put("command", lenhMayChu).put("mode", "quick").put("imLang", true)).getString("id")
    withTimeoutOrNull(choToiDa) {
        var kq: Pair<String, String>? = null
        while (kq == null) {
            delay(1200)
            val ds = runCatching { api.getArray("/api/jobs?thread=" + URLEncoder.encode(id, "UTF-8")) }.getOrNull() ?: continue
            val j = (0 until ds.length()).map { ds.getJSONObject(it) }.lastOrNull() ?: continue
            when (j.optString("status")) {
                "done" -> kq = j.optString("report") to "AI PAOS"
                "error" -> error(j.optString("report").ifBlank { "AI lỗi" })
            }
        }
        kq
    } ?: error("AI trả lời quá lâu, thử lại sau")
}

private suspend fun hoiAiNhanh(context: android.content.Context, cauHoi: String, boiCanh: String): Pair<String, String>? {
    val sys = "Bạn là trợ lý tra cứu trong lúc nghe giảng ($boiCanh). Trả lời tiếng Việt, ngắn gọn 3–6 dòng, ý chính trước; " +
        "thuật ngữ y khoa ghi kèm tiếng Anh/Hán Việt nếu có. Không bịa liều lượng, số liệu; không chắc thì nói rõ."
    suspend fun may() = withContext(Dispatchers.IO) { com.drtamphuc.aiteam.os.lesson.TroGiang.trongMay(context, sys, cauHoi) }
    return runCatching { hoiAiChung(context, sys, cauHoi, "[Tra cứu nhanh khi học — $boiCanh, trả lời ngắn 3–6 dòng] $cauHoi") }
        .fold({ it ?: may() }, { e -> may() ?: throw e })
}

/**
 * Vùng tra cứu thường trực trong cuộc họp: gõ một lần, AI và Wikipedia chạy song song (cái nào xong trước hiện trước),
 * Google mở ngay bên dưới (không rời cuộc họp). Kết quả gắn được vào cuộc họp thành mốc ghi nhanh.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TraCuuHoc(boiCanh: String, modifier: Modifier = Modifier, gonGang: Boolean = false, onGhi: ((String) -> Unit)? = null, onAn: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var q by rememberSaveable { mutableStateOf("") }
    var daHoi by rememberSaveable { mutableStateOf("") }
    var che by rememberSaveable { mutableStateOf("ai") } // ai | google
    var ai by rememberSaveable { mutableStateOf<String?>(null) }
    var nguonAi by rememberSaveable { mutableStateOf("") }
    var wiki by rememberSaveable { mutableStateOf<String?>(null) }
    var bao by rememberSaveable { mutableStateOf<String?>(null) }
    var dang by remember { mutableStateOf(false) }
    var mo by rememberSaveable { mutableStateOf(!gonGang) }
    var viec by remember { mutableStateOf<Job?>(null) }
    val googleUrl = "https://www.google.com/search?hl=vi&q=" + URLEncoder.encode(daHoi, "UTF-8")

    fun tra(kieu: String) {
        val cau = q.trim().ifBlank { return }
        focus.clearFocus(); mo = true; che = kieu
        if (cau == daHoi && (kieu == "google" || ai != null || dang)) return
        daHoi = cau
        if (kieu == "google") { ai = null; wiki = null; bao = null; viec?.cancel(); dang = false; return }
        viec?.cancel(); ai = null; wiki = null; bao = null; dang = true
        viec = scope.launch {
            val w = async(Dispatchers.IO) { runCatching { TraMang.tim(cau) }.getOrNull() }
            val a = async { runCatching { hoiAiNhanh(context, cau, boiCanh) } }
            launch { wiki = w.await() ?: "" }
            a.await().onSuccess { r ->
                if (r == null) bao = if (Edition.chuan(context)) "Chưa nối AI: đang dùng Wikipedia và Google. Nối AI của bạn ở Cài đặt để có trả lời AI." else null
                else { ai = r.first.trim(); nguonAi = r.second }
            }.onFailure { bao = "AI chưa trả lời được (${it.loiViet()}). Xem Wikipedia/Google bên dưới." }
            w.await(); dang = false
        }
    }

    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
        Column(Modifier.fillMaxWidth().padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = { Text("Tra thuật ngữ, khái niệm") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { tra(che) }),
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ tra("ai") }, enabled = q.isNotBlank()) { Text("Hỏi AI") }
                OutlinedButton({ tra("google") }, enabled = q.isNotBlank()) { Text("Google") }
                OutlinedButton({ moGoogleCircleSearch(context) }) { Text("Khoanh để tìm") }
                if (daHoi.isNotBlank()) TextButton({ mo = !mo }) { Text(if (mo) "Thu gọn" else "Kết quả") }
                if (onAn != null) TextButton(onAn) { Text("Ẩn") }
            }
            if (dang) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (mo && daHoi.isNotBlank()) {
                if (che == "google") {
                    AndroidView(
                        factory = { c -> WebView(c).apply { settings.javaScriptEnabled = true; settings.domStorageEnabled = true; webViewClient = WebViewClient(); loadUrl(googleUrl) } },
                        update = { v -> if (v.tag != googleUrl) { v.tag = googleUrl; v.loadUrl(googleUrl) } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = if (gonGang) 320.dp else 560.dp),
                    )
                    Row {
                        TextButton({ runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(googleUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Mở trình duyệt") }
                        TextButton({ tra("ai") }) { Text("Hỏi AI câu này") }
                    }
                } else Column(
                    Modifier.fillMaxWidth().heightIn(max = if (gonGang) 260.dp else 560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    ai?.let { t ->
                        Text(nguonAi, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        MarkdownText(t)
                    }
                    wiki?.takeIf { it.isNotBlank() }?.let { t ->
                        Text("Wikipedia", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(t.substringAfter("] ").take(if (ai != null) 400 else 1200), style = MaterialTheme.typography.bodySmall)
                    }
                    if (!dang && ai == null && wiki == "") Text("Wikipedia không có bài phù hợp.", style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton({ tra("google") }) { Text("Xem Google") }
                        val kq = ai ?: wiki?.substringAfter("] ")?.take(400)
                        if (onGhi != null && !kq.isNullOrBlank()) TextButton({ onGhi("$daHoi: " + kq.replace(Regex("\\s+"), " ").take(300)); bao = null }) { Text("Gắn vào cuộc họp") }
                    }
                }
            }
        }
    }
}
