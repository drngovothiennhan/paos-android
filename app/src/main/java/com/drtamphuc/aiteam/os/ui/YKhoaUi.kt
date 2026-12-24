package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.congdong.ChoKyNang

/** Một mục Y khoa duy nhất, bên trong chia chuyên ngành rồi tới từng môn. Hàm thuần, có test. */
internal object YKhoa {
    val NHOM_CU = setOf("y1", "y2", "y3", "chuyen-nganh")
    private val NGANH = listOf("co-so" to "Y học cơ sở", "lam-sang" to "Lâm sàng", "yhct" to "Y học cổ truyền", "cong-dong" to "Sức khoẻ cộng đồng", "ngoai-ngu" to "Ngoại ngữ y khoa")
    fun la(m: ChoKyNang.Muc) = m.nganh.isNotBlank() || m.id.startsWith("mon-") || m.nhom.any { it in NHOM_CU }
    /** Ngành lạ do kho thêm sau này vẫn hiện, xếp cuối. */
    fun chia(ds: List<ChoKyNang.Muc>): List<Pair<String, List<ChoKyNang.Muc>>> {
        val biet = NGANH.map { it.first }.toSet()
        return NGANH.mapNotNull { (id, ten) -> ds.filter { it.nganh == id }.takeIf { it.isNotEmpty() }?.let { ten to it } } +
            ds.filter { it.nganh !in biet }.takeIf { it.isNotEmpty() }?.let { listOf("Môn khác" to it) }.orEmpty()
    }
    fun ngay(ds: List<ChoKyNang.Muc>): String = ds.maxOfOrNull { it.capNhat }.orEmpty().split("-").let { if (it.size == 3) "${it[2].toInt()}/${it[1].toInt()}/${it[0]}" else "" }
}

/** Lối vào duy nhất cho mọi môn Y khoa. */
@Composable
internal fun TheYKhoa(ds: List<ChoKyNang.Muc>, daCai: Map<String, String>, mo: () -> Unit) {
    val h = ChoHinh.cua(listOf("y-khoa")); val co = ds.count { it.id in daCai }; val moi = ChoKyNang.canCapNhat(ds, daCai).size
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(h.tren, h.duoi))).clickable(role = Role.Button, onClick = mo).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        HinhApp(R.drawable.ap_y_khoa, 52.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Y khoa", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
            Text("${ds.size} môn, ${ds.sumOf { it.soBai }} bài", style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Text(if (moi > 0) "$moi môn có bản mới" else if (co > 0) "Đã cài $co môn" else "Chọn môn để cài", style = MaterialTheme.typography.bodySmall, color = Color.White)
        }
        Lu(R.drawable.lu_chevron_right, Modifier.size(24.dp), tint = Color.White)
    }
}

@Composable
internal fun KhoYKhoa(ds: List<ChoKyNang.Muc>, daCai: Map<String, String>, dangCai: String?, ve: () -> Unit, xem: (ChoKyNang.Muc) -> Unit, cai: (ChoKyNang.Muc) -> Unit) {
    val c = LocalContext.current
    var tu by remember { mutableStateOf(ChoKyNang.tuCapNhat(c)) }
    var tim by remember { mutableStateOf("") }
    androidx.activity.compose.BackHandler(onBack = ve)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CompositionLocalProvider(LocalBack provides ve) { DauTrang("Y khoa", mic = false) }
        Text("${ds.size} môn, ${ds.sumOf { it.soBai }} bài" + YKhoa.ngay(ds).let { if (it.isBlank()) "" else ". Cập nhật $it" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tự cập nhật môn đã cài", style = MaterialTheme.typography.titleSmall)
                Text("Có bài mới là tải về, không phải cài lại.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(tu, { tu = it; ChoKyNang.datTuCapNhat(c, it) }, Modifier.nhan("Tự cập nhật môn đã cài"))
        }
        OutlinedTextField(tim, { tim = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Tìm môn…") })
        val g = com.drtamphuc.aiteam.os.ngay.KhongGian.gon(tim.trim())
        val loc = ds.filter { g.isBlank() || g in com.drtamphuc.aiteam.os.ngay.KhongGian.gon(it.ten + " " + it.moTa) }
        if (loc.isEmpty()) Text("Không có môn nào khớp.")
        YKhoa.chia(loc).forEach { (ten, mon) ->
            Text(ten, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Panel {
                mon.forEach { m ->
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { xem(m) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(m.ten, style = MaterialTheme.typography.titleSmall)
                            Text(if (m.soBai > 0) "${m.soBai} bài" else m.moTa, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NutCaiGoi(ChoKyNang.trangThai(m, daCai), dangCai == m.id, dangCai != null) { cai(m) }
                    }
                }
            }
        }
        Text("Tài liệu học tập, không thay thế khám chữa bệnh hay kê đơn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
