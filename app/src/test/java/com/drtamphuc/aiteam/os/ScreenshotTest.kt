package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.data.Memory
import com.drtamphuc.aiteam.os.data.Note
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.ui.DeviceScreen
import com.drtamphuc.aiteam.os.ui.HomeScreen
import com.drtamphuc.aiteam.os.ui.NotesScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.RecorderScreen
import com.drtamphuc.aiteam.os.ui.TasksScreen
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Dựng màn hình thật bằng Compose ở bề ngang 375dp với dữ liệu mẫu. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @After fun closeDb() = com.drtamphuc.aiteam.os.data.OsDb.reset()

    /** Vài ứng dụng giả trên máy (Robolectric) để dựng ảnh mục "Ứng dụng trên máy". */
    private fun addFakeApps() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val spm = org.robolectric.Shadows.shadowOf(app.packageManager)
        val main = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        listOf("Zalo" to "com.zing.zalo", "Messenger" to "com.facebook.orca", "Chrome" to "com.android.chrome", "Gmail" to "com.google.android.gm",
            "Máy ảnh" to "com.android.camera", "Lịch" to "com.android.calendar", "YouTube" to "com.google.android.youtube", "Ngân hàng" to "vn.bank.app").forEach { (label, pkg) ->
            val ri = android.content.pm.ResolveInfo()
            ri.activityInfo = android.content.pm.ActivityInfo().apply {
                packageName = pkg; name = "$pkg.Main"; nonLocalizedLabel = label
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg }
            }
            ri.nonLocalizedLabel = label
            spm.addResolveInfoForIntent(main, ri)
        }
    }

    private fun shot(name: String, fakeApps: Boolean = false, content: @Composable (Repository) -> Unit) {
        if (fakeApps) addFakeApps()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
        val repository = Repository(ApplicationProvider.getApplicationContext())
        val today = LocalDate.now()
        runBlocking {
            repository.dao.put(Task("1", "Nộp đề cương bài giảng", today.toString(), false))
            repository.dao.put(Task("2", "Chuẩn bị Workshop Yoga", today.plusDays(8).toString(), false))
            repository.dao.put(Task("3", "Dạy lớp YHCT năm 3 · Phòng B2", today.toString() + " 23:30", false))
            repository.dao.put(Task("4", "Họp giao ban khoa", today.toString() + " 21:00", false))
            repository.dao.put(Note("n1", "# Giao ban khoa\n- Phân công trực tuần tới", "h", false, false, 2))
            repository.dao.put(Note("local-2", "# Ý tưởng bài giảng YHCT\nDùng ca lâm sàng", null, true, false, 3))
            repository.dao.putMemories(listOf(Memory("m", "Mẫu công văn theo ND30", "Công văn", "2026-12-01")))
        }
        compose.setContent { OsTheme { Surface { content(repository) } } }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        compose.onRoot().captureRoboImage("build/anh/$name.png")
    }

    /** Máy chủ mẫu trên máy (dữ liệu giả, chỉ để dựng ảnh màn hình; không phải chạy thật). */
    private fun sampleServer(): com.sun.net.httpserver.HttpServer {
        val now = System.currentTimeMillis()
        val routes = mapOf(
            "/api/jobs" to """[{"id":"j1","command":"Soạn kế hoạch Workshop Yoga ngày 19/12","status":"done","createdAt":${now - 3_600_000},"finishedAt":${now - 3_000_000}},
                {"id":"j2","thread":"j1","command":"Thêm phần chi phí","status":"running","createdAt":${now - 600_000}},
                {"id":"j3","command":"Tóm tắt thư mới quan trọng","status":"await","createdAt":${now - 7_200_000}},
                {"id":"j4","command":"Đọc tài liệu 'kho-y-khoa/bai-giang/Giữ Miệng Giữ Tâm Giữ Vận.docx'","status":"working","createdAt":${now - 60_000}},
                {"id":"j5","command":"Bản tin buổi sáng: tóm tắt lịch và thư mới","status":"done","createdAt":${now - 5_000_000},"finishedAt":${now - 4_900_000}},
                {"id":"j6","command":"Cập nhật mới nhất AI team đã khác hôm qua thế nào","status":"done","createdAt":${now - 100_000_000},"finishedAt":${now - 99_900_000}},
                {"id":"j7","command":"bao nhiêu thành viên AI có mặt","status":"done","createdAt":${now - 130_000_000},"finishedAt":${now - 129_900_000}},
                {"id":"j8","command":"Kiểm tra mail chưa đọc mới từ 12:00","status":"done","createdAt":${now - 200_000_000},"finishedAt":${now - 199_900_000}}]""",
            "/api/tep/ds" to """{"ok":true,"dir":"","items":[
                {"name":"ketqua","label":"Kết quả","path":"ketqua","dir":true,"count":42,"mtime":$now},
                {"name":"van-phong","label":"Văn phòng","path":"van-phong","dir":true,"count":18,"mtime":${now - 3_600_000}},
                {"name":"kho-y-khoa","label":"Kho Y khoa","path":"kho-y-khoa","dir":true,"count":126,"mtime":${now - 86_400_000}},
                {"name":"mau","label":"Mẫu","path":"mau","dir":true,"count":9,"mtime":${now - 2 * 86_400_000}},
                {"name":"uploads","label":"Tải lên","path":"uploads","dir":true,"count":5,"mtime":${now - 3 * 86_400_000}},
                {"name":"ghi-chu","label":"Ghi chú","path":"ghi-chu","dir":true,"count":12,"mtime":${now - 86_400_000}},
                {"name":"studio","label":"Studio","path":"studio","dir":true,"count":17,"mtime":${now - 5_000_000}},
                {"name":"studio-anh","label":"Studio ảnh","path":"studio-anh","dir":true,"count":31,"mtime":${now - 7_000_000}},
                {"name":"ban-cai","label":"Bản cài","path":"ban-cai","dir":true,"count":3,"mtime":$now,"chiXem":true}]}""",
            "/api/trung-tam/mo-hinh" to """{"ok":true,"truongNhom":"claude","items":[{"k":"claude","ten":"Claude","vaiTro":"Trưởng nhóm, việc có file và code","trangThai":"VERIFIED","xong":42,"loi":1},
                {"k":"codex","ten":"ChatGPT (Codex)","vaiTro":"Thay Claude khi bận","trangThai":"CONFIGURED","xong":12,"loi":0},
                {"k":"deepseek","ten":"DeepSeek","vaiTro":"Hỏi nhanh","trangThai":"BLOCKED","xong":30,"loi":4}]}""",
            "/api/van-phong/list" to """[{"name":"Ke_hoach_Workshop_Yoga.docx","size":48213,"mtime":$now,"bin":true},
                {"name":"Bao_cao_ATTP_2026.xlsx","size":21877,"mtime":${now - 86_400_000},"bin":true},
                {"name":"Bai_giang_Kinh_lac.pptx","size":1823112,"mtime":${now - 3 * 86_400_000},"bin":true}]""",
            "/api/studio/projects" to """{"ok":true,"projects":[{"id":"p1","tieu_de":"5 huyệt giảm đau đầu","khung":"9:16","so_canh":6,"trang_thai":"dang-dung","tien_do":64,"mtime":$now,"files":{}},
                {"id":"ketqua:yd_hoang_ky.mp4","tieu_de":"Hoàng kỳ","khung":"9:16","so_canh":0,"trang_thai":"xong","diem":9.2,"mtime":${now - 3_600_000},"files":{"video":"ketqua/yd_hoang_ky.mp4"}},
                {"id":"p2","tieu_de":"Ngâm chân thảo dược mùa đông","khung":"9:16","so_canh":5,"trang_thai":"xong","diem":5.7,"mtime":${now - 86_400_000},"files":{"video":"ketqua/a.mp4"}},
                {"id":"p3","tieu_de":"Bài tập dưỡng sinh buổi sáng","khung":"16:9","so_canh":8,"trang_thai":"loi","loi":"Thiếu giọng đọc","mtime":${now - 2 * 86_400_000},"files":{}}]}""",
            "/api/nao/goi-y" to """{"ok":true,"loiChao":"Chào buổi sáng sếp","thoiTiet":"27°C, có mây","cards":[
                {"id":"chao-sang:1","kind":"chao-sang","title":"Chào buổi sáng","body":"Ngoài trời 27°C, có mây; hôm nay 24–33°C, khả năng mưa 70%. Việc gần hạn: Nộp báo cáo ATTP (mai)."},
                {"id":"han-gan:2","kind":"han-gan","title":"Còn 1 ngày tới hạn","body":"Nộp báo cáo ATTP. Em chia nhỏ hoặc soạn nháp giúp được, sếp chỉ cần bấm Giao cho PAOS.","giao":"Giúp tôi chuẩn bị báo cáo ATTP"},
                {"id":"mua:3","kind":"mua","title":"Sắp mưa","body":"Khoảng 2 giờ nữa có thể mưa (80%). Ra ngoài nhớ mang áo mưa."}]}""",
            "/api/tri-thuc/ds" to """{"ok":true,"kho":{"tep":126,"doan":4310},"jobs":[{"id":"nap-2","nguon":"drive","ten":"Giang day/YHCT","trangThai":"dang-chay","buoc":"Đang nạp 7/12: Bai giang Kinh lac.pptx","tong":12,"xong":7,"boQua":[]},
                {"id":"nap-1","nguon":"may-chu","ten":"Duoc_dien_VN_V.zip","trangThai":"xong","buoc":"Đã nạp 18 tệp vào Kho Y khoa/duoc-lieu (OCR 3 PDF scan).","tong":18,"xong":18,"boQua":["Anh_bia.jpg: định dạng chưa hỗ trợ"]},
                {"id":"nap-0","nguon":"link","ten":"https://drive.google.com/file/d/abc","trangThai":"loi","loi":"Link mở ra trang web chứ không phải tệp (tệp Drive chưa chia sẻ công khai?)","boQua":[]}]}""",
            "/api/notify/feed" to """{"ok":true,"last":3,"items":[{"id":1,"title":"Xong: Soạn kế hoạch Workshop Yoga","body":"Đã lưu Ke_hoach_Workshop_Yoga.docx trong Văn phòng.","t":${now - 3_600_000},"xem":1},
                {"id":2,"title":"Còn 1 ngày tới hạn","body":"Nộp báo cáo ATTP. Em soạn nháp giúp được.","t":${now - 1_200_000}},
                {"id":3,"title":"Sắp mưa","body":"Khoảng 2 giờ nữa có thể mưa (80%). Ra ngoài nhớ mang áo mưa.","t":${now - 300_000}}]}""",
            "/api/cong/ds" to """{"ok":true,"duocPhep":["ai-team"],"ds":[{"id":"c1","trangThai":"cho-duyet","loai":"git-push","tenDuAn":"AI Team (PAOS)","ghiChu":"PAOS 2.4.0: giao diện máy tính bảng, duyệt lệnh trong app","remote":"origin","nhanh":"main","buoc":2,"commits":"abc1234 feat: PAOS 2.4.0","stat":" 12 files changed, 840 insertions(+)","chuaCommit":0},{"id":"c0","trangThai":"xong","loai":"git-push","tenDuAn":"AI Team (PAOS)","ghiChu":"PAOS 2.3.1","remote":"origin","nhanh":"main","buoc":2,"commits":"f8c3959","stat":""}]}""",
            "/api/van-phong/sua-nhanh" to """{"ok":true,"kind":"docx","mtime":1,"blocks":[
                {"id":"word/document.xml#0","text":"SỞ Y TẾ TP. HỒ CHÍ MINH
TRẠM Y TẾ TAM BÌNH","label":"","style":""},
                {"id":"word/document.xml#1","text":"KẾ HOẠCH
Tổ chức Workshop Lợi ích của Yoga và Thiền định","label":"","style":"Title"},
                {"id":"word/document.xml#2","text":"I. MỤC ĐÍCH, YÊU CẦU","label":"","style":"Heading1"},
                {"id":"word/document.xml#3","text":"Nâng cao nhận thức của sinh viên về lợi ích của Yoga và Thiền định đối với sức khoẻ thể chất và tinh thần.","label":"","style":""},
                {"id":"word/document.xml#4","text":"II. THỜI GIAN, ĐỊA ĐIỂM","label":"","style":"Heading1"},
                {"id":"word/document.xml#5","text":"Thời gian: 8 giờ 00 ngày 19/12/2026. Địa điểm: Hội trường A.","label":"","style":""}]}""",
        )
        val s = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/api/pc/stream") { ex ->
            // Luồng MJPEG mẫu: vài khung ảnh "màn hình máy tính" vẽ bằng Java2D (dữ liệu giả).
            val jpg = fakeDesktopJpeg()
            ex.responseHeaders.add("Content-Type", "multipart/x-mixed-replace; boundary=frame")
            ex.sendResponseHeaders(200, 0)
            runCatching {
                ex.responseBody.use { out ->
                    repeat(40) {
                        out.write("--frame\r\nContent-Type: image/jpeg\r\nContent-Length: ${jpg.size}\r\n\r\n".toByteArray())
                        out.write(jpg); out.write("\r\n".toByteArray()); out.flush()
                        Thread.sleep(40)
                    }
                }
            }
        }
        s.createContext("/") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val body = (if (ex.requestURI.path.endsWith("sua-nhanh") && q.contains("xlsx")) XLSX else routes[ex.requestURI.path] ?: "{}").toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            ex.sendResponseHeaders(200, body.size.toLong()); ex.responseBody.use { it.write(body) }
        }
        s.start()
        com.drtamphuc.aiteam.WidgetApiClient.savePair(ApplicationProvider.getApplicationContext(), "mau", "http://127.0.0.1:${s.address.port}")
        return s
    }

    private fun remoteShot(name: String, content: @Composable (Repository) -> Unit) {
        val s = sampleServer()
        try {
            val repository = Repository(ApplicationProvider.getApplicationContext())
            compose.mainClock.autoAdvance = false
            compose.setContent { OsTheme { Surface { content(repository) } } }
            repeat(30) { compose.mainClock.advanceTimeBy(100); Thread.sleep(60) }
            compose.onRoot().captureRoboImage("build/anh/$name.png")
        } finally { s.stop(0) }
    }

    private fun fakeDesktopJpeg(): ByteArray {
        val img = java.awt.image.BufferedImage(960, 540, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = java.awt.Color(0x1F, 0x4E, 0x79); g.fillRect(0, 0, 960, 540)
        g.color = java.awt.Color.WHITE; g.fillRect(120, 60, 720, 400)
        g.color = java.awt.Color(0x2B, 0x57, 0x9A); g.fillRect(120, 60, 720, 34)
        g.color = java.awt.Color(0x22, 0x22, 0x22); g.fillRect(0, 508, 960, 32)
        g.color = java.awt.Color(0x33, 0x33, 0x33)
        for (i in 0 until 8) g.fillRect(160, 130 + i * 36, 420 + (i % 3) * 80, 12)
        g.dispose()
        val bo = java.io.ByteArrayOutputStream(); javax.imageio.ImageIO.write(img, "jpg", bo); return bo.toByteArray()
    }

    private val XLSX = """{"ok":true,"kind":"xlsx","mtime":1,"sheets":[{"name":"Thuốc","cells":[
        {"id":"s!A1","ref":"A1","row":1,"col":0,"text":"Vị thuốc"},{"id":"s!B1","ref":"B1","row":1,"col":1,"text":"Số lượng (g)"},{"id":"s!C1","ref":"C1","row":1,"col":2,"text":"Thành tiền"},
        {"id":"s!A2","ref":"A2","row":2,"col":0,"text":"Hoàng kỳ"},{"id":"s!B2","ref":"B2","row":2,"col":1,"text":"500"},{"id":"s!C2","ref":"C2","row":2,"col":2,"text":"125000","ro":true},
        {"id":"s!A3","ref":"A3","row":3,"col":0,"text":"Đương quy"},{"id":"s!B3","ref":"B3","row":3,"col":1,"text":"300"},{"id":"s!C3","ref":"C3","row":3,"col":2,"text":"96000","ro":true}]},
        {"name":"Tổng hợp","cells":[]}]}"""

    @Test fun homeBrain() = remoteShot("home-nao") { HomeScreen(it) {} }
    @Test fun inbox() = remoteShot("thong-bao") { com.drtamphuc.aiteam.os.ui.InboxScreen() }
    @Test fun quickDocx() = remoteShot("sua-nhanh-docx") { com.drtamphuc.aiteam.os.ui.QuickEditor("Ke_hoach_Workshop_Yoga.docx") {} }
    @Test fun quickXlsx() = remoteShot("sua-nhanh-xlsx") { com.drtamphuc.aiteam.os.ui.QuickEditor("Bang_thuoc.xlsx") {} }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletBrain() = remoteShot("tablet-home-nao") { HomeScreen(it) {} }
    @Test fun settings() = remoteShot("cai-dat") { com.drtamphuc.aiteam.os.ui.SettingsScreen {} }
    @Test fun approvals() = remoteShot("duyet-lenh") { com.drtamphuc.aiteam.os.ui.ApprovalsScreen() }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletSettings() = remoteShot("tablet-cai-dat") { com.drtamphuc.aiteam.os.ui.SettingsScreen {} }
    @Test fun homePaper() = remoteShot("home-giay-am") {
        com.drtamphuc.aiteam.os.ui.Look.pick(ApplicationProvider.getApplicationContext(), com.drtamphuc.aiteam.os.ui.Skin.PAPER)
        HomeScreen(it) {}
    }
    @Test fun folder() = remoteShot("thu-muc") { com.drtamphuc.aiteam.os.ui.FolderScreen {} }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletFolder() = remoteShot("tablet-thu-muc") { com.drtamphuc.aiteam.os.ui.FolderScreen {} }
    @Test fun team() = remoteShot("doi-ai") { com.drtamphuc.aiteam.os.ui.TeamScreen(it) }
    @Test fun center() = remoteShot("trung-tam") { com.drtamphuc.aiteam.os.ui.CenterScreen {} }
    @Test fun office() = remoteShot("van-phong") { com.drtamphuc.aiteam.os.ui.OfficeScreen() }
    @Test fun studio() = remoteShot("studio") { com.drtamphuc.aiteam.os.ui.StudioScreen() }
    @Test fun knowledge() = remoteShot("nap-tri-thuc") { com.drtamphuc.aiteam.os.ui.KnowledgeScreen() }
    @Test fun drawer() = shot("ngan-ung-dung", fakeApps = true) { com.drtamphuc.aiteam.os.ui.AppDrawerScreen() }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletDrawer() = shot("tablet-ngan-ung-dung", fakeApps = true) { com.drtamphuc.aiteam.os.ui.AppDrawerScreen() }
    @Test fun sapXepThe() = shot("sap-xep-the") {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            com.drtamphuc.aiteam.os.ui.EditStrip("ghim", 2, 7)
            com.drtamphuc.aiteam.os.ui.CollapsedCard("Sức khoẻ hôm nay") {}
            com.drtamphuc.aiteam.os.ui.EditStrip("suc-khoe", 6, 7)
        }
    }
    @Test fun homeLayoutDialog() {
        compose.setContent { OsTheme { Surface { com.drtamphuc.aiteam.os.ui.HomeLayoutDialog {} } } }
        compose.waitForIdle()
        compose.onNode(androidx.compose.ui.test.isDialog()).captureRoboImage("build/anh/sap-xep-trang-chu.png")
    }
    @Test fun launcherExtras() = shot("cai-dat-cu-chi") {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            com.drtamphuc.aiteam.os.ui.LauncherExtrasCard()
        }
    }
    @Test fun pcRemote() = remoteShot("dieu-khien-pc") { com.drtamphuc.aiteam.os.ui.PcRemoteScreen() }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletPcRemote() = remoteShot("tablet-dieu-khien-pc") { com.drtamphuc.aiteam.os.ui.PcRemoteScreen() }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletApps() = shot("tablet-apps", fakeApps = true) { com.drtamphuc.aiteam.os.ui.AppsScreen {} }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletStudio() = remoteShot("tablet-studio") { com.drtamphuc.aiteam.os.ui.StudioScreen() }
    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletOffice() = remoteShot("tablet-van-phong") { com.drtamphuc.aiteam.os.ui.OfficeScreen() }

    @Test fun home() = shot("home") { HomeScreen(it) {} }
    @Test fun thinking() = shot("dang-nghi") {
        com.drtamphuc.aiteam.os.ui.OsTheme {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) {
                com.drtamphuc.aiteam.os.ui.Panel {
                    androidx.compose.material3.Text("rung của OS ấy", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                    com.drtamphuc.aiteam.os.ui.ThinkingPulse("PAOS đang thực hiện…")
                }
            }
        }
    }
    @Test fun notes() = shot("notes") { NotesScreen(it) }
    @Test fun tasks() = shot("tasks") { TasksScreen(it) }
    @Test fun record() = shot("record") { RecorderScreen(it) }
    @Test fun device() = shot("device") { DeviceScreen() }
    @Test fun apps() = shot("apps", fakeApps = true) { com.drtamphuc.aiteam.os.ui.AppsScreen {} }

    @Test
    @Config(qualifiers = "vi-rVN-w375dp-h812dp-night-xhdpi")
    fun homeDark() = shot("home-dark") { HomeScreen(it) {} }
    @Test fun assistant() = shot("assistant") { com.drtamphuc.aiteam.os.ui.AssistantScreen(it) }

    @Test fun choKyNang() = shot("cho-ky-nang") {
        val mau = listOf(
            com.drtamphuc.aiteam.os.congdong.ChoKyNang.Muc("hoc-va-on", "Học và ôn bài", "Phương pháp tự kiểm tra, tóm tắt ba ý và lên lịch ôn lặp lại, dùng cho mọi môn.", "Cộng đồng PAOS", "1.0.0", "CC0-1.0", 0, 3, 3072, listOf("hoc-hoi"), emptyList(), false, "", "goi/hoc-va-on.paos", "a".repeat(64), emptyList()),
            com.drtamphuc.aiteam.os.congdong.ChoKyNang.Muc("tinh-toan", "Tính toán đời sống", "Chia tiền, tính giảm giá, tiền lãi đơn giản bằng công cụ tính, không tính nhẩm.", "Cộng đồng PAOS", "1.0.0", "CC0-1.0", 0, 3, 3072, listOf("tinh-toan"), emptyList(), false, "", "goi/tinh-toan.paos", "b".repeat(64), emptyList()),
            com.drtamphuc.aiteam.os.congdong.ChoKyNang.Muc("nhac-viec", "Nhắc việc và ghi chú nhanh", "Ghi nhanh ý tưởng, thêm việc có hạn và xem giờ bằng công cụ có sẵn của PAOS.", "Cộng đồng PAOS", "1.0.0", "CC0-1.0", 0, 3, 3072, listOf("cong-cu"), emptyList(), false, "", "goi/nhac-viec.paos", "c".repeat(64), listOf("Có kỹ năng ghi chú hoặc thêm việc vào máy người dùng")),
        )
        com.drtamphuc.aiteam.os.ui.Page(null) {
            item { com.drtamphuc.aiteam.os.ui.ChoDau() }
            item { com.drtamphuc.aiteam.os.ui.ChoCachDung() }
            items(mau.size) { i -> com.drtamphuc.aiteam.os.ui.ChoTheGoi(mau[i], if (i == 1) com.drtamphuc.aiteam.os.congdong.ChoKyNang.TrangThai.DA_CAI else com.drtamphuc.aiteam.os.congdong.ChoKyNang.TrangThai.CHUA_CAI, null, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tablet() = shot("tablet-home") { HomeScreen(it) {} }

    @Test
    @Config(qualifiers = "vi-rVN-w1280dp-h800dp-xhdpi")
    fun tabletDevice() = shot("tablet-device") { DeviceScreen() }
}
