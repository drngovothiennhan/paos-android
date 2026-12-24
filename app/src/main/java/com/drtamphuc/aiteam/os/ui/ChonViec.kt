package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.Screen

/** Việc của mình và việc PAOS tự chạy nằm chung một chỗ, đổi qua lại bằng một chạm. */
@Composable
internal fun ChonViec(tuChay: Boolean) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FilterChip(!tuChay, { if (tuChay) OsNav.go?.invoke(Screen.TASKS) }, { Text("Việc của tôi") })
    FilterChip(tuChay, { if (!tuChay) OsNav.go?.invoke(Screen.SCHEDULES) }, { Text("PAOS tự chạy") })
}
