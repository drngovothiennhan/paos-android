package com.drtamphuc.aiteam.os.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.ai.KeyVault
import com.drtamphuc.aiteam.os.ai.PhapLy
import com.drtamphuc.aiteam.os.ai.Providers
import kotlinx.coroutines.launch

private const val GEMINI_KEY_URL = "https://aistudio.google.com/apikey"

/**
 * Hướng dẫn lấy khóa Gemini miễn phí (30 giây) & tự chủ AI dạng Slide trực quan 5 trang có minh họa giao diện.
 * Dùng chung tại thẻ Hệ sinh thái Google (Kết nối) và mục Cài đặt nâng cao.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HopSlideGemini(onDong: () -> Unit, onDaLuu: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { 5 })
    var keyInput by remember { mutableStateOf("") }
    var daCoKey by remember { mutableStateOf(KeyVault.co(context, Providers.Nha.GEMINI)) }
    var baoLoi by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDong,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaosIconBadge(icon = R.drawable.lu_sparkles, size = 32.dp, iconSize = 16.dp, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text("Khóa Gemini miễn phí (30 giây)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Trang ${pager.currentPage + 1} / 5 · Vuốt ngang để xem slide", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth()) { page ->
                    when (page) {
                        0 -> SlideLoiIch()
                        1 -> SlideMoAiStudio {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GEMINI_KEY_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                        2 -> SlideTaoVaChep()
                        3 -> SlideDanVaLuu(
                            value = keyInput,
                            daCo = daCoKey,
                            loi = baoLoi,
                            onChange = { keyInput = it; baoLoi = null },
                            onDanTuBoNho = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val txt = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                val hopLe = KeyVault.khoaGemini(txt)
                                if (hopLe != null) {
                                    keyInput = hopLe
                                    baoLoi = null
                                } else {
                                    keyInput = txt.trim()
                                    baoLoi = if (txt.isBlank()) "Bộ nhớ tạm đang trống." else "Chuỗi vừa dán chưa phải khóa Gemini, hãy chép lại từ Google AI Studio."
                                }
                            },
                            onLuu = {
                                val k = KeyVault.khoaGemini(keyInput)
                                if (k == null) {
                                    baoLoi = "Khóa Gemini bắt đầu bằng AQ. hoặc AIza, hãy chép đủ cả chuỗi."
                                } else {
                                    PhapLy.dongY(context)
                                    KeyVault.luu(context, Providers.Nha.GEMINI, k, Providers.Nha.GEMINI.modelMacDinh)
                                    daCoKey = true
                                    baoLoi = null
                                    onDaLuu()
                                    Toast.makeText(context, "Đã lưu khóa Gemini mã hóa trên máy!", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                        else -> SlideNangCaoTuChu()
                    }
                }
                // Chấm chỉ báo trang slide
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    repeat(5) { i ->
                        val active = pager.currentPage == i
                        Box(
                            Modifier
                                .padding(horizontal = 3.dp)
                                .height(7.dp)
                                .width(if (active) 20.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (pager.currentPage < 4) {
                Button({ scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) { Text("Tiếp ›") }
            } else {
                Button(onDong) { Text("Hoàn tất") }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pager.currentPage > 0) {
                    TextButton({ scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) { ChuHinh("‹ Trước") }
                }
                TextButton(onDong) { Text("Đóng") }
            }
        },
    )
}

@Composable
private fun KhungMinhHoa(tieuDe: String, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) Color(0xFF1A2420) else Color(0xFFF3F6F4),
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tieuDe, style = MaterialTheme.typography.labelSmall, color = cs.primary, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SlideLoiIch() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Lợi ích khi gắn khóa Gemini miễn phí", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        KhungMinhHoa("4 QUYỀN LỢI NỔI BẬT CHO SINH VIÊN") {
            listOf(
                "✓ Miễn phí gói học tập hằng ngày, không cần thẻ ngân hàng hay máy chủ riêng.",
                "✓ Trả lời tiếng Việt y khoa mượt, đọc PDF, slide bài giảng & ảnh chụp giáo trình.",
                "✓ Tự tra Google có dẫn nguồn khi hỏi kiến thức mới.",
                "✓ Khóa lưu mã hóa AES-GCM riêng trên điện thoại, PAOS không gửi khóa ra ngoài.",
            ).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun SlideMoAiStudio(onMo: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Bước 1 · Mở Google AI Studio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("Đăng nhập bằng chính 1 tài khoản Google bạn vừa nối với PAOS.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        KhungMinhHoa("MINH HỌA TRÌNH DUYỆT") {
            Surface(shape = RoundedCornerShape(10.dp), color = cs.surface, border = BorderStroke(1.dp, cs.outlineVariant)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Lu(R.drawable.lu_sparkles, Modifier.size(14.dp), tint = cs.primary)
                    Text("aistudio.google.com/apikey", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace), color = cs.onSurface)
                }
            }
            Text("Chọn tài khoản Gmail của bạn → đồng ý điều khoản Google AI Studio (chỉ cần làm 1 lần đầu).", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Button(onMo, modifier = Modifier.fillMaxWidth().paosPressScale(haptic = true)) {
            Text("Mở Google AI Studio ngay ↗")
        }
    }
}

@Composable
private fun SlideTaoVaChep() {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Bước 2 · Bấm Create API key & Chép khóa", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        KhungMinhHoa("MINH HỌA THAO TÁC TRÊN GOOGLE AI STUDIO") {
            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1A73E8)) {
                Text("+ Create API key", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            Text("1. Bấm nút xanh Create API key ở góc trên bên phải.", style = MaterialTheme.typography.bodySmall)
            Text("2. Chọn project mặc định (hoặc Create API key in new project).", style = MaterialTheme.typography.bodySmall)
            Surface(shape = RoundedCornerShape(10.dp), color = cs.surface, border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("AIzaSyB9xK•••••••••••••••", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace))
                    Text("Copy", style = MaterialTheme.typography.labelMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                }
            }
            Text("3. Bấm nút chép cạnh API Key rồi quay lại PAOS.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SlideDanVaLuu(
    value: String,
    daCo: Boolean,
    loi: String?,
    onChange: (String) -> Unit,
    onDanTuBoNho: () -> Unit,
    onLuu: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Bước 3 · Dán & Lưu vào PAOS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (daCo) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                ChuHinh("✓ Máy đã lưu khóa Gemini mã hóa. Bạn có thể dùng ngay hoặc dán khóa mới để thay thế.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(10.dp))
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Dán khóa vừa chép") },
        )
        loi?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onDanTuBoNho, modifier = Modifier.weight(1f)) { Text("Dán 1 chạm") }
            Button(onLuu, enabled = value.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Lưu khóa") }
        }
    }
}

@Composable
private fun SlideNangCaoTuChu() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Nâng cao · Tự dựng Máy chủ & MCP", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        KhungMinhHoa("LỘ TRÌNH LÊN PAOS PRO TỰ CHỦ (0 ĐỒNG)") {
            listOf(
                "1. Đăng ký Oracle Cloud Always Free (ARM 4 OCPU · 24 GB RAM miễn phí trọn đời).",
                "2. Tạo máy ảo Ubuntu đứng tên bạn, đặt cảnh báo chi phí, giữ riêng khoá đăng nhập.",
                "3. Gắn thêm API đa AI (Gemini, DeepSeek, Claude, OpenAI) và bật 6 MCP Y khoa (Google Workspace, PubMed, Obsidian, PDF, Fetch, GitHub).",
            ).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Các bước chi tiết nằm ở Ứng dụng → Máy chủ riêng.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
