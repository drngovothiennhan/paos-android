package com.drtamphuc.aiteam.os.device

/** Phân hạng máy từ số đo thật để app tự chỉnh hiệu ứng và gợi ý cỡ mô hình chạy trên máy. */
data class PerfProfile(val tier: Tier, val liveRefreshMs: Long, val animations: Boolean, val modelHint: String) {
    enum class Tier(val label: String) { HIGH("Cao"), MEDIUM("Khá"), LOW("Tiết kiệm") }

    companion object {
        private const val GB = 1024L * 1024 * 1024

        /** @param thermal mức nhiệt của Android: 0 bình thường … 6 tắt máy. */
        fun of(totalRam: Long, cores: Int, thermal: Int, powerSave: Boolean): PerfProfile {
            // Hệ điều hành giữ lại một phần RAM nên máy "12 GB" chỉ báo khoảng 11 GB.
            val hardware = when {
                totalRam >= 10 * GB && cores >= 8 -> Tier.HIGH
                totalRam >= 5 * GB -> Tier.MEDIUM
                else -> Tier.LOW
            }
            val throttled = powerSave || thermal >= 3
            val tier = if (throttled) Tier.LOW else hardware
            val hint = when (hardware) {
                Tier.HIGH -> "Đủ RAM cho mô hình cỡ 2–4 tỷ tham số (tệp khoảng 1,5–3 GB)"
                Tier.MEDIUM -> "Chỉ nên dùng mô hình nhỏ khoảng 1 tỷ tham số (tệp dưới 1 GB)"
                Tier.LOW -> "Không nên chạy mô hình ngôn ngữ trên máy này"
            }
            return PerfProfile(tier, if (tier == Tier.LOW) 5_000 else 1_500, tier != Tier.LOW, hint)
        }
    }
}
