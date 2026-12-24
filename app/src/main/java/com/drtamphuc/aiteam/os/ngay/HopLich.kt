package com.drtamphuc.aiteam.os.ngay

import com.drtamphuc.aiteam.os.device.LichMay

/**
 * Cuộc họp trực tuyến sắp tới lấy từ lịch trên điện thoại (lịch Google…): tìm đường dẫn Zoom/Meet/Teams trong tên,
 * địa điểm, mô tả sự kiện. Chạy trên máy, không gửi lịch đi đâu; chỉ khi người dùng bấm mới đưa đường dẫn cho máy chủ.
 */
object HopLich {
    private val URL = Regex("(?:https?|msteams)://[^\\s<>\"'`\\])]+", RegexOption.IGNORE_CASE)
    private val zoom = Regex("""^https?://(?:[a-z0-9-]+\.)*zoom\.us/(?:j|wc/join|s)/(\d{6,15})(?=[/?#]|$)""", RegexOption.IGNORE_CASE)
    private val zoomRieng = Regex("""^https?://(?:[a-z0-9-]+\.)*zoom\.us/my/[^/?#]+""", RegexOption.IGNORE_CASE)
    private val meet = Regex("""^https?://meet\.google\.com/([a-z]{3}-[a-z]{4}-[a-z]{3})(?=[/?#]|$)""", RegexOption.IGNORE_CASE)
    private val teams = Regex("""^https?://teams\.(?:microsoft|live)\.com/(?:l/meetup-join/|meet/|dl/launcher)[^\s]+""", RegexOption.IGNORE_CASE)

    /** Đường dẫn phòng họp đầu tiên trong chữ (Zoom, Google Meet, Teams); không có thì null. */
    fun linkHop(chu: String): String? = URL.findAll(chu)
        .map { it.value.trimEnd('.', ',', ';', ')', '!', '?', '>').replace(Regex("^msteams://", RegexOption.IGNORE_CASE), "https://") }
        .firstOrNull { hoTroBot(it) || zoomRieng.containsMatchIn(it) }

    fun hoTroBot(link: String) = zoom.containsMatchIn(link) || meet.containsMatchIn(link) || teams.containsMatchIn(link)

    fun tenNenTang(link: String): String = when {
        zoom.containsMatchIn(link) || zoomRieng.containsMatchIn(link) -> "Zoom"
        meet.containsMatchIn(link) -> "Google Meet"
        teams.containsMatchIn(link) -> "Teams"
        else -> "phòng họp"
    }

    data class Hop(val suKien: LichMay.SuKien, val link: String)

    // Máy chủ đếm từ lúc vào, kể cả thời gian vào sớm. Giới hạn 300 phút theo core/hop-online.js.
    fun maxPhut(ketThuc: Long, bayGio: Long): Double? {
        if (ketThuc <= bayGio) return null
        return ((ketThuc - bayGio) / 60_000.0 + 15).coerceAtMost(300.0)
    }

    private fun maBuoi(h: Hop): Pair<String, Long> {
        val ma = meet.find(h.link)?.let { "meet/" + it.groupValues[1].lowercase() }
            ?: zoom.find(h.link)?.let { "zoom/" + it.groupValues[1] }
            ?: h.link
        return ma to h.suKien.batDau
    }

    /** Họp có đường dẫn, chưa kết thúc, bắt đầu trong [trongPhut] phút tới (đang diễn ra cũng tính), sớm trước. */
    fun sapToi(ds: List<LichMay.SuKien>, bayGio: Long, trongPhut: Int = 12 * 60): List<Hop> = ds.asSequence()
        .filter { !it.caNgay && it.ketThuc > it.batDau && it.ketThuc > bayGio && it.batDau <= bayGio + trongPhut * 60_000L }
        .mapNotNull { e -> linkHop(listOf(e.tieu, e.noi, e.moTa).joinToString("\n"))?.let { Hop(e, it) } }
        .sortedBy { it.suKien.batDau }
        .distinctBy(::maBuoi)
        .toList()
}
