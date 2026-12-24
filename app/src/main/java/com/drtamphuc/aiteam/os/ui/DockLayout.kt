package com.drtamphuc.aiteam.os.ui

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.Screen

internal object DockLayout {
    private const val LIMIT = 3
    private var saved by mutableStateOf<List<Screen>?>(null)
    private var loaded = false

    val options = listOf(
        Triple(Screen.ASSISTANT, "Trợ lý", R.drawable.ap_tro_ly),
        Triple(Screen.TEAM, "Việc PAOS", R.drawable.ap_viec),
        Triple(Screen.OFFICE, "Văn phòng", R.drawable.ap_van_phong),
        Triple(Screen.NOTES, "Ghi chú", R.drawable.ap_ghi_chu),
        Triple(Screen.TASKS, "Sổ việc", R.drawable.ap_viec_hom_nay),
        Triple(Screen.INBOX, "Thông báo", R.drawable.ap_thong_bao),
        Triple(Screen.MEDICAL, "Y khoa", R.drawable.ap_y_khoa),
        Triple(Screen.TOOLS, "Công cụ", R.drawable.ap_cong_cu),
        Triple(Screen.LESSON, "Buổi học", R.drawable.ap_cuoc_hop),
    )

    private fun prefs(context: Context) = context.getSharedPreferences("paos_dock", Context.MODE_PRIVATE)

    private fun load(context: Context) {
        if (loaded) return
        saved = prefs(context).getString("screens", null)?.split(',')?.mapNotNull { route ->
            options.firstOrNull { it.first.route == route }?.first
        }?.distinct()?.take(LIMIT)
        loaded = true
    }

    fun selected(context: Context, standard: Boolean): List<Screen> {
        load(context)
        return saved ?: if (standard) listOf(Screen.ASSISTANT, Screen.TOOLS, Screen.TASKS)
        else listOf(Screen.ASSISTANT, Screen.TEAM, Screen.OFFICE)
    }

    fun tabs(context: Context, standard: Boolean) = buildList {
        add(Triple(Screen.HOME, "Hôm nay", R.drawable.ap_hom_nay))
        (if (com.drtamphuc.aiteam.os.launcher.CheDo.doc(context)) listOf(Screen.ASSISTANT, Screen.TASKS, Screen.NOTES) else selected(context, standard)).forEach { screen -> options.firstOrNull { it.first == screen }?.let { add(it) } }
        add(Triple(Screen.APPS, "Thêm", R.drawable.ap_them))
    }

    fun save(context: Context, screens: List<Screen>) {
        prefs(context).edit().putString("screens", screens.joinToString(",") { it.route }).apply()
        saved = screens
    }
}

@Composable
internal fun DockDialog(close: () -> Unit) {
    val context = LocalContext.current
    val active = DockLayout.selected(context, Edition.chuan(context))
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Thanh điều hướng") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                Text("Chọn tối đa 3 mục và dùng mũi tên để đổi thứ tự.", style = MaterialTheme.typography.bodySmall)
                val ordered = active.mapNotNull { screen -> DockLayout.options.firstOrNull { it.first == screen } } +
                    DockLayout.options.filter { it.first !in active }
                ordered.forEach { (screen, label, hinh) ->
                    val index = active.indexOf(screen)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = index >= 0,
                            enabled = index >= 0 || active.size < 3, modifier = Modifier.nhan(label),
                            onCheckedChange = { DockLayout.save(context, if (it) active + screen else active - screen) },
                        )
                        HinhApp(hinh, 32.dp); Text(label, Modifier.weight(1f).padding(start = 10.dp))
                        if (index > 0) TextButton(
                            onClick = {
                                val reordered = active.toMutableList()
                                java.util.Collections.swap(reordered, index, index - 1)
                                DockLayout.save(context, reordered)
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { ChuHinh("↑ Lên") }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Xong") } },
    )
}

/** Thanh dưới: chữ theo cỡ người dùng chọn, mọi mục cùng một cỡ; chỉ thu vừa đủ khi nhãn dài nhất không lọt. */
@Composable
internal fun ThanhDuoi(tabs: List<Triple<Screen, String, Int>>, dang: (Screen) -> Boolean, nen: androidx.compose.ui.graphics.Color, mo: (Screen) -> Unit) {
    val cs = MaterialTheme.colorScheme; val den = androidx.compose.ui.platform.LocalDensity.current; val do_ = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        val rong = constraints.maxWidth - with(den) { 11.dp.toPx() } * tabs.size
        val goc = MaterialTheme.typography.labelMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        // Nhãn dài được ô rộng hơn nhãn ngắn, nhờ vậy cỡ chữ lớn vẫn hiện đủ mà không phải thu lại.
        val (kieu, phan) = androidx.compose.runtime.remember(rong, goc, tabs, den) {
            val dai = tabs.map { do_.measure(it.second, goc, softWrap = false, maxLines = 1).size.width.toFloat() }; val tong = dai.sum(); val ti = minOf(1f, rong / tong * 0.99f)
            val toiThieu = with(den) { 52.dp.toPx() }; val o = dai.map { maxOf(it * ti, toiThieu) }; val du = (constraints.maxWidth - o.sum()) / tabs.size
            goc.copy(fontSize = goc.fontSize * ti) to o.map { (it + du).coerceAtLeast(1f) }
        }
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, (man, ten, hinh) ->
                val chon = dang(man); val mau = if (chon) cs.primary else cs.onSurfaceVariant
                Column(Modifier.weight(phan[i]).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).selectable(chon, role = androidx.compose.ui.semantics.Role.Tab) { mo(man) }.padding(top = 6.dp, bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.foundation.layout.Box(Modifier.background(if (chon) nen else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) { HinhApp(hinh, 36.dp) }
                    androidx.compose.material3.Text(ten, Modifier.padding(top = 1.dp), color = mau, style = kieu, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
