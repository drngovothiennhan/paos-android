package com.drtamphuc.aiteam.os.lesson

import org.json.JSONArray
import org.json.JSONObject

/**
 * Trợ giảng dạng tin nhắn: giảng lại bài lần lượt từng phần theo cách thầy cô đã giảng, bám từng trang slide nếu có.
 * Ở đây là phần không dính giao diện: chia bài, soạn lời nhờ AI, lưu đoạn trò chuyện vào buổi học.
 */
object GiangBai {
    const val KHOA_CHAT = "CHAT"
    const val KHOA_GIONG = "GIONG"
    const val KHOA_PHAN = "PHAN"

    /** Một phần bài: chữ trên trang slide [trang] và lời thầy cô nói lúc đó. */
    data class Phan(val trang: Int?, val giay: Int?, val slide: String, val loi: String) {
        val noi get() = listOf(if (slide.isBlank()) "" else "=== SLIDE" + (trang?.let { " TRANG $it" } ?: "") + " ===\n$slide", if (loi.isBlank()) "" else "=== LỜI THẦY CÔ ===\n$loi").filter { it.isNotEmpty() }.joinToString("\n\n")
        val nhan get() = trang?.let { "Trang $it" } ?: giay?.let { "Từ phút ${it / 60}" } ?: "Bài giảng"
    }

    /** [hien] = true ở tin đầu của một phần mới: hiện kèm ảnh trang slide. */
    data class Tin(val ai: Boolean, val chu: String, val phan: Int, val hien: Boolean = false)

    enum class Viec(val nhan: String) { GIANG("Giảng tiếp"), CHUA_HIEU("Chưa hiểu"), VI_DU("Cho ví dụ"), DO("Đố tôi"), HOI("") }

    fun doc(s: String?): List<Tin> = runCatching {
        JSONArray(s.orEmpty()).let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { Tin(it.optBoolean("a"), it.optString("c"), it.optInt("p"), it.optBoolean("m")) } }
    }.getOrDefault(emptyList())
    fun ghi(ds: List<Tin>): String = JSONArray(ds.takeLast(400).map { JSONObject().put("a", it.ai).put("c", it.chu).put("p", it.phan).put("m", it.hien) }).toString()

    private val MOC_DAU = Regex("^\\[(?:(\\d{1,2}):)?(\\d{1,3}):(\\d{2})]\\s*")

    /** Lời giảng tách thành câu ngắn có giờ; đoạn dài chỉ có một mốc đầu thì ước giờ theo độ dài chữ. */
    internal fun cauLoi(loi: String): List<Pair<Int?, String>> {
        val doan = loi.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { d ->
            MOC_DAU.find(d)?.let { TroGiang.giayTrong(it.value) to d.substring(it.range.last + 1) } ?: (null to d)
        }
        return doan.flatMapIndexed { i, (g, chu) ->
            if (chu.length <= 500) return@flatMapIndexed listOf(g to chu)
            val het = doan.drop(i + 1).firstNotNullOfOrNull { it.first } ?: g?.plus(chu.length / 14)
            var qua = 0
            TomTatHoc.chia(chu, 400).map { c -> (if (g != null && het != null) g + ((het - g).toLong() * qua / chu.length).toInt() else g).also { qua += c.length } to c }
        }
    }

    private fun tu(s: String): Set<String> = Regex("[\\p{L}\\p{N}]{2,}").findAll(s.lowercase()).map { it.value }.toSet() - CHUNG
    private val CHUNG = "các bạn này thì của cho là và một những được trong có không với khi như để mình thầy cô rồi nó đó đây cái ha nha ạ em trang".split(" ").toSet()

    /** Chia bài thành các phần để giảng lần lượt; mọi câu trong lời giảng đều thuộc về một phần, không bỏ câu nào. */
    fun chiaPhan(slide: String?, loi: String?, pages: List<Pair<Int, Int>>, dai: Int = 5_000): List<Phan> {
        val cau = cauLoi(loi.orEmpty())
        val trang = Regex("\\[Trang (\\d+)]\n?([\\s\\S]*?)(?=\n*\\[Trang \\d+]|$)").findAll(slide.orEmpty()).associate { it.groupValues[1].toInt() to it.groupValues[2].trim() }
        if (trang.isEmpty()) return cat(null, "", cau, 2_500)
        // Lật trang đều tay thì theo giờ lật; mở một trang rồi để yên thì so chữ của lời giảng với chữ trên slide.
        val lat = pages.sortedBy { it.first }
        val theoGio = lat.map { it.second }.distinct().size >= maxOf(2, minOf(5, trang.size / 3)) && cau.any { it.first != null }
        val tuTrang = trang.mapValues { tu(it.value) }
        val gom = sortedMapOf<Int, MutableList<Pair<Int?, String>>>()
        trang.keys.forEach { gom[it] = mutableListOf() }
        var o = lat.firstOrNull()?.second?.takeIf { it in trang } ?: trang.keys.min()
        cau.forEach { c ->
            o = if (theoGio) c.first?.let { g -> lat.lastOrNull { it.first <= g }?.second ?: lat.first().second } ?: o
            else { val t = tu(c.second); tuTrang.maxByOrNull { (p, x) -> t.count { it in x } * 10 - minOf(9, kotlin.math.abs(p - o)) }?.takeIf { (_, x) -> t.count { it in x } >= 3 }?.key ?: o }
            gom.getOrPut(o) { mutableListOf() } += c
        }
        // Trang bìa, trang tiêu đề không có lời giảng: nhập vào trang sau cho khỏi thành một phần rỗng.
        val kq = mutableListOf<Phan>(); var cho = ""
        gom.forEach { (p, ds) ->
            val chu = trang[p].orEmpty()
            if (ds.isEmpty() && chu.length < 80) { if (chu.isNotBlank()) cho += "$chu\n" }
            else { kq += cat(p, (cho + chu).trim(), ds, dai); cho = "" }
        }
        if (cho.isNotBlank()) { if (kq.isEmpty()) kq += Phan(gom.lastKey(), null, cho.trim(), "") else kq[kq.lastIndex] = kq.last().let { it.copy(slide = (it.slide + "\n" + cho).trim()) } }
        return kq
    }

    private fun cat(trang: Int?, slide: String, cau: List<Pair<Int?, String>>, dai: Int): List<Phan> {
        if (cau.isEmpty()) return TomTatHoc.chia(slide, dai).map { Phan(trang, null, it, "") }
        val kq = mutableListOf<Phan>(); var g: Int? = null; val s = StringBuilder()
        fun xa() { if (s.isNotEmpty()) kq += Phan(trang, g, if (kq.isEmpty()) slide else "", s.toString()); s.clear(); g = null }
        cau.forEach { (gio, chu) -> if (s.isNotEmpty() && s.length + chu.length > dai) xa(); if (g == null) g = gio; if (s.isNotEmpty()) s.append(' '); s.append(chu) }
        xa(); return kq
    }

    /** Trích đầu, giữa, cuối bài để AI nhận ra cách giảng của thầy cô. */
    fun loiGiong(loi: String): String {
        val t = loi.replace(Regex("\\[[\\d:]+]\\s*"), "")
        val mau = if (t.length <= 9_000) t else listOf(t.take(3_000), t.drop(t.length / 2).take(3_000), t.takeLast(3_000)).joinToString("\n…\n")
        return "Đọc lời giảng dưới đây (máy nghe chép lại, có từ sai) và mô tả CÁCH GIẢNG của thầy cô này để một trợ giảng bắt chước được, tối đa 8 gạch đầu dòng: cách xưng hô với lớp, giọng điệu, câu dẫn và câu cửa miệng hay dùng, cách đi từ ý này sang ý khác, kiểu ví dụ và so sánh, cách đặt câu hỏi, cách nhấn mạnh chỗ quan trọng. Chỉ nói về cách giảng, không nhắc nội dung bài, không nêu tên người.\n\n=== LỜI GIẢNG ===\n$mau"
    }

    fun heThong(giong: String?): String = "Bạn là trợ giảng riêng, giảng lại bài cho một người học y khoa bằng tin nhắn.\n" +
        "- Chỉ dùng kiến thức trong SLIDE và LỜI THẦY CÔ được đưa. Không bịa liều lượng, chỉ định, số liệu. Cần thêm kiến thức nền để dễ hiểu thì nói rõ là ngoài bài.\n" +
        "- Lời thầy cô do máy nghe chép nên có từ sai: lấy chữ trên slide làm chuẩn; không chắc thì nói bài nghe không rõ chỗ đó.\n" +
        "- Đi hết mọi ý của phần đang giảng: ý then chốt giảng kỹ, ý phụ nói gọn, không bỏ ý nào.\n" +
        "- Viết như đang nhắn tin: các tin ngắn, mỗi tin một ý, dưới 70 chữ, ngăn nhau bằng một dòng chỉ có ---. Không tiêu đề, không bảng. **In đậm** thuật ngữ cần nhớ.\n" +
        "- Giữ cách giảng của thầy cô nhưng không tự nhận là thầy cô ấy." + (if (giong.isNullOrBlank()) "" else "\n\nCÁCH GIẢNG CỦA THẦY CÔ BÀI NÀY:\n$giong")

    /** Phần liên quan nhất tới câu hỏi, ngoài phần đang giảng. */
    internal fun lienQuan(ds: List<Phan>, dang: Int, cau: String): List<Phan> {
        val t = tu(cau); if (t.isEmpty()) return emptyList()
        return ds.withIndex().filter { it.index != dang }.map { it.value to tu(it.value.noi).count { x -> x in t } }.filter { it.second >= 2 }.sortedByDescending { it.second }.take(2).map { it.first }
    }

    fun loi(v: Viec, bai: String, ds: List<Phan>, i: Int, truoc: List<Tin>, cau: String = ""): String {
        val p = ds[i]
        val viec = when (v) {
            Viec.GIANG -> "Giảng phần ${i + 1}/${ds.size} của bài" + (if (i == 0) ", mở đầu bằng một câu cho biết bài này học gì" else ", nối tiếp tự nhiên từ phần trước") + ". Kết thúc bằng một câu hỏi ngắn để người học tự kiểm tra."
            Viec.CHUA_HIEU -> "Người học chưa hiểu phần vừa rồi. Giảng lại bằng cách khác: đơn giản hơn, từng bước, có so sánh với điều quen thuộc hằng ngày."
            Viec.VI_DU -> "Cho một tình huống lâm sàng ngắn khớp với phần này, chỉ dùng dữ kiện bài có nói, rồi hỏi người học một câu."
            Viec.DO -> "Đố người học một câu về phần này. Chưa nói đáp án, chờ người học trả lời."
            Viec.HOI -> "Người học vừa nhắn: \"$cau\"\nNếu đó là câu trả lời cho câu hỏi trước thì nói đúng hay sai và vì sao. Nếu là câu hỏi thì trả lời theo bài; bài không nói thì nói rõ."
        }
        val ke = truoc.takeLast(8).joinToString("\n") { (if (it.ai) "Trợ giảng: " else "Người học: ") + it.chu.take(400) }
        val them = if (v == Viec.HOI) lienQuan(ds, i, cau).joinToString("\n\n") { it.noi.take(3_000) } else ""
        return "$viec\n\nBài: $bai\n\n${p.noi}" + (if (them.isBlank()) "" else "\n\n=== PHẦN KHÁC CỦA BÀI CÓ LIÊN QUAN ===\n$them") + (if (ke.isBlank()) "" else "\n\n=== ĐOẠN CHAT TRƯỚC ===\n$ke")
    }

    /** Một lượt trả lời của AI thành nhiều tin ngắn. */
    fun tachTin(tra: String, phan: Int, hien: Boolean): List<Tin> =
        tra.trim().split(Regex("(?m)^\\s*(?:-{3,}|\\*{3,}|—)\\s*$")).map { it.trim().removePrefix("Trợ giảng:").trim() }.filter { it.isNotEmpty() }.mapIndexed { i, t -> Tin(true, t, phan, hien && i == 0) }
}
