package com.drtamphuc.aiteam.os.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

data class DeskItem(val id: String, val title: String, val steps: List<String> = emptyList(), val prompt: String = "", val keHoach: Boolean = false)
data class Desk(val notes: List<DeskItem> = emptyList(), val plans: List<DeskItem> = emptyList()) {
    companion object {
        fun parse(json: JSONObject?): Desk {
            fun list(key: String): List<DeskItem> {
                val a = json?.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { i ->
                    val j = a.optJSONObject(i) ?: return@mapNotNull null
                    val steps = j.optJSONArray("steps") ?: JSONArray()
                    val ten = j.optString("title", j.optString("text"))
                    DeskItem(j.optString("id"), ChuSach.ngay(ten), ChuSach.buoc(ten, (0 until steps.length()).map { steps.optString(it) }), ChuSach.cauNho(j.optString("prompt")), keHoach = key == "plans")
                }
            }
            return Desk(list("notes"), list("plans"))
        }
    }
}

internal object DeviceDesk {
    private fun prefs(c: Context) = c.getSharedPreferences("paos_desk", Context.MODE_PRIVATE)
    private fun read(c: Context) = JSONObject(prefs(c).getString("book", "{}") ?: "{}")
    fun context(c: Context) = Desk.parse(read(c)).notes.take(5).joinToString("\n") { it.title }
    fun update(c: Context, action: String, id: String, text: String): Boolean {
        val j = read(c)
        val key = if (action == "remember" || action == "forget") "notes" else "plans"
        val old = j.optJSONArray(key) ?: JSONArray()
        val out = JSONArray()
        if (action == "remember" || action == "plan") {
            if (text.isBlank() || text.length > 240) return false
            if ((0 until old.length()).any { old.getJSONObject(it).getString("text").equals(text.trim(), true) }) return true
            if (old.length() >= (if (key == "notes") 30 else 8)) return false
            out.put(JSONObject().put("id", UUID.randomUUID().toString()).put("text", text.trim()))
        }
        for (i in 0 until old.length()) if (old.getJSONObject(i).getString("id") != id) out.put(old.getJSONObject(i))
        return prefs(c).edit().putString("book", j.put(key, out).toString()).commit()
    }
    fun load(c: Context, tasks: List<FollowUp>, notes: List<String>, event: String?): Desk {
        val data = Desk.parse(read(c))
        val list = data.plans.toMutableList()
        if (!event.isNullOrBlank() && list.none { it.title == event }) list.add(0, DeskItem("today", event, keHoach = true))
        return data.copy(plans = list.map { goal ->
            val keys = goal.title.lowercase().split(Regex("[^\\p{L}0-9]+")).filter { it.length >= 3 && it !in listOf("chuẩn","cho","buổi","lịch") }.distinct()
            fun related(text: String) = keys.isNotEmpty() && keys.count { text.contains(it, true) } >= minOf(2, keys.size)
            val task = tasks.firstOrNull { !it.paused && related(it.title) }
            val refs = notes.filter { related(it) }.take(3).map { it.take(100) }
            val steps = listOfNotNull(task?.let { "Việc liên quan: " + it.title + " · " + it.step.ifBlank { it.reason } },
                if (refs.isEmpty()) null else "Ghi chú của bạn về việc này: " + refs.joinToString("; "),
                if (goal.title.contains("họp", true)) "Cần có: nội dung họp, điều phải quyết, ai làm gì." else "Cần có: mục tiêu, nội dung chính, cách kiểm tra kết quả.")
            goal.copy(steps = steps, prompt = "Giúp tôi chuẩn bị: ${goal.title}. " +
                (task?.let { "Việc liên quan: ${it.title}. " } ?: "") + (if (refs.isEmpty()) "" else "Dựa vào ghi chú của tôi: ${refs.joinToString("; ")}. ") + "Chỗ nào còn thiếu thì ghi rõ.")
        })
    }
}

@Composable
internal fun DeskDialog(desk: Desk, local: Boolean, busy: Boolean, close: () -> Unit, open: (String) -> Unit,
    act: (String, String, String, () -> Unit) -> Unit) {
    var draft by remember { mutableStateOf("") }
    var remove by remember { mutableStateOf("") }
    Dialog(onDismissRequest = { if (!busy) close() }) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("Sổ tay trợ lý", style = MaterialTheme.typography.titleLarge)
                    if (local) Text("Lưu trên máy này", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(draft, { draft = it.take(240) }, label = { Text("Mục tiêu hoặc điều cần nhớ") }, maxLines = 4, enabled = !busy)
                    Row {
                        Button({ act("", "plan", draft.trim()) { draft = "" } }, enabled = !busy && draft.isNotBlank() && desk.plans.count { !it.id.startsWith("auto-") && it.id != "today" } < 8) { Text("Lập kế hoạch") }
                        TextButton({ act("", "remember", draft.trim()) { draft = "" } }, enabled = !busy && draft.isNotBlank() && desk.notes.size < 30) { Text("Ghi nhớ") }
                    }
                }
                items(desk.plans + desk.notes, key = { it.id }) { item ->
                    val plan = item.keHoach
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (!plan) "Đã ghi nhớ" else if (item.id.startsWith("auto-") || item.id == "today") "Chuẩn bị trước" else "Kế hoạch", color = MaterialTheme.colorScheme.primary)
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            item.steps.forEach { step -> Text(step, style = MaterialTheme.typography.bodyMedium) }
                            if (plan) TextButton({ open(item.prompt) }, enabled = !busy) { Text("Nhờ PAOS chuẩn bị") }
                            if (item.id != "today") TextButton({
                                if (remove != item.id) remove = item.id else act(item.id,
                                    if (!plan) "forget" else if (item.id.startsWith("auto-")) "dismissPlan" else "closePlan", "") { remove = "" }
                            }, enabled = !busy) { Text(if (remove == item.id) "Xác nhận bỏ" else if (plan) "Bỏ kế hoạch" else "Quên mục này") }
                        }
                    }
                }
                item { TextButton(close, enabled = !busy) { Text("Đóng") } }
            }
        }
    }
}
