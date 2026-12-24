package com.drtamphuc.aiteam.os.ai

import android.content.Context
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Gói AI chạy trên máy, lấy từ máy chủ AI Team (/downloads/mo-hinh/<id>.zip).
 * Bộ não định tuyến PAOS tự tải khi cài lần đầu; các gói khác chỉ tải khi người dùng chọn.
 * Bung vào thư mục của app trên máy: PersonalAIOS/Models/<id>/ (model.litertlm + info.json).
 * Mã băm phải khớp tools/mo-hinh-dong-goi.sh trên máy chủ.
 */
enum class ModelPack(
    val id: String,
    val label: String,
    private val baseBytes: Long,
    private val baseSha: String,
    val note: String,
) {
    /** Bộ định tuyến (PAOS Brain V3, Qwen3 0.6B huấn luyện riêng): một phần của app, tự tải ngầm, không hiện trong Cài đặt. Kích thước/mã băm lấy theo danh mục cập nhật nếu có. */
    PAOS(
        "qwen3-0-6b-paos", "Brain mặc định", 343_670_784,
        "f134299bee6e4ecb81945b7e105b54b734ee59bf00cf9551fb9bc8ca5b5f89f9",
        "Phần bổ sung Brain mặc định của app: chọn AI hợp việc cho từng lệnh. Apache-2.0.",
    ),
    PRO(
        // Bản đa năng (GPU và CPU); bản "-gpu" chỉ chạy GPU nên không có đường lui khi GPU lỗi.
        "gemma-4-e2b", "PAOS Brain Pro", 3_115_548_672,
        "d44824b209629f65fb0006820549646ae6b8d6e9cd4db08918737a680a2c54b3",
        "Cho máy mạnh: giải thích, soạn văn bản dài, đọc chữ trong ảnh khi mất mạng. Nền Gemma 4 E2B.",
    ),
    /** Bộ não trợ lý PAOS (Qwen3 1.7B huấn luyện riêng): trả lời và điều khiển app trực tiếp. */
    BRAIN(
        "qwen3-1-7b-paos-tro-ly", "PAOS Brain lite", 976_404_480,
        "8c680d717b79b72298690b42643e47763bd4daea3fd84f94211ad0e5f4e188b2",
        "Bản nhẹ: trả lời ngắn, ghi chú, việc, lịch và điều khiển PAOS khi mất mạng. Nền Qwen3 1.7B, Apache-2.0.",
    );

    /** Giá trị mới nhất theo danh mục máy chủ (ModelUpdates.load), chưa có thì dùng giá trị khi phát hành app. */
    @Volatile var catBytes: Long = 0
    @Volatile var catSha: String = ""
    @Volatile var catNote: String = ""
    /** Số phiên bản Bộ não theo danh mục máy chủ (phienNao); 0 nếu chưa biết. */
    @Volatile var catVer: Int = 0
    val modelBytes: Long get() = if (catBytes > 0) catBytes else baseBytes
    val sha256: String get() = if (catSha.isNotEmpty()) catSha else baseSha

    val baseBytesPublic: Long get() = baseBytes
    val zipPath get() = "/downloads/mo-hinh/$id.zip"

    companion object {
        const val MODEL_FILE = "model.litertlm"
        /** Cần trống thêm ngoài gói để bung và để máy còn chỗ chạy. */
        const val HEADROOM = 1_000_000_000L

        /** PersonalAIOS/Models trong thư mục riêng của app (không cần quyền bộ nhớ; gỡ app thì xoá theo). */
        fun root(context: Context): File =
            File(context.getExternalFilesDir(null) ?: context.filesDir, "PersonalAIOS/Models").apply { mkdirs() }

        fun dir(context: Context, pack: ModelPack) = File(root(context), pack.id)
        fun model(context: Context, pack: ModelPack) = File(dir(context, pack), MODEL_FILE)
        fun partial(context: Context, pack: ModelPack) = File(root(context), ".tai/${pack.id}.zip")

        /** Đã bung xong và kiểm tra (có dấu .ok do app ghi sau khi khớp SHA-256). */
        fun installed(context: Context, pack: ModelPack): Boolean {
            val ok = File(dir(context, pack), ".ok")
            return ok.exists() && model(context, pack).length() == installedBytes(context, pack)
        }

        /** Dấu .ok: dòng 1 = SHA-256, dòng 2 = kích thước (bản cũ chỉ có dòng 1 → dùng kích thước lúc phát hành app). */
        private fun okLines(context: Context, pack: ModelPack): List<String> =
            runCatching { File(dir(context, pack), ".ok").readText().lines().filter { it.isNotBlank() } }.getOrDefault(emptyList())

        fun installedSha(context: Context, pack: ModelPack): String = okLines(context, pack).firstOrNull().orEmpty()
        /** Phiên bản đã cài: ưu tiên dòng 3 của .ok, rồi info.json (phienNao/phienBan), cuối cùng đối chiếu danh mục máy chủ. */
        fun installedVer(context: Context, pack: ModelPack): Int = okLines(context, pack).let { l ->
            l.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 }
                ?: runCatching {
                    val f = File(dir(context, pack), "info.json")
                    if (!f.exists()) null else org.json.JSONObject(f.readText()).let { j ->
                        j.optInt("phienNao", 0).takeIf { it > 0 }
                            ?: j.optInt("phienBan", 0).takeIf { it > 0 }
                            ?: j.optString("phienBan").removePrefix("v").removePrefix("V").toIntOrNull()?.takeIf { it > 0 }
                    }
                }.getOrNull()
                // Gói cài trước khi .ok ghi phiên bản: mã băm khớp danh mục thì chính là bản danh mục (máy đã tải v3 vẫn hiện "v3").
                ?: if (pack.catVer > 0 && pack.catSha.isNotEmpty() && l.firstOrNull() == pack.catSha) pack.catVer else 0
        }

        /** Từ phiên bản này, gói lớn là "PAOS A.I.": một bộ não lo cả lệnh trong app lẫn việc chữ, học đúng khuôn lời dặn của PAOS. */
        const val BAN_AI = 4
        fun laAI(ver: Int) = ver >= BAN_AI
        /** Bộ não nhận lệnh trong app: PAOS A.I. nếu đã có, không thì bản nhỏ. */
        fun naoLenh(context: Context): ModelPack = if (laAI(context)) PRO else BRAIN
        fun laAI(context: Context): Boolean = installed(context, PRO) && laAI(installedVer(context, PRO))

        /** Tên hiển thị kèm phiên bản, ví dụ "PAOS Brain lite v2". */
        fun tenBan(context: Context, pack: ModelPack): String {
            val ver = if (installed(context, pack)) installedVer(context, pack) else pack.catVer
            if (pack == PRO && laAI(ver)) return "PAOS A.I."
            return if (ver > 0) "${pack.label} v$ver" else pack.label
        }

        fun installedBytes(context: Context, pack: ModelPack): Long = okLines(context, pack).getOrNull(1)?.toLongOrNull() ?: pack.baseBytesPublic

        /** Máy chủ có bản mới hơn bản đang cài (khác mã băm và không cũ hơn). */
        fun updateAvailable(context: Context, pack: ModelPack): Boolean =
            installed(context, pack) && pack.catSha.isNotEmpty() && installedSha(context, pack) != pack.catSha &&
                nenThay(installedVer(context, pack), pack.catVer)

        /** Bản trên máy có số phiên bản cao hơn danh mục thì giữ nguyên, không tải đè bản cũ. Thiếu số thì so theo mã băm như trước. */
        fun nenThay(dangCai: Int, danhMuc: Int): Boolean = dangCai <= 0 || danhMuc <= 0 || danhMuc >= dangCai

        fun newDir(context: Context, pack: ModelPack) = File(root(context), "${pack.id}.moi")
        fun oldDir(context: Context, pack: ModelPack) = File(root(context), "${pack.id}.cu")

        fun delete(context: Context, pack: ModelPack) {
            dir(context, pack).deleteRecursively()
            newDir(context, pack).deleteRecursively()
            oldDir(context, pack).deleteRecursively()
            partial(context, pack).delete()
        }

        /** Bung gói vào [target]; chỉ nhận đúng 2 tệp đã biết, chặn đường dẫn lạ trong gói. */
        fun unzip(input: InputStream, target: File) {
            target.mkdirs()
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val name = e.name
                    if (e.isDirectory || name !in setOf(MODEL_FILE, "info.json")) continue
                    File(target, name).outputStream().use { zip.copyTo(it, 1 shl 20) }
                }
            }
        }

        fun sha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { s ->
                val buf = ByteArray(1 shl 20)
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
