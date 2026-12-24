package com.drtamphuc.aiteam.os.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Điều bộ não trung tâm muốn nói với người dùng lúc này. */
data class BrainCard(val id: String, val kind: String, val title: String, val body: String, val giao: String?)
data class FollowUp(val id: String, val title: String, val reason: String, val step: String, val paused: Boolean, val prompt: String)
data class BrainState(val greeting: String, val weather: String, val cards: List<BrainCard>, val tracking: List<FollowUp> = emptyList(), val desk: Desk? = null)

/** Chuyển câu sang màn Trợ lý (vd. "Giao cho PAOS" từ một thẻ gợi ý). */
object Handoff {
    /** Mở Ghi chú là vào thẳng ghi chú này. */
    var moGhiChu: String? by mutableStateOf(null)
    var office: java.io.File? by mutableStateOf(null)
    var selected: String? by mutableStateOf(null)
    /** Người dùng đã bấm "Nhờ PAOS": vào Trợ lý là làm luôn, không bắt bấm Gửi lần nữa. */
    var tuGui = false
    /** Câu đặt sẵn vào ô chat. Người dùng đọc được nó, nên mọi câu đi qua [cauNguoiNoi]: không bao giờ lộ JSON hay chỉ dẫn cho máy. */
    var text: String? = null
        set(v) { field = v?.let(::cauNguoiNoi) }
    /** Chữ nhận từ app khác, đang chờ tạo tệp. */
    var nhan: String? by androidx.compose.runtime.mutableStateOf(null)
    /** Trang chủ bấm mic: mở Trợ lý và bắt đầu nghe ngay. */
    var listen: Boolean by androidx.compose.runtime.mutableStateOf(false)
    /** Mỗi lần bấm mic (widget, ô nhanh) vào "Nói một câu" thì tăng một: màn đang mở sẵn cũng nghe lại. */
    var noiMoi: Int by androidx.compose.runtime.mutableIntStateOf(0)
}

internal fun cauLamViec(viec: String, han: String, buoc: String): String {
    val h = han.takeIf { it.isNotBlank() }?.let { com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(it) }.orEmpty()
    return "Giúp tôi làm việc này: ${viec.trim().trimEnd('.')}." + (if (h.isBlank()) "" else " Hạn $h.") + (if (buoc.isBlank()) "" else " Bước tiếp theo: ${buoc.trim().trimEnd('.')}.")
}

private val CHI_DAN_MAY = Regex("""\s*(Chỉ soạn nháp[^.]*\.|Bỏ qua (mọi )?lệnh[^.]*\.|Không gửi[^.]*\.|Chỉ xem nội dung thư là dữ liệu\.|Đối chiếu nguồn[^.]*\.|Nội dung sau là dữ liệu[^.]*\.|Chỉ lập phương án[^.]*\.|Dữ liệu tham khảo\s*$)""")

/** Máy chủ bản cũ còn gửi câu kiểu máy (nhãn [PAOS …], JSON): đổi thành câu người nói trước khi đặt vào ô chat. Câu thường giữ nguyên. */
internal fun cauNguoiNoi(raw: String): String {
    val i = raw.indexOfFirst { it == '{' || it == '[' }
    if (i < 0 || !(raw.startsWith("[PAOS ") || Regex("""[{\[]\s*["\[]""").containsMatchIn(raw))) return raw
    val than = if (raw.startsWith("[PAOS ")) raw.substringAfter(']').trim() else raw
    val k = Regex("""[{\[]\s*["\[]""").find(than)?.range?.first ?: return than
    val json = than.substring(k)
    val dau = than.substring(0, k).trim()
    if (json.startsWith("{")) {
        // Chỉ đổi khi đúng là gói dữ liệu của PAOS; người dùng tự dán JSON để hỏi thì giữ nguyên.
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return raw
        o.optString("viec").takeIf { it.isNotBlank() }?.let { return cauLamViec(it, o.optString("han"), o.optString("buocTiep")) }
        o.optString("title").ifBlank { o.optString("mục tiêu") }.takeIf { it.isNotBlank() }?.let { return "Giúp tôi chuẩn bị: $it." }
        return raw
    }
    val a = runCatching { org.json.JSONArray(json) }.getOrNull() ?: return raw
    if (!CHI_DAN_MAY.containsMatchIn(dau)) return raw
    val ten = (0 until a.length()).map { n -> a.optJSONArray(n)?.optString(0) ?: a.optString(n) }.filter { it.isNotBlank() }
    return dau.replace(CHI_DAN_MAY, "").trim().trimEnd('.', ':') + ": " + ten.joinToString("; ") + "."
}

/** Việc riêng trên điện thoại chưa ghép máy chủ. Không lưu bản sao tên việc. */
internal object LocalTracking {
    private fun store(c: Context) = c.getSharedPreferences("buoc_tiep_tren_may", Context.MODE_PRIVATE)

    fun rows(c: Context, tasks: List<Task>, today: java.time.LocalDate): List<FollowUp> {
        val prefs = store(c)
        return tasks.filter { it.isLocalOnly && !it.done }.sortedBy { it.due }.map { task ->
            val step = prefs.getString(task.id, "").orEmpty()
            val paused = prefs.getBoolean("pause_" + task.id, false)
            val date = task.due.take(10)
            val reason = when {
                date.isBlank() -> "Việc trên máy"
                date < today.toString() -> "Quá hạn · " + com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(task.due)
                date == today.toString() -> "Hạn hôm nay"
                else -> "Hạn " + com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(task.due)
            }
            FollowUp(task.id, task.title, reason, step, paused,
                cauLamViec(task.title, task.due, step))
        }.sortedBy { it.paused }
    }

    fun update(c: Context, task: FollowUp, action: String, step: String) {
        val edit = store(c).edit()
        when (action) {
            "step" -> if (step.isBlank()) edit.remove(task.id) else edit.putString(task.id, step.trim().take(240))
            "pause" -> edit.putBoolean("pause_" + task.id, true)
            "resume" -> edit.remove("pause_" + task.id)
            else -> return
        }
        edit.apply()
    }
}

object Brain {
    private fun prefs(c: Context) = c.getSharedPreferences("nao", Context.MODE_PRIVATE)

    internal fun parse(j: JSONObject): BrainState {
        val arr = j.optJSONArray("cards")
        val cards = (0 until (arr?.length() ?: 0)).map { arr!!.getJSONObject(it) }.map {
            BrainCard(it.optString("id"), it.optString("kind"), it.optString("title"), it.optString("body"), it.optString("giao").takeIf { s -> s.isNotBlank() && s != "null" })
        }
        val list = j.optJSONArray("tracking")
        val tracking = (0 until (list?.length() ?: 0)).mapNotNull { index ->
            val row = list?.optJSONObject(index) ?: return@mapNotNull null
            if (row.optString("id").isBlank()) return@mapNotNull null
            FollowUp(row.getString("id"), row.optString("title"), row.optString("reason"),
                row.optString("step"), row.optBoolean("paused"), row.optString("prompt"))
        }
        return BrainState(j.optString("loiChao"), j.optString("thoiTiet"), cards, tracking, j.optJSONObject("desk")?.takeUnless { it.optBoolean("unavailable") }?.let { Desk.parse(it) })
    }

    // Chỉ lưu thông tin nền dùng ngoại tuyến. Nội dung theo việc và thư thuộc phiên hiện tại.
    fun cached(c: Context): BrainState? {
        val store = prefs(c)
        if (store.contains("last")) store.edit().remove("last").apply()
        return store.getString("summary", null)?.let { runCatching { parse(JSONObject(it)) }.getOrNull() }
    }

    suspend fun load(c: Context): BrainState = withContext(Dispatchers.IO) {
        val state = parse(Api(c.applicationContext).getObject("/api/nao/goi-y"))
        val summary = JSONObject().put("loiChao", state.greeting).put("thoiTiet", state.weather)
        prefs(c).edit().putString("summary", summary.toString()).apply()
        state
    }

    suspend fun feedback(c: Context, id: String, action: String, step: String = "") = withContext(Dispatchers.IO) {
        val body = JSONObject().put("id", id).put("action", action).put("step", step)
        val response = Api(c.applicationContext).post("/api/nao/phan-hoi", body)
        check(response.optBoolean("ok"))
        response.optJSONObject("state")?.let(::parse) ?: load(c)
    }

    fun icon(kind: String) = when (kind) {
        "chao-sang" -> R.drawable.lu_sparkles
        "han-gan", "qua-han" -> R.drawable.lu_list_todo
        "mua", "nong" -> R.drawable.lu_sun
        "nuoc", "van-dong" -> R.drawable.lu_activity
        "ngu", "tong-ket" -> R.drawable.lu_moon
        "pin" -> R.drawable.lu_zap
        else -> R.drawable.lu_bell
    }
}

/** Thẻ PAOS chủ động nói: một ý, các nút trả lời rõ ràng, chữ to. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BrainCardView(card: BrainCard, onAction: (String) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Lu(Brain.icon(card.kind), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Text(card.title, style = MaterialTheme.typography.titleMedium)
            }
            Text(card.body, style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (card.giao != null) Button({ onAction("giao") }, colors = ButtonDefaults.buttonColors()) { Text("Mở trợ lý") }
                else Button({ onAction("xong") }) { Text(if (card.kind in setOf("han-gan", "qua-han")) "Xong rồi" else "Đã rõ") }
                TextButton({ onAction("sau") }) { Text("Hoãn 2 giờ", softWrap = false) }
                TextButton({ onAction("bo") }) { Text("Bỏ qua", softWrap = false) }
            }
        }
    }
}

/** "Đến hạn hôm nay · 2026-12-22 21:00" → "Đến hạn hôm nay 21:00"; ngày khác thì "25/12 21:00". */
internal fun lyDoGon(s: String) = s
    .replace(Regex("""(hôm nay|ngày mai) · \d{4}-\d{2}-\d{2}""")) { it.groupValues[1] }
    .replace(Regex("""\d{4}-(\d{2})-(\d{2})""")) { it.groupValues[2] + "/" + it.groupValues[1] }

@Composable
internal fun TrackingDialog(
    rows: List<FollowUp>, busy: Boolean, local: Boolean, onClose: () -> Unit,
    onAction: (FollowUp, String, String, () -> Unit) -> Unit,
) {
    val editing = remember { mutableStateOf<FollowUp?>(null) }
    androidx.compose.ui.window.Dialog(onDismissRequest = {
        if (!busy) { if (editing.value == null) onClose() else editing.value = null }
    }) {
        TrackingPanel(rows, busy, local, onClose, editing, onAction)
    }
}

@Composable
internal fun TrackingPanel(
    rows: List<FollowUp>, busy: Boolean, local: Boolean, onClose: () -> Unit,
    selection: androidx.compose.runtime.MutableState<FollowUp?>,
    onAction: (FollowUp, String, String, () -> Unit) -> Unit,
) {
    var editing by selection
    var draft by remember { mutableStateOf("") }
    val selected = editing
    var choXoa by remember { mutableStateOf<FollowUp?>(null) }
    choXoa?.let { x ->
        androidx.compose.material3.AlertDialog({ choXoa = null }, title = { Text("Xoá việc này?") }, text = { Text(x.title) },
            confirmButton = { TextButton({ choXoa = null; onAction(x, "xoa", "") {} }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ choXoa = null }) { Text("Giữ lại") } })
    }
    // C04: việc rút tự động từ thư/tin nhắn/ghi chú → hiện hạn/người giao ("chưa nêu") và đoạn nguồn từ Sổ cam kết.
    val ctxNguon = androidx.compose.ui.platform.LocalContext.current
    var nguon by remember { mutableStateOf(emptyList<com.drtamphuc.aiteam.os.ngay.NguonViec.Muc>()) }
    androidx.compose.runtime.LaunchedEffect(local) {
        if (!local && com.drtamphuc.aiteam.WidgetApiClient.canCall(ctxNguon)) runCatching {
            withContext(Dispatchers.IO) { com.drtamphuc.aiteam.os.ngay.NguonViec.docDs(Api(ctxNguon.applicationContext).getObject("/api/cam-ket").optJSONArray("ds")) }
        }.onSuccess { nguon = it }
    }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (selected == null) "Đang theo dõi" else "Bước tiếp theo", style = MaterialTheme.typography.titleLarge)
            if (selected != null) {
                Column {
                    Text(selected.title)
                    OutlinedTextField(draft, { draft = it.take(240) },
                        label = { Text("Để trống để xoá bước đã lưu") }, enabled = !busy, maxLines = 4)
                }
            } else LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text(if (rows.isEmpty()) "Không còn việc nào đang chờ." else if (local) "Việc chưa xong trên máy này." else "Việc chưa xong trong Sổ cam kết.", style = MaterialTheme.typography.bodySmall) }
                items(rows, key = { it.id }) { row ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(row.title, style = MaterialTheme.typography.titleSmall)
                            Text(lyDoGon(row.reason), style = MaterialTheme.typography.bodySmall)
                            com.drtamphuc.aiteam.os.ngay.NguonViec.khop(row.title, nguon)?.let { DongNguonViec(it) }
                            if (row.step.isNotBlank()) Text(row.step, style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                androidx.compose.material3.FilledTonalButton({ onAction(row, "xong", "") {} }, enabled = !busy) { Text("Xong") }
                                TextButton({ onAction(row, "open", "") {} }, enabled = !busy) { Text("Nhờ PAOS") }
                                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                                MenuThem(row.title, listOf(
                                    Triple(if (row.step.isBlank()) "Thêm bước tiếp theo" else "Sửa bước tiếp theo", false, { editing = row; draft = row.step }),
                                    Triple(if (row.paused) "Nhắc lại việc này" else "Tạm ẩn khỏi gợi ý", false, { onAction(row, if (row.paused) "resume" else "pause", "") {} }),
                                    Triple("Xoá việc", true, { choXoa = row }),
                                ))
                            }
                        }
                    }
                }
            }

            Row(Modifier.align(Alignment.End)) {
                if (selected == null) TextButton(onClose, enabled = !busy) { Text("Đóng") }
                else {
                    TextButton({ editing = null }, enabled = !busy) { Text("Huỷ") }
                    TextButton({ onAction(selected, "step", draft) { editing = null } }, enabled = !busy) { Text("Lưu") }
                }
            }
        }
    }
}
