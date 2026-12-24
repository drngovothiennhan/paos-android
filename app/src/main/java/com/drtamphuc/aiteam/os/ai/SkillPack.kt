package com.drtamphuc.aiteam.os.ai

import android.content.Context
import com.drtamphuc.aiteam.os.data.Api
import org.json.JSONObject
import java.io.File

/**
 * Gói kỹ năng cho AI trên máy: hướng dẫn, ghi nhớ chung, luật chuyên môn và đoạn Kho Y khoa.
 * Tải từ máy chủ (/api/ai-may/goi) khi có mạng, lưu trong máy để dùng lúc không mạng.
 */
data class Skill(val id: String, val title: String, val text: String)
data class Passage(val src: String, val text: String, val vector:com.drtamphuc.aiteam.os.brain.HatNao.Vector? = null)

class SkillPack(val version: String, val guide: String, val skills: List<Skill>, val passages: List<Passage>, val thongKe: JSONObject? = null) {
    /**
     * Chọn đoạn liên quan nhất với câu hỏi, gói gọn trong [budget] ký tự. Thuần Kotlin để kiểm thử.
     * Trả chuỗi rỗng khi tri thức đã nạp không nói về câu hỏi, để trợ lý biết mà xin phép tra mạng.
     * Từ hiếm (thuật ngữ) nặng hơn từ phổ biến; BM25 kết hợp điểm cộng cho cụm từ và vector khi có.
     */
    fun context(question: String, budget: Int, query:FloatArray? = null): String {
        if (budget <= 0) return ""
        // Sếp gõ không dấu ("huyet hop coc") thì so khớp bỏ dấu; có dấu thì so đúng dấu để khỏi lẫn "ca" với "cá", "cà".
        val hoiCoDau = TimKiem.tach(TimKiem.boCauDem(question, false), false)
        val hoiKhongDau = TimKiem.tach(TimKiem.boCauDem(fold(question), true), true)
        if (hoiCoDau.tu.isEmpty() && hoiKhongDau.tu.isEmpty()) return ""
        val hoi = hoiKhongDau
        val diem = ArrayList<Pair<Int, Double>>()
        val tuCoDau = hoiCoDau.tu.map { it to mucCoDau.ma(it) }
        val tuKhongDau = hoiKhongDau.tu.map { it to mucKhongDau.ma(it) }
        val capCoDau = hoiCoDau.cap.map { mucCoDau.maCap(it) }
        val capKhongDau = hoiKhongDau.cap.map { mucKhongDau.maCap(it) }
        // Độ hiếm từng từ hỏi (từ không có trong kho = hiếm nhất): đoạn chỉ khớp từ chung ("tác dụng")
        // mà thiếu chủ đề ("hoàng kỳ") thì bỏ, để trợ lý báo chưa có thay vì trả đoạn lạc đề.
        val nTong = passages.size.toDouble()
        fun idfKd(w: String): Double { val df = mucKhongDau.df(w).toDouble(); return kotlin.math.ln(1.0 + (nTong - df + 0.5) / (df + 0.5)) }
        val idfHoi = tuKhongDau.filter { it.first !in TU_NEN }.map { it to idfKd(it.first) }
        val goCoDau = fold(question) != question
        val coCum = if (goCoDau) capCoDau.isNotEmpty() else capKhongDau.isNotEmpty()
        for (i in passages.indices) {
            val dc = mucCoDau.doan[i]
            val dk = mucKhongDau.doan[i]
            fun bm25(index: TimKiem.ChiMuc, doc: TimKiem.Doan, terms: List<Pair<String, Int>>): Double {
                var score = 0.0
                for ((word, id) in terms) {
                    if (id < 0) continue
                    val tf = doc.tf(id)
                    if (tf == 0) continue
                    val df = index.df(word).toDouble()
                    val n = passages.size.toDouble()
                    val idf = kotlin.math.ln(1.0 + (n - df + 0.5) / (df + 0.5))
                    val norm = tf + 1.2 * (1.0 - 0.75 + 0.75 * doc.length / index.averageLength)
                    score += idf * tf * 2.2 / norm
                }
                return score
            }
            val scoreCoDau = bm25(mucCoDau, dc, tuCoDau) + capCoDau.count(dc::coCap) * 0.08
            val scoreKhongDau = bm25(mucKhongDau, dk, tuKhongDau) + capKhongDau.count(dk::coCap) * 0.08
            val cosine = query?.let { passages[i].vector?.cosine(it) } ?: 0.0
            // Với câu dài, một từ nội dung đơn lẻ ngoài đầu mục dễ khớp ngẫu nhiên.
            if (cosine <= 0 && tuKhongDau.size >= 4 &&
                tuKhongDau.none { dk.coDau(it.second) } &&
                tuKhongDau.count { it.first !in TU_NEN && dk.co(it.second) } < 2) continue
            if (cosine <= 0 && nTong >= 50 && idfHoi.size >= 2) {
                val trung = idfHoi.filter { (t, _) -> t.second >= 0 && dk.co(t.second) }
                val tongBiet = idfHoi.filter { it.first.second >= 0 }.sumOf { it.second }
                val thieuChuDe = idfHoi.any { it.first.second < 0 && it.first.first.length >= 3 } &&
                    trung.all { (t, _) -> mucKhongDau.df(t.first) > nTong * 0.02 }
                if (trung.sumOf { it.second } < tongBiet * 0.5 || thieuChuDe) continue
            }
            // Tiếng Việt phần lớn là từ hai tiếng. "Thủ đô của nước Úc" từng trúng bài "lượng nước tiểu" vì chỉ khớp rời từng tiếng:
            // từ ba tiếng có nghĩa trở lên thì phải khớp ít nhất một cụm hai tiếng liền nhau.
            if (cosine < 0.55 && nTong >= 50 && coCum && idfHoi.size >= 3 && (if (goCoDau) capCoDau.none(dc::coCap) else capKhongDau.none(dk::coCap))) continue
            val khop = maxOf(scoreCoDau, scoreKhongDau) + cosine.coerceAtLeast(0.0)
            if (khop <= 0.0) continue
            // Đầu mục ("Cây thuốc họ Cúc — Cúc hoa:") nói đúng điều được hỏi thì xếp trước.
            val dauMuc = if (tuCoDau.all { it.second >= 0 && dc.coDau(it.second) } || tuKhongDau.all { it.second >= 0 && dk.coDau(it.second) }) 0.2 else 0.0
            diem.add(i to khop + dauMuc)
        }
        diem.sortByDescending { it.second }
        val top = diem.take(20).map { passages[it.first] }
        // Chỉ so năm ở cuối tên của cùng tài liệu. Không suy ra hiệu lực từ năm xuất bản.
        val ban = top.mapNotNull { p ->
            val m = NAM_BAN.matchEntire(p.src.trim()) ?: return@mapNotNull null
            p.src to (m.groupValues[1].lowercase() to m.groupValues[2].toInt())
        }.toMap()
        val namMoi = ban.values.groupBy({ it.first }, { it.second }).mapValues { it.value.maxOrNull()!! }
        fun cu(p: Passage): Boolean = ban[p.src]?.let { (ten, nam) -> nam < namMoi.getValue(ten) } == true
        val ps = LocTrung.doan(top.sortedBy { cu(it) }).mapNotNull { p -> Nguon.sachDoan(p).takeIf { it === p || it.text.count(Char::isLetter) >= 12 }?.let { cu(p) to it } }.take(4)
        // Hướng dẫn chuyên môn chỉ kèm khi tên hướng dẫn nói đúng việc được hỏi.
        val sk = skills.map { it to TimKiem.tach(it.title, true).tu.let { t -> hoi.tu.count(t::contains) } }
            .filter { it.second >= minOf(2, hoi.tu.size) }.sortedByDescending { it.second }.take(1)
        val out = StringBuilder()
        fun add(s: String, catDuoc: Boolean = false) {
            val con = budget - out.length
            if (con <= 0) return
            if (s.length <= con) out.append(s)
            else if (catDuoc && con >= 220) out.append(s.take(con))
        }
        sk.forEach { (s, _) -> add("Hướng dẫn \"${s.title}\":\n${s.text.take(budget / 3)}\n\n") }
        ps.forEachIndexed { index, (cuBan, p) ->
            val prefix = if (cuBan) "[${p.src} · bản cũ theo năm trên tên tệp] " else "[${p.src}] "
            val con = budget - out.length
            if (con <= 0) return@forEachIndexed
            val conLai = ps.size - index
            val quota = if (conLai > 1 && con >= conLai * 220) minOf(900, con / conLai) else 900
            val textBudget = (quota - prefix.length - 2).coerceAtLeast(0)
            add(prefix + p.text.take(textBudget) + "\n\n", catDuoc = true)
        }
        return out.toString().trim()
    }

    // Chỉ mục dựng một lần cho mỗi gói, ở lần hỏi đầu tiên.
    private val mucCoDau by lazy { TimKiem.ChiMuc(passages, false) }
    private val mucKhongDau by lazy { TimKiem.ChiMuc(passages, true) }

    companion object {
        private const val FILE = "goi-ai-may.json"
        private val NAM_BAN = Regex("""^(.+?)[ _-]+(19\d{2}|20\d{2})(?:\.[a-zA-Z0-9]{1,6})?$""")

        private val TU_NEN = setOf("cach","ngay","gio","thoi","hom","nay","bao","nhieu")
        fun parse(j: JSONObject): SkillPack {
            val sk = j.optJSONArray("kyNang")
            val tl = j.optJSONArray("taiLieu")
            return SkillPack(
                j.optString("phienBan"),
                j.optString("huongDan"),
                (0 until (sk?.length() ?: 0)).mapNotNull { sk?.optJSONObject(it) }.map { Skill(it.optString("id"), it.optString("title"), it.optString("text")) },
                (0 until (tl?.length() ?: 0)).mapNotNull { tl?.optJSONObject(it) }.map { Passage(it.optString("src"), it.optString("text")) },
                j.optJSONObject("thongKe"),
            )
        }

        @Volatile private var cached: SkillPack? = null

        /** Gói đang có trong máy (null khi chưa tải lần nào). */
        fun load(context: Context): SkillPack? = cached ?: synchronized(this) { cached ?: docGoi(context) }

        private fun docGoi(context: Context): SkillPack? = runCatching {
            val f = File(context.filesDir, FILE)
            val goc = if (f.exists()) parse(JSONObject(f.readText())) else null
            // Hợp nhất hạt tri thức của các gói .paos người dùng đã nạp để "tim_tri_thuc" tìm được cả hai.
            val hat = com.drtamphuc.aiteam.os.brain.PaosKho.passages(context)
            val ra = if (hat.isEmpty()) goc else SkillPack(goc?.version ?: "", goc?.guide ?: "", goc?.skills.orEmpty(), goc?.passages.orEmpty() + hat, goc?.thongKe)
            // Dựng chỉ mục ở luồng phụ ngay khi nạp, để câu hỏi đầu tiên không làm đứng màn hình.
            ra?.also { g -> cached = g; if (g.passages.isNotEmpty()) kotlin.concurrent.thread(isDaemon = true) { runCatching { g.mucCoDau; g.mucKhongDau } } }
        }.getOrNull()

        /** Hỏi máy chủ xem gói trên máy có khớp bản hiện tại không: true khớp, false có bản mới, null không hỏi được. */
        fun khopMayChu(context: Context): Boolean? = runCatching {
            val v = load(context)?.version ?: return@runCatching false
            !Api(context.applicationContext).getObject("/api/ai-may/goi?since=$v").optBoolean("moi", true)
        }.getOrNull()

        /** Giải thích vì sao số đoạn của gói khác số đoạn của Kho (đối chiếu do máy chủ tính). Thuần Kotlin để kiểm thử. */
        fun giaiThichChenh(thongKe: JSONObject?): String? {
            val d = thongKe?.optJSONObject("doiChieu") ?: return null
            val parts = mutableListOf<String>()
            if (d.optInt("trung") > 0) parts += "${d.optInt("trung")} đoạn trùng nội dung"
            if (d.optInt("quaNgan") > 0) parts += "${d.optInt("quaNgan")} đoạn quá ngắn"
            if (d.optInt("tepBoQua") > 0) parts += "${d.optInt("tepBoQua")} đoạn của tệp dữ liệu"
            if (d.optInt("vuotHanMuc") > 0) parts += "${d.optInt("vuotHanMuc")} đoạn vượt dung lượng gói"
            val ngoai = d.optInt("ngoaiNguon")
            return "Kho ${d.optInt("khoTong")} đoạn → gói ${d.optInt("vaoGoi")} đoạn. " +
                (if (parts.isEmpty()) "" else "Đã loại " + parts.joinToString(", ") + ". ") +
                (if (ngoai > 0) "Không đưa $ngoai đoạn trong ketqua (bài AI viết, không phải nguồn chuẩn)." else "")
        }

        /** Bỏ bản nhớ tạm để lần đọc sau gộp lại (sau khi nạp/gỡ gói .paos). */
        fun invalidate() { cached = null }

        /** Hỏi máy chủ gói mới (chỉ tải khi đổi). Gọi trên luồng nền; lỗi mạng thì giữ gói cũ. */
        /** Lý do lần tải gần nhất thất bại (null nếu thành công), để màn Tri thức báo đúng lỗi thay vì im lặng. */
        @Volatile var lastError: String? = null

        fun refresh(context: Context): SkillPack? = runCatching {
            val old = load(context)
            val j = Api(context.applicationContext).getObject("/api/ai-may/goi?since=" + (old?.version ?: ""))
            lastError = null
            if (!j.optBoolean("moi", true)) return old
            val f = File(context.filesDir, FILE)
            val tmp = File(context.filesDir, "$FILE.tmp")
            tmp.writeText(j.toString())
            if (!tmp.renameTo(f)) { f.writeText(j.toString()); tmp.delete() }
            invalidate()
            load(context)
        }.getOrElse { lastError = it.message ?: it.javaClass.simpleName; load(context) }

        /** Bỏ dấu tiếng Việt (đ → d) để so khớp câu gõ không dấu. */
        fun fold(s: String): String =
            java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D')
    }
}

/** Tách từ và lập chỉ mục cho [SkillPack.context]. */
private object TimKiem {
    private val STOP = setOf("là", "và", "của", "có", "cho", "các", "những", "này", "được", "trong", "với", "không", "một", "em", "sếp", "gì", "nào", "thế", "hãy", "giúp", "tôi")
    // Gõ không dấu: giữ "co" (cơ), "ca", "nao" (não) vì dễ trùng từ có nghĩa.
    private val STOP_KD = STOP.map(SkillPack::fold).toSet() - setOf("co", "ca", "cac", "gi", "nao")

    /** Cụm đệm khi hỏi ("cho em hỏi về … là gì ạ"): bỏ cả cụm, không bỏ từng từ để khỏi mất thuật ngữ. */
    private val CAU_DEM = listOf("bằng bao nhiêu", "bằng mấy", "cho em hỏi về", "cho em hỏi", "cho tôi hỏi về", "cho tôi hỏi", "em muốn hỏi về", "em muốn hỏi", "tôi muốn hỏi", "hỏi về",
        "cho biết về", "cho biết", "giải thích giúp", "giúp em", "giúp tôi", "như thế nào", "thế nào", "là gì", "là sao", "ra sao", "ở đâu", "bao nhiêu",
        "gồm những gì", "những gì", "em chưa hiểu", "chưa hiểu", "bằng cách nào", "khi nào", "nói gì", "đi qua những đâu", "được", "với ạ", "vậy ạ", "nhé", "ạ")

    fun boCauDem(q: String, khongDau: Boolean): String {
        var s = " " + q.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.joinToString(" ") + " "
        for (c in CAU_DEM) s = s.replace(" " + (if (khongDau) SkillPack.fold(c) else c) + " ", " ")
        return s.trim()
    }

    // "hoà" và "hòa", "thuỷ" và "thủy" là một chữ viết hai kiểu: đưa về một kiểu để khỏi trượt.
    private val DAU_THANH = "oà=òa oá=óa oả=ỏa oã=õa oạ=ọa oè=òe oé=óe oẻ=ỏe oẽ=õe oẹ=ọe uỳ=ùy uý=úy uỷ=ủy uỹ=ũy uỵ=ụy".split(' ').map { it.substringBefore('=') to it.substringAfter('=') }
    private fun dauThanh(s: String): String = DAU_THANH.fold(java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC)) { x, (a, b) -> x.replace(a, b) }

    class Tu(val tu: Set<String>, val cap: Set<String>, val freq: Map<String, Int>)

    fun tach(s: String, khongDau: Boolean): Tu {
        val chu = s.lowercase().let { if (khongDau) SkillPack.fold(it) else dauThanh(it) }.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        val bo = if (khongDau) STOP_KD else STOP
        fun nghia(w: String) = (w.length >= 2 || w[0].isDigit()) && w !in bo
        val cap = HashSet<String>()
        for (i in 1 until chu.size) if (nghia(chu[i - 1]) && nghia(chu[i])) cap.add(chu[i - 1] + " " + chu[i])
        val loc = chu.filter(::nghia)
        return Tu(loc.toSet(), cap, loc.groupingBy { it }.eachCount())
    }

    /** Một đoạn chỉ giữ mã số của từ và cặp từ (mảng đã xếp), không giữ chữ: gói vài nghìn đoạn mới vừa bộ nhớ app. */
    class Doan(private val tu: IntArray, private val tanSuat: IntArray, private val cap: LongArray, private val dau: IntArray, val length: Int) {
        fun co(ma: Int) = tf(ma) > 0
        fun tf(ma: Int): Int { val i = tu.binarySearch(ma); return if (i >= 0) tanSuat[i] else 0 }
        fun coCap(ma: Long) = cap.binarySearch(ma) >= 0
        fun coDau(ma: Int) = dau.binarySearch(ma) >= 0
    }

    class ChiMuc(passages: List<Passage>, khongDau: Boolean) {
        private val tuDien = HashMap<String, Int>()
        private fun them(w: String) = tuDien.getOrPut(w) { tuDien.size }
        private fun maTu(t: Set<String>) = IntArray(t.size).also { a -> t.forEachIndexed { i, w -> a[i] = them(w) }; a.sort() }

        /** Mã của từ trong câu hỏi; -1 nếu không đoạn nào có. */
        fun ma(w: String): Int = tuDien[w] ?: -1

        fun maCap(c: String): Long {
            val a = ma(c.substringBefore(' '))
            val b = ma(c.substringAfter(' '))
            return if (a < 0 || b < 0) -1L else ghep(a, b)
        }

        private fun ghep(a: Int, b: Int) = (a.toLong() shl 32) or b.toLong()

        private val dem = ArrayList<Int>()
        private var tongDoDai = 0

        val doan = passages.map { p ->
            val t = tach(p.text, khongDau)
            val nguon = tach(p.src, khongDau)
            val counts = (t.freq.keys + nguon.freq.keys).associateWith { (t.freq[it] ?: 0) + (nguon.freq[it] ?: 0) }
            val ids = counts.keys.associateWith(::them)
            val tu = ids.values.sorted().toIntArray()
            val ts = IntArray(tu.size)
            ids.forEach { (w,id) -> ts[tu.binarySearch(id)] = counts.getValue(w) }
            for (m in tu) { while (dem.size <= m) dem.add(0); dem[m] = dem[m] + 1 }
            val cap = (t.cap + nguon.cap).let { c ->
                LongArray(c.size).also { a -> c.forEachIndexed { i, x -> a[i] = ghep(them(x.substringBefore(' ')), them(x.substringAfter(' '))) }; a.sort() }
            }
            val length = counts.values.sum()
            tongDoDai += length
            Doan(tu, ts, cap, maTu(tach(p.text.substringBefore(':', "").take(120), khongDau).tu), length)
        }

        val averageLength: Double = if (passages.isEmpty()) 1.0 else (tongDoDai.toDouble() / passages.size).coerceAtLeast(1.0)

        /** Số đoạn có từ này. */
        fun df(w: String): Int = dem.getOrElse(ma(w)) { 0 }
    }
}
