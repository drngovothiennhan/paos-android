package com.drtamphuc.aiteam.os.util

/** Tính công thức bảng tính khi tệp chỉ ghi công thức, chưa ghi kết quả (tệp do máy tạo thường vậy). Gặp hàm lạ thì trả về null để hiện nguyên công thức, không đoán số. */
internal class TinhO(private val so: Map<String, Double>, private val congThuc: Map<String, String>, private val chu: Set<String> = emptySet()) {
    private val xong = HashMap<String, Double?>()
    private val dang = HashSet<String>()

    /** Giá trị ô [o] (ví dụ "C6"). Ô trống tính là 0; ô chữ hoặc vòng lặp thì không tính được. */
    fun o(o: String): Double? {
        so[o]?.let { return it }
        val f = congThuc[o] ?: return if (o in chu) null else 0.0
        if (o in xong) return xong[o]
        if (!dang.add(o)) return null
        val r = runCatching { Doc(f).het() }.getOrNull()?.takeIf { it.isFinite() }
        dang.remove(o); xong[o] = r; return r
    }

    private inner class Doc(s: String) {
        val s = s.removePrefix("=").replace("$", "").filterNot(Char::isWhitespace); var i = 0
        fun het() = cong().also { require(i == s.length) }
        fun an(c: Char) = (i < s.length && s[i] == c).also { if (it) i++ }
        fun cong(): Double { var a = nhan(); while (true) a = if (an('+')) a + nhan() else if (an('-')) a - nhan() else return a }
        fun nhan(): Double { var a = mu(); while (true) a = if (an('*')) a * mu() else if (an('/')) { val b = mu(); require(b != 0.0); a / b } else return a }
        fun mu(): Double { var a = don(); while (an('^')) a = Math.pow(a, don()); return a }
        fun don(): Double {
            if (an('-')) return -don()
            if (an('+')) return don()
            var a = goc(); while (an('%')) a /= 100; return a
        }
        fun goc(): Double {
            if (an('(')) return cong().also { require(an(')')) }
            val d = i
            if (s[i].isDigit() || s[i] == '.') { while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++; return s.substring(d, i).toDouble() }
            while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '.')) i++
            val ten = s.substring(d, i).uppercase(); require(ten.isNotEmpty())
            if (an('(')) return ham(ten)
            require(O.matches(ten)); return o(ten)!!
        }
        /** Đối số là vùng thì lấy các ô có số; là biểu thức thì lấy một số. */
        fun ham(ten: String): Double {
            val v = ArrayList<Double>(); val roi = ArrayList<Double>(); var coChu = 0
            if (!an(')')) while (true) {
                val m = VUNG.matchAt(s, i)
                if (m != null) {
                    i += m.value.length; val (c1, h1, c2, h2) = m.destructured
                    val cot = cotSo(c1)..cotSo(c2); val hang = h1.toInt()..h2.toInt(); require((cot.last - cot.first + 1L) * (hang.last - hang.first + 1L) in 1..20_000)
                    for (h in hang) for (c in cot) { val t = cotTen(c) + h; if (t in so || t in congThuc) v += o(t)!! else if (t in chu) coChu++ }
                } else cong().let { v += it; roi += it }
                if (an(')')) break
                require(an(',') || an(';'))
            }
            return when (ten) {
                "SUM" -> v.sum(); "AVERAGE" -> v.average(); "MIN" -> v.minOrNull() ?: 0.0; "MAX" -> v.maxOrNull() ?: 0.0; "PRODUCT" -> v.fold(1.0) { a, b -> a * b }
                "COUNT" -> v.size.toDouble(); "COUNTA" -> (v.size + coChu).toDouble(); "ABS" -> Math.abs(roi.single())
                "ROUND" -> java.math.BigDecimal.valueOf(roi[0]).setScale(roi.getOrElse(1) { 0.0 }.toInt(), java.math.RoundingMode.HALF_UP).toDouble()
                else -> error("ham la")
            }
        }
    }

    companion object {
        private val O = Regex("[A-Z]{1,3}[0-9]{1,7}")
        private val VUNG = Regex("([A-Za-z]{1,3})([0-9]{1,7}):([A-Za-z]{1,3})([0-9]{1,7})")
        fun cotSo(c: String) = c.uppercase().fold(0) { a, k -> a * 26 + (k - 'A' + 1) }
        fun cotTen(n: Int): String = if (n <= 0) "" else cotTen((n - 1) / 26) + ('A' + (n - 1) % 26)
    }
}
