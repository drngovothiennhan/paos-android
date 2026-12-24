package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu
import com.drtamphuc.aiteam.os.ngay.LoiDan
import java.time.LocalDateTime

/** Lời PAOS nói trên các màn: một giọng duy nhất, dựa vào ngày thật của người dùng, không khẩu hiệu. */
object LoiPaos {
    /** Dòng nhỏ dưới tên màn: nói PAOS đang giúp gì ở đây. */
    fun duoiTen(man: String): String? = when (man.lowercase()) {
        "thông báo" -> "Tin gấp em để lên trước"
        "ghi chú" -> "Những điều em giữ hộ"
        "việc cần làm" -> "Tới giờ em nhắc"
        "việc paos" -> "Việc em đang làm và đã xong"
        "ký ức", "không gian" -> "Ảnh và liên kết em giữ hộ"
        "trí nhớ" -> "Những điều em đang nhớ"
        "lịch và nhắc" -> "Tới giờ em tự làm hoặc nhắc"
        "tri thức" -> "Nguồn em dựa vào để trả lời"
        "buổi học & họp" -> "Cứ nghe giảng, em ghi"
        "hiu tmc" -> "Lịch học và tài liệu của trường"
        "sáng nay" -> "Ngày mới có gì"
        "khép ngày" -> "Xong hôm nay, nhẹ đầu ngày mai"
        "văn phòng" -> "Word, Excel, PDF"
        "máy chủ & đội ai" -> "Nơi em làm việc lớn"
        else -> null
    }

    /** Việc nhỏ vừa làm trên máy: nói như người, và nói thật khi máy đang chặn thông báo. */
    fun xong(ten: String, thamSo: Map<String, String>, ketQua: String, xung: String, duocBao: Boolean): String {
        if (ten != "them_viec" || !ketQua.startsWith("Đã thêm việc")) return (if (ketQua.startsWith("Em ")) "" else "✓ ") + ketQua
        val han = thamSo["han"].orEmpty()
        val viec = thamSo["tieu_de"].orEmpty().replaceFirstChar { it.uppercase() }.take(80)
        return if (han.isBlank()) "Em giữ rồi: $viec. Khi nào cần nhắc thì nhắn em ngày giờ nhé."
        else "Em giữ rồi: $viec, ${com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(han)}. " + (if (duocBao) "Tới lúc em nhắc $xung." else "Máy đang tắt thông báo của PAOS nên em chưa báo được, $xung mở app sẽ thấy.")
    }

    data class Goi(val nhan: String, val cau: String, val gui: Boolean)

    /** Lời mở đầu ở Trợ lý: gắn với buổi đang học, buổi sắp tới, việc gần hạn; không có gì thì hỏi thăm theo giờ. */
    fun chao(xung: String, nhip: NhipHoc, viec: List<Pair<String, String>>, luc: LocalDateTime, hayXem: String? = null): String {
        val phut = luc.hour * 60 + luc.minute; val nay = luc.toLocalDate()
        val dang = nhip.ngay(nay).firstOrNull { !it.thi && phut in it.bd until it.kt }
        val toi = nhip.ngay(nay).firstOrNull { it.bd > phut }
        val vua = nhip.ngay(nay).lastOrNull { it.kt <= phut }
        val mai = nhip.ngay(nay.plusDays(1)).firstOrNull()
        val gap = viec.filter { it.second.isNotBlank() && it.second.take(10) <= nay.toString() }
        return when {
            luc.hour in 0..4 -> "Khuya lắm rồi $xung. Việc để em giữ, ngủ đi đã."
            dang != null -> "Đang giờ ${dang.mon}. Cần tra gì cứ hỏi nhanh em."
            toi != null && toi.bd - phut <= 180 -> "${ThoiKhoaBieu.phut(toi.bd)} $xung có ${if (toi.thi) "thi " else ""}${toi.mon}. Cần em chuẩn bị gì không?"
            gap.size == 1 -> "Hôm nay còn \"${gap[0].first.take(50)}\". Mình làm luôn nhé?"
            gap.size > 1 -> "Hôm nay còn ${gap.size} việc. Để em chọn giúp việc làm trước nhé?"
            luc.hour >= 20 && mai != null -> "${if (vua != null) "Xong ${vua.mon} rồi, " else ""}mai ${ThoiKhoaBieu.phut(mai.bd)} mới ${if (mai.thi) "thi" else "học"} ${mai.mon}. Tối nay $xung nghỉ hay cần em phụ gì?".replaceFirstChar { it.uppercase() }
            luc.hour in 19..23 && hayXem != null && luc.dayOfMonth % 3 == 0 -> "Dạo này $xung hay xem $hayXem. Có gì hay kể em nghe với."
            luc.hour < 11 -> "Chào buổi sáng $xung. Hôm nay mình bắt đầu từ đâu?"
            luc.hour < 14 -> "$xung ăn trưa chưa? Cần gì cứ nói em.".replaceFirstChar { it.uppercase() }
            luc.hour < 18 -> "Chiều nay $xung cần em phụ gì?"
            else -> "Tối rồi, hôm nay của $xung thế nào?"
        }
    }

    /** Người không có máy chủ không cần biết tên AI Team hay máy chủ: chỉ nói việc họ làm được tiếp theo. */
    fun choNguoiDung(s: String): String = s
        .replace(", hoặc bấm Gửi câu hỏi cho AI Team", "")
        .replace("Bấm Gửi câu hỏi cho AI Team để làm cho chính xác", "Nối thêm AI của bạn ở Kết nối của tôi là em làm được")
        .replace("em gửi AI Team ngay", "em làm tiếp").replace("em nhờ AI Team làm ngay", "em làm tiếp").replace("em sẽ nhờ AI Team", "em làm tiếp")
        .replace("em nhờ AI Team", "em nhờ AI bạn đã nối").replace("AI Team", "AI bạn đã nối")

    fun trangThai(chuan: Boolean, noi: Boolean) = if (chuan) "Sẵn sàng, không cần mạng" else if (noi) "Đã nối máy chủ" else "Chưa nối máy chủ"

    fun goiY(nhip: NhipHoc, coViec: Boolean, luc: LocalDateTime, trenMay: Boolean = false): List<Goi> {
        val ke = nhip.keTiep(luc)
        return buildList {
            add(Goi("Hôm nay có gì", "Hôm nay cần làm gì", true))
            ke?.let { (b, den) -> if (!b.thi) add(Goi("Dặn em cho buổi ${b.mon}", "${LoiDan.tenNgay(den.toLocalDate(), luc.toLocalDate()).replaceFirstChar { it.uppercase() }} học ${b.mon}, online thì vào phòng ghi chú giúp mình, offline thì nhắc mình xin tài liệu", false)) }
            if (coViec) add(Goi("Làm việc nào trước", "Việc nào làm trước", true)) else add(Goi("Nhờ em soạn tin", "Soạn giúp tin nhắn gửi ", false))
            if (trenMay) { add(Goi("Nhắc mình một việc", "Nhắc mình ", false)); add(Goi("Dịch một câu", "Dịch sang tiếng Anh: ", false)) }
        }
    }
}

/** Màn chưa có gì: robot và một câu, thay cho dòng chữ trơ trọi. */
@Composable
fun TrongTrai(loi: String, modifier: Modifier = Modifier, state: RobotState = RobotState.IDLE) {
    Column(modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PaosRobot(state, 72.dp) { OsNav.go?.invoke(com.drtamphuc.aiteam.os.Screen.ASSISTANT) }
        Text(loi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Màu hình thức học theo đúng quy ước One Uni: xanh dương là trực tuyến, xanh lá là học tại lớp. */
@Composable
fun mauHinhThuc(b: ThoiKhoaBieu.Buoi): androidx.compose.ui.graphics.Color {
    val toi = MaterialTheme.colorScheme.background.let { it.red + it.green + it.blue < 1.2f }
    return when { b.truc -> if (toi) androidx.compose.ui.graphics.Color(0xFF7DB4FF) else androidx.compose.ui.graphics.Color(0xFF1D62C4)
        b.taiLop -> if (toi) androidx.compose.ui.graphics.Color(0xFF7ED9A0) else androidx.compose.ui.graphics.Color(0xFF1F7A45)
        else -> MaterialTheme.colorScheme.onSurfaceVariant }
}
