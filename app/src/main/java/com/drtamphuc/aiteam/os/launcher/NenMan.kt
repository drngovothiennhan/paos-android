package com.drtamphuc.aiteam.os.launcher

import android.app.Activity
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Hình nền của màn hình chính PAOS: hình của máy, hình có sẵn hoặc ảnh của người dùng, chỉnh được độ mờ và độ tối;
 * cùng độ trong suốt của widget, hàng dưới và ngăn ứng dụng.
 * Hình là nền cửa sổ, làm mờ sẵn một lần rồi giữ: lật trang, vuốt ngăn ứng dụng không phải tính lại gì.
 */
object NenMan {
    const val CUA_MAY = "may"; const val ANH = "anh"
    /** Tên, màu trên, màu dưới, màu quầng sáng. */
    class CoSan(val ma: String, val ten: String, val tren: Long, val duoi: Long, val quang: Long)
    val SAN = listOf(
        CoSan("binh-minh", "Bình minh", 0xFF3B4C9B, 0xFFF3A683, 0xFFFFD6A5), CoSan("bien-dem", "Biển đêm", 0xFF07162C, 0xFF1C5D8C, 0xFF3FA7D6),
        CoSan("rung-sang", "Rừng sáng", 0xFF0F3D3A, 0xFF79B791, 0xFFD5F2C8), CoSan("cuc-quang", "Cực quang", 0xFF141B41, 0xFF306B8E, 0xFF6BE3B5),
        CoSan("hoa-dao", "Hoa đào", 0xFFFFE3EA, 0xFFF7B7C8, 0xFFFFFFFF), CoSan("giay-trang", "Giấy trắng", 0xFFF7F5F0, 0xFFE3E0D8, 0xFFFFFFFF),
        CoSan("khoi-xam", "Khói xám", 0xFF23262B, 0xFF565C66, 0xFF8A93A0),
    )

    var kieu by mutableStateOf(CUA_MAY); private set
    /** 0 đến 100: 0 là rõ nét. */
    var mo by mutableIntStateOf(0); private set
    /** 0 đến 70: phủ tối lên hình cho dễ đọc chữ. */
    var toi by mutableIntStateOf(0); private set
    /** Nền trang Hôm nay: 0 là đục như khi mở trong app, 100 là thấy trọn hình nền. */
    var trongTrang by mutableIntStateOf(100); private set
    /** Thanh dưới có mức riêng: 0 là đục hẳn, 100 là trong hẳn. */
    var trongDuoi by mutableIntStateOf(MAC_DINH_DUOI); private set
    /** 0 đến 100: độ mờ kiểu kính ngay sau widget và thanh dưới. Chỉ có khi PAOS tự vẽ hình nền, vì hình của máy thì app không được đọc. */
    var kinh by mutableIntStateOf(MAC_DINH_KINH); private set
    var hinhMo by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null); private set
    /** 0 đến 90: 0 là đặc, càng cao càng nhìn thấu hình nền. */
    var trong by mutableIntStateOf(MAC_DINH_TRONG); private set
    /** Đổi mỗi lần hình nền thật sự đổi, để màu chữ trên nền tính lại. */
    var phienBan by mutableIntStateOf(0); private set
    var moBang by mutableStateOf(false)
    const val MAC_DINH_TRONG = 35; const val MAC_DINH_DUOI = 45; const val MAC_DINH_KINH = 50
    /** Từ mức này thẻ gần như trong: chữ trên thẻ phải theo màu của hình nền, không theo màu thẻ. */
    const val NGUONG_CHU = 55

    private var daNap = false
    private var hinh: Bitmap? = null; private var khoaHinh = ""
    private var saNen = 0f
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("nen_man", Context.MODE_PRIVATE)
    private fun tep(c: Context) = File(c.applicationContext.filesDir, "nen-man.jpg")

    fun nap(c: Context) {
        if (daNap) return
        daNap = true; val s = p(c)
        kieu = s.getString("kieu", CUA_MAY) ?: CUA_MAY; mo = s.getInt("mo", 0); toi = s.getInt("toi", 0); trong = s.getInt("trong", MAC_DINH_TRONG)
        trongTrang = s.getInt("trongTrang", 100); trongDuoi = s.getInt("trongDuoi", MAC_DINH_DUOI); kinh = s.getInt("kinh", MAC_DINH_KINH)
    }
    private fun ghi(c: Context) = p(c).edit().putString("kieu", kieu).putInt("mo", mo).putInt("toi", toi).putInt("trong", trong).putInt("trongDuoi", trongDuoi).putInt("trongTrang", trongTrang).putInt("kinh", kinh).apply()
    fun datKieu(c: Context, k: String) { nap(c); kieu = k; ghi(c) }
    fun datMo(c: Context, v: Int) { nap(c); mo = v.coerceIn(0, 100); ghi(c) }
    fun datToi(c: Context, v: Int) { nap(c); toi = v.coerceIn(0, 70); ghi(c) }
    fun datTrong(c: Context, v: Int) { nap(c); trong = v.coerceIn(0, 90); ghi(c) }
    fun datTrongDuoi(c: Context, v: Int) { nap(c); trongDuoi = v.coerceIn(0, 100); ghi(c) }
    /** Đang kéo: đổi ngay trên màn hình, chưa ghi. */
    fun xemTrong(v: Int) { trong = v.coerceIn(0, 90) }
    fun xemDuoi(v: Int) { trongDuoi = v.coerceIn(0, 100) }
    fun xemTrang(v: Int) { trongTrang = v.coerceIn(0, 100) }
    fun datTrongTrang(c: Context, v: Int) { nap(c); trongTrang = v.coerceIn(0, 100); ghi(c) }
    fun datKinh(c: Context, v: Int) { nap(c); kinh = v.coerceIn(0, 100); ghi(c) }
    fun macDinh(c: Context) { nap(c); kieu = CUA_MAY; mo = 0; toi = 0; trong = MAC_DINH_TRONG; trongDuoi = MAC_DINH_DUOI; trongTrang = 100; kinh = MAC_DINH_KINH; ghi(c) }

    /** Độ đặc của thẻ có độ đặc gốc [goc] ở mức trong suốt 10. */
    fun dac(goc: Float, tr: Int = trong): Float = (goc * (100 - tr) / 90f).coerceIn(0f, 1f)
    /** Ngăn ứng dụng nhiều chữ nhỏ nên giữ đặc hơn thẻ; để mặc định thì đặc hẳn như trước. */
    fun dacNgan(tr: Int = trong): Float = if (tr <= MAC_DINH_TRONG) 1f else 1f - (tr - MAC_DINH_TRONG) * .55f / (90 - MAC_DINH_TRONG)

    /** Chép ảnh người dùng chọn vào máy (thu về cỡ màn hình), rồi dùng làm nền. */
    suspend fun chonAnh(c: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dai = c.resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) }
            val b = if (Build.VERSION.SDK_INT >= 28) android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(c.contentResolver, uri)) { d, i, _ ->
                d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                val l = maxOf(i.size.width, i.size.height); if (l > dai) d.setTargetSize((i.size.width.toLong() * dai / l).toInt().coerceAtLeast(1), (i.size.height.toLong() * dai / l).toInt().coerceAtLeast(1))
            } else {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                c.contentResolver.openInputStream(uri).use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
                o.inJustDecodeBounds = false; o.inSampleSize = (maxOf(o.outWidth, o.outHeight) / dai).coerceAtLeast(1)
                c.contentResolver.openInputStream(uri).use { android.graphics.BitmapFactory.decodeStream(it, null, o) }!!
            }
            val tam = File(c.filesDir, "nen-man.tam"); tam.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            check(tam.length() > 0 && tam.renameTo(tep(c))); khoaHinh = ""
        }.isSuccess
    }.also { if (it) datKieu(c, ANH) }

    /** Vẽ hình có sẵn cỡ [r]x[h]. */
    fun ve(s: CoSan, r: Int, h: Int): Bitmap = Bitmap.createBitmap(r, h, Bitmap.Config.ARGB_8888).also { b ->
        val k = Canvas(b); val m = Paint(Paint.DITHER_FLAG or Paint.ANTI_ALIAS_FLAG)
        m.shader = LinearGradient(0f, 0f, r * .25f, h.toFloat(), s.tren.toInt(), s.duoi.toInt(), Shader.TileMode.CLAMP); k.drawRect(0f, 0f, r.toFloat(), h.toFloat(), m)
        fun quang(x: Float, y: Float, bk: Float, a: Int) { val q = s.quang.toInt(); m.shader = RadialGradient(x, y, bk, Color.argb(a, Color.red(q), Color.green(q), Color.blue(q)), Color.argb(0, Color.red(q), Color.green(q), Color.blue(q)), Shader.TileMode.CLAMP); k.drawRect(0f, 0f, r.toFloat(), h.toFloat(), m) }
        quang(r * .82f, h * .2f, r * .75f, 120); quang(r * .1f, h * .72f, r * .9f, 80)
    }

    /** Làm mờ kiểu kính: ba lượt trung bình trên ảnh thu nhỏ, chạy được trên mọi đời máy. */
    fun lamMo(b: Bitmap, muc: Int): Bitmap {
        if (muc <= 0) return b
        val dai = maxOf(b.width, b.height); val ti = (480f / dai).coerceAtMost(1f)
        val n = Bitmap.createScaledBitmap(b, (b.width * ti).toInt().coerceAtLeast(1), (b.height * ti).toInt().coerceAtLeast(1), true)
        val r = n.width; val h = n.height; var a = IntArray(r * h); n.getPixels(a, 0, r, 0, 0, r, h); var t = IntArray(r * h)
        val bk = (1 + muc * 17 / 100).coerceAtMost((minOf(r, h) - 1) / 2).coerceAtLeast(0)
        repeat(3) { ngang(a, t, r, h, bk); ngang(t, a, h, r, bk) } // mỗi lượt xoay trục nên hai lần là đủ ngang và dọc
        return Bitmap.createBitmap(a, r, h, Bitmap.Config.ARGB_8888)
    }
    /** Trung bình trượt theo hàng, ghi kết quả đã đổi trục. */
    private fun ngang(v: IntArray, ra: IntArray, r: Int, h: Int, bk: Int) {
        val d = bk * 2 + 1
        for (y in 0 until h) {
            var cr = 0; var cg = 0; var cb = 0; val o = y * r
            for (i in -bk..bk) { val x = v[o + i.coerceIn(0, r - 1)]; cr += x shr 16 and 255; cg += x shr 8 and 255; cb += x and 255 }
            for (x in 0 until r) {
                ra[x * h + y] = (255 shl 24) or (cr / d shl 16) or (cg / d shl 8) or (cb / d)
                val bo = v[o + (x - bk).coerceAtLeast(0)]; val them = v[o + (x + bk + 1).coerceAtMost(r - 1)]
                cr += (them shr 16 and 255) - (bo shr 16 and 255); cg += (them shr 8 and 255) - (bo shr 8 and 255); cb += (them and 255) - (bo and 255)
            }
        }
    }

    /** Độ sáng trung bình 0 đến 1. */
    fun doSang(b: Bitmap): Float {
        val n = Bitmap.createScaledBitmap(b, 12, 12, true); var s = 0f
        for (y in 0 until 12) for (x in 0 until 12) { val v = n.getPixel(x, y); s += (Color.red(v) * .299f + Color.green(v) * .587f + Color.blue(v) * .114f) / 255f }
        return s / 144f
    }

    /** Chữ đặt trên nền phải tối (đúng) hay sáng (sai). */
    fun chuToi(c: Context): Boolean = runCatching {
        if (kieu != CUA_MAY && hinh != null) return saNen * (1 - toi / 100f) > .62f
        if (toi >= 25 || Build.VERSION.SDK_INT < 31) return false
        ((WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.colorHints ?: 0) and android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
    }.getOrDefault(false)

    /** Áp vào cửa sổ. Hình tính ở luồng phụ; đổi thanh trượt liên tiếp thì chỉ lượt cuối được dùng. */
    suspend fun apDung(a: Activity) {
        nap(a); val w = a.window
        if (kieu == CUA_MAY) {
            hinh = null; khoaHinh = ""; hinhMo = null
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER); w.setBackgroundDrawable(ColorDrawable(Color.argb(toi * 255 / 100, 0, 0, 0)))
            matMay(a, mo); phienBan++; return
        }
        matMay(a, 0)
        val dm = a.resources.displayMetrics; val khoa = "$kieu|$mo|$kinh|${dm.widthPixels}x${dm.heightPixels}"
        if (khoa != khoaHinh || hinh == null) {
            val k = kieu; val m = mo; val kg = kinh
            val moi = withContext(Dispatchers.Default) { runCatching {
                val goc = if (k == ANH) android.graphics.BitmapFactory.decodeFile(tep(a).path) else SAN.firstOrNull { it.ma == k }?.let { ve(it, dm.widthPixels / 2, dm.heightPixels / 2) }
                goc?.let { g -> val r = lamMo(g, m); Triple(r, doSang(r), if (kg > 0) lamMo(g, maxOf(kg, m)).asImageBitmap() else null) }
            }.getOrNull() }
            if (moi == null) { datKieu(a, CUA_MAY); apDung(a); return } // mất tệp ảnh: về hình của máy, không để màn đen
            hinh = moi.first; saNen = moi.second; hinhMo = moi.third; khoaHinh = khoa
        }
        w.setBackgroundDrawable(HinhPhu(hinh!!, toi)); w.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER); phienBan++
    }

    /** Thôi làm màn hình chính: trả cửa sổ về như thường. */
    fun thoi(a: Activity) { matMay(a, 0); a.window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER); hinh = null; khoaHinh = ""; hinhMo = null }

    /** Hình của máy thì nhờ hệ thống làm mờ (Android 12 trở lên và máy có bật). */
    fun mayMoDuoc(c: Context) = Build.VERSION.SDK_INT >= 31 && runCatching { c.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled }.getOrDefault(false)
    private fun matMay(a: Activity, muc: Int) {
        if (Build.VERSION.SDK_INT < 31) return
        val w = a.window
        if (muc <= 0 || !mayMoDuoc(a)) w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        else { w.attributes = w.attributes.apply { blurBehindRadius = 2 + muc * 118 / 100 }; w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) }
    }

    /** Phủ kín khung, giữ tỉ lệ, cắt phần thừa. */
    internal class HinhPhu(private val b: Bitmap, private val toi: Int) : Drawable() {
        private val m = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG); private val nguon = Rect()
        override fun onBoundsChange(r: Rect) { nguon.set(cat(b.width, b.height, r.width(), r.height())) }
        override fun draw(c: Canvas) { c.drawBitmap(b, nguon, bounds, m); if (toi > 0) c.drawColor(Color.argb(toi * 255 / 100, 0, 0, 0)) }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.OPAQUE
    }
    /** Phần ảnh [ar]x[ah] cần lấy để phủ kín khung [r]x[h]. */
    fun cat(ar: Int, ah: Int, r: Int, h: Int): Rect {
        if (r <= 0 || h <= 0) return Rect(0, 0, ar, ah)
        return if (ar.toLong() * h > ah.toLong() * r) { val x = (ah.toLong() * r / h).toInt().coerceAtLeast(1); Rect((ar - x) / 2, 0, (ar - x) / 2 + x, ah) }
        else { val y = (ar.toLong() * h / r).toInt().coerceAtLeast(1); Rect(0, (ah - y) / 2, ar, (ah - y) / 2 + y) }
    }

    private val SO = Regex("(\\d{1,3})")
    /** Lời nói đã bỏ dấu: "đổi hình nền", "làm mờ hình nền 40", "widget trong suốt hơn". null là không phải chuyện này. */
    fun lenh(c: Context, t: String): String? {
        if (Regex("may tinh|laptop|the nao|la gi|tai sao|vi sao|slide|word|powerpoint").containsMatchIn(t)) return null
        val nen = Regex("(hinh nen|anh nen|man hinh chinh)").containsMatchIn(t); val the = Regex("(widget|the|ngan ung dung|giao dien|dock|hang duoi)").containsMatchIn(t); val duoi = Regex("(dock|hang duoi|thanh duoi)").containsMatchIn(t)
        nap(c)
        val so = SO.find(t)?.value?.toInt(); val bot = Regex("(bot|giam|it|net|ro) ?").containsMatchIn(t)
        fun moi(cu: Int, buoc: Int, tran: Int) = (so ?: if (bot) cu - buoc else cu + buoc).coerceIn(0, tran)
        return when {
            Regex("^(doi|chon|thay|dat|chinh|mo) (hinh|anh) nen( man hinh( chinh)?)?( khac)?$").matches(t) -> { moBang = true; "MO_BANG" }
            nen && Regex("^(lam |tang |giam |bot |chinh |de )?(do )?mo\\b|^(lam|cho) (hinh|anh) nen (mo|net|ro)").containsMatchIn(t) -> { datMo(c, moi(mo, 25, 100)); if (mo == 0) "Hình nền rõ nét lại rồi." else "Em để độ mờ hình nền $mo%." }
            nen && Regex("^(lam |tang |giam |bot |chinh |de )?(do )?toi\\b|^(lam|cho) (hinh|anh) nen toi").containsMatchIn(t) -> { datToi(c, moi(toi, 20, 70)); "Em để độ tối hình nền $toi%." }
            duoi && "trong suot" in t && t.length < 60 -> { datTrongDuoi(c, moi(trongDuoi, 25, 100)); "Em để thanh dưới trong suốt $trongDuoi%." }
            duoi && Regex("\\b(duc|dac)\\b").containsMatchIn(t) && t.length < 60 -> { datTrongDuoi(c, if ("han" in t) 0 else so?.let { 100 - it } ?: (trongDuoi - 25)); "Em để thanh dưới đục ${100 - trongDuoi}%." }
            (the || nen) && "trong suot" in t && t.length < 60 -> { datTrong(c, moi(trong, 25, 90)); "Em để độ trong suốt $trong%." }
            else -> null
        }
    }
}
