package com.drtamphuc.aiteam.os.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.WidgetActionActivity
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.ui.Expr
import com.drtamphuc.aiteam.os.ui.InboxStore
import com.drtamphuc.aiteam.os.ui.RobotAnim
import com.drtamphuc.aiteam.os.ui.RobotLook
import com.drtamphuc.aiteam.os.ui.robotBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Một dòng trong danh sách kéo cuộn của widget. [loai]: duyet, lam, moi, viec. */
data class WidgetRow(val loai: String, val tieuDe: String, val chiTiet: String, val duong: String, val khoa: String = "")

/** Số liệu trực tiếp + các dòng hiển thị, lưu bản gần nhất để mất mạng vẫn hiện. */
data class WidgetLiveData(val rows: List<WidgetRow>, val duyet: Int, val dangLam: Int, val moi: Int, val viec: Int, val ts: Long, val offline: Boolean)

/**
 * Widget PAOS Live: robot đổi biểu cảm theo việc đang làm, số liệu trực tiếp,
 * danh sách KÉO CUỘN (chờ duyệt, đang làm, thông báo, việc hôm nay), ô hỏi mở hộp thoại giữ câu trả lời.
 * Dịch vụ theo dõi thông báo đẩy làm mới mỗi phút và khi có tin; mọi lỗi mạng bỏ qua để widget không bao giờ trống/đơ.
 */
class OsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val xong = com.drtamphuc.aiteam.os.util.TraSom.hen(goAsync())
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { ve(app, manager, ids, KIEU_LON) }
            } finally {
                xong.run()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: android.os.Bundle) {
        boQuaGioiHan(); lamMoiTatCa(context)
    }

    companion object {
        /** Kiểu bố cục: Lớn/PAOS Live (robot động, ô hỏi, danh sách, 3 nút), Vừa (đầu + danh sách), Nhỏ (robot + 2 nút). */
        const val KIEU_LON = 0
        const val KIEU_VUA = 1
        const val KIEU_NHO = 2

        /** Vẽ widget PAOS theo kiểu bố cục: mọi chạm mở thẳng app PAOS (không mở bản web), danh sách kéo cuộn được. */
        suspend fun ve(context: Context, manager: AppWidgetManager, ids: IntArray, kieu: Int) {
            if (ids.isEmpty()) return
            khoaVe.withLock { veLuot(context, manager, ids, kieu) }
        }

        private val khoaVe = Mutex()

        private suspend fun veLuot(context: Context, manager: AppWidgetManager, ids: IntArray, kieu: Int) {
            val live = locDaXoa(context, fetch(context))
            val expr = bieuCam(live)
            val face = RobotLook.saved(context)
            val tint = Color(0xFF0B6B58)
            val open = robotBitmap(face, expr, tint, if (kieu == KIEU_LON) 112 else 96)
            val chuan = com.drtamphuc.aiteam.os.Edition.chuan(context)
            // Đọc bản tin đã lưu ngay (0ms) để không bao giờ chặn luồng vẽ widget gây ANR; tải RSS mới hoàn toàn bất đồng bộ.
            val tin = if (kieu != KIEU_NHO && live.rows.isEmpty()) {
                if (!live.offline) {
                    val app = context.applicationContext
                    CoroutineScope(Dispatchers.IO).launch { runCatching { BangTinWidget.lamMoiNeuCu(app) } }
                }
                BangTinWidget.chon(BangTinWidget.daLuu(context))
            } else null

            fun openApp(screen: String, code: Int) = PendingIntent.getActivity(
                context, code + kieu * 100,
                Intent(context, OsActivity::class.java).setData(Uri.parse("aiteam://os/$screen")).putExtra("ngoai", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            // Robot/micro: mở Trợ lý PAOS và nghe ngay bằng micro của PAOS (không bật hộp giọng nói Google).
            fun nghe(code: Int) = PendingIntent.getActivity(
                context, code + kieu * 100,
                Intent(context, OsActivity::class.java).setData(Uri.parse("aiteam://os/assistant")).putExtra("nghe", true).putExtra("ngoai", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            fun dialog(mode: String, code: Int) = PendingIntent.getActivity(
                context, code + kieu * 100,
                Intent(context, WidgetActionActivity::class.java).putExtra("mode", mode).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val now = LocalDateTime.now()
            val sub = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d/M", Locale.forLanguageTag("vi"))).replaceFirstChar { it.uppercase() } +
                " · " + now.format(DateTimeFormatter.ofPattern("HH:mm")) + if (live.offline) " · mất kết nối" else ""
            val layout = boCuc(kieu)

            com.drtamphuc.aiteam.os.ui.Look.load(context)
            val canh = NenKinhWidget.canh(context)

            val dong = com.drtamphuc.aiteam.os.ui.Look.hieuUngApp
            val coRobot = if (kieu == KIEU_LON) 112 else 96
            for (id in ids) {
                val o = manager.getAppWidgetOptions(id)
                // Ảnh nền và robot chỉ gửi lại khi cảnh/cỡ/biểu cảm đổi. Còn lại chỉ cập nhật chữ (rất nhẹ):
                // gửi lại vài MB ảnh mỗi lần có tin mới là nguyên nhân widget giật.
                val khoa = listOf(kieu, NenKinhWidget.kichThuoc(context, o, kieu), NenKinhWidget.khoa(canh), expr, face, chuan, dong).joinToString("|")
                val veLaiAnh = daVe[id] != khoa
                val v = RemoteViews(context.packageName, layout)
                if (veLaiAnh) {
                    NenKinhWidget.ve(context, v, canh, o, kieu)
                    // Đặt lại biểu tượng nút: sau khi cập nhật app, màn hình chính có thể giữ ảnh nền cũ dán nhầm vào nút micro.
                    v.setImageViewResource(R.id.os_mic, R.drawable.lu_mic)
                    if (kieu != KIEU_LON) v.setImageViewResource(R.id.os_ask, R.drawable.lu_bot)
                    // Mặt trăng/mặt trời nằm ô riêng ở đầu widget (chữ tự cắt trước ô này), không vẽ chung nền nên không bị chữ đè.
                    val mat = if (kieu == KIEU_NHO) null else NenKinhWidget.mat(canh, context)
                    if (kieu != KIEU_NHO) {
                        v.setViewVisibility(R.id.os_mat, if (mat != null) View.VISIBLE else View.GONE)
                        if (mat != null) v.setImageViewBitmap(R.id.os_mat, mat)
                    }
                    khungRobot(dong, expr, open) { e, anim -> robotBitmap(face, e, tint, coRobot, anim) }
                        .forEachIndexed { i, bm -> v.setImageViewBitmap(ROBOT_KHUNG[i], bm) }
                }
                chuVaSo(context, v, live)
                v.setOnClickPendingIntent(R.id.os_mic, openApp("noi", 31))
                v.setOnClickPendingIntent(R.id.os_ask, dialog("ask", 32))
                // Có tin mới: chạm dòng tiêu đề mở thẳng Thông báo (xem ở đó là số đếm tự xoá).
                v.setOnClickPendingIntent(R.id.os_title, if (live.moi > 0) openApp("inbox", 39) else openApp("home", 33))
                if (kieu != KIEU_NHO) ganDanhSach(context, v, live.rows)
                // Không có việc: bảng tin đổi mỗi lần làm mới; có việc thì danh sách che bảng tin.
                if (kieu != KIEU_NHO && live.rows.isEmpty()) veBangTin(context, v, tin, kieu, openApp("home", 37))
                if (kieu == KIEU_NHO) {
                    v.setOnClickPendingIntent(R.id.os_robot, openApp("home", 33))
                } else {
                    v.setTextViewText(R.id.os_sub, sub)
                    v.setOnClickPendingIntent(R.id.os_sub, openApp("home", 33))
                    v.setOnClickPendingIntent(R.id.os_robot, nghe(30))
                    // Gắn lại dịch vụ danh sách ở mỗi lần cập nhật làm nó dựng lại (giật, mất chỗ đang cuộn): chỉ gắn khi vẽ lại.
                    if (veLaiAnh) {
                        if (Build.VERSION.SDK_INT < 31) {
                            val svc = Intent(context, OsWidgetNotices::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                            svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
                            @Suppress("DEPRECATION")
                            v.setRemoteAdapter(R.id.os_list, svc)
                        }
                        v.setEmptyView(R.id.os_list, R.id.os_empty)
                        // Mẫu chạm cho từng dòng: KHÔNG đặt sẵn đường dẫn, để dòng tự ghép đích riêng (đặt sẵn thì dòng nào cũng về Trang chủ).
                        v.setPendingIntentTemplate(
                            R.id.os_list,
                            PendingIntent.getActivity(
                                context, 38 + kieu * 100, Intent(context, WidgetRowActivity::class.java).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                                // Mẫu cho dòng con phải MUTABLE để hệ thống ghép đích riêng của từng dòng (Android 12+).
                                PendingIntent.FLAG_UPDATE_CURRENT or (if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
                            ),
                        )
                    }
                }
                if (kieu == KIEU_LON) {
                    v.setOnClickPendingIntent(R.id.os_note, openApp("notes", 34))
                    v.setOnClickPendingIntent(R.id.os_record, openApp("record", 35))
                    // Bản chuẩn không có máy chủ duyệt lệnh: nút thứ ba mở Trợ lý.
                    v.setTextViewText(R.id.os_duyet, if (chuan) "Trợ lý" else "Duyệt")
                    v.setOnClickPendingIntent(R.id.os_duyet, openApp(if (chuan) "assistant" else "duyet", 36))
                }
                if (veLaiAnh) { manager.updateAppWidget(id, v); daVe[id] = khoa } else manager.partiallyUpdateAppWidget(id, v)
            }
            if (kieu != KIEU_NHO) napLai(manager, ids)
        }

        private fun veBangTin(context: Context, v: RemoteViews, tin: BangTinWidget.Tin?, kieu: Int, moApp: PendingIntent) {
            if (tin == null) {
                v.setTextViewText(R.id.os_tin_nguon, "🌿 Mẹo nhỏ · Không có gì cần sếp lúc này")
                v.setTextViewText(R.id.os_tin_tieu, BangTinWidget.meo())
                v.setTextViewText(R.id.os_tin_mota, "")
                v.setOnClickPendingIntent(R.id.os_empty, moApp)
                return
            }
            v.setTextViewText(R.id.os_tin_nguon, "📰 " + listOf(tin.nguon, BangTinWidget.truoc(tin.ts)).filter { it.isNotBlank() }.joinToString(" · "))
            v.setTextViewText(R.id.os_tin_tieu, tin.tieuDe)
            v.setTextViewText(R.id.os_tin_mota, tin.moTa)
            v.setOnClickPendingIntent(R.id.os_empty, PendingIntent.getActivity(
                context, 37 + kieu * 100, Intent(Intent.ACTION_VIEW, Uri.parse(tin.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }

        private fun boCuc(kieu: Int) = when (kieu) { KIEU_VUA -> R.layout.os_widget_vua; KIEU_NHO -> R.layout.os_widget_nho; else -> R.layout.os_widget }

        /** Con số đỏ dùng chung cho linh vật trên thẻ và bóng chat: tin chưa đọc + việc chờ duyệt. Việc đang làm không phải tin nên không tính. */
        fun soBao(d: WidgetLiveData): Int = d.duyet + d.moi

        private fun chuVaSo(context: Context, v: RemoteViews, live: WidgetLiveData) {
            val parts = buildList {
                if (live.duyet > 0) add("${live.duyet} chờ duyệt")
                if (live.dangLam > 0) add("${live.dangLam} đang làm")
                if (live.moi > 0) add("${live.moi} tin mới")
                if (live.viec > 0) add("${live.viec} việc")
            }
            val badge = soBao(live)
            v.setTextViewText(R.id.os_title, if (parts.isEmpty()) com.drtamphuc.aiteam.os.Edition.loiChao(context, LocalDateTime.now().hour) else parts.joinToString(" · "))
            v.setViewVisibility(R.id.os_badge, if (badge > 0) View.VISIBLE else View.GONE)
            if (badge > 0) v.setTextViewText(R.id.os_badge, if (badge > 99) "99+" else badge.toString())
        }

        /**
         * Android 12+: gửi luôn các dòng KÈM trong lần cập nhật. Trước đây danh sách lấy qua dịch vụ riêng và chờ máy
         * "nạp lại"; HyperOS thường không nạp, nên thẻ đã xoá (×) vẫn treo trên widget dù số đếm đã về 0.
         */
        private fun ganDanhSach(context: Context, v: RemoteViews, rows: List<WidgetRow>) {
            if (Build.VERSION.SDK_INT < 31) return
            val b = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(false).setViewTypeCount(1)
            rows.forEachIndexed { i, r -> b.addItem(i.toLong(), dongWidget(context, r)) }
            v.setRemoteAdapter(R.id.os_list, b.build())
        }

        /** Android 11 trở xuống: danh sách đi qua OsWidgetNotices, phải báo nạp lại. */
        @Suppress("DEPRECATION")
        private fun napLai(manager: AppWidgetManager, ids: IntArray) {
            if (Build.VERSION.SDK_INT < 31) runCatching { manager.notifyAppWidgetViewDataChanged(ids, R.id.os_list) }
        }

        /** Bỏ các tin đã xoá (×) khỏi số liệu, kể cả khi số liệu được gom trước lúc bấm xoá. */
        private fun locDaXoa(context: Context, d: WidgetLiveData): WidgetLiveData {
            val an = InboxStore.hidden(context)
            return boDong(d) { it.loai == "moi" && it.khoa.substringBefore('#') in an }
        }

        private fun boDong(d: WidgetLiveData, bo: (WidgetRow) -> Boolean): WidgetLiveData {
            val so = d.rows.count { it.loai == "moi" && bo(it) }
            return d.copy(rows = d.rows.filterNot(bo), moi = (d.moi - so).coerceAtLeast(0))
        }

        /** Vừa bấm × hay mở một dòng: gỡ dòng đó khỏi mọi widget NGAY, không chờ mạng (tiến trình có thể bị máy đóng băng trước đó). */
        fun goDong(context: Context, khoa: String) {
            val cu = cached(context) ?: return
            val moi = boDong(cu) { it.khoa == khoa }
            save(context, moi)
            capNhatDanhSach(context, moi)
        }

        private fun capNhatDanhSach(context: Context, d: WidgetLiveData) {
            val m = AppWidgetManager.getInstance(context)
            listOf(
                OsWidget::class.java to KIEU_LON, com.drtamphuc.aiteam.AITeamWidgetProvider::class.java to KIEU_LON,
                com.drtamphuc.aiteam.AITeamWidgetMedium::class.java to KIEU_VUA,
            ).forEach { (cls, kieu) ->
                runCatching {
                    val ids = m.getAppWidgetIds(ComponentName(context, cls))
                    if (ids.isEmpty()) return@runCatching
                    m.partiallyUpdateAppWidget(ids, banVa(context, kieu, d))
                    napLai(m, ids)
                }
            }
        }

        /** Bản cập nhật chỉ gồm chữ, số đếm và các dòng danh sách (không gửi lại ảnh). */
        fun banVa(context: Context, kieu: Int, d: WidgetLiveData) = RemoteViews(context.packageName, boCuc(kieu)).also {
            chuVaSo(context, it, d)
            ganDanhSach(context, it, d.rows)
        }

        /** Một dòng của danh sách widget: thẻ tin và nút ×. */
        fun dongWidget(c: Context, r: WidgetRow): RemoteViews {
            val v = RemoteViews(c.packageName, R.layout.os_widget_item)
            val (nhan, mau) = when (r.loai) {
                // Màu nhãn tông sáng, đọc rõ trên nền kính tối.
                "duyet" -> "CHỜ SẾP DUYỆT" to 0xFFFF8A80.toInt()
                "lam" -> "ĐANG LÀM" to 0xFF90CAF9.toInt()
                "moi" -> "TIN MỚI" to 0xFF80CBC4.toInt()
                else -> "VIỆC" to 0xFFFFD180.toInt()
            }
            v.setTextViewText(R.id.os_item_from, nhan)
            v.setTextColor(R.id.os_item_from, mau)
            v.setTextViewText(R.id.os_item_title, r.tieuDe)
            v.setTextViewText(R.id.os_item_text, r.chiTiet)
            v.setViewVisibility(R.id.os_item_text, if (r.chiTiet.isBlank()) View.GONE else View.VISIBLE)
            val k = Uri.encode(r.khoa)
            v.setOnClickFillInIntent(R.id.os_item_body, Intent().setData(Uri.parse("aiteam://os/${r.duong}")).putExtra("khoa", r.khoa))
            v.setViewVisibility(R.id.os_item_x, if (r.khoa.isNotBlank()) View.VISIBLE else View.GONE)
            if (r.khoa.isNotBlank()) v.setOnClickFillInIntent(R.id.os_item_x, Intent().setData(Uri.parse("aiteam://os/an?k=$k")).putExtra("khoa", r.khoa).putExtra("an", true))
            return v
        }

        /** Làm mới mọi widget PAOS (PAOS Live và các cỡ Lớn/Vừa/Nhỏ) bằng dữ liệu mới nhất. */
        @JvmStatic
        fun lamMoiTatCa(context: Context) {
            // Gộp các lần gọi dồn dập (mỗi tin MXH, mỗi lượt hỏi) thành một lần vẽ.
            val t = System.currentTimeMillis()
            val c = context.applicationContext
            val cho = lanVeCuoi + 3_000 - t
            if (cho > 0) {
                // Không được bỏ lượt này (vd. vừa đánh dấu đã xem): hẹn vẽ lại khi hết khoảng chờ.
                if (henVe.compareAndSet(false, true)) CoroutineScope(Dispatchers.IO).launch { kotlinx.coroutines.delay(cho); henVe.set(false); lamMoiTatCa(c) }
                return
            }
            lanVeCuoi = t
            CoroutineScope(Dispatchers.IO).launch {
                val m = AppWidgetManager.getInstance(c)
                listOf(
                    OsWidget::class.java to KIEU_LON, com.drtamphuc.aiteam.AITeamWidgetProvider::class.java to KIEU_LON,
                    com.drtamphuc.aiteam.AITeamWidgetMedium::class.java to KIEU_VUA, com.drtamphuc.aiteam.AITeamWidgetSmall::class.java to KIEU_NHO,
                ).forEach { (cls, k) -> runCatching { ve(c, m, m.getAppWidgetIds(ComponentName(c, cls)), k) } }
                WidgetMoi.veHet(c)
                // Không đặt thẻ nào ngoài màn hình thì bóng chat vẫn cần số đúng.
                if (com.drtamphuc.aiteam.FloatingBubbleService.dangChay() && (cached(c)?.ts ?: 0L) < t) runCatching { fetch(c) }
            }
        }

        private const val PREFS = "widget_live"
        private val ROBOT_KHUNG = intArrayOf(R.id.os_robot_a, R.id.os_robot_b, R.id.os_robot_c, R.id.os_robot_d)

        /** 4 khung robot: mở mắt, chớp, mở mắt, liếc. Tắt hiệu ứng thì cả 4 là cùng một ảnh (nhìn đứng yên). */
        fun <T> khungRobot(dong: Boolean, expr: Expr, open: T, ve: (Expr, RobotAnim) -> T): List<T> =
            if (!dong) List(4) { open } else listOf(open, ve(expr, RobotAnim(blink = 0.08f)), ve(mieng(expr), RobotAnim(pulse = 0.6f)), ve(expr, RobotAnim(look = 1f, pulse = 0.5f)))

        /** Biểu cảm phụ để miệng cũng đổi (cười, nói) giữa các khung; đang ngủ thì giữ nguyên. */
        fun mieng(expr: Expr): Expr = when (expr) {
            Expr.NGU -> Expr.NGU
            Expr.VUI, Expr.BAO_DONG, Expr.NGHI -> Expr.NOI
            else -> Expr.VUI
        }
        /** Khoá lần vẽ ảnh gần nhất của từng widget: trùng khoá thì chỉ cập nhật chữ. */
        private val daVe = java.util.concurrent.ConcurrentHashMap<Int, String>()
        @Volatile private var lastRefresh = 0L
        @Volatile private var lanVeCuoi = 0L
        private val henVe = java.util.concurrent.atomic.AtomicBoolean(false)

        /** Biểu cảm theo tình hình thật: có việc chờ duyệt → báo động, đang làm → nghĩ, mất mạng/ban đêm → ngủ, tin mới → ngạc nhiên. */
        fun bieuCam(d: WidgetLiveData, hour: Int = LocalDateTime.now().hour): Expr = when {
            d.offline -> Expr.NGU
            d.duyet > 0 -> Expr.BAO_DONG
            d.dangLam > 0 -> Expr.NGHI
            hour >= 22 || hour < 5 -> Expr.NGU
            d.moi > 0 -> Expr.NGAC_NHIEN
            else -> Expr.VUI
        }

        fun refresh(context: Context) { runCatching { lamMoiTatCa(context) } }
        /** Người dùng vừa xoá/đọc: vẽ lại ngay, không chờ hết 3 giây gộp lượt. */
        fun boQuaGioiHan() { lanVeCuoi = 0L }

        /** Dịch vụ thông báo gọi mỗi vòng; chỉ làm mới nếu đã quá [minMs]. */
        @JvmStatic
        fun refreshThrottled(context: Context, minMs: Long = 60_000) {
            val t = System.currentTimeMillis()
            if (t - lastRefresh < minMs) return
            lastRefresh = t
            refresh(context)
        }

        fun cached(c: Context): WidgetLiveData? = runCatching {
            val j = JSONObject(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("ds", null) ?: return null)
            val a = j.optJSONArray("rows") ?: JSONArray()
            WidgetLiveData(
                (0 until a.length()).map { a.getJSONObject(it) }.map { WidgetRow(it.optString("l"), it.optString("t"), it.optString("c"), it.optString("d"), it.optString("k")) },
                j.optInt("duyet"), j.optInt("lam"), j.optInt("moi"), j.optInt("viec"), j.optLong("ts"), j.optBoolean("off"),
            )
        }.getOrNull()

        private fun save(c: Context, d: WidgetLiveData) {
            val a = JSONArray()
            d.rows.forEach { a.put(JSONObject().put("l", it.loai).put("t", it.tieuDe).put("c", it.chiTiet).put("d", it.duong).put("k", it.khoa)) }
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(
                "ds", JSONObject().put("rows", a).put("duyet", d.duyet).put("lam", d.dangLam).put("moi", d.moi).put("viec", d.viec).put("ts", d.ts).put("off", d.offline).toString(),
            ).apply()
            com.drtamphuc.aiteam.FloatingBubbleService.datSo(soBao(d))
        }

        private fun tenViecDuyet(j: JSONObject): String = when (j.optString("loai")) {
            "git-push" -> "Đẩy mã lên kho (git push)"
            "deploy-that" -> "Đưa bản mới lên chạy thật"
            else -> "Việc xin duyệt"
        } + j.optString("tenDuAn").takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()

        /** Gom số liệu trực tiếp từ máy chủ + dữ liệu trên máy. Máy chủ không trả lời thì dùng bản gần nhất, đánh dấu mất kết nối. */
        suspend fun fetch(c: Context): WidgetLiveData = coroutineScope {
            val api = Api(c.applicationContext)
            val tasksD = async(Dispatchers.IO) { runCatching { OsDb.get(c).dao().openTasksNow() }.getOrDefault(emptyList()) }
            val gatesD = async(Dispatchers.IO) { withTimeoutOrNull(7_000) { runCatching { api.getObject("/api/cong/ds").optJSONArray("ds") }.getOrNull() } }
            val jobsD = async(Dispatchers.IO) { withTimeoutOrNull(7_000) { runCatching { api.getArray("/api/jobs?lite=1") }.getOrNull() } }
            val inboxD = async(Dispatchers.IO) {
                withTimeoutOrNull(7_000) {
                    runCatching {
                        val hidden = InboxStore.hidden(c)
                        val moc = InboxStore.mocDaXem(c)
                        (InboxStore.server(c) + runCatching { InboxStore.social(c) }.getOrDefault(emptyList())).filter { !it.seen && it.time > moc }
                            .filter { it.key !in hidden && (it.title.isNotBlank() || it.text.isNotBlank()) }.sortedByDescending { it.time }
                    }.getOrNull()
                }
            }
            val tasks = tasksD.await(); val gates = gatesD.await(); val jobs = jobsD.await(); val inbox = inboxD.await()
            // Bản chuẩn không có máy chủ riêng: dữ liệu trên máy là đủ, không báo mất kết nối.
            val offline = gates == null && jobs == null && inbox == null && !com.drtamphuc.aiteam.os.Edition.chuan(c)
            if (offline) return@coroutineScope (cached(c) ?: WidgetLiveData(emptyList(), 0, 0, 0, tasks.size, System.currentTimeMillis(), true)).copy(offline = true)

            val rows = mutableListOf<WidgetRow>()
            val cho = (0 until (gates?.length() ?: 0)).mapNotNull { gates?.optJSONObject(it) }.filter { it.optString("trangThai") == "cho-duyet" }
            cho.forEach { rows += WidgetRow("duyet", tenViecDuyet(it), it.optString("ghiChu").take(120).ifBlank { "Chạm để mở Duyệt lệnh" }, "duyet") }
            val now = System.currentTimeMillis()
            val list = (0 until (jobs?.length() ?: 0)).mapNotNull { jobs?.optJSONObject(it) }
            val lam = list.filter { it.optString("status") in setOf("running", "working", "queued", "pending") && now - it.optLong("createdAt") < 2L * 3600_000 && !com.drtamphuc.aiteam.os.data.TrangThaiViec.laTuDong(it.optString("command")) }
            lam.take(3).forEach { rows += WidgetRow("lam", com.drtamphuc.aiteam.os.ngay.LichTrung.tenViec(it.optString("command")).take(80).ifBlank { "Việc PAOS" }, "Đang làm", "team?c=" + it.optString("thread").ifBlank { it.optString("id") }) }
            inbox.orEmpty().take(4).forEach { rows += WidgetRow("moi", it.title.ifBlank { it.text.take(60) }, (it.from.ifBlank { "Thông báo" }) + if (it.title.isNotBlank()) " · " + it.text.take(70) else "", com.drtamphuc.aiteam.os.ui.DichThongBao.uri(it.url).removePrefix("aiteam://os/"), it.key + (if (it.serverId > 0) "#" + it.serverId else "")) }
            tasks.take(4).forEach { rows += WidgetRow("viec", it.title, if (it.due.isBlank()) "Việc cần làm" else "Hạn ${com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(it.due)}", "tasks") }
            WidgetLiveData(rows, cho.size, lam.size, inbox.orEmpty().size, tasks.size, now, false).also { save(c, it) }
        }
    }
}

/** Nền trời cho widget: một ảnh đứng yên. Widget Android không chạy hoạt hình mượt được nên không lật khung. */
object NenKinhWidget {
    fun canh(c: Context): com.drtamphuc.aiteam.os.ui.Canh {
        val troi = com.drtamphuc.aiteam.os.ui.NenTroi.troiTu(com.drtamphuc.aiteam.os.ui.Brain.cached(c)?.weather)
        val look = com.drtamphuc.aiteam.os.ui.Look
        return com.drtamphuc.aiteam.os.ui.NenTroi.canh(look.nen, troi, LocalDateTime.now().hour, look.skin.main.toArgb())
    }

    /** Độ đục của cảnh trời trên widget: thấp để hình nền điện thoại xuyên qua như kính. */
    const val DO_DUC = 0x9E

    private fun bo(
        rong: Int, cao: Int, goc: Float,
        veTren: (android.graphics.Canvas) -> Unit = {},
        veVao: (android.graphics.Canvas) -> Unit,
    ): android.graphics.Bitmap {
        val tho = android.graphics.Bitmap.createBitmap(rong, cao, android.graphics.Bitmap.Config.ARGB_8888)
        veVao(android.graphics.Canvas(tho))
        val ra = android.graphics.Bitmap.createBitmap(rong, cao, android.graphics.Bitmap.Config.ARGB_8888)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.BitmapShader(tho, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        p.alpha = DO_DUC
        val cv = android.graphics.Canvas(ra)
        cv.drawRoundRect(0f, 0f, rong.toFloat(), cao.toFloat(), goc, goc, p)
        // Viền, vệt sáng mép kính vẽ sau cùng, không bị làm mờ theo cảnh.
        veTren(cv)
        tho.recycle()
        return ra
    }

    fun nen(canh: com.drtamphuc.aiteam.os.ui.Canh, rong: Int, cao: Int, d: Float) = bo(rong, cao, 24f * d, veTren = { veMepKinh(it, rong.toFloat(), cao.toFloat(), d) }) {
        val ve = com.drtamphuc.aiteam.os.ui.NenTroi
        ve.veNen(it, rong.toFloat(), cao.toFloat(), canh, 0.4f, d, veMat = false)
        // Mưa, sao, lá vẽ đứng yên ngay trên nền.
        ve.veHat(it, rong.toFloat(), cao.toFloat(), canh.copy(set = false), 0.4f, d)
        if (!canh.phang) {
            val w = rong.toFloat()
            val h = cao.toFloat()
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, 0f, h, intArrayOf(0x76071831, 0xA3071426.toInt()), null, android.graphics.Shader.TileMode.CLAMP,
            )
            it.drawRect(0f, 0f, w, h, paint)
        }
    }

    /** Mép kính: vệt sáng chéo góc trên, viền trắng mảnh sáng trên tối dưới (giống kính lỏng). */
    private fun veMepKinh(cv: android.graphics.Canvas, w: Float, h: Float, d: Float) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val goc = 24f * d
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, w * 0.55f, h * 0.55f, intArrayOf(0x33FFFFFF, 0x0DFFFFFF, 0), floatArrayOf(0f, 0.45f, 1f), android.graphics.Shader.TileMode.CLAMP,
        )
        cv.drawRoundRect(0f, 0f, w, h, goc, goc, paint)
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = 1.2f * d
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, h, intArrayOf(0x99FFFFFF.toInt(), 0x33FFFFFF, 0x1FFFFFFF), floatArrayOf(0f, 0.5f, 1f), android.graphics.Shader.TileMode.CLAMP,
        )
        val n = paint.strokeWidth / 2f
        cv.drawRoundRect(n, n, w - n, h - n, goc - n, goc - n, paint)
    }

    /** Ảnh mặt trăng/mặt trời nhỏ cho ô riêng ở đầu widget; trời không có thì null. */
    fun mat(canh: com.drtamphuc.aiteam.os.ui.Canh, c: Context): android.graphics.Bitmap? {
        if (canh.phang || !(canh.trang || canh.matTroi)) return null
        val d = minOf(c.resources.displayMetrics.density, 2f)
        val co = (40 * d).toInt()
        val bm = android.graphics.Bitmap.createBitmap(co, co, android.graphics.Bitmap.Config.ARGB_8888)
        com.drtamphuc.aiteam.os.ui.NenTroi.veMat(android.graphics.Canvas(bm), co / 2f, co / 2f, canh, 0.4f, d, quang = co / 2f)
        return bm
    }

    /** Cỡ ảnh nền (điểm ảnh) và mật độ dùng để vẽ. */
    fun kichThuoc(c: Context, o: android.os.Bundle?, kieu: Int): Triple<Int, Int, Float> {
        val rongDp = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: if (kieu == OsWidget.KIEU_NHO) 160 else 320
        val caoDp = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: if (kieu == OsWidget.KIEU_LON) 360 else 160
        // Giới hạn điểm ảnh để widget không vượt bộ nhớ cho phép.
        val d = minOf(c.resources.displayMetrics.density, 2f)
        return Triple((rongDp.coerceIn(100, 420) * d).toInt(), (caoDp.coerceIn(100, 480) * d).toInt(), d)
    }

    /** Khoá nội dung cảnh (Canh so sánh theo đối tượng nên phải ghép từ các trường). */
    fun khoa(k: com.drtamphuc.aiteam.os.ui.Canh) = listOf(
        k.mau.contentToString(), k.dem, k.matTroi, k.trang, k.sao, k.may, k.mua, k.set, k.suong, k.tuyet, k.bui, k.cucQuang, k.la, k.song, k.phang, k.khoi.contentToString(),
    ).joinToString(",")

    fun ve(c: Context, v: RemoteViews, canh: com.drtamphuc.aiteam.os.ui.Canh, o: android.os.Bundle?, kieu: Int) {
        val (rong, cao, d) = kichThuoc(c, o, kieu)
        v.setImageViewBitmap(R.id.os_nen, nen(canh, rong, cao, d))
    }
}

/** Nguồn các dòng kéo cuộn cho widget: chỉ đọc bản đã gom sẵn (nhanh, không chờ mạng). */
class OsWidgetNotices : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    private class Factory(val c: Context) : RemoteViewsFactory {
        private var rows: List<WidgetRow> = emptyList()
        override fun onCreate() {}
        override fun onDestroy() {}
        override fun onDataSetChanged() { rows = OsWidget.cached(c)?.rows.orEmpty() }
        override fun getCount() = rows.size
        override fun getViewAt(position: Int): RemoteViews =
            rows.getOrNull(position)?.let { OsWidget.dongWidget(c, it) } ?: RemoteViews(c.packageName, R.layout.os_widget_item)
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
    }
}

/**
 * Chạm một dòng widget: tin mới → đánh dấu đã đọc (số đếm giảm ngay) rồi mở đúng chỗ trong PAOS;
 * nút × → xoá thông báo khỏi widget và Hộp thông báo, không mở app.
 */
class WidgetRowActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val c = applicationContext
        val khoa = intent.getStringExtra("khoa").orEmpty()
        val an = intent.getBooleanExtra("an", false)
        if (khoa.isNotBlank()) {
            val key = khoa.substringBefore('#')
            val sid = khoa.substringAfter('#', "").toLongOrNull()
            if (an) InboxStore.hide(c, listOf(key))
            if (key.startsWith("s:")) InboxStore.markSocialSeen(c, key)
            if (sid != null) CoroutineScope(Dispatchers.IO).launch { InboxStore.mark(c, if (an) "/api/notify/xoa" else "/api/notify/xem", listOf(sid)) }
            OsWidget.goDong(c, khoa)
            OsWidget.boQuaGioiHan(); OsWidget.lamMoiTatCa(c)
        }
        if (!an) intent.data?.let { u ->
            runCatching { startActivity(Intent(this, OsActivity::class.java).setAction(Intent.ACTION_VIEW).setData(u).putExtra("ngoai", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
}
