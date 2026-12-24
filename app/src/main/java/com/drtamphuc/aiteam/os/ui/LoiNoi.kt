package com.drtamphuc.aiteam.os.ui

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Quy tắc nói của PAOS, dùng cho mọi chỗ đọc thành tiếng.
 * Nói như người: giờ theo buổi, ngày đọc đủ chữ, việc gần nhất trước, bỏ mã số và câu không giúp gì cho người nghe.
 */
object LoiNoi {
    private val CO_DAU = Regex("[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ]", RegexOption.IGNORE_CASE)

    private fun buoi(g: Int) = when (g) { in 0..3 -> "khuya"; in 4..10 -> "sáng"; in 11..12 -> "trưa"; in 13..17 -> "chiều"; in 18..21 -> "tối"; else -> "đêm" }

    /** 780 → "1 giờ chiều"; 450 → "7 giờ rưỡi sáng". */
    fun gio(phut: Int, kemBuoi: Boolean = true): String {
        val g = phut / 60 % 24; val p = phut % 60
        return "${if (g > 12) g - 12 else if (g == 0) 12 else g} giờ" + (when (p) { 0 -> ""; 30 -> " rưỡi"; else -> " $p" }) + if (kemBuoi) " " + buoi(g) else ""
    }

    fun khoang(tu: Int, den: Int) = "${gio(tu, buoi(tu / 60 % 24) != buoi(den / 60 % 24))} đến ${gio(den)}"

    fun conLai(phut: Int): String = when { phut < 60 -> "$phut phút"; phut % 60 < 10 -> "${phut / 60} tiếng"; phut % 60 in 25..35 -> "${phut / 60} tiếng rưỡi"; else -> "${phut / 60} tiếng ${phut % 60} phút" }

    /** Tên gõ không dấu đọc lên không ai hiểu: những tên đó chỉ được nhắc là "một việc". */
    fun docDuoc(ten: String) = CO_DAU.containsMatchIn(ten)

    /** Tên việc gọn để nói: bỏ mã, bỏ phần chú thích, cắt ở ranh giới từ. */
    internal fun tenNoi(ten: String, toiDa: Int = 70): String {
        val t = doc(ten.replace(Regex("\\([^)]*\\)"), " ").substringBefore('\n')).trim().trimEnd('.', ',', ';', ':', '!')
        return if (t.length <= toiDa) t else t.take(toiDa).substringBeforeLast(' ').trimEnd(',', ';', ':')
    }

    private val KHOANG_GIO = Regex("(?:\\b(từ|lúc)\\s+)?\\b([01]?\\d|2[0-3])[:h]([0-5]\\d)\\s*(?:-|–|—|đến)\\s*([01]?\\d|2[0-3])[:h]([0-5]\\d)\\b", RegexOption.IGNORE_CASE)
    private val GIO = Regex("\\b([01]\\d|2[0-3]):([0-5]\\d)\\b|\\b([01]?\\d|2[0-3])h([0-5]\\d)\\b")
    private val NGAY = Regex("(?:\\b(ngày|hạn)\\s+)?\\b(0?[1-9]|[12]\\d|3[01])/(0?[1-9]|1[0-2])(?:/(20\\d\\d))?(?![\\d/])", RegexOption.IGNORE_CASE)
    private val TAT = listOf("ATTP" to "an toàn thực phẩm", "YHCT" to "y học cổ truyền", "NĐ30" to "Nghị định 30", "TP.HCM" to "Thành phố Hồ Chí Minh", "TPHCM" to "Thành phố Hồ Chí Minh")

    /** Xuống dòng là một nhịp nghỉ: dòng thiếu dấu câu thì thêm dấu chấm, để các gạch đầu dòng không dính thành một hơi. */
    @JvmStatic fun ngatDong(s: String): String = s.lines().joinToString("\n") { d ->
        val t = d.trimEnd()
        if (t.isBlank() || t.last() in ".!?:;,|`-" || !t.any(Char::isLetterOrDigit)) t else "$t."
    }

    /** Đổi chữ viết thành lời nói. Không thêm, không bớt ý; số liệu giữ nguyên. */
    @JvmStatic fun doc(s: String): String {
        var t = s.replace(Regex("https?://\\S+"), " ")
            // Mã lớp, mã việc trong ngoặc: người nghe không dùng tới.
            .replace(Regex("\\s*\\((?=[^)]*\\d)[A-Z0-9_\\-]{6,}\\)"), "")
        TAT.forEach { (a, b) -> t = t.replace(Regex("(?<![\\p{L}\\d])${Regex.escape(a)}(?![\\p{L}\\d])"), b) }
        t = t.replace(KHOANG_GIO) { m -> val g = m.groupValues; "từ " + khoang(g[2].toInt() * 60 + g[3].toInt(), g[4].toInt() * 60 + g[5].toInt()) }
            .replace(GIO) { m -> val g = m.groupValues; gio((g[1] + g[3]).toInt() * 60 + (g[2] + g[4]).toInt()) }
            .replace(NGAY) { m ->
                val g = m.groupValues
                // "5/10 điểm", "1/2 viên" là phân số: chỉ coi là ngày khi có chữ dẫn, có năm, hoặc đủ hai chữ số mỗi bên.
                if (g[1].isEmpty() && g[4].isEmpty() && (g[2].length < 2 || g[3].length < 2)) m.value
                else (if (g[1].isEmpty()) "ngày " else if (g[1].equals("hạn", true)) "${g[1]} ngày " else "${g[1]} ") + "${g[2].toInt()} tháng ${g[3].toInt()}" + (if (g[4].isEmpty()) "" else " năm ${g[4]}")
            }
            .replace(Regex("(?<=\\d)\\s*[–—]\\s*(?=\\d)"), " đến ")
            .replace(Regex("(?<=\\d)\\s*-\\s*(?=\\d+\\s*(?:°C|độ|%))"), " đến ")
            .replace(Regex("\\s*°\\s*C"), " độ").replace(Regex("(?<=\\d)\\s*%"), " phần trăm")
            .replace(Regex("\\s*[·•→]\\s*"), ", ").replace("&", " và ").replace(Regex("[“”\"]"), "")
        // Hình cảm xúc, ký hiệu trang trí: máy đọc thành tên hình.
        t = t.replace(Regex("[\\p{So}\\p{Cs}\\uFE0F\\u200D]+"), " ")
        return t.replace(Regex("[ \\t]+"), " ").replace(Regex(" +([.,;:!?])"), "$1").replace(Regex("([.,;:!?])(?:\\s*[.,;])+"), "$1").trim()
    }

    /** Một buổi trong lịch. [hoc]: buổi học thì nói "học", còn lại nói "có lịch". */
    data class Buoi(val bd: Int, val kt: Int, val ten: String, val cho: String = "", val hoc: Boolean = false)

    private val NGAY_LE = Regex("lễ|tết|giáng sinh|quốc khánh|sinh nhật|giỗ|kỷ niệm|^ngày ", RegexOption.IGNORE_CASE)
    private fun thuong(s: String) = s.replaceFirstChar { it.lowercase() }
    private fun hoa(s: String) = s.replaceFirstChar { it.uppercase() }

    /**
     * Lời điểm tin. Thứ tự như một trợ lý báo cáo: chào, buổi sắp tới, việc phải xử lý, việc em đã làm, thời tiết.
     * Mỗi ý chỉ nói khi người nghe làm được gì với nó: không đếm số việc còn lại, không nhắc việc còn xa, không đọc lại lệnh cũ.
     */
    fun diemTin(
        chao: String, xung: String, nay: LocalDate, phut: Int, buoi: List<Buoi>, caNgay: List<String>,
        duyet: Int, viec: List<Pair<String, String>>, dangChay: Int, vuaXong: String?, thoiTiet: String?,
    ): String {
        val cau = mutableListOf<String>()
        cau += doc(chao).trimEnd('.', '!', ' ')
        val thu = when (nay.dayOfWeek.value) { 1 -> "thứ Hai"; 2 -> "thứ Ba"; 3 -> "thứ Tư"; 4 -> "thứ Năm"; 5 -> "thứ Sáu"; 6 -> "thứ Bảy"; else -> "Chủ nhật" }
        val le = caNgay.map { tenNoi(it) }.filter { docDuoc(it) }.distinctBy { it.lowercase() }
        val ngayLe = le.firstOrNull { NGAY_LE.containsMatchIn(it) }
        if (phut < 11 * 60 || ngayLe != null) cau += "Hôm nay $thu, ${nay.dayOfMonth} tháng ${nay.monthValue}" + (ngayLe?.let { ", ${if (it.startsWith("ngày ", true)) thuong(it) else it}" } ?: "")

        // Lịch: buổi gần nhất nói kỹ, các buổi sau nói gọn.
        val con = buoi.filter { it.kt > phut }.sortedBy { it.bd }
        fun viecBuoi(b: Buoi) = when { !docDuoc(b.ten) && !b.hoc -> "có một lịch hẹn"; b.hoc -> "học ${tenNoi(b.ten)}"; else -> "có lịch ${thuong(tenNoi(b.ten))}" }
        fun cho(b: Buoi): String { val c = tenNoi(b.cho); return if (c.isBlank()) "" else if (c.contains("trực tuyến", true) || c.contains("online", true)) ", học trực tuyến" else if (c.startsWith("phòng", true)) ", ${thuong(c)}" else ", ở $c" }
        con.firstOrNull()?.let { b ->
            cau += when {
                b.bd <= phut -> "${hoa(xung)} đang ${viecBuoi(b)}, đến ${gio(b.kt)} thì xong"
                b.bd - phut <= 90 -> "Còn ${conLai(b.bd - phut)} nữa $xung ${viecBuoi(b)}${cho(b)}"
                else -> "${hoa(gio(b.bd))} nay $xung ${viecBuoi(b)}${cho(b)}"
            }
        }
        val sau = con.drop(1)
        if (sau.isNotEmpty()) cau += "Sau đó " + sau.take(2).joinToString(", rồi ") { "${gio(it.bd)} ${viecBuoi(it)}${cho(it)}" } + if (sau.size > 2) ", và ${sau.size - 2} lịch nữa" else ""
        if (con.isEmpty()) cau += if (buoi.isEmpty()) "Hôm nay $xung không có lịch hẹn nào" else "Lịch hôm nay xong cả rồi"
        le.filter { it != ngayLe && !NGAY_LE.containsMatchIn(it) }.take(1).forEach { cau += "Trong ngày còn có $it" }

        // Việc phải xử lý: trễ, hôm nay, mai. Việc có giờ hôm nay đã nằm trong lịch nên không nhắc lại.
        val gap = viec.mapNotNull { (t, han) ->
            val d = runCatching { LocalDate.parse(han.take(10)) }.getOrNull() ?: return@mapNotNull null
            val k = ChronoUnit.DAYS.between(nay, d).toInt()
            if (k !in -14..1 || (k == 0 && han.length >= 16)) null else t to k
        }.sortedBy { it.second }
        val dau = gap.firstOrNull { docDuoc(it.first) }
        if (dau != null) {
            val (t, k) = dau; val ten = thuong(tenNoi(t))
            cau += when { k < 0 -> "Việc $ten đã trễ ${-k} ngày, $xung làm nốt hoặc bảo em dời hạn"; k == 0 -> "Hôm nay $xung cần xong việc $ten"; else -> "Mai đến hạn việc $ten" } +
                if (gap.size > 1) ". Còn ${gap.size - 1} việc nữa cũng tới hạn, em để trong Sổ việc" else ""
        } else if (gap.isNotEmpty()) cau += "Có ${gap.size} việc tới hạn trong Sổ việc"
        if (duyet > 0) cau += "Có $duyet việc đang chờ $xung duyệt"

        val xong = vuaXong?.takeIf { docDuoc(it) }?.let { thuong(tenNoi(it, 60)) }
        if (dangChay > 0) cau += "Em đang làm $dangChay việc, xong em báo ngay" else if (xong != null) cau += "Việc $xung giao, $xong, em làm xong rồi"

        if (con.isEmpty() && gap.isEmpty() && duyet == 0 && dangChay == 0) cau += "Chưa có gì gấp cả"
        val troi = thoiTiet?.let { doc(it) }?.trim()?.trimEnd('.').orEmpty()
        if (troi.isNotEmpty()) cau += "Ngoài trời ${thuong(troi)}" + when {
            Regex("mưa|dông|giông", RegexOption.IGNORE_CASE).containsMatchIn(troi) -> ", ra ngoài nhớ mang áo mưa"
            (Regex("\\d+").find(troi)?.value?.toIntOrNull() ?: 0) >= 35 -> ", nắng gắt nên nhớ uống đủ nước"
            else -> ""
        }
        return cau.filter { it.isNotBlank() }.joinToString(" ") { hoa(it.trim()) + "." }
    }

    /** Gom lịch trên máy và việc có giờ thành các buổi của hôm nay. */
    internal fun buoiHomNay(tasks: List<com.drtamphuc.aiteam.os.data.Task>, lich: List<com.drtamphuc.aiteam.os.device.LichMay.SuKien>, ngay: LocalDate, z: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<Buoi> =
        DayLine.events(tasks, ngay).first.map { Buoi(it.minutes, it.end, it.title) } + lich.filter { !it.caNgay }.map { e ->
            val t = java.time.Instant.ofEpochMilli(e.batDau).atZone(z); val bd = t.hour * 60 + t.minute
            val ten = com.drtamphuc.aiteam.os.hoc.LichTruong.tach(e.tieu).mon
            Buoi(bd, bd + ((e.ketThuc - e.batDau) / 60_000).toInt().coerceAtLeast(15), ten, e.noi.replace(Regex("\\s*\\(.*"), "").trim(), ten != e.tieu.trim())
        }
}
