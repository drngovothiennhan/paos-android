package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.lesson.DocPdf
import com.drtamphuc.aiteam.os.lesson.GiangBai
import com.drtamphuc.aiteam.os.lesson.GiangBai.Tin
import com.drtamphuc.aiteam.os.lesson.GiangBai.Viec
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TroGiang
import com.drtamphuc.aiteam.os.nen.ViecNen
import com.drtamphuc.aiteam.os.util.loiViet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Một buổi trò chuyện với trợ giảng. Gọi AI chạy nền: rời màn vẫn soạn tiếp, quay lại thấy đủ tin. */
class PhienNhan(private val goc: android.content.Context, private val token: String, private val bai: () -> LessonStore.Meta, private val luu: (LessonStore.Meta) -> Unit,
                /** (lời hệ thống, câu) → trả lời; null khi máy chưa có AI nào. */
                private val hoiAi: suspend (String, String) -> String? = { sys, c ->
                    suspend fun may() = withContext(Dispatchers.IO) { TroGiang.trongMay(goc, sys, c) }
                    runCatching { hoiAiChung(goc, sys, c, "$sys\n\n$c", choToiDa = 240_000) }.fold({ it ?: may() }, { e -> may() ?: throw e })?.first
                }) {
    val khoaNen = "giang:$token"
    val dang get() = ViecNen.dang(khoaNen)
    var loi by mutableStateOf<String?>(null)
    val tin get() = GiangBai.doc(bai().giang[GiangBai.KHOA_CHAT])
    val phan get() = bai().giang[GiangBai.KHOA_PHAN]?.toIntOrNull() ?: 0

    private fun ghi(vararg kv: Pair<String, String>) { val m = LessonStore.get(goc, token) ?: bai(); luu(m.copy(giang = m.giang + kv)) }
    fun toi(i: Int) = ghi(GiangBai.KHOA_PHAN to i.toString())
    fun lamLai() { loi = null; val m = LessonStore.get(goc, token) ?: bai(); luu(m.copy(giang = m.giang - GiangBai.KHOA_CHAT - GiangBai.KHOA_PHAN)) }

    fun gui(v: Viec, ds: List<GiangBai.Phan>, loiGiang: String?, i: Int = phan, cau: String = "") {
        if (dang || ds.isEmpty()) return
        loi = null
        val o = i.coerceIn(0, ds.lastIndex); val truoc = tin
        val minh = when (v) { Viec.GIANG -> ""; Viec.HOI -> cau; else -> v.nhan }
        ghi(GiangBai.KHOA_PHAN to o.toString(), GiangBai.KHOA_CHAT to GiangBai.ghi(if (minh.isBlank()) truoc else truoc + Tin(false, minh, o)))
        val ten = bai().title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ")
        ViecNen.chay(goc, khoaNen, "bai:$token", "Trợ giảng: $ten", Screen.LESSON, token) {
            runCatching {
                // Cách giảng của thầy cô chỉ cần rút một lần cho mỗi bài; không rút được thì vẫn giảng.
                if (bai().giang[GiangBai.KHOA_GIONG] == null && (loiGiang?.length ?: 0) >= 1_500)
                    runCatching { hoiAi("Bạn quan sát cách giảng bài. Trả lời tiếng Việt, gạch đầu dòng ngắn.", GiangBai.loiGiong(loiGiang!!)) }.getOrNull()?.trim()?.takeIf { it.length > 40 }?.let { ghi(GiangBai.KHOA_GIONG to it.take(2_000)) }
                val giong = (LessonStore.get(goc, token) ?: bai()).giang[GiangBai.KHOA_GIONG]
                hoiAi(GiangBai.heThong(giong), GiangBai.loi(v, ten, ds, o, truoc, cau))
            }.fold({ r ->
                val moi = GiangBai.tachTin(r.orEmpty(), o, v == Viec.GIANG)
                if (moi.isEmpty()) { loi = if (r == null) "Chưa có AI: nối AI của bạn ở Cài đặt, hoặc tải AI trong máy." else "AI trả lời trống, thử lại giúp."; false }
                else { ghi(GiangBai.KHOA_CHAT to GiangBai.ghi((LessonStore.get(goc, token) ?: bai()).let { GiangBai.doc(it.giang[GiangBai.KHOA_CHAT]) } + moi)); true }
            }, { loi = "AI chưa trả lời được: ${it.loiViet()}"; false })
        }
    }
}

/** Màn trò chuyện với trợ giảng của một buổi học. */
@Composable
internal fun GiangBaiChat(p: PhienNhan, meta: LessonStore.Meta, slide: String?, loiGiang: String?, thayThe: String, doc: PdfDoc?, dangDocSlide: Boolean, docSlide: () -> Unit, nhacOn: () -> Unit, modifier: Modifier = Modifier) {
    val ds = remember(slide, loiGiang, thayThe, meta.pages) { GiangBai.chiaPhan(slide, loiGiang ?: thayThe.takeIf { slide == null }, meta.pages) }
    val tin = remember(meta.giang[GiangBai.KHOA_CHAT]) { p.tin }
    val o = p.phan.coerceIn(0, maxOf(0, ds.lastIndex))
    val cs = MaterialTheme.colorScheme
    var cau by rememberSaveable { mutableStateOf("") }
    var chon by remember { mutableStateOf(false) }
    val y = rememberLazyListState()
    LaunchedEffect(tin.size, p.dang) { val n = y.layoutInfo.totalItemsCount; if (tin.isNotEmpty() && n >= 0) y.animateScrollToItem(maxOf(0, tin.size - 1 + if (p.dang) 1 else 0)) }
    val coSlide = meta.pdfFile != null && !laGiayTrang(meta.pdfFile)
    Column(modifier.fillMaxWidth().imePadding(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (ds.isNotEmpty() && tin.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextButton({ chon = true }) { Text("Phần ${o + 1}/${ds.size} · ${ds[o].nhan} ▾", maxLines = 1) }
                    DropdownMenu(chon, { chon = false }, Modifier.heightIn(max = 420.dp)) {
                        ds.forEachIndexed { i, x ->
                            val ten = (x.slide.ifBlank { x.loi }).lineSequence().first { it.isNotBlank() }.trim().take(42)
                            DropdownMenuItem({ Text("${i + 1}. ${x.nhan} · $ten", maxLines = 2) }, { chon = false; p.gui(Viec.GIANG, ds, loiGiang, i) }, enabled = !p.dang)
                        }
                    }
                }
                TextButton({ p.lamLai() }, enabled = !p.dang) { Text("Học lại từ đầu") }
            }
            LinearProgressIndicator({ (o + 1f) / ds.size }, Modifier.fillMaxWidth())
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = y, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tin.isEmpty()) item("chao") {
                Panel {
                    Text("Giảng lại bài này cho bạn", style = MaterialTheme.typography.titleMedium)
                    Text(when {
                        ds.isEmpty() -> "Bài chưa có nội dung. Chép lời ghi âm, mở PDF hoặc ghi chú thêm rồi quay lại đây."
                        slide != null && loiGiang != null -> "Trợ giảng đi lần lượt ${ds.size} phần theo slide, dùng đúng lời và cách giảng của thầy cô."
                        slide != null -> "Bài chưa có lời giảng, trợ giảng sẽ đi theo slide: ${ds.size} phần."
                        else -> "Trợ giảng đi lần lượt ${ds.size} phần theo lời thầy cô đã giảng."
                    }, style = MaterialTheme.typography.bodyMedium)
                    if (coSlide && slide == null) OutlinedButton(docSlide, enabled = !dangDocSlide) { Text(if (dangDocSlide) "Đang đọc slide…" else "Đọc slide để giảng theo từng trang") }
                    if (ds.isNotEmpty()) Button({ p.gui(Viec.GIANG, ds, loiGiang, 0) }, enabled = !p.dang) { Text("Bắt đầu giảng") }
                }
            }
            itemsIndexed(tin, key = { i, _ -> i }) { _, t ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (t.ai) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val trang = ds.getOrNull(t.phan)?.trang
                    if (t.hien && trang != null && doc != null) AnhTrang(doc, trang)
                    Surface(shape = if (t.ai) RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp) else RoundedCornerShape(18.dp, 6.dp, 18.dp, 18.dp),
                        color = if (t.ai) cs.surfaceVariant.copy(alpha = 0.6f) else cs.primaryContainer, contentColor = if (t.ai) cs.onSurface else cs.onPrimaryContainer, modifier = Modifier.widthIn(max = 520.dp).padding(start = if (t.ai) 0.dp else 40.dp, end = if (t.ai) 24.dp else 0.dp)) {
                        if (t.ai) MarkdownText(t.chu, Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) else Text(t.chu, Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                    }
                }
            }
            if (p.dang) item("dang") { Text("Trợ giảng đang soạn…", Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            p.loi?.let { item("loi") { Text(it, Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall, color = cs.error) } }
        }
        if (tin.isNotEmpty() && ds.isNotEmpty()) {
            val het = o >= ds.lastIndex
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!het) Button({ p.gui(Viec.GIANG, ds, loiGiang, o + 1) }, enabled = !p.dang) { Text(Viec.GIANG.nhan) }
                else AssistChip(nhacOn, label = { Text("Hết bài, nhắc ôn lại") })
                listOf(Viec.CHUA_HIEU, Viec.VI_DU, Viec.DO).forEach { v -> AssistChip({ p.gui(v, ds, loiGiang, o) }, label = { Text(v.nhan) }, enabled = !p.dang) }
            }
            OutlinedTextField(cau, { cau = it }, Modifier.fillMaxWidth(), placeholder = { Text("Hỏi hoặc trả lời trợ giảng…") }, maxLines = 4, shape = RoundedCornerShape(22.dp),
                trailingIcon = { TextButton({ p.gui(Viec.HOI, ds, loiGiang, o, cau.trim()); cau = "" }, enabled = cau.isNotBlank() && !p.dang) { Text("Gửi") } })
        }
    }
}

/** Ảnh trang slide đang giảng; chạm để phóng to. */
@Composable
private fun AnhTrang(doc: PdfDoc, trang: Int) {
    var to by remember { mutableStateOf(false) }
    val anh by produceState<android.graphics.Bitmap?>(null, doc, trang) { value = runCatching { doc.render((trang - 1).coerceIn(0, doc.pages - 1), 1000) }.getOrNull() }
    anh?.let { Image(it.asImageBitmap(), "Slide trang $trang", Modifier.fillMaxWidth(if (to) 1f else 0.72f).clip(RoundedCornerShape(14.dp)).clickable { to = !to }, contentScale = ContentScale.FillWidth) }
}
