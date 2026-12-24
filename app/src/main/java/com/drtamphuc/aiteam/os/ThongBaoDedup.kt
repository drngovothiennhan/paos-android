package com.drtamphuc.aiteam.os

import android.content.Context
import com.drtamphuc.aiteam.os.ui.InboxItem
import java.util.Locale

/**
 * Bộ chống trùng thông báo thống nhất giữa 3 kênh:
 * 1) Thanh thông báo hệ thống (NotifyPollService / NotifListener)
 * 2) Bóng chat nổi (FloatingBubbleService)
 * 3) Trung tâm thông báo trong app & Widget (InboxScreen / OsWidget)
 */
object ThongBaoDedup {
    private const val PREF = "paos_tb_dedup"
    private const val CUA_SO_MS = 120_000L
    private val ganDay = LinkedHashMap<String, Long>()
    private val khoaServerId = Any()

    /** Chuẩn hoá văn bản để nhận diện hai thông báo có cùng nội dung dù khác dấu câu/khoảng trắng/emoji đầu dòng. */
    @JvmStatic
    fun chuanHoa(s: String?): String {
        if (s.isNullOrBlank()) return ""
        return s.trim()
            .replace(Regex("^[\\p{So}\\p{Cs}•●✦🔔⏰✓✗\\s]+"), "")
            .replace(Regex("\\s+"), " ")
            .lowercase(Locale.ROOT)
    }

    /** Tạo khoá nội dung thống nhất cho một thông báo. */
    @JvmStatic
    fun khoa(nguon: String?, title: String?, body: String?): String {
        val n = chuanHoa(nguon)
        val t = chuanHoa(title)
        val b = chuanHoa(body).take(160)
        return "$n|$t|$b"
    }

    /**
     * Kiểm tra xem thông báo có nên được phát ra không.
     * Trả về false nếu cùng khoá nội dung vừa được phát trong cửa sổ [cuaSoMs].
     */
    @JvmStatic
    @JvmOverloads
    fun choPhepPhat(
        c: Context?,
        nguon: String?,
        title: String?,
        body: String?,
        now: Long = System.currentTimeMillis(),
        cuaSoMs: Long = CUA_SO_MS,
    ): Boolean {
        val k = khoa(nguon, title, body)
        if (k == "||") return false
        synchronized(ganDay) {
            val cu = ganDay[k]
            if (cu != null && now - cu in 0 until cuaSoMs) return false
            ganDay[k] = now
            // Giữ bộ đệm gọn tối đa 120 mục
            if (ganDay.size > 120) {
                val it = ganDay.entries.iterator()
                while (it.hasNext() && ganDay.size > 80) {
                    val e = it.next()
                    if (now - e.value >= cuaSoMs) it.remove() else break
                }
            }
        }
        if (c != null) {
            val sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            val hashKey = "k_" + k.hashCode()
            val cuPref = sp.getLong(hashKey, 0L)
            if (cuPref > 0L && now - cuPref in 0 until cuaSoMs) return false
            sp.edit().putLong(hashKey, now).apply()
        }
        return true
    }

    /**
     * Ghi ID của tin máy chủ trước khi phát. ID bền vững qua lúc dịch vụ khởi động lại;
     * các tin khác nhau nhưng cùng nội dung vẫn được phát riêng. Giữ lại 500 ID gần nhất.
     */
    @JvmStatic
    fun ghiNhanServerId(c: Context, id: Long): Boolean {
        if (id <= 0L) return false
        synchronized(khoaServerId) {
            val p = c.applicationContext.getSharedPreferences("aiteam_notify", Context.MODE_PRIVATE)
            val ids = (p.getStringSet("da_bao_id", emptySet()) ?: emptySet()).toMutableSet()
            val key = id.toString()
            if (key in ids) return false
            ids += key
            if (ids.size > 500) {
                val oldest = ids.mapNotNull { it.toLongOrNull() }.sorted().take(ids.size - 500)
                ids.removeAll(oldest.map { it.toString() }.toSet())
            }
            p.edit().putStringSet("da_bao_id", ids).commit()
            return true
        }
    }

    /**
     * Quy tắc 1 kênh chủ động:
     * - Tin khẩn cấp (Cổng duyệt): luôn báo trên thanh trạng thái để hiện kể cả khi khoá máy.
     * - Tin thường: nếu Bóng chat đang chạy nổi trên màn hình thì chỉ báo ở bóng chat, không nhân bản lên thanh trạng thái.
     */
    /** App PAOS đang hiện trên màn hình (OsActivity onResume..onPause). */
    @Volatile @JvmStatic var appDangMo: Boolean = false

    const val KHONG_BAO = 0
    const val IM_LANG = 1
    const val RUNG = 2
    const val GIAN_CACH_RUNG_MS = 90_000L

    /** Dùng chung mốc rung giữa feed, cổng duyệt và việc nền. */
    @JvmStatic
    @JvmOverloads
    @Synchronized
    fun chonCachBao(context: Context, khanCap: Boolean, now: Long = System.currentTimeMillis()): Int {
        val sp = context.getSharedPreferences("aiteam_notify", Context.MODE_PRIVATE)
        val cach = cachBao(appDangMo, khanCap, sp.getLong("lan_rung", 0L), now)
        if (cach == RUNG) sp.edit().putLong("lan_rung", now).apply()
        return cach
    }

    @JvmStatic
    fun duyetMoi(id: String, first: Boolean, seen: Set<String>, now: MutableSet<String>): Boolean =
        id.isNotBlank() && now.add(id) && !first && id !in seen

    /**
     * Cách hiện một thông báo PAOS cho êm: tin xin duyệt luôn rung và bật lên;
     * app đang mở thì không bật thêm (câu trả lời đã hiện trong app);
     * nhiều tin dồn dập thì chỉ tin đầu rung, các tin sau trong 90 giây vào im lặng (vẫn nằm trong nhóm PAOS).
     */
    @JvmStatic
    fun cachBao(appDangMo: Boolean, khanCap: Boolean, lanRungTruoc: Long, bayGio: Long): Int = when {
        khanCap -> RUNG
        appDangMo -> KHONG_BAO
        bayGio - lanRungTruoc in 0 until GIAN_CACH_RUNG_MS -> IM_LANG
        else -> RUNG
    }

    @JvmStatic
    fun nenHienTrenThanhTrangThai(bongDangChay: Boolean, khanCap: Boolean): Boolean {
        if (khanCap) return true
        return !bongDangChay
    }

    /**
     * Khử trùng danh sách thông báo trong Trung tâm thông báo (Inbox):
     * giữ bản mới nhất cho mỗi nhóm cùng (nguồn/app + tiêu đề + nội dung chuẩn hoá).
     */
    @JvmStatic
    fun locTrungDanhSach(items: List<InboxItem>): List<InboxItem> {
        val daThay = HashSet<String>()
        val ketQua = ArrayList<InboxItem>(items.size)
        for (it in items.sortedByDescending { it.time }) {
            val nguon = it.pkg.ifBlank { it.from }
            val k = khoa(nguon, it.title, it.text)
            if (daThay.add(k)) ketQua.add(it)
        }
        return ketQua
    }

    /** Xoá bộ đệm trong RAM (dùng cho unit test). */
    @JvmStatic
    fun xoaBoDem() {
        synchronized(ganDay) { ganDay.clear() }
    }
}
