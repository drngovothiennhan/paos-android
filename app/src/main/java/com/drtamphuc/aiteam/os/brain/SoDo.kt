package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.ngay.KhongGian
import java.text.Normalizer

/**
 * Biểu đồ và sơ đồ tư duy từ lời nói hoặc chữ. Dữ liệu đã nằm trong câu thì vẽ ngay trên máy;
 * cần nghĩ thêm thì AI viết khối mermaid và máy vẽ khối đó. Hình lưu trong hội thoại dưới dạng chữ nên không mất.
 */
object SoDo {
    enum class Kieu { TU_DUY, COT, TRON, DUONG }
    data class Nut(val ten: String, val gia: Double? = null, val con: List<Nut> = emptyList())
    data class Hinh(val kieu: Kieu, val ten: String, val muc: List<Nut>)
    data class YeuCau(val kieu: Kieu, val noiDung: String)

    const val LENH = "Người dùng nhờ vẽ. Trả đúng một khối ```mermaid, loại mindmap (sơ đồ tư duy), pie (tỉ lệ) hoặc xychart-beta (so sánh, xu hướng), nhãn tiếng Việt ngắn dưới 40 ký tự, tối đa 7 nhánh lớn, mỗi nhánh tối đa 5 ý. " +
        "Chỉ dùng số liệu người dùng đưa hoặc chắc chắn đúng, không bịa số. Sau khối đó viết thêm nhiều nhất 2 câu."

    private val VE = Regex("\\b(ve|tao|lap|dung|lam|chuyen|doi)\\b[^.?!]{0,40}?\\b(bieu do|do thi|so do|mindmap|mind map)( tu duy| cay| nhanh| cot| tron| duong)?( (?:the hien|so sanh|cho|ve|cua|tu|voi|gom))?\\b\\s*:?\\s*")
    private val HOI = Regex("\\b(la gi|the nao|cach ve|cach lam|cach tao|nhu nao|co nen|tai sao|vi sao)\\b")

    private val NOI = setOf("thể hiện", "so sánh", "cho", "về", "của", "từ", "với", "gồm", "the hien", "so sanh", "ve", "cua", "voi", "gom")

    /** Đang nhờ vẽ gì. Câu hỏi về cách vẽ thì không phải nhờ vẽ. */
    fun yeuCau(cau: String): YeuCau? {
        val goc = Normalizer.normalize(cau.trim(), Normalizer.Form.NFC); val f = KhongGian.gon(goc)
        if (f.length != goc.length || HOI.containsMatchIn(f.take(90))) return null
        val m = VE.find(f) ?: return null
        if (m.range.first > 40) return null
        // "về sơ đồ…" bỏ dấu cũng thành "ve": chữ gốc có dấu thì phải đúng là "vẽ".
        if (m.groupValues[1] == "ve" && goc.substring(m.range.first, m.range.first + 2).lowercase() == "về") return null
        val loai = m.groupValues[2]; val them = m.groupValues[3].trim()
        val kieu = when { them == "cot" -> Kieu.COT; them == "tron" -> Kieu.TRON; them == "duong" -> Kieu.DUONG
            loai.startsWith("mind") || loai == "so do" -> Kieu.TU_DUY
            Regex("\\b(ti le|ty le|phan tram|co cau)\\b").containsMatchIn(f) -> Kieu.TRON
            Regex("\\b(xu huong|theo (ngay|tuan|thang|nam)|tang truong)\\b").containsMatchIn(f) -> Kieu.DUONG
            else -> Kieu.COT }
        // Bỏ dấu thì "tứ chẩn" trông như "từ …": chỉ bỏ chữ nối khi chữ gốc đúng là chữ nối.
        val noi = m.groups[4]?.let { goc.substring(it.range.first, it.range.last + 1) }.orEmpty()
        val tu = if (noi.isNotBlank() && noi.trim().lowercase() !in NOI) m.groups[4]!!.range.first else m.range.last + 1
        return YeuCau(kieu, goc.substring(tu).trim())
    }

    internal fun so(s: String): Double? {
        val t = s.trim().trimEnd('.', ',')
        val n = when { Regex("-?\\d{1,3}([.,]\\d{3})+").matches(t) -> t.replace(".", "").replace(",", ""); t.count { it == ',' } == 1 -> t.replace(',', '.'); else -> t }
        return n.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
    private val MUC_SO = Regex("^[-•*\\s]*(.{1,48}?)(?:\\s*[:=–]\\s*|\\s+-\\s+|\\s+|-(?=\\d))(-?\\d[\\d.,]*)\\s*(%|[\\p{L}/²³]{1,10})?\\s*\\.?$")
    /** Mốc trục tròn số (1, 2, 5 × 10ⁿ), đủ ôm [lo]..[hi]. */
    fun moc(lo: Double, hi: Double): List<Double> {
        val b = (hi - lo).takeIf { it > 0 } ?: 1.0; val tho = b / 3; val muoi = Math.pow(10.0, Math.floor(Math.log10(tho)))
        val buoc = listOf(1.0, 2.0, 5.0, 10.0).first { it * muoi >= tho * .999 } * muoi
        val dau = Math.floor(lo / buoc + 1e-9).toLong(); val cuoi = Math.ceil((if (hi > lo) hi else lo + b) / buoc - 1e-9).toLong()
        return (dau..cuoi).map { Math.rint(it * buoc * 1e6) / 1e6 }
    }
    private fun hoa(s: String) = s.trim().replaceFirstChar { it.uppercase() }

    /** Vẽ từ dữ liệu có sẵn trong câu; thiếu dữ liệu thì null để nhờ AI. */
    fun tuMay(y: YeuCau): Hinh? {
        val nd = y.noiDung.trim().trimEnd('.'); if (nd.length < 5) return null
        if (y.kieu == Kieu.TU_DUY) return tuDuyTuMay(nd)
        var ten = ""; var than = nd
        val hai = nd.indexOf(':')
        if (hai in 1..60 && !Regex("^\\s*-?\\d").containsMatchIn(nd.substring(hai + 1))) { ten = nd.substring(0, hai); than = nd.substring(hai + 1) }
        val ds = than.split(Regex("[;\\n]|,(?!\\d)|\\s+và\\s+")).map { it.trim() }.filter { it.isNotEmpty() }.map { p ->
            MUC_SO.find(p)?.let { m -> so(m.groupValues[2])?.let { Nut(hoa(m.groupValues[1]), it) } } ?: return null }
        if (ds.size !in 2..24 || (y.kieu == Kieu.TRON && (ds.any { it.gia!! < 0 } || ds.sumOf { it.gia!! } <= 0))) return null
        return Hinh(y.kieu, hoa(ten).ifBlank { "Biểu đồ" }, ds)
    }

    private val GOM = Regex("^(.{1,48}?)\\s+(?:bao gồm|bao gom|gồm có|gom co|gồm|gom|có|chia thành|chia thanh)\\s+(.+,.+)$", RegexOption.IGNORE_CASE)

    private fun tuDuyTuMay(nd: String): Hinh? {
        val hai = nd.indexOf(':')
        // "Nhân sâm gồm bổ khí, sinh tân, an thần" hay chỉ một dãy ý: nói tự nhiên, không cần đúng dấu hai chấm.
        if (hai < 0 && ';' !in nd && '\n' !in nd) {
            fun y(s: String) = s.split(Regex(",|\\s+và\\s+")).map { hoa(it) }.filter { it.isNotBlank() }
            GOM.find(nd)?.let { m -> y(m.groupValues[2]).takeIf { ds -> ds.size >= 2 && ds.all { it.length <= 60 } }?.let { ds -> return Hinh(Kieu.TU_DUY, hoa(m.groupValues[1]), ds.take(12).map { Nut(it) }) } }
            return y(nd).takeIf { ds -> ds.size >= 3 && ds.all { it.length <= 60 } }?.let { ds -> Hinh(Kieu.TU_DUY, "Sơ đồ", ds.take(12).map { Nut(it) }) }
        }
        if (hai !in 1..60) return null
        val nhom = nd.split(Regex("[;\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
        fun con(s: String) = s.split(',').map { hoa(it.trimStart('-', '•', '*', ' ')) }.filter { it.isNotBlank() }.map { Nut(it.take(60)) }
        if (nhom.size == 1) return con(nd.substring(hai + 1)).takeIf { it.size >= 2 }?.let { Hinh(Kieu.TU_DUY, hoa(nd.substring(0, hai)), it.take(12)) }
        // "Chủ đề: nhánh một: a, b; nhánh hai: c, d"
        val dau = nhom[0].split(':'); val goc = if (dau.size >= 3) dau[0] else ""
        val ds = nhom.mapIndexed { i, n -> val x = if (i == 0 && goc.isNotEmpty()) n.substring(goc.length + 1) else n; val k = x.indexOf(':'); if (k < 1) Nut(hoa(x)) else Nut(hoa(x.substring(0, k)), con = con(x.substring(k + 1)).take(8)) }
        return Hinh(Kieu.TU_DUY, hoa(goc).ifBlank { "Sơ đồ" }, ds.take(10))
    }

    /** Dựng sơ đồ từ câu trả lời dạng chữ (AI trên máy, bài trong kho). Không đủ ý rõ ràng thì null, chữ vẫn giữ. */
    fun tuBai(ten: String, bai: String): Hinh? {
        if ("```" in bai) return null
        val nhan = Regex("\\s*\\([A-Z][A-Z0-9 -]*\\)")
        val ds = bai.lines().mapNotNull { l ->
            val gach = Regex("^\\s*(?:[-•*]|\\d+[.)])\\s+").containsMatchIn(l)
            val t = l.replace("**", "").replace(nhan, "").replace(Regex("^\\s*(?:[-•*#]+|\\d+[.)])\\s+"), "").trim().trimEnd('.', ';'); val k = t.indexOf(':')
            when {
                k in 2..60 && k < t.length - 2 && "://" !in t -> Nut(hoa(t.substring(0, k)), con = t.substring(k + 1).split(Regex("[;,]|\\.\\s+")).map { hoa(it) }.filter { it.length in 2..60 }.take(8).map { Nut(it) })
                gach && t.length in 2..70 -> Nut(hoa(t))
                else -> null
            }
        }
        val goc = hoa(ten.trim().trimEnd('.')).take(50)
        return when {
            ds.size == 1 && ds[0].con.size >= 2 -> Hinh(Kieu.TU_DUY, ds[0].ten, ds[0].con)
            ds.size in 2..24 -> Hinh(Kieu.TU_DUY, goc.ifBlank { "Sơ đồ" }, ds.take(8))
            else -> null
        }
    }

    /** Ghi thành khối mermaid để lưu trong hội thoại. */
    fun ghi(h: Hinh): String {
        fun s(t: String) = t.replace('"', '\'').replace('\n', ' ')
        val than = when (h.kieu) {
            Kieu.TU_DUY -> buildString { append("mindmap\n  ").append(s(h.ten)); fun di(n: Nut, sau: Int) { append('\n').append("  ".repeat(sau)).append(s(n.ten)); n.con.forEach { di(it, sau + 1) } }; h.muc.forEach { di(it, 2) } }
            Kieu.TRON -> "pie title ${s(h.ten)}\n" + h.muc.joinToString("\n") { "  \"${s(it.ten)}\" : ${gon(it.gia!!)}" }
            else -> "xychart-beta\n  title \"${s(h.ten)}\"\n  x-axis [${h.muc.joinToString(", ") { "\"${s(it.ten)}\"" }}]\n  ${if (h.kieu == Kieu.DUONG) "line" else "bar"} [${h.muc.joinToString(", ") { gon(it.gia!!) }}]"
        }
        return "```mermaid\n$than\n```"
    }
    private fun gon(d: Double) = if (d == Math.rint(d) && Math.abs(d) < 1e15) d.toLong().toString() else d.toString()

    private fun nhan(s: String): String {
        var t = s.trim().removeSuffix(";").replace(Regex("^[\\w-]*(?=[\\[({])"), "")
        repeat(3) { t = t.trim().let { x -> if (x.length > 1 && x.first() in "[({" && x.last() in "])}") x.substring(1, x.length - 1) else x } }
        return t.trim().trim('"', '`').replace("<br/>", " ").replace("<br>", " ").replace("**", "").trim()
    }

    /** Đọc khối mermaid (do máy ghi hoặc AI viết). Loại chưa vẽ được thì null, chữ gốc vẫn hiện. */
    fun doc(khoi: String): Hinh? = runCatching {
        val d = khoi.replace("\t", "    ").lines().filter { it.isNotBlank() && !it.trim().startsWith("%%") && it.trim() != "---" }
        val dau = d.firstOrNull()?.trim().orEmpty()
        when {
            dau.startsWith("mindmap") -> {
                class N(val ten: String, val lui: Int) { val con = ArrayList<N>(); fun nut(): Nut = Nut(ten.take(80), con = con.map { it.nut() }) }
                val chong = ArrayList<N>(); var goc: N? = null
                d.drop(1).filter { !it.trim().startsWith("::") }.forEach { l -> val n = N(nhan(l), l.length - l.trimStart().length); if (n.ten.isBlank()) return@forEach
                    while (chong.isNotEmpty() && chong.last().lui >= n.lui) chong.removeAt(chong.size - 1)
                    if (chong.isEmpty()) { if (goc == null) goc = n else { goc!!.con.add(n); chong.add(goc!!) } } else chong.last().con.add(n)
                    chong.add(n) }
                goc?.nut()?.takeIf { it.con.isNotEmpty() }?.let { Hinh(Kieu.TU_DUY, it.ten, it.con) }
            }
            dau.startsWith("pie") -> {
                val ten = (Regex("title\\s+(.+)").find(dau) ?: d.drop(1).firstNotNullOfOrNull { Regex("^\\s*title\\s+(.+)").find(it) })?.groupValues?.get(1)?.trim('"', ' ').orEmpty()
                val ds = d.drop(1).mapNotNull { Regex("^\\s*\"(.+?)\"\\s*:\\s*([\\d.]+)").find(it) }.map { Nut(it.groupValues[1], it.groupValues[2].toDouble()) }
                if (ds.size < 2 || ds.sumOf { it.gia!! } <= 0) null else Hinh(Kieu.TRON, ten.ifBlank { "Tỉ lệ" }, ds)
            }
            dau.startsWith("xychart") -> {
                fun lay(k: String) = d.firstNotNullOfOrNull { Regex("^\\s*$k\\b[^\\[]*\\[(.*)]").find(it) }?.groupValues?.get(1)
                val truc = lay("x-axis")?.let { t -> Regex("\"([^\"]*)\"|([^,\"]+)").findAll(t).map { it.groupValues[1].ifEmpty { it.groupValues[2] }.trim() }.filter { it.isNotEmpty() }.toList() } ?: return@runCatching null
                val cot = lay("bar"); val gia = (cot ?: lay("line"))?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() } ?: return@runCatching null
                if (truc.size != gia.size || gia.size < 2) null else Hinh(if (cot != null) Kieu.COT else Kieu.DUONG, d.firstNotNullOfOrNull { Regex("^\\s*title\\s+(.+)").find(it) }?.groupValues?.get(1)?.trim('"', ' ') ?: "Biểu đồ", truc.zip(gia) { a, b -> Nut(a, b) })
            }
            dau.startsWith("graph") || dau.startsWith("flowchart") -> {
                val ten = LinkedHashMap<String, String>(); val canh = ArrayList<Pair<String, String>>()
                fun nut(s: String): String { val t = s.trim().removeSuffix(";").trim(); val id = Regex("^[\\p{L}\\w-]+").find(t)?.value ?: return ""; val n = nhan(t.substring(id.length)); if (n.isNotBlank()) ten[id] = n else ten.putIfAbsent(id, id); return id }
                d.drop(1).forEach { l -> val p = l.split(Regex("\\s*(?:--[^->|]*)?(?:-->|---|==>|-\\.->)(?:\\|[^|]*\\|)?\\s*")); if (p.size > 1) p.map { it.split('&').map(::nut).filter(String::isNotEmpty) }.zipWithNext { a, b -> a.forEach { x -> b.forEach { y -> canh.add(x to y) } } } }
                val goc = canh.map { it.first }.firstOrNull { x -> canh.none { it.second == x } } ?: return@runCatching null
                val thay = HashSet<String>()
                fun cay(id: String): Nut { thay.add(id); return Nut(ten[id].orEmpty(), con = canh.filter { it.first == id && it.second !in thay }.map { it.second }.distinct().map { cay(it) }) }
                cay(goc).takeIf { it.con.isNotEmpty() && thay.size == ten.size }?.let { Hinh(Kieu.TU_DUY, it.ten, it.con) }
            }
            else -> null
        }
    }.getOrNull()

    /** Đọc hình thành lời cho người dùng trình đọc màn hình. */
    fun moTa(h: Hinh): String = when (h.kieu) {
        Kieu.TU_DUY -> "Sơ đồ ${h.ten}: " + h.muc.joinToString("; ") { n -> n.ten + if (n.con.isEmpty()) "" else " gồm " + n.con.joinToString(", ") { it.ten } }
        else -> "Biểu đồ ${h.ten}: " + h.muc.joinToString(", ") { "${it.ten} ${hienSo(it.gia!!)}" }
    }
    fun hienSo(d: Double): String = if (d == Math.rint(d)) String.format(java.util.Locale.GERMANY, "%,d", d.toLong()) else String.format(java.util.Locale.GERMANY, "%,.2f", d).trimEnd('0').trimEnd(',')
}
