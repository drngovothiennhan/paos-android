package com.drtamphuc.aiteam.os.ai

/**
 * Quy định phần cứng để bật mô hình AI riêng của app (sếp chốt 12/12/2026):
 * chip từ Snapdragon 8 Elite (SM8750) hoặc Dimensity 9500 (MT6993) trở lên, RAM từ 12 GB,
 * có GPU và NPU tích hợp (các chip trên đều có cả hai).
 * AI hệ thống (Gemini Nano) do Android quản lý nên không qua cổng này.
 */
object AiGate {
    /** Máy "12 GB" chỉ báo khoảng 11 GB vì hệ điều hành giữ một phần. */
    const val MIN_RAM = 10_500_000_000L
    private const val SNAPDRAGON_8_ELITE = 8750
    private const val DIMENSITY_9500 = 6993

    data class Result(val ok: Boolean, val reason: String)

    /** PAOS Brain (0,6B) đủ nhẹ để chạy bằng CPU (sếp chốt 14/12/2026): mọi chip arm64, máy từ 4 GB (báo khoảng 3,5 GB trở lên). */
    const val MIN_RAM_PAOS = 3_500_000_000L

    fun checkPaos(totalRam: Long): Result {
        val gb = "%.1f".format(totalRam / 1e9)
        return if (totalRam >= MIN_RAM_PAOS) Result(true, "Máy chạy được PAOS Brain (RAM $gb GB)")
        else Result(false, "RAM $gb GB, PAOS Brain cần máy từ 4 GB")
    }

    /** PAOS Brain lite (1,7B, chạy CPU): máy từ 8 GB (báo khoảng 7 GB trở lên), không kén chip. */
    const val MIN_RAM_LITE = 7_000_000_000L
    fun checkLite(totalRam: Long): Result {
        val gb = "%.1f".format(totalRam / 1e9)
        return if (totalRam >= MIN_RAM_LITE) Result(true, "Máy chạy được PAOS Brain lite (RAM $gb GB)")
        else Result(false, "RAM $gb GB, PAOS Brain lite cần máy từ 8 GB")
    }

    fun check(socManufacturer: String?, socModel: String?, totalRam: Long): Result {
        val chip = chipOk(socManufacturer, socModel)
        val ram = totalRam >= MIN_RAM
        val gb = "%.1f".format(totalRam / 1e9)
        return when {
            chip == null -> Result(false, "Chưa nhận ra chip máy này (${socModel?.ifBlank { null } ?: "không có mã"}), RAM $gb GB. Chưa bật mô hình riêng")
            !chip -> Result(false, "Chip $socModel thấp hơn Snapdragon 8 Elite / Dimensity 9500")
            !ram -> Result(false, "RAM $gb GB, cần từ 12 GB")
            else -> Result(true, "Máy đạt chuẩn: chip $socModel, RAM $gb GB, có GPU và NPU")
        }
    }

    /** Tên mã bo mạch Qualcomm → số hiệu SM (máy chỉ báo tên mã). */
    private val QCOM_CODENAMES = mapOf("SUN" to "SM8750", "CANOE" to "SM8850", "PINEAPPLE" to "SM8650", "KALAMA" to "SM8550")

    /** Chuẩn hoá mã chip đọc từ máy: "mt6993" → "MT6993", "sun" → "SM8750". */
    fun normalize(raw: String?): String {
        val m = raw?.trim()?.uppercase().orEmpty()
        return QCOM_CODENAMES[m] ?: m
    }

    /** null khi không đọc được mã chip. */
    fun chipOk(socManufacturer: String?, socModel: String?): Boolean? {
        val model = socModel?.trim()?.uppercase().orEmpty()
        if (model.isEmpty() || model == "UNKNOWN") return null
        Regex("^SM(\\d{4})").find(model)?.let { m ->
            // Dòng flagship Snapdragon 8 là SM8xxx; số lớn hơn là đời mới hơn.
            val n = m.groupValues[1].toInt()
            return n in SNAPDRAGON_8_ELITE..8999
        }
        Regex("^MT(\\d{4})").find(model)?.let { m ->
            val n = m.groupValues[1].toInt()
            return n in DIMENSITY_9500..6999
        }
        return false
    }
}
