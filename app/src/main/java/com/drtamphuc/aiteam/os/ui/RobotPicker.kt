package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val weekdays = listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ nhật")

/** Một cài đặt cho robot ở Trợ lý, bóng chat và widget. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RobotPickerPanel() {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(context) { RobotLook.load(context) }
    var chosen by remember { mutableStateOf<RobotFace?>(null) }
    var expression by remember { mutableStateOf(Expr.VUI) }
    var showExpressions by remember { mutableStateOf(false) }
    val active = RobotLook.face
    val selection = RobotLook.selection
    val preview = chosen ?: active
    val tint = Look.skin.robot

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Robot trợ lý", style = MaterialTheme.typography.titleMedium)
            Text("Đang dùng ${active.label} · ${selection.mode.label}", style = MaterialTheme.typography.bodyMedium)
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RobotMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selection.mode == mode,
                        onClick = {
                            RobotLook.setMode(context, mode)
                            chosen = null
                        },
                        label = { Text(mode.label) },
                    )
                }
            }
            Text(
                when (selection.mode) {
                    RobotMode.FIXED -> "Chạm một bạn bên dưới là đổi ngay ở mọi nơi."
                    RobotMode.WEEKDAY -> "Mỗi ngày dùng robot theo lịch bên dưới."
                    RobotMode.RANDOM -> "Mỗi tuần xáo trộn bảy robot. Robot giữ nguyên suốt ngày."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.size(116.dp)) { drawRobot(preview, expression, tint) }
                Text(preview.label, style = MaterialTheme.typography.titleMedium)
                Box {
                    OutlinedButton(onClick = { showExpressions = true }) { Text("Biểu cảm · ${expression.label}") }
                    DropdownMenu(expanded = showExpressions, onDismissRequest = { showExpressions = false }) {
                        Expr.entries.forEach { expr ->
                            DropdownMenuItem(
                                text = { Text(expr.label) },
                                onClick = {
                                    expression = expr
                                    showExpressions = false
                                },
                            )
                        }
                    }
                }
            }

            FlowRow(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (RobotFace.entries - RobotFace.TUAN.toSet() + RobotFace.TUAN).forEach { model ->
                    val selected = preview == model
                    val cardShape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.width(82.dp)
                            .clip(cardShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                            )
                            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, cardShape)
                            .selectable(selected, role = Role.RadioButton, onClick = { RobotLook.set(context, model); chosen = null })
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.size(56.dp)) { drawRobot(model, Expr.VUI, tint) }
                        Text(model.label, style = MaterialTheme.typography.labelLarge)
                        if (selection.mode == RobotMode.WEEKDAY && model in RobotFace.TUAN) {
                            Text(weekdays[model.ordinal], style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
