package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.drtamphuc.aiteam.NotifListener
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Một mục trong hộp thông báo chung: từ PAOS (máy chủ) hoặc từ app khác trên máy. */
data class InboxItem(val key: String, val from: String, val title: String, val text: String, val time: Long, val serverId: Long = 0, val seen: Boolean = false, val pkg: String = "", val url: String = "", val nkey: String = "")

enum class InboxFilter(val label: String) { ALL("Tất cả"), NEW("Mới"), PAOS("PAOS"), DEVICE("Ứng dụng") }

/** Lọc chung cho cả thông báo PAOS và app trên máy, giữ lại mục đang mở trong tab Mới. */
fun filterInbox(items: List<InboxItem>, filter: InboxFilter, openKey: String? = null): List<InboxItem> = when (filter) {
    InboxFilter.ALL -> items
    InboxFilter.NEW -> items.filter { !it.seen || it.key == openKey }
    InboxFilter.PAOS -> items.filter { it.from.equals("PAOS", ignoreCase = true) }
    InboxFilter.DEVICE -> items.filterNot { it.from.equals("PAOS", ignoreCase = true) }
}

/**
 * Đường dẫn của thông báo PAOS → nơi chứa nội dung trong app.
 * "/#/c/<mã>" = một cuộc Việc PAOS; "cong-duyet" = màn Duyệt; "/#/files" = Văn phòng. Còn lại: đọc ngay tại chỗ.
 */
object DichThongBao {
    data class Dich(val man: Screen, val viec: String? = null)
    /** Cuộc việc cần mở khi vào màn Việc PAOS (đặt trước khi chuyển màn, màn Việc PAOS đọc rồi xoá). */
    var moViec by mutableStateOf<String?>(null)

    fun dich(url: String?): Dich? {
        val u = url?.trim().orEmpty()
        if (u.isEmpty()) return null
        Regex("#/c/([A-Za-z0-9_-]+)").find(u)?.let { return Dich(Screen.TEAM, it.groupValues[1]) }
        if (u.contains("tro-ly=chao-sang")) return Dich(Screen.SANG)
        if (u.contains("tro-ly=tong-ket")) return Dich(Screen.KHEP)
        if (u.contains("cong-duyet") || u.contains("#/duyet")) return Dich(Screen.APPROVALS)
        if (u.contains("#/files")) return Dich(Screen.OFFICE)
        return null
    }

    /** Dạng aiteam://os/... để thông báo hệ thống và bóng chat mở đúng chỗ. */
    @JvmStatic fun uri(url: String?): String {
        val d = dich(url) ?: return "aiteam://os/inbox"
        return "aiteam://os/" + d.man.route + (d.viec?.let { "?c=$it" } ?: "")
    }

    /** Mở nơi chứa nội dung; false = thông báo không có nơi riêng (đọc ngay tại chỗ). */
    fun mo(url: String?): Boolean {
        val d = dich(url) ?: return false
        val go = OsNav.go ?: return false
        moViec = d.viec
        go(d.man)
        return true
    }
}

/**
 * Hộp thông báo: chạm để đọc → tự đánh dấu đã xem và ẩn khỏi danh sách "Mới".
 * Vuốt ngang hoặc bấm × để xoá; "Xoá hết" dọn sạch. Thông báo PAOS đồng bộ với bản online.
 */
object InboxStore {
    private fun prefs(c: Context) = c.getSharedPreferences("hop_thong_bao", Context.MODE_PRIVATE)
    // Đã ẩn trên máy này hoặc trên máy khác (bản lưu máy chủ).
    fun hidden(c: Context): Set<String> = (prefs(c).getStringSet("an", emptySet()) ?: emptySet()) + com.drtamphuc.aiteam.os.data.PrefSync.hiddenNotices(c)
    /**
     * Dấu nội dung của tin MXH (app + tiêu đề + nội dung). Facebook, Zalo hay đăng lại cùng một thông báo với giờ mới,
     * nên khoá theo giờ đổi liên tục: xoá (×) hay đã xem phải nhớ theo dấu này thì tin mới không hiện lại.
     */
    fun dau(pkg: String, title: String, text: String) = "c:" + "$pkg|$title|$text".hashCode()
    private fun dauCua(c: Context, keys: Collection<String>): List<String> {
        val s = keys.filter { it.startsWith("s:") }.toSet()
        if (s.isEmpty()) return emptyList()
        return runCatching { social(c, loc = false).filter { it.key in s }.map { dau(it.pkg, it.title, it.text) } }.getOrDefault(emptyList())
    }

    fun hide(c: Context, keys: Collection<String>) {
        val next = ((prefs(c).getStringSet("an", emptySet()) ?: emptySet()) + keys + dauCua(c, keys)).toList().takeLast(600).toSet()
        prefs(c).edit().putStringSet("an", next).apply()
        com.drtamphuc.aiteam.FloatingBubbleService.daXemThongBao(keys.size)
        com.drtamphuc.aiteam.os.data.PrefSync.hideNotices(c, keys); runCatching { com.drtamphuc.aiteam.os.widget.OsWidget.boQuaGioiHan(); com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(c) }
    }

    // Tin MXH đã đọc trên máy này HOẶC trên thiết bị khác (đồng bộ qua PrefSync máy chủ).
    private fun daXemMxh(c: Context): Set<String> =
        (prefs(c).getStringSet("da_xem_mxh", emptySet()) ?: emptySet()) + com.drtamphuc.aiteam.os.data.PrefSync.seenNotices(c)
    fun markSocialSeen(c: Context, key: String) = markSocialSeen(c, listOf(key))
    fun markSocialSeen(c: Context, keys: List<String>) {
        val moi = keys.toSet() - daXemMxh(c)
        if (moi.isEmpty()) return
        com.drtamphuc.aiteam.FloatingBubbleService.daXemThongBao(moi.size)
        val extra = keys + dauCua(c, keys)
        val next = (daXemMxh(c) + extra).toList().takeLast(800).toSet()
        prefs(c).edit().putStringSet("da_xem_mxh", next).apply()
        com.drtamphuc.aiteam.os.data.PrefSync.markSeenNotices(c, extra)
        runCatching { com.drtamphuc.aiteam.os.widget.OsWidget.boQuaGioiHan(); com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(c) }
    }

    /** Mốc tin mới nhất đã hiện ở màn Thông báo: widget chỉ đếm tin đến sau mốc này. */
    fun mocDaXem(c: Context): Long = prefs(c).getLong("moc_da_xem", 0L)
    fun daXemDanhSach(c: Context, ds: List<InboxItem>) {
        val moiNhat = ds.maxOfOrNull { it.time } ?: return
        if (moiNhat <= mocDaXem(c)) return
        prefs(c).edit().putLong("moc_da_xem", moiNhat).apply()
        runCatching { com.drtamphuc.aiteam.os.widget.OsWidget.boQuaGioiHan(); com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(c) }
    }

    /** Tin MXH trên máy. loc = true: bỏ hẳn tin đã xoá (×), khử trùng theo dấu nội dung và coi tin đã xem là đã xem. */
    fun social(c: Context, loc: Boolean = true): List<InboxItem> {
        val seen = daXemMxh(c)
        val an = if (loc) hidden(c) else emptySet()
        val daThayDau = HashSet<String>()
        return NotifListener.cachedSocialList(c).mapNotNull {
            val ts = it.optLong("ts", 0L)
            val key = "s:$ts:${it.optString("title").hashCode()}"
            val pkg = it.optString("pkg"); val title = it.optString("title"); val text = it.optString("text")
            val d = dau(pkg, title, text)
            if (loc && (key in an || d in an)) return@mapNotNull null
            if (loc && !daThayDau.add(d)) return@mapNotNull null
            InboxItem(key, it.optString("app").ifBlank { it.optString("platform") }, title, text, ts, 0, key in seen || (loc && d in seen), pkg, nkey = it.optString("key"))
        }
    }

    suspend fun server(c: Context): List<InboxItem> = withContext(Dispatchers.IO) {
        val j = Api(c.applicationContext).getObject("/api/notify/feed?after=0&all=1")
        val arr = j.optJSONArray("items") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.filterNot { com.drtamphuc.aiteam.os.data.TrangThaiViec.tinNoiBo(it.optString("title")) }.reversed().map {
            InboxItem("p:${it.optLong("id")}", "PAOS", com.drtamphuc.aiteam.os.ngay.LichTrung.lamSach(it.optString("title")), com.drtamphuc.aiteam.os.ngay.LichTrung.lamSach(it.optString("body")), it.optLong("t"), it.optLong("id"), it.has("xem"), url = it.optString("url"))
        }
    }

    suspend fun mark(c: Context, path: String, ids: List<Long>, all: Boolean = false) = withContext(Dispatchers.IO) {
        runCatching { Api(c.applicationContext).post(path, JSONObject().put("ids", JSONArray(ids)).put("all", all)) }
        ids.forEach { NotificationManagerCompat.from(c).cancel((it and 0x7fffffff).toInt()) }
        runCatching { com.drtamphuc.aiteam.os.widget.OsWidget.boQuaGioiHan(); com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(c) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun InboxScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hidden by remember { mutableStateOf(InboxStore.hidden(context)) }
    var paos by remember { mutableStateOf(emptyList<InboxItem>()) }
    var social by remember { mutableStateOf(InboxStore.social(context)) }
    var open by remember { mutableStateOf<String?>(null) }
    var offline by remember { mutableStateOf(false) }
    var moPhu by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(InboxFilter.ALL) }
    var xacNhanXoaHet by remember { mutableStateOf(false) }
    val listening = remember { NotifListener.isOn() }
    val chu = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var resumeTick by remember { mutableStateOf(0) }
    androidx.compose.runtime.DisposableEffect(chu) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++
        }
        chu.lifecycle.addObserver(obs)
        onDispose { chu.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumeTick) {
        while (true) {
            withContext(Dispatchers.IO) { com.drtamphuc.aiteam.os.data.PrefSync.pullSync(context) }
            hidden = InboxStore.hidden(context)
            runCatching { InboxStore.server(context) }.onSuccess { list ->
                paos = list; offline = false
                // Tự gỡ thông báo cũ trên thanh trạng thái nếu thiết bị kia đã đọc/duyệt xong.
                val nm = NotificationManagerCompat.from(context)
                list.filter { it.seen && it.serverId > 0 }.forEach { runCatching { nm.cancel((it.serverId and 0x7fffffff).toInt()) } }
            }.onFailure { offline = true }
            social = InboxStore.social(context)
            // Chỉ tính là đã xem khi màn này đang ở trước mặt người dùng.
            if (chu.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                InboxStore.daXemDanhSach(context, paos + social)
                com.drtamphuc.aiteam.FloatingBubbleService.daXemThongBao(-1)
            }
            delay(8_000)
        }
    }
    // Bỏ một thẻ thì cất đi trước, vài giây sau mới bỏ thật, để lỡ tay còn lấy lại được.
    var choBo by remember { mutableStateOf(emptyList<InboxItem>()) }
    val thanhBao = remember { androidx.compose.material3.SnackbarHostState() }
    fun remove(item: InboxItem) {
        InboxStore.hide(context, listOf(item.key)); hidden = InboxStore.hidden(context)
        if (item.nkey.isNotBlank()) NotifListener.xoaTrenMay(item.nkey)
        if (item.serverId > 0) kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { InboxStore.mark(context, "/api/notify/xoa", listOf(item.serverId)) }
    }
    fun boThat() { val ds = choBo; choBo = emptyList(); ds.forEach { remove(it) } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { boThat() } }
    fun boTam(ds: List<InboxItem>) {
        if (ds.isEmpty()) return
        boThat(); choBo = ds
        scope.launch {
            thanhBao.currentSnackbarData?.dismiss()
            val kq = thanhBao.showSnackbar(if (ds.size == 1) "Đã bỏ: ${ds[0].title.take(36)}" else "Đã bỏ ${ds.size} thông báo", "Hoàn tác", duration = androidx.compose.material3.SnackbarDuration.Short)
            if (choBo === ds) { if (kq == androidx.compose.material3.SnackbarResult.ActionPerformed) choBo = emptyList() else boThat() }
        }
    }
    fun docHet(ds: List<InboxItem>) {
        val moi = ds.filter { !it.seen }
        moi.filter { it.key.startsWith("s:") }.map { it.key }.takeIf { it.isNotEmpty() }?.let { InboxStore.markSocialSeen(context, it); social = InboxStore.social(context) }
        val ma = moi.map { it.serverId }.filter { it > 0 }
        paos = paos.map { if (it.serverId in ma) it.copy(seen = true) else it }
        if (ma.isNotEmpty()) scope.launch { InboxStore.mark(context, "/api/notify/xem", ma) }
    }
    fun read(item: InboxItem) {
        if (item.key.startsWith("s:")) {
            // Tin Zalo/Facebook/Messenger: đánh dấu đã xem, gỡ khỏi thanh trạng thái, rồi mở đúng app gốc để đọc.
            InboxStore.markSocialSeen(context, item.key)
            if (item.nkey.isNotBlank()) NotifListener.xoaTrenMay(item.nkey)
            social = InboxStore.social(context)
            val launch = if (item.pkg.isNotBlank()) context.packageManager.getLaunchIntentForPackage(item.pkg) else null
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return
            }
        }
        if (item.serverId > 0 && !item.seen) {
            paos = paos.map { if (it.key == item.key) it.copy(seen = true) else it }
            scope.launch { InboxStore.mark(context, "/api/notify/xem", listOf(item.serverId)) }
        }
        // Thông báo có nơi chứa nội dung (Việc PAOS, Duyệt, Văn phòng): mở thẳng chỗ đó. Còn lại: mở rộng đọc tại chỗ.
        if (DichThongBao.mo(item.url)) return
        open = if (open == item.key) null else item.key
    }
    val all = com.drtamphuc.aiteam.os.ThongBaoDedup.locTrungDanhSach((paos + social).filter { it.key !in hidden && choBo.none { b -> b.key == it.key } })
    val selected = filterInbox(all, filter, open)
    val trongSo = remember(resumeTick) { com.drtamphuc.aiteam.os.ngay.ThoiQuen.trongSoNguon(com.drtamphuc.aiteam.os.ngay.ThoiQuen.duLieu(context)) }
    val theoKhoa = selected.associateBy { it.key }
    val GT = com.drtamphuc.aiteam.os.ngay.GomTin
    val nhom = GT.gom(selected.map { com.drtamphuc.aiteam.os.ngay.GomTin.Tin(it.key, it.from, it.title, it.text, it.time, it.seen) }, trongSo)
    val kho = remember { com.drtamphuc.aiteam.os.data.Repository(context.applicationContext) }
    fun boNhom(ds: List<com.drtamphuc.aiteam.os.ngay.GomTin.Nhom>) = ds.flatMap { it.tin }.mapNotNull { theoKhoa[it.khoa] }.let { boTam(it) }

    if (xacNhanXoaHet) {
        InboxClearConfirm(
            count = all.size,
            onDismiss = { xacNhanXoaHet = false },
            onConfirm = {
                xacNhanXoaHet = false
                InboxStore.hide(context, all.map { it.key }); hidden = InboxStore.hidden(context)
                NotifListener.markAllSocialRead(context)
                scope.launch { InboxStore.mark(context, "/api/notify/xoa", emptyList(), all = true) }
                NotificationManagerCompat.from(context).cancelAll()
            },
        )
    }
    var gomDocQuyen by remember { mutableStateOf(NotifListener.gomDocQuyen(context)) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Page("Thông báo") {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(GT.tom(nhom), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (all.any { !it.seen }) TextButton(onClick = { docHet(all) }) { Text("Đọc hết") }
                if (all.isNotEmpty()) TextButton(onClick = { xacNhanXoaHet = true }) { Text("Xoá hết") }
            }
        }
        item {
            if (all.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(InboxFilter.ALL, InboxFilter.NEW, InboxFilter.DEVICE, InboxFilter.PAOS).filter { it != InboxFilter.NEW || filter == it || all.any { t -> !t.seen } }.forEach { f ->
                    val count = when (f) {
                        InboxFilter.ALL -> all.size
                        InboxFilter.NEW -> all.count { !it.seen }
                        InboxFilter.PAOS -> all.count { it.from.equals("PAOS", ignoreCase = true) }
                        InboxFilter.DEVICE -> all.count { !it.from.equals("PAOS", ignoreCase = true) }
                    }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label} · $count", maxLines = 1) },
                    )
                }
            }
        }
        if (offline) item { Text(if (com.drtamphuc.aiteam.os.Edition.chuan(context)) "Thông báo được đọc và giữ trên máy này." else "Đang ngoại tuyến: chỉ hiện thông báo trên máy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        com.drtamphuc.aiteam.os.ngay.GomTin.Muc.entries.forEach { m ->
            val ds = nhom.filter { it.muc == m }
            if (ds.isEmpty()) return@forEach
            val phu = m == com.drtamphuc.aiteam.os.ngay.GomTin.Muc.PHU
            item(key = "muc-" + m.name) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (m == com.drtamphuc.aiteam.os.ngay.GomTin.Muc.THUONG && ds.none { it.moi > 0 }) "Đã xem" else m.ten} · ${ds.sumOf { it.moi }.takeIf { it > 0 } ?: ds.size}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (phu) {
                        TextButton({ moPhu = !moPhu }) { Text(if (moPhu) "Thu lại" else "Xem") }
                        TextButton({ boNhom(ds) }) { Text("Bỏ hết") }
                    }
                }
            }
            if (!phu || moPhu) items(ds, key = { it.khoa }) { n ->
                theoKhoa[n.dau.khoa]?.let { dau -> VuotBo({ boNhom(listOf(n)) }) { TheGom(dau, n, open == dau.key, kho, { n.tin.drop(1).mapNotNull { theoKhoa[it.khoa] }.filter { it.key.startsWith("s:") }.forEach { InboxStore.markSocialSeen(context, it.key) }; read(dau) }, { boNhom(listOf(n)) }) } }
            }
        }
        if (!com.drtamphuc.aiteam.os.Edition.congKhai(context)) item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Chỉ để PAOS báo", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "PAOS gom thông báo của các app rồi báo một lần cho đỡ rối. Cuộc gọi và báo thức vẫn như cũ.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = gomDocQuyen, modifier = Modifier.nhan("Gom thông báo vào PAOS"),
                        onCheckedChange = {
                            gomDocQuyen = it
                            NotifListener.datGomDocQuyen(context, it)
                        },
                    )
                }
            }
        }
        if (!listening && !com.drtamphuc.aiteam.os.Edition.congKhai(context)) item {
            Panel {
                Text("Muốn gom cả tin Zalo, Facebook, Messenger vào đây?", style = MaterialTheme.typography.titleSmall)
                Text("Cho PAOS quyền đọc thông báo. Tin chỉ nằm trên máy này.", style = MaterialTheme.typography.bodyMedium)
                Button({ context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Cho phép đọc thông báo") }
            }
        }
    }
    androidx.compose.material3.SnackbarHost(thanhBao, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

/** Vuốt ngang để bỏ, như hộp thư. Luôn trả thẻ về chỗ cũ: việc ẩn do danh sách lo, nên hoàn tác xong thẻ hiện lại bình thường. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun VuotBo(bo: () -> Unit, noiDung: @Composable () -> Unit) {
    val goi by androidx.compose.runtime.rememberUpdatedState(bo)
    val tt = androidx.compose.material3.rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v != androidx.compose.material3.SwipeToDismissBoxValue.Settled) goi()
        false
    })
    androidx.compose.material3.SwipeToDismissBox(state = tt, backgroundContent = {
        if (tt.dismissDirection != androidx.compose.material3.SwipeToDismissBoxValue.Settled) androidx.compose.material3.Surface(Modifier.fillMaxSize(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (tt.dismissDirection == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd) Arrangement.Start else Arrangement.End) { Text("Bỏ", style = MaterialTheme.typography.labelLarge) }
        }
    }) { noiDung() }
}

@Composable
internal fun InboxClearConfirm(count: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xoá toàn bộ thông báo?") },
        text = { Text("Sẽ ẩn $count thông báo từ PAOS và ứng dụng khác trên thiết bị này, đồng thời yêu cầu xoá tất cả thông báo PAOS trên máy chủ, kể cả mục chưa hiện ở đây. Không thể hoàn tác.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Xoá tất cả") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}

/** Một người, một nhóm chat là một thẻ: đọc vài tin mới nhất, trả lời hoặc ghi thành việc ngay tại đây. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TheGom(item: InboxItem, n: com.drtamphuc.aiteam.os.ngay.GomTin.Nhom, expanded: Boolean, kho: com.drtamphuc.aiteam.os.data.Repository, onOpen: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tra by remember(item.key) { mutableStateOf<String?>(null) }
    var bao by remember(item.key) { mutableStateOf("") }
    val viec = remember(item.key) { n.tin.take(5).firstNotNullOfOrNull { com.drtamphuc.aiteam.os.ngay.NhoNhanh.viec(it.chu).firstOrNull() } }
    val coTra = item.nkey.isNotBlank() && NotifListener.coTraLoi(item.nkey)
    val moi = n.moi > 0
    Panel(onClick = onOpen) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    (if (moi) "● " else "") + item.from + (if (item.time > 0) " · " + ago(item.time) else "") + (if (n.tin.size > 1) " · ${n.tin.size} tin" else ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (moi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (moi) FontWeight.Bold else FontWeight.Normal,
                    maxLines = if (expanded) 4 else 2, overflow = TextOverflow.Ellipsis)
                n.tin.map { it.chu.trim() }.filter { it.isNotBlank() }.distinct().take(3).reversed().forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) 30 else 2, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onRemove, Modifier.size(36.dp)) { Lu(R.drawable.lu_x, Modifier.size(18.dp), label = "Xoá thông báo") }
        }
        if (bao.isNotBlank()) Text(bao, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        else if (tra != null) {
            androidx.compose.material3.OutlinedTextField(tra.orEmpty(), { tra = it }, Modifier.fillMaxWidth(), label = { Text("Trả lời ${item.title.take(28)}") }, maxLines = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ bao = if (NotifListener.traLoi(context, item.nkey, tra.orEmpty())) "Đã gửi trả lời." else "Chưa gửi được, chạm thẻ để mở ứng dụng và trả lời ở đó." }, enabled = !tra.isNullOrBlank()) { Text("Gửi") }
                TextButton({ tra = null }) { Text("Thôi") }
            }
        } else if (coTra || viec != null) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (coTra) TextButton({ tra = "" }) { Text("Trả lời") }
            viec?.let { v ->
                TextButton({ scope.launch { bao = if (kho.addTaskFromMail(v.ten, v.han)) "Đã thêm việc, em sẽ nhắc ${com.drtamphuc.aiteam.os.ngay.NhoNhanh.ngayDoc(v.han)}." else "Việc này đã có trong sổ." } }) {
                    Text("Nhắc việc này " + com.drtamphuc.aiteam.os.ngay.NhoNhanh.ngayDoc(v.han), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** "5 phút trước", "2 giờ trước", "hôm qua"… */
private fun cungNgay(a: Long, b: Long) = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).let { it.format(java.util.Date(a)) == it.format(java.util.Date(b)) }
fun ago(t: Long, now: Long = System.currentTimeMillis()): String {
    val m = ((now - t) / 60_000).coerceAtLeast(0)
    return when {
        m < 1 -> "vừa xong"
        m < 60 -> "$m phút trước"
        cungNgay(t, now) -> "${m / 60} giờ trước"
        cungNgay(t, now - 86_400_000L) -> "hôm qua " + java.text.SimpleDateFormat("HH:mm", java.util.Locale("vi")).format(java.util.Date(t))
        else -> java.text.SimpleDateFormat("dd/MM", java.util.Locale("vi")).format(java.util.Date(t))
    }
}
