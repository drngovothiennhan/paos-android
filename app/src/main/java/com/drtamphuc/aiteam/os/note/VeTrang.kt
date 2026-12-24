package com.drtamphuc.aiteam.os.note

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.hypot

/** Vẽ một trang bằng đúng một bộ lệnh cho màn hình, ảnh thu nhỏ và khi xuất PDF. Canvas đã được đặt tỉ lệ sẵn theo đơn vị trang. */
object VeTrang {
    private fun but() = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    // Ảnh thu nhỏ vẽ ở luồng nền cùng lúc với màn hình, nên mỗi luồng có cọ và bố cục chữ riêng.
    private val cNet = object : ThreadLocal<Paint>() { override fun initialValue() = but() }
    private val cGiay = object : ThreadLocal<Paint>() { override fun initialValue() = but() }
    private val pNet get() = cNet.get()!!
    private val pGiay get() = cGiay.get()!!
    private val cChu = object : ThreadLocal<LinkedHashMap<HopChu, StaticLayout>>() { override fun initialValue() = object : LinkedHashMap<HopChu, StaticLayout>(16, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<HopChu, StaticLayout>?) = size > 60 } }
    private class Duong(val p: Path, val tron: Boolean, val cham: FloatArray = FloatArray(0))

    /** Nét đều dùng đường giữa; nét đậm nhạt dựng thành đường viền kín một lần rồi giữ lại. */
    private fun duong(n: Net): Duong = (n.nho as? Duong) ?: dung(n).also { n.nho = it }
    private fun dung(n: Net): Duong {
        val p = Path(); val deu = n.but == But.BI || n.but.sang
        if (n.so == 0) return Duong(p, true)
        if (deu) {
            p.moveTo(n.d[0], n.d[1])
            for (i in 1 until n.so) { val a = n.p(i - 1); val b = n.p(i); if (i < n.so - 1 && n.so > 5) p.quadTo(a.x, a.y, (a.x + b.x) / 2, (a.y + b.y) / 2) else p.lineTo(b.x, b.y) }
            if (n.so == 2 && n.p(0) == n.p(1)) p.lineTo(n.d[0] + 0.1f, n.d[1])
            return Duong(p, false)
        }
        val tr = FloatArray(n.so * 2); val ph = FloatArray(n.so * 2)
        for (i in 0 until n.so) {
            val a = n.p(maxOf(0, i - 1)); val b = n.p(minOf(n.so - 1, i + 1)); val l = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(1e-3f); val h = HinhHoc.beDay(n, i) / 2; val q = n.p(i)
            val nx = -(b.y - a.y) / l * h; val ny = (b.x - a.x) / l * h; tr[i * 2] = q.x + nx; tr[i * 2 + 1] = q.y + ny; ph[i * 2] = q.x - nx; ph[i * 2 + 1] = q.y - ny
        }
        p.fillType = Path.FillType.WINDING; p.moveTo(tr[0], tr[1])
        for (i in 1 until n.so) p.lineTo(tr[i * 2], tr[i * 2 + 1]); for (i in n.so - 1 downTo 0) p.lineTo(ph[i * 2], ph[i * 2 + 1]); p.close()
        // Khớp tròn ở chỗ gập gấp và hai đầu nét, khỏi hở hoặc nhọn.
        // Vẽ riêng từng chấm: gộp vào đường viền thì hai chiều quay ngược nhau khoét lỗ ở đầu nét.
        val cham = ArrayList<Float>()
        for (i in 0 until n.so) { val dau = i == 0 || i == n.so - 1; val gap = !dau && run { val u = n.p(i) - n.p(i - 1); val v = n.p(i + 1) - n.p(i); u.x * v.x + u.y * v.y < 0.6f * u.getDistance() * v.getDistance() }; if (dau || gap) { cham += n.p(i).x; cham += n.p(i).y; cham += HinhHoc.beDay(n, i) / 2 } }
        return Duong(p, true, cham.toFloatArray())
    }
    fun net(c: Canvas, n: Net, mo: Float = 1f) {
        val d = duong(n); pNet.color = n.mau; pNet.alpha = (n.but.dam * mo * 255).toInt(); pNet.style = if (d.tron) Paint.Style.FILL else Paint.Style.STROKE; pNet.strokeWidth = n.day
        pNet.strokeCap = if (n.but == But.DANH_DAU) Paint.Cap.BUTT else Paint.Cap.ROUND; c.drawPath(d.p, pNet)
        for (i in d.cham.indices step 3) c.drawCircle(d.cham[i], d.cham[i + 1], d.cham[i + 2], pNet)
    }

    private val DONG = Regex("^(#{1,4}) +|^( *)[-*] \\[( |x|X)] |^( *)[-*] ")
    private val KIEU = Regex("\\*\\*(.+?)\\*\\*|<u>(.+?)</u>|==(.+?)==|(?<![*\\w])\\*([^*\\n]+?)\\*(?![*\\w])")
    /** Dấu định dạng trong chữ gõ đổi thành kiểu chữ khi hiển thị; chữ gốc giữ nguyên để đồng bộ. */
    fun dinhDang(chu: String, co: Float): CharSequence {
        if (chu.none { it in "#*<=-|" }) return chu
        val b = android.text.SpannableStringBuilder(); val f = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        chu.split('\n').forEachIndexed { i, goc ->
            if (i > 0) b.append('\n'); val dau = b.length
            // Bảng trong ghi chú của trợ lý: hàng gạch thành đường kẻ, các cột cách nhau bằng vạch.
            val t = goc.trim(); val bang = t.length > 2 && t.startsWith("|") && t.endsWith("|")
            if (bang && t.all { it in "|-: " }) { b.append("────────"); return@forEachIndexed }
            var dong = if (bang) t.trim('|').split('|').joinToString("  │  ") { it.trim() } else goc; val m = DONG.find(dong)
            if (m != null) { dong = dong.substring(m.range.last + 1); if (m.groupValues[1].isEmpty()) b.append((m.groupValues[2] + m.groupValues[4]).replace(" ", "\u2003") + (if (m.groupValues[3].isEmpty()) "•  " else if (m.groupValues[3] == " ") "☐  " else "☑  ")) }
            var k = 0; KIEU.findAll(dong).forEach { r -> b.append(dong, k, r.range.first); val a = b.length; val (d, g, n, x) = r.destructured; b.append(d + g + n + x); val s: Any = if (d.isNotEmpty()) android.text.style.StyleSpan(Typeface.BOLD) else if (g.isNotEmpty()) android.text.style.UnderlineSpan() else if (n.isNotEmpty()) android.text.style.BackgroundColorSpan(0x80FFE082.toInt()) else android.text.style.StyleSpan(Typeface.ITALIC); b.setSpan(s, a, b.length, f); k = r.range.last + 1 }; b.append(dong, k, dong.length)
            if (m != null && m.groupValues[1].isNotEmpty()) { b.setSpan(android.text.style.StyleSpan(Typeface.BOLD), dau, b.length, f); b.setSpan(android.text.style.RelativeSizeSpan(when (m.groupValues[1].length) { 1 -> 1.5f; 2 -> 1.3f; else -> 1.12f }), dau, b.length, f) }
            if (m != null && m.groupValues[3].equals("x", true)) b.setSpan(android.text.style.StrikethroughSpan(), dau + 3, b.length, f)
        }
        return b
    }
    /** Chạm vào ô đánh dấu ở đầu dòng: trả chữ đã đổi trạng thái, hoặc null nếu không trúng ô nào. */
    fun chamO(h: HopChu, x: Float, y: Float): String? {
        if (x - h.x > h.co * 1.7f) return null; val l = boChu(h); val d = l.getLineForVertical((y - h.y).toInt()); if (d > 0 && l.text[l.getLineStart(d) - 1] != '\n') return null
        val i = l.text.subSequence(0, l.getLineStart(d)).count { it == '\n' }; val ds = h.chu.split('\n').toMutableList(); val m = Regex("^( *[-*] \\[)( |x|X)(].*)$").find(ds[i]) ?: return null
        ds[i] = m.groupValues[1] + (if (m.groupValues[2] == " ") "x" else " ") + m.groupValues[3]; return ds.joinToString("\n")
    }
    /** Khoá theo nội dung, bỏ vị trí: dời hộp chữ không phải dàn lại chữ. */
    fun boChu(h: HopChu): StaticLayout = cChu.get()!!.getOrPut(h.copy(id = "", x = 0f, y = 0f, cao = 0f, nen = 0)) { danChu(h) }
    private fun danChu(h: HopChu): StaticLayout {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = h.mau; textSize = h.co; isUnderlineText = h.gach; typeface = Typeface.create(Typeface.DEFAULT, (if (h.dam) Typeface.BOLD else 0) or (if (h.nghieng) Typeface.ITALIC else 0)) }
        val t = dinhDang(h.chu, h.co).let { x -> if (h.hang > 0f && x.isNotEmpty()) android.text.SpannableStringBuilder(x).apply { setSpan(HangKe(h.hang.toInt(), hoChan(h)), 0, length, android.text.Spanned.SPAN_INCLUSIVE_INCLUSIVE) } else x }
        return StaticLayout.Builder.obtain(t, 0, t.length, p, h.w.toInt().coerceAtLeast(20)).setLineSpacing(0f, if (h.hang > 0f) 1f else 1.25f).setAlignment(when (h.canh) { 1 -> Layout.Alignment.ALIGN_CENTER; 2 -> Layout.Alignment.ALIGN_OPPOSITE; else -> Layout.Alignment.ALIGN_NORMAL }).setIncludePad(false).build()
    }
    fun caoChu(h: HopChu) = if (h.hang > 0f) boChu(h).lineCount * h.hang else boChu(h).height.toFloat().coerceAtLeast(h.co * 1.3f)
    /** Chân chữ cách dòng kẻ chừng này, như viết tay trên vở. */
    fun hoChan(h: HopChu) = Math.round(h.co * 0.14f)
    /** Mọi hàng cao đúng bằng khoảng cách dòng kẻ, chân chữ luôn cùng một chỗ. */
    private class HangKe(val hang: Int, val duoi: Int) : android.text.style.LineHeightSpan {
        override fun chooseHeight(t: CharSequence, a: Int, b: Int, v: Int, cao: Int, fm: Paint.FontMetricsInt) { fm.descent = duoi; fm.ascent = duoi - hang; fm.top = fm.ascent; fm.bottom = fm.descent }
    }
    private fun chu(c: Canvas, h: HopChu) {
        if (h.nen != 0) { pGiay.style = Paint.Style.FILL; pGiay.color = h.nen; c.drawRoundRect(RectF(h.x - 8, h.y - 6, h.x + h.w + 8, h.y + h.cao + 6), 10f, 10f, pGiay) }
        c.save(); c.translate(h.x, h.y); boChu(h).draw(c); c.restore()
    }

    private fun giay(c: Canvas, t: Trang) {
        pGiay.style = Paint.Style.FILL; pGiay.color = t.nen; c.drawRect(0f, 0f, RONG, t.cao, pGiay)
        val toi = android.graphics.Color.luminance(t.nen) < 0.4f; pGiay.color = if (toi) 0x40FFFFFF else 0x33506A80; pGiay.strokeWidth = 1.4f; pGiay.style = Paint.Style.STROKE
        fun ng(y: Float, a: Float = 0f, b: Float = RONG) = c.drawLine(a, y, b, y, pGiay)
        fun do_(x: Float, a: Float = 0f, b: Float = t.cao) = c.drawLine(x, a, x, b, pGiay)
        fun hang(b: Float, tu: Float = b * 2, a: Float = 0f, e: Float = RONG, den: Float = t.cao) { var y = tu; while (y < den) { ng(y, a, e); y += b } }
        fun chuNho(s: String, x: Float, y: Float) { pGiay.style = Paint.Style.FILL; pGiay.textSize = 24f; val m = pGiay.alpha; pGiay.alpha = 150; c.drawText(s, x, y, pGiay); pGiay.alpha = m; pGiay.style = Paint.Style.STROKE }
        when (t.giay) {
            MauGiay.TRON -> {}
            MauGiay.KE, MauGiay.KE_RONG -> hang(t.ke()!!.first)
            MauGiay.O_LY -> { var y = 0f; while (y < t.cao) { pGiay.strokeWidth = if ((y / 16f).toInt() % 5 == 0) 2f else 0.7f; ng(y); y += 16f }; var x = 0f; while (x < RONG) { pGiay.strokeWidth = if ((x / 16f).toInt() % 5 == 0) 2f else 0.7f; do_(x); x += 16f } }
            MauGiay.O_VUONG, MauGiay.O_NHO -> { val b = if (t.giay == MauGiay.O_NHO) 25f else 50f; hang(b, b); var x = b; while (x < RONG) { do_(x); x += b } }
            MauGiay.CHAM -> { pGiay.style = Paint.Style.FILL; var y = 40f; while (y < t.cao) { var x = 40f; while (x < RONG) { c.drawCircle(x, y, 2.2f, pGiay); x += 40f }; y += 40f } }
            MauGiay.CORNELL -> { hang(t.dong, 128f + t.dong, den = t.cao - 260); pGiay.strokeWidth = 3f; ng(128f); do_(290f, 128f, t.cao - 260); ng(t.cao - 260); chuNho("Chủ đề", 40f, 60f); chuNho("Từ khoá", 40f, 166f); chuNho("Ghi chú", 320f, 166f); chuNho("Tóm tắt", 40f, t.cao - 220) }
            MauGiay.HAI_COT -> { hang(t.dong); pGiay.strokeWidth = 3f; do_(RONG / 2) }
            MauGiay.VIEC -> { var y = 130f; while (y < t.cao - 30) { c.drawRoundRect(RectF(50f, y - 34, 80f, y - 4), 6f, 6f, pGiay); ng(y + 8, 100f, RONG - 50); y += 60f }; chuNho("Việc cần làm", 50f, 60f) }
            MauGiay.NGAY -> { chuNho("Ngày", 50f, 60f); ng(80f, 50f, RONG - 50); for (h in 6..22) { val y = 130f + (h - 6) * 74f; if (y < t.cao - 20) { chuNho("$h:00", 50f, y + 8); ng(y, 140f, RONG - 50) } } }
            MauGiay.TUAN -> listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ nhật").forEachIndexed { i, s -> val y = 60f + i * (CAO - 100) / 7; ng(y, 50f, RONG - 50); chuNho(s, 50f, y + 34) }
            MauGiay.NHAC -> { var y = 110f; while (y + 60 < t.cao) { repeat(5) { ng(y + it * 15f, 50f, RONG - 50) }; y += 150f } }
            MauGiay.HOP -> { chuNho("Cuộc họp", 50f, 60f); chuNho("Ngày", 600f, 60f); ng(80f, 50f, RONG - 50); chuNho("Người dự", 50f, 120f); ng(200f, 50f, RONG - 50); chuNho("Nội dung", 50f, 236f); hang(t.dong, 242f + t.dong, 50f, RONG - 50, t.cao * 0.7f); chuNho("Việc phải làm", 50f, t.cao * 0.7f + 50); hang(t.dong, t.cao * 0.7f + 62f + t.dong, 50f, RONG - 50, t.cao - 30) }
        }
    }

    /** [toiGiay]: đang nghe lại, nét viết sau giây đó vẽ mờ. [boQua]: vật đang được sửa ở lớp trên. */
    fun trang(c: Canvas, t: Trang, nenPdf: Bitmap?, anh: (String) -> Bitmap?, boQua: String? = null, toiGiay: Float = -1f, tepNghe: String = "") {
        if (t.pdf >= 0) { pGiay.style = Paint.Style.FILL; pGiay.color = TRANG_NEN; c.drawRect(0f, 0f, RONG, t.cao, pGiay) } else giay(c, t)
        pGiay.isFilterBitmap = true; pGiay.style = Paint.Style.FILL; pGiay.color = TRANG_NEN
        (nenPdf ?: t.anhNen.takeIf { it.isNotEmpty() }?.let(anh))?.let { c.drawBitmap(it, null, RectF(0f, 0f, RONG, t.cao), pGiay) }
        for (v in t.vat) {
            if (v.id == boQua) continue
            when (v) {
                is Net -> net(c, v, if (toiGiay >= 0 && v.ghi == tepNghe && v.giay > toiGiay) 0.18f else 1f)
                is HopChu -> chu(c, v)
                is Hinh -> if (v.loai == "am") {
                    pGiay.color = 0xFFDCEBE5.toInt(); c.drawRoundRect(RectF(v.x, v.y, v.x + v.w, v.y + v.h), v.h / 2, v.h / 2, pGiay); pGiay.color = 0xFF14532D.toInt()
                    val m = v.h * 0.28f; c.drawPath(Path().apply { moveTo(v.x + v.h * 0.4f, v.y + v.h / 2 - m); lineTo(v.x + v.h * 0.4f + m * 1.7f, v.y + v.h / 2); lineTo(v.x + v.h * 0.4f, v.y + v.h / 2 + m); close() }, pGiay)
                    pGiay.textSize = v.h * 0.42f; c.save(); c.clipRect(v.x + v.h, v.y, v.x + v.w - 14, v.y + v.h); c.drawText(v.ten.ifBlank { "Ghi âm" }, v.x + v.h * 1.1f, v.y + v.h * 0.64f, pGiay); c.restore()
                } else anh(v.tep)?.let { b -> pGiay.color = TRANG_NEN; c.save(); c.rotate(v.goc * 57.29578f, v.x + v.w / 2, v.y + v.h / 2); c.drawBitmap(b, null, RectF(v.x, v.y, v.x + v.w, v.y + v.h), pGiay); c.restore() }
            }
        }
    }
    fun anhNho(t: Trang, rong: Int, nenPdf: Bitmap?, anh: (String) -> Bitmap?): Bitmap {
        val k = rong / RONG; val b = Bitmap.createBitmap(rong, (minOf(t.cao, CAO * 1.2f) * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888); val c = Canvas(b); c.scale(k, k); trang(c, t, nenPdf, anh); return b
    }
}
