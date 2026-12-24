package com.drtamphuc.aiteam.os.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.drtamphuc.aiteam.MainWebActivity
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.WidgetApiClient

/**
 * PAOS: bảng màu chung với bản web/PWA/EXE (public/vendor/paos.css). Không theo màu hình nền máy,
 * để mọi phiên bản nhìn giống nhau. Giấy xanh nhạt, mực xanh đen, ngọc làm màu chính,
 * chu sa chỉ dành cho con dấu PAOS, ghi âm và cảnh báo.
 */
object Brand {
    val Jade = Color(0xFF0B6B58)
    val Jade2 = Color(0xFF2F8F7A)
    val Soft = Color(0xFFE2EFEA)
    val Paper = Color(0xFFF3F5F2)
    val Well = Color(0xFFEAEEEA)
    val Ink = Color(0xFF16201C)
    val Muted = Color(0xFF5A6762)
    val Line = Color(0xFFDCE2DE)
    val Seal = Color(0xFFB3402A)
    val Ok = Color(0xFF2F7D4F)
    val Warn = Color(0xFF9A5F17)
    val Err = Seal
}

internal val JadeLight = lightColorScheme(
    primary = Brand.Jade, onPrimary = Color.White,
    primaryContainer = Brand.Soft, onPrimaryContainer = Color(0xFF07473B),
    secondary = Brand.Jade2, onSecondary = Color.White,
    secondaryContainer = Brand.Soft, onSecondaryContainer = Color(0xFF07473B),
    tertiary = Brand.Seal, onTertiary = Color.White,
    background = Brand.Paper, onBackground = Brand.Ink,
    surface = Color.White, onSurface = Brand.Ink,
    surfaceVariant = Brand.Well, onSurfaceVariant = Brand.Muted,
    surfaceContainer = Color.White, surfaceContainerLow = Color.White, surfaceContainerHigh = Brand.Well,
    surfaceContainerHighest = Color(0xFFE1E7E2), surfaceContainerLowest = Color.White,
    outline = Color(0xFFB9C3BE), outlineVariant = Brand.Line,
    error = Brand.Seal, onError = Color.White,
)

internal val JadeDark = darkColorScheme(
    primary = Color(0xFF4CBFA0), onPrimary = Color(0xFF062019),
    primaryContainer = Color(0xFF173129), onPrimaryContainer = Color(0xFFCDEFE4),
    secondary = Color(0xFF6FD0B5), onSecondary = Color(0xFF062019),
    secondaryContainer = Color(0xFF173129), onSecondaryContainer = Color(0xFFCDEFE4),
    tertiary = Color(0xFFE0705A),
    // True OLED Dark: nền đen tuyệt đối (đỡ chói khi trực đêm, tiết kiệm pin AMOLED), bề mặt phân cấp bằng độ sáng.
    background = Color(0xFF000000), onBackground = Color(0xFFE6ECE9),
    surface = Color(0xFF0D1311), onSurface = Color(0xFFE6ECE9),
    surfaceVariant = Color(0xFF141D1A), onSurfaceVariant = Color(0xFF9AA8A2),
    surfaceContainer = Color(0xFF0D1311), surfaceContainerLow = Color(0xFF0D1311), surfaceContainerHigh = Color(0xFF141D1A),
    surfaceContainerHighest = Color(0xFF1B2622), surfaceContainerLowest = Color(0xFF000000),
    outline = Color(0xFF34413C), outlineVariant = Color(0x1FFFFFFF),
    error = Color(0xFFE0705A),
)

/** Be Vietnam Pro: font thiết kế cho tiếng Việt, dùng chung với bản web. */
val Bvp = FontFamily(
    Font(R.font.bvp_regular, FontWeight.Normal),
    Font(R.font.bvp_medium, FontWeight.Medium),
    Font(R.font.bvp_semibold, FontWeight.SemiBold),
    Font(R.font.bvp_bold, FontWeight.Bold),
)

private val PaosType = Typography().let { t ->
    fun TextStyle.f() = copy(fontFamily = Bvp)
    // Be Vietnam Pro nhìn nhỏ hơn phông của máy ở cùng cỡ, nên mọi bậc chữ nhỏ được nâng lên.
    fun TextStyle.co(a: Float, b: Float) = copy(fontSize = a.sp, lineHeight = b.sp, letterSpacing = 0.sp)
    Typography(
        displayLarge = t.displayLarge.f(), displayMedium = t.displayMedium.f(),
        displaySmall = t.displaySmall.f().copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.f(), headlineMedium = t.headlineMedium.f().copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = t.headlineSmall.f().copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = t.titleLarge.f().copy(fontWeight = FontWeight.SemiBold), titleMedium = t.titleMedium.f().co(17.5f, 25f).copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.f().co(16f, 23f).copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.f().co(17f, 25f), bodyMedium = t.bodyMedium.f().co(15.5f, 22.5f), bodySmall = t.bodySmall.f().co(14f, 20f),
        labelLarge = t.labelLarge.f().co(15.5f, 21f).copy(fontWeight = FontWeight.SemiBold), labelMedium = t.labelMedium.f().co(14f, 19f), labelSmall = t.labelSmall.f().co(13f, 18f),
    )
}

/** Bo góc đồng tâm mềm mại (M3 Expressive): khối lớn 22–30dp, nút và ô nhập 14dp, nhãn nhỏ 8dp. */
private val BrandShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp), large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(30.dp),
)

/** Hành động quay lại màn hình trước (cung cấp từ OsActivity cho các màn hình con). */
val LocalBack = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

/** Bật/tắt hiệu ứng chuyển động theo PerfProfile thực của phần cứng (tự giảm khi máy nóng hoặc tiết kiệm pin). */
val LocalAnimations = androidx.compose.runtime.compositionLocalOf { true }

@Composable
fun OsTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    Look.load(context)
    // Mở app là lấy giao diện sếp đã chọn trên máy khác (lưu ở máy chủ).
    androidx.compose.runtime.LaunchedEffect(Unit) { Look.syncFromServer(context) }
    val dark =when (Look.mode) { Mode.AUTO -> isSystemInDarkTheme(); Mode.LIGHT -> false; Mode.DARK -> true }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val mayChoPhep = androidx.compose.runtime.remember {
        runCatching { com.drtamphuc.aiteam.os.device.Hardware.snapshot(context).profile.animations }.getOrDefault(true)
    }
    // Máy cho phép VÀ người dùng không tắt trong Kiểu nền → mới chạy hiệu ứng.
    val animations = mayChoPhep && Look.hieuUngApp
    // Cỡ chữ do sếp chọn nhân thêm vào cỡ chữ của hệ điều hành; màn hẹp thì thu cả giao diện để không nhảy hàng.
    val chu = density.fontScale * Look.size.scale
    // Người dùng đã chọn chữ lớn thì không thu giao diện lại nữa, kẻo chữ vừa phóng lên lại nhỏ đi.
    val thu = if (Look.size == TextSize.NORMAL) BoCuc.thu(LocalConfiguration.current.screenWidthDp, chu) else 1f
    val spec = Look.spec
    val dynShapes = Shapes(
        extraSmall = RoundedCornerShape((spec.tileDp - 4).coerceAtLeast(6).dp),
        small = RoundedCornerShape(spec.tileDp.dp),
        medium = RoundedCornerShape(spec.cardDp.dp),
        large = RoundedCornerShape((spec.cardDp + 4).dp),
        extraLarge = RoundedCornerShape(spec.dockDp.dp),
    )
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density * thu, chu),
        LocalAnimations provides animations,
    ) {
        MaterialTheme(colorScheme = Look.scheme(dark), typography = PaosType, shapes = dynShapes, content = content)
    }
}

/** Con dấu PAOS: hai hàng chữ trong ô vuông chu sa, theo lối ấn triện (giống bản web). */
@Composable
fun Seal(size: Dp = 34.dp) {
    Box(
        Modifier.size(size).background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(size * 0.26f))
            .border(2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(size * 0.26f)),
        contentAlignment = Alignment.Center,
    ) {
        val st = TextStyle(fontFamily = Bvp, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.31f).sp, lineHeight = (size.value * 0.34f).sp, letterSpacing = 0.6.sp, color = Color.White, textAlign = TextAlign.Center)
        Text("PA\nOS", style = st)
    }
}

/** Khối thu gọn: một dòng tiêu đề + tóm tắt, chạm để mở chi tiết. Dùng cho thông tin dài. */
@Composable
fun Fold(title: String, summary: String, startOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(startOpen) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { open = !open }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (summary.isNotEmpty()) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Lu(if (open) R.drawable.lu_chevron_down else R.drawable.lu_chevron_right, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(open) { Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content) }
    }
}

/** Icon Lucide dùng chung với bản web (res/drawable/lu_*.xml sinh từ public/vendor/lucide-sprite.svg). */
@Composable
fun Lu(@DrawableRes id: Int, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, label: String? = null) =
    Icon(painterResource(id), contentDescription = label, modifier = modifier, tint = tint)

/** Màn hình rộng (máy tính bảng, điện thoại xoay ngang): từ 600dp trở lên. */
@Composable
fun isWide(): Boolean = LocalConfiguration.current.screenWidthDp >= 600

/** Điện thoại xoay ngang (thấp dưới 480dp): bố cục rộng nhưng chiều cao ít, mọi cột phải cuộn được. */
@Composable
fun isThap(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/** Màn hình ngoài điện thoại gập (OPPO Find N6, Galaxy Z Fold 8 — hẹp ≤ 360dp): thu gọn lề và chữ để không bị cắt. */
@Composable
fun isHep(): Boolean = LocalConfiguration.current.screenWidthDp <= 360

/** Biểu tượng đồng bộ theo Dấu ấn PAOS: thay đổi hình khối, viền, chất liệu kính/ấn triện/khối đậm/neon theo bộ giao diện đang chọn. */
@Composable
fun PaosIconBadge(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    /** Chỉ đặt khi cần xem thử kiểu của một bộ giao diện; bình thường mọi nơi dùng chung hình màu. */
    style: IconStyle? = null,
    accent2: Color = Look.spec.accent2,
) {
    if (style == null) return NenIcon(icon, tint, size, modifier)
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
    when (style) {
        IconStyle.SQUIRCLE_SOFT -> Box(
            modifier.size(size).background(tint.copy(alpha = if (isDark) 0.22f else 0.13f), RoundedCornerShape(size * 0.32f)),
            contentAlignment = Alignment.Center,
        ) { Lu(icon, Modifier.size(iconSize), tint = tint) }
        IconStyle.GLASS_RING -> Box(
            modifier.size(size)
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(tint.copy(alpha = if (isDark) 0.28f else 0.18f), accent2.copy(alpha = if (isDark) 0.14f else 0.08f)),
                    ),
                    RoundedCornerShape(size * 0.38f),
                )
                .border(1.2.dp, tint.copy(alpha = if (isDark) 0.45f else 0.35f), RoundedCornerShape(size * 0.38f)),
            contentAlignment = Alignment.Center,
        ) { Lu(icon, Modifier.size(iconSize), tint = tint) }
        IconStyle.SEAL_STAMP -> Box(
            modifier.size(size)
                .background(tint.copy(alpha = if (isDark) 0.16f else 0.08f), RoundedCornerShape(size * 0.22f))
                .border(1.4.dp, tint.copy(alpha = 0.65f), RoundedCornerShape(size * 0.22f)),
            contentAlignment = Alignment.Center,
        ) { Lu(icon, Modifier.size(iconSize), tint = tint) }
        IconStyle.SOLID_PRO -> Box(
            modifier.size(size).background(tint, RoundedCornerShape(size * 0.22f)),
            contentAlignment = Alignment.Center,
        ) { Lu(icon, Modifier.size(iconSize), tint = Color.White) }
        IconStyle.NEON_GRADIENT -> Box(
            modifier.size(size).background(
                androidx.compose.ui.graphics.Brush.linearGradient(listOf(tint, accent2)),
                RoundedCornerShape(size * 0.34f),
            ),
            contentAlignment = Alignment.Center,
        ) { Lu(icon, Modifier.size(iconSize), tint = Color.White) }
        IconStyle.BLOOM_CIRCLE -> Box(
            modifier.size(size)
                .background(tint.copy(alpha = if (isDark) 0.26f else 0.16f), androidx.compose.foundation.shape.CircleShape)
                .border(1.dp, accent2.copy(alpha = 0.35f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center,
        ) { Lu(icon, Modifier.size(iconSize), tint = tint) }
    }
}

/** Chữ ký PAOS dùng chung: dấu triện, tiêu đề rõ và một dòng mô tả ngắn gọn không bao giờ cắt chữ. */
@Composable
fun PaosPageHeading(title: String, modifier: Modifier = Modifier) {
    val spec = Look.spec
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val hinh = hinhTrang(title)
        if (hinh == null) PaosRobot(RobotState.IDLE, 38.dp, animate = false) { OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) }
        else Box(Modifier.size(50.dp, 48.dp)) { // hình của trang, linh vật ngồi ở góc: chạm linh vật vẫn sang Trợ lý
            HinhApp(hinh, 42.dp, Modifier.align(Alignment.CenterStart))
            Box(Modifier.align(Alignment.BottomEnd)) { PaosRobot(RobotState.IDLE, 24.dp, animate = false) { OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) } }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            // Tên màn dài thì thu chữ và xuống dòng, không cắt "…".
            // Tên ngắn mà phải xuống dòng (chữ hệ thống lớn, có nút bên cạnh) thì thu dần cho nằm gọn một dòng.
            var bac by androidx.compose.runtime.remember(title) { androidx.compose.runtime.mutableIntStateOf(if (title.length > 16) 1 else 0) }
            Text(title, style = when (bac) { 0 -> MaterialTheme.typography.headlineSmall; 1 -> MaterialTheme.typography.titleLarge; else -> MaterialTheme.typography.titleMedium }, maxLines = 2, overflow = TextOverflow.Ellipsis, onTextLayout = { if (it.lineCount > 1 && bac < 2 && title.length <= 16) bac++ })
            val phu = LoiPaos.duoiTen(title)
            if (phu != null) Text(
                phu,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Chạm lại ô đang chọn ở thanh dưới (chạm 2 lần) → màn đang mở cuộn về đầu trang. */
// Ca thật 21/12 "lúc được lúc không": bản cũ so dem với giá trị nhớ lúc dựng màn; chạm 2 lần từ màn con (hoặc chạm nhanh
// khi màn mới còn đang chuyển cảnh) thì màn gốc dựng SAU lần tăng → tưởng đã xử lý → không cuộn. Nay dùng mốc thời gian:
// màn nào dựng/nhận tín hiệu trong 1,5 s sau yêu cầu đều cuộn về đầu; màn mở bình thường về sau thì không.
object VeDau {
    var dem by androidx.compose.runtime.mutableIntStateOf(0)
    @Volatile var luc = 0L
    const val HIEU_LUC_MS = 1500L
    fun yeuCau() { luc = android.os.SystemClock.uptimeMillis(); dem++ }
    fun vuaYeuCau(): Boolean = luc > 0L && android.os.SystemClock.uptimeMillis() - luc < HIEU_LUC_MS
}

@Composable
fun CuonVeDau(state: androidx.compose.foundation.lazy.LazyListState) {
    val d = VeDau.dem
    androidx.compose.runtime.LaunchedEffect(d) {
        if (!VeDau.vuaYeuCau()) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        runCatching { state.scrollToItem(0) }
    }
}

@Composable
fun CuonVeDau(state: androidx.compose.foundation.ScrollState) {
    val d = VeDau.dem
    androidx.compose.runtime.LaunchedEffect(d) {
        if (!VeDau.vuaYeuCau()) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        runCatching { state.scrollTo(0) }
    }
}

/** Đầu trang DUY NHẤT của mọi màn: quay lại, dấu triện, tên màn, việc riêng của màn, micro. Đừng vẽ riêng ở từng màn. */
@Composable
fun DauTrang(title: String, mic: Boolean = true, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}) {
    val back = LocalBack.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (back != null) androidx.compose.material3.IconButton(onClick = back, modifier = Modifier.size(40.dp)) {
            Lu(R.drawable.lu_arrow_left, Modifier.size(22.dp), label = "Quay lại")
        }
        PaosPageHeading(title, Modifier.weight(1f))
        actions()
        // Mic ở mọi màn hình: chạm là vào Trợ lý và nghe ngay. Màn có ô nhập kèm micro riêng thì tắt.
        if (mic && OsNav.go != null) Surface(
            onClick = { OsNav.listen() },
            shape = androidx.compose.foundation.shape.CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            modifier = Modifier.size(42.dp).paosPressScale(enabled = true, haptic = true),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Lu(R.drawable.lu_mic, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer, label = "Nói lệnh với PAOS")
            }
        }
    }
}

@Composable
fun Page(
    title: String?,
    state: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    headerActions: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    // Máy tính bảng: mở rộng khung làm việc tối đa 1120dp để lưới Bento 2–3 khối hiển thị thoáng, không lãng phí viền.
    val width = LocalConfiguration.current.screenWidthDp
    val side = if (width > 1168) ((width - 1120) / 2).dp else if (isWide()) 20.dp else 16.dp
    CuonVeDau(state)
    LazyColumn(
        Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(start = side, end = side, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (title != null) item {
            DauTrang(title) { headerActions?.invoke(this) }
        }
        content()
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
    val body: @Composable ColumnScope.() -> Unit = {
        // Bố cục chuẩn ColorOS 15 / One UI 7: bỏ vạch màu dọc lệch tông (xanh/tím/cam) ở mép trái,
        // giữ 1 bề mặt đồng nhất tuyệt đối với lề 16dp cân đối 4 cạnh trên toàn hệ thống.
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
    // Đồng bộ toàn hệ thống chuẩn ColorOS 15 / One UI 7 + hình khối tự động theo Dấu ấn PAOS:
    val spec = Look.spec
    val cardBg = if (isDark) Color(0xFF121A17) else Color(0xFFFFFFFF)
    val colors = CardDefaults.cardColors(containerColor = cardBg)
    val border = if (spec.borderDp <= 0f) null else BorderStroke(spec.borderDp.dp, if (isDark) Color.White.copy(alpha = 0.09f) else cs.outlineVariant.copy(alpha = 0.55f))
    val elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    val shape = RoundedCornerShape(spec.cardDp.dp)
    if (LocalNenXuyen.current) {
        val trong = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = cs.onSurface)
        val m = modifier.fillMaxWidth().clip(shape).nenKinh(cardBg.copy(alpha = com.drtamphuc.aiteam.os.launcher.NenMan.dac(.9f)))
        val trongThe: @Composable ColumnScope.() -> Unit = { val cot = this; ChuTrenThe(LocalChuNen.current) { cot.body() } }
        if (onClick == null) Card(m, shape, trong, elevation = elevation, content = trongThe)
        else Card(onClick, m, shape = shape, colors = trong, elevation = elevation, content = trongThe)
        return
    }
    if (onClick == null) Card(modifier.fillMaxWidth(), shape, colors, elevation = elevation, border = border, content = body)
    else Card(onClick, modifier.fillMaxWidth().paosPressScale(enabled = true, haptic = true), shape = shape, colors = colors, elevation = elevation, border = border, content = body)
}

/** Các khu của Đội AI trên máy chủ: mở ngay trong app (cửa sổ PAOS), cần mạng. */
fun openWeb(context: Context, path: String) {
    // Bản thường không có máy chủ: chỉ cách tự dựng, không đưa người dùng tới trang đăng nhập của người khác (sếp dặn 24/12).
    if (com.drtamphuc.aiteam.os.Edition.congKhai(context) && com.drtamphuc.aiteam.os.Edition.chuan(context)) { CanKetNoi.ten = "Cần máy chủ riêng"; return }
    context.startActivity(
        Intent(context, MainWebActivity::class.java).setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse(WidgetApiClient.getOrigin(context) + path))
            .apply { if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
    )
}

fun size(bytes: Long): String = "%.1f GB".format(bytes / 1_073_741_824.0)

/** Cuộn tới cuối danh sách (tin mới nhất), kể cả khi mục cuối rất cao. */
suspend fun androidx.compose.foundation.lazy.LazyListState.cuonXuongCuoi() {
    val cuoi = (layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
    runCatching { animateScrollToItem(cuoi, Int.MAX_VALUE / 2) }
}

/** Ô tìm nào cũng dùng hàm này: không cần gõ dấu, không cần đúng thứ tự từ, tên tệp có gạch dưới vẫn khớp. */
/** Tên tệp để đọc: bỏ gạch dưới, gạch nối giữa chữ và đuôi tệp; ngày tháng giữ nguyên. Tên thật của tệp không đổi. */
internal fun tenTepDoc(ten: String): String {
    val goc = ten.substringBeforeLast('.', ten).ifBlank { return ten }
    if (goc.none { it == '_' || it == '-' }) return ten
    val t = goc.replace('_', ' ').replace(Regex("(?<=\\p{L})-(?=[\\p{L}\\d])|(?<=\\d)-(?=\\p{L})"), " ").replace(Regex("\\s+"), " ").trim()
    return demDau(t.replace(Regex("\\b(20\\d\\d)-(\\d\\d)-(\\d\\d)\\b"), "$3/$2/$1")).replaceFirstChar { it.uppercase() }.ifBlank { ten }
}

/** Tên do PAOS tự đặt không dấu: trả dấu cho các cụm chắc chắn, bỏ đuôi mã ngẫu nhiên (vd. "mxzvqepw3"). */
private val CUM_DAU = listOf("hop cuoc hop" to "cuộc họp", "hop online" to "họp online", "buoi hoc" to "buổi học", "he thong hoa" to "hệ thống hoá", "tom tat" to "tóm tắt", "ghi chu" to "ghi chú", "bao cao" to "báo cáo",
    "ke hoach" to "kế hoạch", "de cuong" to "đề cương", "bai giang" to "bài giảng", "cong van" to "công văn", "to trinh" to "tờ trình", "don xin nghi phep" to "đơn xin nghỉ phép", "chan doan hinh anh" to "chẩn đoán hình ảnh",
    "ngoai co so" to "ngoại cơ sở", "noi co so" to "nội cơ sở", "de on tap" to "đề ôn tập", "on thi" to "ôn thi", "on tap" to "ôn tập", "chi tieu" to "chi tiêu", "thoi khoa bieu" to "thời khoá biểu")
private fun demDau(s: String): String {
    var r = s.replace(Regex(" (?=[a-z0-9]*[0-9])(?=[a-z0-9]*[a-z])[a-z0-9]{7,12}$"), "")
    CUM_DAU.forEach { (k, d) -> r = r.replace(Regex("(?i)(?<![\\p{L}])$k(?![\\p{L}])")) { m -> if (m.value[0].isUpperCase()) d.replaceFirstChar { it.uppercase() } else d } }
    r = r.replace(Regex("(?<=\\d )ngay\\b"), "ngày")
    return r.replace(Regex("\\b(i{2,3}|iv)\\b")) { it.value.uppercase() }
}
/** Tên nhóm tài liệu trên máy chủ đổi thành chữ người dùng đọc được. */
internal fun tenNhomTaiLieu(ma: String): String = when (ma.lowercase()) {
    "nap" -> "Tài liệu đã nạp"; "bai-giang" -> "Bài giảng"; "chung" -> "Tài liệu chung"; "giao-trinh" -> "Giáo trình"; "duoc-dien" -> "Dược điển"; "yhct" -> "Y học cổ truyền"
    else -> if (ma.any { it in "-_" }) tenTepDoc(ma) else ma.replaceFirstChar { it.uppercase() }
}

internal fun khopTim(cau: String, vararg noi: String): Boolean {
    fun gon(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd').replace('Đ', 'D').lowercase().replace(Regex("[_\\-.]+"), " ")
    val tu = gon(cau).split(' ').filter { it.isNotBlank() }
    if (tu.isEmpty()) return true
    val n = gon(noi.joinToString(" "))
    return tu.all { it in n }
}

/** Nút ⋯ dùng chung: việc phụ của một dòng (chia sẻ, lưu, xoá) nằm trong đây để danh sách chỉ còn nội dung. */
@Composable
fun MenuThem(nhan: String, viec: List<Triple<String, Boolean, () -> Unit>>) {
    var mo by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Box {
        androidx.compose.material3.IconButton({ mo = true }, Modifier.semantics { contentDescription = "Tuỳ chọn cho $nhan" }) {
            ChuHinh("⋯", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.DropdownMenu(mo, { mo = false }) {
            viec.forEach { (ten, nguyHiem, lam) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(ten, color = if (nguyHiem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) },
                    onClick = { mo = false; lam() })
            }
        }
    }
}

/** Nhãn cho trình đọc màn hình, dùng cho công tắc và ô chọn đứng cạnh chữ. */
internal fun Modifier.nhan(chu: String): Modifier = this.then(Modifier.semantics { contentDescription = chu })
