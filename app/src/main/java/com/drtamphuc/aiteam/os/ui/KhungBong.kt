package com.drtamphuc.aiteam.os.ui

import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Mặt kính của khung chat, thẻ tin, viên và bóng: chất liệu, viền và độ bóng theo từng bộ giao diện. */
class KinhLong(private val mau: BongMau, private val mat: Float, bo: Float, duc: Float) : Drawable() {
    /** Bo góc theo px; số lớn hơn nửa cạnh thành hình tròn hoặc viên thuốc. */
    private val bo = bo
    var duc = duc; set(v) { field = v.coerceIn(0f, 1f); invalidateSelf() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val r = RectF(); private val khung = Path()
    private fun am(c: Int, a: Float) = (c and 0xFFFFFF) or ((255 * a).roundToInt().coerceIn(0, 255) shl 24)
    private fun tron(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())
    private fun vien(c: Canvas, thut: Float, day: Float, bong: Shader?, m: Int = Color.BLACK) {
        val b = min(bo, min(r.width(), r.height()) / 2); val x = RectF(r).apply { inset(thut + day / 2, thut + day / 2) }
        p.style = Paint.Style.STROKE; p.strokeWidth = day; p.shader = bong; p.color = m; c.drawRoundRect(x, max(0f, b - thut - day / 2), max(0f, b - thut - day / 2), p); p.shader = null; p.style = Paint.Style.FILL
    }
    override fun draw(c: Canvas) {
        r.set(bounds); if (r.isEmpty) return
        val b = min(bo, min(r.width(), r.height()) / 2); val nen = mau.nen; val toi = mau.toi
        khung.rewind(); khung.addRoundRect(r, b, b, Path.Direction.CW)
        p.style = Paint.Style.FILL; p.color = Color.BLACK
        p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(am(nen, duc), am(tron(nen, mau.chinh, if (toi) .10f else .05f), duc), am(tron(nen, mau.phu, if (toi) .14f else .08f), duc)), null, Shader.TileMode.CLAMP)
        c.drawPath(khung, p)
        // Ánh sáng hắt từ mép trên, chỉ ở các bộ có chất kính
        val bong = when (mau.kieu) { IconStyle.GLASS_RING -> .55f; IconStyle.SOLID_PRO, IconStyle.SEAL_STAMP -> 0f; else -> .35f } * if (toi) .22f else 1f
        if (bong > 0) { val h = min(r.height() * .5f, 90 * mat); p.shader = LinearGradient(0f, r.top, 0f, r.top + h, am(Color.WHITE, bong), am(Color.WHITE, 0f), Shader.TileMode.CLAMP); c.drawPath(khung, p); p.shader = null }
        val sang = if (toi) .34f else .95f
        when (mau.kieu) {
            IconStyle.SEAL_STAMP -> { vien(c, 0f, 1.4f * mat, null, am(mau.chinh, .55f)); if (min(r.width(), r.height()) > 50 * mat) vien(c, 3.5f * mat, .8f * mat, null, am(mau.chinh, .30f)) }
            IconStyle.SOLID_PRO -> vien(c, 0f, 1.6f * mat, null, am(mau.chu, if (toi) .38f else .30f))
            IconStyle.NEON_GRADIENT -> vien(c, 0f, 1.8f * mat, LinearGradient(r.left, r.top, r.right, r.bottom, mau.chinh, mau.phu, Shader.TileMode.CLAMP))
            else -> { vien(c, 0f, .7f * mat, null, am(mau.chu, if (toi) .10f else .14f)); vien(c, .7f * mat, (if (mau.kieu == IconStyle.GLASS_RING) 1.6f else 1f) * mat, LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(am(Color.WHITE, sang), am(Color.WHITE, sang * .15f), am(if (mau.kieu == IconStyle.GLASS_RING) mau.phu else Color.WHITE, sang * .7f)), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)) }
        }
    }
    override fun getOutline(o: Outline) { if (!bounds.isEmpty) { o.setRoundRect(bounds, min(bo, min(bounds.width(), bounds.height()) / 2f)); o.alpha = duc } }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/**
 * Lớp làm mờ nằm ngay dưới khung chat, đúng bằng khung, để phần màn hình xung quanh vẫn nét. Cần Android 12 và máy cho làm mờ;
 * không có thì khung tự đục hơn cho chữ dễ đọc.
 */
class KinhMo(private val khung: View, private val nen: KinhLong, private val bo: Float) {
    companion object { const val TRONG = .70f; const val DUC = .93f }
    private var lop: Dialog? = null; private var chay: android.animation.ValueAnimator? = null
    private val cu = Rect(); private var dangHien = false
    private val hien = Runnable { mo() }
    private fun cho(): Rect { val x = (khung.left + khung.translationX).roundToInt(); val y = (khung.top + khung.translationY).roundToInt(); return Rect(x, y, x + khung.width, y + khung.height) }
    private val theo = android.view.ViewTreeObserver.OnPreDrawListener { val n = cho(); if (n != cu || khung.alpha < 1f) { cu.set(n); an(); khung.removeCallbacks(hien); khung.postDelayed(hien, 140) }; true }
    init { khung.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) { cu.setEmpty(); v.viewTreeObserver.addOnPreDrawListener(theo) }
        override fun onViewDetachedFromWindow(v: View) { v.viewTreeObserver.removeOnPreDrawListener(theo); dong() }
    }) }
    private fun duc(den: Float) { chay?.cancel(); chay = android.animation.ValueAnimator.ofFloat(nen.duc, den).apply { duration = 160; addUpdateListener { nen.duc = it.animatedValue as Float }; start() } }
    private fun an() { if (!dangHien) return; dangHien = false; nen.duc = DUC; lop?.window?.let { w -> runCatching { w.attributes = w.attributes.apply { alpha = 0f } } } }
    private fun mo() {
        if (Build.VERSION.SDK_INT < 31 || !khung.isAttachedToWindow || cu.isEmpty || khung.alpha < 1f) return
        val wm = khung.context.getSystemService(WindowManager::class.java)
        if (wm?.isCrossWindowBlurEnabled != true) { dong(); return }
        dangHien = runCatching {
            val d = lop ?: Dialog(khung.rootView.context).apply {
                requestWindowFeature(Window.FEATURE_NO_TITLE); setCancelable(false); setContentView(View(context))
                window!!.apply {
                    setType(WindowManager.LayoutParams.TYPE_APPLICATION_MEDIA) // nằm dưới cửa sổ chứa khung
                    clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                    setBackgroundDrawable(GradientDrawable().apply { cornerRadius = bo; setColor(0x01FFFFFF) }); setWindowAnimations(0)
                    setBackgroundBlurRadius((28 * khung.resources.displayMetrics.density).roundToInt())
                }
            }
            val o = IntArray(2); (khung.parent as View).getLocationInWindow(o)
            d.window!!.attributes = d.window!!.attributes.apply { token = khung.windowToken; gravity = Gravity.TOP or Gravity.LEFT; x = o[0] + cu.left; y = o[1] + cu.top; width = cu.width(); height = cu.height(); alpha = 1f }
            if (lop == null) { d.show(); lop = d }
        }.isSuccess
        if (dangHien) duc(TRONG) else dong()
    }
    fun dong() { khung.removeCallbacks(hien); chay?.cancel(); runCatching { lop?.dismiss() }; lop = null; dangHien = false; nen.duc = DUC }
}

/** Chỗ và cỡ khung chat do người dùng tự đặt; nhớ trên máy. Tính theo mép gần nhất để xoay máy hay mở bàn phím không bị ra ngoài. */
class ChoKhung(@JvmField var neoTren: Boolean = false, @JvmField var lech: Float = 10f, @JvmField var x: Float = .5f, @JvmField var rong: Int = 0, @JvmField var cao: Int = 0) {
    /** Kết quả theo px trong vùng w × h: trái, mép neo, rộng, cao (0 = theo nội dung), chỗ cao tối đa. */
    class Ra(@JvmField val trai: Int, @JvmField val mep: Int, @JvmField val rong: Int, @JvmField val cao: Int, @JvmField val tran: Int)
    fun tinh(w: Int, h: Int, mat: Float): Ra {
        val le = (8 * mat).roundToInt(); val day = (10 * mat).roundToInt(); val toiDa = max(1, w - 2 * le)
        val rg = (if (rong > 0) rong * mat else 480 * mat).roundToInt().coerceIn(min((RONG_IT * mat).roundToInt(), toiDa), toiDa)
        val it = min((CAO_IT * mat).roundToInt(), max(1, h - 2 * day)); val m = (lech * mat).roundToInt().coerceIn(day, max(day, h - day - it)); val tr = max(1, h - m - day)
        return Ra(le + ((toiDa - rg) * x.coerceIn(0f, 1f)).roundToInt(), m, rg, if (cao > 0) (cao * mat).roundToInt().coerceIn(min(it, tr), tr) else 0, tr)
    }
    /** Ghi chỗ vừa thả: khung (l, t, rộng rg, cao cg) trong vùng w × h. */
    fun tha(l: Float, t: Float, rg: Int, cg: Int, w: Int, h: Int, mat: Float) {
        neoTren = t + cg / 2f < h / 2f; lech = (if (neoTren) t else h - t - cg) / mat; val du = w - 16 * mat - rg; x = if (du < 1) .5f else ((l - 8 * mat) / du).coerceIn(0f, 1f)
    }
    fun luu(c: Context) = p(c).edit().putBoolean("tren", neoTren).putFloat("lech", lech).putFloat("x", x).putInt("rong", rong).putInt("cao", cao).apply()
    companion object {
        const val RONG_IT = 270; const val CAO_IT = 250
        private fun p(c: Context) = c.applicationContext.getSharedPreferences("bong_khung", Context.MODE_PRIVATE)
        @JvmStatic fun doc(c: Context) = p(c).run { ChoKhung(getBoolean("tren", false), getFloat("lech", 10f), getFloat("x", .5f), getInt("rong", 0), getInt("cao", 0)) }
        /** Buổi học kế tiếp trong hôm nay hoặc ngày mai, một dòng ngắn; không có thì trống. Lệnh tự chạy không hiện ở đây. */
        @JvmStatic fun sapToi(c: Context): String = runCatching {
            if (!HomeLayout.coLichHoc(c)) return ""
            val n = LocalDateTime.now(); val (b, luc) = com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(c).keTiep(n) ?: return ""
            val ngay = when (luc.toLocalDate()) { n.toLocalDate() -> "Hôm nay"; n.toLocalDate().plusDays(1) -> "Mai"; else -> return "" }
            "$ngay ${"%02d:%02d".format(luc.hour, luc.minute)} · ${b.mon}"
        }.getOrDefault("")
    }
}

/** Góc nắm để đổi cỡ khung. */
class GocCo(c: Context, private val m: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = m }
    override fun onDraw(c: Canvas) { val d = resources.displayMetrics.density; p.strokeWidth = 2.6f * d; val s = 11 * d; val x = width - 15 * d; val y = 13 * d
        c.drawPath(Path().apply { moveTo(x - s, y); lineTo(x - s * .55f, y); quadTo(x, y, x, y + s * .55f); lineTo(x, y + s) }, p) }
}
