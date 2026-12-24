package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.widget.Toast
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.launcher.DeviceApps
import com.drtamphuc.aiteam.os.launcher.GestureBar

/** Điều hướng dùng chung (OsActivity gán), để mic ở mọi màn hình và lệnh giọng nói mở được màn khác. */
object OsNav {
    var go: ((Screen) -> Unit)? = null
    /** Mic ở bất kỳ đâu: vào Trợ lý và nghe ngay. */
    fun listen() { Handoff.listen = true; go?.invoke(Screen.ASSISTANT) }
}

/**
 * Lệnh nói ngắn thi hành ngay trên máy, không cần gửi AI (nhanh, chạy cả khi mất mạng):
 * "mở Zalo", "mở ghi chú", "điều khiển máy tính", "về trang chủ", "khoá màn hình", "mở thông báo", "ngăn ứng dụng"…
 * Câu khác (hỏi, giao việc) trả false để Trợ lý gửi AI như cũ.
 */
object VoiceRouter {
    private val screens: List<Pair<List<String>, Screen>> = listOf(
        listOf("dieu khien may tinh", "dieu khien pc", "may tinh o nha", "man hinh may tinh", "pc") to Screen.PC,
        listOf("khong gian", "anh da luu") to Screen.KHONG_GIAN,
        listOf("ghi chu", "so ghi chu") to Screen.NOTES,
        listOf("viec hom nay", "so viec", "danh sach viec", "cong viec") to Screen.TASKS,
        listOf("thong bao", "hop thong bao") to Screen.INBOX,
        listOf("van phong", "word", "excel") to Screen.OFFICE,
        listOf("kho y khoa", "kho giao trinh", "y khoa", "giao trinh", "duoc dien") to Screen.MEDICAL,
        listOf("studio", "lam video", "dung video") to Screen.STUDIO,
        listOf("mo cuoc hop", "vao cuoc hop", "bat dau cuoc hop", "buoi hoc", "vao hoc", "hoc bai") to Screen.LESSON,
        listOf("ghi am") to Screen.RECORD,
        listOf("quet chu", "quet tai lieu") to Screen.SCAN,
        listOf("cai dat") to Screen.SETTINGS,
        listOf("lich tu chay", "lich hen gio") to Screen.SCHEDULES,
        listOf("thu muc", "tep") to Screen.FOLDER,
        listOf("duyet lenh", "cho duyet") to Screen.APPROVALS,
        listOf("nap tri thuc", "nap kien thuc", "nap tai lieu") to Screen.KNOWLEDGE,
        listOf("ngan ung dung", "tat ca ung dung", "danh sach ung dung", "ung dung tren may") to Screen.DRAWER,
        listOf("tri nho") to Screen.MEMORY,
        listOf("thiet bi") to Screen.DEVICE,
        listOf("viec paos", "doi ai") to Screen.TEAM,
        listOf("trung tam pro", "ket noi google", "google drive", "tep drive", "kiem tra gmail", "ket noi agent", "cong cu ai", "cong cu", "mcp") to Screen.TOOLS,
        listOf("ha tang 24/7", "ha tang", "trung tam") to Screen.CENTER,
        listOf("huong dan noi ai", "noi ai", "khoa api") to Screen.GUIDE_API,
        listOf("tai khoan paos", "tai khoan") to Screen.ACCOUNT,
        listOf("sang nay", "man sang") to Screen.SANG,
        listOf("khep ngay", "tong ket ngay") to Screen.KHEP,
        listOf("paos da lam gi", "paos da lam gi hom nay", "hom nay paos da lam gi", "em da lam gi hom nay", "hom nay em da lam gi", "nhat ky paos") to Screen.NHAT_KY,
        listOf("noi mot cau", "ghi nhanh bang giong noi") to Screen.NOI,
    )

    private fun norm(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    /** Phân tích câu (thuần, để kiểm thử): trả về đích hoặc null nếu không phải lệnh điều khiển. */
    fun parse(text: String, appLabels: List<String> = emptyList()): Target? {
        val t = norm(text).removeSuffix(" di").removeSuffix(" giup toi").removeSuffix(" nhe").trim()
        if (t.isEmpty() || t.length > 60) return null
        when (t) {
            "ve trang chu", "trang chu", "ve man hinh chinh", "man hinh chinh" -> return Target.Go(Screen.HOME)
            "khoa man hinh", "tat man hinh" -> return Target.Lock
            "keo rem", "mo rem thong bao", "keo thong bao" -> return Target.Shade
            "ung dung gan day", "da nhiem" -> return Target.Recents
        }
        val verb = listOf("mo ", "bat ", "vao ", "chay ", "khoi dong ").firstOrNull { t.startsWith(it) }
        val obj = if (verb != null) t.removePrefix(verb).removePrefix("ung dung ").removePrefix("app ").trim() else t
        // Không có động từ "mở": chỉ nhận các cụm rõ ràng là màn hình (tránh nuốt câu hỏi thường).
        screens.firstOrNull { (keys, _) -> keys.any { k -> obj == k || (verb != null && obj.startsWith(k)) } }?.let { return Target.Go(it.second) }
        if (verb == null || obj.length < 2) return null
        val best = appLabels.withIndex().map { (i, l) -> i to norm(l) }
            .filter { (_, l) -> l == obj || l.startsWith(obj) || obj.startsWith(l) && l.length >= 3 || l.contains(obj) && obj.length >= 4 }
            .minByOrNull { (_, l) -> if (l == obj) 0 else if (l.startsWith(obj)) 1 else 2 }
        return best?.let { Target.App(it.first) }
    }

    sealed interface Target {
        data class Go(val screen: Screen) : Target
        data class App(val index: Int) : Target
        data object Lock : Target
        data object Shade : Target
        data object Recents : Target
    }

    /** Thi hành nếu là lệnh điều khiển; true = đã xử lý (không gửi AI). */
    fun handle(c: Context, text: String): Boolean {
        val apps = runCatching { DeviceApps.list(c) }.getOrDefault(emptyList())
        val target = parse(text, apps.map { it.label }) ?: return false
        fun say(s: String) = Toast.makeText(c, s, Toast.LENGTH_SHORT).show()
        when (target) {
            is Target.Go -> { OsNav.go?.invoke(target.screen) ?: return false }
            is Target.App -> { val a = apps[target.index]; if (DeviceApps.launch(c, a)) say("Đã mở ${a.label}") }
            Target.Lock -> if (!GestureBar.lockScreen()) say(if (com.drtamphuc.aiteam.os.Edition.congKhai(c)) "Bản công khai không có tính năng này" else "Cần bật Trợ năng PAOS để khoá màn hình bằng lời")
            Target.Shade -> if (!GestureBar.openNotifications(c)) OsNav.go?.invoke(Screen.INBOX)
            Target.Recents -> if (!GestureBar.openRecents()) say(if (com.drtamphuc.aiteam.os.Edition.congKhai(c)) "Bản công khai không có tính năng này" else "Cần bật Trợ năng PAOS để mở ứng dụng gần đây")
        }
        return true
    }
}
