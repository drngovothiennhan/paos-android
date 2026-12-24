package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** Khối nội dung Markdown đơn giản cho câu trả lời AI (tiêu đề, danh sách, mã, bảng gọn, đoạn văn). */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val marker: String, val text: String, val cells:List<String>? = null) : MdBlock
    data class Code(val lang: String, val content: String) : MdBlock
    data object Rule : MdBlock
    data class Paragraph(val text: String) : MdBlock
    /** Đoạn trích dẫn "> …" (thư nháp, lời mẫu): hiện thanh dọc bên trái, không lộ dấu ">". */
    data class Quote(val text: String) : MdBlock
    /** Bảng thật: hàng tiêu đề (rỗng nếu không có) và các hàng dữ liệu, mọi hàng cùng số cột. */
    data class Table(val header: List<String>, val rows: List<List<String>>) : MdBlock
}

private val ORDERED_RE = Regex("^(\\d+\\.)\\s+(.+)$")
private val TABLE_SEP_RE = Regex("^\\|?(\\s*:?-+:?\\s*\\|)+\\s*:?-+:?\\s*\\|?$")

fun parseMarkdown(raw: String): List<MdBlock> {
    if (raw.isBlank()) return emptyList()
    val lines = raw.replace("\r\n", "\n").split('\n')
    val out = mutableListOf<MdBlock>()
    val para = mutableListOf<String>()
    var inCode = false
    var codeLang = ""
    val codeBuf = mutableListOf<String>()
    val tableBuf = mutableListOf<List<String>>()
    var tableHasHeader = false

    fun flushTable() {
        if (tableBuf.isEmpty()) return
        val w = tableBuf.maxOf { it.size }
        val norm = tableBuf.map { r -> r + List(w - r.size) { "" } }
        out += if (tableHasHeader) MdBlock.Table(norm.first(), norm.drop(1)) else MdBlock.Table(emptyList(), norm)
        tableBuf.clear()
        tableHasHeader = false
    }

    fun flushPara() {
        if (para.isNotEmpty()) {
            out += MdBlock.Paragraph(para.joinToString("\n"))
            para.clear()
        }
    }
    val quote = mutableListOf<String>()
    fun flushQuote() {
        // Dòng ">" trống là ngắt đoạn trong trích dẫn; bỏ dòng trống thừa ở hai đầu.
        val s = quote.joinToString("\n").trim('\n').replace(Regex("\n{3,}"), "\n\n")
        if (s.isNotBlank()) out += MdBlock.Quote(s)
        quote.clear()
    }

    for (line in lines) {
        val t = line.trim()
        if (!inCode && t.startsWith(">")) {
            flushPara(); flushTable()
            quote += t.removePrefix(">").removePrefix(" ").trimEnd()
            continue
        }
        if (quote.isNotEmpty()) flushQuote()
        val laDongBang = !inCode && (TABLE_SEP_RE.matches(t) || (t.startsWith("|") && t.endsWith("|") && t.count { it == '|' } >= 2))
        if (!inCode && !laDongBang) flushTable()
        if (t.startsWith("```")) {
            if (!inCode) {
                flushPara()
                inCode = true
                codeLang = t.removePrefix("```").trim()
                codeBuf.clear()
            } else {
                out += MdBlock.Code(codeLang, codeBuf.joinToString("\n"))
                inCode = false
                codeLang = ""
                codeBuf.clear()
            }
            continue
        }
        if (inCode) {
            codeBuf += line
            continue
        }
        if (t.isEmpty()) {
            flushPara()
            continue
        }
        if (t == "---" || t == "***" || t == "___") {
            flushPara()
            out += MdBlock.Rule
            continue
        }
        if (TABLE_SEP_RE.matches(t)) {
            if (tableBuf.size == 1) tableHasHeader = true
            continue
        }
        if (t.startsWith("|") && t.endsWith("|") && t.count { it == '|' } >= 2) {
            flushPara()
            val cells = t.trim('|').split('|').map { it.trim() }
            if (cells.isNotEmpty()) tableBuf += cells
            continue
        }
        val heading = Regex("^(#{1,4})\\s+(.+)$").matchEntire(t)
        if (heading != null) {
            flushPara()
            out += MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim())
            continue
        }
        if (t.startsWith("- ") || t.startsWith("* ") || t.startsWith("• ")) {
            flushPara()
            out += MdBlock.Bullet("•", t.drop(2).trim())
            continue
        }
        val ord = ORDERED_RE.matchEntire(t)
        if (ord != null) {
            flushPara()
            out += MdBlock.Bullet(ord.groupValues[1], ord.groupValues[2].trim())
            continue
        }
        para += t
    }
    if (inCode && codeBuf.isNotEmpty()) out += MdBlock.Code(codeLang, codeBuf.joinToString("\n"))
    flushQuote()
    flushTable()
    flushPara()
    return out
}

/** Phân tích định dạng nội dòng: **đậm**, *nghiêng*, `mã`. */
fun buildInlineMarkdown(
    text: String,
    codeBg: Color,
    chipFg: Color = Color.Unspecified,
    chipBg: Color = codeBg,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val n = text.length
    while (i < n) {
        when {
            text.startsWith("![", i) -> {
                val mid = text.indexOf("](", i + 2)
                val end = if (mid > i) text.indexOf(')', mid + 2) else -1
                if (mid > i && end > mid + 2) {
                    val alt = text.substring(i + 2, mid).trim().ifEmpty { "Hình ảnh" }
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append("🖼 $alt") }
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '[' -> {
                val dong = text.indexOf(']', i + 1)
                val mid = text.indexOf("](", i + 1)
                val end = if (mid > i + 1) text.indexOf(')', mid + 2) else -1
                val nhan = if (dong > i + 1) text.substring(i + 1, dong) else ""
                if (mid > i + 1 && mid == dong && end > mid + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(text.substring(i + 1, mid)) }
                    i = end + 1
                } else if (laNhanTrichDan(nhan)) {
                    // Chip trích dẫn nguồn: [Dược điển VN V], [Lịch 20/12], [1].
                    withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = chipFg, background = chipBg)) {
                        append("\u2009$nhan\u2009")
                    }
                    i = dong + 1
                } else {
                    append(text[i]); i++
                }
            }
            chipFg != Color.Unspecified && (text.startsWith("ketqua/", i) || text.startsWith("uploads/", i)) && DinhKem.TEP_RE.matchAt(text, i) != null -> {
                val ten = DinhKem.TEP_RE.matchAt(text, i)!!.value
                themTep(ten, chipFg); i += ten.length
            }
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(text.substring(i + 2, end)) }
                    i = end + 2
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    val ma = text.substring(i + 1, end)
                    if (chipFg != Color.Unspecified && DinhKem.TEP_RE.matches(ma)) themTep(ma, chipFg)
                    else withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(" $ma ") }
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '*' && (i + 1 < n && text[i + 1] != ' ' && text[i + 1] != '*') -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text.substring(i + 1, end)) }
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            else -> {
                append(text[i]); i++
            }
        }
    }
}

/** Tên tệp trong câu trả lời: chỉ hiện tên, chạm là xem. */
private fun AnnotatedString.Builder.themTep(duong: String, mau: Color) {
    pushStringAnnotation("tep", duong)
    withStyle(SpanStyle(color = mau, fontWeight = FontWeight.Medium, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)) { append(duong.substringAfterLast('/')) }
    pop()
}

/** Chữ thường, riêng chỗ là tên tệp thì chạm để xem ngay. */
@Composable
private fun ChuCoTep(chu: AnnotatedString, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, moTep: (String) -> Unit) {
    if (chu.getStringAnnotations("tep", 0, chu.length).isEmpty()) Text(chu, modifier, style = style)
    else androidx.compose.foundation.text.ClickableText(chu, modifier, style = style.copy(color = MaterialTheme.colorScheme.onSurface)) { o -> chu.getStringAnnotations("tep", o, o).firstOrNull()?.let { moTep(it.item) } }
}

/** Nhãn trong ngoặc vuông đủ ngắn để hiện thành chip trích dẫn (không phải ô đánh dấu [ ] / [x]). */
internal fun laNhanTrichDan(nhan: String): Boolean {
    val t = nhan.trim()
    return t.isNotEmpty() && t.length <= 48 && t.lowercase() != "x" && '[' !in t && '\n' !in t
}

/** Loại "thẻ kết quả" cho câu trả lời có cấu trúc (dược liệu/bài thuốc YHCT, văn bản hành chính); null = trả lời thường. */
fun loaiTheKetQua(raw: String): String? {
    val blocks = parseMarkdown(raw)
    val coKhung = blocks.any { it is MdBlock.Heading || it is MdBlock.Table }
    if (blocks.size < 3 || !coKhung) return null
    val f = raw.lowercase()
    return when {
        Regex("tính vị|quy kinh|công năng|chủ trị|bài thuốc|vị thuốc").containsMatchIn(f) -> "Dược liệu · YHCT"
        blocks.any { it is MdBlock.Heading } && Regex("công văn|tờ trình|quyết định|nđ30|nghị định 30|kính gửi").containsMatchIn(f) -> "Văn bản hành chính"
        else -> null
    }
}

/** Bỏ ký hiệu Markdown để đọc to tự nhiên bằng giọng nói tiếng Việt (TTS). */
fun stripMarkdownForSpeech(raw: String): String = raw
    .replace(Regex("```[\\s\\S]*?```"), " đoạn mã ")
    .replace(Regex("!\\[([^\\]]*)\\]\\([^)]+\\)"), "$1")
    .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
    .replace(Regex("`([^`]+)`"), "$1")
    .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
    .replace(Regex("\\*([^*]+)\\*"), "$1")
    .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
    .replace(Regex("^\\s*[-*•]\\s+", RegexOption.MULTILINE), "")
    .replace(Regex("^\\|?(\\s*:?-+:?\\s*\\|)+\\s*:?-+:?\\s*\\|?$", RegexOption.MULTILINE), "")
    .replace("|", ", ")
    .replace(Regex("\\s+"), " ")
    .trim()

private val NGUON_THUA = Regex("[ \\t]*\\[(?:tài liệu|văn bản|nội dung|đoạn văn|thông tin)(?: do| của| từ)? (?:người dùng|bạn|sếp|anh|chị)(?: (?:cung cấp|đưa|gửi|nhập))?\\]", RegexOption.IGNORE_CASE)
private val CONG_THUC = Regex("\\$([^$\\n]{1,80})\\$")
private const val SO = "0123456789+-"; private const val DUOI = "₀₁₂₃₄₅₆₇₈₉₊₋"; private const val TREN = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻"
/** Bỏ dấu dẫn nguồn trỏ lại chính đoạn người dùng vừa đưa; đổi công thức kiểu CO_2 thành chữ đọc được (CO₂). */
internal fun sachChu(raw: String): String {
    fun chi(x: String, bang: String) = x.map { c -> SO.indexOf(c).let { if (it < 0) c else bang[it] } }.joinToString("")
    return raw.replace(NGUON_THUA, "").replace(CONG_THUC) { m ->
        val t = m.groupValues[1]
        if ('_' !in t && '^' !in t && '\\' !in t) m.value
        else t.replace(Regex("""\\(?:text|mathrm|mathbf)\{([^}]*)\}"""), "$1")
            .replace(Regex("""_\{?([0-9+\-]+)\}?""")) { chi(it.groupValues[1], DUOI) }.replace(Regex("""\^\{?([0-9+\-]+)\}?""")) { chi(it.groupValues[1], TREN) }
            .replace(Regex("""\\(?:long)?(?:right)?(?:arrow|to)\b"""), "→").replace("\\times", "×").replace("\\cdot", "·").replace("\\approx", "≈").replace("\\leq", "≤").replace("\\geq", "≥").replace("\\pm", "±").replace("\\%", "%").replace("\\,", " ").trim()
    }
}

@Composable
fun MarkdownText(raw: String, modifier: Modifier = Modifier) {
    val blocks = remember(raw) { parseMarkdown(sachChu(raw)) }
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val chipFg = MaterialTheme.colorScheme.primary
    val chipBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val tableScroll = rememberScrollState()
    val context = LocalContext.current
    var xem by remember { mutableStateOf<String?>(null) }
    xem?.let { XemTep(remember { com.drtamphuc.aiteam.os.data.Api(context) }, it) { xem = null } }
    SelectionContainer {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            blocks.forEach { b ->
                when (b) {
                    is MdBlock.Heading -> Text(
                        buildInlineMarkdown(b.text, codeBg),
                        style = if (b.level <= 2) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    is MdBlock.Bullet -> if (b.cells != null) Row(Modifier.horizontalScroll(tableScroll)) {
                        b.cells.forEach { Text(it,Modifier.width(152.dp).padding(4.dp)) }
                    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            b.marker,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.widthIn(min = 14.dp),
                        )
                        ChuCoTep(buildInlineMarkdown(b.text, codeBg, chipFg, chipBg), MaterialTheme.typography.bodyLarge, Modifier.weight(1f)) { xem = it }
                    }
                    is MdBlock.Code -> (if (b.lang.trim().lowercase() == "mermaid") androidx.compose.runtime.remember(b.content) { com.drtamphuc.aiteam.os.brain.SoDo.doc(b.content) } else null)?.let { HinhSoDo(it) } ?: Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(codeBg)
                            .padding(10.dp),
                    ) {
                        TextButton({ copyText(context,b.content) },modifier=Modifier.align(androidx.compose.ui.Alignment.End)) { Text("Sao chép") }
                        Text(
                            b.content,modifier=Modifier.horizontalScroll(rememberScrollState()), softWrap=false,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    MdBlock.Rule -> HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    is MdBlock.Paragraph -> ChuCoTep(buildInlineMarkdown(b.text, codeBg, chipFg, chipBg), MaterialTheme.typography.bodyLarge) { xem = it }
                    is MdBlock.Table -> BangMarkdown(b, codeBg)
                    is MdBlock.Quote -> Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)))
                        Text(
                            buildInlineMarkdown(b.text, codeBg, chipFg, chipBg),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 10.dp).weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** Bảng hơi rộng hơn màn thì thu các cột cho vừa để thấy trọn, khỏi phải kéo ngang; nhiều cột quá (mỗi cột dưới 96) thì để cuộn. */
internal fun coCot(goc: List<Int>, rong: Int): List<Int> {
    val tong = goc.sum()
    if (rong <= 0 || tong <= rong || rong / goc.size < 96) return goc
    // Cột hẹp giữ nguyên, phần còn lại chia cho các cột rộng theo tỉ lệ.
    val chia = rong / goc.size; val hep = goc.filter { it <= chia }.sum(); val rongGoc = goc.filter { it > chia }.sum()
    return goc.map { if (it <= chia) it else it * (rong - hep) / rongGoc }
}

/** Bảng Markdown thật: hàng tiêu đề nổi màu, sọc hàng nhẹ, viền bo, cuộn ngang khi nhiều cột. */
@Composable
private fun BangMarkdown(b: MdBlock.Table, codeBg: Color) {
    val cs = MaterialTheme.colorScheme
    val all = if (b.header.isEmpty()) b.rows else listOf(b.header) + b.rows
    val cols = all.maxOfOrNull { it.size } ?: 0
    if (cols == 0) return
    var rong by remember { mutableStateOf(0.dp) }; val mat = androidx.compose.ui.platform.LocalDensity.current
    val widths = coCot((0 until cols).map { c -> (all.maxOf { (it.getOrNull(c) ?: "").length } * 7 + 24).coerceIn(72, 220) }, rong.value.toInt()).map { it.dp }
    val tong = widths.fold(0.dp) { a, w -> a + w }
    val khung = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth().then(Modifier.onSizeChanged { rong = with(mat) { it.width.toDp() } }).clip(khung).border(0.75.dp, cs.outlineVariant, khung)) {
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            all.forEachIndexed { i, row ->
                val laDau = i == 0 && b.header.isNotEmpty()
                val nen = when {
                    laDau -> cs.primaryContainer.copy(alpha = 0.7f)
                    i % 2 == 1 -> cs.surfaceVariant.copy(alpha = 0.35f)
                    else -> Color.Transparent
                }
                Row(Modifier.background(nen)) {
                    for (c in 0 until cols) {
                        Text(
                            buildInlineMarkdown(row.getOrNull(c) ?: "", codeBg),
                            Modifier.width(widths[c]).padding(horizontal = 10.dp, vertical = 7.dp),
                            style = if (laDau) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                            color = if (laDau) cs.onPrimaryContainer else cs.onSurface,
                        )
                    }
                }
                if (i < all.lastIndex) HorizontalDivider(Modifier.width(tong), color = cs.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}
