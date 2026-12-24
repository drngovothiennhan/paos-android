package com.drtamphuc.aiteam.os.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.util.boQuaHuy
import com.drtamphuc.aiteam.os.util.loiViet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Cách đọc lịch tự chạy cho người dùng: việc nào sắp tới, việc nào lặp, việc nào đã qua. Hàm thuần, có test. */
internal object TuChay {
    data class Muc(val id: String, val gio: String, val lap: String, val ngay: LocalDate?, val loai: String, val chu: String, val bat: Boolean, val ketQua: String = "") {
        val luc: LocalTime get() = runCatching { LocalTime.parse(gio.padStart(5, '0')) }.getOrDefault(LocalTime.MIDNIGHT)
    }
    data class Nhom(val sap: List<Pair<LocalDate, List<Muc>>>, val lap: List<Muc>, val qua: List<Muc>)

    fun doc(a: JSONArray): List<Muc> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
        val kq = o.optJSONObject("lastResult")
        Muc(o.optString("id"), o.optString("time"), o.optString("repeat", "daily"), runCatching { LocalDate.parse(o.optString("date")) }.getOrNull(), o.optString("kind", "nhac"), o.optString("text"), o.optBoolean("enabled", true),
            if (kq == null) "" else if (kq.optBoolean("ok")) "Lần kiểm gần nhất: ổn" else "Lần kiểm gần nhất: có lỗi")
    }

    fun chia(ds: List<Muc>, luc: LocalDateTime): Nhom {
        val (mot, lap) = ds.partition { it.lap == "once" }
        // Lịch một lần thiếu ngày mà đã tắt nghĩa là chạy xong rồi.
        val (qua, sap) = mot.partition { m -> m.ngay?.atTime(m.luc)?.let { !it.isAfter(luc) } ?: !m.bat }
        return Nhom(sap.groupBy { it.ngay ?: luc.toLocalDate() }.toSortedMap().map { (n, x) -> n to x.sortedBy { it.luc } }, lap.sortedBy { it.luc }, qua.sortedByDescending { (it.ngay ?: LocalDate.MIN).atTime(it.luc) })
    }

    /** Lần chạy kế tiếp của một mục, null nếu đang tắt hoặc đã qua. */
    fun keTiep(m: Muc, luc: LocalDateTime): LocalDateTime? {
        if (!m.bat) return null
        if (m.lap == "once") return (m.ngay ?: luc.toLocalDate()).atTime(m.luc).takeIf { it.isAfter(luc) }
        return (0L..7L).map { luc.toLocalDate().plusDays(it).atTime(m.luc) }.first { it.isAfter(luc) && (m.lap != "weekdays" || it.dayOfWeek.value <= 5) }
    }

    /** Cùng lời nhắc, cùng nhịp, cùng đang chạy hay nghỉ thì gộp làm một, giờ xếp tăng dần. */
    fun gop(ds: List<Muc>): List<List<Muc>> = ds.groupBy { listOf(tieu(it).first, it.lap, it.loai, it.bat) }.values.map { x -> x.sortedBy { it.luc } }.sortedWith(compareBy({ !it.first().bat }, { it.first().luc }))

    fun tenNgay(n: LocalDate, nay: LocalDate): String {
        val thu = if (n.dayOfWeek.value == 7) "Chủ nhật" else "Thứ " + listOf("Hai", "Ba", "Tư", "Năm", "Sáu", "Bảy")[n.dayOfWeek.value - 1]
        return when (ChronoUnit.DAYS.between(nay, n)) { 0L -> "Hôm nay"; 1L -> "Ngày mai"; -1L -> "Hôm qua"; else -> "$thu ${n.dayOfMonth}/${n.monthValue}" }
    }
    fun con(luc: LocalDateTime, den: LocalDateTime): String {
        val p = (Duration.between(luc, den).seconds + 59) / 60
        return when { p < 60 -> "còn $p phút"; p < 24 * 60 -> "còn ${p / 60} giờ" + (if (p % 60 >= 5) " ${p % 60} phút" else ""); else -> "còn ${(p + 720) / 1440} ngày" }
    }
    fun tenLap(l: String) = when (l) { "daily" -> "Mỗi ngày"; "weekdays" -> "Thứ Hai đến thứ Sáu"; else -> "Một lần" }
    fun tenLoai(l: String) = when (l) { "viec" -> "PAOS tự làm"; "web" -> "Canh trang web"; else -> "Nhắc bạn" }

    /** Tên ngắn đọc lướt là hiểu, và phần chi tiết còn lại. */
    fun tieu(m: Muc): Pair<String, String> {
        val s = m.chu.replace(Regex("^\\[Trách nhiệm[^\\]]*\\]\\s*"), "").replace(Regex("\\(node\\s+[^)]+\\)"), "").replace(Regex("\\(mục tiêu[^)]*\\)"), "").let { x -> if (m.loai == "web") x else x.replace(Regex(":?\\s*https?://\\S+"), "") }.replace(Regex("\\s+"), " ").trim()
        if (m.loai == "web") return s.replace(Regex("^https?://(www\\.)?"), "").trimEnd('/').let { "Kiểm tra trang $it" } to m.ketQua.ifBlank { "Báo bạn khi trang bị lỗi" }
        Regex("^(?:Hôm nay|Ngày mai|Mai) (học|thi)(?: (?:SÁNG|CHIỀU|TỐI))? ([^,.]{2,60}), ?(.+)$").find(s)?.let { r ->
            return (if (r.groupValues[1] == "thi") "Thi " else "Học ") + r.groupValues[2].trim() to r.groupValues[3].replace(Regex(" ?\\(tiết [^)]*\\)"), "").trimEnd('.').replace(", ", " · ")
        }
        // "[Tên việc] câu lệnh": chỉ cần tên, câu lệnh để máy đọc.
        Regex("^\\[?([^\\]\\[]{3,45})]\\s*(.*)$", RegexOption.DOT_MATCHES_ALL).find(s)?.let { return it.groupValues[1].trim() to it.groupValues[2].trim() }
        val hai = s.indexOf(": ")
        if (hai in 3..45) return s.take(hai) to s.drop(hai + 2).replaceFirstChar { it.uppercase() }
        val cau = s.split(Regex("(?<=[.!?]) "), 2)
        return if (cau[0].length <= 70) cau[0].trimEnd('.') to cau.getOrElse(1) { "" } else s to ""
    }
}

private fun hinhTuChay(l: String) = when (l) { "viec" -> R.drawable.lu_sparkles; "web" -> R.drawable.lu_link; else -> R.drawable.lu_bell }
@Composable private fun mauTuChay(l: String) = when (l) { "viec" -> MaterialTheme.colorScheme.primary; "web" -> Color(0xFF12B886); else -> Color(0xFFFF7A1A) }

/** Một dòng trên trục giờ: giờ to bên trái, biểu tượng nói loại việc, tên ngắn rồi tới chi tiết. */
@Composable
internal fun HangGio(gio: String, loai: String, ten: String, phu: String, mo: Boolean = true, bam: (() -> Unit)? = null, duoi: (@Composable () -> Unit)? = null) {
    val mau = mauTuChay(loai)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).then(if (bam != null) Modifier.clickable(role = Role.Button, onClick = bam) else Modifier).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f).alpha(if (mo) 1f else .5f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(gio, Modifier.widthIn(min = 54.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Box(Modifier.size(42.dp).clip(CircleShape).background(mau.copy(alpha = .14f)), contentAlignment = Alignment.Center) { Lu(hinhTuChay(loai), Modifier.size(22.dp), tint = mau) }
            Column(Modifier.weight(1f)) {
                Text(ten, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (phu.isNotBlank()) Text(phu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        duoi?.invoke()
    }
}

@Composable private fun DauNhom(ten: String, phu: String = "") = Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(ten, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); if (phu.isNotBlank()) Text(phu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Thẻ lớn đầu màn: việc kế tiếp là gì, còn bao lâu. */
@Composable
internal fun TheKeTiep(ten: String, luc: LocalDateTime, den: LocalDateTime) = Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Kế tiếp, ${TuChay.con(luc, den)}", style = MaterialTheme.typography.labelLarge)
        Text(ten, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${"%02d:%02d".format(den.hour, den.minute)} · ${TuChay.tenNgay(den.toLocalDate(), luc.toLocalDate())}", style = MaterialTheme.typography.bodyLarge)
    }
}

/** Danh sách lịch, tách khỏi phần gọi mạng để xem trước và kiểm thử được. */
internal fun LazyListScope.noiDungTuChay(ds: List<TuChay.Muc>, luc: LocalDateTime, moQua: Boolean, doiMoQua: () -> Unit, xem: (TuChay.Muc) -> Unit, donQua: () -> Unit) {
    val n = TuChay.chia(ds, luc); val nay = luc.toLocalDate()
    ds.mapNotNull { m -> TuChay.keTiep(m, luc)?.let { m to it } }.minByOrNull { it.second }?.let { (m, den) -> item("ke") { TheKeTiep(TuChay.tieu(m).first, luc, den) } }
    if (ds.isEmpty()) item("trong") { TrongTrai("Chưa có gì tự chạy. Nói một câu ở trên, PAOS nhớ và làm đúng giờ.") }
    if (n.sap.isNotEmpty()) item("dau-sap") { DauNhom("Sắp tới", "Chạm để xem hết") }
    n.sap.forEach { (ngay, x) -> item("n-$ngay") { Panel {
        Text(TuChay.tenNgay(ngay, nay), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        x.forEach { m -> val (t, p) = TuChay.tieu(m); HangGio(m.gio, m.loai, t, if (m.bat) p else "Đang tắt", m.bat, { xem(m) }) }
    } } }
    if (n.lap.isNotEmpty()) { item("dau-lap") { DauNhom("Lặp lại đều", "Muốn thôi thì nói một câu") }
        item("lap") { Panel { TuChay.gop(n.lap).forEach { x -> val m = x.first(); val (t, p) = TuChay.tieu(m)
            val nhip = listOf(TuChay.tenLap(m.lap), if (m.loai == "web") p else TuChay.tenLoai(m.loai)).joinToString(" · ")
            HangGio(m.gio, m.loai, t, (if (x.size > 1) x.joinToString(", ") { it.gio } + " · " else "") + if (!m.bat) "Đang tạm nghỉ" else nhip, m.bat, { xem(m) })
        } } } }
    if (n.qua.isNotEmpty()) item("qua") { Panel {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = doiMoQua).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Đã qua · ${n.qua.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Lu(if (moQua) R.drawable.lu_chevron_up else R.drawable.lu_chevron_right, Modifier.size(20.dp), label = if (moQua) "Thu gọn" else "Xem các mục đã qua")
        }
        if (moQua) { n.qua.take(30).forEach { m -> val (t, _) = TuChay.tieu(m); HangGio(m.gio, m.loai, t, m.ngay?.let { TuChay.tenNgay(it, nay) }.orEmpty(), false, { xem(m) }) }
            TextButton(donQua) { Text("Dọn hết mục đã qua") } }
    } }
}

@Composable
internal fun ManTuChay() {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val api = remember { Api(context.applicationContext) }
    var ds by remember { mutableStateOf<List<TuChay.Muc>?>(null) }
    var loi by remember { mutableStateOf<String?>(null) }
    var lan by remember { mutableIntStateOf(0) }
    var ban by remember { mutableStateOf(false) }
    var moQua by rememberSaveable { mutableStateOf(false) }
    var them by rememberSaveable { mutableStateOf(false) }
    var xem by remember { mutableStateOf<TuChay.Muc?>(null) }
    var hoiDon by remember { mutableStateOf(false) }
    var traLoi by rememberSaveable { mutableStateOf<String?>(null) }
    val repo = remember { com.drtamphuc.aiteam.os.data.Repository(context.applicationContext) }
    var luc by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(lan) {
        runCatching { withContext(Dispatchers.IO) { TuChay.doc(api.getArray("/api/schedules")) } }.boQuaHuy().onSuccess { ds = it; loi = null }.onFailure { loi = it.loiViet("Không tải được lịch tự chạy") }
        while (true) { luc = LocalDateTime.now(); kotlinx.coroutines.delay(30_000) }
    }
    fun gui(cac: List<JSONObject>, xong: () -> Unit = {}) { if (ban) return; ban = true
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { var a: JSONArray? = null; cac.forEach { a = api.post("/api/schedules", it).optJSONArray("list") ?: a }; a?.let(TuChay::doc) } }.boQuaHuy()
                .onSuccess { r -> if (r != null) ds = r else lan++; xong() }
                .onFailure { Toast.makeText(context, it.loiViet("Chưa đổi được lịch"), Toast.LENGTH_SHORT).show(); lan++ }
            luc = LocalDateTime.now(); ban = false
        } }
    fun lenh(a: String, m: TuChay.Muc) = JSONObject().put("action", a).put("id", m.id)
    Page("Việc cần làm") {
        if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) item("gop-viec") { ChonViec(true) }
        item("noi") { ONoiNhac(ban) { cau -> if (!ban) { ban = true; scope.launch {
            val dap = withContext(Dispatchers.IO) { runCatching { com.drtamphuc.aiteam.os.ngay.DieuNhac.lam(context.applicationContext, repo, cau) } }.boQuaHuy()
            ban = false
            dap.onFailure { traLoi = it.loiViet("Chưa làm được, thử lại nhé") }.onSuccess { d ->
                if (d != null) { traLoi = d; lan++ } else { Handoff.text = cau; Handoff.tuGui = true; OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) } }
        } } } }
        traLoi?.let { t -> item("dap") { Panel { Text(t, style = MaterialTheme.typography.bodyMedium) } } }
        if (ds == null && loi == null) item("tai") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        loi?.let { l -> item("loi") { Panel { Text(l, color = MaterialTheme.colorScheme.error); OutlinedButton({ lan++ }) { Text("Tải lại") } } } }
        ds?.let { noiDungTuChay(it, luc, moQua, { moQua = !moQua }, { m -> xem = m }, { hoiDon = true })
            item("them") { TextButton({ them = true }, enabled = !ban) { Text("Tự chọn giờ, hoặc canh một trang web") } } }
    }
    if (them) HopThemTuChay({ them = false }) { b -> gui(listOf(b)) { them = false } }
    xem?.let { m -> val (t, _) = TuChay.tieu(m); val qua = m.lap == "once" && TuChay.keTiep(m.copy(bat = true), luc) == null
        AlertDialog({ xem = null }, title = { Text(t) }, text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${m.gio} · ${if (m.lap == "once") m.ngay?.let { TuChay.tenNgay(it, luc.toLocalDate()) } ?: "Một lần" else TuChay.tenLap(m.lap)} · ${TuChay.tenLoai(m.loai)}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
            Text(m.chu.replace(Regex("\\(node\\s+[^)]+\\)"), "").trim()); if (m.ketQua.isNotBlank()) Text(m.ketQua, style = MaterialTheme.typography.bodySmall)
        } }, confirmButton = { if (qua) TextButton({ xem = null }) { Text("Đóng") } else Button({ xem = null; gui(listOf(lenh("toggle", m))) }) { Text(if (m.bat) "Tạm tắt" else "Bật lại") } },
            dismissButton = { TextButton({ xem = null; gui(listOf(lenh("delete", m))) }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } }) }
    if (hoiDon) { val q = TuChay.chia(ds.orEmpty(), luc).qua
        AlertDialog({ hoiDon = false }, title = { Text("Dọn ${q.size} mục đã qua?") }, text = { Text("Chỉ xoá lịch một lần đã qua giờ. Lịch sắp tới và lịch lặp lại vẫn giữ nguyên.") },
            confirmButton = { TextButton({ hoiDon = false; gui(q.map { lenh("delete", it) }) { moQua = false } }) { Text("Dọn", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ hoiDon = false }) { Text("Giữ lại") } }) }
}

/** Đặt, dừng, huỷ hay hỏi lời nhắc bằng một câu. */
@Composable
internal fun ONoiNhac(ban: Boolean, gui: (String) -> Unit) {
    var chu by rememberSaveable { mutableStateOf("") }
    fun di() { val c = chu.trim(); if (c.isNotEmpty() && !ban) { chu = ""; gui(c) } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(chu, { chu = it }, Modifier.fillMaxWidth(), placeholder = { Text("Mỗi sáng 7 giờ nhắc uống thuốc") }, shape = RoundedCornerShape(24.dp), maxLines = 3,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { di() }),
            trailingIcon = {
                if (chu.isBlank()) androidx.compose.material3.IconButton({ Handoff.listen = true; OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) }) { Lu(R.drawable.lu_mic, Modifier.size(22.dp), label = "Nói lời nhắc") }
                else androidx.compose.material3.IconButton({ di() }, enabled = !ban) { Lu(R.drawable.lu_send, Modifier.size(22.dp), label = "Gửi") }
            })
        Text("Đặt mới hay thôi nhắc đều nói ở đây, ví dụ \"đừng nhắc uống nước nữa\".", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Tạo lịch theo thứ tự tự nhiên: muốn gì, nội dung, lúc nào. Giờ và ngày chọn bằng đồng hồ, lịch của máy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HopThemTuChay(dong: () -> Unit, luu: (JSONObject) -> Unit) {
    val context = LocalContext.current; val nay = LocalDate.now()
    var loai by rememberSaveable { mutableStateOf("nhac") }
    var chu by rememberSaveable { mutableStateOf("") }
    var gio by rememberSaveable { mutableStateOf("07:30") }
    var lap by rememberSaveable { mutableStateOf("once") }
    var ngay by rememberSaveable { mutableStateOf(nay.plusDays(1).toString()) }
    val den = LocalDate.parse(ngay).atTime(LocalTime.parse(gio)); val qua = lap == "once" && !den.isAfter(LocalDateTime.now())
    val web = if (loai == "web" && !chu.trim().startsWith("http")) "https://" + chu.trim() else chu.trim()
    val du = if (loai == "web") Regex("^https?://\\S+\\.\\S+$").matches(web) else chu.isNotBlank()
    AlertDialog(dong, title = { Text("Bạn muốn PAOS làm gì?") }, text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(Triple("nhac", "Nhắc tôi", "Báo trên máy đúng giờ"), Triple("viec", "Tự làm giúp tôi", "Ví dụ: tóm tắt thư mới"), Triple("web", "Canh trang web", "Chỉ báo khi trang lỗi")).forEach { (id, t, p) ->
            Surface({ loai = id }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = if (loai == id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Lu(hinhTuChay(id), Modifier.size(24.dp), tint = mauTuChay(id))
                    Column(Modifier.weight(1f)) { Text(t, style = MaterialTheme.typography.titleSmall); Text(p, style = MaterialTheme.typography.bodySmall) }; if (loai == id) Lu(R.drawable.lu_circle_check, Modifier.size(20.dp), label = "Đang chọn") } } }
        OutlinedTextField(chu, { chu = it }, Modifier.fillMaxWidth(), label = { Text(when (loai) { "web" -> "Địa chỉ trang web"; "viec" -> "Việc cần làm"; else -> "Nhắc điều gì" }) }, maxLines = 4)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("once" to "Một lần", "daily" to "Mỗi ngày", "weekdays" to "Thứ 2 đến 6").forEach { (id, t) -> FilterChip(lap == id, { lap = id }, { Text(t) }) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ val g = LocalTime.parse(gio); TimePickerDialog(context, { _, h, p -> gio = "%02d:%02d".format(h, p) }, g.hour, g.minute, true).show() }) { Lu(R.drawable.lu_clock, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(gio) }
            if (lap == "once") OutlinedButton({ val d = LocalDate.parse(ngay); DatePickerDialog(context, { _, y, t, n -> ngay = LocalDate.of(y, t + 1, n).toString() }, d.year, d.monthValue - 1, d.dayOfMonth).show() }) { Lu(R.drawable.lu_calendar, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(TuChay.tenNgay(LocalDate.parse(ngay), nay)) }
        }
        if (qua) Text("Giờ này đã qua, hãy chọn giờ khác.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    } }, confirmButton = { Button({ luu(JSONObject().put("action", "add").put("time", gio).put("repeat", lap).put("kind", loai).put("text", web).apply { if (lap == "once") put("date", ngay) }) }, enabled = du && !qua) { Text("Lưu") } }, dismissButton = { TextButton(dong) { Text("Huỷ") } })
}
