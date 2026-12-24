package com.drtamphuc.aiteam.os.ui

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Phong cách bộ biểu tượng thay đổi toàn diện khi đổi Dấu ấn PAOS. */
enum class IconStyle(val label: String) {
    SQUIRCLE_SOFT("Squircle mềm"),
    GLASS_RING("Kính nổi"),
    SEAL_STAMP("Ấn triện"),
    SOLID_PRO("Khối đậm"),
    NEON_GRADIENT("Neon AI"),
    BLOOM_CIRCLE("Tròn nở"),
}

/** Vật lý chuyển động & phản hồi chạm riêng cho từng Dấu ấn PAOS. */
enum class MotionStyle(val label: String, val damping: Float, val stiffness: Float, val pressScale: Float, val slideMs: Int) {
    SPRING_FLUID("Lò xo mượt", 0.78f, 460f, 0.965f, 220),
    SILK_CALM("Dịu nhẹ", 0.92f, 340f, 0.980f, 260),
    SNAP_PRO("Tức thì", 1.0f, 950f, 0.988f, 120),
    BOUNCY_PLAYFUL("Đàn hồi", 0.62f, 420f, 0.945f, 250),
}

/** Hệ thống hình khối, icon và hiệu ứng đồng bộ tuyệt đối cho từng Dấu ấn PAOS. */
data class SkinSpec(
    val cardDp: Int,
    val tileDp: Int,
    val dockDp: Int,
    val borderDp: Float,
    val iconStyle: IconStyle,
    val motionStyle: MotionStyle,
    val accent2: Color,
)

/** 7 bộ giao diện đồng bộ toàn diện (Màu sắc + Hình khối bo góc + Bộ Icon + Hiệu ứng chuyển động). */
enum class Skin(val id: String, val label: String, val note: String, val main: Color, val soft: Color, val paper: Color, val robot: Color) {
    TUOI_TRE("tuoi-tre", "Tươi trẻ", "Nền sáng, thẻ trắng liền khối không viền, xanh dương tươi", Color(0xFF0A6CFF), Color(0xFFE3EEFF), Color(0xFFF0F2F5), Color(0xFF38B6FF)),
    JADE("ngoc", "Ngọc PAOS", "Xanh ngọc điềm đạm · Squircle mềm · Lò xo mượt", Color(0xFF0B6B58), Color(0xFFE2EFEA), Color(0xFFF3F5F2), Color(0xFF2F8F7A)),
    LIQUID("liquid", "Liquid Glass", "Kính trong trẻo bo 28dp · Icon kính nổi · Lò xo mượt", Color(0xFF0E7490), Color(0xFFE0F2FE), Color(0xFFF4F9FC), Color(0xFF38BDF8)),
    PAPER("giay", "Giấy ấm", "Dịu mắt đọc sách · Ấn triện cổ điển · Chuyển cảnh dịu nhẹ", Color(0xFF8A5A2B), Color(0xFFF3E7D6), Color(0xFFFAF5EC), Color(0xFFD6A86B)),
    OBSIDIAN("obsidian", "Sắc nét", "Góc tinh gọn 12dp · Icon khối đậm · Phản hồi tức thì", Color(0xFF1E293B), Color(0xFFE2E8F0), Color(0xFFF8FAFC), Color(0xFF64748B)),
    AITREND("ai-trend", "Trend AI", "Tím chàm tương lai · Icon Neon chuyển sắc · Đàn hồi", Color(0xFF4F46E5), Color(0xFFE0E7FF), Color(0xFFF5F7FF), Color(0xFF818CF8)),
    HERITAGE("co", "YHCT Cổ điển", "Chu sa & thảo mộc · Ấn triện khung kép · Dịu nhẹ", Color(0xFF8E2F24), Color(0xFFF4E1DC), Color(0xFFFBF4F1), Color(0xFFC25A47));

    companion object {
        /** Bộ đã gộp chuyển sang bộ gần nhất, lựa chọn cũ của người dùng không bị mất. */
        private val GOP = mapOf("bien" to TUOI_TRE, "tim" to AITREND, "spatial-3d" to LIQUID)
        fun of(id: String?): Skin? = entries.firstOrNull { it.id == id } ?: GOP[id]
    }

    fun spec(): SkinSpec = when (this) {
        TUOI_TRE -> SkinSpec(24, 16, 28, 0f, IconStyle.SQUIRCLE_SOFT, MotionStyle.SPRING_FLUID, Color(0xFF12B886))
        JADE -> SkinSpec(24, 16, 28, 1.0f, IconStyle.SQUIRCLE_SOFT, MotionStyle.SPRING_FLUID, Color(0xFF2F8F7A))
        LIQUID -> SkinSpec(28, 20, 32, 1.2f, IconStyle.GLASS_RING, MotionStyle.SPRING_FLUID, Color(0xFF38BDF8))
        PAPER -> SkinSpec(16, 12, 20, 1.2f, IconStyle.SEAL_STAMP, MotionStyle.SILK_CALM, Color(0xFFC0844A))
        OBSIDIAN -> SkinSpec(12, 8, 14, 1.3f, IconStyle.SOLID_PRO, MotionStyle.SNAP_PRO, Color(0xFF475569))
        AITREND -> SkinSpec(24, 16, 28, 1.1f, IconStyle.NEON_GRADIENT, MotionStyle.BOUNCY_PLAYFUL, Color(0xFF9333EA))
        HERITAGE -> SkinSpec(14, 10, 18, 1.4f, IconStyle.SEAL_STAMP, MotionStyle.SILK_CALM, Color(0xFFB45309))
    }
}

enum class Mode(val id: String, val label: String) { AUTO("auto", "Theo máy"), LIGHT("sang", "Sáng"), DARK("toi", "Tối") }

/** Cỡ chữ: lớn cho người cao tuổi hoặc mắt kém. */
enum class TextSize(val id: String, val label: String, val scale: Float) {
    NORMAL("vua", "Vừa", 1f), LARGE("lon", "Lớn", 1.18f), XLARGE("rat-lon", "Rất lớn", 1.36f)
}

/** Lựa chọn giao diện, lưu trên máy và áp dụng ngay (không cần mở lại app). */
object Look {
    private const val PREFS = "giao_dien"
    var skin by mutableStateOf(Skin.JADE)
        private set
    var mode by mutableStateOf(Mode.AUTO)
        private set
    var size by mutableStateOf(TextSize.NORMAL)
        private set
    var nen by mutableStateOf(KieuNen.TU_DONG)
        private set
    /** Hiệu ứng chuyển động trong app (nền trời, robot). Tắt cho máy yếu hoặc ai không thích. */
    var hieuUngApp by mutableStateOf(true)
        private set
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        skin = Skin.of(p.getString("skin", null)) ?: Skin.JADE
        mode = Mode.entries.firstOrNull { it.id == p.getString("mode", null) } ?: Mode.AUTO
        size = TextSize.entries.firstOrNull { it.id == p.getString("size", null) } ?: TextSize.NORMAL
        nen = KieuNen.of(p.getString("nen", null))
        hieuUngApp = p.getString("hieuUngApp", "1") != "0"
    }

    private fun save(context: Context, key: String, value: String) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key, value).apply()

    // Đổi ở máy nào cũng gửi lên máy chủ để các máy khác theo.
    fun pick(context: Context, s: Skin) { if (s == Skin.TUOI_TRE && s != skin && !LinhVat.la(RobotLook.face)) RobotLook.set(context, RobotFace.HAT); skin = s; save(context, "skin", s.id); com.drtamphuc.aiteam.os.data.PrefSync.pushLook(context, "skin", s.id) }
    fun pick(context: Context, m: Mode) { mode = m; save(context, "mode", m.id); com.drtamphuc.aiteam.os.data.PrefSync.pushLook(context, "mode", m.id) }
    fun pick(context: Context, t: TextSize) { size = t; save(context, "size", t.id); com.drtamphuc.aiteam.os.data.PrefSync.pushLook(context, "size", t.id) }

    fun pick(context: Context, k: KieuNen) {
        nen = k; save(context, "nen", k.id)
        com.drtamphuc.aiteam.os.widget.OsWidget.boQuaGioiHan(); com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(context)
    }

    fun datHieuUngApp(context: Context, bat: Boolean) {
        hieuUngApp = bat; save(context, "hieuUngApp", if (bat) "1" else "0")
        // Robot trên widget cũng theo công tắc này.
        com.drtamphuc.aiteam.os.widget.OsWidget.boQuaGioiHan(); com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(context)
    }


    /** Nhận giao diện sếp đã chọn trên máy khác (bản lưu máy chủ). */
    fun syncFromServer(context: Context) = com.drtamphuc.aiteam.os.data.PrefSync.pull(context) { sk, md, sz ->
        Skin.of(sk)?.let { skin = it; save(context, "skin", it.id) }
        Mode.entries.firstOrNull { it.id == md }?.let { mode = it; save(context, "mode", it.id) }
        TextSize.entries.firstOrNull { it.id == sz }?.let { size = it; save(context, "size", it.id) }
    }

    fun scheme(dark: Boolean): ColorScheme = schemeOf(skin, dark)
    val spec: SkinSpec get() = skin.spec()
}

private fun mix(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f,
)

fun schemeOf(s: Skin, dark: Boolean): ColorScheme {
    if (s == Skin.JADE) return if (dark) JadeDark else JadeLight
    return if (!dark) lightColorScheme(
        primary = s.main, onPrimary = Color.White,
        primaryContainer = s.soft, onPrimaryContainer = mix(s.main, Color.Black, 0.4f),
        secondary = mix(s.main, Color.White, 0.2f), onSecondary = Color.White,
        secondaryContainer = s.soft, onSecondaryContainer = mix(s.main, Color.Black, 0.4f),
        tertiary = if (s == Skin.TUOI_TRE) Color(0xFFD9480F) else Brand.Seal, onTertiary = Color.White,
        background = s.paper, onBackground = Brand.Ink,
        surface = Color.White, onSurface = Brand.Ink,
        surfaceVariant = mix(s.paper, s.main, 0.07f), onSurfaceVariant = Brand.Muted,
        surfaceContainer = Color.White, surfaceContainerLow = Color.White,
        surfaceContainerHigh = mix(s.paper, s.main, 0.07f), surfaceContainerHighest = mix(s.paper, s.main, 0.12f),
        surfaceContainerLowest = Color.White,
        outline = mix(s.paper, Color.Black, 0.25f), outlineVariant = mix(s.paper, Color.Black, 0.1f),
        error = Brand.Seal, onError = Color.White,
    ) else {
        val base = mix(Color(0xFF000000), s.main, 0.03f)
        val up = mix(Color(0xFF0B0F0E), s.main, 0.06f)
        val bright = mix(s.main, Color.White, 0.45f)
        darkColorScheme(
            primary = bright, onPrimary = Color(0xFF0B0F0E),
            primaryContainer = mix(base, s.main, 0.35f), onPrimaryContainer = mix(s.soft, Color.White, 0.3f),
            secondary = mix(bright, Color.White, 0.15f), onSecondary = Color(0xFF0B0F0E),
            secondaryContainer = mix(base, s.main, 0.35f), onSecondaryContainer = mix(s.soft, Color.White, 0.3f),
            tertiary = Color(0xFFE0705A),
            background = base, onBackground = Color(0xFFE8ECEA),
            surface = up, onSurface = Color(0xFFE8ECEA),
            surfaceVariant = mix(up, Color.White, 0.05f), onSurfaceVariant = Color(0xFFA3AEA9),
            surfaceContainer = up, surfaceContainerLow = up, surfaceContainerHigh = mix(up, Color.White, 0.05f),
            surfaceContainerHighest = mix(up, Color.White, 0.1f), surfaceContainerLowest = base,
            outline = mix(base, Color.White, 0.3f), outlineVariant = mix(base, Color.White, 0.14f),
            error = Color(0xFFE0705A),
        )
    }
}
