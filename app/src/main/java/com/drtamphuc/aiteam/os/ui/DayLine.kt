package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.Task
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

/** Một mốc có giờ trong ngày (việc có hạn giờ, lịch). */
/** [end]: phút kết thúc; việc không có giờ kết thúc coi như kéo dài 15 phút. */
data class DayEvent(val minutes: Int, val title: String, val end: Int = minutes + 15)

object DayLine {
    fun hanHomNay(tasks: List<Task>, today: LocalDate): Int =
        tasks.count { !it.done && it.due.take(10) == today.toString() }

    /** "Chào buổi tối, sếp Nhân" → ("Chào buổi tối", "sếp Nhân"); câu không có dấu phẩy thì giữ một dòng. */
    fun tachLoiChao(s: String): Pair<String, String> {
        val i = s.indexOf(", ")
        return if (i in 1..28 && i + 2 < s.length) s.take(i) to s.drop(i + 2).replaceFirstChar { it.uppercase() } else "" to s
    }

    fun nhanCaNgay(viec: Int, lich: Int): String = listOfNotNull(
        if (viec > 0) "$viec việc đến hạn chưa định giờ" else null,
        if (lich > 0) "$lich sự kiện cả ngày" else null,
    ).joinToString(" · ")

    /** Việc hôm nay có giờ cụ thể → mốc trên dòng ngày; việc chỉ có ngày → đếm riêng "cả ngày". */
    fun events(tasks: List<Task>, today: LocalDate): Pair<List<DayEvent>, Int> {
        val key = today.toString()
        val timed = mutableListOf<DayEvent>()
        var allDay = 0
        tasks.forEach { t ->
            if (t.done || !t.due.startsWith(key)) return@forEach
            val hh = t.due.getOrNull(11)?.let { t.due.substring(11, minOf(13, t.due.length)).toIntOrNull() }
            val mm = if (t.due.length >= 16) t.due.substring(14, 16).toIntOrNull() else null
            if (hh != null && mm != null && hh in 0..23 && mm in 0..59) timed += DayEvent(hh * 60 + mm, t.title) else allDay++
        }
        return timed.sortedBy { it.minutes } to allDay
    }

    /** Mốc cần nhìn lúc này: việc sắp tới trong 15 phút, rồi tới việc đang diễn ra, rồi mốc kế tiếp. */
    fun next(events: List<DayEvent>, nowMin: Int): DayEvent? =
        events.firstOrNull { it.minutes in nowMin..nowMin + 15 } ?: events.firstOrNull { it.end >= nowMin }

    fun remaining(minutes: Int, nowMin: Int, end: Int = minutes + 15): String {
        val m = minutes - nowMin
        return when {
            m == 0 -> "đến giờ"
            m < 0 && end > minutes + 15 -> (end - nowMin).let { c -> if (c < 60) "đang diễn ra, còn $c phút" else "đang diễn ra, còn ${c / 60} giờ ${c % 60} phút" }
            m < 0 -> "đã bắt đầu ${-m} phút"
            m < 60 -> "còn $m phút"
            else -> "còn ${m / 60} giờ ${m % 60} phút"
        }
    }
}

/**
 * Điểm nhấn duy nhất của Trang chủ: "dòng ngày". Một thước 6h–22h có vạch "bây giờ" chạy thật và các mốc việc/lịch,
 * phía trên là việc kế tiếp bằng chữ số lớn. Trả lời đúng câu hỏi đầu ngày của sếp: "tiếp theo tôi phải làm gì, còn bao lâu?".
 */
@Composable
fun DayLineHero(
    weekday: String, dateLine: String, lunar: String, greeting: String, status: String,
    events: List<DayEvent>, allDay: Int, unread: Int, online: Boolean, wide: Boolean,
    robot: @Composable () -> Unit, onBell: () -> Unit, onSettings: () -> Unit,
    canh: Canh = NenTroi.canh(KieuNen.TU_DONG, Troi.NANG, 9), onNen: () -> Unit = {}, weather: String = "",
    lichCaNgay: Int = 0,
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalTime.now(); delay(30_000) } }
    val nowMin = now.hour * 60 + now.minute
    val next = DayLine.next(events, nowMin)
    val deep = Color(canh.dam)
    val soft = Color.White.copy(alpha = 0.78f)
    val amber = Color(0xFFFFB38A)
    val shell = RoundedCornerShape(28.dp)
    TheKinh(canh, modifier = Modifier.shadow(14.dp, shell), veMat = false) {
        if (!canh.phang) Canvas(Modifier.matchParentSize()) {
            val corner = CornerRadius(28.dp.toPx())
            drawRect(Brush.verticalGradient(
                0f to Color(0xAA07192C),
                0.48f to Color(0x90061830),
                1f to Color(0xDB071526),
            ))
            val light = Offset(size.width * .82f, size.height * .36f)
            drawCircle(
                Brush.radialGradient(listOf(Color(0x8081E7FF), Color(0x2664BAFF), Color.Transparent), light, size.width * 0.55f),
                radius = size.width * 0.55f, center = light,
            )
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xDDC9F4FF), Color(0x285FBAF9), Color(0xC087C6F4))),
                cornerRadius = corner, style = Stroke(2.dp.toPx()),
            )
            val inset = 4.dp.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color.Transparent, Color(0x498ECFFF))),
                topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = CornerRadius(corner.x - inset), style = Stroke(1.dp.toPx()),
            )
        }
        // Ba hàng, đọc từ trên xuống là đủ: ai chào và hôm nay ngày gì, mấy giờ và việc kế, rồi dòng ngày khi có lịch.
        Column(Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                robot()
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    // Lời chào tách sẵn thành hai dòng ngắn, cỡ chữ nào cũng không gãy giữa câu.
                    val (dau, ten) = DayLine.tachLoiChao(greeting)
                    if (dau.isNotBlank()) Text(dau, style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ten, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!online) Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(amber, CircleShape)); Spacer(Modifier.width(6.dp))
                        Text(LoiPaos.trangThai(com.drtamphuc.aiteam.os.Edition.chuan(androidx.compose.ui.platform.LocalContext.current), false), style = MaterialTheme.typography.labelMedium, color = soft)
                    }
                }
                IconButton(onNen, Modifier.size(40.dp)) { Lu(R.drawable.lu_wand_sparkles, Modifier.size(19.dp), tint = soft, label = "Đổi kiểu nền") }
                IconButton(onBell, Modifier.size(40.dp)) {
                    Box {
                        Lu(R.drawable.lu_bell, Modifier.size(20.dp), tint = Color.White, label = "Thông báo")
                        if (unread > 0) Box(Modifier.align(Alignment.TopEnd).size(9.dp).background(amber, CircleShape))
                    }
                }
                IconButton(onSettings, Modifier.size(40.dp)) { Lu(R.drawable.lu_settings, Modifier.size(19.dp), tint = soft, label = "Cài đặt") }
            }
            // Hàng cố định: đồng hồ, ngày, thời tiết. Chữ dài nằm ở các dòng riêng bên dưới nên không đẩy lệch hàng này.
            Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FlipTile("%02d".format(now.hour), Modifier.width(if (wide) 84.dp else 54.dp), wide)
                FlipTile("%02d".format(now.minute), Modifier.width(if (wide) 84.dp else 54.dp), wide)
                Column(Modifier.weight(1f).padding(start = 7.dp)) {
                    Text(weekday, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(dateLine, style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (weather.isNotBlank() || !canh.phang) Column(Modifier.widthIn(max = 84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!canh.phang) Canvas(Modifier.size(if (wide) 60.dp else 42.dp)) {
                        val r = size.width
                        fun p(x:Float,y:Float) = Offset(x*r,y*r)
                        if (canh.mua == 0 && !canh.tuyet) {
                            val c = p(.66f,.39f)
                            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFDC85),Color.Transparent),c,r*.52f),r*.52f,c)
                            drawCircle(Brush.radialGradient(if (canh.dem) listOf(Color.White,Color(0xFF9DC4F8)) else listOf(Color(0xFFFFFBE6),Color(0xFFFFAC20)),p(.57f,.27f),r*.4f),r*.27f,c)
                        }
                        if (canh.may > 0 || canh.mua > 0 || canh.tuyet || canh.suong) {
                            val shadow = Color(0xFF859CB9)
                            val gradient = Brush.verticalGradient(listOf(Color.White,Color(0xFFE4F3FF),shadow),r*.34f,r*.84f)
                            drawCircle(gradient,r*.26f,p(.43f,.59f))
                            drawCircle(gradient,r*.18f,p(.21f,.67f))
                            drawCircle(gradient,r*.2f,p(.69f,.65f))
                            drawRect(gradient,p(.21f,.6f),Size(r*.48f,r*.25f))
                            if (canh.mua>0) for (i in 1..3) drawLine(Color(0xFF6ADEFF),p(.2f*i+.08f,.87f),p(.2f*i,.98f),r*.04f,StrokeCap.Round)
                        }
                    }
                    // Giữ sẵn chỗ khi chưa tải xong thời tiết, có số rồi thẻ không nhảy.
                    Text(weather.substringBefore(',').ifBlank { " " }, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(Modifier.fillMaxWidth().padding(end = 4.dp)) {
                val caNgay = DayLine.nhanCaNgay(allDay, lichCaNgay)
                if (next != null) {
                    Text("%02d:%02d  ".format(next.minutes / 60, next.minutes % 60) + next.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOf(DayLine.remaining(next.minutes, nowMin, next.end), caNgay).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = amber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    // Buổi học tan rồi thì đã gỡ khỏi [events]: vẫn phải nói là "đã xong", không phải "chưa có lịch".
                    Text(if (events.isEmpty() && com.drtamphuc.aiteam.os.hoc.KetThucLop.khoaXong(androidx.compose.ui.platform.LocalContext.current).isEmpty()) "Hôm nay chưa có lịch theo giờ" else "Đã xong lịch hôm nay",
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOf(caNgay, status.substringBefore(" Trời ").trimEnd('.')).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(lunar, style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (events.isNotEmpty()) Column {
            Canvas(Modifier.fillMaxWidth().height(26.dp).padding(end = 8.dp)) {
                val padX = 8.dp.toPx(); val w = size.width - 2 * padX; val cy = size.height / 2
                fun x(min: Int) = padX + w * ((min.coerceIn(360, 1320) - 360) / 960f)
                val track = 5.dp.toPx()
                drawLine(Color(0x80010E23), Offset(padX, cy + 2.dp.toPx()), Offset(padX + w, cy + 2.dp.toPx()), track + 3.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.26f), Offset(padX, cy), Offset(padX + w, cy), track, StrokeCap.Round)
                val nx = x(nowMin)
                drawLine(Color.White.copy(alpha = 0.92f), Offset(padX, cy), Offset(nx, cy), track, StrokeCap.Round)
                events.forEach { e ->
                    val c = Offset(x(e.minutes), cy)
                    if (e === next) { drawCircle(amber, 9.dp.toPx(), c); drawCircle(deep, 4.dp.toPx(), c) }
                    else drawCircle(Color.White.copy(alpha = if (e.minutes < nowMin) 0.45f else 0.95f), 5.dp.toPx(), c)
                }
                drawCircle(Color.White, 8.dp.toPx(), Offset(nx, cy)); drawCircle(deep, 3.dp.toPx(), Offset(nx, cy))
            }
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("6h", "10h", "14h", "18h", "22h").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = soft) }
            }
            }
        }
    }
}

@Composable
private fun FlipTile(value: String, modifier: Modifier, wide: Boolean) {
    val tilt = remember { androidx.compose.animation.core.Animatable(0f) }
    var previous by remember { mutableStateOf(value) }
    if (LocalAnimations.current) LaunchedEffect(value) {
        if (previous != value) {
            previous = value
            tilt.snapTo(-80f)
            tilt.animateTo(0f, androidx.compose.animation.core.tween(320))
        }
    }
    val shape = RoundedCornerShape(10.dp)
    Box(modifier.height(if (wide) 80.dp else 54.dp).graphicsLayer {
        rotationX = tilt.value
        cameraDistance = 12f * density
    }.shadow(6.dp, shape).clip(shape).background(Brush.verticalGradient(
        0f to Color.White, .49f to Color(0xFFD5DFE9), .51f to Color(0xFFFDFEFF), 1f to Color(0xFFE2EAF2))),
        contentAlignment = Alignment.Center) {
        Text(value, color = Color(0xFF152D43), fontWeight = FontWeight.Bold,
            // Khung cố định theo dp nên cỡ số cũng theo dp: chữ hệ thống lớn không làm số bị cắt.
            fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { (if (wide) 50.dp else 34.dp).toSp() }, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum",letterSpacing = (-2).sp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x60000D23)))
    }
}
