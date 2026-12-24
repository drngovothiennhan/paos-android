package com.drtamphuc.aiteam.os

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import com.drtamphuc.aiteam.os.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.drtamphuc.aiteam.NotifyPollService
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.PhoneAgentService
import com.drtamphuc.aiteam.WidgetLive
import com.drtamphuc.aiteam.os.ai.LocalAi
import com.drtamphuc.aiteam.os.ui.AppsScreen
import com.drtamphuc.aiteam.os.ui.AssistantScreen
import com.drtamphuc.aiteam.os.ui.Handoff
import com.drtamphuc.aiteam.os.ui.Lu
import com.drtamphuc.aiteam.os.ui.isWide
import com.drtamphuc.aiteam.os.ui.DeviceScreen
import com.drtamphuc.aiteam.os.ui.HomeScreen
import com.drtamphuc.aiteam.os.ui.InboxScreen
import com.drtamphuc.aiteam.os.ui.MemoryScreen
import com.drtamphuc.aiteam.os.ui.NotesScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.RecorderScreen
import com.drtamphuc.aiteam.os.ui.ScanScreen
import com.drtamphuc.aiteam.os.ui.TasksScreen
import kotlinx.coroutines.launch

enum class Screen(val route: String) {
    HOME("home"), ASSISTANT("assistant"), INBOX("inbox"), NOTES("notes"), TASKS("tasks"),
    RECORD("record"), DEVICE("device"), MEMORY("memory"), SCAN("scan"), APPS("apps"),
    TEAM("team"), CENTER("center"), OFFICE("office"), STUDIO("studio"),
    SETTINGS("settings"), APPROVALS("duyet"), MEDICAL("y-khoa"), SCHEDULES("lich"), FOLDER("thu-muc"), PC("pc"),
    DRAWER("ngan-ung-dung"), KNOWLEDGE("tri-thuc"), LESSON("buoi-hoc"),
    GUIDE_API("huong-dan-api"), TOOLS("cong-cu"), ACCOUNT("tai-khoan"), NHAN("nhan"),
    SANG("sang"), NOI("noi"), KHEP("khep"), CHO("cho-ky-nang"), HIU("hiu-tmc"), NHAT_KY("nhat-ky"), KHONG_GIAN("khong-gian"), NAO("nao"), MAY_CHU("may-chu-rieng");

    companion object {
        fun of(route: String?): Screen = entries.firstOrNull { it.route == route } ?: HOME
        /** Bản phổ thông chưa nối máy chủ: màn cần máy chủ thì đưa về màn làm được việc gần nhất, không để gặp lời từ chối. */
        fun thayKhiChuaNoi(s: Screen): Screen = when (s) {
            MEDICAL -> KNOWLEDGE; SCHEDULES, APPROVALS -> TASKS; NAO -> DEVICE; CENTER, PC, STUDIO -> MAY_CHU; else -> s
        }
    }
}

/** Vỏ hệ điều hành: màn hình chính, các khu app riêng và thanh điều hướng. */
open class OsActivity : ComponentActivity() {
    private val screen = mutableStateOf(Screen.HOME)
    private val assistantEntry = mutableStateOf(0)
    /** Các màn đã đi qua; nút Quay lại về đúng màn trước đó, hết thì về Trang chủ rồi mới thoát. */
    private val trail = mutableListOf<Screen>()

    /** Màn được mở thẳng từ widget, thông báo hay ô nhanh: Quay lại ở đây thì ra ngoài như trước khi bấm. */
    private var vaoTuNgoai: Screen? = null

    private fun navigate(muon: Screen, fromTabBar: Boolean = false) {
        val to = if (com.drtamphuc.aiteam.os.Edition.congKhai(this) && com.drtamphuc.aiteam.os.Edition.chuan(this)) Screen.thayKhiChuaNoi(muon) else muon
        val cur = screen.value
        if (to == cur) { if (to == Screen.ASSISTANT && com.drtamphuc.aiteam.os.ui.Handoff.text != null) assistantEntry.value++; return }
        if (to == Screen.ASSISTANT) assistantEntry.value++
        if (to == Screen.HOME || fromTabBar) vaoTuNgoai = null
        when {
            to == Screen.HOME -> trail.clear()
            // Bốn mục ở thanh dưới là gốc: chuyển qua lại không chất thêm lịch sử.
            fromTabBar -> { trail.clear(); trail.add(Screen.HOME) }
            else -> trail.add(cur)
        }
        forward.value = true; khongDong = vuaHien
        screen.value = to
        runCatching { com.drtamphuc.aiteam.os.ngay.ThoiQuen.moMan(applicationContext, to.route) }
    }

    /** Chạm ô thanh dưới. Chạm lại ô đang chọn (chạm 2 lần): về gốc của ô đó và cuộn về đầu trang. */
    private fun chamTab(target: Screen, dangChon: Boolean, current: Screen) {
        if (!dangChon) { navigate(target, fromTabBar = true); return }
        if (current != target) navigate(target, fromTabBar = true)
        com.drtamphuc.aiteam.os.ui.VeDau.yeuCau()
    }

    private fun back() {
        forward.value = false; khongDong = false
        // Đang làm launcher thì "bên ngoài" chính là Trang chủ PAOS.
        if (trail.isEmpty() && screen.value == vaoTuNgoai && !launcherMode.value) {
            vaoTuNgoai = null; moveTaskToBack(true); screen.value = Screen.HOME; return
        }
        if (trail.isEmpty()) { screen.value = Screen.HOME; return }
        screen.value = trail.removeAt(trail.lastIndex)
    }
    /** Hướng chuyển cảnh: đi tới thì trượt vào từ phải, quay lại thì ngược lại. */
    private val forward = mutableStateOf(true)
    /** Cửa sổ vừa hiện ra: máy đang chạy hiệu ứng mở cửa sổ, nên màn bên trong đổi thẳng, không chạy thêm một hiệu ứng nữa. */
    private var vuaHien = true
    private var khongDong = false
    /** PAOS đang là màn hình chính (launcher): Quay lại ở Trang chủ không thoát app. */
    private val launcherMode = mutableStateOf(false)
    private var lastResumeSync = 0L

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        com.drtamphuc.aiteam.os.ui.HomeWidgets.onResult(this, requestCode, resultCode == android.app.Activity.RESULT_OK)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) runCatching { com.drtamphuc.aiteam.os.launcher.SystemNav.applyImmersive(this) }
    }

    private var cuaTrong = false

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Làm launcher thì cửa sổ phải trong suốt ngay từ lúc tạo. Đổi sau khi đã vẽ thì máy không xoá khung cũ,
        // màn trước còn in lại dưới màn hình chính (máy tính bảng 24/12). Không làm launcher thì để cửa sổ đặc cho mát máy.
        cuaTrong = com.drtamphuc.aiteam.os.launcher.PaosLauncher.isDefault(this)
        if (cuaTrong) window.setFormat(android.graphics.PixelFormat.TRANSLUCENT)
        // Tạo trạng thái robot ở snapshot chung trước khi dựng giao diện: tạo lần đầu trong lúc dựng làm văng app (2.35.0–2.35.2).
        runCatching { com.drtamphuc.aiteam.os.ui.RobotLook.load(applicationContext) }
        enableEdgeToEdge()
        // Các dịch vụ nền trước đây do màn hình web bật khi mở app.
        WidgetLive.start(applicationContext)
        NotifyPollService.start(this)
        screen.value = Screen.of(savedInstanceState?.getString("screen") ?: intent.data?.lastPathSegment).let { if (com.drtamphuc.aiteam.os.Edition.congKhai(this) && com.drtamphuc.aiteam.os.Edition.chuan(this)) Screen.thayKhiChuaNoi(it) else it }
        if (savedInstanceState == null) intent.data?.getQueryParameter("c")?.let { com.drtamphuc.aiteam.os.ui.DichThongBao.moViec = it }
        savedInstanceState?.getStringArrayList("trail")?.let { saved ->
            trail.clear()
            saved.mapTo(trail) { Screen.of(it) }
        }
        if (savedInstanceState == null) handleAction(intent)
        if (screen.value == Screen.ASSISTANT) assistantEntry.value++
        if (savedInstanceState == null) vaoTuNgoai = screen.value.takeIf { it != Screen.HOME }
        else vaoTuNgoai = savedInstanceState.getString("ngoai")?.let { Screen.of(it) }
        setContent {
            OsTheme {
                val app = remember { application as OsApp }
                val current = screen.value
                androidx.compose.runtime.LaunchedEffect(Unit) { com.drtamphuc.aiteam.os.ui.RobotLook.load(app) }
                val go: (Screen) -> Unit = { navigate(it) }
                com.drtamphuc.aiteam.os.ui.OsNav.go = go
                BackHandler(enabled = current != Screen.HOME) { back() }
                // Làm launcher: ở Trang chủ bấm Quay lại thì đứng yên (launcher không được tự đóng).
                BackHandler(enabled = current == Screen.HOME && launcherMode.value) {}
                val wide = isWide()
                // Khoá hướng cho Xem máy tính ở khung ngoài, KHÔNG nằm trong nhánh bố cục rộng/hẹp (đổi nhánh là gỡ màn con).
                val huong = com.drtamphuc.aiteam.os.ui.huongTheoMan(current == Screen.PC, com.drtamphuc.aiteam.os.ui.HuongPc.ngang, resources.configuration.smallestScreenWidthDp >= 600)
                androidx.compose.runtime.SideEffect { if (requestedOrientation != huong) requestedOrientation = huong }
                val chuan = Edition.chuan(app) // bản chuẩn: chưa ghép máy chủ riêng của chủ
                com.drtamphuc.aiteam.os.ui.OnboardingGate(go)
                com.drtamphuc.aiteam.os.ui.NhapMaGoogle()
                com.drtamphuc.aiteam.os.ui.CanKetNoiDialog(go)
                com.drtamphuc.aiteam.os.ui.DuyetNoiHop(current == Screen.APPROVALS)
                com.drtamphuc.aiteam.os.ui.NangProHop()
                val activeTabs = com.drtamphuc.aiteam.os.ui.DockLayout.tabs(app, chuan)
                val officeEditing = remember { mutableStateOf(false) }
                val manChinh = current == Screen.HOME && launcherMode.value
                // Chỉ màn hình chính mới trong suốt. Màn khác phải có nền đặc cả ở mép trên và mép dưới, nếu không hình nền lộ thành vệt tối.
                val nenKhung = androidx.compose.animation.animateColorAsState(
                    if (manChinh) MaterialTheme.colorScheme.background.copy(alpha = 0f) else MaterialTheme.colorScheme.background,
                    if (com.drtamphuc.aiteam.os.ui.LocalAnimations.current) androidx.compose.animation.core.tween(180) else androidx.compose.animation.core.snap(), label = "nenKhung").value
                val hideDock = current == Screen.OFFICE && officeEditing.value || current == Screen.KHONG_GIAN || manChinh
                val activeRoots = activeTabs.map { it.first }.toSet()
                val content: @Composable (Modifier) -> Unit = { modifier ->
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.drtamphuc.aiteam.os.ui.LocalBack provides (if (current !in activeRoots) ({ back() }) else null),
                    ) {
                        val animate = com.drtamphuc.aiteam.os.ui.LocalAnimations.current
                        androidx.compose.animation.AnimatedContent(
                            current, modifier, label = "screen",
                            transitionSpec = {
                                // Chuyển cảnh liền mạch: thẻ cũ mờ nhanh, thẻ mới hiện sau một nhịp, cùng đường cong như launcher.
                                val ms = if (animate) 220 else 0
                                val e = androidx.compose.animation.core.FastOutSlowInEasing
                                val mStyle = com.drtamphuc.aiteam.os.ui.Look.spec.motionStyle
                                val effMs = if (animate) mStyle.slideMs else 0
                                // Vật lý chuyển màn đổi trực tiếp theo Dấu ấn PAOS (Lò xo mượt / Dịu nhẹ / Tức thì / Đàn hồi).
                                val t: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset> =
                                    if (animate) androidx.compose.animation.core.spring(dampingRatio = mStyle.damping.coerceIn(0.68f, 1.0f), stiffness = mStyle.stiffness * 1.6f, visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1))
                                    else androidx.compose.animation.core.tween(0, easing = e)
                                val fIn = androidx.compose.animation.core.tween<Float>(effMs * 2 / 3, delayMillis = effMs / 3, easing = androidx.compose.animation.core.LinearOutSlowInEasing)
                                val fOut = androidx.compose.animation.core.tween<Float>(effMs / 3, easing = androidx.compose.animation.core.FastOutLinearInEasing)
                                val tabs = activeTabs.map { it.first }
                                val ti = tabs.indexOf(initialState); val tt = tabs.indexOf(targetState)
                                when {
                                    khongDong || !animate -> androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                    // Màn hình chính trong suốt: để màn mới nở ra che lên trên, màn chính đứng yên bên dưới rồi mới bỏ.
                                    // Mờ chéo như các màn khác thì có lúc cả hai cùng mờ, hình nền loé lên thành nháy.
                                    launcherMode.value && initialState == Screen.HOME && targetState != Screen.DRAWER ->
                                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(120)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(ms, easing = e), initialScale = 0.92f)) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(60, delayMillis = 120))
                                    launcherMode.value && targetState == Screen.HOME && initialState != Screen.DRAWER ->
                                        androidx.compose.animation.EnterTransition.None.togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(ms, easing = e), targetScale = 0.92f)).apply { targetContentZIndex = -1f }
                                    // Ngăn ứng dụng trượt lên từ đáy như launcher; đóng thì trượt xuống.
                                    targetState == Screen.DRAWER -> (androidx.compose.animation.slideInVertically(t) { it / 3 } + androidx.compose.animation.fadeIn(fIn)) togetherWith androidx.compose.animation.fadeOut(fOut)
                                    initialState == Screen.DRAWER -> androidx.compose.animation.fadeIn(fIn) togetherWith (androidx.compose.animation.slideOutVertically(t) { it / 3 } + androidx.compose.animation.fadeOut(fOut))
                                    // Giữa các tab dưới đáy: trượt nhẹ theo chiều tab, mờ chéo.
                                    ti >= 0 && tt >= 0 -> {
                                        val dir = if (tt > ti) 1 else -1
                                        (androidx.compose.animation.slideInHorizontally(t) { dir * it / 10 } + androidx.compose.animation.fadeIn(fIn)) togetherWith
                                            (androidx.compose.animation.slideOutHorizontally(t) { -dir * it / 10 } + androidx.compose.animation.fadeOut(fOut))
                                    }
                                    // Vào màn sâu hơn: trượt từ phải + thu phóng nhẹ (native Android 15/16), màn cũ lùi nhẹ (parallax). Quay lại thì ngược.
                                    forward.value -> (androidx.compose.animation.slideInHorizontally(t) { it / 3 } + androidx.compose.animation.fadeIn(fIn) + androidx.compose.animation.scaleIn(if (animate) androidx.compose.animation.core.tween(ms) else androidx.compose.animation.core.tween(0), initialScale = 0.97f)) togetherWith
                                        (androidx.compose.animation.slideOutHorizontally(t) { -it / 8 } + androidx.compose.animation.fadeOut(fOut))
                                    else -> (androidx.compose.animation.slideInHorizontally(t) { -it / 8 } + androidx.compose.animation.fadeIn(fIn) + androidx.compose.animation.scaleIn(if (animate) androidx.compose.animation.core.tween(ms) else androidx.compose.animation.core.tween(0), initialScale = 0.98f)) togetherWith
                                        (androidx.compose.animation.slideOutHorizontally(t) { it / 3 } + androidx.compose.animation.fadeOut(fOut))
                                }
                            },
                        ) { s ->
                            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(if (s == Screen.HOME && launcherMode.value) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.background)) {
                            androidx.compose.runtime.CompositionLocalProvider(com.drtamphuc.aiteam.os.ui.LocalMauMan provides com.drtamphuc.aiteam.os.ui.Mau.theoManHinh(s)) {
                            when (s) {
                                Screen.HOME -> if (launcherMode.value) com.drtamphuc.aiteam.os.ui.ManHinhChinhPaos(app.repository, go) else HomeScreen(app.repository, go)
                                Screen.ASSISTANT -> AssistantScreen(app.repository, remember(assistantEntry.value) { Handoff.text.also { Handoff.text = null } }, assistantEntry.value)
                                Screen.INBOX -> InboxScreen()
                                Screen.NOTES -> NotesScreen(app.repository)
                                Screen.TASKS -> TasksScreen(app.repository)
                                Screen.RECORD -> RecorderScreen(app.repository)
                                Screen.LESSON -> com.drtamphuc.aiteam.os.ui.LessonScreen()
                                Screen.DEVICE -> DeviceScreen()
                                Screen.MEMORY -> MemoryScreen(app.repository)
                                Screen.NAO -> com.drtamphuc.aiteam.os.ui.NaoScreen()
                                Screen.SCAN -> ScanScreen(app.repository, go)
                                Screen.APPS -> AppsScreen(go)
                                Screen.TEAM -> if (chuan) com.drtamphuc.aiteam.os.ui.ViecTrenMay(go) else com.drtamphuc.aiteam.os.ui.TeamScreen(app.repository)
                                Screen.MAY_CHU -> com.drtamphuc.aiteam.os.ui.MayChuRiengScreen(go)
                                Screen.CENTER -> com.drtamphuc.aiteam.os.ui.CenterScreen(go)
                                Screen.OFFICE -> com.drtamphuc.aiteam.os.ui.OfficeScreen { officeEditing.value = it }
                                Screen.STUDIO -> com.drtamphuc.aiteam.os.ui.StudioScreen()
                                Screen.SETTINGS -> com.drtamphuc.aiteam.os.ui.SettingsScreen(go)
                                Screen.APPROVALS -> com.drtamphuc.aiteam.os.ui.ApprovalsScreen()
                                Screen.MEDICAL -> com.drtamphuc.aiteam.os.ui.MedicalVaultScreen(go)
                                Screen.SCHEDULES -> com.drtamphuc.aiteam.os.ui.SchedulesScreen()
                                Screen.FOLDER -> if (chuan) com.drtamphuc.aiteam.os.ui.ThuMucMay(go) else com.drtamphuc.aiteam.os.ui.FolderScreen(go)
                                Screen.PC -> com.drtamphuc.aiteam.os.ui.PcRemoteScreen()
                                Screen.DRAWER -> com.drtamphuc.aiteam.os.ui.AppDrawerScreen()
                                Screen.KNOWLEDGE -> com.drtamphuc.aiteam.os.ui.KnowledgeScreen()
                                Screen.CHO -> com.drtamphuc.aiteam.os.ui.ChoKyNangScreen()
                                Screen.HIU -> com.drtamphuc.aiteam.os.ui.HiuTmcScreen(app.repository, go)
                                Screen.GUIDE_API -> com.drtamphuc.aiteam.os.ui.GuideApiScreen(go)
                                Screen.TOOLS -> com.drtamphuc.aiteam.os.ui.ToolsScreen(go)
                                Screen.ACCOUNT -> com.drtamphuc.aiteam.os.ui.AccountScreen()
                                Screen.NHAN -> com.drtamphuc.aiteam.os.ui.NhanChiaSeScreen(app.repository)
                                Screen.SANG -> com.drtamphuc.aiteam.os.ui.SangNayScreen(app.repository, go)
                                Screen.NOI -> com.drtamphuc.aiteam.os.ui.NoiMotCauScreen(app.repository, go)
                                Screen.KHEP -> com.drtamphuc.aiteam.os.ui.KhepNgayScreen(app.repository, go)
                                Screen.NHAT_KY -> com.drtamphuc.aiteam.os.ui.NhatKyScreen(app.repository, go)
                                Screen.KHONG_GIAN -> com.drtamphuc.aiteam.os.ui.KhongGianScreen(app.repository, go)
                            }
                            }
                            }
                        }
                    }
                }
                val hf = androidx.compose.ui.platform.LocalHapticFeedback.current
                val isTabSelected: (Screen) -> Boolean = { target ->
                    current == target || (target == Screen.APPS && current !in activeRoots)
                }
                if (wide) {
                    // Máy tính bảng: thanh điều hướng dọc 7 phân hệ giống thanh trái bản Web, nội dung rộng rãi bên phải.
                    Scaffold(containerColor = nenKhung) { padding ->
                        Row(Modifier.padding(padding)) {
                            // Xoay ngang điện thoại chỉ cao ~360dp: 7 mục không vừa, nên cuộn dọc bên trong thanh bên để nền vẫn phủ hết chiều cao.
                            if (!hideDock && !(current == Screen.PC && com.drtamphuc.aiteam.os.ui.isThap())) NavigationRail(Modifier.fillMaxHeight()) {
                                androidx.compose.foundation.layout.Column(
                                    Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                ) {
                                    activeTabs.forEach { (target, label, icon) ->
                                        NavigationRailItem(
                                            selected = isTabSelected(target),
                                            onClick = {
                                                runCatching { hf.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
                                                chamTab(target, isTabSelected(target), current)
                                            },
                                            colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            ),
                                            icon = { com.drtamphuc.aiteam.os.ui.HinhApp(icon, 34.dp) },
                                            label = { Text(label, maxLines = 1) },
                                        )
                                    }
                                }
                            }
                            content(Modifier.weight(1f).consumeWindowInsets(padding).imePadding())
                        }
                    }
                } else {
                    val hep = com.drtamphuc.aiteam.os.ui.isHep()
                    val spec = com.drtamphuc.aiteam.os.ui.Look.spec
                    val cs = MaterialTheme.colorScheme
                    val isDarkDock = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
                    Scaffold(
                        containerColor = nenKhung,
                        bottomBar = {
                            // Bàn phím đang mở: giấu thanh dưới để ô nhập nằm ngay trên bàn phím, không bị che.
                            // Giữ navigationBarsPadding() để thanh ngang cử chỉ hệ thống ở đáy màn hình luôn hiển thị rõ ràng.
                            if (!WindowInsets.isImeVisible && current != Screen.PC && !hideDock)
                            androidx.compose.material3.Surface(
                                modifier = Modifier.navigationBarsPadding().padding(horizontal = if (hep) 6.dp else 10.dp, vertical = if (hep) 4.dp else 6.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(if (hep) (spec.dockDp - 4).coerceAtLeast(12).dp else spec.dockDp.dp),
                                color = if (isDarkDock) androidx.compose.ui.graphics.Color(0xFF121A17) else androidx.compose.ui.graphics.Color(0xFFFFFFFF),
                                shadowElevation = 0.dp,
                                border = if (spec.borderDp <= 0f) null else androidx.compose.foundation.BorderStroke(spec.borderDp.dp, if (isDarkDock) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.09f) else cs.outlineVariant.copy(alpha = 0.55f)),
                            ) {
                            com.drtamphuc.aiteam.os.ui.ThanhDuoi(activeTabs, isTabSelected, cs.primary.copy(alpha = if (isDarkDock) 0.22f else 0.13f)) { target ->
                                runCatching { hf.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
                                chamTab(target, isTabSelected(target), current)
                            }
                            }
                        },
                    ) { padding -> content(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) }
                }
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // App vào nền: trả 2–3 GB mô hình AI cho máy; lần hỏi sau nạp lại.
        // Bật "Nạp sẵn AI": giữ mô hình khi chỉ chuyển app, trả RAM khi máy thật sự thiếu hoặc rời app quá 10 phút.
        if (!isChangingConfigurations) LocalAi.vaoNen(this, level)
    }

    override fun onStop() {
        super.onStop()
        vuaHien = true
        if (!isChangingConfigurations) LocalAi.roiApp()
    }

    override fun onPause() {
        com.drtamphuc.aiteam.os.ThongBaoDedup.appDangMo = false
        com.drtamphuc.aiteam.FloatingBubbleService.datAppTruoc(false)
        if (!isChangingConfigurations) com.drtamphuc.aiteam.FloatingBubbleService.roiApp(this)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        window.decorView.postDelayed({ if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) vuaHien = false }, 400)
        // Activity đang ở trước luôn giữ quyền điều hướng (tránh PaosHome nền ghi đè OsNav.go khi OsActivity mở đè lên).
        com.drtamphuc.aiteam.os.ui.OsNav.go = { navigate(it) }
        com.drtamphuc.aiteam.os.ThongBaoDedup.appDangMo = true
        com.drtamphuc.aiteam.FloatingBubbleService.datAppTruoc(true)
        runCatching { com.drtamphuc.aiteam.os.ota.Updater.donThongBao(this) }
        // Màn đang khoá hay tắt (máy vừa cài lại, vừa khởi động): chưa ai dùng, đừng nạp mô hình.
        val dangXem = getSystemService(android.os.PowerManager::class.java).isInteractive && !getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
        if (dangXem) runCatching { if (LocalAi.napSanBat(this)) LocalAi.napSan(this); LocalAi.napDinhTuyen(this) }
        runCatching { moSangNeuToiGio() }
        runCatching { com.drtamphuc.aiteam.os.ngay.Nhac.henKhep(this) }
        com.drtamphuc.aiteam.os.hoc.NhacHoc.hen(this)
        runCatching { com.drtamphuc.aiteam.os.launcher.SystemNav.applyImmersive(this); com.drtamphuc.aiteam.os.launcher.SystemNav.applySnapshot(this) }
        launcherMode.value = com.drtamphuc.aiteam.os.launcher.PaosLauncher.isDefault(this)
        // Vừa được chọn hoặc vừa thôi làm launcher: dựng lại cửa sổ cho đúng kiểu.
        if (launcherMode.value != cuaTrong) { recreate(); return }
        // Làm launcher thì hiện hình nền của máy phía sau; thôi làm launcher thì bỏ, để máy khỏi vẽ thêm một lớp.
        // Hình riêng của PAOS thì màn hình chính tự áp (NenMan), đừng bật lại hình của máy đè lên.
        com.drtamphuc.aiteam.os.launcher.NenMan.nap(this)
        if (!launcherMode.value) com.drtamphuc.aiteam.os.launcher.NenMan.thoi(this)
        else if (com.drtamphuc.aiteam.os.launcher.NenMan.kieu == com.drtamphuc.aiteam.os.launcher.NenMan.CUA_MAY) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        // Làm launcher thì mỗi lần mở khoá đều vào đây: chỉ đồng bộ tối đa mỗi phút một lần cho nhẹ máy.
        val now = System.currentTimeMillis()
        if (now - lastResumeSync < 60_000) return
        lastResumeSync = now
        runCatching { PhoneAgentService.autoStart(this) }
        lifecycleScope.launch {
            val kq = runCatching { (application as OsApp).repository.sync() }.getOrNull()
            if ((kq == null || kq.isFailure) && !Edition.chuan(this@OsActivity)) {
                runCatching { com.drtamphuc.aiteam.os.data.SyncWorker.soon(applicationContext) }
                runCatching { com.drtamphuc.aiteam.os.ai.DichMay.napSan(if (Edition.chuan(applicationContext)) listOf("vi", "en") else listOf("vi", "en", "zh")) }
            }
        }
        lifecycleScope.launch { runCatching { com.drtamphuc.aiteam.os.ota.Updater.prefetch(this@OsActivity) } }
        runCatching { com.drtamphuc.aiteam.os.ota.Updater.resumePending(this) }
        runCatching { com.drtamphuc.aiteam.os.ai.ModelDownloads.resume(applicationContext) }
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.drtamphuc.aiteam.os.congdong.CongDong.kiemTraThongBao(applicationContext) }; runCatching { com.drtamphuc.aiteam.os.congdong.KhoCapNhat.kiemTra(applicationContext) } }
    }

    private fun moSangNeuToiGio() {
        if (screen.value != Screen.HOME || intent?.data != null) return
        val luc = java.time.LocalDateTime.now()
        // Chưa qua phần giới thiệu thì để người mới làm xong đã.
        if (Edition.chuan(this) && !Edition.daXemGioiThieu(this)) return
        if (!com.drtamphuc.aiteam.os.ngay.Ngay.nenMoSang(this, luc)) return
        com.drtamphuc.aiteam.os.ngay.Ngay.daMoSang(this, luc.toLocalDate())
        navigate(Screen.SANG)
    }

    override fun onNewIntent(intent: Intent) {
        // Đang chạy nền (người dùng ở màn khác) hoặc bấm từ widget: coi là vào từ bên ngoài.
        val ngoai = intent.getBooleanExtra("ngoai", false) || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        super.onNewIntent(intent)
        setIntent(intent)
        // Bấm nút Home khi PAOS là launcher: về Trang chủ PAOS.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) { if (screen.value == Screen.HOME) com.drtamphuc.aiteam.os.launcher.ManChinh.veNha++; trail.clear(); khongDong = vuaHien; screen.value = Screen.HOME; return }
        intent.data?.getQueryParameter("c")?.let { com.drtamphuc.aiteam.os.ui.DichThongBao.moViec = it }
        intent.data?.lastPathSegment?.let { navigate(Screen.of(it)) }
        handleAction(intent)
        if (ngoai && intent.data != null && screen.value != Screen.HOME) { trail.clear(); vaoTuNgoai = screen.value }
    }

    /** Chạm thông báo "PAOS x đã tải xong" → cài ngay. */
    private fun handleAction(intent: Intent?) {
        if (intent?.action == Intent.ACTION_PROCESS_TEXT) {
            val snippet = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()
            intent.removeExtra(Intent.EXTRA_PROCESS_TEXT)
            if (snippet.isNotBlank()) {
                Handoff.selected = snippet.take(4000)
                navigate(Screen.ASSISTANT)
            }
            return
        }
        // Nút "Soạn tin" trên thông báo: đặt sẵn câu vào ô chat, người dùng đọc rồi mới gửi.
        intent?.getStringExtra("soanSan")?.let { com.drtamphuc.aiteam.os.ui.Handoff.text = it.take(400); intent.removeExtra("soanSan") }
        intent?.getStringExtra("chiaSeChu")?.let { com.drtamphuc.aiteam.os.ui.Handoff.nhan = it }
        // Chạm thông báo trợ giảng trả lời xong: mở đúng cuộc họp.
        intent?.getStringExtra("buoiHoc")?.let { com.drtamphuc.aiteam.os.lesson.LessonStore.nhoChu(this, "xem", it); intent.removeExtra("buoiHoc") }
        if (intent?.data?.lastPathSegment == "noi") com.drtamphuc.aiteam.os.ui.Handoff.noiMoi++
        if (intent?.data?.lastPathSegment == "update") com.drtamphuc.aiteam.os.ota.Updater.updateNow(this)
        if (intent?.getBooleanExtra("nghe", false) == true) { com.drtamphuc.aiteam.os.ui.Handoff.listen = true; navigate(Screen.ASSISTANT) }
        // Chạm thông báo PAOS: đã xem tin đó → báo máy chủ, số đếm trên widget giảm ngay.
        intent?.getLongExtra("tbId", 0L)?.takeIf { it > 0 }?.let { id ->
            intent.removeExtra("tbId")
            val app = applicationContext
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { com.drtamphuc.aiteam.os.ui.InboxStore.mark(app, "/api/notify/xem", listOf(id)) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("screen", screen.value.route)
        vaoTuNgoai?.let { outState.putString("ngoai", it.route) }
        outState.putStringArrayList("trail", ArrayList(trail.map { it.route }))
    }
}
