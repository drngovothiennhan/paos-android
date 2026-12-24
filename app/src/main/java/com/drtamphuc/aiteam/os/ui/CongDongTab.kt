package com.drtamphuc.aiteam.os.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R

/** Kho GitHub công khai của Cộng đồng PAOS. Đổi một chỗ này khi kho có địa chỉ chính thức. */
object CongDong {
    const val KHO = "https://github.com/drngovothiennhan/paos-skills"
    fun lienKet(duoi: String) = KHO + duoi
}

internal class MucCongDong(val ten: String, val moTa: String, val nut: String, val duoi: String, val mau: Color, val icon: Int)

internal val CAC_MUC_CONG_DONG = listOf(
    MucCongDong("Hỏi đáp và thảo luận", "Đặt câu hỏi, trao đổi cách dùng PAOS với người dùng khác.", "Vào thảo luận", "/discussions", Color(0xFF3B6FE0), R.drawable.lu_sparkles),
    MucCongDong("Giới thiệu gói và cách dùng", "Khoe gói bạn làm hoặc cách bạn dùng PAOS trong dạy học, khám chữa bệnh.", "Đăng giới thiệu", "/discussions/new?category=show-and-tell", Color(0xFFD9822B), R.drawable.lu_store),
    MucCongDong("Gửi kỹ năng của bạn", "Tạo gói ở tab Tạo kỹ năng, rồi gửi lên kho bằng Pull request. Có người duyệt trước khi gộp.", "Xem hướng dẫn gửi gói", "/blob/main/CONTRIBUTING.md", Color(0xFF1E9E6A), R.drawable.lu_upload),
    MucCongDong("Đề xuất ý tưởng", "Chưa tự làm được? Mô tả kỹ năng bạn cần để người khác cùng làm.", "Gửi đề xuất", "/issues/new?template=gop-ky-nang.yml", Color(0xFF7A5AF0), R.drawable.lu_wand_sparkles),
    MucCongDong("Báo lỗi hoặc vi phạm", "Gói lỗi, nội dung sai, vi phạm bản quyền hay riêng tư. Lỗi bảo mật xin báo riêng tư.", "Báo cáo", "/issues/new/choose", Color(0xFFD6455D), R.drawable.lu_circle_check),
)

/** Tab Cộng đồng: mọi thảo luận và đóng góp diễn ra trên GitHub, không cần tài khoản riêng của PAOS. */
@Composable
internal fun CongDongTab() {
    val context = LocalContext.current
    fun mo(duoi: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CongDong.lienKet(duoi))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Cộng đồng PAOS là nơi người dùng chia sẻ kỹ năng, hỏi đáp và giới thiệu cách dùng. Miễn phí, chạy trên GitHub; bạn cần tài khoản GitHub để đăng bài.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        CAC_MUC_CONG_DONG.forEach { m ->
            Card(
                onClick = { mo(m.duoi) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(44.dp).background(m.mau.copy(alpha = 0.14f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Lu(m.icon, Modifier.size(24.dp), tint = m.mau)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(m.ten, style = MaterialTheme.typography.titleSmall)
                        Text(m.moTa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(m.nut, style = MaterialTheme.typography.labelLarge, color = m.mau, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        Text("Nội dung y khoa trong cộng đồng chỉ để học tập. Đọc Quy tắc ứng xử trong kho trước khi đăng.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
