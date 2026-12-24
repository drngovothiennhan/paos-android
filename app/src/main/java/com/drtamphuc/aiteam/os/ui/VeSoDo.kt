package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.brain.SoDo
import com.drtamphuc.aiteam.os.ngay.KhongGian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Vẽ hình của [SoDo] ra ảnh: cùng một ảnh cho màn hình, chia sẻ và lưu lại. Chữ luôn là màu chữ, màu chỉ nằm ở nét và khối. */
object VeSoDo {
    // Tám màu đã kiểm phân biệt được cho người mù màu, dùng theo đúng thứ tự.
    private val SANG = intArrayOf(0xFF257DE0.toInt(), 0xFFF47230.toInt(), 0xFF00B894.toInt(), 0xFFF2A600.toInt(), 0xFFEE7FAC.toInt(), 0xFF008A17.toInt(), 0xFF6A4CE2.toInt(), 0xFFEC4647.toInt())
    private val TOI = intArrayOf(0xFF338CED.toInt(), 0xFFE76624.toInt(), 0xFF00A888.toInt(), 0xFFD28E05.toInt(), 0xFFE24D8B.toInt(), 0xFF0AAC23.toInt(), 0xFF9887EF.toInt(), 0xFFEB6263.toInt())
    data class Mau(val nen: Int, val chu: Int, val phu: Int, val luoi: Int, val toi: Boolean) { val bang get() = if (toi) TOI else SANG; fun cua(i: Int) = bang.getOrElse(i) { phu } }

    private fun but(co: Float, mau: Int, dam: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = co; color = mau; typeface = if (dam) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT }
    private fun khoi(s: String, p: TextPaint, rong: Int, dong: Int = 3, giua: Boolean = false) = StaticLayout.Builder.obtain(s, 0, s.length, p, rong.coerceAtLeast(1)).setMaxLines(dong).setEllipsize(TextUtils.TruncateAt.END)
        .setAlignment(if (giua) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
    private fun Canvas.chu(l: StaticLayout, x: Float, y: Float) { save(); translate(x, y); l.draw(this); restore() }

    /** [m] là số điểm ảnh của một dp. */
    fun ve(h: SoDo.Hinh, rong: Int, m: Float, mau: Mau): Bitmap = when (h.kieu) {
        SoDo.Kieu.TU_DUY -> tuDuy(h, rong, m, mau)
        SoDo.Kieu.TRON -> tron(h, rong, m, mau)
        SoDo.Kieu.DUONG -> duong(h, rong, m, mau)
        SoDo.Kieu.COT -> cot(h, rong, m, mau)
    }
    private fun moi(rong: Int, cao: Float, mau: Mau) = Bitmap.createBitmap(rong, ceil(cao).toInt().coerceIn(1, 12000), Bitmap.Config.ARGB_8888).also { it.eraseColor(mau.nen) }
    private fun tieuDe(h: SoDo.Hinh, rong: Int, m: Float, mau: Mau) = khoi(h.ten, but(17 * m, mau.chu, true), (rong - 28 * m).toInt(), 2)

    /** Cột nằm ngang: tên dài tiếng Việt đọc được trọn, số đứng ngay cuối cột. */
    private fun cot(h: SoDo.Hinh, rong: Int, m: Float, mau: Mau): Bitmap {
        val t = tieuDe(h, rong, m, mau); val le = 14 * m; val pn = but(13.5f * m, mau.chu); val pg = but(13.5f * m, mau.chu, true)
        val cotTen = min(h.muc.maxOf { pn.measureText(it.ten) } + 2, rong * .36f)
        val ten = h.muc.map { khoi(it.ten, pn, cotTen.toInt(), 2) }
        val cao = ten.map { max(it.height.toFloat(), 18 * m) + 14 * m }
        val cotSo = h.muc.maxOf { pg.measureText(SoDo.hienSo(it.gia!!)) } + 8 * m
        val b = moi(rong, le * 2 + t.height + 14 * m + cao.sum(), mau); val c = Canvas(b); c.chu(t, le, le)
        val x0 = le + cotTen + 10 * m; val dai = rong - le - cotSo - x0
        val lon = h.muc.maxOf { max(it.gia!!, 0.0) }; val nho = h.muc.minOf { min(it.gia!!, 0.0) }; val bien = (lon - nho).takeIf { it > 0 } ?: 1.0
        val khong = x0 + (dai * (-nho / bien)).toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG); var y = le + t.height + 14 * m
        h.muc.forEachIndexed { i, n ->
            c.chu(ten[i], le, y + (cao[i] - ten[i].height) / 2)
            val g = n.gia!!; val x = khong + (dai * (g / bien)).toFloat(); val day = min(20 * m, cao[i] - 12 * m); val yy = y + (cao[i] - day) / 2
            p.color = mau.cua(0); p.style = Paint.Style.FILL
            // Đầu dữ liệu bo tròn, chân cột vuông tại vạch 0.
            c.save(); c.clipRect(min(khong, x), yy, max(khong, x), yy + day); val r = 4 * m
            if (g >= 0) c.drawRoundRect(khong - r * 2, yy, x, yy + day, r, r, p) else c.drawRoundRect(x, yy, khong + r * 2, yy + day, r, r, p); c.restore()
            c.drawText(SoDo.hienSo(g), max(x, khong) + 6 * m, y + cao[i] / 2 - (pg.ascent() + pg.descent()) / 2, pg)
            y += cao[i]
        }
        p.color = mau.luoi; p.strokeWidth = m; c.drawLine(khong, le + t.height + 12 * m, khong, y, p)
        return b
    }

    private fun duong(h: SoDo.Hinh, rong: Int, m: Float, mau: Mau): Bitmap {
        val t = tieuDe(h, rong, m, mau); val le = 14 * m; val nho = but(12 * m, mau.phu); val pg = but(13 * m, mau.chu, true)
        val gia = h.muc.map { it.gia!! }; val thap = min(0.0, gia.min()).let { if (gia.min() > 0 && gia.min() > gia.max() * .6) gia.min() - (gia.max() - gia.min()) * .5 else it }
        val moc = SoDo.moc(thap, gia.max()); val lo = moc.first(); val hi = moc.last(); val bien = (hi - lo).takeIf { it > 0 } ?: 1.0
        val cotSo = moc.maxOf { nho.measureText(SoDo.hienSo(it)) } + 8 * m
        val cao = 180 * m; val y0 = le + t.height + 26 * m; val x0 = le + cotSo; val dai = rong - le - x0 - 12 * m
        val b = moi(rong, y0 + cao + 34 * m, mau); val c = Canvas(b); c.chu(t, le, le)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun x(i: Int) = x0 + 8 * m + (dai - 8 * m) * i / (gia.size - 1)
        fun y(g: Double) = y0 + cao - (cao * ((g - lo) / bien)).toFloat()
        p.color = mau.luoi; p.strokeWidth = m
        for (g in moc) { c.drawLine(x0, y(g), rong - le, y(g), p); c.drawText(SoDo.hienSo(g), le, y(g) + 4 * m, nho) }
        p.color = mau.cua(0); p.strokeWidth = 2 * m; p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND
        c.drawPath(Path().apply { gia.forEachIndexed { i, g -> if (i == 0) moveTo(x(i), y(g)) else lineTo(x(i), y(g)) } }, p)
        val moiNhan = ceil(gia.size * (h.muc.maxOf { nho.measureText(it.ten) } + 10 * m) / dai).toInt().coerceAtLeast(1)
        val dinh = gia.indexOf(gia.max())
        gia.forEachIndexed { i, g ->
            p.style = Paint.Style.FILL; p.color = mau.nen; c.drawCircle(x(i), y(g), 6 * m, p); p.color = mau.cua(0); c.drawCircle(x(i), y(g), 4 * m, p)
            if (i % moiNhan == 0) { val s = h.muc[i].ten; val w = nho.measureText(s); c.drawText(s, (x(i) - w / 2).coerceIn(le, max(le, rong - le - w)), y0 + cao + 20 * m, nho) }
            if (i == dinh || i == gia.lastIndex || i == 0 || gia.size <= 6) { val s = SoDo.hienSo(g); val w = pg.measureText(s)
                // Đáy chữ V: đặt số bên dưới để không đè lên đường.
                val day = i in 1 until gia.lastIndex && gia[i - 1] > g && gia[i + 1] > g && y(g) + 24 * m < y0 + cao
                c.drawText(s, (x(i) - w / 2).coerceIn(x0, rong - le - w), y(g) + (if (day) 22 * m else -10 * m), pg) }
        }
        return b
    }

    private fun tron(h: SoDo.Hinh, rong: Int, m: Float, mau: Mau): Bitmap {
        val xep = h.muc.sortedByDescending { it.gia }; val ds = if (xep.size <= 8) xep else xep.take(7) + SoDo.Nut("Khác", xep.drop(7).sumOf { it.gia!! })
        val tong = ds.sumOf { it.gia!! }; val t = tieuDe(h, rong, m, mau); val le = 14 * m; val pn = but(13.5f * m, mau.chu); val pg = but(13.5f * m, mau.chu, true)
        val dk = min(rong * .4f, 170 * m); val xChu = le + dk + 18 * m; val rongChu = rong - le - xChu - 20 * m
        val so = ds.map { "${SoDo.hienSo(Math.round(it.gia!! * 1000 / tong) / 10.0)}%" }; val wSo = so.maxOf { pg.measureText(it) } + 8 * m
        val dong = ds.map { khoi(it.ten, pn, (rongChu - wSo).toInt(), 2) }; val caoChu = dong.sumOf { (it.height + 12 * m).toDouble() }.toFloat()
        val than = max(dk, caoChu); val y0 = le + t.height + 16 * m
        val b = moi(rong, y0 + than + le, mau); val c = Canvas(b); c.chu(t, le, le)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); val o = RectF(le, y0 + (than - dk) / 2, le + dk, y0 + (than + dk) / 2); var goc = -90f
        ds.forEachIndexed { i, n -> val g = (n.gia!! / tong * 360).toFloat(); p.style = Paint.Style.FILL; p.color = mau.cua(i); c.drawArc(o, goc, g, true, p); p.style = Paint.Style.STROKE; p.color = mau.nen; p.strokeWidth = 2 * m; if (ds.size > 1) c.drawArc(o, goc, g, true, p); goc += g }
        p.style = Paint.Style.FILL; p.color = mau.nen; c.drawCircle(o.centerX(), o.centerY(), dk * .27f, p)
        var y = y0 + (than - caoChu) / 2
        ds.forEachIndexed { i, _ -> val cao = dong[i].height + 12 * m; p.color = mau.cua(i); c.drawRoundRect(xChu, y + cao / 2 - 5 * m, xChu + 10 * m, y + cao / 2 + 5 * m, 3 * m, 3 * m, p)
            c.chu(dong[i], xChu + 18 * m, y + 6 * m); c.drawText(so[i], rong - le - pg.measureText(so[i]), y + cao / 2 - (pg.ascent() + pg.descent()) / 2, pg); y += cao }
        return b
    }

    /** Chủ đề ở trên, nhánh xếp dọc, ý con lùi vào: vừa bề ngang điện thoại, không phải cuộn ngang hay phóng to. */
    private fun tuDuy(h: SoDo.Hinh, rong: Int, m: Float, mau: Mau): Bitmap {
        class O(val l: StaticLayout, val sau: Int, val nhanh: Int, val cha: Int) { var y = 0f; val cao get() = l.height + (if (sau == 1) 16 else 10) * m }
        val le = 14 * m; val lui = 22 * m; val pg = but(17 * m, 0xFFFFFFFF.toInt(), true); val p1 = but(14.5f * m, mau.chu, true); val p2 = but(13.5f * m, mau.chu)
        val hai = rong >= 640 * m && h.muc.size >= 4; val rongCot = if (hai) (rong - le * 3) / 2 else rong - le * 2
        val goc = khoi(h.ten, pg, (rong - le * 2 - 32 * m).toInt(), 2, true); val rongGoc = (0 until goc.lineCount).maxOf { goc.getLineWidth(it) } + 32 * m; val caoGoc = goc.height + 20 * m
        fun gom(n: SoDo.Nut, sau: Int, nh: Int, cha: Int, ra: ArrayList<O>) { if (ra.size > 160) return; val k = ra.size; ra.add(O(khoi(n.ten, if (sau == 1) p1 else p2, (rongCot - lui * sau - 24 * m).toInt(), 3), sau, nh, cha)); if (sau < 5) n.con.forEach { gom(it, sau + 1, nh, k, ra) } }
        val cots = List(if (hai) 2 else 1) { ArrayList<O>() }
        val y0 = le + caoGoc + 14 * m; val day = FloatArray(cots.size) { y0 }
        h.muc.forEachIndexed { i, n -> val k = if (hai && day[1] < day[0]) 1 else 0; val ds = cots[k]; val tu = ds.size; gom(n, 1, i, -1, ds); for (j in tu until ds.size) { ds[j].y = day[k]; day[k] += ds[j].cao + (if (ds[j].sau == 1) 6 else 3) * m }; day[k] += 8 * m }
        val b = moi(rong, day.max() + le - 6 * m, mau); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val xg = rong / 2f; val duoiGoc = le + caoGoc
        cots.forEachIndexed { k, ds -> val x0 = le + k * (rongCot + le)
            val cuoi = ds.lastOrNull { it.sau == 1 } ?: return@forEachIndexed
            p.style = Paint.Style.STROKE; p.strokeWidth = 2 * m; p.color = mau.luoi
            val xt = x0 + 7 * m; c.drawPath(Path().apply { moveTo(xg, duoiGoc); lineTo(xg, duoiGoc + 6 * m); lineTo(xt, duoiGoc + 6 * m); lineTo(xt, cuoi.y + cuoi.cao / 2) }, p)
            ds.forEach { o -> p.style = Paint.Style.STROKE; p.strokeWidth = 2 * m
                val x = x0 + lui * o.sau; val yg = o.y + o.cao / 2
                if (o.sau == 1) { p.color = mau.luoi; c.drawLine(xt, yg, x, yg, p) } else { p.color = mau.cua(o.nhanh); p.alpha = 150; val cha = ds[o.cha]; val xc = x0 + lui * cha.sau + 9 * m; c.drawPath(Path().apply { moveTo(xc, cha.y + cha.cao); lineTo(xc, yg - 6 * m); quadTo(xc, yg, xc + 6 * m, yg); lineTo(x, yg) }, p); p.alpha = 255 }
                if (o.sau == 1) { val r = RectF(x, o.y, x + (0 until o.l.lineCount).maxOf { o.l.getLineWidth(it) } + 28 * m, o.y + o.cao); p.style = Paint.Style.FILL; p.color = mau.cua(o.nhanh); p.alpha = 36; c.drawRoundRect(r, 10 * m, 10 * m, p); p.alpha = 255; c.drawRoundRect(r.left, r.top + 5 * m, r.left + 4 * m, r.bottom - 5 * m, 2 * m, 2 * m, p); c.chu(o.l, x + 14 * m, o.y + 8 * m) }
                else c.chu(o.l, x + 6 * m, o.y + 5 * m)
            }
        }
        p.style = Paint.Style.FILL; p.color = 0xFF2370CD.toInt(); c.drawRoundRect(xg - rongGoc / 2, le, xg + rongGoc / 2, duoiGoc, 14 * m, 14 * m, p)
        c.chu(goc, xg - (rong - le * 2 - 32 * m) / 2, le + 10 * m)
        return b
    }

    /** Ảnh để chia sẻ hoặc lưu: nền sáng, khổ 1080. */
    fun anh(c: Context, h: SoDo.Hinh): File {
        val d = File(c.cacheDir, "van-phong").apply { mkdirs() }; val f = File(d, "PAOS-" + KhongGian.gon(h.ten).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).ifBlank { "so-do" } + ".png")
        val b = ve(h, 1080, 3f, Mau(0xFFFFFFFF.toInt(), 0xFF1A1A1A.toInt(), 0xFF666666.toInt(), 0xFFD9D9D9.toInt(), false)); f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; b.recycle(); return f
    }
}

/** Hình trong hội thoại, kèm hai việc hay làm nhất: gửi đi và giữ lại. */
@Composable
internal fun HinhSoDo(h: SoDo.Hinh) {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val cs = MaterialTheme.colorScheme; val m = LocalDensity.current.density
    val mau = VeSoDo.Mau(cs.surface.toArgb(), cs.onSurface.toArgb(), cs.onSurfaceVariant.toArgb(), cs.outlineVariant.toArgb(), cs.surface.luminance() < .4f)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val rong = constraints.maxWidth.coerceIn(200, 2400)
            val anh = remember(h, rong, mau) { VeSoDo.ve(h, rong, m, mau).asImageBitmap() }
            Image(anh, SoDo.moTa(h), Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
        Row {
            TextButton({ scope.launch { runCatching { val f = withContext(Dispatchers.IO) { VeSoDo.anh(c, h) }
                c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uriTep(c, f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Chia sẻ hình")) }.onFailure { Toast.makeText(c, "Chưa chia sẻ được hình này.", Toast.LENGTH_SHORT).show() } } }) { Text("Chia sẻ hình") }
            TextButton({ scope.launch { val ok = withContext(Dispatchers.IO) { runCatching { val f = VeSoDo.anh(c, h); KhongGian.chepAnh(c, android.net.Uri.fromFile(f), f.name)?.also { id -> KhongGian.suaMuc(c, id) { it.copy(chu = SoDo.moTa(h), daDoc = true, app = "PAOS", the = com.drtamphuc.aiteam.os.ngay.TheNho(h.ten, SoDo.moTa(h).take(300), "Học tập")) } } }.getOrNull() }
                Toast.makeText(c, if (ok == null) "Chưa lưu được." else "Đã lưu vào Ký Ức", Toast.LENGTH_SHORT).show() } }) { Text("Lưu lại") }
        }
    }
}
