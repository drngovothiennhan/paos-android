package com.drtamphuc.aiteam.os.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.ai.Providers

private class Hang(val nha: Providers.Nha, val ten: String, val trang: String, val tenNut: String, val phi: String, val buoc: List<String>)

private val HANG = listOf(
    Hang(Providers.Nha.GEMINI, "Gemini", "https://aistudio.google.com/apikey", "Create API key",
        "Khuyên dùng: có mức miễn phí giới hạn, không cần nạp tiền để bắt đầu. Dùng nhiều hơn thì hãng tính phí.",
        listOf("Bấm nút bên dưới để mở Google AI Studio.", "Đăng nhập bằng tài khoản Google của bạn.", "Bấm Create API key.", "Chọn hoặc tạo một dự án nếu được hỏi.")),
    Hang(Providers.Nha.CLAUDE, "Claude", "https://console.anthropic.com/settings/keys", "Create Key",
        "Tính theo lượng dùng. Cần nạp tiền trước (mục Billing) thì khóa mới dùng được.",
        listOf("Bấm nút bên dưới để mở trang khóa của Anthropic.", "Đăng nhập hoặc tạo tài khoản bằng thư điện tử.", "Nạp một khoản nhỏ ở mục Billing nếu trang yêu cầu.", "Bấm Create Key, đặt tên tùy ý.")),
    Hang(Providers.Nha.OPENAI, "ChatGPT", "https://platform.openai.com/api-keys", "Create new secret key",
        "Tính theo lượng dùng, tách biệt với gói ChatGPT Plus. Cần nạp tiền ở mục Billing.",
        listOf("Bấm nút bên dưới để mở trang khóa của OpenAI.", "Đăng nhập hoặc tạo tài khoản.", "Nạp một khoản nhỏ ở mục Billing nếu trang yêu cầu.", "Bấm Create new secret key, đặt tên tùy ý.")),
    Hang(Providers.Nha.DEEPSEEK, "DeepSeek", "https://platform.deepseek.com/api_keys", "Create new API key",
        "Mặc định nối DeepSeek V4.1 Flash (deepseek-flash, ngữ cảnh 1M token). Tính theo lượng dùng, giá rất thấp. Cần nạp tiền trước.",
        listOf("Bấm nút bên dưới để mở trang khóa của DeepSeek.", "Đăng nhập hoặc tạo tài khoản.", "Nạp một khoản nhỏ nếu trang yêu cầu.", "Bấm Create new API key.")),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuideApiScreen(go: (Screen) -> Unit) {
    val context = LocalContext.current
    var chon by remember { mutableStateOf(0) }
    val h = HANG[chon]
    fun hinh(ten: String) = context.resources.getIdentifier(ten, "drawable", context.packageName)
    Page("Hướng dẫn nối AI của bạn") {
        item {
            Panel {
                Text("Nối AI là gì?", style = MaterialTheme.typography.titleSmall)
                Text("Khi có mạng, PAOS có thể nhờ Claude, ChatGPT, Gemini hoặc DeepSeek trả lời giúp. Bạn cần một \"khóa API\": giống chìa khóa riêng của bạn ở hãng đó. Khóa do bạn tự tạo, tự trả phí. PAOS không thu phí và không giữ khóa của bạn (khóa lưu mã hóa trong máy). Không nối vẫn dùng được AI trên máy.",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Text("1. Chọn hãng AI bạn muốn dùng", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { HANG.forEachIndexed { k, x -> FilterChip(chon == k, { chon = k }, { Text(x.ten) }) } }
        }
        item { Panel { Text("Chi phí", style = MaterialTheme.typography.titleSmall); Text(h.phi, style = MaterialTheme.typography.bodyMedium) } }
        item {
            Text("2. Làm theo 4 bước ở trang của ${h.ten}", style = MaterialTheme.typography.titleSmall)
        }
        h.buoc.forEachIndexed { k, chu ->
            item {
                Panel {
                    Text("Bước ${k + 1}. $chu", style = MaterialTheme.typography.bodyMedium)
                    val id = hinh("gd_${h.nha.id}_${k + 1}")
                    if (id != 0) Image(painterResource(id), "Hình minh họa bước ${k + 1}", Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.FillWidth)
                }
            }
        }
        item {
            Button({ context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(h.trang)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }, Modifier.fillMaxWidth()) { Text("Mở trang tạo khóa của ${h.ten}") }
            Text("Nút bạn cần bấm ở trang đó thường tên là \"${h.tenNut}\" (tiếng Anh). Trang của hãng có thể đổi giao diện; nếu khác hình, hãy tìm nút có ý nghĩa tương tự.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Text("3. Dán khóa vào PAOS", style = MaterialTheme.typography.titleSmall)
            val id = hinh("gd_dan_khoa"); if (id != 0) Image(painterResource(id), "Hình dán khóa", Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.FillWidth)
            Text("Trở lại PAOS, chọn đúng hãng, dán khóa vào ô rồi bấm Lưu.", style = MaterialTheme.typography.bodyMedium)
        }
        item { AiAccountsPanel(nhaBanDau = h.nha) }
        item {
            Text("4. Thử xem khóa có dùng được không", style = MaterialTheme.typography.titleSmall)
            val id = hinh("gd_thu_khoa"); if (id != 0) Image(painterResource(id), "Hình thử khóa", Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.FillWidth)
            Text("Bấm Thử khóa ở khung trên. Hiện dấu ✓ là xong. Nếu báo lỗi: kiểm tra đã nạp tiền, hoặc sao chép thiếu ký tự thì tạo khóa mới và dán lại.", style = MaterialTheme.typography.bodyMedium)
        }
        item {
            Panel {
                Text("An toàn cho bạn", style = MaterialTheme.typography.titleSmall)
                Text("• Không gửi khóa cho ai, không đăng lên mạng xã hội.\n• Nếu lộ khóa, vào trang của hãng, xoá khóa đó và tạo khóa mới.\n• Đặt hạn mức chi tiêu ở trang của hãng nếu có.\n• Nội dung y khoa chỉ để tham khảo, không thay thế thầy thuốc.", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton({ go(Screen.TOOLS) }, Modifier.fillMaxWidth()) { Text("Xem thêm AI và công cụ mở") }
        }
    }
}
