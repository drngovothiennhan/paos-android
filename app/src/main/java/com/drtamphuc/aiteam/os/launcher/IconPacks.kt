package com.drtamphuc.aiteam.os.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import org.xmlpull.v1.XmlPullParser

/** Hình khung biểu tượng: theo máy (giữ nguyên hãng) hoặc đồng bộ cho mọi app có biểu tượng thích ứng (Android 8+). */
enum class IconShape(val id: String, val label: String) {
    SYSTEM("may", "Theo máy"), SQUIRCLE("vuong-bo", "Vuông bo"), CIRCLE("tron", "Tròn"), ROUNDED("bo-nho", "Vuông bo nhẹ")
}

/**
 * Gói biểu tượng chuẩn ADW/Nova (appfilter.xml) — đa số gói trên Play (Lawnicons, Pixel, Whicons…) đều theo chuẩn này,
 * Lawnchair và Kvaesitso cũng đọc cùng chuẩn. Gói lỗi hoặc bị gỡ thì quay về biểu tượng gốc, không văng.
 */
object IconPacks {
    private const val PREFS = "paos_launcher"
    private val THEME_INTENTS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme", "com.teslacoilsw.launcher.THEME")
    private var loadedPkg: String? = null
    private var map: Map<String, String> = emptyMap()
    private var res: Resources? = null
    @Volatile var version = 0; private set

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun current(c: Context): String = prefs(c).getString("goi_icon", "") ?: ""
    fun shape(c: Context): IconShape = IconShape.entries.firstOrNull { it.id == prefs(c).getString("hinh_icon", null) } ?: IconShape.SYSTEM
    fun choose(c: Context, pkg: String) { prefs(c).edit().putString("goi_icon", pkg).apply(); loadedPkg = null; version++ }
    fun chooseShape(c: Context, s: IconShape) { prefs(c).edit().putString("hinh_icon", s.id).apply(); version++ }

    /** Các gói biểu tượng đã cài: (tên gói, tên hiển thị). */
    fun installed(c: Context): List<Pair<String, String>> = runCatching {
        val pm = c.packageManager
        THEME_INTENTS.flatMap { a -> pm.queryIntentActivities(Intent(a), PackageManager.GET_META_DATA) }
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }.sortedBy { it.second }
    }.getOrDefault(emptyList())

    @Synchronized private fun ensure(c: Context) {
        val pkg = current(c)
        if (pkg == loadedPkg) return
        loadedPkg = pkg; map = emptyMap(); res = null
        if (pkg.isEmpty()) return
        runCatching {
            val r = c.packageManager.getResourcesForApplication(pkg)
            val m = HashMap<String, String>(2048)
            val id = r.getIdentifier("appfilter", "xml", pkg)
            val parser: XmlPullParser = if (id != 0) r.getXml(id) else {
                android.util.Xml.newPullParser().apply { setInput(r.assets.open("appfilter.xml"), "UTF-8") }
            }
            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val draw = parser.getAttributeValue(null, "drawable")
                    if (comp != null && draw != null) m[comp] = draw
                }
                ev = parser.next()
            }
            map = m; res = r
        }
    }

    /** Biểu tượng từ gói đang chọn cho một app, hoặc null nếu gói không có. */
    private fun fromPack(c: Context, app: DeviceApp): Drawable? = runCatching {
        ensure(c)
        val r = res ?: return null
        val name = map["ComponentInfo{${app.pkg}/${app.activity}}"] ?: return null
        val id = r.getIdentifier(name, "drawable", loadedPkg)
        if (id == 0) null else r.getDrawableForDensity(id, c.resources.displayMetrics.densityDpi, null)
    }.getOrNull()

    /** Ảnh biểu tượng cuối cùng (gói → hình khung → gốc). */
    fun render(c: Context, app: DeviceApp, px: Int): Bitmap? {
        val packed = fromPack(c, app)
        if (packed != null) return runCatching { packed.toBitmap(px, px, Bitmap.Config.ARGB_8888) }.getOrNull()
        val d = runCatching { c.packageManager.getActivityIcon(ComponentName(app.pkg, app.activity)) }.getOrNull() ?: return null
        val s = shape(c)
        if (s != IconShape.SYSTEM && Build.VERSION.SDK_INT >= 26 && d is AdaptiveIconDrawable) {
            return runCatching { shaped(d, px, s) }.getOrNull() ?: runCatching { d.toBitmap(px, px, Bitmap.Config.ARGB_8888) }.getOrNull()
        }
        return runCatching { d.toBitmap(px, px, Bitmap.Config.ARGB_8888) }.getOrNull()
    }

    private fun shaped(d: AdaptiveIconDrawable, px: Int, s: IconShape): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val path = Path()
        val r = RectF(0f, 0f, px.toFloat(), px.toFloat())
        when (s) {
            IconShape.CIRCLE -> path.addOval(r, Path.Direction.CW)
            IconShape.ROUNDED -> path.addRoundRect(r, px * 0.16f, px * 0.16f, Path.Direction.CW)
            else -> path.addRoundRect(r, px * 0.32f, px * 0.32f, Path.Direction.CW)
        }
        cv.clipPath(path)
        // Lớp thích ứng rộng hơn khung 1/4 mỗi phía (chuẩn 108dp/72dp).
        val inset = (px * 0.25f).toInt()
        d.background?.let { it.setBounds(-inset, -inset, px + inset, px + inset); it.draw(cv) }
        d.foreground?.let { it.setBounds(-inset, -inset, px + inset, px + inset); it.draw(cv) }
        return bmp
    }
}
