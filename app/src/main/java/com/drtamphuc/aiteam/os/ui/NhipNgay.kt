package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.DueDates
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TheOn
import com.drtamphuc.aiteam.os.ngay.Ngay
import com.drtamphuc.aiteam.os.ngay.HopLich
import com.drtamphuc.aiteam.os.ngay.Nhac
import com.drtamphuc.aiteam.os.ngay.NoiNhanh
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val THU_VI = DateTimeFormatter.ofPattern("EEEE, d 'tháng' M", Locale("vi", "VN"))

/** Một việc trên màn sáng/tối: xong hoặc dời sang mai, ngay tại chỗ. */
@Composable
private fun DongViec(t: Task, nay: LocalDate, repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Panel {
        Text(t.title, style = MaterialTheme.typography.titleSmall)
        if (t.due.isNotBlank()) Text(DueDates.label(t.due, nay) + (if (t.due.length > 10) " · " + t.due.drop(11) else ""), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                scope.launch {
                    repository.completeTask(t)
                    if (!Edition.chuan(context)) SyncWorker.soon(context)
                }
            }) { Text("Xong") }
            if (t.due.isBlank() || t.due.take(10) <= nay.toString()) OutlinedButton({
                val moi = Ngay.doiMai(t.due, nay)
                scope.launch {
                    repository.doiHan(t, moi)
                    Nhac.henViec(context, t.title, moi)
                    if (!Edition.chuan(context)) SyncWorker.soon(context)
                }
            }) { Text("Dời mai") }
        }
    }
}

/** Màn "Sáng nay": có điểm kết thúc, xem xong trong vài phút. */
@Composable
fun SangNayScreen(repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val nay = LocalDate.now()
    val viec by remember { repository.dao.openTasks() }.collectAsStateWithLifecycle(emptyList())
    var lich by remember { mutableStateOf(LichMay.trongNgay(context, nay)) }
    LaunchedEffect(HocState.tick) { lich = LichMay.trongNgay(context, nay) }
    var coLich by remember { mutableStateOf(LichMay.coQuyen(context)) }
    val xinLich = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { coLich = it; lich = LichMay.trongNgay(context, nay) }
    var tin by remember { mutableStateOf(InboxStore.social(context).filter { !it.seen && !it.from.trim().startsWith("PAOS", true) }.take(3)) }
    val mach = rememberMachHoc()
    val the = remember(mach) { com.drtamphuc.aiteam.os.hoc.MachHoc.the(mach).filter { TheOn.denHan(context, it.first, it.second, nay) }.take(5) }
    val nao = remember { if (Edition.chuan(context)) null else Brain.cached(context) }
    var chuoi by remember { mutableStateOf(Ngay.chuoi(context, nay)) }
    var xong by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { Ngay.daMoSang(context, nay); tin = (InboxStore.social(context) + runCatching { InboxStore.server(context) }.getOrDefault(emptyList()))// Lời nhắc của chính PAOS không phải tin người khác đang chờ trả lời.
        .filter { !it.seen && !it.from.trim().startsWith("PAOS", true) }.let { ds ->
        val VN = com.drtamphuc.aiteam.os.brain.ViecNhe
        VN.xep(ds, com.drtamphuc.aiteam.os.ngay.ThoiQuen.trongSoNguon(com.drtamphuc.aiteam.os.ngay.ThoiQuen.duLieu(context)), { it.from }, { it.title }, { it.text }, { it.time }) }.take(3) }

    val rong = isWide()
    val ba = Ngay.baViec(viec, nay)

    // Cột "để biết": lời dặn, lịch, tin, thẻ ôn. Cột "để làm": 3 việc và nút chốt.
    val deBiet: @Composable () -> Unit = {
        Ngay.loiHomQua(context, nay)?.let { loi -> Panel { Text("Tối qua bạn dặn", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary); Text(loi, style = MaterialTheme.typography.bodyLarge) } }
        Panel {
            Text("Lịch hôm nay", style = MaterialTheme.typography.titleSmall)
            if (!coLich) { Text("Cho PAOS đọc lịch trên máy để thấy giờ học, giờ họp.", style = MaterialTheme.typography.bodySmall); TextButton({ xinLich.launch(Manifest.permission.READ_CALENDAR) }) { Text("Bật lịch") } }
            if (lich.isEmpty()) { if (coLich) Text("Không có lịch.", style = MaterialTheme.typography.bodySmall) }
            else lich.take(5).forEach { e ->
                val gio = if (e.caNgay) "Cả ngày" else java.time.Instant.ofEpochMilli(e.batDau).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
                Text("$gio  ${e.tieu}" + if (e.noi.isNotBlank()) " · ${e.noi}" else "", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    val viecChinh: @Composable () -> Unit = {
        Text(if (ba.isEmpty()) "Việc chính" else "${ba.size} việc chính", style = MaterialTheme.typography.titleMedium)
        if (ba.isEmpty()) Panel { Text("Chưa có việc nào. Nhớ ra gì thì nói em một câu.", style = MaterialTheme.typography.bodyMedium) }
        ba.forEach { t -> androidx.compose.runtime.key(t.id) { DongViec(t, nay, repository) } }
    }
    val tinVaThe: @Composable () -> Unit = {
        TheHoc(viec, go, luonHien = true)
        TheChuanBiDay(lich, go)
        TheHopSapToi(lich)
        TheGoiYViec(repository)
        val luu = remember { com.drtamphuc.aiteam.os.ngay.KhongGian.let { it.sapToi(it.doc(context), nay).take(3) } }
        if (luu.isNotEmpty()) Panel(onClick = { go(Screen.KHONG_GIAN) }) {
            Text("Ngày hẹn em nhặt được từ ảnh đã lưu", style = MaterialTheme.typography.titleSmall)
            luu.forEach { (d, m) -> Text("${d.dayOfMonth}/${d.monthValue}  " + m.tieu, style = MaterialTheme.typography.bodyMedium, maxLines = 1) }
        }
        if (tin.isNotEmpty()) {
            Text("Tin đang chờ trả lời", style = MaterialTheme.typography.titleMedium)
            tin.forEach { m ->
                Panel(onClick = { com.drtamphuc.aiteam.os.ngay.ThoiQuen.bamThongBao(context, m.from.ifBlank { "Thông báo" }); if (!DichThongBao.mo(m.url)) go(Screen.INBOX) }) {
                    Text(m.from.ifBlank { "Thông báo" } + if (m.title.isNotBlank()) " · " + m.title else "", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(m.text, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
        }
        if (the.isNotEmpty()) BangTheOn(the, "Ôn sáng nay")
        TheBaoCaoTuan(nay)
    }
    val chot: @Composable () -> Unit = {
        OutlinedButton({ go(Screen.NOI) }, Modifier.fillMaxWidth().height(52.dp)) { Lu(R.drawable.lu_mic, Modifier.size(20.dp)); Text("  Nói một câu") }
        if (xong) Panel { Text("Xong buổi sáng. Chuỗi $chuoi ngày.", style = MaterialTheme.typography.titleSmall); TextButton({ go(Screen.HOME) }) { Text("Về Trang chủ") } }
        else Button({ Ngay.xongSang(context, nay); chuoi = Ngay.chuoi(context, nay); xong = true }, Modifier.fillMaxWidth().height(52.dp)) { Text("Xong buổi sáng") }
    }
    val cot = Arrangement.spacedBy(12.dp)

    Page("Sáng nay") {
        item {
            Text(nay.format(THU_VI).replaceFirstChar { it.uppercase() } + if (chuoi > 1) " · chuỗi $chuoi ngày" else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            nao?.weather?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        if (rong) item("hai-cot") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = cot) { viecChinh(); chot() }
                Column(Modifier.weight(1f), verticalArrangement = cot) { deBiet(); tinVaThe() }
            }
        } else item("mot-cot") {
            Column(verticalArrangement = cot) { deBiet(); viecChinh(); tinVaThe(); chot() }
        }
    }
}

/** Màn "Khép ngày": xem việc đã xong, dời việc còn lại, dặn mình một câu cho sáng mai. */
@Composable
fun KhepNgayScreen(repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nay = LocalDate.now()
    val viec by remember { repository.dao.openTasks() }.collectAsStateWithLifecycle(emptyList())
    val con = viec.filter { (DueDates.daysLeft(it.due, nay) ?: 99) <= 0 }
    var loi by rememberSaveable { mutableStateOf("") }
    var daKhep by remember { mutableStateOf(Ngay.daKhep(context, nay)) }
    val mic = micNoi { loi = (loi + " " + it).trim() }
    val mach = rememberMachHoc()
    val homNay = mach.filter { it.ngay == nay }
    // Buổi hôm nay trước; không học hôm nay thì ôn các thẻ đến hạn.
    val the = remember(mach) { com.drtamphuc.aiteam.os.hoc.MachHoc.the(homNay).ifEmpty { com.drtamphuc.aiteam.os.hoc.MachHoc.the(mach).filter { TheOn.denHan(context, it.first, it.second, nay) }.take(8) } }

    Page("Khép ngày") {
        item("xong") {
            val da = Ngay.xongTrongNgay(context, nay)
            Panel {
                Text(if (da.isEmpty()) "Hôm nay chưa đánh dấu xong việc nào" else "Hôm nay xong ${da.size} việc", style = MaterialTheme.typography.titleSmall)
                da.forEach { ChuHinh("✓ $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }
        if (con.isNotEmpty()) {
            item { Text("Còn lại", style = MaterialTheme.typography.titleMedium) }
            con.forEach { t -> item("v" + t.id) { DongViec(t, nay, repository) } }
        }
        homNay.forEach { b -> item("giao" + b.token) { TheViecGiao(b, repository) } }
        if (the.isNotEmpty()) item("on") { BangTheOn(the, if (homNay.any { b -> the.any { it.first == b.token } }) "Ôn bài hôm nay" else "Ôn trước khi ngủ") }
        item("mai") {
            val mai = nay.plusDays(1)
            val buoi = remember(HocState.tick) { com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(context).ngay(mai) }
            val viecMai = viec.filter { DueDates.daysLeft(it.due, nay) == 1L }
            Panel {
                Text("Ngày mai", style = MaterialTheme.typography.titleSmall)
                if (buoi.isEmpty() && HomeLayout.coLichHoc(context)) Text("Không có buổi học nào trên lịch.", style = MaterialTheme.typography.bodyMedium)
                buoi.forEach { b ->
                    Text(b.gio() + "  " + (if (b.thi) "Thi " else "") + b.mon, style = MaterialTheme.typography.bodyLarge)
                    val coLink = b.link.isNotBlank() || com.drtamphuc.aiteam.os.hoc.VaoLop.link(context, b.mon).isNotBlank()
                    Text(listOf(b.cho().ifBlank { "chưa có phòng" }, if (b.truc && !coLink) "chưa có liên kết vào lớp" else "").filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (b.truc) NutVaoLop(b.mon, b.link)
                    com.drtamphuc.aiteam.os.hoc.MachHoc.baiTruoc(b.mon, mach)?.let { bai -> TextButton({ moBai(bai, go) }) { Text("Xem lại bài ${bai.ngay.dayOfMonth}/${bai.ngay.monthValue}") } }
                }
                viecMai.forEach { Text("• " + it.title, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        item("da-luu") { TheDaLuu(go) }
        item("loi") {
            OutlinedTextField(loi, { loi = it }, Modifier.fillMaxWidth(), label = { Text("Dặn mình một câu cho sáng mai") }, minLines = 2,
                trailingIcon = { androidx.compose.material3.IconButton(mic.bam) { Lu(if (mic.dangNghe) R.drawable.lu_square else R.drawable.lu_mic, Modifier.size(20.dp), label = "Nói") } })
        }
        item("chot") {
            if (daKhep) Panel { Text("Đã khép ngày. Ngủ ngon.", style = MaterialTheme.typography.titleSmall); TextButton({ go(Screen.HOME) }) { Text("Về Trang chủ") } }
            else Button({
                Ngay.khep(context, nay, loi); daKhep = true
                if (loi.isNotBlank()) scope.launch { repository.saveNote(null, "Khép ngày " + nay.format(DateTimeFormatter.ofPattern("dd/MM")) + "\n" + loi.trim()) }
            }, Modifier.fillMaxWidth().height(52.dp)) { Text("Chốt ngày") }
        }
    }
}

internal class MicNoi(val dangNghe: Boolean, val dangChu: String, val bam: () -> Unit, val loi: String?)

/** Micro tại chỗ cho các màn nhịp ngày: xin quyền một lần, nghe tiếng Việt, trả chữ. [ngay] = nghe luôn khi mở màn. */
@Composable
internal fun micNoi(ngay: Boolean = false, lan: Int = 0, xong: (String) -> Unit): MicNoi {
    val context = LocalContext.current
    var nghe by remember { mutableStateOf(false) }
    var chu by remember { mutableStateOf("") }
    var loi by remember { mutableStateOf<String?>(null) }
    val voice = remember { VoiceInput(context, onListening = { nghe = it }, onLevel = {}, onText = { chu = it }, onError = { loi = it }, onFinal = { chu = ""; if (it.isNotBlank()) xong(it) }) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { voice.release() } }
    val xin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) { loi = null; voice.toggle() } else loi = "Cần quyền micro để nói." }
    fun bat() {
        loi = null
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) voice.toggle() else xin.launch(Manifest.permission.RECORD_AUDIO)
    }
    LaunchedEffect(lan) { if (ngay && !nghe) { kotlinx.coroutines.delay(300); bat() } }
    return MicNoi(nghe, chu, { if (nghe) voice.stop() else bat() }, loi)
}

/** "Nói một câu": nói hoặc gõ, PAOS tự xếp thành việc, ghi chú hay câu hỏi; xếp sai đổi một chạm. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoiMotCauScreen(repository: Repository, go: (Screen) -> Unit, ngheNgay: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var go2 by rememberSaveable { mutableStateOf("") }
    var cau by rememberSaveable { mutableStateOf("") }
    var ket by remember { mutableStateOf<NoiNhanh.Ket?>(null) }
    var hoanTac by remember { mutableStateOf<(suspend () -> Unit)?>(null) }

    /** Lưu theo loại; trả cách gỡ lại đúng mục vừa lưu. */
    suspend fun luu(k: NoiNhanh.Ket): (suspend () -> Unit)? = when (k.loai) {
        NoiNhanh.Loai.VIEC -> {
            val cu = repository.dao.allTasks().map { it.id }.toSet()
            repository.addTask(k.noiDung, k.han); Nhac.henViec(context, k.noiDung, k.han)
            val id = repository.dao.allTasks().first { it.id !in cu }.id
            suspend { repository.boViec(id) }
        }
        NoiNhanh.Loai.GHI_CHU -> {
            val cu = repository.dao.allNotes().map { it.id }.toSet()
            repository.saveNote(null, k.noiDung)
            val id = repository.dao.allNotes().first { it.id !in cu }.id
            suspend { repository.dao.dropNote(id) }
        }
        NoiNhanh.Loai.HOI -> null
    }
    fun nhan(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        // Lệnh mở màn hình, mở ứng dụng thì làm luôn.
        if (VoiceRouter.handle(context, t)) return
        val k = NoiNhanh.phanLoai(t, LocalDateTime.now())
        cau = t; go2 = ""; ket = k
        scope.launch { hoanTac = luu(k) }
    }
    val mic = micNoi(ngheNgay, Handoff.noiMoi) { nhan(it) }

    Page("Nói một câu") {
        item("mic") {
            Button(mic.bam, Modifier.fillMaxWidth().height(96.dp)) {
                Lu(if (mic.dangNghe) R.drawable.lu_square else R.drawable.lu_mic, Modifier.size(32.dp))
                Text("  " + if (mic.dangNghe) "Đang nghe… chạm để dừng" else "Chạm để nói", style = MaterialTheme.typography.titleMedium)
            }
            if (mic.dangChu.isNotBlank()) Text(mic.dangChu, style = MaterialTheme.typography.bodyLarge)
            mic.loi?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
        item("go") {
            OutlinedTextField(go2, { go2 = it }, Modifier.fillMaxWidth(), placeholder = { Text("Hoặc gõ: nhắc tôi 3 giờ chiều gọi phòng đào tạo") },
                trailingIcon = { TextButton({ nhan(go2) }, enabled = go2.isNotBlank()) { Text("Lưu") } })
        }
        ket?.let { k ->
            item("ket") {
                Panel {
                    Text(if (k.loai == NoiNhanh.Loai.HOI) "Đây là câu hỏi" else "Đã lưu " + k.loai.nhan.lowercase(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(k.noiDung, style = MaterialTheme.typography.bodyLarge)
                    if (k.han.isNotBlank()) Text(DueDates.label(k.han, LocalDate.now()) + if (k.han.length > 10) " · nhắc lúc " + k.han.drop(11) else "", style = MaterialTheme.typography.bodyMedium)
                    if (k.loai == NoiNhanh.Loai.HOI) Button({ Handoff.text = k.noiDung; go(Screen.ASSISTANT) }) { Text("Hỏi Trợ lý") }
                    Text("Xếp sai? Đổi thành:", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NoiNhanh.Loai.entries.forEach { l ->
                            FilterChip(k.loai == l, {
                                if (l != k.loai) scope.launch {
                                    hoanTac?.invoke()
                                    val (tieu, han) = if (l == NoiNhanh.Loai.VIEC) NoiNhanh.han(cau, LocalDateTime.now()) else cau to ""
                                    val moi = NoiNhanh.Ket(l, tieu, han); ket = moi; hoanTac = luu(moi)
                                }
                            }, { Text(l.nhan) })
                        }
                        if (hoanTac != null) TextButton({ scope.launch { hoanTac?.invoke(); hoanTac = null; ket = null } }) { Text("Hoàn tác") }
                    }
                }
            }
        }
    }
}

/** Lối vào theo giờ trên Trang chủ: sáng mở Sáng nay, tối mở Khép ngày, lúc khác là nút nói một câu. */
@Composable
fun TheNhipNgay(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val luc = LocalDateTime.now()
    val (chu, den) = when {
        luc.hour in 4..10 -> "☀ Xem Sáng nay" to Screen.SANG
        luc.hour >= 20 && !Ngay.daKhep(context, luc.toLocalDate()) -> ("Khép ngày" + (com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(context).ngay(luc.toLocalDate().plusDays(1)).takeIf { HomeLayout.coLichHoc(context) }?.firstOrNull()?.let { " · mai học " + com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.phut(it.bd) } ?: "")) to Screen.KHEP
        else -> "Nói một câu: việc, ghi chú, câu hỏi" to Screen.NOI
    }
    // Đúng giờ sáng, tối thì nút nổi bật; lúc khác để nhẹ cho đỡ tranh chỗ với bảng giờ.
    if (den == Screen.NOI) androidx.compose.material3.FilledTonalButton({ go(den) }, Modifier.fillMaxWidth().height(48.dp)) { Text(chu) }
    else Button({ go(den) }, Modifier.fillMaxWidth().height(52.dp)) { Text(chu) }
}


/** Thẻ "Tuần này": số liệu tính ngay trên máy, không gửi đi đâu. Công tắc học thói quen nằm ở Cài đặt, Tính năng AI. */
@Composable
internal fun TheBaoCaoTuan(nay: LocalDate) {
    val context = LocalContext.current
    val b = remember(nay) { com.drtamphuc.aiteam.os.ngay.BaoCaoTuan.ca(context, nay) }
    Panel {
        Text("Tuần này", style = MaterialTheme.typography.titleSmall)
        Text(b, style = MaterialTheme.typography.bodyMedium)
        Text("Số liệu chỉ nằm trên máy bạn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Trợ lý đã học được gì. Không có công tắc: muốn thôi hay bật lại thì nói một câu. */
@Composable
internal fun TheHocThoiQuen() {
    val context = LocalContext.current
    val NM = com.drtamphuc.aiteam.os.ngay.NghiMat; val TQ = com.drtamphuc.aiteam.os.ngay.ThoiQuen; val CA = com.drtamphuc.aiteam.os.brain.ThuThapCa
    var soCa by remember { mutableStateOf(CA.tai(context).size) }
    Panel {
        Text("Trợ lý học từ bạn", style = MaterialTheme.typography.titleSmall)
        Text(listOfNotNull(TQ.tomTat(TQ.duLieu(context)).takeIf { TQ.bat(context) && it.isNotBlank() }?.let { "Em đã ghi nhận: $it" }, NM.hayXem(context)?.takeIf { NM.bat(context) }?.let { "Dạo này hay xem: $it" },
            if (soCa > 0) "Em nhớ $soCa câu bạn đã sửa." else null).joinToString("\n").ifBlank { "Em học dần từ cách bạn dùng, chỉ đếm số lần, không ghi nội dung." }, style = MaterialTheme.typography.bodyMedium)
        Text("Không muốn em học hay nhắc gì thì nói một câu, ví dụ \"đừng nhắc nghỉ mắt nữa\".", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (NM.bat(context) && !NM.coQuyen(context)) TextButton({ runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }) { Text("Cho PAOS biết lúc bạn lướt mạng lâu") }
        if (soCa > 0) TextButton({ CA.xoaHet(context); soCa = 0 }) { Text("Xoá các câu đã ghi nhớ") }
    }
}

/**
 * "Việc gợi ý từ tin" (kiểu Duet): đọc thông báo/thư đã có trên máy, luật chữ trên máy chọn tin cần làm.
 * Không gọi máy chủ. Bấm "Thêm" mới thành việc (kèm nhắc), "Bỏ qua" thì không hiện lại.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TheGoiYViec(repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var daXu by remember { mutableStateOf(com.drtamphuc.aiteam.os.ngay.GoiYViec.daXu(context)) }
    var tatCa by remember { mutableStateOf(emptyList<com.drtamphuc.aiteam.os.ngay.GoiYViec.GoiY>()) }
    LaunchedEffect(daXu) {
        // Feed máy chủ chỉ chứa thông báo do PAOS tạo, vốn bị loại khỏi gợi ý.
        tatCa = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val tin = InboxStore.social(context).map {
                val ten = if (it.pkg == "com.google.android.gm") "Gmail" else it.from
                com.drtamphuc.aiteam.os.ngay.GoiYViec.Tin(it.key, ten, it.title, it.text, it.time)
            }
            com.drtamphuc.aiteam.os.ngay.GoiYViec.goiY(tin, daXu, toiDa = 12)
        }
    }
    var loc by remember { mutableStateOf<String?>(null) }
    if (tatCa.isEmpty()) return
    val cacNguon = tatCa.map { it.nguon }.distinct()
    LaunchedEffect(cacNguon) { if (cacNguon.none { it == loc }) loc = null }
    val ds = tatCa.filter { loc == null || it.nguon == loc }.take(5)
    val nay = LocalDate.now()
    Panel {
        Text("Việc gợi ý từ tin (${tatCa.size})", style = MaterialTheme.typography.titleSmall)
        Text("PAOS tự nhận ra trên máy, chưa thêm khi bạn chưa bấm.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Lọc theo nguồn (Zalo, Gmail, Messenger…) khi tin đến từ nhiều nơi.
        if (cacNguon.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(loc == null, { loc = null }, label = { Text("Tất cả") })
            cacNguon.forEach { n -> FilterChip(loc == n, { loc = if (loc == n) null else n }, label = { Text(n.take(18) + " · " + tatCa.count { it.nguon == n }) }) }
        }
        ds.forEach { g ->
            androidx.compose.runtime.key(g.key) {
                Column(Modifier.fillMaxWidth()) {
                    Text(g.tieuDe, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    Text(g.nguon + if (g.han.isNotBlank()) " · hạn " + DueDates.label(g.han, nay) else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    val boQua = {
                        com.drtamphuc.aiteam.os.ngay.GoiYViec.danhDau(context, g.key)
                        daXu = daXu + g.key
                    }
                    if (g.xemThu != null) {
                        ViecTuThu(g.xemThu, repository, boQua)
                        TextButton(boQua) { Text("Bỏ qua") }
                    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({
                            scope.launch {
                                val han = g.han
                                repository.addTask(g.tieuDe, han); Nhac.henViec(context, g.tieuDe, han)
                                boQua()
                                android.widget.Toast.makeText(context, "Đã thêm vào Việc", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("Thêm việc") }
                        // Kiểu nút "Bắt đầu" của Duet: thêm việc rồi giao Trợ lý (định tuyến trên máy trước) soạn nháp, không tự gửi.
                        TextButton({
                            scope.launch {
                                val han = g.han
                                repository.addTask(g.tieuDe, han)
                                boQua()
                                Handoff.text = cauLamViec(g.tieuDe, g.han, "")
                                OsNav.go?.invoke(Screen.ASSISTANT)
                            }
                        }) { Text("Giao AI làm") }
                        TextButton(boQua) { Text("Bỏ qua") }
                    }
                }
            }
        }
    }
}


/**
 * Họp trực tuyến sắp tới trong lịch điện thoại (Zoom/Meet/Teams): mở phòng họp, hoặc (bản đã nối máy chủ) cho PAOS
 * vào họp ghi chú và tóm tắt. Không có họp có đường dẫn thì không hiện gì.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TheHopSapToi(lich: List<LichMay.SuKien>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bayGio by androidx.compose.runtime.produceState(System.currentTimeMillis(), lich) {
        while (true) {
            value = System.currentTimeMillis()
            kotlinx.coroutines.delay(30_000L)
        }
    }
    val hop = remember(lich, bayGio, HocState.tick) { HopLich.sapToi(com.drtamphuc.aiteam.os.hoc.KetThucLop.let { it.conLai(lich, it.khoaXong(context)) }, bayGio) }
    if (hop.isEmpty()) return
    var bao by remember { mutableStateOf<String?>(null) }
    var dang by remember { mutableStateOf<HopLich.Hop?>(null) }
    val gio = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    val coMayChu = !Edition.chuan(context) && com.drtamphuc.aiteam.WidgetApiClient.canCall(context)
    Panel {
        Text("Họp trực tuyến hôm nay (${hop.size})", style = MaterialTheme.typography.titleSmall)
        hop.forEach { h ->
            androidx.compose.runtime.key(h.link, h.suKien.batDau) {
                val e = h.suKien
                val z = java.time.ZoneId.systemDefault()
                val bd = java.time.Instant.ofEpochMilli(e.batDau).atZone(z)
                val dangDienRa = e.batDau <= bayGio
                Text(e.tieu, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                Text((if (dangDienRa) "Đang diễn ra" else bd.format(gio)) + " · " + com.drtamphuc.aiteam.os.ngay.HopLich.tenNenTang(h.link),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({
                        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(h.link)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("Mở phòng họp") }
                    if (coMayChu && HopLich.hoTroBot(h.link)) NutGhiHop(
                        ten = e.tieu, link = h.link, ketThuc = e.ketThuc, dangVao = dang == h, sanSang = dang == null,
                    ) {
                        val phut = HopLich.maxPhut(e.ketThuc, System.currentTimeMillis())
                        if (phut == null) {
                            bao = "Đã qua giờ kết thúc trong lịch. PAOS chưa vào phòng."
                            return@NutGhiHop
                        }
                        if (dang != null) return@NutGhiHop
                        dang = h; bao = "Đang đưa PAOS vào phòng họp…"
                        scope.launch {
                            runCatching {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    com.drtamphuc.aiteam.os.data.Api(context).post("/api/hop-online/tham-gia", org.json.JSONObject().put("url", h.link).put("ten", e.tieu.take(120))
                                        .put("maxPhut", phut))
                                }
                            }.onSuccess { bao = "PAOS đang vào họp \"${e.tieu.take(40)}\". Họp xong tóm tắt và biên bản sẽ về khung Trợ lý." }
                                .onFailure { bao = "Chưa vào được phòng họp: ${it.loiViet("lỗi kết nối")}" }
                            dang = null
                        }
                    }
                }
            }
        }
        bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}


/** Thẻ chuẩn bị trước giờ dạy: buổi dạy trong 3 giờ tới và buổi học đã ghi cùng chủ đề. Không có thì không hiện. */
@Composable
fun TheChuanBiDay(lich: List<LichMay.SuKien>, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val sap = remember(lich) { com.drtamphuc.aiteam.os.ngay.ChuanBiDay.sapDay(lich, System.currentTimeMillis()) }
    if (sap.isEmpty()) return
    val e = sap.first()
    val tl = remember(e) {
        val ds = runCatching { com.drtamphuc.aiteam.os.lesson.LessonStore.all(context).map { it.title } }.getOrDefault(emptyList())
        com.drtamphuc.aiteam.os.ngay.ChuanBiDay.taiLieuLienQuan(e, ds)
    }
    val gio = java.time.Instant.ofEpochMilli(e.batDau).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
    Panel {
        Text("Chuẩn bị giờ dạy", style = MaterialTheme.typography.titleSmall)
        Text("$gio  ${e.tieu}" + if (e.noi.isNotBlank()) " · ${e.noi}" else "", style = MaterialTheme.typography.bodyMedium, maxLines = 2)
        Text(if (tl.isEmpty()) "Chưa thấy buổi học nào cùng chủ đề trên máy. Bạn có thể mở Tri thức để xem lại tài liệu."
            else "Tài liệu nên xem lại: " + tl.joinToString("; "), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ go(Screen.LESSON) }) { Text("Mở Buổi học") }
            TextButton({ go(Screen.KNOWLEDGE) }) { Text("Mở Tri thức") }
        }
    }
}
