package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.brain.KyNangKho
import com.drtamphuc.aiteam.os.congdong.ChoKyNang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Màu và biểu tượng riêng cho từng nhóm kỹ năng: gói nào cũng có hình đại diện, không cần ảnh tải về. */
internal class NhomHinh(val ten: String, val icon: Int, val tren: Color, val duoi: Color)

internal object ChoHinh {
    private val MAC_DINH = NhomHinh("Khác", R.drawable.lu_sparkles, Color(0xFF5B5BD6), Color(0xFF8E6BE8))
    private val BANG = mapOf(
        "y-khoa" to NhomHinh("Y khoa", R.drawable.lu_book_open, Color(0xFF0B6B58), Color(0xFF2F8F7A)),
        "y1" to NhomHinh("Y1 Cơ sở", R.drawable.lu_book_open, Color(0xFF0B6B58), Color(0xFF2F8F7A)),
        "y2" to NhomHinh("Y2 Tiền LS", R.drawable.lu_book_open, Color(0xFF0E7490), Color(0xFF38BDF8)),
        "y3" to NhomHinh("Y3 Lâm sàng", R.drawable.lu_book_open, Color(0xFF1B5FA8), Color(0xFF4B8FD6)),
        "chuyen-nganh" to NhomHinh("Chuyên ngành", R.drawable.lu_sparkles, Color(0xFF8E2F24), Color(0xFFC25A47)),
        "yhct" to NhomHinh("YHCT", R.drawable.lu_sparkles, Color(0xFF0F766E), Color(0xFF2DD4BF)),
        "tu-duy" to NhomHinh("Tư duy", R.drawable.lu_sparkles, Color(0xFF6D4AFF), Color(0xFFB06BFF)),
        "tinh-toan" to NhomHinh("Tính toán", R.drawable.lu_table, Color(0xFF0E9AA7), Color(0xFF3CCFB4)),
        "hoc-hoi" to NhomHinh("Học hỏi", R.drawable.lu_book_open, Color(0xFFE8890C), Color(0xFFF6C453)),
        "dieu-huong" to NhomHinh("Điều hướng", R.drawable.lu_rocket, Color(0xFF2B6CF0), Color(0xFF56B3FF)),
        "cong-cu" to NhomHinh("Công cụ", R.drawable.lu_wand_sparkles, Color(0xFF2E9E5B), Color(0xFF8BD66B)),
    )
    fun cua(nhom: List<String>): NhomHinh = nhom.firstNotNullOfOrNull { BANG[it] } ?: MAC_DINH
    fun ten(n: String): String = BANG[n]?.ten ?: n
}

/** Ô hình vuông bo góc: nền chuyển màu theo nhóm, biểu tượng trắng ở giữa. */
@Composable
internal fun OHinhGoi(h: NhomHinh, kich: Int = 64, modifier: Modifier = Modifier) {
    Box(
        modifier.size(kich.dp).clip(RoundedCornerShape((kich / 4).dp)).background(Brush.linearGradient(listOf(h.tren, h.duoi))),
        contentAlignment = Alignment.Center,
    ) { Lu(h.icon, Modifier.size((kich * 0.5f).dp), tint = Color.White) }
}

/** Ứng dụng riêng "Chợ kỹ năng": khám phá gói cộng đồng, xem gói đã cài và tự tạo kỹ năng. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoKyNangScreen() {
    val context = LocalContext.current
    val app = context.applicationContext
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var kyNang by remember { mutableStateOf(KyNangKho.danhSach(app)) }
    Page("Chợ kỹ năng") {
        item { ChoDau() }
        item {
            androidx.compose.material3.ScrollableTabRow(tab, edgePadding = 0.dp) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Khám phá") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Đã cài (${kyNang.size})") })
                Tab(tab == 2, { tab = 2 }, text = { Text("Tạo kỹ năng") })
                Tab(tab == 3, { tab = 3 }, text = { Text("Cộng đồng") })
            }
        }
        when (tab) {
            0 -> {
                item { ChoCachDung() }
                item { ChoKhamPha(onDaCai = { kyNang = KyNangKho.danhSach(app) }) }
            }
            1 -> item { ChoDaCai(kyNang) { kyNang = KyNangKho.danhSach(app) } }
            3 -> item { CongDongTab() }
            else -> item {
                Panel { TaoKyNangPanel(onDaLuu = { kyNang = KyNangKho.danhSach(app) }) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoDau() {
    val tren = MaterialTheme.colorScheme.primary
    val duoi = androidx.compose.ui.graphics.lerp(tren, MaterialTheme.colorScheme.tertiary, 0.35f)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(tren, duoi))).padding(20.dp)) {
        // Vài vòng tròn mờ làm nền cho đỡ phẳng.
        Box(Modifier.align(Alignment.TopEnd).size(120.dp).background(Color.White.copy(alpha = 0.10f), CircleShape))
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 70.dp).size(56.dp).background(Color.White.copy(alpha = 0.08f), CircleShape))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Dạy PAOS thêm cách làm việc mới bằng gói kỹ năng do cộng đồng chia sẻ. Chọn, cài một chạm, PAOS tự dùng khi bạn hỏi.",
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                listOf("Miễn phí", "Đã kiểm duyệt", "Không chạy mã").forEach { chu ->
                    Box(Modifier.background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text(chu, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChoCachDung() {
    Panel {
        Text("Cách dùng", style = MaterialTheme.typography.titleSmall)
        listOf(
            Triple(R.drawable.lu_search, "Chọn gói", "Xem mô tả, nhóm và dung lượng của từng gói."),
            Triple(R.drawable.lu_download, "Cài một chạm", "Gói chỉ nạp khi mã kiểm khớp, không đọc dữ liệu của bạn."),
            Triple(R.drawable.lu_sparkles, "Dùng ngay", "Hỏi như bình thường, PAOS tự chọn kỹ năng phù hợp."),
        ).forEach { (icon, ten, mo) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NenIcon(icon, Mau.YKhoa, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(ten, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(mo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoKhamPha(onDaCai: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ds by remember { mutableStateOf<List<ChoKyNang.Muc>?>(null) }
    var daCai by remember { mutableStateOf(ChoKyNang.daCai(context)) }
    var tai by remember { mutableIntStateOf(0) }
    var loiMang by remember { mutableStateOf(false) }
    var dangCai by remember { mutableStateOf<String?>(null) }
    var tin by remember { mutableStateOf<String?>(null) }
    var nhom by remember { mutableStateOf<String?>(null) }
    var tuKhoa by rememberSaveable { mutableStateOf("") }
    var xem by remember { mutableStateOf<ChoKyNang.Muc?>(null) }
    var moY by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tai) {
        val r = withContext(Dispatchers.IO) { ChoKyNang.taiDanhMuc(context) }
        loiMang = r == null; if (r != null) ds = r
    }
    fun cai(m: ChoKyNang.Muc) {
        if (dangCai != null) return
        dangCai = m.id; tin = null
        scope.launch {
            val r = withContext(Dispatchers.IO) { ChoKyNang.cai(context, m) }
            daCai = ChoKyNang.daCai(context); dangCai = null; tin = r; onDaCai()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val list = ds
        when {
            list == null && loiMang -> Panel { Text("Chưa tải được danh mục. Kiểm tra mạng rồi bấm Làm mới.", style = MaterialTheme.typography.bodyMedium) }
            list == null -> Panel { Text("Đang tải danh mục…", style = MaterialTheme.typography.bodyMedium) }
            list.isEmpty() -> Panel { Text("Chợ chưa có gói nào. Bạn có thể tự tạo kỹ năng ở tab Tạo kỹ năng.", style = MaterialTheme.typography.bodyMedium) }
            else -> {
                val (monY, khac) = list.partition(YKhoa::la)
                if (moY) { KhoYKhoa(monY, daCai, dangCai, { moY = false }, { xem = it }) { cai(it) } } else {
                if (monY.isNotEmpty() && tuKhoa.isBlank()) TheYKhoa(monY, daCai) { moY = true }
                androidx.compose.material3.OutlinedTextField(
                    value = tuKhoa,
                    onValueChange = { tuKhoa = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Tìm môn học hoặc kỹ năng…") },
                )
                val thuTu = listOf("hoc-hoi", "tu-duy", "cong-cu", "tinh-toan")
                val nhoms = khac.flatMap { it.nhom }.distinct().sortedWith(compareBy({ thuTu.indexOf(it).let { i -> if (i < 0) 99 else i } }, { it }))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(nhom == null, { nhom = null }, { Text("Tất cả · ${khac.size}") })
                    nhoms.forEach { n ->
                        val dem = khac.count { n in it.nhom }
                        FilterChip(nhom == n, { nhom = n }, { Text("${ChoHinh.ten(n)} · $dem") })
                    }
                }
                val q = tuKhoa.trim().lowercase()
                val daLoc = (if (tuKhoa.isBlank()) khac else list).filter { m ->
                    (nhom == null || nhom in m.nhom) &&
                        (q.isEmpty() || m.ten.lowercase().contains(q) || m.moTa.lowercase().contains(q) || m.nhom.any { it.contains(q) })
                }
                if (daLoc.isEmpty()) Panel { Text("Không có gói nào khớp bộ lọc.", style = MaterialTheme.typography.bodyMedium) }
                daLoc.forEach { m ->
                    ChoTheGoi(m, ChoKyNang.trangThai(m, daCai), dangCai, onMo = { xem = m }, onCai = { cai(m) })
                }
                }
            }
        }
        tin?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        OutlinedButton({ tai++ }) { Text("Làm mới danh mục") }
    }
    xem?.let { m -> ChoChiTiet(m, ChoKyNang.trangThai(m, daCai), dangCai, onDong = { xem = null }, onCai = { cai(m) }) }
}

@Composable
internal fun ChoTheGoi(m: ChoKyNang.Muc, tt: ChoKyNang.TrangThai, dangCai: String?, onMo: () -> Unit, onCai: () -> Unit) {
    val h = ChoHinh.cua(m.nhom)
    Card(
        onClick = onMo, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            OHinhGoi(h, 64)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(m.ten, style = MaterialTheme.typography.titleMedium)
                Text(m.moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                Text("${m.soKyNang} kỹ năng · ${(m.kichThuoc + 1023) / 1024} KB · ${m.tacGia}", style = MaterialTheme.typography.labelMedium)
                if (m.yKhoa) Text("Có nội dung y khoa, xem lưu ý trước khi cài", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                NutCaiGoi(tt, dangCai == m.id, dangCai != null, onCai)
            }
        }
    }
}

@Composable
internal fun NutCaiGoi(tt: ChoKyNang.TrangThai, dang: Boolean, khoa: Boolean, onCai: () -> Unit) {
    when (tt) {
        ChoKyNang.TrangThai.DA_CAI -> Text("Đã cài", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        else -> Button(onCai, enabled = !khoa) {
            Text(if (dang) "Đang cài…" else if (tt == ChoKyNang.TrangThai.CO_BAN_MOI) "Cập nhật" else "Cài")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoChiTiet(m: ChoKyNang.Muc, tt: ChoKyNang.TrangThai, dangCai: String?, onDong: () -> Unit, onCai: () -> Unit) {
    val context = LocalContext.current
    val h = ChoHinh.cua(m.nhom)
    AlertDialog(
        onDismissRequest = onDong,
        icon = { OHinhGoi(h, 56) },
        title = { Text(m.ten) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(m.moTa, style = MaterialTheme.typography.bodyMedium)
                Text("Tác giả: ${m.tacGia} · Giấy phép ${m.giayPhep}", style = MaterialTheme.typography.bodySmall)
                Text("${m.soKyNang} kỹ năng" + (if (m.soHat > 0) " · ${m.soHat} hạt tri thức" else "") + " · ${(m.kichThuoc + 1023) / 1024} KB · v${m.phienBan}", style = MaterialTheme.typography.bodySmall)
                if (m.nhom.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    m.nhom.filterNot { it in YKhoa.NHOM_CU }.forEach { n -> Text(ChoHinh.ten(n), Modifier.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium) }
                }
                if (m.yKhoa) Text("Nội dung y khoa: ${m.yKhoaCanhBao}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                m.canhBao.forEach { Text("Lưu ý: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { NutCaiGoi(tt, dangCai == m.id, dangCai != null) { onCai(); onDong() } },
        dismissButton = {
            Row {
                TextButton({
                    val gui = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, "Báo cáo gói PAOS \"${m.id}\" v${m.phienBan}: ")
                    context.startActivity(android.content.Intent.createChooser(gui, "Báo cáo gói này").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("Báo cáo") }
                TextButton(onDong) { Text("Đóng") }
            }
        },
    )
}

@Composable
internal fun ChoDaCai(ds: List<KyNangKho.Muc>, lamMoi: () -> Unit) {
    val context = LocalContext.current.applicationContext
    if (ds.isEmpty()) {
        Panel { Text("Chưa có kỹ năng nào. Sang tab Khám phá để cài gói đầu tiên.", style = MaterialTheme.typography.bodyMedium) }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ds.forEach { m ->
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OHinhGoi(ChoHinh.cua(listOf(m.kyNang.nhom)), 44)
                    Column(Modifier.weight(1f)) {
                        Text(m.kyNang.ten, style = MaterialTheme.typography.bodyLarge)
                        Text(m.kyNang.moTa.ifBlank { ChoHinh.ten(m.kyNang.nhom) } + if (m.loi) " · đi kèm PAOS" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                    Switch(m.bat, { on -> KyNangKho.datBat(context, m.kyNang.id, on); lamMoi() }, Modifier.nhan("Bật ${m.kyNang.ten}"))
                }
                if (!m.loi) Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)) {
                    TextButton({ KyNangKho.go(context, m.kyNang.id); lamMoi() }) { Text("Gỡ", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}
