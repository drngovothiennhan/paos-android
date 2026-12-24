package com.drtamphuc.aiteam.os.ui.note

import com.drtamphuc.aiteam.os.ui.ChuHinh
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.note.CongCu
import com.drtamphuc.aiteam.os.note.Hinh
import com.drtamphuc.aiteam.os.note.HinhHoc
import com.drtamphuc.aiteam.os.note.HopChu
import com.drtamphuc.aiteam.os.note.KhoAnh
import com.drtamphuc.aiteam.os.note.vuotQuaO
import com.drtamphuc.aiteam.os.note.KhoGhi
import com.drtamphuc.aiteam.os.note.KhungNhin
import com.drtamphuc.aiteam.os.note.MatViet
import com.drtamphuc.aiteam.os.note.Net
import com.drtamphuc.aiteam.os.note.NhanChu
import com.drtamphuc.aiteam.os.note.RONG
import com.drtamphuc.aiteam.os.note.SoGhi
import com.drtamphuc.aiteam.os.note.TRANG_NEN
import com.drtamphuc.aiteam.os.note.VeTrang
import com.drtamphuc.aiteam.os.ui.Lu
import com.drtamphuc.aiteam.os.ui.Text
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Ô chữ đang gõ ngay trên trang. */
@Stable
class GoChu(val s: SoGhi) {
    var trang by mutableIntStateOf(0); var id by mutableStateOf<String?>(null); var o by mutableStateOf(TextFieldValue("")); var mau: HopChu? = null
    val dang get() = id != null
    fun hop() = s.trang.getOrNull(trang)?.vat?.firstOrNull { it.id == id } as? HopChu ?: mau
    fun mo(i: Int, h0: HopChu, viTri: Int = h0.chu.length) { if (id != null && id != h0.id) dong(); trang = i; val h = dung(h0); mau = h; o = TextFieldValue(h.chu, TextRange(viTri.coerceIn(0, h.chu.length))); id = h.id }
    /** Ô chưa có trên trang (chưa gõ chữ nào) cũng nằm sẵn đúng hàng kẻ. */
    private fun dung(h: HopChu) = s.trang.getOrNull(trang)?.nan(h) ?: h
    fun dat(v: TextFieldValue) {
        val cu = o.text; o = if (v.text.length == cu.length + 1 && v.text.getOrNull(v.selection.start - 1) == '\n') tiepDanhSach(v) else v; val v = o; if (v.text == cu) return
        val goc = hop() ?: return; val m = goc.copy(chu = v.text).let { it.copy(cao = VeTrang.caoChu(it)) }
        if (v.text.length == cu.length + 1 && v.text.getOrNull(v.selection.start - 1)?.isWhitespace() == true) s.hetGop()
        s.ghiChu(trang, m)
    }
    fun doi(f: (HopChu) -> HopChu) { val h = hop() ?: return; val m = dung(f(h)).let { it.copy(cao = VeTrang.caoChu(it)) }; mau = m; if (s.trang[trang].vat.any { it.id == h.id }) { s.hetGop(); s.ghiChu(trang, m) } }
    /** Bọc phần đang bôi bằng dấu kiểu; bôi lại phần đã có thì gỡ ra. */
    fun boc(a: String, b: String = a) {
        val x = o.selection.min; val y = o.selection.max; val t = o.text; if (x == y) return
        val co = t.substring(0, x).endsWith(a) && t.substring(y).startsWith(b); s.hetGop()
        dat(if (co) TextFieldValue(t.substring(0, x - a.length) + t.substring(x, y) + t.substring(y + b.length), TextRange(x - a.length, y - a.length)) else TextFieldValue(t.substring(0, x) + a + t.substring(x, y) + b + t.substring(y), TextRange(x + a.length, y + a.length)))
    }
    /** Đặt hoặc gỡ dấu đầu dòng cho các dòng đang bôi. */
    fun dauDong(d: String) {
        val t = o.text; val a = t.lastIndexOf('\n', (o.selection.min - 1).coerceAtLeast(0)).let { if (it < 0 || o.selection.min == 0) 0 else it + 1 }; val b = t.indexOf('\n', o.selection.max).let { if (it < 0) t.length else it }
        val so = d == SO; val ds = t.substring(a, b).split('\n'); val co = ds.all { if (so) DONG_SO.containsMatchIn(it) else it.trimStart(' ').startsWith(d) }; val bo = Regex("^(#{1,4} |[-*] \\[[ xX]] |[-*] |\\d{1,3}\\. )")
        val m = ds.mapIndexed { i, l -> val lui = l.takeWhile { it == ' ' }; val than = l.drop(lui.length); if (d == THUT) "  $l" else if (d == LUI) l.removePrefix("  ") else if (co) lui + than.replace(bo, "") else lui + (if (so) "${i + 1}. " else d) + than.replace(bo, "") }.joinToString("\n"); s.hetGop(); dat(TextFieldValue(t.substring(0, a) + m + t.substring(b), if (ds.size > 1) TextRange(a, a + m.length) else TextRange((o.selection.max + m.length - (b - a)).coerceIn(0, t.length + m.length - (b - a)))))
    }
    fun dong() { val h = hop(); val i = trang; if (id != null && h != null && h.chu.isBlank() && s.trang.getOrNull(i)?.vat?.any { it.id == h.id } == true) s.suaVat(i, h.id, "chu") { null }; id = null; mau = null; s.hetGop() }
}

internal const val SO = "1. "; internal const val THUT = ">"; internal const val LUI = "<"
private val DONG_SO = Regex("^ *\\d{1,3}\\. ")
/** Xuống dòng trong danh sách: dòng mới có sẵn dấu hoặc số kế tiếp; dòng còn trống thì thôi danh sách. */
internal fun tiepDanhSach(v: TextFieldValue): TextFieldValue {
    val p = v.selection.start; val t = v.text; val a = t.lastIndexOf('\n', p - 2).let { if (p < 2) 0 else it + 1 }; val dong = t.substring(a, p - 1)
    val m = Regex("^( *)([-*] \\[[ xX]] |[-*] |(\\d{1,3})\\. )(.*)$").find(dong) ?: return v; val (lui, dau, so, chu) = m.destructured
    if (chu.isBlank()) return TextFieldValue(t.substring(0, a) + t.substring(p), TextRange(a))
    val them = lui + (if (so.isNotEmpty()) "${so.toInt() + 1}. " else if ('[' in dau) "- [ ] " else dau); return TextFieldValue(t.substring(0, p) + them + t.substring(p), TextRange(p + them.length))
}
private val DAU_DONG = Regex("(?m)^ *([-*]) (\\[( |x|X)] )?")
/** Người gõ chỉ thấy chữ đậm, chấm đầu dòng, ô đánh dấu; dấu kiểu vẫn nằm trong chữ nhưng thu lại không thấy. Số ký tự giữ nguyên để con trỏ luôn đúng chỗ. */
internal val KIEU_GO = VisualTransformation { t ->
    val an = SpanStyle(color = Color.Transparent, fontSize = 0.1.sp); val goc = t.text; val x = StringBuilder(goc); val dong = DAU_DONG.findAll(goc).toList()
    dong.forEach { m -> x[m.groups[1]!!.range.first] = if (m.groups[2] == null) '•' else if (m.groupValues[3] == " ") '☐' else '☑' }
    val a = buildAnnotatedString {
        append(x.toString()); var d = 0
        goc.split('\n').forEach { l -> Regex("^#{1,4} ").find(l)?.let { addStyle(an, d, d + it.value.length); addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.25.em), d + it.value.length, d + l.length) }; d += l.length + 1 }
        dong.forEach { m -> m.groups[2]?.range?.let { r -> addStyle(an, r.first, r.last); if (m.groupValues[3] != " ") addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), r.last + 1, goc.indexOf('\n', r.last).let { if (it < 0) goc.length else it }) } }
        listOf("\\*\\*(.+?)\\*\\*" to SpanStyle(fontWeight = FontWeight.Bold), "<u>(.+?)</u>" to SpanStyle(textDecoration = TextDecoration.Underline), "==(.+?)==" to SpanStyle(background = Color(0x80FFE082)), "(?<![*\\w])\\*([^*\\n]+?)\\*(?![*\\w])" to SpanStyle(fontStyle = FontStyle.Italic)).forEach { (r, k) ->
            Regex(r).findAll(goc).forEach { m -> val g = m.groups[1]!!.range; addStyle(an, m.range.first, g.first); addStyle(k, g.first, g.last + 1); addStyle(an, g.last + 1, m.range.last + 1) }
        }
    }
    TransformedText(a, OffsetMapping.Identity)
}

/** Kết quả AI chờ người dùng quyết định dùng thế nào. */
internal data class KetAi(val ten: String, val chu: String?, val nguon: String = "", val loi: String? = null, val goc: String = "")

/**
 * Mặt soạn dùng chung cho app Ghi chú và Buổi học & họp.
 * [than]: có phần thân gõ chữ ở trang đầu (app Ghi chú); không thì chạm đâu gõ đó. [moc]: chạm vào nét khi đang nghe lại.
 */
@Composable
fun SoanGhi(s: SoGhi, kn: KhungNhin, kho: KhoAnh, modifier: Modifier = Modifier, than: Boolean = false, chiDoc: Boolean = false, hienThanh: Boolean = true, toiGiay: Float = -1f, tepNghe: String = "", moc: (Net) -> Unit = {}, phat: (Hinh) -> Unit = {}, daThayBut: () -> Unit = {}, duoi: @Composable () -> Unit = {}) {
    val c = LocalContext.current; val sc = rememberCoroutineScope(); val go = remember(s) { GoChu(s) }
    var mo by remember { mutableStateOf<CongCu?>(null) }; var dan by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    var ket by remember { mutableStateOf<KetAi?>(null) }; var kieu by remember { mutableStateOf(false) }
    val bong = remember { FocusRequester() }
    LaunchedEffect(s.cc, chiDoc) { if (s.cc != CongCu.CHU || chiDoc) go.dong() }
    // Hoàn tác khi đang gõ: ô gõ phải theo đúng chữ trên trang.
    LaunchedEffect(s.ban) { if (go.dang) { val t = s.trang.getOrNull(go.trang)?.vat?.firstOrNull { it.id == go.id } as? HopChu; if (t != null && t.chu != go.o.text) go.o = TextFieldValue(t.chu, TextRange(t.chu.length)) } }
    fun moChu(i: Int, p: Offset, h: HopChu?) {
        if (h != null) { VeTrang.chamO(h, p.x, p.y)?.let { t -> s.suaVat(i, h.id) { (it as HopChu).copy(chu = t) }; return }
            val l = VeTrang.boChu(h); val d = l.getLineForVertical((p.y - h.y).toInt()); val v = if (l.text.length == h.chu.length) l.getOffsetForHorizontal(d, p.x - h.x) else if (p.y > h.y + h.cao - h.co) h.chu.length else { val dong = l.text.subSequence(0, l.getLineStart(d)).count { it == '\n' }; var k = 0; repeat(dong) { k = h.chu.indexOf('\n', k) + 1 }; h.chu.indexOf('\n', k).let { if (it < 0) h.chu.length else it } }
            go.mo(i, h, v) }
        else if (go.dang && !than) go.dong()
        else { val toi = android.graphics.Color.luminance(s.trang[i].nen) < 0.4f && s.trang[i].pdf < 0; val mau = if (toi) 0xFFF4F4F5.toInt() else 0xFF1B1B1F.toInt()
            go.mo(i, if (than && i == 0) (s.trang[0].vat.firstOrNull { it.id == KhoGhi.THAN } as? HopChu ?: HopChu(KhoGhi.THAN, 56f, 48f, 888f, "", mau, s.coChu)) else HopChu(s.ma(), p.x.coerceAtMost(RONG - 200f), (p.y - s.coChu * 0.7f).coerceAtLeast(8f), (RONG - 40f - p.x).coerceAtLeast(160f), "", mau, s.coChu)) }
    }
    fun hoiAnh(v: NhanChu.Viec) {
        val k = s.khungChon() ?: return; val i = s.trangChon; val t = s.trang[i]; val vat = s.vatChon(); val ma = s.chon.toList(); ket = KetAi(v.ten, null)
        val b = NhanChu.anhVung(t, vat, k, kho.a.entries.firstOrNull { it.key.startsWith("p${t.pdf}-") }?.value, { ten -> kho.a["a$ten"] }, v == NhanChu.Viec.CHU)
        sc.launch { val r = NhanChu.hoi(c, b, v); if (ket?.ten != v.ten) return@launch; if (r != null) s.chuNetDat(t.id, ma, if (v == NhanChu.Viec.CHU) r.first else "")
            ket = if (r == null) KetAi(v.ten, null, loi = "Chưa đọc được. Cần có mạng và một AI đã nối.") else KetAi(v.ten, r.first, r.second) }
    }
    // Máy tính bảng nằm ngang: thanh công cụ ở trên, tay viết không che và không chạm nhầm.
    val tren = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
    Column(modifier) {
        if (tren && hienThanh && !chiDoc) ThanhBut(s, mo, { mo = it }, true, { go.dong() }, true, duoi)
        Box(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)) {
            MatViet(s, kn, kho, Modifier.fillMaxSize().semantics { contentDescription = "Trang ghi chú" }, toiGiay, tepNghe, go.id, chiDoc, ::moChu,
                { i, h -> if (h.loai == "am") phat(h) else if (!chiDoc) { s.cc = CongCu.CHON; s.boChon(); s.chon.add(h.id); s.trangChon = i } }, moc, { i, p -> if (SoGhi.khay.isNotEmpty()) dan = i to p }, daThayBut)
            // Cỡ chữ trên trang đã tính theo cỡ người dùng chọn; nhân thêm hệ số của hệ thống lần nữa thì hàng chữ lệch khỏi dòng kẻ.
            if (go.dang) go.hop()?.let { h -> androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(LocalDensity.current.density, 1f)) { OGo(go, h, kn, bong) } }
            // Thanh việc nổi ngay trên vùng chọn, như chọn chữ trên điện thoại.
            if (!chiDoc) s.khungChon()?.let { k -> if (s.trangChon in s.trang.indices) { s.ban; ThanhChon(s, kn, k, kieu, { kieu = !kieu }, ::hoiAnh) } } ?: run { kieu = false }
            dan?.let { (i, p) -> val g = kn.goc(s.trang, i); Box(Modifier.offset { IntOffset((g.x + p.x * kn.k).roundToInt(), (g.y + p.y * kn.k).roundToInt()) }) { DropdownMenu(true, { dan = null }) { DropdownMenuItem({ Text("Dán vào đây") }, { s.cc = CongCu.CHON; s.dan(i, p); dan = null }) } } }
            // Số trang hiện mờ ở góc khi có nhiều trang.
            if (s.trang.size > 1) Surface(Modifier.align(Alignment.TopEnd).padding(8.dp), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) { Text("${kn.trangGiua(s.trang) + 1}/${s.trang.size}", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium) }
        }
        if (go.dang) ThanhChu(go)
        if (!tren && hienThanh && !chiDoc) ThanhBut(s, mo, { mo = it }, true, { go.dong() }, false, duoi)
    }
    ket?.let { k -> HopKetQua(k, { ket = null }, buildList {
        if (k.chu != null) { if (k.ten == NhanChu.Viec.CHU.ten) add("Thay nét bằng chữ" to { s.thanhChu(k.chu) }); add("Đặt bên dưới" to { val v = s.khungChon(); val i = s.trangChon; if (v != null && i in s.trang.indices) { val h = HopChu(s.ma(), v.left.coerceIn(20f, RONG - 300f), v.bottom + 20f, (RONG - 40f - v.left).coerceAtLeast(260f), k.chu, 0xFF1565C0.toInt(), s.coChu); s.them(i, h.copy(cao = VeTrang.caoChu(h))) } }) }
    }) }
}

@Composable
private fun OGo(go: GoChu, h: HopChu, kn: KhungNhin, bong: FocusRequester) {
    val den = LocalDensity.current; val s = go.s; val g = kn.goc(s.trang, go.trang.coerceIn(s.trang.indices)); val k = kn.k; val co = with(den) { (h.co * k).toSp() }
    var tro by remember { mutableStateOf<Rect?>(null) }; var chan by remember { mutableStateOf(0f) }
    // Trên giấy kẻ: chiều cao hàng phải là số điểm ảnh chẵn, nên làm tròn lên rồi thu lại đúng tỉ lệ; nhờ vậy hàng thứ 50 vẫn không trôi khỏi dòng kẻ.
    val ke = h.hang > 0f; val hangPx = kotlin.math.ceil(h.hang * k); val ep = if (ke) h.hang * k / hangPx else 1f
    LaunchedEffect(go.id) { runCatching { bong.requestFocus() } }
    val scv = rememberCoroutineScope(); val hNay by androidx.compose.runtime.rememberUpdatedState(h)
    // Bàn phím mở ra che chỗ gõ: cuộn cho con trỏ luôn nằm trong phần còn thấy.
    LaunchedEffect(tro, kn.cao) { val r = tro ?: return@LaunchedEffect; val y = kn.goc(s.trang, go.trang.coerceIn(s.trang.indices)).y + h.y * k; val day = y + r.bottom + 24f; val dinh = y + r.top - 24f; if (day > kn.cao) kn.y += day - kn.cao else if (dinh < 0) kn.y += dinh; kn.kep(s.trang) }
    BasicTextField(go.o, go::dat, Modifier.offset { IntOffset((g.x + h.x * k).roundToInt(), (g.y + h.y * k + (if (ke && chan > 0f) (h.hang - VeTrang.hoChan(h)) * k - chan * ep else 0f)).roundToInt()) }.vuotQuaO(kn, scv, { s.trang }) { kn.goc(s.trang, go.trang.coerceIn(s.trang.indices)).let { q -> Offset(q.x + hNay.x * kn.k, q.y + hNay.y * kn.k) } }.graphicsLayer { scaleY = ep; transformOrigin = TransformOrigin(0f, 0f) }.width(with(den) { (h.w * k).toDp() }).focusRequester(bong).semantics { contentDescription = "Ô gõ chữ" },
        textStyle = TextStyle(color = Color(h.mau), fontSize = co, lineHeight = if (ke) with(den) { hangPx.toSp() } else co * 1.46f, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None), platformStyle = PlatformTextStyle(includeFontPadding = false), fontWeight = if (h.dam) FontWeight.Bold else null, fontStyle = if (h.nghieng) FontStyle.Italic else null, textDecoration = if (h.gach) TextDecoration.Underline else null, textAlign = when (h.canh) { 1 -> androidx.compose.ui.text.style.TextAlign.Center; 2 -> androidx.compose.ui.text.style.TextAlign.End; else -> androidx.compose.ui.text.style.TextAlign.Start }),
        cursorBrush = SolidColor(Color(0xFF0A84FF)), visualTransformation = KIEU_GO, onTextLayout = { l -> chan = l.firstBaseline; tro = runCatching { l.getCursorRect(go.o.selection.end.coerceAtMost(l.layoutInput.text.length)) }.getOrNull() },
        decorationBox = { f -> Box { if (go.o.text.isEmpty()) androidx.compose.material3.Text("Gõ ở đây", color = Color(h.mau).copy(alpha = 0.35f), fontSize = co); f() } })
}

/** Kiểu chữ khi đang gõ: đậm, nghiêng, gạch chân, tô, tiêu đề, chấm đầu dòng, ô đánh dấu, cỡ, màu. */
@Composable
private fun ThanhChu(go: GoChu) {
    var mau by remember { mutableStateOf(false) }; val h = go.hop() ?: return; val bo = go.o.selection.min != go.o.selection.max
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) { Column {
        if (mau) Row(Modifier.horizontalScroll(rememberScrollState()).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { SoGhi.MAU.forEach { m -> OMau(m, m == h.mau, 30) { go.doi { it.copy(mau = m) } } } }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable fun n(chu: String, ten: String, chon: Boolean = false, st: TextStyle = TextStyle(), lam: () -> Unit) = Box(Modifier.size(42.dp).clickable(onClick = lam).background(if (chon) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, RoundedCornerShape(12.dp)).semantics { contentDescription = ten }, contentAlignment = Alignment.Center) { Text(chu, style = MaterialTheme.typography.titleMedium.merge(st)) }
            n("B", "Đậm", h.dam, TextStyle(fontWeight = FontWeight.Bold)) { if (bo) go.boc("**") else go.doi { it.copy(dam = !it.dam) } }
            n("I", "Nghiêng", h.nghieng, TextStyle(fontStyle = FontStyle.Italic)) { if (bo) go.boc("*") else go.doi { it.copy(nghieng = !it.nghieng) } }
            n("U", "Gạch chân", h.gach, TextStyle(textDecoration = TextDecoration.Underline)) { if (bo) go.boc("<u>", "</u>") else go.doi { it.copy(gach = !it.gach) } }
            n("A", "Tô nền chữ", false, TextStyle(background = Color(0x99FFE082))) { go.boc("==") }
            n("A", "Màu chữ", mau, TextStyle(color = Color(h.mau))) { mau = !mau }
            n("T", "Tiêu đề", false, TextStyle(fontWeight = FontWeight.Bold)) { go.dauDong("## ") }
            n("•", "Chấm đầu dòng") { go.dauDong("- ") }
            n("1.", "Danh sách số") { go.dauDong(SO) }
            n("☑", "Ô đánh dấu") { go.dauDong("- [ ] ") }
            n("⇥", "Thụt vào") { go.dauDong(THUT) }
            n("⇤", "Thụt ra") { go.dauDong(LUI) }
            n(listOf("Trái", "Giữa", "Phải")[h.canh], "Căn lề", h.canh != 0, TextStyle(fontSize = 11.sp)) { go.doi { it.copy(canh = (it.canh + 1) % 3) } }
            n("A−", "Chữ nhỏ hơn") { go.doi { it.copy(co = (it.co - 4f).coerceAtLeast(16f)) } }
            n("A+", "Chữ to hơn") { go.doi { it.copy(co = (it.co + 4f).coerceAtMost(120f)) } }
        }
    } }
}

@Composable
private fun ThanhChon(s: SoGhi, kn: KhungNhin, k: Rect, kieu: Boolean, doiKieu: () -> Unit, hoi: (NhanChu.Viec) -> Unit) {
    val den = LocalDensity.current; val g = kn.goc(s.trang, s.trangChon); val tren = g.y + k.top * kn.k; val cao = with(den) { 118.dp.toPx() }
    // Không đủ chỗ phía trên thì đưa xuống dưới vùng chọn.
    val y = if (tren > cao) tren - with(den) { 74.dp.toPx() } else (g.y + k.bottom * kn.k + with(den) { 20.dp.toPx() }).coerceAtMost(kn.cao - cao).coerceAtLeast(8f)
    var them by remember { mutableStateOf(false) }; val net = s.vatChon().filterIsInstance<Net>()
    Box(Modifier.offset { IntOffset(0, y.roundToInt()) }.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(16.dp), shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceVariant, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Column {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                @Composable fun n(t: String, lam: () -> Unit) = TextButton(lam) { Text(t, maxLines = 1) }
                n("Cắt") { s.cat() }; n("Chép") { s.chep() }; n("Xoá") { s.xoaChon() }
                if (net.isNotEmpty()) { n("Kiểu", doiKieu); n("Thành chữ") { hoi(NhanChu.Viec.CHU) }; n("Thẳng hàng") { s.thangChon() } }
                Box { TextButton({ them = true }, Modifier.semantics { contentDescription = "Thêm việc cho vùng chọn" }) { ChuHinh("⋮") }
                    DropdownMenu(them, { them = false }) { listOf<Pair<String, () -> Unit>>("Nhân đôi" to { s.nhanDoi() }, "Đưa lên trên" to { s.thuTu(true) }, "Đưa xuống dưới" to { s.thuTu(false) }, "Giải toán" to { hoi(NhanChu.Viec.TOAN) }, "Giải thích" to { hoi(NhanChu.Viec.GIAI_THICH) }).forEach { (t, f) -> DropdownMenuItem({ Text(t) }, { them = false; f() }) } } }
            }
            if (kieu && net.isNotEmpty()) Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { SoGhi.MAU.forEach { m -> OMau(m, net.all { it.mau == m }, 28) { s.mauChon(m) } } }
                Slider(net.first().day.coerceIn(1.5f, 40f), { s.dayChon(it) }, Modifier.width(260.dp).semantics { contentDescription = "Độ dày nét chọn" }, valueRange = 1.5f..40f, onValueChangeFinished = { s.hetGop(); s.luu() })
            }
        } }
    }
}

@Composable
internal fun HopKetQua(k: KetAi, dong: () -> Unit, viec: List<Pair<String, () -> Unit>>) {
    val c = LocalContext.current
    AlertDialog(dong, title = { Text(k.ten) }, text = {
        if (k.chu == null && k.loi == null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { CircularProgressIndicator(Modifier.size(24.dp)); Text("Đang làm…") }
        else Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(k.loi ?: k.chu.orEmpty()); if (k.nguon.isNotBlank()) Text(k.nguon, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }, confirmButton = {
        Column(horizontalAlignment = Alignment.End) { viec.forEach { (t, f) -> TextButton({ f(); dong() }) { Text(t) } }; if (k.chu != null) TextButton({ c.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Ghi chú", k.chu)); dong() }) { Text("Chép") } }
    }, dismissButton = { TextButton(dong) { Text(if (k.chu == null && k.loi == null) "Huỷ" else "Đóng") } })
}
