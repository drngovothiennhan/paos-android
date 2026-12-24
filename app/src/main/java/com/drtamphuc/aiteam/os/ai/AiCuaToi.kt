package com.drtamphuc.aiteam.os.ai

import android.content.Context

/**
 * "AI của bạn" ở bản PAOS chuẩn (quy định của sếp, 21/12/2026):
 * mỗi người tự nối dịch vụ AI của mình; nối được khóa nào thì mở tính năng AI tương ứng, chạy thẳng từ máy tới hãng
 * bằng khóa của chính họ. Tính năng cần máy chủ 24/7 thì báo rõ và chỉ cách tự đăng ký, tự dựng.
 * Phần chọn hãng, bảng tính năng là thuần Kotlin để kiểm thử; [hoi] mới gọi mạng.
 */
object AiCuaToi {
    /** Loại việc, quyết định hãng nào làm trước (theo cách AI Team định tuyến). */
    enum class Viec { NHANH, LON, ANH, TRA_MANG, CHEP_LOI }

    class TinhNang(val id: String, val ten: String, val viec: Viec, val moTa: String)

    val TINH_NANG = listOf(
        TinhNang("tro-chuyen", "Trò chuyện, hỏi nhanh", Viec.NHANH, "Hỏi đáp có nhớ các câu trước trong cuộc trò chuyện."),
        TinhNang("soan-thao", "Soạn thảo, dịch, tóm tắt dài", Viec.LON, "Soạn công văn, kế hoạch, bài giảng; dịch; tóm tắt văn bản dài."),
        TinhNang("doc-tep", "Đọc tệp PDF, Word, TXT", Viec.LON, "Đính kèm tệp, máy đọc chữ trong tệp rồi nhờ AI tóm tắt, trả lời theo tệp."),
        TinhNang("doc-anh", "Hiểu ảnh chụp", Viec.ANH, "Đính kèm ảnh (bảng, sơ đồ, giấy tờ), AI đọc cả hình chứ không chỉ chữ."),
        TinhNang("tra-mang", "Tra mạng có dẫn nguồn", Viec.TRA_MANG, "Hỏi tin mới, số liệu hiện tại: AI tra Google rồi trả lời kèm đường dẫn nguồn."),
        TinhNang("chep-loi", "Chép lời buổi học, cuộc họp", Viec.CHEP_LOI, "Ghi âm rồi chép thành chữ, tóm tắt buổi học."),
    )

    /** Hãng làm được loại việc này không. */
    fun hoTro(nha: Providers.Nha, viec: Viec): Boolean = when (viec) {
        Viec.NHANH, Viec.LON -> true
        Viec.ANH -> Providers.docAnh(nha)
        Viec.TRA_MANG -> nha == Providers.Nha.GEMINI
        Viec.CHEP_LOI -> nha == Providers.Nha.OPENAI || nha == Providers.Nha.GEMINI
    }

    /** Thứ tự ưu tiên: câu nhanh dùng hãng rẻ và nhanh trước; việc lớn dùng hãng viết tốt trước. */
    fun thuTu(viec: Viec): List<Providers.Nha> {
        val D = Providers.Nha.DEEPSEEK; val G = Providers.Nha.GEMINI; val O = Providers.Nha.OPENAI; val C = Providers.Nha.CLAUDE
        return when (viec) {
            Viec.NHANH -> listOf(D, G, O, C)
            Viec.LON -> listOf(C, G, O, D)
            Viec.ANH -> listOf(G, O, C)
            Viec.TRA_MANG -> listOf(G)
            Viec.CHEP_LOI -> listOf(O, G)
        }
    }

    /** Các hãng đã nối làm được việc này, theo thứ tự thử (hãng đầu lỗi thì thử hãng kế). */
    fun chon(co: Set<Providers.Nha>, viec: Viec): List<Providers.Nha> = thuTu(viec).filter { it in co && hoTro(it, viec) }

    private val TRA_MANG_RE = Regex(
        "\\b(tra mang|tim tren mang|tra google|tim google|tin tuc|tin moi|moi nhat|hom nay|hien nay|bay gio|gia vang|ty gia|thoi tiet|ket qua tran|lich thi dau)\\b"
    )
    private val LON_RE = Regex("\\b(soan|viet|dich|tom tat|phan tich|ke hoach|cong van|bao cao|to trinh|giao an|bai giang|de cuong|so sanh)\\b")

    /** Phân loại câu để chọn hãng. Có ảnh → đọc ảnh; có tệp hoặc câu dài/việc soạn thảo → việc lớn. */
    fun phanLoai(cau: String, coTep: Boolean, coAnh: Boolean): Viec {
        val t = SkillPack.fold(cau.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
        return when {
            coAnh -> Viec.ANH
            TRA_MANG_RE.containsMatchIn(t) -> Viec.TRA_MANG
            // Dịch hay tóm tắt một câu ngắn là việc nhanh, không bắt chờ bản nghĩ lâu.
            !coTep && cau.length <= 120 && Regex("\\bdich\\b").containsMatchIn(t) && !Regex("\\b(soan|viet|cong van|bao cao|bai giang)\\b").containsMatchIn(t) -> Viec.NHANH
            coTep || cau.length > 300 || LON_RE.containsMatchIn(t) -> Viec.LON
            else -> Viec.NHANH
        }
    }

    class Dong(val tinhNang: TinhNang, val nha: Providers.Nha?, val canKhoa: String)

    /** Bảng tính năng: mở (kèm hãng sẽ làm) hoặc khoá (kèm khóa cần nối). */
    fun bang(co: Set<Providers.Nha>): List<Dong> = TINH_NANG.map { f ->
        Dong(f, chon(co, f.viec).firstOrNull(), thuTu(f.viec).filter { hoTro(it, f.viec) }.joinToString(" hoặc ") { tenNgan(it) })
    }

    fun tenNgan(nha: Providers.Nha) = when (nha) {
        Providers.Nha.CLAUDE -> "Claude"; Providers.Nha.OPENAI -> "ChatGPT"; Providers.Nha.GEMINI -> "Gemini"; Providers.Nha.DEEPSEEK -> "DeepSeek"
    }

    /** Tính năng cần máy chủ chạy 24/7: bản chuẩn không kèm máy chủ, người dùng tự đăng ký hoặc dựng. */
    class CanMayChu(val ten: String, val viSao: String, val tuDung: String)

    val CAN_MAY_CHU = listOf(
        CanMayChu("Việc nhiều bước (đội AI)", "AI tự làm chuỗi việc dài, tạo tệp, chạy công cụ trên máy chủ.",
            "Dùng ứng dụng Claude hoặc ChatGPT trên điện thoại cho việc dài; hoặc tự dựng máy ảo riêng, xem mục Máy chủ riêng trong PAOS."),
        CanMayChu("Lịch tự chạy", "AI tự làm việc theo giờ kể cả khi điện thoại tắt.",
            "Đặt việc có hạn ở Việc hôm nay để PAOS nhắc; muốn chạy tự động thì tự dựng n8n (miễn phí) trên máy tính hoặc máy ảo của bạn."),
        CanMayChu("Điều khiển máy tính ở nhà", "Cần phần mềm chạy sẵn trên máy tính.",
            "Cài Chrome Remote Desktop (miễn phí, đăng nhập Google) trên máy tính và điện thoại."),
        CanMayChu("Hạ tầng 24/7, máy ảo", "Cần máy chạy liên tục.",
            "Đăng ký máy ảo miễn phí (ví dụ Oracle Cloud Free Tier) hoặc dùng một máy tính để bật."),
        CanMayChu("Studio video bài giảng", "Dựng video cần máy mạnh và nhiều dịch vụ.",
            "Dùng tài khoản riêng của bạn ở các dịch vụ AI tạo video; mở tab Công cụ để vào nhanh."),
        CanMayChu("Kho giáo trình trên máy chủ", "Kho dùng chung của người dựng hệ thống.",
            "Nạp tài liệu của bạn vào Kho tri thức ngay trên máy; AI của bạn sẽ trả lời theo tài liệu đó."),
        CanMayChu("Gom tin mạng xã hội, thư", "Cần máy chủ đọc tài khoản thay bạn.",
            "Thông báo của các ứng dụng vẫn hiện ở thanh thông báo; bật thông báo quan trọng trong từng ứng dụng."),
    )

    /** Câu trả lời "tôi dùng được AI gì" cho Trợ lý. */
    fun vanBan(co: Set<Providers.Nha>): String = buildString {
        val b = bang(co)
        if (co.isEmpty()) append("Bạn chưa nối AI nào. Nối khóa ở Hướng dẫn nối AI (Gemini có mức miễn phí) để mở các tính năng dưới đây.\n\n")
        else append("AI đã nối: ${co.joinToString(", ") { tenNgan(it) }}. Khóa là của bạn, hãng tính phí theo tài khoản của bạn.\n\n")
        b.filter { it.nha != null }.takeIf { it.isNotEmpty() }?.let { m ->
            append("Đang dùng được:\n"); m.forEach { append("- ${it.tinhNang.ten} (${tenNgan(it.nha!!)})\n") }; append("\n")
        }
        b.filter { it.nha == null }.takeIf { it.isNotEmpty() }?.let { k ->
            append("Chưa mở, cần nối thêm:\n"); k.forEach { append("- ${it.tinhNang.ten}: cần khóa ${it.canKhoa}\n") }; append("\n")
        }
        append("Cần máy chủ riêng (bạn tự đăng ký, tự dựng):\n")
        CAN_MAY_CHU.forEach { append("- ${it.ten}: ${it.tuDung}\n") }
    }.trim()

    fun daNoi(c: Context): Set<Providers.Nha> =
        if (!PhapLy.daDongY(c)) emptySet() else Providers.Nha.entries.filter { KeyVault.co(c, it) }.toSet()

    const val GEMINI_NHE = "gemini-3.5-flash-lite"

    /** Lời dặn đầu cho AI: máy của chủ gọi "sếp", máy người dùng khác gọi "bạn", không mượn lời dặn riêng của chủ. */
    fun vai(c: Context, guide: String?): String =
        if (!com.drtamphuc.aiteam.os.Edition.chuan(c)) guide?.take(2400) ?: "Bạn là trợ lý cá nhân PAOS. Trả lời tiếng Việt, ngắn, dễ hiểu."
        else "Bạn là PAOS, trợ lý cá nhân trên điện thoại. Xưng \"em\", gọi người dùng là \"bạn\"" + com.drtamphuc.aiteam.os.Edition.tenGoi(c).let { if (it.isBlank()) "" else " (tên: $it)" } +
            ", không gọi \"sếp\". Trả lời thẳng vào việc bằng tiếng Việt có dấu, ngắn, dễ hiểu, không mở đầu bằng \"Dạ thưa\". Nhờ soạn gì thì đưa bản dùng được ngay. Không bịa số liệu hay liều thuốc; không chắc thì nói không chắc."

    class KetQua(val chu: String, val nha: Providers.Nha)

    /**
     * Mô hình thử lần lượt và chờ tối đa bao lâu (mili giây). Đo 24/12 bằng khóa miễn phí: bản chính của Gemini có lúc
     * hơn 60 giây mới đáp một chữ, bản nhẹ 5 giây. Câu nhanh đi bản nhẹ trước; việc lớn chờ bản chính có hạn rồi chuyển.
     * Người dùng tự chọn mô hình khác thì luôn thử mô hình đó trước.
     */
    fun mauThu(nha: Providers.Nha, viec: Viec, chinh: String): List<Pair<String, Int>> {
        if (nha != Providers.Nha.GEMINI) return listOf(chinh to 90_000)
        val nhe = GEMINI_NHE to 60_000
        val ds = when {
            chinh != nha.modelMacDinh -> listOf(chinh to 60_000, nhe)
            viec == Viec.NHANH || viec == Viec.TRA_MANG -> listOf(GEMINI_NHE to 25_000, chinh to 60_000)
            viec == Viec.ANH -> listOf(chinh to 30_000, nhe)
            else -> listOf(chinh to 45_000, nhe)
        }
        return ds.distinctBy { it.first }
    }

    /** Lỗi đáng đổi sang mô hình kia: chờ quá lâu, hết lượt, quá tải, mô hình không còn. Sai khóa thì đổi cũng vô ích. */
    fun nenDoiMau(e: Throwable?): Boolean = e is java.net.SocketTimeoutException || (e as? Providers.LoiHang)?.ma in setOf(400, 403, 404, 429, 500, 502, 503, 504)

    /** Hỏi một hãng, tự đổi mô hình khi bản đầu chậm hoặc hết lượt. Chạy trên luồng nền. */
    fun hoiMot(
        nha: Providers.Nha, viec: Viec, chinh: String, system: String, cauHoi: String, khoa: String,
        lichSu: List<Providers.Luot> = emptyList(), anh: Providers.Anh? = null,
    ): String {
        var loi: Throwable? = null
        for ((m, cho) in mauThu(nha, viec, chinh)) {
            val r = runCatching { Providers.hoi(nha, m, system, cauHoi, khoa, lichSu, anh, nhanh = viec == Viec.NHANH || viec == Viec.TRA_MANG, cho = cho) }
            r.getOrNull()?.let { return it }
            loi = r.exceptionOrNull()
            if (!nenDoiMau(loi)) break
        }
        throw loi ?: IllegalStateException("Không gọi được AI đã nối")
    }

    /**
     * Gọi lần lượt các hãng đã nối hợp việc này; hãng đầu lỗi (hết hạn mức, mạng) thì thử hãng kế.
     * Chạy trên luồng nền. Không có hãng nào hợp thì ném lỗi có lời chỉ cách nối.
     */
    fun hoi(
        c: Context, viec: Viec, system: String, cauHoi: String,
        lichSu: List<Providers.Luot> = emptyList(), anh: Providers.Anh? = null,
    ): KetQua {
        val co = daNoi(c)
        var ds = chon(co, viec)
        var v = viec
        // Không có hãng đọc ảnh/tra mạng: vẫn trả lời bằng hãng có sẵn (ảnh đã được máy đọc chữ sẵn trong câu hỏi).
        if (ds.isEmpty() && (viec == Viec.ANH || viec == Viec.TRA_MANG)) { v = Viec.LON; ds = chon(co, v) }
        require(ds.isNotEmpty()) { "Bạn chưa nối AI nào. Hỏi em \"cách nối AI\" để nối khóa Gemini (có mức miễn phí)." }
        var loi: Throwable? = null
        for (nha in ds) {
            val khoa = KeyVault.khoa(c, nha) ?: continue
            val r = runCatching {
                if (v == Viec.TRA_MANG) Providers.hoi(nha, KeyVault.model(c, nha), system, cauHoi, khoa, lichSu, traMang = true, nhanh = true, cho = 20_000)
                else hoiMot(nha, v, KeyVault.model(c, nha), system, cauHoi, khoa, lichSu, anh?.takeIf { v == Viec.ANH && Providers.docAnh(nha) })
            }
            r.getOrNull()?.let { return KetQua(it, nha) }
            loi = r.exceptionOrNull()
            // Khóa Gemini miễn phí không kèm phần tra Google: tự lấy tin mới từ nguồn công khai rồi hỏi lại không kèm công cụ.
            if (v == Viec.TRA_MANG && nenDoiMau(loi)) {
                val hoi2 = TinMoi.tin(cauHoi).let { if (it.isEmpty()) cauHoi else TinMoi.kemTin(cauHoi, it) }
                val r2 = runCatching { hoiMot(nha, v, KeyVault.model(c, nha), system, hoi2, khoa, lichSu) }
                r2.getOrNull()?.let { return KetQua(it, nha) }
                loi = r2.exceptionOrNull()
            }
        }
        throw IllegalStateException(loi?.message ?: "Không gọi được AI đã nối")
    }

    /** Ghi chú cuối câu trả lời: việc không có hãng hợp thì nói rõ cần khóa nào. */
    fun ghiChu(viec: Viec, co: Set<Providers.Nha>, nha: Providers.Nha): String {
        val thieu = when {
            viec == Viec.TRA_MANG && nha != Providers.Nha.GEMINI -> " Muốn tra mạng có dẫn nguồn, nối thêm khóa Gemini."
            viec == Viec.ANH && !Providers.docAnh(nha) -> " Muốn AI hiểu cả hình ảnh, nối thêm khóa Gemini, ChatGPT hoặc Claude."
            else -> ""
        }
        return if (thieu.isEmpty()) "" else "\n\n" + thieu.trim()
    }
}
