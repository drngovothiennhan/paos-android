package com.drtamphuc.aiteam.os.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Đọc và sửa sổ nhớ lâu dài theo từng điều, giữ nguyên phần còn lại. Hàm thuần, có test. */
internal object SoNho {
    data class Nhom(val ten: String, val dieu: List<String>)
    fun chia(so: String): List<Nhom> {
        val ra = mutableListOf<Pair<String, MutableList<String>>>("" to mutableListOf())
        so.lines().forEach { d -> when {
            d.startsWith("# ") || d.isBlank() -> Unit
            d.startsWith("#") -> ra += d.trimStart('#').trim() to mutableListOf()
            else -> ra.last().second += d
        } }
        return ra.filter { it.second.isNotEmpty() }.map { Nhom(it.first, it.second) }
    }
    fun chu(dong: String) = dong.trim().removePrefix("- ").replace("**", "").replace("`", "")
    /** [moi] null là xoá. Trả null khi điều đó không còn trong sổ, để không ghi đè bản vừa đổi ở máy khác. */
    fun doi(so: String, cu: String, moi: String?): String? {
        val ds = so.lines().toMutableList(); val i = ds.indexOf(cu); if (i < 0) return null
        if (moi == null) ds.removeAt(i) else ds[i] = cu.takeWhile { it == ' ' } + (if (cu.trim().startsWith("- ")) "- " else "") + gon(moi)
        return ds.joinToString("\n")
    }
    fun them(so: String, chu: String) = so.trimEnd() + "\n- " + gon(chu) + "\n"
    private fun gon(s: String) = s.replace(Regex("\\s+"), " ").trim()
}

private data class NhoNgay(val id: String, val chu: String)

/** Trí nhớ mở bằng khoá màn hình của máy, khoá sẵn từ đầu. */
@Composable
fun MemoryScreen(repository: Repository) {
    val c = LocalContext.current
    var khoa by remember { mutableStateOf(KhoaKhongGian.khoaNho(c)) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!khoa) KhoaKhongGian.roi(c, nho = true) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { khoa = KhoaKhongGian.khoaNho(c) }
    // Ảnh thu nhỏ ở màn ứng dụng gần đây không lộ nội dung.
    DisposableEffect(Unit) {
        val a = c as? Activity
        if (android.os.Build.VERSION.SDK_INT >= 33) a?.setRecentsScreenshotEnabled(false)
        onDispose { if (android.os.Build.VERSION.SDK_INT >= 33) a?.setRecentsScreenshotEnabled(true) }
    }
    if (khoa) { ManKhoa("Trí nhớ") { khoa = false }; return }
    if (com.drtamphuc.aiteam.os.Edition.chuan(c)) NhoTrenMay() else NhoAiTeam(repository)
}

@Composable
internal fun TheKhoaNho() {
    val c = LocalContext.current
    val co = remember { KhoaKhongGian.mayCoKhoa(c) }
    var bat by remember { mutableStateOf(KhoaKhongGian.batNho(c)) }
    val hoi = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == Activity.RESULT_OK) { KhoaKhongGian.datNho(c, !bat); bat = !bat } }
    Panel { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Khoá Trí nhớ", style = MaterialTheme.typography.titleMedium)
            Text(if (!co) "Máy chưa có khoá màn hình nên ai cầm máy cũng xem được. Hãy đặt khoá cho máy." else if (bat) "Mở bằng vân tay, khuôn mặt hoặc mã của máy." else "Đang tắt. Ai cầm máy cũng xem được.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(bat && co, { KhoaKhongGian.yeuCau(c, if (bat) "Tắt khoá Trí nhớ" else "Bật khoá Trí nhớ")?.let { i -> runCatching { hoi.launch(i) } } }, Modifier.nhan("Khoá Trí nhớ"), enabled = co)
    } }
}

@Composable
private fun DongNho(chu: String, viec: List<Triple<String, Boolean, () -> Unit>>) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(chu, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); MenuThem("điều đã nhớ", viec)
}

@Composable
private fun OThem(goi: String, luu: (String) -> Unit) {
    var t by rememberSaveable { mutableStateOf("") }
    Panel {
        OutlinedTextField(t, { t = it }, Modifier.fillMaxWidth(), label = { Text(goi) }, maxLines = 4)
        Button({ luu(t.trim()); t = "" }, enabled = t.isNotBlank()) { Text("Nhớ điều này") }
    }
}

/** Người dùng không có máy chủ: trí nhớ của riêng họ, nằm trên máy họ, trợ lý dùng để trả lời. */
@Composable
internal fun NhoTrenMay() {
    val c = LocalContext.current
    val ban by KhongGian.doi.collectAsState()
    val ds = remember(ban) { KhongGian.doc(c).filter { it.app == KhongGian.DAN }.sortedByDescending { it.luc } }
    var sua by remember { mutableStateOf<KhongGian.Muc?>(null) }
    Page("Trí nhớ") {
        item("dau") { Text("Những điều bạn dặn PAOS nhớ. Chỉ nằm trên máy này và chỉ của bạn.", style = MaterialTheme.typography.bodyMedium) }
        item("them") { OThem("Ví dụ: xe gửi ở tầng hầm B2") { KhongGian.themChu(c, it, KhongGian.DAN) } }
        if (ds.isEmpty()) item("trong") { TrongTrai("Chưa có điều nào. Bạn cũng có thể nói với trợ lý: “Nhớ giúp tôi…”.") }
        else item("ds") { Panel { ds.forEach { m -> DongNho(m.chu, listOf(Triple("Sửa", false, { sua = m }), Triple("Xoá", true, { KhongGian.xoa(c, m.id) }))) } } }
        item("khoa") { TheKhoaNho() }
    }
    sua?.let { m -> HopSuaNho(m.chu, { sua = null }) { t -> KhongGian.suaMuc(c, m.id) { it.copy(chu = t) }; sua = null } }
}

@Composable
private fun HopSuaNho(chu: String, dong: () -> Unit, luu: (String) -> Unit) {
    var t by remember { mutableStateOf(chu) }
    AlertDialog(dong, title = { Text("Sửa điều đã nhớ") }, text = { OutlinedTextField(t, { t = it }, Modifier.fillMaxWidth(), maxLines = 8) },
        confirmButton = { Button({ luu(t.trim()) }, enabled = t.isNotBlank() && t != chu) { Text("Lưu") } }, dismissButton = { TextButton(dong) { Text("Thôi") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NhoAiTeam(repository: Repository) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val api = remember { Api(context.applicationContext) }
    val duyet by remember { repository.nho() }.collectAsStateWithLifecycle(emptyList())
    var tab by rememberSaveable { mutableIntStateOf(1) }
    var tim by rememberSaveable { mutableStateOf("") }
    var ngay by remember { mutableStateOf(emptyList<NhoNgay>()) }
    var so by remember { mutableStateOf("") }
    var tai by remember { mutableStateOf(true) }
    var loi by remember { mutableStateOf<String?>(null) }
    var lan by remember { mutableIntStateOf(0) }
    var sua by remember { mutableStateOf<String?>(null) }
    fun doc(a: JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it) }.map { NhoNgay(it.optString("id"), it.optString("text")) }
    LaunchedEffect(lan) {
        tai = true
        runCatching { withContext(Dispatchers.IO) { api.getObject("/api/memory") } }.boQuaHuy().onSuccess { j -> ngay = doc(j.optJSONArray("daily")); so = j.optString("notes"); loi = null }.onFailure { loi = it.loiViet() }
        tai = false
    }
    fun bao(t: String) = Toast.makeText(context, t, Toast.LENGTH_SHORT).show()
    fun gui(b: JSONObject, xong: String) { scope.launch {
        runCatching { withContext(Dispatchers.IO) { api.post("/api/memory", b) } }.boQuaHuy()
            .onSuccess { r -> r.optJSONArray("daily")?.let { ngay = doc(it) }; if (r.has("notes")) so = r.optString("notes"); bao(xong) }.onFailure { bao(it.loiViet("Chưa lưu được")) }
    } }
    /** Lấy bản mới nhất rồi mới sửa đúng một điều, để không đè mất điều vừa thêm ở máy khác. */
    fun doiSo(xong: String, f: (String) -> String?) { scope.launch {
        runCatching { withContext(Dispatchers.IO) {
            val moi = api.getObject("/api/memory").getString("notes"); val ra = f(moi) ?: return@withContext moi to false
            api.post("/api/memory", JSONObject().put("notes", ra)); ra to true
        } }.boQuaHuy().onSuccess { (s, ok) -> so = s; bao(if (ok) xong else "Điều này vừa được đổi ở nơi khác, đã tải lại") }.onFailure { bao(it.loiViet("Chưa lưu được")) }
    } }
    Page("Trí nhớ") {
        item("dau") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(tab == 1, { tab = 1 }, { Text("Lâu dài") }); FilterChip(tab == 0, { tab = 0 }, { Text("Hôm nay (${ngay.size})") }); FilterChip(tab == 2, { tab = 2 }, { Text("Đã duyệt (${duyet.size})") })
        } }
        if (tai && tab != 2) item("tai") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (loi != null && tab != 2) item("loi") { Panel { Text("Chưa nối được AI Team. Mục Đã duyệt vẫn xem được.", style = MaterialTheme.typography.bodyMedium); OutlinedButton({ lan++ }) { Text("Thử lại") } } }
        when (tab) {
            0 -> {
                item("them0") { OThem("Chỉ nhớ trong hôm nay") { gui(JSONObject().put("action", "add_daily").put("text", it), "Đã nhớ") } }
                if (ngay.isNotEmpty()) item("ds0") { Panel { ngay.forEach { d -> DongNho(d.chu, listOf(
                    Triple("Nhớ lâu dài", false, { gui(JSONObject().put("action", "promote_daily").put("id", d.id), "Đã nhớ lâu dài") }),
                    Triple("Xoá", true, { gui(JSONObject().put("action", "delete_daily").put("id", d.id), "Đã xoá") }))) } } }
                else if (!tai && loi == null) item("trong0") { TrongTrai("Hôm nay chưa có gì cần nhớ tạm.") }
            }
            1 -> if (loi == null && !tai) {
                item("them1") { OThem("Điều cần nhớ lâu dài") { t -> doiSo("Đã nhớ") { SoNho.them(it, t) } } }
                SoNho.chia(so).forEachIndexed { i, n -> item("n$i") { Panel {
                    if (n.ten.isNotBlank()) Text(n.ten, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    n.dieu.forEach { d -> DongNho(SoNho.chu(d), listOf(Triple("Sửa", false, { sua = d }), Triple("Xoá", true, { doiSo("Đã xoá") { SoNho.doi(it, d, null) } }))) }
                } } }
            }
            2 -> {
                item("tim") { OutlinedTextField(tim, { tim = it }, Modifier.fillMaxWidth(), label = { Text("Tìm") }, singleLine = true) }
                duyet.filter { tim.isBlank() || (it.text + it.source).contains(tim, true) }.forEach { m -> item(m.id) { Panel {
                    Text(m.source, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary); MarkdownText(m.text)
                    Text("Duyệt ${m.savedAt.take(10)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } } }
                if (duyet.isEmpty()) item("trong2") { TrongTrai("Chưa có điều nào được duyệt.") }
            }
        }
        item("khoa") { TheKhoaNho() }
    }
    sua?.let { d -> HopSuaNho(SoNho.chu(d), { sua = null }) { t -> sua = null; doiSo("Đã sửa") { SoNho.doi(it, d, t) } } }
}
