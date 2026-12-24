package com.drtamphuc.aiteam.os.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Widget PAOS đặt được trên màn hình chính; cỡ tính theo ô. */
enum class WidgetPaos(val ma: String, val ten: String, val moTa: String, val rong: Int, val cao: Int) {
    DONG_HO("dong-ho", "Giờ và ngày", "Giờ lớn, ngày dương, ngày âm", 4, 2),
    RA_LENH("ra-lenh", "Nhờ PAOS", "Chạm để gõ, chạm micro để nói", 4, 1),
    VIEC("viec", "Việc hôm nay", "Ba việc gần nhất, chạm ô tròn là xong", 2, 2),
    TIN("tin", "Tin cần xem", "Gom thông báo chưa đọc theo ứng dụng", 2, 2),
    NHANH("nhanh", "Làm nhanh", "Ghi chú, ghi âm, quét chữ, chụp để hỏi", 4, 1),
    GOI_Y("goi-y", "Gợi ý lúc này", "Bốn ứng dụng bạn hay mở vào giờ này", 4, 1),
    LICH("lich", "Lịch sắp tới", "Ba lịch gần nhất của hôm nay và ngày mai", 2, 2),
    THOI_TIET("thoi-tiet", "Thời tiết", "Nhiệt độ và khả năng mưa, chạm để đổi nơi", 2, 1),
    MAY("may", "Tình trạng máy", "Pin và bộ nhớ còn trống", 2, 1),
    DANG_LAM("dang-lam", "Việc đang chạy", "Trợ lý đang làm tới đâu, chạm để xem", 4, 1);
    val khoa get() = "p:$ma"
    /** Nhỏ hơn cỡ này thì nội dung bị cắt. */
    val nhoNhat: Pair<Int, Int> get() = when (this) { DONG_HO -> 3 to 2; VIEC, TIN, LICH -> 2 to 2; NHANH, GOI_Y -> 3 to 1; else -> 2 to 1 }
    companion object { fun cua(k: String) = entries.firstOrNull { it.khoa == k } }
}

/** Một ô đã có chỗ trên lưới. */
data class ChoO(val n: Int, val cot: Int, val hang: Int, val rong: Int, val cao: Int)

object LuoiMan {
    /** Xếp lần lượt vào chỗ trống đầu tiên vừa cỡ. Ô không còn chỗ thì không có trong kết quả. */
    fun xep(co: List<Pair<Int, Int>>, cot: Int, hang: Int): List<ChoO> {
        val day = Array(hang) { BooleanArray(cot) }
        return co.mapIndexedNotNull { n, (r0, c0) ->
            val r = r0.coerceIn(1, cot); val c = c0.coerceIn(1, hang)
            for (y in 0..hang - c) for (x in 0..cot - r) {
                if ((y until y + c).all { j -> (x until x + r).none { i -> day[j][i] } }) {
                    for (j in y until y + c) for (i in x until x + r) day[j][i] = true
                    return@mapIndexedNotNull ChoO(n, x, y, r, c)
                }
            }
            null
        }
    }

    /** Như [xep], nhưng ô nào người dùng đã đặt chỗ thì đứng đúng chỗ đó; các ô còn lại điền vào chỗ trống. */
    fun xepO(o: List<OApp>, cot: Int, hang: Int, co: (String) -> Pair<Int, Int>): List<ChoO> {
        val day = Array(hang) { BooleanArray(cot) }; val ra = arrayOfNulls<ChoO>(o.size)
        fun trong(x: Int, y: Int, r: Int, c: Int) = x >= 0 && y >= 0 && x + r <= cot && y + c <= hang && (y until y + c).all { j -> (x until x + r).none { day[j][it] } }
        fun dat(n: Int, x: Int, y: Int, r: Int, c: Int) { for (j in y until y + c) for (i in x until x + r) day[j][i] = true; ra[n] = ChoO(n, x, y, r, c) }
        fun coO(x: OApp) = ((x.cho[cot] ?: x.cho.values.firstOrNull())?.let { it.rong to it.cao } ?: co(x.app[0])).let { it.first.coerceIn(1, cot) to it.second.coerceIn(1, hang) }
        o.forEachIndexed { n, x -> x.cho[cot]?.let { c -> val (r, v) = coO(x); if (trong(c.cot, c.hang, r, v)) dat(n, c.cot, c.hang, r, v) } }
        o.forEachIndexed { n, x -> if (ra[n] == null) { val (r, v) = coO(x)
            for (y in 0..hang - v) for (i in 0..cot - r) if (ra[n] == null && trong(i, y, r, v)) dat(n, i, y, r, v) } }
        return ra.filterNotNull()
    }

    /** Dành chỗ [dich] cho ô đang kéo; ô nào bị đè thì sang chỗ trống gần nhất. null: trang không còn đủ chỗ. */
    fun nhuong(cho: Map<String, CellO>, dich: CellO, cot: Int, hang: Int): Map<String, CellO>? {
        if (dich.cot < 0 || dich.hang < 0 || dich.cot + dich.rong > cot || dich.hang + dich.cao > hang) return null
        val (bi, yen) = cho.entries.partition { it.value.de(dich) }
        val ra = yen.associate { it.key to it.value }.toMutableMap()
        bi.sortedByDescending { it.value.rong * it.value.cao }.forEach { (k, o) ->
            ra[k] = (0..hang - o.cao).flatMap { y -> (0..cot - o.rong).map { o.copy(cot = it, hang = y) } }
                .filter { c -> !c.de(dich) && ra.values.none { it.de(c) } }.minByOrNull { val x = it.cot - o.cot; val y = it.hang - o.hang; x * x + y * y } ?: return null
        }
        return ra
    }

    /** Trang đầy thì phần thừa sang trang kế, hết trang thì mở trang mới: không ứng dụng nào biến mất vì đổi cỡ chữ hay xoay máy. */
    fun don(b: BoTrang, cot: Int, hang: Int, co: (String) -> Pair<Int, Int>): BoTrang {
        val ra = ArrayList<TrangO>(); var du = emptyList<OApp>(); var i = 0
        while (i < b.trang.size || du.isNotEmpty()) {
            val t = b.trang.getOrNull(i) ?: TrangO("Trang ${i + 1}", emptyList())
            // Ghi luôn chỗ đang đứng: bỏ hay dời một ô thì các ô khác vẫn yên.
            val o = du + t.o; val vua = xepO(o, cot, hang, co).associateBy { it.n }
            ra += t.copy(o = o.mapIndexedNotNull { n, x -> vua[n]?.let { x.copy(cho = x.cho + (cot to CellO(it.cot, it.hang, it.rong, it.cao))) } }); du = o.filterIndexed { n, _ -> n !in vua }.map { it.boCho() }; i++
        }
        return b.copy(trang = ra)
    }
}

/** Màn hình chính khi PAOS làm launcher: các trang ứng dụng của máy, widget và hàng dưới cùng. */
object ManChinh : KhoTrang("man_chinh", { BoTrang(listOf(TrangO("Màn hình chính", emptyList()))) }) {
    /** Tăng lên khi bấm phím Home: đóng ngăn ứng dụng, về trang chính. */
    var veNha by mutableIntStateOf(0)
    var dock by mutableStateOf(emptyList<String>()); private set
    private var daDock = false
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("man_chinh", Context.MODE_PRIVATE)

    fun co(k: String): Pair<Int, Int> = WidgetPaos.cua(k)?.let { it.rong to it.cao } ?: if (k.startsWith("w:")) 4 to 2 else 1 to 1

    /** Lần đầu làm launcher: dựng sẵn trang chính và hàng dưới từ ứng dụng hay dùng, người dùng khỏi phải tự xếp từ số không. */
    fun dungLanDau(c: Context, may: List<DeviceApp>) {
        nap(c)
        if (!daDock) { daDock = true; dock = (p(c).getString("dock", "") ?: "").split('|').filter { it.isNotBlank() } }
        if (p(c).getBoolean("da_dung", false) || may.isEmpty()) return
        val quen = chonQuen(may, DeviceApps.frequent(c, may, 12))
        datDock(c, listOf("Trợ lý") + quen.take(4).map { MAY + it.key })
        val paos = listOf("Việc hôm nay", "Ghi chú", "Cuộc họp", "Văn phòng")
        val o = (listOf(WidgetPaos.DONG_HO.khoa, WidgetPaos.RA_LENH.khoa, WidgetPaos.VIEC.khoa, WidgetPaos.TIN.khoa) + paos + quen.drop(4).take(8).map { MAY + it.key }).map { OApp(listOf(it)) }
        dat(c, BoTrang(listOf(TrangO("Màn hình chính", o))))
        p(c).edit().putBoolean("da_dung", true).apply()
    }

    private val QUEN = listOf("dialer", "contacts", "messag", "mms", "zalo", "chrome", "browser", "camera", "gallery", "photos", "youtube", "facebook.katana", "gmail", "maps", "calendar", "clock", "calculator", "music")
    /** Đã có số lần mở thì theo đó; chưa có thì lấy những ứng dụng ai cũng dùng. */
    fun chonQuen(may: List<DeviceApp>, hayMo: List<DeviceApp>): List<DeviceApp> =
        (hayMo + QUEN.mapNotNull { q -> may.firstOrNull { q in it.pkg.lowercase() || q in it.activity.lowercase() } }).distinctBy { it.key }

    fun datDock(c: Context, ds: List<String>) { daDock = true; dock = ds.distinct().take(5); p(c).edit().putString("dock", dock.joinToString("|")).apply() }

    const val MAY = "m:"
}

/** Danh sách và ảnh biểu tượng ứng dụng của máy, nạp một lần rồi giữ: mở ngăn ứng dụng hay lật trang không phải chờ, không nháy. */
object KhoUngDung {
    var ds by mutableStateOf<List<DeviceApp>?>(null); private set
    val anh = mutableStateMapOf<String, ImageBitmap>()
    private var phienBan = -1
    private val khoa = Mutex()

    suspend fun nap(c: Context) = khoa.withLock {
        val moi = withContext(Dispatchers.IO) { DeviceApps.list(c) }
        if (moi != ds) ds = moi
        val v = IconPacks.version
        val can = if (v != phienBan) moi else moi.filter { it.key !in anh }
        // Từng đợt nhỏ: mỗi đợt chỉ làm giao diện vẽ lại một lần.
        can.chunked(16).forEach { dot ->
            val a = withContext(Dispatchers.IO) { dot.mapNotNull { x -> DeviceApps.icon(c, x)?.let { b -> x.key to nhe(b) } } }
            anh.putAll(a)
        }
        phienBan = v
        val con = moi.mapTo(HashSet()) { it.key }; anh.keys.filter { it !in con }.forEach { anh.remove(it) }
    }

    /** Đưa ảnh sang bộ nhớ đồ hoạ từ trước, để khung hình đầu tiên lúc lật trang không phải tải lên. */
    private fun nhe(b: android.graphics.Bitmap): ImageBitmap =
        (if (android.os.Build.VERSION.SDK_INT >= 26) runCatching { b.copy(android.graphics.Bitmap.Config.HARDWARE, false) }.getOrNull() ?: b else b).asImageBitmap().also { it.prepareToDraw() }
}
