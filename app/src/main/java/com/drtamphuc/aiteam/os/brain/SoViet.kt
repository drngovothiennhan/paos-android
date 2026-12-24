package com.drtamphuc.aiteam.os.brain

/** Số nói kiểu Việt trong phép tính: "2 triệu 4" là 2.400.000, "500k", "1 tỷ 2", "3 triệu rưỡi", "chia 3". Nhận chữ thường không dấu. */
object SoViet {
    private val SO = Regex("""(?<![\d.,a-z])(\d+(?:[.,]\d+)*)\s*(ty|ti|trieu|tr|nghin|ngan|k)(?![a-z])(?:\s*(ruoi)\b|\s*(\d{1,3})(?![\d.,%])(?:\s*(trieu|tr|nghin|ngan|k)(?![a-z]))?)?""")
    private fun bac(d: String) = when (d) { "ty", "ti" -> 1_000_000_000L; "trieu", "tr" -> 1_000_000L; else -> 1_000L }

    fun doi(f: String): String {
        val s = SO.replace(f) { m ->
            val (dau, don, ruoi, le, donLe) = m.destructured
            val goc = if (Regex("""\d{1,3}(\.\d{3})+""").matches(dau)) dau.replace(".", "") else dau.replace(',', '.')
            val b = bac(don)
            val phu = when {
                ruoi.isNotEmpty() -> b / 2
                le.isEmpty() -> 0
                donLe.isNotEmpty() -> le.toLong() * bac(donLe)
                // "2 triệu 4" = 2 triệu 400 nghìn; "2 triệu 45" = 2 triệu 450 nghìn.
                else -> le.padEnd(3, '0').toLong() * (b / 1000)
            }
            (goc.toBigDecimalOrNull() ?: return@replace m.value).multiply(b.toBigDecimal()).add(phu.toBigDecimal()).stripTrailingZeros().toPlainString()
        }
        return s.replace(Regex("""(?<=\d)\s*phan tram\b"""), "%").replace(Regex("""(?<=[\d%)])\s*(?:chia cho|chia)\s*(?=[\d(])"""), "/")
            .replace(Regex("""(?<=[\d%)])\s*nhan(?: voi)?\s*(?=[\d(])"""), "*").replace(Regex("""(?<=[\d%)])\s*cong(?: voi)?\s*(?=[\d(])"""), "+")
            .replace(Regex("""(?<=[\d%)])\s*tru(?: di)?\s*(?=[\d(])"""), "-")
    }
}
