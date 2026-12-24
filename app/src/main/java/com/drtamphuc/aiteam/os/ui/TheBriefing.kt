package com.drtamphuc.aiteam.os.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R

/** Việc AI đã xong gần đây nhất (id, tên, lúc xong) để chọn dòng "Vừa xong". */
internal data class ViecXong(val id: String, val ten: String, val xongLuc: Long)

/** Dòng "Vừa xong" chỉ hiện việc xong trong [trongMs] (mặc định 3 giờ) và chưa bị sếp bấm ẩn. */
internal fun chonVuaXong(ds: List<ViecXong>, now: Long, daAn: Set<String>, trongMs: Long = 3L * 3600_000): ViecXong? =
    ds.filter { it.id !in daAn && it.xongLuc > 0 && now - it.xongLuc in 0..trongMs }.maxByOrNull { it.xongLuc }

/** Lựa chọn ẩn/tắt thẻ Briefing, lưu trên máy. */
internal object BriefingPrefs {
    private const val PREFS = "paos_briefing"
    var tat by mutableStateOf(false); private set
    var anNgay by mutableStateOf(""); private set
    var anAi by mutableStateOf(emptySet<String>()); private set
    private var loaded = false
    fun load(c: android.content.Context) {
        if (loaded) return
        loaded = true
        val p = c.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        tat = p.getBoolean("tat", false)
        anNgay = p.getString("an_ngay", "") ?: ""
        anAi = (p.getString("an_ai", "") ?: "").split(',').filter { it.isNotBlank() }.toSet()
    }
    /** Thẻ có hiện hôm nay không: tắt hẳn hoặc đã "Ẩn hôm nay" thì không. */
    fun hien(homNay: String) = !tat && anNgay != homNay
    private fun luu(c: android.content.Context) = c.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit()
        .putBoolean("tat", tat).putString("an_ngay", anNgay).putString("an_ai", anAi.toList().takeLast(30).joinToString(",")).apply()
    fun anHomNay(c: android.content.Context, homNay: String) { anNgay = homNay; luu(c) }
    fun datTat(c: android.content.Context, v: Boolean) { tat = v; if (!v) anNgay = ""; luu(c) }
    fun anViecAi(c: android.content.Context, id: String) { anAi = anAi + id; luu(c) }
}

/** Một dòng ưu tiên trên thẻ Briefing. */
internal data class DongTriage(val loai: Loai, val chu: String, val phu: String) {
    enum class Loai { DUYET, VIEC, AI }
}

/**
 * Tối đa 3 dòng ưu tiên: (1) cần duyệt ngay, (2) việc gần hạn nhất, (3) việc AI đang chạy / vừa xong.
 * Hàm thuần để kiểm thử, không đụng giao diện.
 */
internal fun briefingTriage(
    choDuyet: Int,
    viecGanHan: String?, hanDep: String?,
    dangChay: Int, vuaXong: String?,
): List<DongTriage> = buildList {
    if (choDuyet > 0) add(DongTriage(DongTriage.Loai.DUYET, "Cần duyệt ngay", "$choDuyet mục đang chờ"))
    if (!viecGanHan.isNullOrBlank()) add(DongTriage(DongTriage.Loai.VIEC, viecGanHan.trim(), hanDep?.let { "Hạn $it" } ?: "Việc gần hạn nhất"))
    when {
        dangChay > 0 -> add(DongTriage(DongTriage.Loai.AI, "PAOS đang làm $dangChay việc", "Chạm để xem tiến độ"))
        !vuaXong.isNullOrBlank() -> add(DongTriage(DongTriage.Loai.AI, "Vừa xong: ${vuaXong.trim()}", "Chạm để xem kết quả"))
    }
}.take(3)

/**
 * Thẻ PAOS Briefing đầu màn Hôm nay: nút nghe điểm tin, tối đa 3 dòng ưu tiên, nút mic 1 chạm.
 * Gom các thẻ rời (việc gần hạn, chờ duyệt, việc AI) thành một chỗ nhìn là biết làm gì trước.
 */
@Composable
internal fun ThePaosBriefing(
    triage: List<DongTriage>,
    dangDoc: Boolean,
    onNghe: () -> Unit,
    onMic: () -> Unit,
    onDuyet: () -> Unit,
    onXongViec: (() -> Unit)?,
    onMoViec: () -> Unit,
    onXemAi: () -> Unit,
    onAnDongAi: (() -> Unit)? = null,
    onAnHomNay: (() -> Unit)? = null,
    onTatThe: (() -> Unit)? = null,
    sapHoc: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val hep = isHep()
    val spec = Look.spec
    var menu by remember { mutableStateOf(false) }
    val isDark = cs.background.red < 0.15f && cs.background.green < 0.15f && cs.background.blue < 0.15f
    // Chuẩn ColorOS 15 Flux / One UI 7 Now Brief + biến đổi toàn diện theo Dấu ấn PAOS (hình khối + bộ icon + vật lý chuyển động):
    val cardBg = if (isDark) Color(0xFF121A17) else Color(0xFFFFFFFF)
    val tileBg = if (isDark) Color(0xFF1A2420) else Color(0xFFF3F6F4)
    val badgeBg = cs.primary.copy(alpha = if (isDark) 0.22f else 0.12f)
    val chipMutedBg = if (isDark) Color(0xFF212D28) else Color(0xFFEBF0ED)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.09f) else cs.outlineVariant.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape((if (hep) (spec.cardDp - 2).coerceAtLeast(10) else spec.cardDp).dp),
        color = if (LocalNenXuyen.current) cardBg.copy(alpha = com.drtamphuc.aiteam.os.launcher.NenMan.dac(.9f).coerceAtLeast(.4f)) else cardBg,
        shadowElevation = 0.dp,
        border = if (spec.borderDp <= 0f || LocalNenXuyen.current) null else BorderStroke(spec.borderDp.dp, borderCol),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(if (hep) 12.dp else 16.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(if (hep) 10.dp else 12.dp),
        ) {
            // Tầng đầu: Huy hiệu Icon đồng bộ theo Dấu ấn PAOS + Tiêu đề 2 tầng + bộ nút hành động gọn gàng
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (hep) 8.dp else 10.dp),
            ) {
                PaosIconBadge(
                    icon = R.drawable.lu_sparkles,
                    size = if (hep) 32.dp else 38.dp,
                    iconSize = if (hep) 16.dp else 19.dp,
                    tint = cs.primary,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600) "Điểm tin" else "Điểm tin PAOS",
                        style = (if (hep) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        triage.count { it.loai != DongTriage.Loai.AI }.let { if (it == 0) sapHoc ?: "Không có việc gấp" else "$it việc ưu tiên" + sapHoc?.let { s -> " · $s" }.orEmpty() },
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (hep) 4.dp else 6.dp),
                ) {
                    Surface(
                        onClick = onNghe,
                        shape = CircleShape,
                        color = if (dangDoc) cs.tertiaryContainer else badgeBg,
                        contentColor = if (dangDoc) cs.onTertiaryContainer else cs.primary,
                        modifier = Modifier.paosPressScale(haptic = true),
                    ) {
                        Row(Modifier.padding(horizontal = if (hep) 9.dp else 12.dp, vertical = if (hep) 9.dp else 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Lu(if (dangDoc) R.drawable.lu_square else R.drawable.lu_phat, Modifier.size(15.dp))
                            Text(if (dangDoc) "Dừng" else "Nghe", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = onMic,
                        shape = CircleShape,
                        color = cs.primary,
                        contentColor = cs.onPrimary,
                        modifier = Modifier.size(if (hep) 32.dp else 34.dp).paosPressScale(haptic = true),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Lu(R.drawable.lu_mic, Modifier.size(if (hep) 16.dp else 17.dp), label = "Nói với PAOS")
                        }
                    }
                    if (onAnHomNay != null || onTatThe != null) Box {
                        Surface(
                            onClick = { menu = true },
                            shape = CircleShape,
                            color = chipMutedBg,
                            contentColor = cs.onSurfaceVariant,
                            modifier = Modifier.size(if (hep) 32.dp else 34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ChuHinh("⋯", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                        DropdownMenu(menu, { menu = false }) {
                            onAnHomNay?.let { f -> DropdownMenuItem({ Text("Ẩn hôm nay") }, { menu = false; f() }) }
                            onTatThe?.let { f -> DropdownMenuItem({ Text("Tắt thẻ Briefing") }, { menu = false; f() }) }
                        }
                    }
                }
            }

            if (triage.isNotEmpty()) {
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    triage.forEach { d ->
                        val mau = when (d.loai) {
                            DongTriage.Loai.DUYET -> cs.tertiary
                            DongTriage.Loai.VIEC -> cs.primary
                            DongTriage.Loai.AI -> cs.secondary
                        }
                        val iconRes = when (d.loai) {
                            DongTriage.Loai.DUYET -> R.drawable.lu_circle_check
                            DongTriage.Loai.VIEC -> R.drawable.lu_clock
                            DongTriage.Loai.AI -> R.drawable.lu_sparkles
                        }
                        Surface(
                            onClick = when (d.loai) {
                                DongTriage.Loai.DUYET -> onDuyet
                                DongTriage.Loai.VIEC -> onMoViec
                                DongTriage.Loai.AI -> onXemAi
                            },
                            shape = RoundedCornerShape(spec.tileDp.dp),
                            color = tileBg,
                            modifier = Modifier.fillMaxWidth().paosPressScale(haptic = true),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PaosIconBadge(
                                    icon = iconRes,
                                    size = 34.dp,
                                    iconSize = 17.dp,
                                    tint = mau,
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        d.chu,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        d.phu,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                when {
                                    d.loai == DongTriage.Loai.DUYET -> Surface(
                                        onClick = onDuyet,
                                        shape = CircleShape,
                                        color = mau.copy(alpha = if (isDark) 0.24f else 0.14f),
                                    ) {
                                        Text(
                                            "Duyệt",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = mau,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                    d.loai == DongTriage.Loai.VIEC && onXongViec != null -> Surface(
                                        onClick = onXongViec,
                                        shape = CircleShape,
                                        color = cs.primary.copy(alpha = if (isDark) 0.24f else 0.13f),
                                    ) {
                                        ChuHinh(
                                            "✓ Xong",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = cs.primary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                    d.loai == DongTriage.Loai.AI && onAnDongAi != null && d.chu.startsWith("Vừa xong") -> Surface(
                                        onClick = onAnDongAi,
                                        shape = CircleShape,
                                        color = chipMutedBg,
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            ChuHinh("✕", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                        }
                                    }
                                    else -> Lu(R.drawable.lu_chevron_right, Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
