package com.drtamphuc.aiteam.os.ngay

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Chỉnh ảnh ngay trên máy, không gửi ảnh đi đâu. Mọi phép tính làm trên mảng điểm ảnh ARGB nên thử được không cần máy.
 * Không hàm nào sửa ảnh gốc: luôn trả mảng mới.
 */
object ChinhAnh {
    private fun r(p: Int) = p shr 16 and 255
    private fun g(p: Int) = p shr 8 and 255
    private fun b(p: Int) = p and 255
    private fun kep(v: Float) = if (v <= 0f) 0 else if (v >= 255f) 255 else (v + .5f).toInt()
    private fun mau(r: Float, g: Float, b: Float) = (0xff shl 24) or (kep(r) shl 16) or (kep(g) shl 8) or kep(b)
    private fun sang(p: Int) = .299f * r(p) + .587f * g(p) + .114f * b(p)

    /** Làm mờ hộp hai lượt, thời gian không phụ thuộc bán kính. */
    internal fun mo(src: FloatArray, w: Int, h: Int, bk: Int, luot: Int = 2): FloatArray {
        var a = src.copyOf(); var t = FloatArray(a.size)
        val R = bk.coerceIn(1, max(1, min(w, h) / 2 - 1))
        repeat(luot) {
            for (y in 0 until h) { // ngang
                val o = y * w; var s = 0f
                for (i in -R..R) s += a[o + i.coerceIn(0, w - 1)]
                for (x in 0 until w) { t[o + x] = s / (2 * R + 1); s += a[o + min(w - 1, x + R + 1)] - a[o + max(0, x - R)] }
            }
            for (x in 0 until w) { // dọc
                var s = 0f
                for (i in -R..R) s += t[i.coerceIn(0, h - 1) * w + x]
                for (y in 0 until h) { a[y * w + x] = s / (2 * R + 1); s += t[min(h - 1, y + R + 1) * w + x] - t[max(0, y - R) * w + x] }
            }
        }
        return a
    }

    /** Tự làm đẹp: kéo dải sáng về đủ đen trắng, nâng vùng tối (mặt người ngược sáng), giữ nguyên vùng đã sáng và sắc màu. */
    fun tuDep(px: IntArray, w: Int, h: Int): IntArray {
        val l = FloatArray(px.size) { sang(px[it]) }
        val dem = IntArray(256); l.forEach { dem[it.toInt().coerceIn(0, 255)]++ }
        fun moc(tile: Float): Int { var c = 0; val can = (px.size * tile).toInt(); for (i in 0..255) { c += dem[i]; if (c > can) return i }; return 255 }
        val lo = min(moc(.004f), 48).toFloat(); val hi = max(moc(.996f), 140).toFloat(); val he = 255f / (hi - lo)
        val nen = mo(l, w, h, max(w, h) / 24)
        return IntArray(px.size) { i ->
            val p = px[i]; val m = ((nen[i] - lo) * he / 255f).coerceIn(0f, 1f)
            val nang = 1f + .55f * (1f - m).pow(2) * min(1f, m * 6f)
            val cu = max(l[i], 1f); val moi = ((l[i] - lo) * he).coerceIn(0f, 255f)
            // Đường cong mềm ở vùng sáng để không cháy trắng.
            val x = moi * nang; val y = if (x > 210f) 210f + (x - 210f) * 45f / (x - 210f + 45f) * 1f else x
            val k = (y / cu).coerceIn(.4f, 3f); val tb = y
            // Tăng nhẹ độ đậm màu bù cho phần vừa nâng sáng.
            val s = 1.06f
            mau(tb + (r(p) * k - tb) * s, tb + (g(p) * k - tb) * s, tb + (b(p) * k - tb) * s)
        }
    }

    /** Làm nét: chỉ tăng ở đường viền thật, bỏ qua nhiễu hạt. */
    fun lamNet(px: IntArray, w: Int, h: Int, luc: Float = 1.1f): IntArray {
        val l = FloatArray(px.size) { sang(px[it]) }
        val gan = mo(l, w, h, max(1, max(w, h) / 1100)); val xa = mo(l, w, h, max(2, max(w, h) / 420))
        return IntArray(px.size) { i ->
            val d = (l[i] - gan[i]) * luc + (l[i] - xa[i]) * luc * .35f
            val them = if (abs(d) < 1.6f) 0f else (d - 1.6f * kotlin.math.sign(d)).coerceIn(-42f, 42f)
            mau(r(px[i]) + them, g(px[i]) + them, b(px[i]) + them)
        }
    }

    /** Ảnh chụp giấy: khử bóng và ám vàng để nền trắng đều, chữ đậm rõ, màu mực còn nguyên. */
    fun taiLieu(px: IntArray, w: Int, h: Int): IntArray {
        // Nền giấy = giá trị sáng nhất quanh đó, làm mượt.
        val buoc = max(1, max(w, h) / 160); val gw = (w + buoc - 1) / buoc; val gh = (h + buoc - 1) / buoc
        fun nen(kenh: (Int) -> Int): FloatArray {
            val o = FloatArray(gw * gh)
            for (y in 0 until h) for (x in 0 until w) { val k = (y / buoc) * gw + x / buoc; val v = kenh(px[y * w + x]).toFloat(); if (v > o[k]) o[k] = v }
            val lan = FloatArray(o.size)
            for (y in 0 until gh) for (x in 0 until gw) { var m = 0f; for (j in -2..2) for (i in -2..2) m = max(m, o[(y + j).coerceIn(0, gh - 1) * gw + (x + i).coerceIn(0, gw - 1)]); lan[y * gw + x] = m }
            return mo(lan, gw, gh, 4)
        }
        val nr = nen(::r); val ng = nen(::g); val nb = nen(::b)
        fun lay(a: FloatArray, x: Int, y: Int): Float {
            val fx = ((x + .5f) / buoc - .5f).coerceIn(0f, gw - 1f); val fy = ((y + .5f) / buoc - .5f).coerceIn(0f, gh - 1f)
            val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(gw - 1, x0 + 1); val y1 = min(gh - 1, y0 + 1); val dx = fx - x0; val dy = fy - y0
            return (a[y0 * gw + x0] * (1 - dx) + a[y0 * gw + x1] * dx) * (1 - dy) + (a[y1 * gw + x0] * (1 - dx) + a[y1 * gw + x1] * dx) * dy
        }
        fun cong(v: Float) = ((v - .28f) / (.93f - .28f)).coerceIn(0f, 1f).pow(1.25f) * 255f
        return IntArray(px.size) { i -> val x = i % w; val y = i / w; val p = px[i]
            mau(cong(r(p) / max(40f, lay(nr, x, y))), cong(g(p) / max(40f, lay(ng, x, y))), cong(b(p) / max(40f, lay(nb, x, y)))) }
    }

    /** Che một vùng bằng ô vuông lớn, không khôi phục lại được chữ. */
    fun che(px: IntArray, w: Int, h: Int, trai: Int, tren: Int, phai: Int, duoi: Int): IntArray {
        val o = px.copyOf(); val x0 = trai.coerceIn(0, w); val x1 = phai.coerceIn(0, w); val y0 = tren.coerceIn(0, h); val y1 = duoi.coerceIn(0, h)
        val c = max(6, (y1 - y0) * 3 / 5)
        for (yy in y0 until y1 step c) for (xx in x0 until x1 step c) {
            var a = 0; var bb = 0; var cc = 0; var n = 0; val yb = min(y1, yy + c); val xb = min(x1, xx + c)
            for (y in yy until yb) for (x in xx until xb) { val p = px[y * w + x]; a += r(p); bb += g(p); cc += b(p); n++ }
            val m = (0xff shl 24) or (a / n shl 16) or (bb / n shl 8) or (cc / n)
            for (y in yy until yb) for (x in xx until xb) o[y * w + x] = m
        }
        return o
    }

    /** Mờ nền như chụp chân dung: nền mờ dần, viền quanh người mềm, không lem màu người ra nền. */
    fun moNen(px: IntArray, w: Int, h: Int, mat: FloatArray): IntArray {
        val m = mo(mat, w, h, max(1, max(w, h) / 900)); val R = max(3, max(w, h) / 70)
        val nen = FloatArray(px.size) { (1f - m[it]).coerceIn(0f, 1f).pow(2) }
        val tong = mo(nen, w, h, R); fun k(f: (Int) -> Int) = mo(FloatArray(px.size) { f(px[it]) * nen[it] }, w, h, R)
        val nr = k(::r); val ng = k(::g); val nb = k(::b)
        return IntArray(px.size) { i -> val a = m[i].coerceIn(0f, 1f); val t = tong[i]; val p = px[i]
            if (t < .002f) p or (0xff shl 24) else mau(r(p) * a + nr[i] / t * (1 - a), g(p) * a + ng[i] / t * (1 - a), b(p) * a + nb[i] / t * (1 - a)) }
    }

    /** Giữ người hoặc vật chính, phần còn lại trong suốt. */
    fun tachNen(px: IntArray, mat: FloatArray) = IntArray(px.size) { i -> val a = ((mat[i] - .25f) / .5f).coerceIn(0f, 1f); (kep(a * 255f) shl 24) or (px[i] and 0xffffff) }

    /** Góc nghiêng chung của các dòng chữ (trung vị), null khi không đủ chữ hoặc chữ dựng đứng. */
    fun gocChu(goc: List<Float>): Float? = goc.filter { abs(it) <= 20f }.sorted().let { if (it.isEmpty() || it.size * 2 < goc.size) null else it[it.size / 2] }

    /** Nới vùng chọn ra vài điểm để ăn hết viền và quầng quanh vật. */
    internal fun noi(lo: BooleanArray, w: Int, h: Int, n: Int): BooleanArray {
        val t = BooleanArray(lo.size); val o = BooleanArray(lo.size)
        for (y in 0 until h) { var het = -1; for (x in 0 until min(n, w)) if (lo[y * w + x]) het = x + n
            for (x in 0 until w) { if (x + n < w && lo[y * w + x + n]) het = x + 2 * n; t[y * w + x] = x <= het } }
        for (x in 0 until w) { var het = -1; for (y in 0 until min(n, h)) if (t[y * w + x]) het = y + n
            for (y in 0 until h) { if (y + n < h && t[(y + n) * w + x]) het = y + 2 * n; o[y * w + x] = y <= het } }
        return o
    }

    // ── Xoá vật: lấp vùng chọn bằng các mảnh ảnh thật ở quanh đó (PatchMatch nhiều tầng) ──
    private const val N = 3 // mảnh 7×7

    private class Tang(val w: Int, val h: Int, val c: FloatArray, val lo: BooleanArray)

    private fun nuaTang(t: Tang): Tang {
        val w = (t.w + 1) / 2; val h = (t.h + 1) / 2; val c = FloatArray(w * h * 3); val lo = BooleanArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var n = 0; var a = 0f; var b = 0f; var d = 0f; var co = false
            for (j in 0..1) for (i in 0..1) { val xx = min(t.w - 1, x * 2 + i); val yy = min(t.h - 1, y * 2 + j); val k = yy * t.w + xx; if (t.lo[k]) co = true else { a += t.c[k * 3]; b += t.c[k * 3 + 1]; d += t.c[k * 3 + 2]; n++ } }
            val k = y * w + x; lo[k] = co; if (n > 0) { c[k * 3] = a / n; c[k * 3 + 1] = b / n; c[k * 3 + 2] = d / n }
        }
        return Tang(w, h, c, lo)
    }

    /** Lấp tạm từ mép vào trong để có điểm xuất phát. */
    private fun lapTam(t: Tang) {
        val con = t.lo.copyOf(); var ds = con.indices.filter { con[it] }
        while (ds.isNotEmpty()) {
            val xong = ArrayList<Int>()
            for (k in ds) {
                val x = k % t.w; val y = k / t.w; var n = 0; var a = 0f; var b = 0f; var d = 0f
                for (j in -1..1) for (i in -1..1) { val xx = x + i; val yy = y + j; if (xx in 0 until t.w && yy in 0 until t.h) { val q = yy * t.w + xx; if (!con[q]) { a += t.c[q * 3]; b += t.c[q * 3 + 1]; d += t.c[q * 3 + 2]; n++ } } }
                if (n > 0) { t.c[k * 3] = a / n; t.c[k * 3 + 1] = b / n; t.c[k * 3 + 2] = d / n; xong += k }
            }
            if (xong.isEmpty()) return
            xong.forEach { con[it] = false }; ds = ds.filter { con[it] }
        }
    }

    /**
     * [chon] đánh dấu điểm cần xoá. Trả null khi vùng xoá quá lớn hoặc quanh đó không còn đủ ảnh để lấy mẫu.
     * [tien] nhận tiến độ 0..1; trả false để dừng giữa chừng.
     */
    fun xoaVat(px: IntArray, w: Int, h: Int, chon: BooleanArray, tien: (Float) -> Boolean = { true }): IntArray? {
        val lo = noi(chon, w, h, max(2, max(w, h) / 220))
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1; var n = 0
        for (i in lo.indices) if (lo[i]) { val x = i % w; val y = i / w; x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y); n++ }
        if (n == 0) return px.copyOf()
        if (n > px.size * .45) return null
        // Chỉ làm việc trên vùng quanh vật.
        val le = max(48, max(x1 - x0, y1 - y0)); val cx0 = max(0, x0 - le); val cy0 = max(0, y0 - le); val cx1 = min(w, x1 + le + 1); val cy1 = min(h, y1 + le + 1); val cw = cx1 - cx0; val ch = cy1 - cy0
        val goc = Tang(cw, ch, FloatArray(cw * ch * 3), BooleanArray(cw * ch))
        for (y in 0 until ch) for (x in 0 until cw) { val s = (y + cy0) * w + x + cx0; val k = y * cw + x; goc.lo[k] = lo[s]; goc.c[k * 3] = r(px[s]).toFloat(); goc.c[k * 3 + 1] = g(px[s]).toFloat(); goc.c[k * 3 + 2] = b(px[s]).toFloat() }
        val tang = ArrayList<Tang>().apply { add(goc) }
        while (min(tang.last().w, tang.last().h) > 40 && tang.last().lo.count { it } > 60) tang += nuaTang(tang.last())
        val rnd = java.util.Random(7); var nnf: IntArray? = null; var truoc: Tang? = null
        val tongViec = tang.sumOf { t -> t.lo.count { it }.toDouble() * lan(t) }; var da = 0.0
        for (muc in tang.indices.reversed()) {
            val t = tang[muc]
            // Mảnh nguồn hợp lệ: nằm trọn trong ảnh và không chạm vùng xoá.
            val hop = BooleanArray(t.w * t.h) { k -> val x = k % t.w; val y = k / t.w; x >= N && y >= N && x < t.w - N && y < t.h - N }
            for (k in t.lo.indices) if (t.lo[k]) { val x = k % t.w; val y = k / t.w; for (j in max(0, y - N)..min(t.h - 1, y + N)) for (i in max(0, x - N)..min(t.w - 1, x + N)) hop[j * t.w + i] = false }
            val nguon = hop.indices.filter { hop[it] }.toIntArray(); if (nguon.size < 40) return null
            // Tâm mảnh đích: mọi mảnh có chạm vùng xoá.
            val dich = BooleanArray(t.w * t.h); for (k in t.lo.indices) if (t.lo[k]) { val x = k % t.w; val y = k / t.w; for (j in max(0, y - N)..min(t.h - 1, y + N)) for (i in max(0, x - N)..min(t.w - 1, x + N)) dich[j * t.w + i] = true }
            val ds = dich.indices.filter { dich[it] }.toIntArray()
            val f = IntArray(t.w * t.h) { -1 }; val kc = FloatArray(t.w * t.h) { Float.MAX_VALUE }
            val cu = nnf; val tc = truoc
            if (cu == null || tc == null) { lapTam(t); for (k in ds) f[k] = nguon[rnd.nextInt(nguon.size)] }
            else {
                // Phóng bản đồ mảnh của tầng nhỏ lên, lấy màu khởi đầu từ đó.
                for (k in ds) { val x = k % t.w; val y = k / t.w; val q = min(tc.h - 1, y / 2) * tc.w + min(tc.w - 1, x / 2); val s = cu[q]
                    var m = -1; if (s >= 0) { val sx = (s % tc.w) * 2 + (x and 1); val sy = (s / tc.w) * 2 + (y and 1); if (sx in 0 until t.w && sy in 0 until t.h && hop[sy * t.w + sx]) m = sy * t.w + sx }
                    f[k] = if (m >= 0) m else nguon[rnd.nextInt(nguon.size)] }
                for (k in t.lo.indices) if (t.lo[k]) { val s = f[k]; for (z in 0..2) t.c[k * 3 + z] = t.c[s * 3 + z] }
            }
            fun cach(a: Int, s: Int, toiDa: Float): Float {
                val ax = a % t.w; val ay = a / t.w; val sx = s % t.w; val sy = s / t.w; var d = 0f; var dem = 0
                for (j in -N..N) { val yy = ay + j; if (yy < 0 || yy >= t.h) continue
                    for (i in -N..N) { val xx = ax + i; if (xx < 0 || xx >= t.w) continue
                        val p = (yy * t.w + xx) * 3; val q = ((sy + j) * t.w + sx + i) * 3
                        // Điểm có thật quanh mép đáng tin hơn điểm vừa lấp.
                        val he = if (t.lo[p / 3]) 1f else 2.2f
                        val u = t.c[p] - t.c[q]; val v = t.c[p + 1] - t.c[q + 1]; val z = t.c[p + 2] - t.c[q + 2]; d += he * (u * u + v * v + z * z); dem++ }
                    if (d > toiDa * 49f) return Float.MAX_VALUE }
                return d / max(1, dem)
            }
            val soLan = lan(t); val tim = if (t.w * t.h > 250_000) 1 else if (t.w * t.h > 60_000) 2 else 4
            repeat(soLan) { l ->
                for (k in ds) kc[k] = cach(k, f[k], Float.MAX_VALUE / 100)
                repeat(tim) { v ->
                    val xuoi = (v + l) % 2 == 0; val buoc = if (xuoi) 1 else -1
                    for (z in ds.indices) {
                        val k = if (xuoi) ds[z] else ds[ds.size - 1 - z]; val x = k % t.w
                        fun thu(s: Int) { if (s >= 0 && s < hop.size && hop[s] && s != f[k]) { val d = cach(k, s, kc[k]); if (d < kc[k]) { kc[k] = d; f[k] = s } } }
                        // Lan từ hàng xóm.
                        if (x - buoc in 0 until t.w) { val q = k - buoc; if (f[q] >= 0) thu(f[q] + buoc) }
                        val q = k - buoc * t.w; if (q in f.indices && f[q] >= 0) thu(f[q] + buoc * t.w)
                        // Tìm ngẫu nhiên, thu hẹp dần.
                        var R = if (tc == null || tim > 2) max(t.w, t.h) else 24
                        while (R >= 2) { val sx = f[k] % t.w + rnd.nextInt(2 * R + 1) - R; val sy = f[k] / t.w + rnd.nextInt(2 * R + 1) - R; if (sx in 0 until t.w && sy in 0 until t.h) thu(sy * t.w + sx); R /= 3 }
                    }
                }
                // Bỏ phiếu: mỗi điểm lấy trung bình có trọng số từ các mảnh phủ lên nó.
                val moi = FloatArray(t.c.size); val tl = FloatArray(t.lo.size); val cuoi = muc == 0 && l == soLan - 1
                for (k in ds) { val s = f[k]; val ax = k % t.w; val ay = k / t.w; val sx = s % t.w; val sy = s / t.w; val he = 1f / (1f + kc[k].pow(if (cuoi) 1.4f else 1f))
                    for (j in -N..N) for (i in -N..N) { val xx = ax + i; val yy = ay + j; if (xx < 0 || yy < 0 || xx >= t.w || yy >= t.h) continue; val p = yy * t.w + xx; if (!t.lo[p]) continue
                        val g = he * (if (cuoi) 1f / (1f + (i * i + j * j)) else 1f); val q = ((sy + j) * t.w + sx + i) * 3; moi[p * 3] += t.c[q] * g; moi[p * 3 + 1] += t.c[q + 1] * g; moi[p * 3 + 2] += t.c[q + 2] * g; tl[p] += g } }
                for (p in t.lo.indices) if (t.lo[p] && tl[p] > 0f) for (z in 0..2) t.c[p * 3 + z] = moi[p * 3 + z] / tl[p]
                da += t.lo.count { it }.toDouble(); if (!tien((da / tongViec).toFloat())) return null
            }
            nnf = f; truoc = t
        }
        hoaMep(goc)
        val ra = px.copyOf()
        for (y in 0 until ch) for (x in 0 until cw) { val k = y * cw + x; if (goc.lo[k]) ra[(y + cy0) * w + x + cx0] = mau(goc.c[k * 3], goc.c[k * 3 + 1], goc.c[k * 3 + 2]) }
        return ra
    }
    /** Hoà mép: chênh sáng ở đường viền được san dần vào trong để không còn thấy vệt viền. */
    private fun hoaMep(t: Tang) {
        val n = t.lo.count { it }; val u = FloatArray(t.c.size); val co = IntArray(t.lo.size); val R = 4
        var lop = t.lo.indices.filter { k -> t.lo[k] && lang(t, k) { !t.lo[it] } }
        for (k in lop) { val x = k % t.w; val y = k / t.w
            for (z in 0..2) { var a = 0f; var na = 0; var b = 0f; var nb = 0
                for (j in max(0, y - R)..min(t.h - 1, y + R)) for (i in max(0, x - R)..min(t.w - 1, x + R)) { val q = j * t.w + i; if (t.lo[q]) { b += t.c[q * 3 + z]; nb++ } else { a += t.c[q * 3 + z]; na++ } }
                u[k * 3 + z] = (a / max(1, na) - b / max(1, nb)).coerceIn(-26f, 26f) } }
        lop.forEach { co[it] = 1 }
        val giam = kotlin.math.exp(-1f / max(4f, sqrt(n.toFloat()) / 5f)); var l = 1
        while (lop.isNotEmpty()) {
            val sau = HashSet<Int>(); for (k in lop) lang(t, k) { if (t.lo[it] && co[it] == 0) sau += it; false }
            l++; for (k in sau) { var d = 0; val g = FloatArray(3); lang(t, k) { if (co[it] in 1 until l) { for (z in 0..2) g[z] += u[it * 3 + z]; d++ }; false }; for (z in 0..2) u[k * 3 + z] = g[z] / max(1, d) * giam }
            sau.forEach { co[it] = l }; lop = sau.toList()
        }
        val m = FloatArray(t.lo.size) { if (t.lo[it]) 1f else 0f }; val bk = max(2, min(12, sqrt(n.toFloat()).toInt() / 14)); val mm = mo(m, t.w, t.h, bk)
        for (z in 0..2) { val a = mo(FloatArray(t.lo.size) { u[it * 3 + z] }, t.w, t.h, bk); for (k in t.lo.indices) if (t.lo[k]) t.c[k * 3 + z] += a[k] / max(.05f, mm[k]) }
    }
    private inline fun lang(t: Tang, k: Int, f: (Int) -> Boolean): Boolean {
        val x = k % t.w; val y = k / t.w
        for (j in -1..1) for (i in -1..1) if ((i != 0 || j != 0) && x + i in 0 until t.w && y + j in 0 until t.h && f((y + j) * t.w + x + i)) return true
        return false
    }

    private fun lan(t: Tang) = if (t.w * t.h > 250_000) 1 else if (t.w * t.h > 60_000) 2 else 6

    /** Cỡ khung còn lại sau khi xoay [do] độ mà không lộ góc trống, giữ đúng tỉ lệ ảnh. */
    fun khungSauXoay(w: Int, h: Int, doGoc: Float): Pair<Int, Int> {
        val a = Math.toRadians(abs(doGoc).toDouble()); val s = Math.sin(a); val c = Math.cos(a)
        val k = min(w / (w * c + h * s), h / (w * s + h * c)); return (w * k).toInt().coerceAtLeast(1) to (h * k).toInt().coerceAtLeast(1)
    }

    private val DT = Regex("(?<!\\d)(?:\\+84|0)(?:[ .-]?\\d){8,10}(?!\\d)")
    private val MAIL = Regex("[\\w.+-]+@[\\w-]+\\.[\\w.-]+\\w")
    private val SO_DAI = Regex("(?<!\\d)(?:\\d[ -]?){9,19}(?!\\d)")
    /** Dòng chữ có số điện thoại, email, số thẻ, số tài khoản hoặc căn cước: nên che trước khi gửi ảnh đi. */
    fun nenChe(dong: String) = DT.containsMatchIn(dong) || laThu(dong) || SO_DAI.containsMatchIn(dong)
    /** Đọc chữ trong ảnh hay nhầm "@" thành chữ khác: có chữ "email" hay tên hộp thư thì vẫn coi là địa chỉ thư. */
    private val HOP_THU = Regex("(?i)\\b(e-?mail|thư điện tử)\\b.*\\.[a-z]{2,}|(gmail|yahoo|outlook|hotmail|icloud)\\.[a-z]{2,}")
    private fun laThu(dong: String) = MAIL.containsMatchIn(dong) || HOP_THU.containsMatchIn(dong)
    /** Chữ nào trong dòng cần che: cụm có số, hoặc chính địa chỉ thư. */
    fun manhChe(dong: String, tu: String) = tu.count(Char::isDigit) >= 2 || '@' in tu || laThu(dong) && Regex("\\S{3,}\\.[A-Za-z]{2,}").containsMatchIn(tu)
}
