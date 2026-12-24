package com.drtamphuc.aiteam.os.ui

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.drtamphuc.aiteam.R

/**
 * Widget của ứng dụng khác đặt ngay trên Trang chủ PAOS (thời tiết, lịch, ghi chú…).
 * Dùng AppWidgetHost chuẩn của Android như mọi launcher. Mọi lệnh gọi hệ thống bọc runCatching để lỗi không làm văng app.
 */
object HomeWidgets {
    const val REQ_BIND = 7701
    const val REQ_CONFIG = 7702
    private const val HOST_ID = 4242
    private var host: AppWidgetHost? = null
    private var pendingId = -1

    fun host(c: Context): AppWidgetHost = host ?: AppWidgetHost(c.applicationContext, HOST_ID).also { host = it }
    fun manager(c: Context): AppWidgetManager = AppWidgetManager.getInstance(c.applicationContext)

    fun providers(c: Context): List<AppWidgetProviderInfo> = runCatching {
        manager(c).installedProviders.sortedBy { it.loadLabel(c.packageManager).toString().lowercase() }
    }.getOrDefault(emptyList())

    fun appName(c: Context, p: AppWidgetProviderInfo): String = runCatching {
        c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(p.provider.packageName, 0)).toString()
    }.getOrDefault(p.provider.packageName)

    /** Bước 1: giữ chỗ + xin quyền gắn (hệ thống hỏi sếp một lần nếu cần). */
    fun add(a: Activity, p: AppWidgetProviderInfo): Boolean = runCatching {
        val id = host(a).allocateAppWidgetId()
        pendingId = id
        if (manager(a).bindAppWidgetIdIfAllowed(id, p.provider)) afterBind(a, id)
        else a.startActivityForResult(
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, p.provider), REQ_BIND,
        )
        true
    }.getOrDefault(false)

    private fun afterBind(a: Activity, id: Int) {
        val info = manager(a).getAppWidgetInfo(id)
        if (info?.configure != null) {
            runCatching { host(a).startAppWidgetConfigureActivityForResult(a, id, 0, REQ_CONFIG, null) }.onFailure { commit(a, id) }
        } else commit(a, id)
    }

    /** Nơi nhận widget sắp thêm: màn hình chính đặt vào trang đang mở; không có thì vào Trang chủ PAOS. */
    var dich: ((Int) -> Unit)? = null
    private fun commit(a: Activity, id: Int) { dich?.invoke(id) ?: run { HomeLayout.load(a); HomeLayout.addWidget(a, id) }; dich = null; pendingId = -1 }

    private fun cancel(a: Activity) {
        if (pendingId >= 0) runCatching { host(a).deleteAppWidgetId(pendingId) }
        pendingId = -1; dich = null
    }

    fun boId(c: Context, khoa: String) { khoa.removePrefix("w:").toIntOrNull()?.let { runCatching { host(c).deleteAppWidgetId(it) } } }

    /** Gọi từ OsActivity.onActivityResult. */
    fun onResult(a: Activity, req: Int, ok: Boolean) {
        val id = pendingId
        if (id < 0) return
        when (req) {
            REQ_BIND -> if (ok) afterBind(a, id) else cancel(a)
            REQ_CONFIG -> if (ok) commit(a, id) else cancel(a)
        }
    }

    fun remove(c: Context, layoutId: String) {
        layoutId.removePrefix("w:").toIntOrNull()?.let { runCatching { host(c).deleteAppWidgetId(it) } }
        HomeLayout.removeWidget(c, layoutId)
    }
}

private fun Context.activity(): Activity? { var c = this; while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }; return null }

/** Giữ widget cập nhật khi Trang chủ đang hiện. */
@Composable
fun WidgetHostLifecycle() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        runCatching { HomeWidgets.host(context).startListening() }
        onDispose { runCatching { HomeWidgets.host(context).stopListening() } }
    }
}

/** Một widget đã gắn, cao theo cỡ thẻ (gọn/vừa/rộng). */
@Composable
fun WidgetCard(layoutId: String, size: Int) {
    val context = LocalContext.current
    val id = layoutId.removePrefix("w:").toIntOrNull() ?: return
    val info = remember(id) { runCatching { HomeWidgets.manager(context).getAppWidgetInfo(id) }.getOrNull() }
    if (info == null) {
        Panel {
            Text("Widget này không còn (app đã gỡ hoặc máy xoá).", style = MaterialTheme.typography.bodyMedium)
            TextButton({ HomeWidgets.remove(context, layoutId) }) { Text("Bỏ khỏi Trang chủ") }
        }
        return
    }
    val h = when (size) { 0 -> 110; 2 -> 300; else -> 180 }
    val density = LocalDensity.current
    Panel {
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(h.dp),
            factory = { ctx ->
                runCatching { HomeWidgets.host(ctx).createView(ctx, id, info) }.getOrElse { android.view.View(ctx) }
            },
            update = { v ->
                runCatching {
                    val w = (v.width / density.density).toInt().coerceAtLeast(120)
                    (v as? android.appwidget.AppWidgetHostView)?.updateAppWidgetSize(null, w, h, w, h)
                }
            },
        )
    }
}

/** Widget của ứng dụng khác, vẽ kín ô được cấp trên màn hình chính. */
@Composable
fun WidgetMay(layoutId: String) {
    val context = LocalContext.current
    val id = layoutId.removePrefix("w:").toIntOrNull() ?: return
    val info = remember(id) { runCatching { HomeWidgets.manager(context).getAppWidgetInfo(id) }.getOrNull() }
    if (info == null) { Text("Widget này không còn. Giữ để bỏ.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium); return }
    val density = LocalDensity.current
    androidx.compose.foundation.layout.BoxWithConstraints {
        val w = maxWidth.value.toInt(); val h = maxHeight.value.toInt()
        AndroidView({ ctx -> runCatching { HomeWidgets.host(ctx).createView(ctx, id, info) }.getOrElse { android.view.View(ctx) } }, Modifier.size(maxWidth, maxHeight),
            update = { runCatching { (it as? android.appwidget.AppWidgetHostView)?.updateAppWidgetSize(null, w, h, w, h) } })
    }
}

/** Dải điều khiển hiện trên mỗi thẻ ở chế độ sắp xếp: kéo ⠿ hoặc mũi tên đổi chỗ, chọn cỡ, ẩn/hiện, bỏ widget. */
@Composable
fun EditStrip(id: String, index: Int, last: Int) {
    val context = LocalContext.current
    val step = with(LocalDensity.current) { 110.dp.toPx() }
    val idNow by rememberUpdatedState(id)
    var acc by remember { mutableStateOf(0f) }
    val on = HomeLayout.on(id)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "⠿", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 10.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(onDragEnd = { acc = 0f }, onDragCancel = { acc = 0f }) { _, dy ->
                        acc += dy
                        if (acc > step) { HomeLayout.move(context, idNow, 1); acc = 0f }
                        else if (acc < -step) { HomeLayout.move(context, idNow, -1); acc = 0f }
                    }
                },
            )
            Text(HomeLayout.label(id), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton({ HomeLayout.move(context, id, -1) }, enabled = index > 0, modifier = Modifier.size(36.dp)) {
                Lu(R.drawable.lu_arrow_left, Modifier.size(18.dp).rotate(90f), label = "Đưa lên")
            }
            IconButton({ HomeLayout.move(context, id, 1) }, enabled = index < last, modifier = Modifier.size(36.dp)) {
                Lu(R.drawable.lu_arrow_left, Modifier.size(18.dp).rotate(-90f), label = "Đưa xuống")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Gọn", "Vừa", "Rộng").forEachIndexed { i, t ->
                FilterChip(HomeLayout.size(id) == i, { HomeLayout.setSize(context, id, i) }, { Text(t) })
            }
            Text("", Modifier.weight(1f))
            if (id.startsWith("w:")) TextButton({ HomeWidgets.remove(context, id) }) { Text("Bỏ") }
            else Switch(on, { HomeLayout.toggle(context, id, it) })
        }
    }
}

/** Thẻ thu gọn: một dòng, chạm để mở lại cỡ Vừa. */
@Composable
fun CollapsedCard(label: String, onOpen: () -> Unit) {
    Panel(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text("Mở rộng", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun AddWidgetDialog(dich: ((Int) -> Unit)? = null, onClose: () -> Unit) {
    val context = LocalContext.current
    val list = remember { HomeWidgets.providers(context) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Thêm widget vào Trang chủ") },
        text = {
            if (list.isEmpty()) Text("Máy không báo widget nào. Cài ứng dụng có widget (thời tiết, lịch…) rồi thử lại.")
            else Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                list.forEach { p ->
                    Column(Modifier.fillMaxWidth().clickable {
                        val a = context.activity(); HomeWidgets.dich = dich
                        if (a != null && HomeWidgets.add(a, p)) onClose()
                        else android.widget.Toast.makeText(context, "Máy không cho thêm widget này", android.widget.Toast.LENGTH_SHORT).show()
                    }.padding(vertical = 8.dp)) {
                        Text(p.loadLabel(context.packageManager).toString(), style = MaterialTheme.typography.titleSmall)
                        Text(HomeWidgets.appName(context, p), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Đóng") } },
    )
}
