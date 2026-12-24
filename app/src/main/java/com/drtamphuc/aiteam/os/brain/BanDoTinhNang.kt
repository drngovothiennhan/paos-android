package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.ai.SkillPack

/**
 * Bản đồ tính năng PAOS cho PAOS Brain: mỗi tính năng có tên gọi, màn hình, cách dùng và (nếu an toàn) việc làm thay.
 * Brain dùng bản đồ này để mở đúng màn, chỉ cách dùng, giải thích tính năng và điều khiển các chỉnh đặt đơn giản,
 * chạy ngay trên máy, không cần mạng hay mô hình viết chữ. Phần thuần (không dùng Android) để kiểm thử.
 */
object BanDoTinhNang {
    /**
     * @param tu cụm gọi tên (không dấu, chữ thường); cụm đầu là tên chính.
     * @param chiMay tính năng chỉ có khi dùng máy chủ riêng; bản chuẩn chỉ giải thích và gợi ý thay thế.
     * @param lam các lệnh làm thay: cụm lệnh (không dấu) → mã việc.
     */
    class TinhNang(
        val id: String, val ten: String, val tu: List<String>, val man: Screen?, val moTa: String, val cach: String,
        val chiMay: Boolean = false, val lam: List<Pair<String, String>> = emptyList(),
    )

    class Dap(val loi: String, val den: Screen?, val lam: String? = null, val id: String,
        /** Câu có ý mở hoặc hỏi cách dùng thì mới tự chuyển màn; câu chỉ nhắc qua tên tính năng thì trả lời tại chỗ. */
        val chuyen: Boolean = true)

    // Quy định 21/12: mỗi người tự setup dịch vụ AI và máy chủ của mình; bản chuẩn không kèm máy chủ.
    private const val CHI_MAY = "cần máy chủ riêng chạy 24/7. Bản PAOS chuẩn không kèm máy chủ: bạn tự đăng ký, tự dựng nếu cần."

    val DS: List<TinhNang> = listOf(
        // ── Các tab chính ──
        TinhNang("trang-chu", "Trang chủ", listOf("trang chu", "man hinh chinh", "hom nay", "tab hom nay"), Screen.HOME,
            "Trang chủ (tab Hôm nay) gom lịch, việc hôm nay, ghi chú gần đây và lối tắt.",
            "Bấm Hôm nay ở thanh dưới. Kéo xuống cuối trang để Sắp xếp Trang chủ hoặc Thêm widget."),
        TinhNang("tro-ly", "Trợ lý", listOf("tro ly", "tro ly paos", "hoi paos", "chat voi paos"), Screen.ASSISTANT,
            "Trợ lý PAOS nhận câu hỏi và lệnh bằng chữ hoặc giọng nói, chạy trên máy được cả khi mất mạng.",
            "Bấm Trợ lý ở thanh dưới, gõ hoặc bấm nút micro rồi nói. Cứ nói tự nhiên như nói với thư ký: nhờ ghi lại cuộc họp 8 giờ sáng mai, tính 15% của 2 400 000, hay mở phần cài đặt."),
        TinhNang("cong-cu", "Kết nối của tôi & MCP", listOf("cong cu ai", "cong cu", "tab cong cu", "ket noi cua toi", "ai khac", "danh muc ai"), Screen.TOOLS,
            "Màn Kết nối của tôi gom Google (đăng nhập một lần), Trung tâm Mở rộng Pro (AI, MCP, Agent, Máy ảo) và khóa AI riêng.",
            "Mở Thêm → Kết nối của tôi (hoặc nói \"mở mcp\")."),
        TinhNang("tri-thuc", "Tri thức", listOf("nap tri thuc", "tri thuc", "nap kien thuc", "nap tai lieu", "tab tri thuc"), Screen.KNOWLEDGE,
            "Tab Tri thức là nơi nạp tài liệu cho AI trên máy và quản lý Kho tri thức, kỹ năng.",
            "Bấm Tri thức ở thanh dưới, chọn Chọn tệp để nạp (PDF, Word, ảnh, tệp trên Google Drive) hoặc Nạp gói .paos."),
        TinhNang("them", "Mục Thêm", listOf("tab them", "muc them", "ung dung va phan he", "ung dung paos"), Screen.APPS,
            "Mục Thêm liệt kê mọi ứng dụng nhỏ của PAOS: ghi chú, việc, ghi âm, quét chữ, văn phòng, thư mục, cài đặt…",
            "Bấm Thêm ở thanh dưới rồi chạm vào ứng dụng cần dùng."),
        // ── Ứng dụng nhỏ ──
        TinhNang("khong-gian", "Ký Ức", listOf("ky uc", "khong gian", "anh da luu", "noi dung da luu", "anh chup man hinh da luu"), Screen.KHONG_GIAN,
            "Nơi giữ ảnh chụp màn hình, đoạn chữ và liên kết bạn đưa vào PAOS; PAOS đọc chữ trong ảnh, nhặt ngày hẹn và gợi ý việc.",
            "Ở app khác, bấm Chia sẻ rồi chọn Lưu vào PAOS. Xem lại ở Thêm → Ký Ức."),
        TinhNang("phim-tat", "Phím tắt nhớ ngay", listOf("phim tat", "phim am luong", "gan phim", "phim cung", "phim nong", "nho man hinh"), Screen.SETTINGS,
            "Chụp màn hình là PAOS nhớ, dùng phím riêng của máy hoặc cách chụp thường ngày. Thêm phím âm lượng nếu muốn: 2 lần để nhớ, 3 lần để dịch, giữ lâu để nói.",
            "Mở Cài đặt, gạt bật Chụp màn hình là PAOS nhớ. Riêng phím âm lượng cần bật thêm Trợ năng PAOS."),
        TinhNang("dich-man-hinh", "Dịch màn hình", listOf("dich man hinh", "dich anh", "dich hinh"), Screen.SETTINGS,
            "Dịch ngay trên hình màn đang xem, chạy trên máy, không cần khóa AI.",
            "Nhấn phím tắt đã gán, hoặc chụp màn hình rồi Chia sẻ, chọn Dịch bằng PAOS.",
            lam = listOf("dich anh" to "mo_dich-anh", "dich hinh" to "mo_dich-anh")),
        TinhNang("chep-loi-truc-tiep", "Chép lời trực tiếp", listOf("chep loi truc tiep", "nghe va chep", "chep loi va dich"), Screen.SETTINGS,
            "Nghe tới đâu hiện chữ tới đó, dịch theo từng câu nếu muốn.",
            "Thêm ô Chép lời vào Cài đặt nhanh, hoặc gán cho phím tắt.",
            lam = listOf("chep loi truc tiep" to "mo_nghe", "nghe va chep" to "mo_nghe", "chep loi va dich" to "mo_nghe", "bat phu de" to "mo_nghe", "phu de noi" to "mo_nghe")),
        TinhNang("ghi-chu", "Ghi chú", listOf("ghi chu", "so ghi chu", "so tay", "note"), Screen.NOTES,
            "Ghi chú lưu trên máy, tìm lại nhanh, dùng được khi mất mạng.",
            "Mở Thêm → Ghi chú, bấm Thêm để viết; ô Tìm ghi chú ở đầu trang. Nhanh hơn: nói với Trợ lý điều cần ghi, em lưu thành ghi chú."),
        TinhNang("tim-ghi-chu", "Tìm ghi chú", listOf("tim ghi chu", "tim lai ghi chu", "tim note"), Screen.NOTES,
            "Tìm theo chữ trong mọi ghi chú trên máy.",
            "Mở Ghi chú, gõ vào ô Tìm ghi chú ở đầu trang."),
        TinhNang("xoa-ghi-chu", "Xoá ghi chú", listOf("xoa ghi chu", "thung rac", "khoi phuc ghi chu", "lay lai ghi chu", "ghi chu da xoa"), Screen.NOTES,
            "Ghi chú xoá vào Thùng rác trước, khôi phục lại được.",
            "Mở Ghi chú, chạm vào ghi chú rồi chọn Xoá (vào Thùng rác). Muốn lấy lại, chọn Khôi phục."),
        TinhNang("viec", "Việc hôm nay", listOf("viec hom nay", "so viec", "danh sach viec", "cong viec", "viec can lam", "todo"), Screen.TASKS,
            "Sổ việc có hạn, nhắc việc hôm nay ở Trang chủ.",
            "Mở Thêm → Việc hôm nay, bấm Việc mới; chạm ô tròn để đánh dấu xong. Nhanh hơn: nói với Trợ lý việc cần làm và hạn, ví dụ nộp báo cáo vào ngày mai."),
        TinhNang("xong-viec", "Đánh dấu xong việc", listOf("danh dau xong", "xong viec", "hoan thanh viec", "tick viec"), Screen.TASKS,
            "Việc xong được gạch đi và không còn nhắc.",
            "Mở Việc hôm nay, chạm ô tròn bên trái việc đó."),
        TinhNang("ghi-am", "Ghi âm", listOf("ghi am", "ghi am hop", "thu am", "ghi am cuoc hop"), Screen.RECORD,
            "Ghi âm chuyển thành chữ; có chế độ Ghi nhanh và Ghi âm họp.",
            "Mở Thêm → Ghi âm, chọn Ghi nhanh hoặc Ghi âm họp, bấm ghi; xong bấm Dừng và lưu. Bấm Nhờ PAOS tóm tắt để có bản tóm tắt."),
        TinhNang("tom-tat", "Tóm tắt bản ghi", listOf("tom tat ghi am", "tom tat cuoc hop", "tom tat bien ban", "bien ban hop"), Screen.RECORD,
            "PAOS tóm tắt nội dung ghi âm thành ý chính.",
            "Ghi âm xong, bấm Nhờ PAOS tóm tắt. Cần AI Team, khóa API hoặc PAOS Brain trên máy để tóm tắt hay."),
        TinhNang("buoi-hoc", "Cuộc họp", listOf("mo cuoc hop", "vao cuoc hop", "bat dau cuoc hop", "buoi hoc", "vao hoc", "hoc bai", "ghi bai giang", "tom tat buoi hoc"), Screen.LESSON,
            "Cuộc họp ghi lại bài giảng và làm bản tóm tắt cuộc họp.",
            "Mở Thêm → Cuộc họp, đặt Tên cuộc họp rồi bấm Bắt đầu cuộc họp; xong bấm Kết thúc."),
        TinhNang("quet-chu", "Quét chữ", listOf("quet chu", "quet tai lieu", "lay chu tu anh", "nhan dang chu", "ocr", "chup tai lieu"), Screen.SCAN,
            "Quét chữ lấy chữ từ ảnh hoặc giấy tờ, chạy trên máy.",
            "Mở Thêm → Quét chữ, bấm Chụp tài liệu hoặc Chọn ảnh có sẵn; chữ hiện ở Nội dung đã nhận dạng, bấm Lưu Ghi chú để giữ lại."),
        TinhNang("sua-anh", "Sửa ảnh", listOf("sua anh", "chinh anh", "lam dep anh", "xoa vat trong anh", "tach nen", "xoa nen anh", "mo nen", "lam net anh", "khu bong giay", "che so dien thoai trong anh", "cat anh"), null,
            "Sửa ảnh làm ngay trên máy: tự làm đẹp, xoá vật thừa, làm nét, khử bóng trên giấy, mờ nền, tách nền, che số riêng tư. Ảnh gốc luôn giữ nguyên.",
            "Mở Thêm → Sửa ảnh rồi chọn ảnh. Ở app khác, bấm Chia sẻ rồi chọn Sửa ảnh bằng PAOS.",
            lam = listOf("sua anh" to "mo_sua-anh", "chinh anh" to "mo_sua-anh", "lam dep anh" to "mo_sua-anh", "xoa vat trong anh" to "mo_sua-anh", "lam net anh" to "mo_sua-anh", "tach nen anh" to "mo_sua-anh", "xoa nen anh" to "mo_sua-anh")),
        TinhNang("tri-nho", "Trí nhớ", listOf("tri nho", "ghi nho lau dai", "nho giup", "bo nho"), Screen.MEMORY,
            "Trí nhớ giữ những điều PAOS nên nhớ về bạn (đã duyệt), dùng khi trả lời.",
            "Mở Thêm → Trí nhớ, bấm Thêm nhớ hôm nay; điều quan trọng thì Ghim lâu dài."),
        TinhNang("tu-hoc", "PAOS tự học", listOf("paos tu hoc", "tu hoc cua paos", "em hoc toi dau", "ai tren may hoc", "xin lam thu"), Screen.NAO,
            "PAOS học từ những việc AI Team đã làm. Làm đạt trên 95% thì xin phép làm thử trên máy, sai thì trả việc lại.",
            "Mở Thêm → Tự học để xem điểm từng loại việc, cho phép hoặc rút quyền."),
        TinhNang("ngan-ung-dung", "Ngăn ứng dụng", listOf("ngan ung dung", "tat ca ung dung", "danh sach ung dung", "ung dung tren may", "app tren may", "tim ung dung"), Screen.DRAWER,
            "Ngăn ứng dụng liệt kê mọi ứng dụng cài trên điện thoại, có ô tìm.",
            "Mở Thêm → Ngăn ứng dụng, hoặc vuốt lên ở Trang chủ; gõ tên vào ô Tìm ứng dụng. Hoặc nhờ Trợ lý mở ứng dụng bằng tên, như Zalo."),
        TinhNang("van-phong", "Văn phòng", listOf("van phong", "word", "excel", "powerpoint", "mo tep word", "mo file excel", "bang tinh"), Screen.APPS,
            "Văn phòng mở tệp Word, Excel, PowerPoint, PDF trên máy hoặc Google Drive bằng ứng dụng phù hợp.",
            "Mở Thêm → Văn phòng, chọn tệp; máy hỏi mở bằng ứng dụng nào (Word, Google Tài liệu…)."),
        TinhNang("thu-muc", "Thư mục", listOf("thu muc", "tep", "file", "tai lieu tren may", "quan ly tep"), Screen.APPS,
            "Thư mục chọn và mở mọi tệp trên máy hoặc Google Drive.",
            "Mở Thêm → Thư mục rồi chọn tệp."),
        TinhNang("thiet-bi", "Thiết bị và AI", listOf("thiet bi va ai", "thiet bi", "ai tren may", "mo hinh ai", "goi ai"), Screen.DEVICE,
            "Thiết bị và AI cho biết máy mạnh đến đâu và cài AI chạy trên máy (PAOS Brain lite, PAOS Brain Pro).",
            "Mở Thêm → Thiết bị & AI, chọn gói phù hợp và bấm Tải về máy (nên dùng Wi-Fi)."),
        TinhNang("cai-dat", "Cài đặt", listOf("cai dat", "thiet lap", "tuy chinh"), Screen.SETTINGS,
            "Cài đặt chỉnh giao diện, thông báo, màn hình chính, robot, tên gọi và cập nhật.",
            "Mở Thêm → Cài đặt, hoặc nút bánh răng ở Trang chủ."),
        TinhNang("tai-khoan", "Quản lý tài khoản", listOf("quan ly tai khoan", "tai khoan paos", "tai khoan", "dang ky", "tao tai khoan", "dang nhap paos", "dang nhap"), Screen.ACCOUNT,
            "Tài khoản PAOS là tùy chọn, để nhận Kho tri thức Y khoa, cập nhật và thông báo của PAOS.",
            "Mở tab Thêm → Quản lý tài khoản, bấm Tiếp tục với Google, hoặc điền thư và mật khẩu rồi bấm Tiếp tục. Thư mới thì PAOS tạo tài khoản luôn."),
        TinhNang("dang-xuat", "Đăng xuất, xoá tài khoản", listOf("dang xuat", "xoa tai khoan", "huy tai khoan"), Screen.ACCOUNT,
            "Đăng xuất hoặc xoá hẳn tài khoản PAOS; ghi chú, việc trên máy vẫn giữ.",
            "Mở tab Thêm → Quản lý tài khoản, bấm Đăng xuất hoặc Xoá tài khoản (xoá vĩnh viễn, không lấy lại được)."),
        TinhNang("noi-ai", "Nối AI của bạn", listOf("noi ai", "khoa api", "api key", "huong dan noi ai", "ket noi chatgpt", "ket noi claude", "ket noi gemini", "ket noi deepseek", "noi chatgpt", "noi claude", "noi gemini", "noi deepseek", "them khoa"), Screen.GUIDE_API,
            "Nối khóa API của chính bạn (Claude, ChatGPT, Gemini, DeepSeek) để trợ lý thông minh hơn khi có mạng; bạn tự trả phí cho hãng.",
            "Mở Cài đặt → Hướng dẫn nối AI của bạn, lấy khóa ở trang của hãng, dán vào PAOS rồi bấm Thử. Khóa chỉ lưu trong máy."),
        TinhNang("ai-cua-toi", "AI của bạn", listOf("ai cua toi", "ai cua ban", "tinh nang ai", "dung duoc ai gi", "dung duoc ai nao", "ai nao da noi", "da noi ai nao", "ai da noi"), Screen.GUIDE_API,
            "Xem tính năng AI nào đang dùng được theo các khóa bạn đã nối, tính năng nào cần nối thêm, tính năng nào cần máy chủ riêng.",
            "Mở Cài đặt → Hướng dẫn nối AI của bạn, xem mục Tính năng AI của bạn."),
        // ── Trợ lý ──
        TinhNang("rieng-tu", "Chế độ riêng tư", listOf("rieng tu", "che do rieng tu", "chi ai tren may", "khong gui du lieu"), Screen.ASSISTANT,
            "PAOS không còn chế độ Riêng tư. Có mạng thì câu hỏi được gửi tới AI Team hoặc AI bạn đã nối; mất mạng thì AI local trên máy trả lời.",
            "Điều bạn không muốn gửi đi thì đừng nhập vào Trợ lý; hãy lưu ở Ghi chú trên máy."),
        TinhNang("cuoc-moi", "Cuộc mới", listOf("cuoc moi", "cuoc tro chuyen moi", "xoa hoi thoai", "bat dau lai"), Screen.ASSISTANT,
            "Cuộc mới xoá hội thoại đang có để hỏi chuyện khác.",
            "Ở Trợ lý, bấm Cuộc mới góc trên."),
        TinhNang("noi", "Nói với PAOS", listOf("noi voi paos", "nhap bang giong noi", "ra lenh bang giong", "giong noi", "micro", "mic"), Screen.ASSISTANT,
            "Ra lệnh bằng giọng nói tiếng Việt; nói xong PAOS tự làm.",
            "Ở Trợ lý bấm nút micro rồi nói; nút micro trên mọi màn hình cũng đưa bạn vào Trợ lý và nghe ngay."),
        TinhNang("doc-to", "Đọc to câu trả lời", listOf("doc to", "doc cau tra loi", "doc thanh tieng", "loa"), Screen.ASSISTANT,
            "PAOS đọc to câu trả lời bằng giọng tiếng Việt.",
            "Dưới câu trả lời, bấm biểu tượng loa; bấm lần nữa để dừng."),
        TinhNang("sao-chep", "Sao chép câu trả lời", listOf("sao chep cau tra loi", "copy cau tra loi", "chep cau tra loi"), Screen.ASSISTANT,
            "Chép câu trả lời để dán sang ứng dụng khác.",
            "Dưới câu trả lời, bấm biểu tượng sao chép."),
        TinhNang("tra-mang", "Tra mạng", listOf("tra mang", "tra wikipedia", "tim tren mang", "cho phep tra mang"), Screen.ASSISTANT,
            "Khi tri thức trên máy chưa có, PAOS xin phép rồi mới tra Wikipedia; chỉ câu hỏi được gửi đi.",
            "Khi PAOS hỏi, bấm Cho phép tra mạng (hoặc trả lời đồng ý); bấm Không để thôi."),
        TinhNang("tinh", "Tính toán", listOf("tinh toan", "may tinh", "tinh phan tram", "cong tru nhan chia"), Screen.ASSISTANT,
            "Trợ lý tính ngay trên máy: cộng trừ nhân chia, phần trăm.",
            "Hỏi Trợ lý phép tính cần làm, như 15% của 2 400 000 hay 1250 nhân 12."),
        TinhNang("gio", "Xem giờ, ngày", listOf("xem gio", "xem ngay", "hoi gio"), Screen.ASSISTANT,
            "Hỏi giờ, ngày, thứ.",
            "Hỏi Trợ lý mấy giờ rồi hay hôm nay thứ mấy."),
        // ── Tri thức và AI trên máy ──
        TinhNang("kho-y-khoa-paos", "Kho tri thức Y khoa", listOf("kho tri thuc y khoa", "kho y khoa", "kho tri thuc", "tri thuc y khoa", "goi y khoa", "cap nhat kho tri thuc"), Screen.KNOWLEDGE,
            "Kho tri thức Y khoa: bài tóm tắt chia theo chuyên ngành và từng môn để PAOS Brain trả lời ngay trên máy, có ghi nguồn.",
            "Tạo tài khoản PAOS và đăng nhập, rồi mở lại app: kho tự tải và báo đã cập nhật Kho tri thức Y khoa. Xem số tri thức ở tab Tri thức."),
        TinhNang("nap-paos", "Nạp gói .paos", listOf("nap goi paos", "goi paos", "file paos", "nap bo nao", "tep paos"), Screen.KNOWLEDGE,
            "Gói .paos chứa tri thức và kỹ năng đóng gói sẵn, nạp vào máy dùng ngoại tuyến.",
            "Mở tab Tri thức, bấm Nạp gói .paos rồi chọn tệp."),
        TinhNang("ky-nang", "Kỹ năng cho AI trên máy", listOf("ky nang", "ky nang ai", "ky nang cho ai", "bo ky nang"), Screen.KNOWLEDGE,
            "Kỹ năng giúp AI trên máy tính toán, tra cứu, điều hướng và dùng công cụ trong app.",
            "Mở tab Tri thức, phần Kỹ năng cho AI trên máy: bật/tắt từng kỹ năng, nạp kỹ năng lẻ (.json)."),
        TinhNang("cap-nhat-goi-ai", "Cập nhật gói AI trên máy", listOf("cap nhat goi ai", "cap nhat goi ai tren may", "goi ai tren may"), Screen.KNOWLEDGE,
            "Gói AI trên máy là bộ kỹ năng, tri thức do máy chủ của chủ hệ thống phát; bản chuẩn dùng Kho tri thức Y khoa thay thế.",
            "Mở tab Tri thức, bấm Cập nhật gói AI trên máy. Nếu báo chưa đăng nhập máy chủ thì bình thường: kho tri thức của bạn vẫn đầy đủ."),
        TinhNang("paos-brain", "PAOS Brain", listOf("paos brain", "bo nao paos", "bo nao", "cap nhat bo nao"), Screen.DEVICE,
            "PAOS Brain giúp PAOS trả lời khi mất mạng. Bản lite nhẹ, cho máy từ 8 GB RAM; bản Pro cho máy mạnh, viết dài và đọc chữ trong ảnh.",
            "Mở Thiết bị & AI, chọn PAOS Brain lite hoặc PAOS Brain Pro, bấm Tải về máy khi có Wi-Fi. Có bản mới thì PAOS tự cập nhật."),
        TinhNang("qwen-gemma", "Cài AI trên máy", listOf("qwen", "qwen3", "gemma", "gemma 4", "cai ai tren may", "tai ai tren may", "ai tro chuyen"), Screen.DEVICE,
            "AI trên máy chỉ trả lời khi mất mạng hoặc khi không AI nào khác trả lời được. Có hai bản: PAOS Brain lite (nền Qwen3) và PAOS Brain Pro (nền Gemma 4).",
            "Mở Thiết bị & AI, chọn PAOS Brain lite (nhẹ) hoặc PAOS Brain Pro (cần máy mạnh), bấm Tải về máy qua Wi-Fi."),
        TinhNang("du-lieu-di-dong", "Tải bằng dữ liệu di động", listOf("du lieu di dong", "tai bang 4g", "tai bang 3g", "khong co wifi"), Screen.DEVICE,
            "Mặc định PAOS chỉ tải gói AI lớn qua Wi-Fi để đỡ tốn dung lượng 4G.",
            "Mở Thiết bị & AI, bật Tải bằng dữ liệu di động nếu muốn tải không cần Wi-Fi."),
        // ── Google trên điện thoại ──
        TinhNang("google", "Google trên điện thoại", listOf("google tren dien thoai", "tai khoan google", "dung google", "noi google"), Screen.TOOLS,
            "PAOS dùng tài khoản Google đã đăng nhập trên điện thoại, không cần khóa API: lịch Google, Gmail, Drive, Tài liệu, Trang tính.",
            "Mở tab Công cụ, mục Google trên điện thoại."),
        TinhNang("doc-lich", "Đọc lịch Google", listOf("doc lich", "lich google", "google calendar", "lich cua toi", "xem lich", "lich hom nay"), Screen.TOOLS,
            "Cho PAOS đọc lịch Google để hiện lịch ở Trang chủ và trợ lý biết lịch hôm nay.",
            "Mở tab Công cụ, mục Google trên điện thoại, bật Cho đọc lịch và cho phép quyền lịch."),
        TinhNang("them-su-kien", "Thêm sự kiện lịch", listOf("them su kien", "them lich", "dat lich hen", "tao lich hop"), Screen.TOOLS,
            "Thêm sự kiện vào lịch Google của bạn.",
            "Mở tab Công cụ, mục Google trên điện thoại, bấm Thêm sự kiện."),
        TinhNang("gmail", "Gmail", listOf("cach dung gmail", "noi gmail", "mo app gmail"), Screen.TOOLS,
            "PAOS kết nối 1 tài khoản Google dùng chung cho Gmail, Lịch và Drive; chỉ đọc và soạn nháp, không tự gửi thư.",
            "Mở Kết nối của tôi → Google → bấm Tiếp tục với Google."),
        TinhNang("drive", "Google Drive", listOf("google drive", "drive", "tai lieu google", "trang tinh google"), Screen.TOOLS,
            "Mở nhanh Drive, Tài liệu, Trang tính; tệp trên Drive chọn được ở Tri thức, Thư mục, Văn phòng.",
            "Mở tab Công cụ, mục Google trên điện thoại."),
        // ── Giao diện ──
        TinhNang("mau-sac", "Màu sắc giao diện", listOf("mau sac", "doi mau", "giao dien", "chu de mau", "skin"), Screen.SETTINGS,
            "Đổi bộ màu: Tươi trẻ, Ngọc PAOS, Liquid Glass, Giấy ấm, Sắc nét, Trend AI, YHCT Cổ điển.",
            "Mở Cài đặt, phần Giao diện → Màu sắc, chạm bộ màu muốn dùng. Hoặc nhờ Trợ lý đổi màu, như màu giấy ấm.",
            lam = listOf("doi mau ngoc" to "skin_ngoc", "doi mau liquid" to "skin_liquid", "doi mau giay" to "skin_giay", "doi mau sac net" to "skin_obsidian",
                "doi mau trend" to "skin_ai-trend", "doi mau tim" to "skin_ai-trend", "mau tim" to "skin_ai-trend", "tuoi tre" to "skin_tuoi-tre", "giao dien oppo" to "skin_tuoi-tre", "doi mau co" to "skin_co", "mau ngoc" to "skin_ngoc", "mau giay" to "skin_giay", "doi mau xanh duong" to "skin_tuoi-tre", "mau xanh duong" to "skin_tuoi-tre")),
        TinhNang("sang-toi", "Chế độ sáng, tối", listOf("che do toi", "che do sang", "nen toi", "giao dien toi", "dark mode", "sang hay toi"), Screen.SETTINGS,
            "Chọn giao diện Sáng, Tối hoặc Theo máy.",
            "Mở Cài đặt → Sáng hay tối. Hoặc nhờ Trợ lý bật chế độ tối.",
            lam = listOf("bat che do toi" to "mode_toi", "chuyen sang toi" to "mode_toi", "che do toi" to "mode_toi", "nen toi" to "mode_toi", "dark mode" to "mode_toi",
                "giao dien toi" to "mode_toi", "nen den" to "mode_toi", "che do ban dem" to "mode_toi", "che do dem" to "mode_toi", "giao dien den" to "mode_toi",
                "giao dien sang" to "mode_sang", "nen trang" to "mode_sang", "light mode" to "mode_sang",
                "bat che do sang" to "mode_sang", "chuyen sang sang" to "mode_sang", "che do sang" to "mode_sang", "nen sang" to "mode_sang", "theo may" to "mode_auto")),
        TinhNang("co-chu", "Cỡ chữ", listOf("co chu", "chu to", "chu nho", "phong chu", "chu lon"), Screen.SETTINGS,
            "Cỡ chữ Vừa, Lớn, Rất lớn cho người mắt kém.",
            "Mở Cài đặt → Cỡ chữ. Hoặc nhờ Trợ lý cho chữ to hơn.",
            lam = listOf("chu rat lon" to "size_rat-lon", "chu rat to" to "size_rat-lon", "chu to hon" to "size_lon", "phong to chu" to "size_lon", "chu lon" to "size_lon", "chu to" to "size_lon",
                "chu nho lai" to "size_vua", "chu vua" to "size_vua", "chu nho" to "size_vua", "thu nho chu" to "size_vua")),
        TinhNang("mat-robot", "Mặt robot", listOf("mat robot", "doi mat robot", "bieu cam robot", "robot"), Screen.SETTINGS,
            "Chọn kiểu mặt robot của PAOS; robot tự đổi biểu cảm theo việc đang làm.",
            "Mở Cài đặt, phần Mặt robot, chọn kiểu mặt."),
        TinhNang("bong-robot", "Bóng chat robot", listOf("bong chat", "bong robot", "robot noi", "robot tren man hinh"), Screen.SETTINGS,
            "Robot nổi trên màn hình, nhảy lên khi có thông báo.",
            "Mở Cài đặt, phần Bóng chat robot, chọn Luôn hiện / Chỉ khi có thông báo / Tắt; cần cho phép Hiển thị trên ứng dụng khác."),
        TinhNang("ten-goi", "Tên PAOS gọi bạn", listOf("ten paos goi", "doi ten goi", "goi toi la", "ten cua toi", "xung ho"), Screen.SETTINGS,
            "Tên PAOS dùng khi chào bạn; để trống thì lời chào không kèm tên.",
            "Mở Cài đặt, ô Tên PAOS gọi bạn, gõ tên (vd. Lan, anh Minh)."),
        TinhNang("gioi-thieu", "Xem lại phần giới thiệu", listOf("xem lai gioi thieu", "gioi thieu paos", "huong dan ban dau", "huong dan su dung"), Screen.SETTINGS,
            "Xem lại các trang giới thiệu PAOS lúc mới cài.",
            "Mở Cài đặt, bấm Xem lại phần giới thiệu."),
        TinhNang("cap-nhat-app", "Cập nhật PAOS", listOf("cap nhat paos", "cap nhat app", "ban moi", "kiem tra ban moi", "phien ban"), Screen.SETTINGS,
            "PAOS tự báo khi có bản mới; cập nhật giữ nguyên dữ liệu.",
            "Mở Cài đặt, phần cập nhật, bấm Kiểm tra bản mới rồi Cập nhật ngay."),
        TinhNang("thong-bao-paos", "Thông báo của PAOS", listOf("bat thong bao", "thong bao cua paos", "khong nhan duoc thong bao", "gui thu thong bao"), Screen.SETTINGS,
            "Cho PAOS gửi thông báo (cập nhật, nhắc việc).",
            "Mở Cài đặt, phần Thông báo của PAOS, bấm Bật thông báo; Gửi thử một thông báo để kiểm tra."),
        TinhNang("chay-nen", "Chạy nền", listOf("chay nen", "bi tat ngam", "tiet kiem pin", "tu khoi dong"), Screen.SETTINGS,
            "Cho PAOS chạy nền để máy không dừng app khi tắt màn hình.",
            "Mở Cài đặt, bấm Cho chạy nền; máy Xiaomi bấm thêm Tự khởi động."),
        TinhNang("dieu-khoan", "Điều khoản sử dụng AI", listOf("dieu khoan", "phap ly", "chinh sach", "quyen rieng tu cua paos"), Screen.SETTINGS,
            "Điều khoản khi dùng AI trong PAOS.",
            "Mở Cài đặt, phần Tài khoản AI và điều khoản, chạm để đọc."),
        // ── Màn hình chính (launcher) ──
        TinhNang("launcher", "Dùng PAOS làm màn hình chính", listOf("lam man hinh chinh", "launcher", "dung paos lam man hinh chinh", "man hinh chinh mac dinh"), Screen.SETTINGS,
            "Đặt PAOS làm màn hình chính của điện thoại; bỏ lúc nào cũng được.",
            "Mở Cài đặt, thẻ đầu tiên, bấm Dùng PAOS làm màn hình chính. Muốn bỏ: Thôi dùng PAOS (về chế độ thường)."),
        TinhNang("sap-xep", "Sắp xếp Trang chủ", listOf("sap xep trang chu", "doi thu tu trang chu", "an khoi trang chu", "tuy bien trang chu"), Screen.HOME,
            "Đổi thứ tự, ẩn hiện các khối ở Trang chủ.",
            "Kéo xuống cuối Trang chủ, bấm Sắp xếp Trang chủ; xong bấm Xong sắp xếp."),
        TinhNang("widget", "Thêm widget", listOf("widget", "tien ich trang chu", "them tien ich"), Screen.HOME,
            "Gắn widget của ứng dụng khác lên Trang chủ PAOS.",
            "Kéo xuống cuối Trang chủ, bấm Thêm widget rồi chọn."),
        TinhNang("bieu-tuong", "Gói biểu tượng", listOf("goi bieu tuong", "doi bieu tuong", "icon pack", "bieu tuong ung dung"), Screen.SETTINGS,
            "Đổi kiểu biểu tượng ứng dụng bằng gói biểu tượng (Lawnicons…).",
            "Cài gói biểu tượng từ Play, rồi mở Cài đặt, phần Biểu tượng ứng dụng để chọn."),
        TinhNang("cu-chi", "Cử chỉ điều hướng", listOf("cu chi", "vuot de quay lai", "cu chi vuot", "thanh vuot", "phim dieu huong", "dieu huong cua may"), Screen.SETTINGS,
            "Dùng cử chỉ vuốt thay phím điều hướng của máy.",
            "Mở Cài đặt, phần Điều hướng của máy, bấm Mở trang Điều hướng của máy."),
        // ── Điều khiển điện thoại ──
        TinhNang("mo-app", "Mở ứng dụng khác", listOf("mo ung dung", "mo app", "chay ung dung"), Screen.DRAWER,
            "Mở bất kỳ ứng dụng nào trên máy bằng lời.",
            "Nhờ Trợ lý mở ứng dụng bằng tên, như Zalo hay YouTube."),
        TinhNang("rem-thong-bao", "Kéo rèm thông báo", listOf("rem thong bao", "keo rem", "thanh thong bao"), null,
            "Kéo rèm thông báo của máy bằng lời.",
            "Vuốt xuống ở Trang chủ, hoặc nhờ Trợ lý kéo rèm."),
        // ── Chỉ có khi dùng máy chủ riêng ──
        TinhNang("viec-paos", "Việc PAOS (đội AI)", listOf("viec paos", "doi ai", "giao viec cho paos"), Screen.APPS,
            "Việc PAOS giao việc lớn cho đội AI trên máy chủ.", "Tính năng này $CHI_MAY Thay thế: nối khóa API ở Hướng dẫn nối AI để Trợ lý làm việc nhiều bước.", chiMay = true),
        TinhNang("kho-y-khoa", "Kho Y khoa (giáo trình)", listOf("kho giao trinh", "giao trinh", "duoc dien"), Screen.KNOWLEDGE,
            "Kho Y khoa tra giáo trình, Dược điển trên máy chủ.", "Kho giáo trình $CHI_MAY Thay thế: Kho tri thức Y khoa ở tab Tri thức (đăng nhập tài khoản PAOS để nhận).", chiMay = true),
        TinhNang("lich-tu-chay", "Lịch tự chạy", listOf("lich tu chay", "lich hen gio", "hen gio tu dong", "tu dong hang ngay"), Screen.TASKS,
            "Lịch tự chạy cho AI làm việc theo giờ.", "Lịch tự chạy $CHI_MAY Thay thế: ghi việc có hạn ở Việc hôm nay để được nhắc; muốn chạy tự động thì tự dựng n8n (miễn phí) trên máy của bạn.", chiMay = true),
        TinhNang("studio", "Studio Video", listOf("studio", "lam video", "dung video", "tao video"), Screen.TOOLS,
            "Studio dựng video bài giảng bằng AI.", "Studio $CHI_MAY Thay thế: mở tab Công cụ để dùng các AI tạo video bằng tài khoản của bạn.", chiMay = true),
        TinhNang("hop-thong-bao", "Hộp thông báo", listOf("hop thong bao", "xem thong bao", "thong bao moi"), Screen.HOME,
            "Hộp thông báo gom tin từ máy chủ và mạng xã hội.", "Hộp thông báo $CHI_MAY Thông báo của PAOS vẫn hiện ở thanh thông báo của điện thoại.", chiMay = true),
        TinhNang("dieu-khien-pc", "Điều khiển máy tính", listOf("dieu khien pc", "dieu khien may tinh", "may tinh o nha", "pc"), Screen.APPS,
            "Điều khiển máy tính ở nhà từ điện thoại.", "Điều khiển máy tính $CHI_MAY Tự dựng: cài Chrome Remote Desktop (miễn phí) trên máy tính và điện thoại.", chiMay = true),
        TinhNang("ha-tang", "Hạ tầng 24/7", listOf("ha tang", "may ao", "may chu"), Screen.APPS,
            "Hạ tầng 24/7 theo dõi máy chủ, máy ảo.", "Hạ tầng 24/7 $CHI_MAY Tự dựng: đăng ký máy ảo miễn phí (ví dụ Oracle Cloud Free Tier) hoặc dùng một máy tính luôn bật.", chiMay = true),
        TinhNang("duyet-lenh", "Duyệt lệnh", listOf("duyet lenh", "cho duyet", "phe duyet"), Screen.APPS,
            "Duyệt lệnh cho phép AI trên máy chủ làm việc cần xác nhận.", "Duyệt lệnh $CHI_MAY Với khóa API của bạn, Trợ lý chỉ trả lời và soạn thảo, không tự chạy lệnh nên không cần duyệt.", chiMay = true),
    )

    private fun n(s: String) = " " + SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim() + " "

    /** "Dịch Anh văn", "sửa anh cái này" không phải là việc với bức ảnh. */
    private val LENH_ANH = setOf("mo_sua-anh", "mo_dich-anh")
    private fun nhamAnh(q: String, t: String, cum: String): Boolean {
        val s = java.text.Normalizer.normalize(q.lowercase(), java.text.Normalizer.Form.NFC)
        if (cum.endsWith(" anh") && Regex(" $cum (van|ngu|viet|sang|ra|doan|cau|bai) ").containsMatchIn(t)) return true
        return s.any { it.code > 127 } && "ảnh" !in s && "hình" !in s
    }
    private val TRA_KHO = Regex("^ (tra cuu|tra|tim) (trong )?kho( tri thuc| y khoa)?( ve)?(.*)$")
    private val MAY_TINH_PC = Regex(" may tinh (o nha |cua anh |cua toi )?(dang|co|da|bat|tat|ket noi|the nao|sao|on|con|chay)")
    // "Vẽ cam thảo nền trắng", "viết đơn chữ to" là việc cần làm ra, không phải lệnh đổi giao diện app (ca thật 23/12).
    private val LAM_RA = Regex(" (ve|soan|viet|thiet ke|chup|mua|mac|lam (mot )?(anh|hinh|video|slide|bai|don|poster)|tao (mot )?(anh|hinh|video|slide|bai|file|tep|poster|logo)) ")
    private val MO = listOf("mo ", "vao ", "di toi ", "den ", "chuyen sang ", "chuyen toi ", "xem ", "bat ", "hien ", "them ", "doi ", "tim ", "lay lai ", "tat ", "dat ", "doc ", "chinh ")
    private val CACH = listOf("lam sao", "lam the nao", "cach ", "huong dan", "o dau", "cho nao", "the nao", "nhu the nao", "muon ", "can ", "khong biet", "chi toi", "chi em", "chi minh", "bi loi", "khong duoc", "khong thay", "duoc khong", "co duoc", " sao ", "tai sao", "vi sao")
    private val LA_GI = listOf("la gi", "de lam gi", "dung de", "co tac dung gi", "dung lam gi", "la cai gi", "gioi thieu", "co gi", "tinh nang")

    /** Từ đồng nghĩa, cách nói thường gặp cho từng tính năng (không dấu). */
    private val THEM: Map<String, List<String>> = mapOf(
        "kho-y-khoa-paos" to listOf("giao trinh y khoa"),
        "dieu-khoan" to listOf("chinh sach", "chinh sach bao mat"),
        "cu-chi" to listOf("vuot de mo", "cu chi tren trang chu", "vuot", "thay nut"),
        "bong-robot" to listOf("tat robot", "robot", "robot nhay", "robot noi"),
        "drive" to listOf("tep tren drive", "file tren drive", "google tai lieu", "google docs", "tai lieu google"),
        "google" to listOf("lien ket google", "noi google"),
        "du-lieu-di-dong" to listOf("4g", "5g", "3g", "mang di dong"),
        "nap-paos" to listOf("goi tri thuc", "nap goi"),
        "sao-chep" to listOf("chep", "chep lai"),
        "tinh" to listOf("may tinh bo tui", "tinh giup", "hai so", "cong hai", "tien lai", "tinh tien", "phep tinh", "cong", "tru"),
        "van-phong" to listOf("file pdf", "mo pdf", "mo file", "tai lieu word", "van ban"),
        "ngan-ung-dung" to listOf("danh sach app", "app tren dien thoai", "cac app"),
        "buoi-hoc" to listOf("bai giang", "ghi lai bai giang", "lop hoc"),
        "mau-sac" to listOf("mau khac", "chon mau", "mau", "mau app", "mau tim", "mau xanh", "mau giao dien"),
        "co-chu" to listOf("chu", "kho doc", "chu kho doc", "doc khong ro", "chu be"),
        "sang-toi" to listOf("toi man hinh", "toi lai", "giao dien sang toi", "sang toi", "toi qua", "sang len", "cho sang", "ban dem", "choi", "choi mat", "toi mau", "nen den", "toi", "nen trang", "giao dien den"),
        "quet-chu" to listOf("hoa don", "quet hoa don", "to giay", "chu quet", "chu tren giay", "quet", "giay to", "anh thanh chu", "chuyen anh", "chu trong anh"),
        "tom-tat" to listOf("tom tat", "tom tat ghi am", "y chinh"),
        "xong-viec" to listOf("hoan thanh", "hoan thanh cong viec", "xong", "danh dau", "viec da xong"),
        "viec" to listOf("nhac viec", "viec phai lam", "viec", "cong viec moi", "them cong viec"),
        "mo-app" to listOf("ngan hang", "ung dung ngan hang", "camera", "may anh", "chup anh", "zalo", "youtube", "facebook", "messenger", "tiktok", "ung dung khac"),
        "qwen-gemma" to listOf("mo hinh ai", "tai mo hinh", "ai tren may", "chay ai tren may", "nang", "dung luong", "bao nhieu gb", "tai ai", "ai ve may", "ai offline", "ai khong can mang"),
        "thiet-bi" to listOf("thong tin thiet bi", "du manh", "dien thoai manh", "manh khong", "may toi", "chay duoc ai", "cau hinh may", "may manh", "ai nao"),
        "tri-thuc" to listOf("sach", "pdf", "hoc", "nap", "day paos", "tai lieu"),
        "tri-nho" to listOf("luu thong tin", "thong tin cua toi", "biet toi", "toi la ai", "so thich", "nho so thich", "nho", "nho gi", "nho ve toi", "ghi nho"),
        "tai-khoan" to listOf("dang nhap bang google", "mat khau", "quen mat khau", "google"),
        "dang-xuat" to listOf("xoa tai khoan", "xoa han", "huy tai khoan", "thoat tai khoan"),
        "noi-ai" to listOf("api", "khoa api", "chatgpt", "claude", "gemini", "deepseek", "khoa", "nhap khoa", "openai"),
        "noi" to listOf("thay vi go", "khong muon go", "giong noi", "nghe", "nghe giong", "noi"),
        "cuoc-moi" to listOf("doan chat", "xoa doan chat", "cuoc tro chuyen", "xoa cuoc tro chuyen", "tro chuyen moi"),
        "doc-lich" to listOf("lich tuan", "lich ngay mai", "lich thang", "lich", "chua hien", "lich google chua hien"),
        "them-su-kien" to listOf("dat hen", "hen vao lich", "lich hop", "tao lich", "su kien", "cuoc hen"),
        "gmail" to listOf("mail", "doc mail", "hop thu", "kiem tra email", "thu moi"),
        "cap-nhat-app" to listOf("ban moi", "cap nhat", "ban moi nhat", "nang cap"),
        "thong-bao-paos" to listOf("thong bao nhac", "khong thay thong bao", "thong bao", "khong bao", "bao gi", "khong bao gi"),
        "sap-xep" to listOf("bo cuc", "bo cuc trang chu", "an bot", "bot muc", "an muc", "khoi", "bo khoi", "an khoi", "khoi lich"),
        "widget" to listOf("dong ho", "gan len trang chu", "gan"),
        "bieu-tuong" to listOf("icon", "bieu tuong"),
        "ten-goi" to listOf("ten khac", "goi bang ten", "goi toi", "goi toi la", "ten toi", "ten goi"),
        "dieu-khien-pc" to listOf("may tinh", "may tinh o nha", "laptop"),
        "studio" to listOf("video", "lam video", "video bai giang"),
        "rieng-tu" to listOf("gui cau hoi len mang", "khong gui", "len mang", "khong gui du lieu", "bao mat", "an toan du lieu"),
        "doc-to" to listOf("doc to", "doc len", "phat am thanh"),
        "launcher" to listOf("man hinh chinh"),
        "gioi-thieu" to listOf("lan dau", "huong dan lan dau", "tu dau", "huong dan su dung tu dau"),
        "ghi-am" to listOf("thu lai", "tieng noi chuyen", "thu tieng", "ghi am", "thu am"),
        "ghi-chu" to listOf("so dien thoai", "ghi lai", "y tuong", "luu y tuong", "luu lai", "luu ghi chu", "viet ghi chu"),
        "chay-nen" to listOf("bi dong", "hay bi dong", "tu dong", "bi tat", "khoa man hinh", "tat ngam", "bi dung", "tu tat"),
        "tra-mang" to listOf("wikipedia", "internet"),
    )

    /** Từ chỉ ý hỏi, lời đệm: không dùng để chọn tính năng. */
    private val DEM = ("lam sao the nao nhu cach huong dan o dau cho nao muon can khong biet chi bi loi duoc co gi la de dung tai vi " +
        "mo vao xem bat hien them doi tim lay lai tat dat toi minh em ban paos app ung tinh nang muc tab cua trong voi ca hon dep qua chua da nhung khi " +
        "giup di nhe a nay do roi ra hay nua ve cho len sang mot cac nhung duoc thi va hoac khi bang tu").split(' ').toSet()

    private class Nguon(val f: TinhNang, val tu: Set<String>, val cap: Set<String>, val cum: List<String>, val don: Set<String>)
    private fun tach(s: String) = n(s).trim().split(' ').filter { it.length >= 2 || it[0].isDigit() }
    private val NGUON: List<Nguon> by lazy {
        DS.map { f ->
            val cum = (tuGoi(f) + THEM[f.id].orEmpty()).map { n(it).trim() }
            val ww = cum.flatMap { tach(it) }.filter { it !in DEM }.toSet()
            val cap = cum.flatMap { c -> tach(c).zipWithNext { a, b -> "$a $b" } }.toSet()
            Nguon(f, ww, cap, cum, cum.filter { !it.contains(" ") }.toSet())
        }
    }
    private val IDF: Map<String, Double> by lazy {
        val df = HashMap<String, Int>(); NGUON.forEach { g -> g.tu.forEach { df[it] = (df[it] ?: 0) + 1 } }
        df.mapValues { kotlin.math.ln((NGUON.size + 1.0) / it.value) }
    }

    private val HOI_PAOS = Regex(""" ((ban|em|may|paos|tro ly)( ten)?( la)? (ai|gi)|(ban|em|paos) (lam|giup) duoc (nhung )?gi|gioi thieu ban than)( vay| the| a| nhi| do| di)? """)
    private const val GIOI_THIEU_PAOS = "Em là PAOS, trợ lý trong điện thoại. Em mở ứng dụng, ghi chú, thêm việc, tính toán, chỉ cách dùng PAOS và trả lời từ tri thức đã nạp."

    private val PAOS_DA_LAM = Regex(""" (paos|pao|em|tro ly) (hom nay )?da (tu )?lam (gi|nhung gi|duoc gi) |^ hom nay (paos|pao|em) (da )?lam (gi|nhung gi) |^ nhat ky (paos|pao) """)
    private val THOI_TIET = Regex(""" (thoi tiet|du bao|troi (hom nay |mai )?(co )?(mua|nang|lanh|nong)|co mua khong) """)

    /** Câu hỏi/lệnh về chính PAOS: trả lời và đích mở, hoặc null nếu không phải. */
    fun traLoi(q: String): Dap? {
        val t = n(q)
        if (t.length < 4 || t.length > 140) return null
        // "Hôm nay tôi mệt quá" là tâm sự, không phải hỏi nút Hôm nay (ca thật 23/12).
        if (ViecNhe.laTamSu(q)) return null
        if (PAOS_DA_LAM.containsMatchIn(t)) return Dap("Em mở nhật ký những việc PAOS đã làm hôm nay, việc nào trả lại được thì có nút Hoàn tác.", Screen.NHAT_KY, null, "nhat-ky")
        // Hỏi thời tiết là hỏi thông tin: để AI trả lời, không đẩy về Trang chủ chỉ vì câu có chữ "hôm nay".
        if (THOI_TIET.containsMatchIn(t) && MO.none { t.startsWith(" $it") } && CACH.none { t.contains(it) }) return null
        // Câu có phép tính ("27*15 bằng bao nhiêu") là việc tính, không phải hỏi tính năng.
        // "Tóm tắt buổi học sáng nay" là việc (giao AI Team), không phải hỏi mở màn Cuộc họp.
        if (com.drtamphuc.aiteam.os.ai.PhanLuong.nhanViec(q) == "tom_tat" && !CACH.any { t.contains(it) } && !LA_GI.any { t.contains(it) } && !t.startsWith(" mo ") && !t.startsWith(" vao ")) return null
        // Câu yêu cầu trí tuệ/soạn thảo/kiểm tra mail thật: không để Bản đồ tính năng chặn bằng lời hướng dẫn tĩnh.
        if (Regex(""" (so sanh|phan biet|kiem tra (gmail|mail|thu|email)|soan nhap|tom tat (giup|noi dung|cuoc hop|buoi hoc)|phan tich|gop y) """).containsMatchIn(t)) return null
        if (LuatNgoaiTuyen.phanTich(q)?.ten in setOf("tinh", "tim_ghi_chu", "xong_viec", "xem_viec", "xem_lich")) return null
        if (ViecLoi.laHuyViec(q) || ViecLoi.laTamDung(q) || ViecLoi.laChayTiep(q)) return null
        // "Bạn là ai" không phải "tôi là ai" (mục Trí nhớ): tự giới thiệu.
        if (HOI_PAOS.matches(t)) return Dap(GIOI_THIEU_PAOS, null, null, "paos")
        // Lệnh làm thay (đổi màu, chế độ tối, cỡ chữ).
        val hoi = CACH.any { it != "muon " && it != "can " && t.contains(it) } || LA_GI.any { t.contains(it) }
        // Câu hỏi cách làm ("chế độ tối ở đâu") thì hướng dẫn, không tự đổi.
        if (!hoi) for (f in DS) for ((cum, ma) in f.lam) if (t.contains(" $cum ") && !(Regex("^(mode|skin|size)_").containsMatchIn(ma) && LAM_RA.containsMatchIn(t)) && !(ma in LENH_ANH && nhamAnh(q, t, cum))) {
            // "tắt chế độ tối" = sáng, "tắt chế độ sáng" = tối.
            val m = if (t.startsWith(" tat ") || t.contains(" bo che do ")) when (ma) { "mode_toi" -> "mode_sang"; "mode_sang" -> "mode_toi"; else -> ma } else ma
            return Dap(lamXong(m), f.man, m, f.id)
        }
        // "Tra kho tri thức cam thảo": tra nội dung (AI Team / AI trên máy), không chỉ mở màn Kho.
        if ((TRA_KHO.find(t)?.groupValues?.get(5)?.trim()?.length ?: 0) >= 2 && !CACH.any { t.contains(it) } && !LA_GI.any { t.contains(it) }) return null
        // Câu kể bình thường (không hỏi cách, không bảo mở) thì gần như mọi từ có nghĩa phải nói về tính năng mới coi là hỏi PAOS.
        val coYHoi = CACH.any { t.contains(it) } || LA_GI.any { t.contains(it) } || MO.any { t.startsWith(" $it") }
        val f = chon(t, if (coYHoi) 0.5 else 0.6) ?: return null
        // "Máy tính đang thế nào / có bật không" là máy tính ở nhà (AI Team), không phải máy tính bỏ túi.
        if (f.id == "tinh" && MAY_TINH_PC.containsMatchIn(t) && !t.any { it.isDigit() }) return null
        // Tính toán, hỏi giờ: luật ngoại tuyến tự làm; bản đồ chỉ nhận câu hỏi cách dùng.
        // Ca thật 21/12: "mở xem giờ", "mở tính toán" rơi lên AI Team (chậm) vì luật ngoại tuyến không nhận chữ "mở".
        val laMo = MO.any { t.startsWith(" $it") } && !t.any { it.isDigit() }
        if (f.id == "gio" && laMo) return Dap(gioNgay(), null, null, "gio")
        if ((f.id == "tinh" || f.id == "gio") && !laMo && !CACH.any { t.contains(it) } && !LA_GI.any { t.contains(it) } && !t.contains(" giup ")) return null
        val coCach = CACH.any { t.contains(it) }
        val coLaGi = LA_GI.any { t.contains(it) }
        val coMo = MO.any { t.startsWith(" $it") }
        if (f.chiMay) return Dap("${f.ten}: ${f.cach}", f.man.takeIf { it != Screen.APPS }, null, f.id)
        return when {
            coLaGi && !coCach -> Dap("${f.moTa} ${f.cach}", f.man, null, f.id)
            coMo && !coCach -> Dap("Em mở ${f.ten}. ${f.cach}", f.man, null, f.id)
            else -> Dap(f.cach, f.man, null, f.id, chuyen = coCach || t.trim() in tuGoi(f))
        }
    }

    /**
     * Chọn tính năng: điểm = độ hiếm của từ khớp + cặp từ khớp + cụm gọi tên khớp nguyên văn.
     * Chặn lạc đề: phần lớn từ có nghĩa trong câu phải thuộc tính năng được chọn (câu y khoa, đời thường không bị nuốt).
     */
    fun chon(t: String, nguong: Double = 0.5): TinhNang? {
        val ww = tach(t).filter { it !in DEM }
        // Câu chỉ gồm tên tính năng viết bằng từ thông dụng (vd. "mục Thêm"): khớp nguyên văn cụm gọi tên.
        if (ww.isEmpty()) return NGUON.flatMap { g -> g.cum.map { g.f to it } }.filter { (_, k) -> t.contains(" $k ") }.maxByOrNull { it.second.length }?.first
        val cap = tach(t).zipWithNext { a, b -> "$a $b" }.toSet()
        val best = NGUON.map { g ->
            // Một từ chỉ tính khi nó tự là tên gọi, hoặc đi cùng từ kề bên thành cụm của tính năng ("sự" chỉ tính trong "sự kiện").
            val khop = ww.filter { w -> w in g.don || (w.length >= 3 && w in g.tu) || cap.any { c -> c in g.cap && c.split(' ').contains(w) } }
            val diem = khop.sumOf { IDF[it] ?: 0.0 } + cap.count { it in g.cap } * 1.5 +
                (g.cum.filter { t.contains(" $it ") }.maxOfOrNull { it.split(' ').size } ?: 0) * 2.0
            // Cần ít nhất một khớp chắc (tên gọi một từ hoặc cặp từ của tính năng); từ lẻ chỉ bổ trợ.
            val chac = ww.any { it in g.don } || cap.any { it in g.cap }
            Triple(g, if (chac) diem else 0.0, khop.size)
        }.maxByOrNull { it.second } ?: return null
        if (best.second <= 0.0) return null
        if (best.third.toDouble() / ww.size < nguong) return null
        return best.first.f
    }

    /** Tính năng có cụm gọi tên dài nhất khớp trong câu. */
    fun tim(t: String): Pair<TinhNang, String>? =
        DS.flatMap { f -> tuGoi(f).map { f to it } }.filter { (_, k) -> t.contains(" $k ") }.maxByOrNull { it.second.length }

    /** Cụm gọi tên, kèm chính tên tính năng (không dấu). */
    fun tuGoi(f: TinhNang): List<String> = f.tu + n(f.ten).trim()

    fun gioNgay(): String = "Bây giờ là " + java.time.LocalDateTime.now()
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm 'ngày' d/M/yyyy, EEEE", java.util.Locale.forLanguageTag("vi"))) + "."

    /**
     * Màn thật sẽ mở. Bản đồ ghi Văn phòng, Thư mục ở ngăn Ứng dụng (bản chuẩn mở bằng bộ chọn tệp ở đó);
     * máy đã ghép AI Team có màn riêng thì vào thẳng (ca thật 21/12: "mở văn phòng" chỉ ra màn Ứng dụng).
     */
    fun manThat(d: Dap, chuan: Boolean): Screen? = when {
        chuan -> d.den
        d.id == "van-phong" -> Screen.OFFICE
        d.id == "thu-muc" -> Screen.FOLDER
        else -> d.den
    }

    fun lamXong(ma: String): String = when {
        ma.startsWith("skin_") -> "Đã đổi bộ màu."
        ma == "mode_toi" -> "Đã chuyển giao diện tối."
        ma == "mode_sang" -> "Đã chuyển giao diện sáng."
        ma == "mode_auto" -> "Giao diện sáng tối theo máy."
        ma.startsWith("size_") -> "Đã đổi cỡ chữ."
        ma == "mo_nghe" -> "Em mở Chép lời, bạn nói tới đâu chữ hiện tới đó."
        ma == "mo_dich-anh" -> "Chọn ảnh, em dịch ngay trên hình."
        ma == "mo_sua-anh" -> "Chọn ảnh, em sửa ngay trên máy. Ảnh gốc vẫn giữ nguyên."
        else -> "Đã làm."
    }

    /** Bản tóm tắt cho AI trên máy (Qwen3/Gemma) biết PAOS có gì, để trả lời câu hỏi tự do về cách dùng. */
    fun tomTat(toiDa: Int = 3500): String = DS.filter { !it.chiMay }.joinToString("\n") { "- ${it.ten}: ${it.cach}" }.take(toiDa)
}
