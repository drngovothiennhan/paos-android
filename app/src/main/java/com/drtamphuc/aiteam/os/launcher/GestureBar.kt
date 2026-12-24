package com.drtamphuc.aiteam.os.launcher

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs

/**
 * Thao tác cử chỉ thay phím điều hướng (cần bật Trợ năng PAOS; Xiaomi/Samsung/OPPO tắt cử chỉ hệ thống khi dùng launcher khác):
 * - Vạch dưới đáy (chỉ chiếm 1/3 giữa, đúng chỗ phím Home): chạm hoặc vuốt lên = Màn hình chính; vuốt lên rồi giữ = Ứng dụng gần đây;
 *   vuốt ngang = Quay lại.
 * - Vuốt từ mép trái/phải vào giữa = Quay lại (tuỳ chọn).
 * Mọi lỗi (hãng chặn lớp phủ, máy cũ) đều bỏ qua im lặng; tắt trong Cài đặt là gỡ ngay.
 */
object GestureBar {
    private const val PREFS = "cu_chi"
    private val views = mutableListOf<View>()
    private var service: AccessibilityService? = null

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun barOn(c: Context) = prefs(c).getBoolean("thanh", false)
    fun edgeOn(c: Context) = prefs(c).getBoolean("mep", false)
    fun set(c: Context, bar: Boolean? = null, edge: Boolean? = null) {
        prefs(c).edit().apply { bar?.let { putBoolean("thanh", it) }; edge?.let { putBoolean("mep", it) } }.apply()
        refresh()
    }

    /** Trợ năng PAOS đang chạy (thanh vuốt mới hoạt động được). */
    fun serviceOn(): Boolean = service != null

    @JvmStatic fun attach(s: AccessibilityService) { service = s; refresh() }
    @JvmStatic fun detach() { removeAll(); service = null }

    fun refresh() {
        val s = service ?: return
        Handler(Looper.getMainLooper()).post {
            removeAll()
            runCatching {
                if (barOn(s)) addBar(s)
                if (edgeOn(s)) { addEdge(s, Gravity.START); addEdge(s, Gravity.END) }
            }
        }
    }

    private fun removeAll() {
        val wm = service?.getSystemService(WindowManager::class.java)
        views.forEach { v -> runCatching { wm?.removeView(v) } }
        views.clear()
    }

    private fun params(w: Int, h: Int, gravity: Int) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
    ).apply { this.gravity = gravity }

    private fun act(s: AccessibilityService, v: View, action: Int) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        runCatching { s.performGlobalAction(action) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addBar(s: AccessibilityService) {
        val wm = s.getSystemService(WindowManager::class.java) ?: return
        val d = s.resources.displayMetrics.density
        val width = (minOf(s.resources.displayMetrics.widthPixels, s.resources.displayMetrics.heightPixels) * 0.34f).toInt()
        // Vùng chạm trong suốt, KHÔNG vẽ gì lên màn hình (bản 2.13.0 vẽ vạch xám nên bị thấy như "thanh treo").
        val v = View(s)
        var x0 = 0f; var y0 = 0f; var t0 = 0L; var peak = 0f
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; t0 = SystemClock.uptimeMillis(); peak = 0f; }
                MotionEvent.ACTION_MOVE -> peak = maxOf(peak, y0 - e.rawY)
                MotionEvent.ACTION_UP -> {
                    run {
                        val dx = e.rawX - x0; val dy = y0 - e.rawY
                        val dt = SystemClock.uptimeMillis() - t0
                        when {
                            abs(dx) > 40 * d && abs(dx) > abs(dy) -> act(s, view, AccessibilityService.GLOBAL_ACTION_BACK)
                            dy > 30 * d && (dt > 450 || peak > 180 * d) -> act(s, view, AccessibilityService.GLOBAL_ACTION_RECENTS)
                            dy > 30 * d || (abs(dx) < 10 * d && abs(dy) < 10 * d) -> act(s, view, AccessibilityService.GLOBAL_ACTION_HOME)
                        }
                    }
                }
            }
            true
        }
        v.contentDescription = "Thanh vuốt PAOS: chạm hoặc vuốt lên về màn hình chính, vuốt lên giữ mở ứng dụng gần đây, vuốt ngang quay lại"
        val p = params(width, (22 * d).toInt(), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        wm.addView(v, p)
        views += v
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addEdge(s: AccessibilityService, side: Int) {
        val wm = s.getSystemService(WindowManager::class.java) ?: return
        val d = s.resources.displayMetrics.density
        val v = View(s)
        var x0 = 0f; var y0 = 0f
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY }
                MotionEvent.ACTION_UP -> {
                    val dx = (e.rawX - x0) * if (side == Gravity.START) 1 else -1
                    if (dx > 50 * d && abs(e.rawY - y0) < dx) act(s, view, AccessibilityService.GLOBAL_ACTION_BACK)
                }
            }
            true
        }
        val p = params((12 * d).toInt(), (s.resources.displayMetrics.heightPixels * 0.42f).toInt(), side or Gravity.CENTER_VERTICAL)
        wm.addView(v, p)
        views += v
    }

    /** Khoá màn hình (chạm đúp Trang chủ) — cần Trợ năng PAOS, Android 9+. */
    fun lockScreen(): Boolean = runCatching {
        val s = service ?: return false
        Build.VERSION.SDK_INT >= 28 && s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    }.getOrDefault(false)

    /** Kéo rèm thông báo: ưu tiên Trợ năng, không có thì thử API ẩn của hệ thống (một số hãng chặn → false). */
    fun openNotifications(c: Context): Boolean {
        service?.let { if (runCatching { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) }.getOrDefault(false)) return true }
        return runCatching {
            @SuppressLint("WrongConstant") val sb = c.getSystemService("statusbar")
            sb!!.javaClass.getMethod("expandNotificationsPanel").invoke(sb)
            true
        }.getOrDefault(false)
    }

    fun openRecents(): Boolean = runCatching { service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) == true }.getOrDefault(false)
}
