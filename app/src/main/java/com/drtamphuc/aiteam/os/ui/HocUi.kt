package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.hoc.KyThi
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TheOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Đổi mỗi lần lưu thời khoá biểu để các màn đang mở đọc lại. */
internal object HocState { var tick by mutableIntStateOf(0) }

/** Mọi màn đang hiện lịch đọc lại. */
internal fun lamMoiLich() { HocState.tick++; LichMayState.tick++ }

private fun khiNao(den: LocalDateTime, luc: LocalDateTime): String = when (ChronoUnit.DAYS.between(luc.toLocalDate(), den.toLocalDate())) {
    0L -> "Hôm nay"; 1L -> "Ngày mai"; in 2L..6L -> ThoiKhoaBieu.tenThu(den.dayOfWeek.value)
    else -> "${ThoiKhoaBieu.tenThu(den.dayOfWeek.value)} ${den.dayOfMonth}/${den.monthValue}"
}

/**
 * Việc học trong một thẻ: buổi kế tiếp (bấm là vào màn ghi bài, tên môn điền sẵn), kỳ thi gần nhất, thẻ ôn đến hạn.
 * Tất cả tính trên máy, dùng được khi mất mạng. Không có gì để nói thì bản chuẩn hiện lời mời, bản đã nối máy chủ ẩn hẳn.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TheHoc(viec: List<Task>, go: (Screen) -> Unit, luonHien: Boolean = false) {
    val context = LocalContext.current
    val luc by produceState(LocalDateTime.now()) { while (true) { kotlinx.coroutines.delay(60_000); value = LocalDateTime.now() } }
    val nhip = remember(HocState.tick) { NhipHoc.tai(context) }
    val mach = rememberMachHoc()
    val the = remember(mach, luc.toLocalDate()) { com.drtamphuc.aiteam.os.hoc.MachHoc.the(mach).count { TheOn.denHan(context, it.first, it.second, luc.toLocalDate()) } }
    val dang = nhip.dangHoc(luc)
    val sap = if (dang == null) nhip.keTiep(luc) else null
    val thiTruong = nhip.thiKe(luc)
    val thi = KyThi.gan(viec, luc.toLocalDate())
    val trong = dang == null && sap == null && thi == null && thiTruong == null && the == 0
    if (!HomeLayout.coLichHoc(context) || trong && (!luonHien || nhip.trong)) return
    val dangDienRa = dang != null && luc.hour * 60 + luc.minute >= dang.bd
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaosIconBadge(icon = R.drawable.lu_book_open, size = 34.dp, iconSize = 17.dp)
            Text(if (dangDienRa) "Đang diễn ra" else if (dang != null) "Sắp diễn ra" else if (sap != null) "Buổi học kế tiếp" else "Học tập", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            TextButton({ HomeLayout.toggle(context, HomeBlock.HOC.id, false); android.widget.Toast.makeText(context, "Đã ẩn lịch học. Cần lại thì nói \"hiện lịch học\".", android.widget.Toast.LENGTH_LONG).show() }) { Text("Ẩn") }
            TextButton({ go(Screen.HIU) }) { Text(if (nhip.trong) "Thêm lịch học" else "Lịch học") }
        }
        if (trong) Text("Nối Google Lịch mà One Uni đồng bộ, hoặc dán lịch lớp gửi trên Zalo, PAOS nhắc trước giờ học 30 phút và mở sẵn màn ghi bài. Chạy cả khi mất mạng.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val b = dang ?: sap?.first
        if (b != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text((if (b.thi) "Thi " else "") + b.mon, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val phut = luc.hour * 60 + luc.minute
                val khi = if (dang != null) (if (phut >= b.bd) "" else "Còn ${b.bd - phut} phút") else khiNao(sap!!.second, luc)
                Text(listOf(khi, b.gio(), b.cho()).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = mauHinhThuc(b))
            }
            if (dang != null && !dang.thi) Button({ go(Screen.LESSON) }) { Text("Ghi bài") }
        }
        if (dang != null && dangDienRa) androidx.compose.material3.OutlinedButton({
            com.drtamphuc.aiteam.os.hoc.KetThucLop.bam(context, dang); lamMoiLich()
        }) { Text("Đã kết thúc") }
        // Lời đã dặn cho đúng buổi này nằm ngay dưới buổi học, bỏ được bằng một chạm.
        if (b != null && !b.thi) {
            val nBuoi = if (dang != null) luc.toLocalDate() else sap!!.second.toLocalDate()
            val dan = remember(HocState.tick, b) { com.drtamphuc.aiteam.os.ngay.LoiDan.cho(context, nBuoi, b) }
            if (dan != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text((dan.viec(b.truc).map { it.nhan } + listOf(dan.nhac)).filter { it.isNotBlank() }.joinToString(", ").let { if (it.isBlank()) "Em nhớ lời dặn cho buổi ${if (b.truc) "học tại lớp" else "trực tuyến"}, buổi này chưa dặn gì." else "Em nhớ: $it." }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton({ com.drtamphuc.aiteam.os.ngay.LoiDan.bo(context, dan.khoa); lamMoiLich() }) { Text("Bỏ") }
            }
        }
        // Trước giờ học: bài lần trước của đúng môn này để xem lại, một chạm là mở.
        if (b != null && !dangDienRa) com.drtamphuc.aiteam.os.hoc.MachHoc.baiTruoc(b.mon, mach)?.let { bai ->
            androidx.compose.material3.AssistChip({ moBai(bai, go) }, { Text("Xem lại bài ${bai.ngay.dayOfMonth}/${bai.ngay.monthValue}") })
        }
        if (b != null && b.truc && (dang != null || sap!!.second.toLocalDate() == luc.toLocalDate())) NutVaoLop(b.mon, b.link)
        thiTruong?.takeIf { it.first != b || dang != null }?.let { (t, den) ->
            val con = ChronoUnit.DAYS.between(luc.toLocalDate(), den.toLocalDate())
            Text("${KyThi.nhan(con)} thi ${t.mon} · ${t.gio()} · ${t.noi}".trimEnd(' ', '·'), style = MaterialTheme.typography.bodyMedium,
                color = if (con <= 3) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        thi?.let { (t, con) ->
            Text("${KyThi.nhan(con)}: ${t.title}", style = MaterialTheme.typography.bodyMedium,
                color = if (con <= 3) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (the > 0) TextButton({ go(Screen.SANG) }) { Text("Ôn $the thẻ đến hạn") }
            thi?.let { (t, con) ->
                TextButton({
                    Handoff.text = "Lập kế hoạch ôn cho: ${t.title}. ${KyThi.nhan(con)}. Chia theo từng ngày, mỗi ngày tối đa 2 giờ, có buổi tự kiểm tra. Dạng bảng."
                    go(Screen.ASSISTANT)
                }) { Text("Lập kế hoạch ôn") }
            }
        }
    }
}

/** Hỏi máy chủ bot ghi bài đã rời phòng chưa, chỉ khi hôm nay có buổi học đã bắt đầu. */
@Composable
internal fun TheoDoiTanHoc() {
    val context = LocalContext.current
    LaunchedEffect(HocState.tick) {
        if (Edition.chuan(context) || !com.drtamphuc.aiteam.WidgetApiClient.canCall(context)) return@LaunchedEffect
        while (true) {
            val doi = withContext(Dispatchers.IO) { runCatching {
                val luc = LocalDateTime.now(); val n = luc.toLocalDate(); val p = luc.hour * 60 + luc.minute
                val buoi = NhipHoc.tai(context).ngay(n).filter { p >= it.bd && p < it.kt + 180 }
                if (buoi.isEmpty()) false else {
                    val KT = com.drtamphuc.aiteam.os.hoc.KetThucLop
                    KT.ghep(context, KT.tuPhien(buoi, n, KT.docPhien(com.drtamphuc.aiteam.os.data.Api(context).getObject("/api/hop-online/ds").optJSONArray("items")), System.currentTimeMillis()))
                }
            }.getOrDefault(false) }
            if (doi) lamMoiLich()
            kotlinx.coroutines.delay(30_000)
        }
    }
}

/** Bot đã rời phòng: báo giờ kết thúc ngay chỗ thẻ buổi học, người học tự ẩn hoặc xoá. */
@Composable
internal fun TheTanHoc(ds: List<com.drtamphuc.aiteam.os.hoc.KetThucLop.Muc>, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val mach = rememberMachHoc()
    val KT = com.drtamphuc.aiteam.os.hoc.KetThucLop
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { ds.forEach { m ->
        val bai = mach.firstOrNull { it.ngay == java.time.LocalDate.now() && com.drtamphuc.aiteam.os.hoc.MachHoc.cungMon(it.ten, m.mon) }
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PaosIconBadge(icon = R.drawable.lu_book_open, size = 34.dp, iconSize = 17.dp)
                Text("Buổi học kết thúc lúc ${m.gio()}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
            Text(m.mon, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (m.xong) "PAOS đã rời phòng. Biên bản và tóm tắt đã lưu trong Ghi chú." else "PAOS đã rời phòng, đang lập biên bản và tóm tắt.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (m.xong) Button({ bai?.let { moBai(it, go) } ?: go(Screen.NOTES) }) { Text("Xem biên bản") }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                TextButton({ KT.an(context, m.khoa); lamMoiLich() }) { Text("Ẩn") }
                TextButton({ KT.xoa(context, m.khoa); lamMoiLich() }) { Text("Xoá") }
            }
        }
        if (bai != null) {
            BangTheOn(remember(bai) { com.drtamphuc.aiteam.os.hoc.MachHoc.the(listOf(bai)) }, "Ôn bài vừa học")
        }
    } }
}

/** Vào lớp trực tuyến: có liên kết đã lưu thì mở thẳng, chưa có thì mở One Uni để lấy và dán vào một lần cho cả môn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NutVaoLop(mon: String, san: String = "") {
    if (san.isNotBlank()) { val c = LocalContext.current; Button({ com.drtamphuc.aiteam.os.hoc.VaoLop.mo(c, mon, san) }) { Text("Vào lớp " + com.drtamphuc.aiteam.os.ngay.HopLich.tenNenTang(san)) }; return }
    val context = LocalContext.current
    var link by remember(mon) { mutableStateOf(com.drtamphuc.aiteam.os.hoc.VaoLop.link(context, mon)) }
    var sua by rememberSaveable(mon) { mutableStateOf(false) }
    val coOneUni = remember { com.drtamphuc.aiteam.os.hoc.OneUni.coApp(context) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (link.isNotBlank() || coOneUni) Button({ com.drtamphuc.aiteam.os.hoc.VaoLop.mo(context, mon) }) { Text(if (link.isNotBlank()) "Vào lớp" else "Mở One Uni lấy liên kết") }
        TextButton({ sua = true }) { Text(if (link.isBlank()) "Dán liên kết lớp" else "Đổi liên kết") }
    }
    if (sua) {
        var chu by rememberSaveable { mutableStateOf(link) }
        val sach = com.drtamphuc.aiteam.os.hoc.VaoLop.locLink(chu)
        AlertDialog(
            onDismissRequest = { sua = false }, title = { Text("Liên kết lớp $mon") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(chu, { chu = it }, Modifier.fillMaxWidth(), placeholder = { Text("Dán cả đoạn tin nhắn có liên kết Zoom, Meet, Teams") })
                    Text(if (chu.isNotBlank() && sach.isBlank()) "Chưa thấy liên kết https trong đoạn này." else "Lưu một lần, các buổi sau của môn này bấm là vào.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton({ com.drtamphuc.aiteam.os.hoc.VaoLop.luu(context, mon, sach); link = sach; sua = false; lamMoiLich() }, enabled = sach.isNotBlank() || chu.isBlank()) { Text(if (chu.isBlank()) "Bỏ liên kết" else "Lưu") } },
            dismissButton = { TextButton({ sua = false }) { Text("Huỷ") } },
        )
    }
}

/** Dán hoặc sửa thời khoá biểu bằng chữ thường; xem trước số buổi đọc được và dòng chưa hiểu ngay khi gõ. */
@Composable
internal fun ThoiKhoaBieuDialog(sanCo: String? = null, dong: () -> Unit) {
    val context = LocalContext.current
    var chu by rememberSaveable { mutableStateOf(sanCo ?: ThoiKhoaBieu.viet(ThoiKhoaBieu.tai(context))) }
    var kq by remember { mutableStateOf(ThoiKhoaBieu.doc(chu)) }
    LaunchedEffect(chu) { kq = ThoiKhoaBieu.doc(chu) }
    AlertDialog(
        onDismissRequest = dong,
        title = { Text("Thời khoá biểu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mỗi dòng một buổi, cần có thứ, giờ và tên môn.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(chu, { chu = it }, Modifier.fillMaxWidth().heightIn(min = 160.dp),
                    placeholder = { Text("Thứ 2 7:30-11:30 Nội cơ sở II, phòng B203\nT4 13h-16h30 Dược lý") })
                if (kq.buoi.isNotEmpty()) Text("Đọc được ${kq.buoi.size} buổi:\n" + ThoiKhoaBieu.viet(kq.buoi), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (kq.chuaHieu.isNotEmpty()) Text("Chưa hiểu (thiếu thứ, giờ hoặc tên môn), sẽ không lưu:\n" + kq.chuaHieu.take(6).joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({
                ThoiKhoaBieu.luu(context, kq.buoi); lamMoiLich()
                dong()
            }, enabled = kq.buoi.isNotEmpty() || chu.isBlank()) { Text(if (chu.isBlank()) "Xoá thời khoá biểu" else "Lưu ${kq.buoi.size} buổi") }
        },
        dismissButton = { TextButton(dong) { Text("Huỷ") } },
    )
}
