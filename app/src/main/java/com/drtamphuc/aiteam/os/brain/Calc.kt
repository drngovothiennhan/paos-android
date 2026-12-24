package com.drtamphuc.aiteam.os.brain

/**
 * Máy tính an toàn cho AI local: chỉ số học, không chạy mã.
 * Hỗ trợ + − * / × ÷ ^ ngoặc, số thập phân (dấu . hoặc ,), phần trăm đứng sau số (15% = 0,15), dấu âm đơn.
 * Số nhóm bằng dấu cách hoặc dấu chấm kiểu Việt ("2 400 000") được gộp nếu là nhóm 3 chữ số.
 */
object Calc {
    class Loi(msg: String) : Exception(msg)

    fun tinh(bieuThuc: String): Double {
        val s = chuan(bieuThuc)
        if (s.isEmpty()) throw Loi("Biểu thức trống")
        if (s.length > 200) throw Loi("Biểu thức quá dài")
        val p = Parser(s)
        val v = p.expr()
        if (p.i != s.length) throw Loi("Không hiểu ở vị trí ${p.i + 1}")
        if (v.isNaN() || v.isInfinite()) throw Loi("Kết quả không hợp lệ")
        return v
    }

    fun dinhDang(v: Double): String {
        val r = Math.round(v * 1_000_000.0) / 1_000_000.0
        return if (r == Math.floor(r) && Math.abs(r) < 1e15) String.format(java.util.Locale.US, "%,.0f", r).replace(',', '.')
        else r.toString().trimEnd('0').trimEnd('.').replace('.', ',')
    }

    /** Hiện biểu thức cho người đọc: 2400000 thành 2.400.000. */
    fun hienBieuThuc(s: String): String = s.replace("*", " × ").replace("/", " ÷ ").replace(Regex("(?<![\\d.,])\\d(?:[\\d ]*\\d)?(?![\\d.,])")) { m -> m.value.replace(" ", "").let { n -> if (n.length >= 5) n.toLongOrNull()?.let { dinhDang(it.toDouble()) } ?: n else n } }.replace(Regex("\\s+"), " ").trim()

    private fun chuan(raw: String): String {
        var s = raw.lowercase().replace('×', '*').replace('÷', '/').replace('x', '*').replace('−', '-').replace('–', '-').replace(" ", "")
        // 2.400.000 (nhóm ba chữ số) → 2400000
        s = Regex("(?<![0-9,.])([0-9]{1,3})((?:\\.[0-9]{3})+)(?![0-9])").replace(s) { it.groupValues[1] + it.groupValues[2].replace(".", "") }
        return s.replace(',', '.')
    }

    private class Parser(val s: String) {
        var i = 0
        fun peek() = if (i < s.length) s[i] else '\u0000'
        fun expr(): Double {
            var v = term()
            while (peek() == '+' || peek() == '-') { val op = s[i++]; val t = term(); v = if (op == '+') v + t else v - t }
            return v
        }
        fun term(): Double {
            var v = pow()
            while (peek() == '*' || peek() == '/') {
                val op = s[i++]; val t = pow()
                if (op == '/' && t == 0.0) throw Loi("Chia cho 0")
                v = if (op == '*') v * t else v / t
            }
            return v
        }
        fun pow(): Double {
            val b = unary()
            if (peek() == '^') { i++; val e = pow(); if (Math.abs(e) > 100) throw Loi("Số mũ quá lớn"); return Math.pow(b, e) }
            return b
        }
        fun unary(): Double {
            if (peek() == '-') { i++; return -unary() }
            if (peek() == '+') { i++; return unary() }
            var v = atom()
            while (peek() == '%') { i++; v /= 100.0 }
            return v
        }
        fun atom(): Double {
            if (peek() == '(') {
                i++; val v = expr()
                if (peek() != ')') throw Loi("Thiếu dấu đóng ngoặc")
                i++; return v
            }
            val st = i
            while (peek().isDigit() || peek() == '.') i++
            if (st == i) throw Loi("Không hiểu ở vị trí ${i + 1}")
            return s.substring(st, i).toDoubleOrNull() ?: throw Loi("Số không hợp lệ")
        }
    }
}
