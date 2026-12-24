package com.drtamphuc.aiteam.os.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R

/** Các khối của Trang chủ PAOS mà sếp tự xếp thứ tự và bật/tắt (tờ lịch luôn ở trên cùng). */
enum class HomeBlock(val id: String, val label: String, val note: String) {
    HOC("lich-hoc", "Lịch học", "Buổi học kế tiếp và nhắc giờ học. Tắt thì mọi nơi đều thôi nhắc"),
    DUYET("duyet", "Việc chờ duyệt", "Thanh đỏ khi có việc cần duyệt"),
    VIEC("viec", "Việc hôm nay & Đội AI", "Sổ việc và việc PAOS vừa làm"),
    LOI_TAT("loi-tat", "Lối tắt", "Ghi âm, Ghi chú, Văn phòng, Thư mục, Quét chữ, Kho Y khoa, Studio, Máy tính"),
    NHAC("nhac", "PAOS nhắc việc", "Gợi ý theo lịch, hạn, thời tiết"),
    SUC_KHOE("suc-khoe", "Sức khoẻ hôm nay", "Nước, nghỉ mắt, bước chân"),
    GHIM("ghim", "Ứng dụng ghim", "App của máy đã ghim vào PAOS"),
    SO("so", "Ba thẻ số", "Việc hôm nay, PAOS đang làm, thông báo mới"),
    CHIP("chip", "Lối tắt chuyên môn", "Hàng nút Kho Y khoa, NĐ30, Excel… trên ô hỏi"),
}

object HomeLayout {
    private const val PREFS = "trang_chu"
    private var loaded = false
    /** Mỗi phần tử là id khối (vd. "viec") hoặc widget của máy ("w:123"). */
    var order by mutableStateOf(HomeBlock.entries.map { it.id }); private set
    var hidden by mutableStateOf(setOf(HomeBlock.SO.id)); private set
    /** Cỡ thẻ: 0 gọn · 1 vừa (mặc định) · 2 rộng. */
    var sizes by mutableStateOf(emptyMap<String, Int>()); private set

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        val p = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cu = p.getString("thu_tu", null)
        order = parse(if (cu.isNullOrBlank() || HomeBlock.HOC.id in cu.split(',')) cu else HomeBlock.HOC.id + "," + cu)
        hidden = if (p.contains("an")) (p.getString("an", "") ?: "").split(',').filter { it.isNotBlank() }.toSet() else setOf(HomeBlock.SO.id)
        sizes = (p.getString("co", "") ?: "").split(',').mapNotNull { kv -> kv.split(':').takeIf { it.size == 2 }?.let { it[0] to (it[1].toIntOrNull()?.coerceIn(0, 2) ?: 1) } }.toMap()
    }

    fun block(id: String): HomeBlock? = HomeBlock.entries.firstOrNull { it.id == id }
    fun label(id: String): String = block(id)?.label ?: "Widget của máy"

    /** Thứ tự đã lưu; khối mới (bản sau thêm) tự nối vào cuối, id lạ bỏ qua, widget giữ nguyên. */
    fun parse(saved: String?): List<String> {
        val ok = { id: String -> HomeBlock.entries.any { it.id == id } || Regex("w:[0-9]+").matches(id) }
        val got = (saved ?: "").split(',').filter(ok).distinct()
        return got + HomeBlock.entries.map { it.id }.filter { it !in got }
    }

    private fun save(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString("thu_tu", order.joinToString(",")).putString("an", hidden.joinToString(","))
        .putString("co", sizes.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()

    fun on(id: String) = id !in hidden
    fun on(b: HomeBlock) = on(b.id)
    fun visible() = order.filter { it !in hidden }
    fun size(id: String) = sizes[id] ?: 1
    fun setSize(c: Context, id: String, v: Int) { sizes = sizes + (id to v.coerceIn(0, 2)); save(c) }
    fun move(c: Context, id: String, delta: Int) {
        val i = order.indexOf(id); val j = (i + delta).coerceIn(0, order.lastIndex)
        if (i < 0 || i == j) return
        order = order.toMutableList().apply { removeAt(i); add(j, id) }
        save(c)
    }
    fun toggle(c: Context, id: String, show: Boolean) { hidden = if (show) hidden - id else hidden + id; save(c); if (id == HomeBlock.HOC.id) com.drtamphuc.aiteam.os.hoc.NhacHoc.hen(c) }
    /** Người dùng có dùng lịch học không; dùng được cả ngoài màn hình (bóng chat, nhắc nền). */
    fun coLichHoc(c: Context): Boolean { load(c); return on(HomeBlock.HOC) }
    fun addWidget(c: Context, appWidgetId: Int) {
        val id = "w:$appWidgetId"
        if (id !in order) order = order + id
        sizes = sizes + (id to 1); save(c)
    }
    fun removeWidget(c: Context, id: String) { order = order - id; hidden = hidden - id; sizes = sizes - id; save(c) }
    fun reset(c: Context) { order = HomeBlock.entries.map { it.id } + order.filter { it.startsWith("w:") }; hidden = setOf(HomeBlock.SO.id); sizes = emptyMap(); save(c) }
}

/** Hộp "Sắp xếp Trang chủ" (trong Cài đặt): mũi tên đổi thứ tự, công tắc ẩn/hiện. Trên Trang chủ có chế độ sắp xếp trực tiếp (giữ tờ lịch). */
@Composable
fun HomeLayoutDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Sắp xếp Trang chủ") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Tờ lịch luôn ở trên cùng. Mũi tên để đổi chỗ, công tắc để ẩn/hiện. Muốn đổi cỡ thẻ hoặc thêm widget: giữ tờ lịch ở Trang chủ.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HomeLayout.order.forEachIndexed { i, id ->
                    val b = HomeLayout.block(id)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(HomeLayout.label(id), style = MaterialTheme.typography.titleSmall, color = if (HomeLayout.on(id)) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(b?.note ?: "Widget đặt từ ứng dụng khác", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton({ HomeLayout.move(context, id, -1) }, enabled = i > 0, modifier = Modifier.size(36.dp)) {
                            Lu(R.drawable.lu_arrow_left, Modifier.size(18.dp).rotate(90f), label = "Đưa ${HomeLayout.label(id)} lên")
                        }
                        IconButton({ HomeLayout.move(context, id, 1) }, enabled = i < HomeLayout.order.lastIndex, modifier = Modifier.size(36.dp)) {
                            Lu(R.drawable.lu_arrow_left, Modifier.size(18.dp).rotate(-90f), label = "Đưa ${HomeLayout.label(id)} xuống")
                        }
                        Switch(HomeLayout.on(id), { HomeLayout.toggle(context, id, it) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Xong") } },
        dismissButton = { TextButton({ HomeLayout.reset(context) }) { Text("Về mặc định") } },
    )
}


/** Hồ sơ chỉ thay các lối tắt do người dùng chọn, không thay dữ liệu hay quyền. */
object HomeProfile {
    data class Tool(val id: String, val label: String, val screen: com.drtamphuc.aiteam.os.Screen)
    data class Profile(val id: String, val label: String, val defaults: List<String>)

    val tools = listOf(
        Tool("tasks", "Việc hôm nay", com.drtamphuc.aiteam.os.Screen.TASKS),
        Tool("notes", "Ghi chú", com.drtamphuc.aiteam.os.Screen.NOTES),
        Tool("medical", "Kho Y khoa", com.drtamphuc.aiteam.os.Screen.MEDICAL),
        Tool("lesson", "Buổi học", com.drtamphuc.aiteam.os.Screen.LESSON),
        Tool("schedules", "Lịch", com.drtamphuc.aiteam.os.Screen.SCHEDULES),
        Tool("team", "Việc PAOS", com.drtamphuc.aiteam.os.Screen.TEAM),
        Tool("office", "Văn phòng", com.drtamphuc.aiteam.os.Screen.OFFICE),
        Tool("studio", "Studio", com.drtamphuc.aiteam.os.Screen.STUDIO),
        Tool("record", "Ghi âm", com.drtamphuc.aiteam.os.Screen.RECORD),
        Tool("scan", "Quét chữ", com.drtamphuc.aiteam.os.Screen.SCAN),
    )
    val profiles = listOf(
        Profile("personal", "Cá nhân", listOf("tasks", "notes", "record")),
        Profile("medical", "Y tế", listOf("medical", "schedules", "notes")),
        Profile("teaching", "Giảng dạy", listOf("lesson", "schedules", "office")),
        Profile("coding", "Lập trình", listOf("team", "notes", "office")),
        Profile("creative", "Sáng tạo", listOf("studio", "record", "notes")),
        Profile("custom", "Tự đặt", listOf("tasks", "notes")),
    )
    private const val PREFS = "ho_so_trang_chu"
    var selected by mutableStateOf<String?>(null)
        private set
    var pins by mutableStateOf<List<String>>(emptyList())
        private set
    var showCard by mutableStateOf(true)
        private set
    var customName by mutableStateOf("")
        private set

    fun displayName(id: String?): String =
        if (id == "custom") customName.ifBlank { "Tự đặt" }
        else profiles.firstOrNull { it.id == id }?.label ?: "Trang chủ của bạn"

    fun description(id: String?): String = when (id) {
        "personal" -> "Việc, ghi chú và ghi âm thường dùng"
        "medical" -> "Kho Y khoa, lịch và ghi chú"
        "teaching" -> "Buổi học, bài giảng và Văn phòng"
        "coding" -> "Việc PAOS, ghi chú và tài liệu"
        "creative" -> "Studio, ghi âm và ý tưởng"
        "custom" -> "Tự chọn công cụ xuất hiện ở lối tắt"
        else -> "Chọn một không gian phù hợp với cách bạn dùng PAOS"
    }

    fun renameCustom(context: Context, name: String) {
        customName = name.take(40)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("custom_name", customName.trim()).apply()
    }

    /** Trả mã hồ sơ đã chọn, null nếu người dùng chưa chọn. */
    fun current(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("selected", null)?.takeIf { id -> profiles.any { it.id == id } }

    fun load(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        selected = current(context)
        showCard = prefs.getBoolean("show_card", true)
        customName = prefs.getString("custom_name", "").orEmpty()
        pins = selected?.let { id ->
            if (prefs.contains("pins_$id")) {
                prefs.getString("pins_$id", "").orEmpty().split(',').filter { pin -> tools.any { it.id == pin } }.distinct()
            } else profiles.first { it.id == id }.defaults
        }.orEmpty()
    }

    fun setCardVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("show_card", visible).apply()
        showCard = visible
    }

    fun select(context: Context, id: String?) {
        if (id != null && profiles.none { it.id == id }) return
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("selected", id).apply()
        load(context)
    }

    fun toggle(context: Context, id: String, enabled: Boolean) {
        val profile = selected ?: return
        if (tools.none { it.id == id }) return
        pins = if (enabled) (pins + id).distinct() else pins - id
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("pins_$profile", pins.joinToString(",")).apply()
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HomeProfileDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Không gian Trang chủ") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Chọn lĩnh vực và ghim những công cụ bạn dùng thường xuyên.", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Hiện thẻ Không gian", Modifier.weight(1f))
                    androidx.compose.material3.Switch(HomeProfile.showCard, { HomeProfile.setCardVisible(context, it) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.FilterChip(
                        selected = HomeProfile.selected == null,
                        onClick = { HomeProfile.select(context, null) },
                        label = { Text("Tắt không gian") },
                    )
                    HomeProfile.profiles.forEach { profile ->
                        androidx.compose.material3.FilterChip(
                            selected = HomeProfile.selected == profile.id,
                            onClick = { HomeProfile.select(context, profile.id) },
                            label = { Text(profile.label) },
                        )
                    }
                }
                if (HomeProfile.selected == "custom") {
                    androidx.compose.material3.OutlinedTextField(
                        value = HomeProfile.customName,
                        onValueChange = { HomeProfile.renameCustom(context, it) },
                        label = { Text("Tên hồ sơ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (HomeProfile.selected != null) HomeProfile.tools.forEach { tool ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(tool.label, Modifier.weight(1f))
                        androidx.compose.material3.Checkbox(
                            checked = tool.id in HomeProfile.pins, modifier = Modifier.nhan(tool.label),
                            onCheckedChange = { HomeProfile.toggle(context, tool.id, it) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Xong") } },
    )
}
