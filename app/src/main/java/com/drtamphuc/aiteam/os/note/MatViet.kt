@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.drtamphuc.aiteam.os.note

import android.graphics.Bitmap
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import com.drtamphuc.aiteam.os.ui.ButVe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

/** Khung nhìn: phóng, cuộn dọc hoặc ngang qua các trang. Đơn vị điểm ảnh. */
@Stable
class KhungNhin {
    var phong by mutableFloatStateOf(1f); var x by mutableFloatStateOf(0f); var y by mutableFloatStateOf(0f)
    var rong by mutableIntStateOf(0); var cao by mutableIntStateOf(0); var ngang by mutableStateOf(false)
    /** Trang giấy không rộng quá trên máy tính bảng nằm ngang. */
    val vua get() = (if (ngang) min(rong / RONG, cao / CAO) else rong / RONG)
    val k get() = vua * phong
    val ho get() = 14f * k.coerceAtLeast(0.6f)
    fun goc(ds: List<Trang>, i: Int): Offset {
        var d = 0f; for (j in 0 until i) d += (if (ngang) RONG * k else ds[j].cao * k) + ho
        return if (ngang) Offset(d - x + max(0f, (rong - RONG * k) / 2) * (if (ds.size == 1) 1 else 0), -y + max(0f, (cao - ds[i].cao * k) / 2)) else Offset(-x + max(0f, (rong - RONG * k) / 2), d - y)
    }
    fun trangTai(ds: List<Trang>, p: Offset): Int {
        var gan = 0; var xa = Float.MAX_VALUE
        for (i in ds.indices) { val g = goc(ds, i); val a = if (ngang) p.x - g.x else p.y - g.y; val l = if (ngang) RONG * k else ds[i].cao * k; val d = if (a < 0) -a else if (a > l) a - l else 0f; if (d < xa) { xa = d; gan = i } }
        return gan
    }
    fun trangGiua(ds: List<Trang>) = if (ds.isEmpty()) 0 else trangTai(ds, Offset(rong / 2f, cao * 0.35f))
    fun kep(ds: List<Trang>) {
        if (rong == 0 || ds.isEmpty()) return; phong = phong.coerceIn(0.5f, 6f)
        val tong = ds.indices.sumOf { ((if (ngang) RONG else ds[it].cao) * k + ho).toDouble() }.toFloat() - ho
        if (ngang) { x = x.coerceIn(0f, max(0f, tong - rong)); y = y.coerceIn(0f, max(0f, (ds.maxOf { it.cao }) * k - cao)) }
        else { x = x.coerceIn(0f, max(0f, RONG * k - rong)); y = y.coerceIn(0f, max(0f, tong + ho * 6 - cao)) }
    }
    fun phongQuanh(ds: List<Trang>, ti: Float, p: Offset) { val cu = phong; phong = (phong * ti).coerceIn(0.5f, 6f); val t = phong / cu; x = (x + p.x) * t - p.x; y = (y + p.y) * t - p.y; kep(ds) }
    // ── Trượt theo đà: mặt giấy và ô đang gõ dùng chung, chạm tay vào là dừng ──
    private var troi: Job? = null
    fun dung() { troi?.cancel(); troi = null }
    fun keo(ds: List<Trang>, d: Offset) { x -= d.x; y -= d.y; kep(ds) }
    /** Thả tay với vận tốc [vx], [vy] (điểm ảnh mỗi giây): trượt chậm dần như danh sách của Android, tới mép thì dừng. */
    fun tha(sc: kotlinx.coroutines.CoroutineScope, ds: List<Trang>, vx: Float, vy: Float, den: androidx.compose.ui.unit.Density) {
        dung(); val nguong = 50f * den.density
        if (kotlin.math.abs(vx) < nguong && kotlin.math.abs(vy) < nguong) return
        troi = sc.launch {
            val giam = androidx.compose.animation.splineBasedDecay<Float>(den)
            fun truc(v: Float, doc: () -> Float, dat: (Float) -> Unit) { if (kotlin.math.abs(v) >= nguong) launch { var cu = 0f
                AnimationState(0f, -v).animateDecay(giam) { val b = value - cu; cu = value; val truoc = doc(); dat(truoc + b); kep(ds); if (b != 0f && doc() == truoc) cancelAnimation() } } }
            truc(vx, { x }, { x = it }); truc(vy, { y }, { y = it })
        }
    }
    fun denTrang(ds: List<Trang>, i: Int) { if (i !in ds.indices) return; val g = goc(ds, i); if (ngang) x += g.x else y += g.y; kep(ds) }
}

/** Đo đà của ngón tay. Cộng dồn quãng đi nên vẫn đúng khi vật dưới tay cũng đang chạy theo; dừng tay rồi mới nhấc thì không còn đà. */
internal class DoDa {
    private val v = VelocityTracker(); private var tong = Offset.Zero; private var cuoi = 0L; private var nhac = 0L
    fun them(c: PointerInputChange, d: Offset) { if (!c.pressed) { nhac = c.uptimeMillis; return }; tong += d; if (d != Offset.Zero) cuoi = c.uptimeMillis; v.addPosition(c.uptimeMillis, tong) }
    fun van(): androidx.compose.ui.unit.Velocity = if (nhac - cuoi > 70) androidx.compose.ui.unit.Velocity.Zero else v.calculateVelocity()
}

/**
 * Vuốt trên ô đang gõ vẫn cuộn trang. Ô gõ nằm trên mặt giấy nên nhận hết cú chạm; ở đây giành lại khi tay đã đi xa mà chưa giữ lâu.
 * Chạm để đặt con trỏ, giữ lâu để chọn chữ và chuột kéo chọn vẫn thuộc về ô gõ. [cho]: góc trên trái của ô trên khung nhìn.
 */
fun Modifier.vuotQuaO(kn: KhungNhin, sc: kotlinx.coroutines.CoroutineScope, ds: () -> List<Trang>, cho: () -> Offset): Modifier = pointerInput(kn) {
    awaitEachGesture {
        val x = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); kn.dung()
        if (x.type == androidx.compose.ui.input.pointer.PointerType.Mouse) return@awaitEachGesture
        val da = DoDa(); var tong = Offset.Zero; var cuon = false; var phong = false
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial); val a = e.changes.filter { it.pressed }
            if (a.size >= 2) {
                phong = true; val g = cho(); val c0 = (a[0].previousPosition + a[1].previousPosition) / 2f; val c1 = (a[0].position + a[1].position) / 2f
                val d0 = (a[0].previousPosition - a[1].previousPosition).getDistance(); val d1 = (a[0].position - a[1].position).getDistance()
                if (d0 > 1f) kn.phongQuanh(ds(), d1 / d0, c1 + g); kn.keo(ds(), c1 - c0); e.changes.forEach { it.consume() }; continue
            }
            if (phong) { e.changes.forEach { it.consume() }; if (a.isEmpty()) break; continue }
            val c = e.changes.firstOrNull { it.id == x.id } ?: break; val d = c.position - c.previousPosition; tong += d; da.them(c, d)
            if (!cuon) { if (!c.pressed) break; if (tong.getDistance() > viewConfiguration.touchSlop) { if (c.uptimeMillis - x.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) break; cuon = true } }
            if (cuon) { kn.keo(ds(), d); c.consume(); if (!c.pressed) { val t = da.van(); kn.tha(sc, ds(), t.x, t.y, this@pointerInput); break } }
        }
    }
}

/** Kho ảnh nền PDF và ảnh chèn, đọc ngoài luồng vẽ. */
@Stable
class KhoAnh(val pdf: (suspend (Int, Int) -> Bitmap?)?, val anh: suspend (String) -> Bitmap?) {
    val a = mutableStateMapOf<String, Bitmap>(); private val dang = HashSet<String>()
    fun lay(khoa: String, sc: kotlinx.coroutines.CoroutineScope, f: suspend () -> Bitmap?): Bitmap? { a[khoa]?.let { return it }; if (dang.add(khoa)) sc.launch { withContext(Dispatchers.IO) { runCatching { f() }.getOrNull() }?.let { if (a.size > 24) a.keys.firstOrNull { k -> k != khoa }?.let { k -> a.remove(k); dang.remove(k) }; a[khoa] = it } ?: dang.remove(khoa) }; return null }
}

/**
 * Mặt viết. Một ngón (hoặc bút) dùng công cụ, hai ngón phóng và cuộn; bật "bút viết, ngón cuộn" thì một ngón chỉ cuộn.
 * [goChu] được gọi khi chạm bằng công cụ Gõ chữ: (trang, chỗ chạm, hộp chữ đang có hoặc null).
 */
@Composable
fun MatViet(s: SoGhi, kn: KhungNhin, kho: KhoAnh, modifier: Modifier = Modifier, toiGiay: Float = -1f, tepNghe: String = "", boQua: String? = null, chiDoc: Boolean = false,
            goChu: (Int, Offset, HopChu?) -> Unit = { _, _, _ -> }, chamHinh: (Int, Hinh) -> Unit = { _, _ -> }, chamNet: (Net) -> Unit = {}, giuLau: (Int, Offset) -> Unit = { _, _ -> }, daThayBut: () -> Unit = {}) {
    val sc = rememberCoroutineScope()
    var net by remember { mutableStateOf<Net?>(null) }; var netTrang by remember { mutableIntStateOf(0) }
    var khoanh by remember { mutableStateOf<List<Offset>>(emptyList()) }; var tayO by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(kn.rong, kn.cao, s.trang.size) { kn.kep(s.trang) }
    Box(modifier.clipToBounds().onSizeChanged { kn.rong = it.width; kn.cao = it.height }) {
        Canvas(Modifier.fillMaxSize().pointerInput(s, chiDoc) {
            awaitEachGesture {
                val xuong = awaitFirstDown(requireUnconsumed = false); kn.dung(); val con = ButVe.con(xuong.type); val laBut = con == ButVe.Con.BUT || con == ButVe.Con.DAU_TAY
                if (laBut && !s.chiBut) { s.chiBut = true; daThayBut() }
                val ds = s.trang; val i = kn.trangTai(ds, xuong.position)
                fun doi(p: Offset): Offset { val g = kn.goc(ds, i); return Offset((p.x - g.x) / kn.k, (p.y - g.y) / kn.k) }
                val nut = con == ButVe.Con.DAU_TAY || (con == ButVe.Con.BUT && currentEvent.buttons.let { it.isSecondaryPressed || it.isTertiaryPressed })
                val cc = if (chiDoc) CongCu.XEM else if (nut) CongCu.TAY else s.cc
                val cuon = cc == CongCu.XEM || (con == ButVe.Con.NGON && s.chiBut && cc != CongCu.CHU && cc != CongCu.CHON)
                val dau = doi(xuong.position); val luc0 = System.currentTimeMillis(); val khung = if (cc == CongCu.CHON && s.trangChon == i) s.khungChon() else null
                val tay = 26f / kn.k * density
                /** Hai ngón: phóng và cuộn. Trả true nếu đã chuyển sang phóng. */
                suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.haiNgon(): Boolean {
                    var a = currentEvent.changes.filter { it.pressed }; if (a.size < 2) return false
                    net = null; khoanh = emptyList(); tayO = null
                    while (a.size >= 2) {
                        val c0 = (a[0].previousPosition + a[1].previousPosition) / 2f; val c1 = (a[0].position + a[1].position) / 2f
                        val d0 = (a[0].previousPosition - a[1].previousPosition).getDistance(); val d1 = (a[0].position - a[1].position).getDistance()
                        if (d0 > 1f) kn.phongQuanh(ds, d1 / d0, c1); kn.x -= c1.x - c0.x; kn.y -= c1.y - c0.y; kn.kep(ds); a.forEach { it.consume() }
                        a = awaitPointerEvent().changes.filter { it.pressed }
                    }
                    while (currentEvent.changes.any { it.pressed }) awaitPointerEvent().changes.forEach { it.consume() }
                    return true
                }
                /** Theo ngón (hoặc bút) đầu tiên tới khi nhấc. Trả false nếu bị chuyển sang phóng. */
                suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.theo(f: (PointerInputChange) -> Unit): Boolean {
                    while (true) {
                        val e = awaitPointerEvent(); if (!laBut && e.changes.count { it.pressed } >= 2 && haiNgon()) return false
                        val c = e.changes.firstOrNull { it.id == xuong.id } ?: return true; f(c); if (c.positionChanged()) c.consume(); if (!c.pressed) return true
                    }
                }
                val da = DoDa()
                if (cuon) {
                    var di = 0f
                    if (theo { c -> val d = c.position - c.previousPosition; di += d.getDistance(); kn.keo(ds, d); da.them(c, d) }) {
                        if (di < viewConfiguration.touchSlop) {
                            val vat = ds[i].vat.lastOrNull { if (it is Net) HinhHoc.cham(it, dau, 16f) else it.khung().contains(dau) }
                            if (vat is Hinh) chamHinh(i, vat) else if (vat is Net) chamNet(vat) else if (cc != CongCu.XEM && System.currentTimeMillis() - luc0 > 420) giuLau(i, dau)
                        } else da.van().let { t -> kn.tha(sc, ds, t.x, t.y, this@pointerInput) }
                    }
                    return@awaitEachGesture
                }
                when (cc) {
                    CongCu.CHU -> { var di = 0f; val vat = ds[i].vat.lastOrNull { it !is Net && it.khung().inflate(6f).contains(dau) }
                        if (theo { c -> val d = c.position - c.previousPosition; di += d.getDistance(); da.them(c, d); if (di > viewConfiguration.touchSlop) kn.keo(ds, d) }) if (di > viewConfiguration.touchSlop) da.van().let { t -> kn.tha(sc, ds, t.x, t.y, this@pointerInput) } else if (vat is Hinh) chamHinh(i, vat) else goChu(i, dau, vat as? HopChu) }
                    CongCu.TAY -> {
                        tayO = xuong.position; s.tay(i, dau)
                        theo { c -> c.historical.forEach { s.tay(i, doi(it.position)) }; s.tay(i, doi(c.position)); tayO = c.position }
                        tayO = null; s.hetTay()
                    }
                    CongCu.CHON -> if (khung != null && khung.inflate(tay).contains(dau)) {
                        // Góc dưới phải đổi cỡ, nút tròn phía trên để xoay, còn lại là dời.
                        val tam = khung.center; val co = (dau - khung.bottomRight).getDistance() < tay; val xoay = !co && (dau - Offset(tam.x, khung.top)).getDistance() < tay; var cu = dau; var di = 0f
                        theo { c -> val p = doi(c.position); di += (p - cu).getDistance()
                            if (di > 4f) s.bienChon(when {
                                co -> { val a = (cu - khung.topLeft).getDistance().coerceAtLeast(1f); val b = (p - khung.topLeft).getDistance(); Bien(khung.left, khung.top, ti = (b / a).coerceIn(0.5f, 2f)) }
                                xoay -> Bien(tam.x, tam.y, goc = atan2(p.y - tam.y, p.x - tam.x) - atan2(cu.y - tam.y, cu.x - tam.x))
                                else -> Bien(0f, 0f, p.x - cu.x, p.y - cu.y) }); cu = p }
                        s.hetKeo()
                    } else {
                        s.boChon(); netTrang = i; khoanh = listOf(dau); var di = 0f
                        val xong = theo { c -> di += (c.position - c.previousPosition).getDistance(); val p = doi(c.position); khoanh = if (s.chonKhung) listOf(dau, Offset(p.x, dau.y), p, Offset(dau.x, p.y)) else khoanh + c.historical.map { doi(it.position) } + p }
                        if (xong) { if (di < viewConfiguration.touchSlop && System.currentTimeMillis() - luc0 > 420) giuLau(i, dau) else s.khoanh(i, khoanh) }; khoanh = emptyList()
                    }
                    else -> {
                        val but = s.butDang; val mau = s.mauBut.getValue(but); val day = s.dayBut.getValue(but); val coLuc = laBut; val d = ArrayList<Offset>(); val l = ArrayList<Float>(); d += dau; l += xuong.pressure
                        var yen = xuong.position; var lucYen = xuong.uptimeMillis; var hinh: List<Offset>? = null; netTrang = i
                        fun hien() { val ve = hinh ?: d; net = Net("dang", but, mau, day, FloatArray(ve.size * 2) { val p = ve[it / 2]; if (it % 2 == 0) p.x else p.y }, if (coLuc && hinh == null) l.toFloatArray() else FloatArray(0)) }
                        fun nhan(t: Long) { if (hinh == null && s.nanHinh && d.size > 5 && t - lucYen > 480) { hinh = HinhHoc.nhanHinh(d)?.second; if (hinh != null) hien() } }
                        hien(); var bo = false
                        while (true) {
                            // Giữ yên không sinh sự kiện nào nên phải tự hết giờ để kiểm hình.
                            val e = withTimeoutOrNull(120) { awaitPointerEvent() }; if (e == null) { nhan(lucYen + 500); lucYen -= 120; continue }
                            if (!laBut && e.changes.count { it.pressed } >= 2 && haiNgon()) { bo = true; break }
                            val c = e.changes.firstOrNull { it.id == xuong.id } ?: break
                            if ((c.position - yen).getDistance() > 5f * density) { yen = c.position; lucYen = c.uptimeMillis; if (hinh != null) hinh = null }
                            if (hinh == null) { if (s.netThang && but.sang) { while (d.size > 1) { d.removeAt(d.size - 1); l.removeAt(l.size - 1) }; d += doi(c.position).let { p -> if (kotlin.math.abs(p.y - dau.y) < kotlin.math.abs(p.x - dau.x) * 0.2f) Offset(p.x, dau.y) else p }; l += c.pressure } else { c.historical.forEach { d += doi(it.position); l += c.pressure }; if (c.positionChanged()) { d += doi(c.position); l += c.pressure } }; nhan(c.uptimeMillis) }
                            hien(); c.consume(); if (!c.pressed) break
                        }
                        if (!bo) { val h = hinh; if (h != null) s.themNet(i, h, hinh = true) else { val (m, lm) = ButVe.lamMuot(d, if (coLuc) l else emptyList()); s.themNet(i, m, lm) } }
                        net = null
                    }
                }
            }
        }) {
            s.ban; val ds = s.trang; val nha = Color(0xFF0A84FF)
            for (i in ds.indices) {
                val t = ds[i]; val g = kn.goc(ds, i); val w = RONG * kn.k; val h = t.cao * kn.k
                if (g.x > size.width || g.y > size.height || g.x + w < 0 || g.y + h < 0) continue
                val rongNen = (min(w, 2200f) / 400).toInt().coerceAtLeast(2) * 400
                val nen = if (t.pdf >= 0) kho.pdf?.let { f -> kho.lay("p${t.pdf}-$rongNen", sc) { f(t.pdf, rongNen) } ?: kho.a.entries.firstOrNull { it.key.startsWith("p${t.pdf}-") }?.value } else null
                drawIntoCanvas { c -> val n = c.nativeCanvas; n.save(); n.translate(g.x, g.y); n.scale(kn.k, kn.k); n.clipRect(0f, 0f, RONG, t.cao)
                    VeTrang.trang(n, t, nen, { ten -> kho.lay("a$ten", sc) { kho.anh(ten) } }, boQua, toiGiay, tepNghe); net?.takeIf { netTrang == i }?.let { VeTrang.net(n, it) }; n.restore() }
                fun ra(p: Offset) = Offset(g.x + p.x * kn.k, g.y + p.y * kn.k)
                if (netTrang == i && khoanh.size > 1) { val p = androidx.compose.ui.graphics.Path().apply { ra(khoanh[0]).let { moveTo(it.x, it.y) }; khoanh.drop(1).forEach { q -> ra(q).let { lineTo(it.x, it.y) } }; if (s.chonKhung) close() }; drawPath(p, nha.copy(alpha = 0.08f)); drawPath(p, nha, style = Stroke(2f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))) }
                if (s.trangChon == i) s.khungChon()?.let { k -> val a = ra(k.topLeft) - Offset(8f, 8f); val b = ra(k.bottomRight) + Offset(8f, 8f)
                    drawRect(nha, a, Size(b.x - a.x, b.y - a.y), style = Stroke(1.6f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))))
                    listOf(b, Offset((a.x + b.x) / 2, a.y)).forEach { drawCircle(Color.White, 8f * density, it); drawCircle(nha, 8f * density, it, style = Stroke(2f * density)) } }
            }
            tayO?.let { drawCircle(Color(0x33000000), s.coTay / 2 * kn.k, it); drawCircle(Color(0x99000000), s.coTay / 2 * kn.k, it, style = Stroke(1.5f * density)) }
        }
    }
}
