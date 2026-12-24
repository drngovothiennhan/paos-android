package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TroGiang
import com.drtamphuc.aiteam.os.lesson.TrongTam
import com.drtamphuc.aiteam.os.lesson.TroGiang.Viec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Gọi AI cho trợ giảng của một cuộc họp: dùng AI mạnh trên mạng, lỗi hoặc chưa nối thì dùng AI trong máy. Câu trả lời lưu vào cuộc họp.
 */
class PhienGiang(
    private val goc: android.content.Context,
    private val bai: () -> LessonStore.Meta,
    private val luu: (LessonStore.Meta) -> Unit,
) {
    fun dang(khoa: String) = com.drtamphuc.aiteam.os.nen.ViecNen.dang(khoaNen(khoa))
    private fun khoaNen(khoa: String) = "bai:" + bai().token + ":" + khoa
    val loi = mutableStateMapOf<String, String>()

    fun traLoi(khoa: String): String? = bai().giang[khoa]

    fun hoi(v: Viec, noiDung: String, cauHoi: String = ""): String {
        val khoa = TroGiang.khoa(v, noiDung, cauHoi)
        if (dang(khoa) || traLoi(khoa) != null) return khoa
        val cau = TroGiang.loi(v, noiDung, bai().title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ").removePrefix("Cuộc họp: "), cauHoi)
        return chay(khoa, cau, "Trợ giảng: " + cauHoi.ifBlank { v.nhan })
    }

    /** Khoá lưu kết quả tự phân tích của đúng nội dung này (đổi nội dung thì phân tích lại). */
    fun khoaTuPhanTich(noiDung: String) = TrongTam.KHOA_AI + ":" + noiDung.hashCode().toString(16)

    /** Kết quả AI đã lưu cho nội dung này, hoặc null. */
    fun ketAi(noiDung: String, soDoan: Int): TrongTam.Ket? = traLoi(khoaTuPhanTich(noiDung))?.let { TrongTam.doc(it, soDoan) }

    /**
     * AI đọc cả bài một lần, không cần người học chạm hay đánh dấu. [lan] = true khi do người học bấm "Phân tích lại"
     * (được báo lỗi); tự chạy thì im lặng, chỉ dùng luật trên máy nếu chưa có AI.
     */
    fun tuPhanTich(noiDung: String, lan: Boolean = false): String {
        val khoa = khoaTuPhanTich(noiDung)
        if (dang(khoa)) return khoa
        if (lan) { loi.remove(khoa); xoa(khoa) } else if (traLoi(khoa) != null || loi.containsKey(khoa)) return khoa
        val cau = TrongTam.loiNhoAi(bai().title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ").removePrefix("Cuộc họp: "), TroGiang.chiaDoan(noiDung))
        return chay(khoa, cau, "Trợ giảng tự tìm trọng tâm", luu = { it.trim() })
    }

    private fun chay(khoa: String, cau: String, nhan: String, luu: ((String) -> String)? = null): String {
        loi.remove(khoa)
        val token = bai().token
        com.drtamphuc.aiteam.os.nen.ViecNen.chay(goc, khoaNen(khoa), "bai:$token", nhan, com.drtamphuc.aiteam.os.Screen.LESSON, token) {
            var ok = false
            runCatching {
                suspend fun may() = withContext(Dispatchers.IO) { TroGiang.trongMay(goc, TroGiang.HE_THONG, cau) }
                suspend fun mang() = hoiAiChung(goc, TroGiang.HE_THONG, cau, cau, choToiDa = 240_000)
                runCatching { mang() }.fold({ it ?: may() }, { e -> may() ?: throw e })
            }.onSuccess { r ->
                if (r == null) loi[khoa] = "Chưa có AI: nối AI của bạn ở Cài đặt, tải gói mô hình, hoặc nhờ app AI bên dưới."
                else {
                    // Đọc lại bản mới nhất: trong lúc chờ, người học có thể đã rời màn và ghi thêm.
                    val moi = LessonStore.get(goc, token) ?: return@onSuccess
                    val chu = if (luu != null) luu(r.first) else r.first.trim() + "\n\n_— ${r.second}_"
                    this.luu(moi.copy(giang = moi.giang + (khoa to chu)))
                    ok = true
                }
            }.onFailure { loi[khoa] = "AI chưa trả lời được: ${it.loiViet()}" }
            ok
        }
        return khoa
    }

    fun xoa(khoa: String) { luu(bai().copy(giang = bai().giang - khoa)) }
}

/** Một câu trả lời của trợ giảng (đang chờ, lỗi hoặc đã có), ngay dưới nội dung được hỏi. */
@Composable
private fun TraLoi(p: PhienGiang, khoa: String, tieuDe: String, cauNho: String) {
    val kq = p.traLoi(khoa)
    val dang = p.dang(khoa)
    val loi = p.loi[khoa]
    if (kq == null && !dang && loi == null) return
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tieuDe, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (kq != null) TextButton({ p.xoa(khoa) }) { Text("Bỏ") }
            }
            if (dang) LinearProgressIndicator(Modifier.fillMaxWidth())
            loi?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                NhoAiHang(cauNho) {}
            }
            kq?.let { MarkdownText(it) }
        }
    }
}

/** Dấu son: con dấu đỏ nhỏ đóng lên đoạn máy cho là cần tập trung, kèm lý do ngắn. */
@Composable
fun DauSon(d: TrongTam.Diem) {
    Row(Modifier.padding(bottom = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(color = ChuSa, shape = androidx.compose.foundation.shape.RoundedCornerShape(3.dp)) {
            Text(d.loai.nhan, Modifier.padding(horizontal = 6.dp, vertical = 1.dp), color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelSmall)
        }
        if (d.ly.isNotBlank()) Text(d.ly, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Đỏ chu sa của con dấu: dùng duy nhất cho điểm trọng tâm để mắt tìm thấy ngay. */
val ChuSa = androidx.compose.ui.graphics.Color(0xFFB8372A)

/** Trợ giảng báo ngay những điểm cần tập trung của bài, không đợi người học hỏi hay đánh dấu. */
@Composable
fun TrongTamPanel(ket: TrongTam.Ket, doan: List<TroGiang.Doan>, dang: Boolean, onLai: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cần tập trung (${ket.diem.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onLai, enabled = !dang) { Text(if (dang) "AI đang đọc bài…" else if (ket.tuAi) "Phân tích lại" else "Nhờ AI đọc kỹ") }
        }
        if (dang) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(if (ket.tuAi) "AI đã đọc cả bài và chọn các điểm dưới đây." else "Máy tìm sẵn theo lời giảng viên nhấn mạnh và mốc bạn bấm; bấm \"Nhờ AI đọc kỹ\" để AI soát lại.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ket.diem.distinctBy { doan.getOrNull(it.so)?.md }.take(8).forEach { d ->
            val chu = com.drtamphuc.aiteam.os.util.GuiKeep.chuThuan(doan.getOrNull(d.so)?.md.orEmpty()).replace(Regex("^[-*•]\\s+"), "").replace(Regex("\\s+"), " ").take(140)
            Column(Modifier.padding(vertical = 4.dp)) { DauSon(d); Text(chu, style = MaterialTheme.typography.bodyMedium) }
        }
        if (ket.thuatNgu.isNotEmpty()) {
            Text("Thuật ngữ", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
            ket.thuatNgu.take(8).forEach { Text("• ${it.tu}: ${it.nghia}", style = MaterialTheme.typography.bodyMedium) }
        }
        if (ket.cauHoi.isNotEmpty()) {
            Text("Tự kiểm tra", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
            ket.cauHoi.take(5).forEach { c ->
                var hien by rememberSaveable(c.hoi) { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().clickable { hien = !hien }.padding(vertical = 3.dp)) {
                    Text(c.hoi, style = MaterialTheme.typography.bodyMedium)
                    if (hien) Text(c.dap, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    else Text("Chạm để xem đáp án", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Một đoạn bài: chạm để hiện thao tác ngay tại chỗ. [onNghe] null khi đoạn không có mốc giờ hoặc không còn ghi âm. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoanBai(p: PhienGiang, d: TroGiang.Doan, mo: Boolean, danhDau: Boolean, onMo: () -> Unit, onDanhDau: () -> Unit, onNghe: (() -> Unit)?, diem: TrongTam.Diem? = null) {
    if (d.tieuDe) { MarkdownText(d.md, Modifier.fillMaxWidth().padding(top = 8.dp)); return }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
            color = when {
                mo -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                danhDau -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.surface
            },
        ) {
            // Không dùng vùng chọn chữ ở đây để một lần chạm là mở thao tác.
            val khoi = remember(d.md) { parseMarkdown(d.md) }
            val nen = MaterialTheme.colorScheme.surfaceVariant
            Column(Modifier.clickable(onClick = onMo).padding(horizontal = 8.dp, vertical = 6.dp)) {
                if (diem != null) DauSon(diem)
                khoi.forEach { b ->
                    val chu = when (b) {
                        is MdBlock.Bullet -> b.marker + " " + b.text
                        is MdBlock.Paragraph -> b.text
                        is MdBlock.Quote -> b.text
                        is MdBlock.Heading -> b.text
                        is MdBlock.Code -> b.content
                        MdBlock.Rule -> ""
                        is MdBlock.Table -> (listOf(b.header) + b.rows).filter { it.isNotEmpty() }.joinToString("\n") { it.joinToString(" · ") }
                    }
                    Text(buildInlineMarkdown((if (danhDau) "⭐ " else "") + chu, nen), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        if (mo) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ p.hoi(Viec.GIANG_LAI, d.md) }, label = { Text("Giảng lại đoạn này") })
            AssistChip({ p.hoi(Viec.DINH_NGHIA, d.md) }, label = { Text("Giải nghĩa") })
            AssistChip(onDanhDau, label = { ChuHinh(if (danhDau) "Bỏ trọng tâm" else "⭐ Trọng tâm") })
            if (onNghe != null) AssistChip(onNghe, label = { ChuHinh("▶ Nghe đoạn này") })
        }
        TraLoi(p, TroGiang.khoa(Viec.GIANG_LAI, d.md), "Giảng lại", TroGiang.loi(Viec.GIANG_LAI, d.md, ""))
        TraLoi(p, TroGiang.khoa(Viec.DINH_NGHIA, d.md), "Giải nghĩa", TroGiang.loi(Viec.DINH_NGHIA, d.md, ""))
    }
}
