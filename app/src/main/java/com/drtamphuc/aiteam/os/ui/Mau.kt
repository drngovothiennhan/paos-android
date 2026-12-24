package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.R
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Bảng màu nhấn dùng chung cho toàn bộ giao diện: mỗi nhóm việc một màu (nền nhạt, biểu tượng đậm).
 * Dùng chung một chỗ để Trang chủ, Thêm, Chợ kỹ năng, Cài đặt… đồng màu với nhau.
 */
object Mau {
    val Lam = Color(0xFF3B6FE0)      // làm việc, trợ lý, lịch
    val TaiLieu = Color(0xFFD9822B)  // tài liệu, ghi chú, thư mục
    val YKhoa = Color(0xFF1E9E6A)    // y khoa, tri thức, sức khoẻ
    val GhiAm = Color(0xFFD6455D)    // ghi âm, họp, video
    val HeThong = Color(0xFF7A5AF0)  // thiết bị, cài đặt, hệ thống
    val Mat = Color(0xFF0F9BB0)      // máy tính, mạng, đồng bộ
    private val CAC = listOf(Lam, TaiLieu, YKhoa, GhiAm, HeThong, Mat)

    /** Màu chủ đạo của từng màn hình: các khối (Panel) trong màn lấy màu này làm vạch nhấn. */
    fun theoManHinh(s: com.drtamphuc.aiteam.os.Screen): Color = when (s) {
        com.drtamphuc.aiteam.os.Screen.HOME, com.drtamphuc.aiteam.os.Screen.ASSISTANT, com.drtamphuc.aiteam.os.Screen.INBOX, com.drtamphuc.aiteam.os.Screen.TASKS,
        com.drtamphuc.aiteam.os.Screen.TEAM, com.drtamphuc.aiteam.os.Screen.SCHEDULES, com.drtamphuc.aiteam.os.Screen.APPROVALS, com.drtamphuc.aiteam.os.Screen.APPS,
        com.drtamphuc.aiteam.os.Screen.TOOLS, com.drtamphuc.aiteam.os.Screen.SANG, com.drtamphuc.aiteam.os.Screen.NOI, com.drtamphuc.aiteam.os.Screen.KHEP, com.drtamphuc.aiteam.os.Screen.NHAT_KY -> Lam
        com.drtamphuc.aiteam.os.Screen.OFFICE, com.drtamphuc.aiteam.os.Screen.FOLDER, com.drtamphuc.aiteam.os.Screen.NOTES, com.drtamphuc.aiteam.os.Screen.SCAN, com.drtamphuc.aiteam.os.Screen.NHAN -> TaiLieu
        com.drtamphuc.aiteam.os.Screen.MEDICAL, com.drtamphuc.aiteam.os.Screen.KNOWLEDGE, com.drtamphuc.aiteam.os.Screen.MEMORY, com.drtamphuc.aiteam.os.Screen.CHO, com.drtamphuc.aiteam.os.Screen.HIU -> YKhoa
        com.drtamphuc.aiteam.os.Screen.RECORD, com.drtamphuc.aiteam.os.Screen.LESSON, com.drtamphuc.aiteam.os.Screen.STUDIO -> GhiAm
        com.drtamphuc.aiteam.os.Screen.PC, com.drtamphuc.aiteam.os.Screen.CENTER -> Mat
        else -> HeThong
    }

    /** Màu theo tên: có luật riêng cho từ khoá quen thuộc, còn lại chia đều ổn định theo tên. */
    fun theoTen(ten: String): Color {
        val t = ten.lowercase()
        return when {
            listOf("ghi âm", "họp", "video", "studio", "robot").any { it in t } -> GhiAm
            listOf("y khoa", "tri thức", "sức khoẻ", "nạp", "kỹ năng", "trí nhớ").any { it in t } -> YKhoa
            listOf("văn phòng", "thư mục", "ghi chú", "quét", "tài liệu", "mẫu").any { it in t } -> TaiLieu
            listOf("máy tính", "web", "hạ tầng", "mạng", "đồng bộ").any { it in t } -> Mat
            listOf("cài đặt", "thiết bị", "tài khoản", "giao diện").any { it in t } -> HeThong
            listOf("việc", "trợ lý", "duyệt", "lịch", "thông báo", "đội ai", "hôm nay").any { it in t } -> Lam
            else -> CAC[(t.hashCode() and 0x7fffffff) % CAC.size]
        }
    }
}

/** Màu chủ đạo của màn đang mở; mặc định theo màu chủ đề. */
val LocalMauMan = androidx.compose.runtime.compositionLocalOf<Color?> { null }

/** Hình nhiều màu ứng với biểu tượng nút, để cùng một thứ thì ở thanh dưới, Trang chủ hay trang con đều một hình. */
@DrawableRes
fun hinhMau(@DrawableRes icon: Int): Int? = when (icon) {
    R.drawable.lu_house -> R.drawable.ap_hom_nay
    R.drawable.lu_sparkles -> R.drawable.ap_tro_ly
    R.drawable.lu_bot -> R.drawable.ap_viec
    R.drawable.lu_wand_sparkles -> R.drawable.ap_cong_cu
    R.drawable.lu_list_todo -> R.drawable.ap_viec_hom_nay
    R.drawable.lu_calendar -> R.drawable.ap_lich
    R.drawable.lu_book_open -> R.drawable.ap_sach
    R.drawable.lu_file_text -> R.drawable.ap_ghi_chu
    R.drawable.lu_file_spreadsheet -> R.drawable.ap_van_phong
    R.drawable.lu_folder, R.drawable.lu_folder_open -> R.drawable.ap_thu_muc
    R.drawable.lu_image -> R.drawable.ap_ky_uc
    R.drawable.lu_mic -> R.drawable.ap_ghi_am
    R.drawable.lu_video -> R.drawable.ap_studio
    R.drawable.lu_bell -> R.drawable.ap_thong_bao
    R.drawable.lu_clock -> R.drawable.ap_tu_chay
    R.drawable.lu_circle_check -> R.drawable.ap_duyet
    R.drawable.lu_activity -> R.drawable.ap_suc_khoe
    R.drawable.lu_user -> R.drawable.ap_tai_khoan
    R.drawable.lu_settings -> R.drawable.ap_cai_dat
    R.drawable.lu_monitor -> R.drawable.ap_pc
    R.drawable.lu_smartphone -> R.drawable.ap_thiet_bi
    R.drawable.lu_hard_drive -> R.drawable.ap_ha_tang
    R.drawable.lu_store -> R.drawable.ap_cho
    R.drawable.lu_layout_grid -> R.drawable.ap_them
    R.drawable.lu_web -> R.drawable.ap_web
    else -> null
}

/** Biểu tượng đầu mục: có hình màu thì dùng hình đó, không thì nét trắng trên nền màu đặc cùng dáng. */
@Composable
fun NenIcon(@DrawableRes icon: Int, mau: Color, kich: Dp = 36.dp, modifier: Modifier = Modifier, label: String? = null) {
    val hinh = hinhMau(icon)
    if (hinh != null) return HinhApp(hinh, kich, modifier, label)
    val sau = androidx.compose.ui.graphics.lerp(mau, Color.Black, 0.22f); val truoc = androidx.compose.ui.graphics.lerp(mau, Color.White, 0.16f)
    Box(modifier.size(kich).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(truoc, sau)), RoundedCornerShape(kich * when (Look.skin) { Skin.OBSIDIAN -> .15f; Skin.PAPER -> .19f; Skin.HERITAGE -> .5f; Skin.LIQUID -> .35f; else -> .29f })), contentAlignment = Alignment.Center) {
        Lu(icon, Modifier.size(kich * 0.6f), tint = Color.White, label = label)
    }
}

/** Hình màu của từng trang, đặt ở đầu trang để nhìn là biết đang ở đâu. */
@DrawableRes
fun hinhTrang(ten: String): Int? = when (ten) {
    "Tài khoản PAOS" -> R.drawable.ap_tai_khoan
    "Duyệt lệnh" -> R.drawable.ap_duyet
    "Chợ kỹ năng" -> R.drawable.ap_cho
    "Việc cần làm", "PAOS đã làm gì hôm nay" -> R.drawable.ap_viec_hom_nay
    "Việc PAOS" -> R.drawable.ap_viec
    "Ghi âm", "Nói một câu" -> R.drawable.ap_ghi_am
    "Thiết bị" -> R.drawable.ap_thiet_bi
    "Quét chữ" -> R.drawable.ap_quet
    "HIU TMC" -> R.drawable.ap_hiu
    "Thông báo" -> R.drawable.ap_thong_bao
    "Tri thức" -> R.drawable.ap_sach
    "PAOS tự học" -> R.drawable.ap_tu_hoc
    "Sáng nay", "Khép ngày" -> R.drawable.ap_hom_nay
    "Cài đặt" -> R.drawable.ap_cai_dat
    "Máy chủ & Đội AI", "Máy chủ riêng" -> R.drawable.ap_ha_tang
    "Văn phòng" -> R.drawable.ap_van_phong
    "Studio" -> R.drawable.ap_studio
    "Kết nối của tôi", "Hướng dẫn nối AI của bạn" -> R.drawable.ap_web
    "Trí nhớ" -> R.drawable.ap_tri_nho
    "Tự chạy" -> R.drawable.ap_tu_chay
    "Lịch và nhắc" -> R.drawable.ap_lich
    "Thư mục" -> R.drawable.ap_thu_muc
    "Ghi chú" -> R.drawable.ap_ghi_chu
    "Buổi học & họp" -> R.drawable.ap_cuoc_hop
    "Y khoa", "Kho Y khoa" -> R.drawable.ap_y_khoa
    "Ứng dụng" -> R.drawable.ap_them
    "Ký Ức" -> R.drawable.ap_ky_uc
    else -> null
}

/** Chữ có ký hiệu đứng đầu ("✓ Xong", "‹ Đóng"): ký hiệu vẽ bằng bộ biểu tượng của app, trình đọc màn hình chỉ đọc phần chữ. */
@Composable
fun ChuHinh(chu: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = androidx.compose.material3.LocalTextStyle.current, color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE) {
    val hinh = hinhKyTu(chu.substringBefore(' ')); if (hinh == null) return Text(chu, modifier, style = style, color = color, maxLines = maxLines)
    val con = chu.substringAfter(' ', "").trim(); val mau = if (color != Color.Unspecified) color else if (style.color != Color.Unspecified) style.color else androidx.compose.material3.LocalContentColor.current
    val co = with(androidx.compose.ui.platform.LocalDensity.current) { (if (style.fontSize.isSp) style.fontSize else 14.sp).toDp() }
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
        Lu(hinh, Modifier.size(co * if (con.isEmpty()) 1.35f else 1.2f), tint = mau)
        if (con.isNotEmpty()) Text(con, style = style, color = mau, maxLines = maxLines)
    }
}

/** Biểu tượng ứng với hình ký tự ghi trong dữ liệu cũ (mốc cuộc họp, nút ghi). */
@DrawableRes
fun hinhKyTu(k: String): Int? = when (k.trim().removeSuffix("\uFE0F")) {
    "▶" -> R.drawable.lu_phat; "⏸" -> R.drawable.lu_tam_dung; "■" -> R.drawable.lu_square; "🔎" -> R.drawable.lu_search; "✏" -> R.drawable.lu_pen_line
    "‹" -> R.drawable.lu_arrow_left; "↻" -> R.drawable.lu_lam_lai; "✓" -> R.drawable.lu_check; "✎" -> R.drawable.lu_pen_line; "●" -> R.drawable.lu_cham; "✕" -> R.drawable.lu_x
    "🔔" -> R.drawable.lu_bell; "🎥" -> R.drawable.lu_video; "🎙" -> R.drawable.lu_mic; "✋" -> R.drawable.lu_tam_dung; "⋯" -> R.drawable.lu_ellipsis; "⋮" -> R.drawable.lu_ellipsis
    "☰" -> R.drawable.lu_menu; "↓", "▼" -> R.drawable.lu_chevron_down; "↑", "▲" -> R.drawable.lu_chevron_up
    "📄" -> R.drawable.lu_file_text; "🗒" -> R.drawable.lu_plus; "⭐" -> R.drawable.lu_sao; "📖" -> R.drawable.lu_book_open; "📝" -> R.drawable.lu_list_todo; "❓" -> R.drawable.lu_circle_help
    else -> null
}

/** Biểu tượng ứng dụng nhiều màu, nền nằm sẵn trong hình. */
@Composable
fun HinhApp(@DrawableRes hinh: Int, kich: Dp = 60.dp, modifier: Modifier = Modifier, label: String? = null) =
    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(hinhBo(hinh, Look.skin)), label, modifier.size(kich))
