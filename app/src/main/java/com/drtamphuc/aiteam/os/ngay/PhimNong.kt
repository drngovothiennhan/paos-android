package com.drtamphuc.aiteam.os.ngay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import android.widget.Toast
import com.drtamphuc.aiteam.AIAccessibilityService
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.ui.DichManActivity
import com.drtamphuc.aiteam.os.ui.NgheActivity
import java.io.File

/** Đếm số lần nhấn. Thuần Kotlin, nhận thời gian từ ngoài nên thử được mọi nhịp tay. */
class DemPhim(private val hai: Boolean, private val ba: Boolean) {
    enum class Ket { KHONG, CHO, HAI, BA }
    var dem = 0; private set
    private var tha = 0L

    /** Trả true khi đây là lần nhấn đầu của một chuỗi mới. */
    fun xuong(luc: Long): Boolean {
        if (dem == 0 || luc - tha > NHIP) dem = 0
        dem++
        return dem == 1
    }

    /** KHONG: phím thường. CHO: đủ một hành động nhưng còn đợi xem có lần nữa không. HAI, BA: làm ngay. */
    fun len(luc: Long): Ket {
        tha = luc
        return when {
            dem >= 3 && ba -> { dem = 0; Ket.BA }
            dem == 2 && hai -> if (ba) Ket.CHO else { dem = 0; Ket.HAI }
            else -> Ket.KHONG
        }
    }

    fun xoa() { dem = 0 }

    companion object { const val NHIP = 320L; const val GIU = 550L }
}

/**
 * Máy không có phím AI riêng thì dùng phím âm lượng: nhấn 2 lần, 3 lần, hoặc giữ lâu. Nhấn một lần vẫn chỉnh âm lượng như thường.
 * Chỉ nghe đúng một phím người dùng chọn, chỉ khi họ tự bật; đang gọi, đang khoá máy hoặc đang mở máy ảnh thì trả phím lại cho máy.
 */
object PhimNong {
    enum class Phim(val id: String, val ma: Int, val nhan: String) { GIAM("giam", KeyEvent.KEYCODE_VOLUME_DOWN, "Giảm âm lượng"), TANG("tang", KeyEvent.KEYCODE_VOLUME_UP, "Tăng âm lượng") }
    enum class Viec(val id: String, val nhan: String) {
        KHONG("khong", "Không gán"), NHO("nho", "Nhớ màn hình"), NOI("noi", "Nói để nhớ"), DICH("dich", "Dịch màn hình"), CHEP("chep", "Chép lời"), HOI("hoi", "Gọi trợ lý");
        companion object { fun of(id: String?, mac: Viec) = entries.firstOrNull { it.id == id } ?: mac }
    }
    enum class Nhip(val id: String, val nhan: String, val mac: Viec) { HAI("hai", "Nhấn 2 lần", Viec.NHO), BA("ba", "Nhấn 3 lần", Viec.DICH), GIU("giu", "Giữ lâu", Viec.NOI) }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_phim", Context.MODE_PRIVATE)
    fun bat(c: Context) = prefs(c).getBoolean("bat", false)
    fun phim(c: Context) = Phim.entries.firstOrNull { it.id == prefs(c).getString("phim", null) } ?: Phim.GIAM
    fun viec(c: Context, n: Nhip) = Viec.of(prefs(c).getString(n.id, null), n.mac)
    fun datBat(c: Context, b: Boolean) { prefs(c).edit().putBoolean("bat", b).apply(); apDung() }
    fun datPhim(c: Context, p: Phim) { prefs(c).edit().putString("phim", p.id).apply(); apDung() }
    fun datViec(c: Context, n: Nhip, v: Viec) { prefs(c).edit().putString(n.id, v.id).apply(); apDung() }

    // ── Nghe phím ──
    private var dv: AIAccessibilityService? = null
    private val tay by lazy { Handler(Looper.getMainLooper()) }
    private var dem = DemPhim(true, true)
    private var ma = 0
    private var giuLam = Viec.KHONG
    private var daGiu = false
    private var luong = emptyMap<Int, Int>()

    @JvmStatic fun gan(s: AIAccessibilityService) { dv = s; apDung() }
    @JvmStatic fun thao() { tay.removeCallbacksAndMessages(null); dv = null; ma = 0 }

    /** Chỉ xin hệ thống chuyển phím khi người dùng đang bật; tắt là phím chạy thẳng, không trễ. */
    private fun apDung() {
        val s = dv ?: return
        ma = if (bat(s)) phim(s).ma else 0
        dem = DemPhim(viec(s, Nhip.HAI) != Viec.KHONG, viec(s, Nhip.BA) != Viec.KHONG)
        giuLam = viec(s, Nhip.GIU)
        runCatching {
            val i = s.serviceInfo ?: return
            val co = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            i.flags = if (ma != 0) i.flags or co else i.flags and co.inv()
            s.serviceInfo = i
        }
    }

    private fun nhuong(s: AccessibilityService): Boolean {
        val am = s.getSystemService(AudioManager::class.java)
        if (am == null || am.mode != AudioManager.MODE_NORMAL) return true
        if (s.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true) return true
        return laMayAnh(AIAccessibilityService.dangMo())
    }

    /** Trong máy ảnh, phím âm lượng là nút chụp. */
    internal fun laMayAnh(goi: String) = goi.contains("camera", true) || goi.contains("snapcam", true)

    @JvmStatic fun phim(e: KeyEvent): Boolean {
        val s = dv ?: return false
        if (ma == 0 || e.keyCode != ma) return false
        val luc = SystemClock.uptimeMillis()
        if (e.action == KeyEvent.ACTION_DOWN) {
            if (e.repeatCount > 0) return dem.dem > 0
            if (nhuong(s)) { dem.xoa(); return false }
            tay.removeCallbacksAndMessages(null)
            if (dem.xuong(luc)) luong = docLuong(s)
            daGiu = false
            if (dem.dem == 1) tay.postDelayed({
                daGiu = true
                if (giuLam != Viec.KHONG) { dem.xoa(); lam(s, giuLam) } else chinhLienTuc(s)
            }, DemPhim.GIU)
            return true
        }
        if (dem.dem == 0 && !daGiu) return false
        tay.removeCallbacksAndMessages(null)
        if (daGiu) { daGiu = false; dem.xoa(); return true }
        when (dem.len(luc)) {
            DemPhim.Ket.HAI -> { traLuong(s); lam(s, viec(s, Nhip.HAI)) }
            DemPhim.Ket.BA -> { traLuong(s); lam(s, viec(s, Nhip.BA)) }
            DemPhim.Ket.CHO -> tay.postDelayed({ dem.xoa(); traLuong(s); lam(s, viec(s, Nhip.HAI)) }, DemPhim.NHIP)
            // Âm lượng đổi ngay lúc nhấn; thanh âm lượng hiện sau một nhịp để không lọt vào ảnh chụp.
            DemPhim.Ket.KHONG -> { chinh(s, 0); tay.postDelayed({ dem.xoa(); hienThanh(s) }, DemPhim.NHIP) }
        }
        return true
    }

    private fun am(c: Context) = c.getSystemService(AudioManager::class.java)
    private fun chinh(c: Context, co: Int) = runCatching { am(c).adjustSuggestedStreamVolume(if (ma == Phim.TANG.ma) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.USE_DEFAULT_STREAM_TYPE, co) }
    private fun hienThanh(c: Context) = runCatching { am(c).adjustSuggestedStreamVolume(AudioManager.ADJUST_SAME, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI) }
    private fun chinhLienTuc(c: Context) { chinh(c, AudioManager.FLAG_SHOW_UI); tay.postDelayed({ chinhLienTuc(c) }, 90) }
    private val KENH = listOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_ALARM)
    private fun docLuong(c: Context) = KENH.associateWith { k -> runCatching { am(c).getStreamVolume(k) }.getOrDefault(-1) }
    private fun traLuong(c: Context) = luong.forEach { (k, v) -> runCatching { if (v >= 0 && am(c).getStreamVolume(k) != v) am(c).setStreamVolume(k, v, 0) } }

    // ── Việc được gọi từ phím, ô Cài đặt nhanh ──
    private fun em(c: Context) = if (Edition.chuan(c)) "PAOS" else "Em"
    private fun bao(c: Context, s: String) = tay.post { Toast.makeText(c.applicationContext, s, Toast.LENGTH_SHORT).show() }

    @Suppress("DEPRECATION")
    private fun rung(c: Context) = runCatching {
        val v = c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(28, 120)) else v.vibrate(28)
    }

    fun lam(c: Context, v: Viec) {
        if (v == Viec.KHONG) return
        rung(c)
        when (v) {
            Viec.NHO, Viec.DICH -> chup(c, v)
            Viec.NOI, Viec.CHEP -> moNghe(c, v == Viec.NOI)
            Viec.HOI -> runCatching { c.startActivity(Intent(c, OsActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse("aiteam://os/noi")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
            Viec.KHONG -> Unit
        }
    }

    fun moNghe(c: Context, nho: Boolean) = runCatching { c.startActivity(Intent(c, NgheActivity::class.java).putExtra("nho", nho).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    /** Chụp đúng một khung khi người dùng vừa bấm. App ngân hàng, ví, mật khẩu thì không chụp. */
    private fun chup(c: Context, v: Viec) {
        val s = AIAccessibilityService.get() ?: return bao(c, "Bật Trợ năng PAOS trong Cài đặt để dùng tính năng này").let { }
        Thread({
            s.guardReason()?.let { bao(c, "Màn này riêng tư nên ${em(c).lowercase()} không chụp"); return@Thread }
            // Bóng PAOS không được lọt vào ảnh.
            val coBong = com.drtamphuc.aiteam.FloatingBubbleService.anTam(true); if (coBong) Thread.sleep(120)
            val loi = StringBuilder()
            val anh = try { s.screenshotJpeg(loi, 2400) } finally { if (coBong) com.drtamphuc.aiteam.FloatingBubbleService.anTam(false) }
            if (anh == null) { bao(c, if ("chặn chụp" in loi) "App này không cho chụp màn hình" else "Chưa chụp được, bấm lại giúp ${em(c).lowercase()}"); return@Thread }
            if (v == Viec.DICH) {
                val f = File(c.cacheDir, "dich-man.jpg"); f.writeBytes(anh)
                tay.post { runCatching { c.startActivity(Intent(c, DichManActivity::class.java).putExtra("tep", f.path).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) } }
            } else {
                val id = KhongGian.themAnh(c, anh)
                if (id == null) { bao(c, "Chưa lưu được ảnh, bấm lại giúp ${em(c).lowercase()}"); return@Thread }
                bao(c, "${em(c)} nhớ rồi"); NhoNhanh.docVaBao(c, id); HieuAnh.tuDong(c, id); return@Thread
            }
        }, "paos-phim").start()
    }
}
