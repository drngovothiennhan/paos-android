package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.ngay.KhongGian

/** Đổi đơn vị ngay trên máy, gõ có dấu hay không dấu đều hiểu. Chỉ nhận khi cả câu đúng là câu đổi đơn vị cùng loại. */
object DoiDonVi {
    private class Dv(val loai: String, val he: Double, val ten: String, vararg val goi: String)

    private val DS = listOf(
        Dv("dai", .001, "mm", "mm", "milimet", "mi li met", "ly"), Dv("dai", .01, "cm", "cm", "centimet", "xentimet", "xen ti met", "phan"), Dv("dai", .1, "dm", "dm", "decimet", "de xi met"),
        Dv("dai", 1.0, "m", "m", "met"), Dv("dai", 1000.0, "km", "km", "kilomet", "ki lo met", "cay so"),
        Dv("dai", .0254, "inch", "inch", "in", "inches"), Dv("dai", .3048, "feet", "ft", "feet", "foot"), Dv("dai", .9144, "yard", "yard", "yards", "yd"),
        Dv("dai", 1609.344, "dặm", "dam", "mile", "miles", "mi"), Dv("dai", 1852.0, "hải lý", "hai ly"),
        Dv("nang", 1e-6, "mcg", "mcg", "microgam", "ug"), Dv("nang", .001, "mg", "mg", "miligam", "mi li gam"), Dv("nang", 1.0, "g", "g", "gam", "gram", "gr"),
        Dv("nang", 100.0, "lạng", "lang"), Dv("nang", 1000.0, "kg", "kg", "ki lo gam", "kilogam", "ky", "ki", "can", "ki lo"), Dv("nang", 10_000.0, "yến", "yen"),
        Dv("nang", 100_000.0, "tạ", "ta"), Dv("nang", 1e6, "tấn", "tan"), Dv("nang", 453.59237, "pound", "pound", "pounds", "lb", "lbs", "bang anh"), Dv("nang", 28.349523125, "ounce", "ounce", "ounces", "oz"),
        Dv("tich", .001, "ml", "ml", "mililit", "mi li lit", "cc", "cm3"), Dv("tich", 1.0, "lít", "l", "lit"), Dv("tich", 1000.0, "m³", "m3", "met khoi", "khoi"),
        Dv("tich", 3.785411784, "gallon", "gallon", "gallons"),
        Dv("rong", 1e-4, "cm²", "cm2", "cm vuong"), Dv("rong", 1.0, "m²", "m2", "met vuong", "m vuong"), Dv("rong", 10_000.0, "ha", "ha", "hecta", "hec ta"), Dv("rong", 1e6, "km²", "km2", "km vuong", "ki lo met vuong"),
        Dv("gio", 1.0, "giây", "giay", "s"), Dv("gio", 60.0, "phút", "phut"), Dv("gio", 3600.0, "giờ", "gio", "tieng", "h"), Dv("gio", 86_400.0, "ngày", "ngay"), Dv("gio", 604_800.0, "tuần", "tuan"),
        Dv("nho", 1.0, "KB", "kb"), Dv("nho", 1024.0, "MB", "mb"), Dv("nho", 1024.0 * 1024, "GB", "gb"), Dv("nho", 1024.0 * 1024 * 1024, "TB", "tb"),
        Dv("nhanh", 1.0, "km/h", "km/h", "km tren gio", "cay so gio"), Dv("nhanh", 3.6, "m/s", "m/s", "met tren giay"), Dv("nhanh", 1.609344, "mph", "mph"),
        Dv("nhiet", 0.0, "°C", "do c", "c", "°c", "celsius"), Dv("nhiet", 1.0, "°F", "do f", "f", "°f", "fahrenheit"), Dv("nhiet", 2.0, "K", "do k", "kelvin"),
    )
    private val TEN = DS.flatMap { d -> d.goi.map { it to d } }.toMap()
    private val G = TEN.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private const val SO = """-?\d+(?:[.,]\d+)*|nua|mot"""
    private const val HOI = """(?:bao nhieu|may)"""
    private const val DUOI = """\s*(?:vay|the|nhi|a|ha|em|ban|nhe)*\s*[?.!]*"""
    private val XUOI = Regex("""(?:cho hoi|hoi|doi|quy doi|chuyen|doi giup|tinh)?\s*($SO)\s*($G)\s*(?:thi\s+)?(?:bang|la|=|sang|ra|thanh|qua|co|doi ra|doi sang|tuong duong|quy ra)\s*(?:duoc\s+)?(?:$HOI)?\s*($G)$DUOI""")
    private val NGUOC = Regex("""(?:cho hoi|hoi)?\s*$HOI\s*($G)\s*(?:thi\s+)?(?:trong|bang|la|=)\s*($SO)\s*($G)$DUOI""")

    fun traLoi(cau: String): String? {
        val q = KhongGian.gon(cau).replace('²', '2').replace('³', '3').replace(Regex("\\s+"), " ").trim()
        if (q.length > 80) return null
        val x = XUOI.matchEntire(q)?.groupValues
        val (so, tu, sang) = if (x != null) Triple(x[1], x[2], x[3]) else NGUOC.matchEntire(q)?.groupValues?.let { Triple(it[2], it[3], it[1]) } ?: return null
        val a = TEN[tu] ?: return null; val b = TEN[sang] ?: return null
        if (a.loai != b.loai || a === b) return null
        val n = doc(so) ?: return null
        val kq = if (a.loai == "nhiet") nhiet(n, a.he.toInt(), b.he.toInt()) else n * a.he / b.he
        return "${hien(n)} ${a.ten} = ${hien(kq)} ${b.ten}."
    }

    private fun nhiet(n: Double, tu: Int, sang: Int): Double {
        val c = when (tu) { 1 -> (n - 32) / 1.8; 2 -> n - 273.15; else -> n }
        return when (sang) { 1 -> c * 1.8 + 32; 2 -> c + 273.15; else -> c }
    }

    /** "1.500" là một nghìn rưỡi, "2.54" và "2,54" là số lẻ. */
    internal fun doc(s: String): Double? = when {
        s == "nua" -> .5
        s == "mot" -> 1.0
        Regex("""-?[1-9]\d{0,2}(?:\.\d{3})+(?:,\d+)?""").matches(s) -> s.replace(".", "").replace(',', '.').toDoubleOrNull()
        else -> s.replace(',', '.').toDoubleOrNull()
    }

    /** Giữ tối đa 4 số lẻ, số rất nhỏ thì giữ 4 chữ số có nghĩa. */
    private fun hien(v: Double): String {
        if (v == 0.0) return "0"
        val le = if (kotlin.math.abs(v) >= .1) 4 else (4 - kotlin.math.floor(kotlin.math.log10(kotlin.math.abs(v))).toInt() - 1).coerceIn(4, 14)
        val t = java.math.BigDecimal(v).setScale(le, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        val nguyen = t.substringBefore('.').let { val am = it.startsWith("-"); (if (am) "-" else "") + it.removePrefix("-").reversed().chunked(3).joinToString(".").reversed() }
        return nguyen + if ('.' in t) "," + t.substringAfter('.') else ""
    }
}
