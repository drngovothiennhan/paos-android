package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drtamphuc.aiteam.os.lesson.TroGiang
import com.drtamphuc.aiteam.os.record.RecorderService

/** Con dấu "họp": nhận diện của màn Cuộc họp, cùng đỏ chu sa với dấu son đóng lên điểm trọng tâm. */
@Composable
fun ConDau(modifier: Modifier = Modifier) {
    Box(modifier.size(30.dp).clip(RoundedCornerShape(5.dp)).background(ChuSa), contentAlignment = Alignment.Center) {
        Text("họp", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** Đầu màn: tên màn kèm con dấu, hai mục chuyển bằng chữ có gạch chân chu sa ở mục đang mở. */
@Composable
fun TieuDeHop(tab: Int, soDaLuu: Int, onTab: (Int) -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp)) {
        DauTrang("Buổi học & họp")
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            listOf("Buổi mới", if (soDaLuu > 0) "Đã lưu ($soDaLuu)" else "Đã lưu").forEachIndexed { i, ten ->
                val chon = tab == i
                Column(Modifier.clickable { onTab(i) }.padding(vertical = 8.dp).semantics { role = Role.Tab; selected = chon }) {
                    Text(ten, style = MaterialTheme.typography.titleSmall, fontWeight = if (chon) FontWeight.Bold else FontWeight.Normal,
                        color = if (chon) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.padding(top = 4.dp).height(3.dp).width(if (chon) 28.dp else 0.dp).background(ChuSa))
                }
            }
        }
    }
}

/** Ô chọn giấy: vẽ đúng mặt giấy (trắng, chấm, kẻ ngang) hoặc ô PDF, để chọn bằng mắt thay vì đọc chữ. */
@Composable
fun OGiay(nhan: String, kieu: GiayTrang.Kieu?, chon: Boolean, onClick: () -> Unit) {
    val vien = if (chon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier.width(76.dp).clickable(onClick = onClick).semantics { role = Role.RadioButton; selected = chon; contentDescription = nhan },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(76.dp, 98.dp).clip(RoundedCornerShape(4.dp)).background(Color.White).border(if (chon) 2.dp else 1.dp, vien, RoundedCornerShape(4.dp))) {
            Canvas(Modifier.matchParentSizeCompat()) {
                val c = Color(0xFFB3BDB7)
                when (kieu) {
                    GiayTrang.Kieu.CHAM -> { var y = 12.dp.toPx(); while (y < size.height - 8.dp.toPx()) { var x = 10.dp.toPx(); while (x < size.width - 6.dp.toPx()) { drawCircle(c, 1.1.dp.toPx(), Offset(x, y)); x += 11.dp.toPx() }; y += 11.dp.toPx() } }
                    GiayTrang.Kieu.KE -> { var y = 18.dp.toPx(); while (y < size.height - 8.dp.toPx()) { drawLine(c, Offset(8.dp.toPx(), y), Offset(size.width - 8.dp.toPx(), y), 1.dp.toPx()); y += 12.dp.toPx() } }
                    GiayTrang.Kieu.TRON -> {}
                    null -> drawRoundRect(Color(0xFFE6ECE8), Offset(10.dp.toPx(), 12.dp.toPx()), Size(size.width - 20.dp.toPx(), 22.dp.toPx()), CornerRadius(2.dp.toPx()))
                }
            }
            if (kieu == null) Text("PDF", Modifier.align(Alignment.Center), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (chon) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(10.dp).background(ChuSa, RoundedCornerShape(2.dp)))
        }
        Text(nhan, style = MaterialTheme.typography.labelMedium, color = if (chon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.size(76.dp, 98.dp))

/** Sóng âm sống: các vạch chạy từ phải sang trái theo mức tiếng đang thu; đứng yên khi tạm dừng. */
@Composable
fun SongAm(chay: Boolean, modifier: Modifier = Modifier) {
    val muc: SnapshotStateList<Float> = remember { mutableStateListOf<Float>().also { l -> repeat(22) { l.add(0.06f) } } }
    LaunchedEffect(chay) {
        if (!chay) return@LaunchedEffect
        RecorderService.level.collect { v -> muc.removeAt(0); muc.add(v.coerceIn(0.06f, 1f)) }
    }
    val mauVach = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(66.dp, 26.dp)) {
        val w = size.width / muc.size
        muc.forEachIndexed { i, v ->
            val h = (size.height * v).coerceAtLeast(2.dp.toPx())
            drawRoundRect(mauVach.copy(alpha = if (chay) 0.35f + 0.65f * i / muc.size else 0.25f), Offset(i * w + w * 0.2f, (size.height - h) / 2), Size(w * 0.6f, h), CornerRadius(w * 0.3f))
        }
    }
}

/** Chấm đỏ nhấp nháy khi đang thu: một chuyển động duy nhất báo "đang ghi". */
@Composable
fun ChamGhi(dang: Boolean) {
    val a = if (dang) {
        val t = rememberInfiniteTransition(label = "ghi")
        t.animateFloat(1f, 0.25f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a").value
    } else 1f
    Box(Modifier.size(10.dp).alpha(a).background(if (dang) ChuSa else MaterialTheme.colorScheme.outline, CircleShape))
}
