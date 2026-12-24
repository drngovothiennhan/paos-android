package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.ai.SkillPack

/**
 * Trợ lý dẫn đường cho người mới: trả lời các câu "làm sao bắt đầu / nối AI / tạo tài khoản…" bằng luật cứng,
 * chạy cả khi chưa cài mô hình và không có mạng; mở thẳng màn hình hướng dẫn tương ứng.
 * Phần thuần (không dùng Android) để kiểm thử.
 */
object HuongDan {
    class Dap(val loi: String, val den: Screen?)

    /** Kiến thức ngắn đưa cho AI trên máy khi bản chuẩn, để câu hỏi tự do về cách dùng vẫn đúng. */
    const val TRI_THUC = "Bạn là người dẫn đường cho người mới dùng PAOS. Sự thật về app: " +
        "(1) PAOS dùng được ngay không cần tài khoản: ghi chú, việc, ghi âm, quét chữ, tri thức, trợ lý AI trên máy. " +
        "(2) Muốn trợ lý thông minh hơn khi có mạng: nối khóa API của chính bạn (nên bắt đầu bằng Gemini vì có mức miễn phí; cũng dùng được Claude, ChatGPT, DeepSeek) ở Cài đặt, mục Hướng dẫn nối AI; phí nếu có do bạn trả cho hãng. " +
        "(3) Tài khoản PAOS là tùy chọn, chỉ để nhận cập nhật và thông báo, tạo bằng thư hoặc Google. " +
        "(4) Tab Công cụ có đường dẫn tới các AI, công cụ mở và MCP. " +
        "(5) Tài khoản Google đã đăng nhập trên điện thoại dùng được ngay, không cần khóa API: tab Công cụ, mục Google trên điện thoại cho PAOS đọc lịch Google, mở nhanh Gmail, Drive, Tài liệu, Trang tính; tệp Google Drive chọn được ở Nạp tri thức, Thư mục, Văn phòng. " +
        "Luôn chỉ đúng tên màn hình cần mở, từng bước ngắn."

    private fun n(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    private fun co(t: String, vararg k: String) = k.any { t.contains(it) }

    // Nhờ làm ra một thứ gì đó thì luôn là việc của AI, dù trong câu có chữ "giúp tôi", "hướng dẫn", "Gmail" hay "ChatGPT".
    private val NHO_LAM = Regex("""^(?:(?:em|ban|paos|hay|oi|nho|hay giup|giup|giup toi|giup em|giup anh|cho toi|toi muon|toi can) )*(?:viet|soan|dich|tom tat|giai thich|so sanh|phan tich|lap|len|ke|goi y|tra loi|sua|kiem tra|tinh|nhac|them viec|ghi|tim|thiet ke|ve|dat|chon|liet ke|tao (?!tai khoan)|lam (?!sao|the nao|duoc))\b""")
    private val CACH = Regex("""\b(?:lam sao|lam the nao|cach|huong dan|chi (?:toi|em|anh|cach)|o dau|the nao|nhu the nao|muon|can)\b""")
    private val NOI = Regex("""\b(?:noi|ket noi|dang nhap|dang ky|lay|dan|nhap|them|cai|bat|khoa|key|api|lien ket)\b""")
    // Hỏi trống không về PAOS: cả câu chỉ có chừng này chữ.
    private val HOI_PAOS = Regex("""^(?:(?:em|ban|paos|oi) )*(?:(?:giup|huong dan|chi|tro giup)(?: (?:toi|em|anh|minh|ban))?(?: (?:voi|di|nhe|cach|cach dung|dung|su dung|dung paos|su dung paos|dung app|dung ung dung nay))*|bat dau(?: (?:tu dau|the nao|nhu the nao))?|(?:toi |minh )?(?:lam sao (?:de )?|cach )?(?:dung|su dung)(?: paos| app| ung dung)?(?: nay)?(?: (?:the nao|nhu the nao|lam sao))?|xem lai gioi thieu|(?:em |ban |paos )?(?:lam|giup) duoc (?:gi|nhung gi)|paos la gi)$""")

    fun phanTich(q: String): Dap? {
        val t = n(q)
        if (t.isEmpty() || t.length > 120 || NHO_LAM.containsMatchIn(t)) return null
        val cach = CACH.containsMatchIn(t); val noi = NOI.containsMatchIn(t)
        return when {
            HOI_PAOS.matches(t) -> Dap("PAOS dùng được ngay, không cần tài khoản. Bạn cứ nhờ em ghi lại cuộc họp, thêm việc cần làm hay tính nhanh một con số. Muốn hỏi đáp thông minh hơn, em hướng dẫn bạn cài AI trên máy hoặc nối AI của bạn; muốn nhận thông báo cập nhật thì tạo tài khoản PAOS. Bạn chỉ cần hỏi em cách làm.", null)
            co(t, "khoa api", "khoa ai", "key ai", "api key", "noi ai", "ket noi ai", "dang nhap ai", "tai khoan ai") || (co(t, "api", "chatgpt", "claude", "gemini", "deepseek") && noi && cach) ->
                Dap("Để nối AI của bạn: lấy một khóa API ở trang của hãng (Claude, ChatGPT, Gemini hoặc DeepSeek), dán vào PAOS rồi bấm Thử khóa. Em mở hướng dẫn từng bước kèm hình cho bạn đây. Khóa do bạn tự trả phí và chỉ lưu trong máy.", Screen.GUIDE_API)
            co(t, "mcp", "cong cu ai", "cong cu mo", "dang nhap chatgpt") || Regex("^mo (?:chatgpt|claude|gemini)$").matches(t) ->
                Dap("Đây là nơi tập hợp các AI, công cụ mở và MCP. Bạn tự đăng nhập tài khoản của mình ở trang của từng hãng; PAOS không giữ mật khẩu.", Screen.TOOLS)
            co(t, "lich google", "google calendar", "gmail", "google drive", "tai khoan google", "noi google", "dung google") && (noi || cach) && !co(t, "paos") ->
                Dap("PAOS dùng tài khoản Google đã đăng nhập trên điện thoại, không cần khóa API. Bật \"Cho đọc lịch\" để lịch Google hiện ở Trang chủ và trợ lý biết lịch hôm nay; mở nhanh Gmail, Drive, Tài liệu, Trang tính; tệp trên Google Drive chọn được ở Nạp tri thức, Thư mục, Văn phòng. Em mở tab Công cụ, mục Google trên điện thoại.", Screen.TOOLS)
            co(t, "dang ky", "tao tai khoan", "dang nhap paos", "tai khoan paos", "nhan cap nhat") ->
                Dap("Tài khoản PAOS là tùy chọn, chỉ để nhận cập nhật và thông báo của PAOS. Bạn tạo bằng thư điện tử hoặc Google. Em mở màn Tài khoản cho bạn.", Screen.ACCOUNT)
            co(t, "ai tren may", "mo hinh ai", "cai ai", "tai ai") && (cach || noi) || cach && co(t, "khong co mang", "khong can mang", "offline") && co(t, "ai", "paos") ->
                Dap("AI trên máy chạy không cần mạng và không gửi dữ liệu đi đâu. Bạn chọn gói phù hợp với máy trong màn Thiết bị và AI, bấm Tải về một lần qua Wi-Fi.", Screen.DEVICE)
            else -> null
        }
    }
}
