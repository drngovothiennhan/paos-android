package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentEnforcement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Hàng nút, thẻ chọn của cả app. Material cộng vùng chạm ẩn tới 48dp cho từng thẻ nên khi rớt dòng, khoảng dọc gấp đôi khoảng ngang.
 * Ở đây bỏ phần cộng ẩn và giữ khoảng dọc ít nhất 8dp: dọc ngang đều nhau, vẫn đủ xa để không bấm nhầm.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    maxItemsInEachRow: Int = Int.MAX_VALUE,
    content: @Composable FlowRowScope.() -> Unit,
) = CompositionLocalProvider(LocalMinimumInteractiveComponentEnforcement provides false) {
    androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement,
        if (verticalArrangement.spacing < 8.dp) Arrangement.spacedBy(8.dp) else verticalArrangement, maxItemsInEachRow, content)
}
