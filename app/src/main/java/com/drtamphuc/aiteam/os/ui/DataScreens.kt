package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.os.DueDates
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** App Ghi chú kiểu sổ tay, xem os/ui/note. */
@Composable
fun NotesScreen(repository: Repository) = com.drtamphuc.aiteam.os.ui.note.ManGhiChu(repository)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    val tasks by remember(repository) { repository.dao.taskList() }.collectAsStateWithLifecycle(emptyList())
    var title by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val today = LocalDate.now()
    var loc by rememberSaveable { mutableStateOf(com.drtamphuc.aiteam.os.ngay.LocViec.TAT_CA) }
    var timViec by rememberSaveable { mutableStateOf("") }
    val hienViec = tasks.filter { loc.khop(it.due, today, it.done) && khopTim(timViec, it.title) }

    Box(Modifier.fillMaxSize()) {
        fun xoaViec(task: com.drtamphuc.aiteam.os.data.Task) {
            scope.launch {
                repository.xoaViec(task)
                SyncWorker.soon(context)
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar("Đã xoá: ${task.title.take(40)}", "Hoàn tác", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                    repository.khoiPhucViec(task)
                    SyncWorker.soon(context)
                }
            }
        }
        Page("Việc cần làm") {
            if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) item("gop-viec") { ChonViec(false) }
            // Chung một mục: thẻ nào trống thì không để lại khoảng hở phía trên.
            item("them") { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val lichHom = remember { com.drtamphuc.aiteam.os.device.LichMay.trongNgay(ctx) }
                TheHopSapToi(lichHom)
                TheGoiYViec(repository)
                Panel {
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Việc mới") })
                    // Hạn và nút Thêm chỉ hiện khi đang gõ, để danh sách việc lên cao.
                    if (title.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({
                            val d = DueDates.date(due) ?: today
                            DatePickerDialog(
                                context, { _, y, m, day -> due = LocalDate.of(y, m + 1, day).toString() },
                                d.year, d.monthValue - 1, d.dayOfMonth,
                            ).show()
                        }) { Text("Hạn: ${DueDates.label(due, today)}") }
                        Button(
                            {
                                val t = title
                                title = ""
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch { repository.addTask(t, due); SyncWorker.soon(context) }
                            },
                            enabled = title.isNotBlank(),
                        ) { Text("Thêm") }
                    }
                }
            } }
            item("loc") {
                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.drtamphuc.aiteam.os.ngay.LocViec.entries.forEach { l ->
                        val n = tasks.count { l.khop(it.due, today, it.done) }
                        if (n == 0 && l != loc && l != com.drtamphuc.aiteam.os.ngay.LocViec.TAT_CA) return@forEach
                        androidx.compose.material3.FilterChip(loc == l, { loc = l }, label = { Text(l.nhan + " · " + n, maxLines = 1) })
                    }
                }
                if (timViec.isNotEmpty() || tasks.count { loc.khop(it.due, today, it.done) } > 8) OutlinedTextField(timViec, { timViec = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Tìm việc…") })
            }
            items(hienViec, key = { it.id }) { task ->
                if (task.done) { Panel {
                        Text(task.title, style = MaterialTheme.typography.titleSmall)
                        if (task.due.isNotBlank()) Text("Hạn đã đặt · " + com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(task.due, today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row { TextButton({
                            scope.launch {
                                repository.reopenTask(task)
                                com.drtamphuc.aiteam.os.ngay.Nhac.henViec(context, task.title, task.due)
                                SyncWorker.soon(context)
                            }
                        }) { Text("Mở lại việc") }
                        TextButton({ xoaViec(task) }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } }
                }; return@items }
                Column(Modifier.fillMaxWidth()) {
                    fun hoanThanhViec() {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            repository.completeTask(task)
                            SyncWorker.soon(context)
                            snackbar.currentSnackbarData?.dismiss()
                            val res = snackbar.showSnackbar(
                                message = "Đã xong: ${task.title.take(40)}",
                                actionLabel = "Hoàn tác",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                repository.reopenTask(task)
                                SyncWorker.soon(context)
                            }
                        }
                    }
                    val cs = MaterialTheme.colorScheme
                    val isDarkTask = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
                    val taskCardBg = if (isDarkTask) androidx.compose.ui.graphics.Color(0xFF121A17) else androidx.compose.ui.graphics.Color(0xFFFFFFFF)
                    val taskBorder = if (isDarkTask) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.09f) else cs.outlineVariant.copy(alpha = 0.55f)
                    val chipBg = if (isDarkTask) androidx.compose.ui.graphics.Color(0xFF1A2420) else androidx.compose.ui.graphics.Color(0xFFF3F6F4)
                    val swipeState = androidx.compose.material3.rememberSwipeToDismissBoxState(
                        confirmValueChange = { v ->
                            if (v == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd) {
                                hoanThanhViec()
                                true
                            } else false
                        },
                    )
                    androidx.compose.material3.SwipeToDismissBox(
                        state = swipeState,
                        enableDismissFromEndToStart = false,
                        backgroundContent = {
                            val swiping = swipeState.dismissDirection == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd
                            if (swiping) {
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                                    color = cs.primaryContainer,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Row(
                                        Modifier.fillMaxSize().padding(horizontal = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ChuHinh("✓ Đánh dấu xong", style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer)
                                    }
                                }
                            } else {
                                Box(Modifier.fillMaxSize())
                            }
                        },
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                            color = taskCardBg,
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, taskBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                            ) {
                                Checkbox(false, { hoanThanhViec() }, Modifier.nhan("Đánh dấu xong"))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(task.title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (task.due.isBlank()) {
                                        Text("Chưa có hạn", Modifier.weight(1f, false), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    } else Text(
                                        DueDates.label(task.due, today) + task.due.drop(10) + if (task.pendingSync && !com.drtamphuc.aiteam.os.Edition.chuan(context)) " · chờ gửi" else "",
                                        Modifier.weight(1f, false),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if ((DueDates.daysLeft(task.due, today) ?: 1) < 0) cs.error
                                        else cs.onSurfaceVariant,
                                    )
                                Surface(
                                    onClick = {
                                        val d = DueDates.date(task.due) ?: today
                                        DatePickerDialog(context, { _, y, m, day ->
                                            val han = LocalDate.of(y, m + 1, day).toString() + task.due.drop(10)
                                            if (han != task.due) scope.launch {
                                                repository.doiHan(task, han)
                                                com.drtamphuc.aiteam.os.ngay.Nhac.henViec(context, task.title, han)
                                                SyncWorker.soon(context)
                                            }
                                        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                                    },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = chipBg,
                                ) {
                                    Text(
                                        if (task.due.isBlank()) "Đặt hạn" else "Đổi ngày",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                                    }
                                }
                                MenuThem(task.title, listOf(Triple("Xoá việc", true, { xoaViec(task) })))
                            }
                        }
                    }
                }
            }
            if (hienViec.isEmpty()) item { TrongTrai(if (tasks.none { !it.done }) "Không còn việc nào đang chờ. Nhớ ra gì thì nhắn em một câu, em giữ và nhắc đúng giờ." else "Em không thấy việc nào trong mục này.") }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
