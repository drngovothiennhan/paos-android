package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.brain.NaoHoc
import com.drtamphuc.aiteam.os.brain.SoNao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Em học tới đâu: từng loại việc, điểm do AI Team chấm, xin phép và rút quyền. */
@Composable
fun NaoScreen() {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    val tick = SoNao.tick
    val s = remember(tick) { SoNao.tai(c) }
    var bat by remember { mutableStateOf(SoNao.bat(c)) }
    var xoa by remember { mutableStateOf(false) }
    var dangOn by remember { mutableStateOf(false) }
    var bao by remember { mutableStateOf("") }
    val coNao = remember { SoNao.nao(c) != null }
    val noi = !Edition.chuan(c)
    Page("PAOS tự học") {
        if (!noi) item("chua-noi") { Panel {
            Text("Em học bằng cách làm lại những việc AI Team đã làm tốt. Máy này chưa nối AI Team nên em chưa có thầy.", style = MaterialTheme.typography.bodyMedium)
        } }
        s.tien.filter { it.value.buoc == NaoHoc.Buoc.XIN_PHEP }.keys.forEach { v -> item("xin-$v") { TheXinPhep(v, s.tien(v), s.bai.lastOrNull { it.viec == v }) } }
        item("tong") { Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                So("${s.bai.size}", "bài đã học"); So("${s.tien.values.sumOf { it.khongMau.dung + it.coMau.dung }}/${s.tien.values.sumOf { it.khongMau.tong + it.coMau.tong }}", "bài làm đạt"); So("${s.laiDung}/${s.laiTong}", "lỗi đã sửa được")
            }
            if (!coNao) Text("Máy chưa cài AI trên máy nên em mới giữ bài, chưa tự làm được. Cài ở Cài đặt, Tính năng AI.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        } }
        s.tien.values.flatMap { it.rut }.takeLast(4).takeIf { it.isNotEmpty() }?.let { ds -> item("rut") { Panel {
            Text("Em vừa rút ra", style = MaterialTheme.typography.titleSmall)
            ds.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        } } }
        item("viec-nhan") { SectionLabel("Từng loại việc") }
        item("viec") { Panel {
            NaoHoc.Viec.entries.sortedByDescending { NaoHoc.tienDo(s.tien(it)) }.forEach { v -> DongViec(v, s.tien(v), s.bai.count { it.viec == v }) { SoNao.rutQuyen(c, v) } }
            Text("Y khoa, pháp lý, tin mới và việc có tệp luôn để AI Team làm.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        item("cach") { Panel {
            Text("Em học thế nào", style = MaterialTheme.typography.titleSmall)
            listOf("Em học từ mọi việc AI Team đã làm xong, dù nhờ ở máy nào.", "Lúc máy cắm sạc và tắt màn hình, em tự làm lại đề đó mà không xem bài mẫu.",
                "AI Team chấm. Bài sai, em ghi điều cần tránh rồi làm lại cho đúng.", "Gặp câu giống bài đã học, em dùng ngay kể cả khi mất mạng.", "Đạt trên 95% qua ít nhất ${NaoHoc.IT_NHAT} bài, em mới xin phép làm thử.", "Làm thử vẫn bị kiểm. Sai hai trong mười bài là em trả việc cho AI Team.")
                .forEachIndexed { i, t -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary); Text(t, style = MaterialTheme.typography.bodyMedium) } }
        } }
        item("dieu-khien") { Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Cho PAOS tự học", style = MaterialTheme.typography.titleSmall)
                    Text("Bài học mã hoá, nằm trên máy này. Đề và bài làm gửi AI Team chấm, nhiều nhất 6 lượt một ngày.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(bat, { bat = it; SoNao.datBat(c, it) }, Modifier.nhan("Cho PAOS tự học"))
            }
            val cho = s.de.count { it.bai == null && !it.kiem }
            if (noi && bat) Button({
                dangOn = true; bao = ""
                scope.launch {
                    val moi = withContext(Dispatchers.IO) { runCatching { SoNao.hocLichSu(c.applicationContext) }.getOrDefault(-1) }
                    if (moi > 0) bao = "Em vừa học thêm $moi bài, đang làm thử…"
                    val n = if (coNao) runCatching { SoNao.on(c, 3) }.getOrDefault(0) else 0
                    withContext(Dispatchers.IO) { SoNao.guiCham(c.applicationContext, ep = true) }
                    // Chờ điểm ngay tại chỗ, tối đa hai phút; rời màn thì lượt nền nhận sau.
                    if (SoNao.tai(c).cham.isNotEmpty()) { bao = "Em làm xong $n bài, đang chờ AI Team chấm…"
                        for (i in 1..24) { kotlinx.coroutines.delay(5000); withContext(Dispatchers.IO) { SoNao.nhanDiem(c.applicationContext) }; if (SoNao.tai(c).cham.isEmpty()) break } }
                    dangOn = false; bao = when { SoNao.tai(c).cham.isNotEmpty() -> "AI Team chưa chấm xong, em sẽ tự nhận điểm sau."; n > 0 -> "Đã chấm xong $n bài. Điểm mới ở phía trên."; moi > 0 -> "Em học thêm $moi bài."; moi < 0 -> "Chưa nối được AI Team, lát nữa em thử lại."; else -> "Chưa có bài mới để học." }
                }
            }, enabled = !dangOn) { Text(if (dangOn) "Em đang làm bài…" else if (cho > 0) "Học ngay, còn $cho đề" else "Học ngay") }
            if (bao.isNotEmpty()) Text(bao, style = MaterialTheme.typography.bodySmall)
            if (s.bai.isNotEmpty() || s.tien.isNotEmpty()) TextButton({ xoa = true }) { Text("Xoá hết bài học") }
        } }
    }
    if (xoa) AlertDialog({ xoa = false }, title = { Text("Xoá hết bài học?") }, text = { Text("Em sẽ quên ${s.bai.size} bài và mọi việc đã được phép tự làm. Không lấy lại được.") },
        confirmButton = { TextButton({ SoNao.xoaHet(c); xoa = false }) { Text("Xoá") } }, dismissButton = { TextButton({ xoa = false }) { Text("Giữ lại") } })
}

@Composable
private fun So(so: String, ten: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(so, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
    Text(ten, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

internal fun chuTien(t: NaoHoc.Tien, soBai: Int): String = when (t.buoc) {
    NaoHoc.Buoc.XIN_PHEP -> "Đạt ${t.dung}/${t.thi.size} bài, đang xin phép"
    NaoHoc.Buoc.LAM_THU -> "Đang làm thử, kiểm ${t.thu.count { it.dat }}/${t.thu.size} đạt"
    NaoHoc.Buoc.THANH_THAO -> "Tự làm tốt, vẫn kiểm định kỳ"
    NaoHoc.Buoc.DANG_HOC -> if (NaoHoc.quaSuc(t)) "Vượt sức AI trên máy hiện có, để AI Team làm" else if (t.thi.isEmpty()) (if (soBai == 0) "Chưa có bài nào" else "Có $soBai bài mẫu, chưa chấm") + (if (t.vong > 1) ", học lại lần ${t.vong}" else "") else "Đạt ${t.dung}/${t.thi.size} bài" + if (t.vong > 1) ", học lại lần ${t.vong}" else ""
}

@Composable
private fun DongViec(v: NaoHoc.Viec, t: NaoHoc.Tien, soBai: Int, rut: () -> Unit) {
    val duoc = NaoHoc.duocLam(t)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(v.ten, style = MaterialTheme.typography.titleSmall)
                Text(chuTien(t, soBai), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (duoc) TextButton(rut) { Text("Rút quyền") }
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(NaoHoc.tienDo(t)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
        }
    }
}

@Composable
private fun TheXinPhep(v: NaoHoc.Viec, t: NaoHoc.Tien, bai: NaoHoc.Bai?) {
    val c = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NenIcon(R.drawable.lu_sparkles, Mau.Lam, 34.dp)
                Text("Em xin làm thử", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text("${v.ten}: em làm đạt ${t.dung}/${t.thi.size} bài do AI Team chấm. Được phép thì em trả lời ngay trên máy, nhanh hơn và không cần mạng.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            bai?.let { Text("Ví dụ: “${it.hoi}”", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onPrimaryContainer) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ SoNao.choPhep(c, v) }) { Text("Cho làm thử") }
                TextButton({ SoNao.deSau(c, v) }) { Text("Để sau") }
            }
        }
    }
}

/** Dòng dưới câu máy tự làm lúc được phép: nói rõ ai làm, nhờ làm lại bằng một chạm. */
@Composable
internal fun DongTuLam(nho: () -> Unit) = Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("Em tự làm trên máy", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(nho) { Text("Nhờ AI Team làm lại") }
}

/** Thẻ dẫn vào màn tự học trong Cài đặt. */
@Composable
internal fun TheTuHoc(mo: () -> Unit) {
    val c = LocalContext.current; val tick = SoNao.tick
    val s = remember(tick) { SoNao.tai(c) }
    Panel(onClick = mo) { Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("PAOS tự học", style = MaterialTheme.typography.titleSmall)
            Text(if (s.tien.any { it.value.buoc == NaoHoc.Buoc.XIN_PHEP }) "Em đang xin phép làm thử" else "${s.bai.size} bài đã học, ${s.tien.values.count(NaoHoc::duocLam)} việc tự làm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Lu(R.drawable.lu_chevron_right, Modifier.size(20.dp))
    } }
}
