package com.drtamphuc.aiteam.os.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import android.widget.Toast
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import java.util.Locale

/**
 * PAOS làm màn hình chính (launcher): mở khoá là vào PAOS.
 *
 * An toàn trên mọi hãng (Samsung, Xiaomi, OPPO, vivo…):
 * - Chỉ một "bí danh" HOME (PaosHome) trỏ vào OsActivity, mặc định TẮT; sếp bật trong Cài đặt.
 * - Không bao giờ chặn launcher gốc: luôn có nút mở launcher gốc và nút thôi dùng PAOS.
 * - Văng app liên tiếp khi đang làm launcher → tự tắt bí danh để máy về launcher gốc, không kẹt vòng lặp.
 */
object PaosLauncher {
    private const val PREFS = "paos_launcher"
    const val ALIAS = "com.drtamphuc.aiteam.os.PaosHome"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun alias(c: Context) = ComponentName(c.packageName, ALIAS)
    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    /** Bí danh HOME đang bật (máy có thể chọn PAOS làm màn hình chính). */
    fun aliasOn(c: Context): Boolean = runCatching {
        c.packageManager.getComponentEnabledSetting(alias(c)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

    /** PAOS đang là màn hình chính mặc định. */
    fun isDefault(c: Context): Boolean = runCatching {
        c.packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == c.packageName
    }.getOrDefault(false)

    /** Các launcher khác trên máy (bỏ PAOS và màn tạm "FallbackHome" của Cài đặt). */
    fun others(c: Context): List<ComponentName> = runCatching {
        c.packageManager.queryIntentActivities(homeIntent(), 0)
            .map { it.activityInfo }
            .filter { it.packageName != c.packageName && it.packageName != "com.android.settings" && !it.name.endsWith("FallbackHome") }
            .map { ComponentName(it.packageName, it.name) }
    }.getOrDefault(emptyList())

    /** Bật chế độ launcher: ghi nhớ launcher gốc, bật bí danh rồi mở hộp chọn màn hình chính của hệ thống. */
    fun enable(a: Activity) {
        val current = runCatching { a.packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo }.getOrNull()
        if (current != null && current.packageName != a.packageName && current.packageName != "android") {
            prefs(a).edit().putString("goc", ComponentName(current.packageName, current.name).flattenToString()).apply()
        }
        setAlias(a, true)
        prefs(a).edit().putBoolean("tu_tat", false).apply()
        askHome(a)
    }

    /** Thôi dùng PAOS làm màn hình chính và mở launcher gốc ngay. */
    fun disable(a: Activity) {
        setAlias(a, false)
        openOriginal(a)
    }

    private fun setAlias(c: Context, on: Boolean) = runCatching {
        c.packageManager.setComponentEnabledSetting(
            alias(c),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    /** Hỏi hệ thống chọn PAOS làm màn hình chính: Android 10+ dùng hộp vai trò HOME, máy cũ hoặc hãng chặn thì mở Cài đặt. */
    fun askHome(a: Activity) {
        if (Build.VERSION.SDK_INT >= 29) {
            val ok = runCatching {
                val rm = a.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    @Suppress("DEPRECATION")
                    a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 7101)
                    true
                } else rm?.isRoleHeld(RoleManager.ROLE_HOME) == true
            }.getOrDefault(false)
            if (ok) return
        }
        openHomeSettings(a)
    }

    fun openHomeSettings(c: Context) {
        val tries = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in tries) {
            try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
        }
    }

    /** Mở launcher gốc một lần (không đổi màn hình chính mặc định). */
    fun openOriginal(c: Context) {
        val saved = prefs(c).getString("goc", null)?.let { ComponentName.unflattenFromString(it) }
        val list = others(c)
        val target = saved?.takeIf { s -> list.any { it == s } } ?: list.firstOrNull()
        if (target == null) {
            Toast.makeText(c, "Máy không có launcher nào khác", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            c.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            openHomeSettings(c)
        }
    }

    /** Gọi trong bộ bắt lỗi văng app: 3 lần văng trong 3 phút khi đang làm launcher → tự tắt để máy về launcher gốc. */
    fun onCrash(c: Context) {
        runCatching {
            if (!aliasOn(c)) return
            val p = prefs(c)
            val now = System.currentTimeMillis()
            val recent = (p.getString("vang", "") ?: "").split(',').mapNotNull { it.toLongOrNull() }.filter { now - it < 3 * 60_000 } + now
            p.edit().putString("vang", recent.takeLast(5).joinToString(",")).commit()
            if (recent.size >= 3) {
                setAlias(c, false)
                p.edit().putBoolean("tu_tat", true).putString("vang", "").commit()
            }
        }
    }

    /** Lần trước PAOS văng liên tục nên đã tự trả về launcher gốc (hiện thông báo một lần trong Cài đặt). */
    fun autoTurnedOff(c: Context): Boolean = prefs(c).getBoolean("tu_tat", false)
    fun clearAutoTurnedOff(c: Context) = prefs(c).edit().putBoolean("tu_tat", false).apply()
}

/** Một ứng dụng cài trên máy (mục có biểu tượng ở launcher). */
data class DeviceApp(val pkg: String, val activity: String, val label: String) {
    val key get() = "$pkg/$activity"
}

/** Danh sách ứng dụng trên máy, biểu tượng và mục ghim vào PAOS. */
object DeviceApps {
    private const val PREFS = "paos_launcher"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val icons = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun list(c: Context): List<DeviceApp> = runCatching {
        val collator = Collator.getInstance(Locale.forLanguageTag("vi-VN"))
        c.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .asSequence()
            .map { it to it.activityInfo }
            .filter { (_, ai) -> ai.packageName != c.packageName }
            .map { (ri, ai) -> DeviceApp(ai.packageName, ai.name, runCatching { ri.loadLabel(c.packageManager).toString() }.getOrDefault(ai.packageName)) }
            .distinctBy { it.key }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
            .toList()
    }.getOrDefault(emptyList())

    /** Biểu tượng (gói biểu tượng / hình khung sếp chọn, thu về [px]); app vừa gỡ hoặc gói lỗi thì trả null, không văng. */
    fun icon(c: Context, app: DeviceApp, px: Int = 144): Bitmap? {
        val key = "${app.key}#${IconPacks.version}"
        icons.get(key)?.let { return it }
        val bmp = IconPacks.render(c, app, px) ?: return null
        icons.put(key, bmp)
        return bmp
    }

    /**
     * Mở app; có [source] (khung biểu tượng trên màn hình) thì phóng to từ đúng chỗ biểu tượng như launcher gốc.
     * Ghi số lần mở để xếp mục "Hay dùng".
     */
    fun launch(c: Context, app: DeviceApp, source: android.view.View? = null, bounds: android.graphics.Rect? = null): Boolean = try {
        // App vừa gỡ hoặc bị tắt: báo nhẹ, không văng (getActivityInfo ném NameNotFoundException).
        c.packageManager.getActivityInfo(ComponentName(app.pkg, app.activity), 0)
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.pkg, app.activity))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val opts = if (source != null && bounds != null && bounds.width() > 0) runCatching {
            android.app.ActivityOptions.makeClipRevealAnimation(source, bounds.left, bounds.top, bounds.width(), bounds.height()).toBundle()
        }.getOrNull() else null
        intent.sourceBounds = bounds
        try { c.startActivity(intent, opts) } catch (e: ActivityNotFoundException) { throw e } catch (e: SecurityException) { throw e } catch (_: Exception) { c.startActivity(intent) }
        countLaunch(c, app)
        ChamTin.daMo(app.pkg)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        Toast.makeText(c, "Không mở được ${app.label} (có thể đã gỡ)", Toast.LENGTH_SHORT).show(); false
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(c, "Không mở được ${app.label} (có thể đã gỡ)", Toast.LENGTH_SHORT).show(); false
    } catch (_: SecurityException) {
        Toast.makeText(c, "Máy không cho mở ${app.label} từ đây", Toast.LENGTH_SHORT).show(); false
    }

    private fun countLaunch(c: Context, app: DeviceApp) = runCatching {
        val p = c.applicationContext.getSharedPreferences("paos_dem_mo", Context.MODE_PRIVATE)
        val k = khungGio(java.time.LocalTime.now().hour) + app.key
        p.edit().putInt(app.key, p.getInt(app.key, 0) + 1).putInt(k, p.getInt(k, 0) + 1).putLong("t:" + app.key, System.currentTimeMillis()).apply()
    }

    /** Khung ba giờ, để sáng gợi ý ứng dụng hay mở buổi sáng. */
    fun khungGio(gio: Int) = "h${gio / 3}:"
    /** Điểm một ứng dụng: số lần mở, lâu không mở thì giảm, hay mở đúng khung giờ này thì tăng tới bốn lần. */
    fun diem(lan: Int, lanKhung: Int, ngay: Double): Double = if (lan <= 0) 0.0 else lan / (1.0 + ngay / 7.0) * (1.0 + 3.0 * lanKhung.coerceAtMost(lan) / lan)

    /** Hay dùng: xếp theo [diem] ở khung giờ hiện tại. */
    fun frequent(c: Context, apps: List<DeviceApp>, n: Int): List<DeviceApp> = runCatching {
        val p = c.applicationContext.getSharedPreferences("paos_dem_mo", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis(); val khung = khungGio(java.time.LocalTime.now().hour)
        apps.map { a ->
            val cnt = p.getInt(a.key, 0)
            val days = (now - p.getLong("t:" + a.key, 0L)) / 86_400_000.0
            a to diem(cnt, p.getInt(khung + a.key, 0), days)
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(n).map { it.first }
    }.getOrDefault(emptyList())

    fun hidden(c: Context): Set<String> = (prefs(c).getString("an", "") ?: "").split('|').filter { it.isNotBlank() }.toSet()
    fun hide(c: Context, app: DeviceApp, on: Boolean) {
        val cur = hidden(c).toMutableSet()
        if (on) cur.add(app.key) else cur.remove(app.key)
        prefs(c).edit().putString("an", cur.joinToString("|")).apply()
    }

    /** Gỡ app (hệ thống hỏi lại sếp, PAOS không tự gỡ). */
    fun uninstall(c: Context, app: DeviceApp) = runCatching {
        c.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openInfo(c: Context, app: DeviceApp) = runCatching {
        c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun pinned(c: Context): List<String> = (prefs(c).getString("ghim", "") ?: "").split('|').filter { it.isNotBlank() }
    fun isPinned(c: Context, app: DeviceApp) = app.key in pinned(c)
    fun pin(c: Context, app: DeviceApp, on: Boolean) {
        val cur = pinned(c).toMutableList()
        cur.remove(app.key)
        if (on) cur.add(app.key)
        prefs(c).edit().putString("ghim", cur.takeLast(24).joinToString("|")).apply()
    }
}

/**
 * Chống bị "dọn" trên máy Trung Quốc/Hàn: Xiaomi, OPPO/realme, vivo, Huawei, Samsung hay tự tắt app nền,
 * làm launcher/thanh vuốt khởi động lại. Mở đúng màn cấp quyền của từng hãng; không có thì mở trang thông tin app.
 */
object OemTweaks {
    private val AUTOSTART = listOf(
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
        "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity",
    )

    val brand: String get() = (Build.MANUFACTURER ?: "").lowercase()
    /** Hãng có màn "Tự khởi động"/"Ứng dụng không ngủ" riêng. */
    fun hasAutostartScreen(c: Context): Boolean = AUTOSTART.any { (p, a) -> resolvable(c, p, a) }

    private fun resolvable(c: Context, p: String, a: String) = runCatching {
        c.packageManager.resolveActivity(Intent().setComponent(ComponentName(p, a)), 0) != null
    }.getOrDefault(false)

    fun openAutostart(c: Context) {
        for ((p, a) in AUTOSTART) {
            if (!resolvable(c, p, a)) continue
            try { c.startActivity(Intent().setComponent(ComponentName(p, a)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
        }
        runCatching { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun batteryFree(c: Context): Boolean = runCatching {
        (c.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(c.packageName)
    }.getOrDefault(true)

    fun askBattery(c: Context) {
        try {
            c.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            runCatching { c.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

/**
 * Điều hướng hệ thống: đổi 3 phím ảo ↔ cử chỉ toàn màn hình của máy.
 * Android chỉ cho app ghi cài đặt này khi được cấp WRITE_SECURE_SETTINGS (một lần, qua adb).
 * Chưa cấp quyền thì chỉ mở trang cài đặt của máy, hoặc ẩn phím ảo ngay trong PAOS (vuốt mép đáy để gọi lại).
 */
object SystemNav {
    const val ADB_GRANT = "adb shell pm grant com.drtamphuc.aiteam android.permission.WRITE_SECURE_SETTINGS"
    private const val P = "paos_launcher"

    fun canWrite(c: Context): Boolean =
        c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == android.content.pm.PackageManager.PERMISSION_GRANTED

    private val xiaomi get() = Build.MANUFACTURER.equals("xiaomi", true) || Build.MANUFACTURER.equals("redmi", true) || Build.MANUFACTURER.equals("poco", true)

    /** true = đang dùng cử chỉ; null = không đọc được. */
    fun gestureOn(c: Context): Boolean? = runCatching {
        if (xiaomi) Settings.Global.getInt(c.contentResolver, "force_fsg_nav_bar", 0) == 1
        else Settings.Secure.getInt(c.contentResolver, "navigation_mode", 0) == 2
    }.getOrNull()

    fun setGesture(c: Context, on: Boolean): Boolean = runCatching {
        if (!canWrite(c)) return false
        if (xiaomi) {
            Settings.Global.putInt(c.contentResolver, "force_fsg_nav_bar", if (on) 1 else 0)
            if (on) Settings.Global.putInt(c.contentResolver, "hide_gesture_line", 0)
        } else {
            Settings.Secure.putInt(c.contentResolver, "navigation_mode", if (on) 2 else 0)
        }
        true
    }.getOrDefault(false)

    fun openSettings(c: Context) {
        val tries = listOf(
            Intent().setClassName("com.android.settings", "com.android.settings.Settings\$NavigationModeSettingsActivity"),
            Intent("android.settings.NAVIGATION_MODE_SETTINGS"),
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in tries) {
            try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
        }
    }

    /** Đã bỏ tính năng "ẩn thanh 3 phím" (gây chồng thanh điều hướng lên giao diện). Luôn trả false. */
    fun hideKeys(c: Context): Boolean = false
    fun setHideKeys(c: Context, on: Boolean) { c.getSharedPreferences(P, Context.MODE_PRIVATE).edit().remove("an_phim").apply() }

    /** Có quyền ghi cài đặt bảo mật thì tự bật Trợ năng PAOS (không phải vào menu máy). */
    fun enableA11y(c: Context): Boolean = runCatching {
        if (com.drtamphuc.aiteam.os.Edition.congKhai(c) || !canWrite(c)) return false
        val me = "${c.packageName}/com.drtamphuc.aiteam.AIAccessibilityService"
        val cur = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        if (!cur.split(':').contains(me)) Settings.Secure.putString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, if (cur.isBlank()) me else "$cur:$me")
        Settings.Secure.putInt(c.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        true
    }.getOrDefault(false)

    /** Không để máy giữ ảnh chụp màn hình PAOS ở danh sách "ứng dụng gần đây" (riêng tư, hết ảnh ma khi chuyển app). */
    fun noSnapshot(c: Context): Boolean = c.getSharedPreferences(P, Context.MODE_PRIVATE).getBoolean("khong_luu_anh", true)
    fun setNoSnapshot(c: Context, on: Boolean) { c.getSharedPreferences(P, Context.MODE_PRIVATE).edit().putBoolean("khong_luu_anh", on).apply() }
    fun applySnapshot(a: android.app.Activity) {
        if (Build.VERSION.SDK_INT >= 33) runCatching { a.setRecentsScreenshotEnabled(!noSnapshot(a)) }
    }

    /** Dọn trạng thái cũ: luôn để thanh điều hướng của máy hiện bình thường, PAOS chừa chỗ bằng insets. */
    fun applyImmersive(a: android.app.Activity) {
        runCatching { androidx.core.view.WindowCompat.getInsetsController(a.window, a.window.decorView).show(androidx.core.view.WindowInsetsCompat.Type.navigationBars()) }
    }
}
