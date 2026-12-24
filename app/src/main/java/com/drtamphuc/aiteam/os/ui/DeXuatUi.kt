package com.drtamphuc.aiteam.os.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.Screen
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.hoc.MachHoc
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.VaoLop
import com.drtamphuc.aiteam.os.lesson.TheOn
import com.drtamphuc.aiteam.os.ngay.DeXuat
import com.drtamphuc.aiteam.os.ngay.GoiYViec
import com.drtamphuc.aiteam.os.ngay.LichTrung
import com.drtamphuc.aiteam.os.ngay.NhatKy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Các buổi đã học (bài tự ghi và biên bản), tự mới lại khi ghi chú đổi. */
@Composable
internal fun rememberMachHoc(): List<MachHoc.BuoiDaHoc> {
    val context = LocalContext.current
    val ghiChu by remember { OsDb.get(context).dao().notes() }.collectAsState(emptyList())
    val ds by produceState(emptyList<MachHoc.BuoiDaHoc>(), ghiChu, HocState.tick) { value = withContext(Dispatchers.IO) { MachHoc.tai(context) } }
    return ds
}

/** Mở đúng bài: biên bản mở thẳng trong Ghi chú, bài tự ghi mở ở Buổi học. */
internal fun moBai(b: MachHoc.BuoiDaHoc, go: (Screen) -> Unit) {
    if (b.noteId != null) { Handoff.moGhiChu = b.noteId; go(Screen.NOTES) } else go(Screen.LESSON)
}

private fun khoaGiao(token: String) = "giao:$token"

internal suspend fun themViecGiao(c: android.content.Context, repo: Repository, b: MachHoc.BuoiDaHoc): NhatKy.Muc {
    val han = LocalDate.now().plusDays(3).toString()
    val ids = MachHoc.viecGiao(b.md).map { repo.addTask(it, han) }
    GoiYViec.danhDau(c, khoaGiao(b.token))
    return NhatKy.ghi(c, "Thêm ${ids.size} việc được giao từ buổi ${b.ten}", ids.map { NhatKy.Lui("viec-them", it) })
}

/** Việc được giao trong một buổi; thêm một chạm, thêm rồi thì không mời lại. */
@Composable
internal fun TheViecGiao(b: MachHoc.BuoiDaHoc, repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viec = remember(b) { MachHoc.viecGiao(b.md) }
    var xong by remember(b.token) { mutableStateOf(khoaGiao(b.token) in GoiYViec.daXu(context)) }
    if (viec.isEmpty() || xong) return
    Panel {
        Text("Được giao trong buổi ${b.ten}", style = MaterialTheme.typography.titleSmall)
        viec.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ xong = true; scope.launch { themViecGiao(context, repository, b) } }) { Text("Thêm vào sổ việc") }
            TextButton({ xong = true; GoiYViec.danhDau(context, khoaGiao(b.token)) }) { Text("Không cần") }
        }
    }
}

/** Một đề xuất tại một thời điểm: việc sẽ làm, vì sao, và ba nút. Không có gì đáng nói thì không hiện. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TheDeXuat(repository: Repository, viec: List<Task>, the: List<BrainCard>, phanHoi: (String, String) -> Unit, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mach = rememberMachHoc()
    var lan by remember { mutableIntStateOf(0) }
    val luc by produceState(LocalDateTime.now()) { while (true) { delay(60_000); value = LocalDateTime.now() } }
    var vua by remember { mutableStateOf<Pair<String, suspend () -> Unit>?>(null) }
    LaunchedEffect(vua) { if (vua != null) { delay(12_000); vua = null } }
    val goi by produceState<List<DeXuat.UngVien>>(emptyList(), viec, the, mach, luc, lan, HocState.tick) {
        value = withContext(Dispatchers.IO) { runCatching {
            val nay = luc.toLocalDate()
            val daXu = GoiYViec.daXu(context)
            val tin = GoiYViec.goiY(InboxStore.social(context).map { GoiYViec.Tin(it.key, if (it.pkg == "com.google.android.gm") "Gmail" else it.from, it.title, it.text, it.time) }, daXu, toiDa = 3)
            DeXuat.ungVien(viec, NhipHoc.tai(context), mach.filter { it.ngay == nay }, daXu.filter { it.startsWith("giao:") }.map { it.removePrefix("giao:") }.toSet(),
                MachHoc.the(mach).count { TheOn.denHan(context, it.first, it.second, nay) }, tin, the.map { DeXuat.The(it.id, it.kind, it.title, it.body) }, luc) { b ->
                b.link.isNotBlank() || VaoLop.link(context, b.mon).isNotBlank()
            } + listOfNotNull(runCatching { android.os.StatFs(context.filesDir.path).let { DeXuat.donMay(it.availableBytes, it.totalBytes, nay) } }.getOrNull())
        }.getOrDefault(emptyList()) }
    }
    val u = remember(goi, lan) { DeXuat.chon(goi, DeXuat.loaiTat(context), DeXuat.hoan(context), System.currentTimeMillis()) }
    if (u == null && vua == null) return

    fun lam(u: DeXuat.UngVien) {
        val bayGio = System.currentTimeMillis()
        // Đã làm thì thôi mời trong ngày; loại chỉ mở màn thì hiện lại sau nếu còn việc.
        DeXuat.deSau(context, u.khoa, bayGio + if (u.loai == "on-the") DeXuat.HOAN_MS else 20 * 3600_000L)
        when {
            u.loai == "lien-ket" -> if (!VaoLop.mo(context, u.ds.first())) go(Screen.HIU)
            u.loai == "viec-giao" -> mach.firstOrNull { it.token == u.ds.first() }?.let { b -> scope.launch {
                val m = themViecGiao(context, repository, b); vua = m.chu to { NhatKy.hoanTac(context, repository, m) }; lan++
            } }
            u.loai == "don-may" -> runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
            u.loai == "on-the" -> go(if (luc.hour >= 18) Screen.KHEP else Screen.SANG)
            u.loai == "viec-qua-han" -> scope.launch {
                val mai = luc.toLocalDate()
                val lui = viec.filter { it.id in u.ds }.map { t -> repository.doiHan(t, com.drtamphuc.aiteam.os.ngay.Ngay.doiMai(t.due, mai)); NhatKy.Lui("viec-han", t.id, t.due) }
                if (!Edition.chuan(context)) SyncWorker.soon(context)
                val m = NhatKy.ghi(context, "Dời ${lui.size} việc quá hạn sang mai", lui)
                vua = m.chu to { NhatKy.hoanTac(context, repository, m) }; lan++
            }
            u.loai == "tin" -> scope.launch {
                goiYTheo(context, u.ds.first())?.let { g ->
                    val id = repository.addTask(g.tieuDe, g.han); GoiYViec.danhDau(context, g.key)
                    val m = NhatKy.ghi(context, "Thêm việc: ${g.tieuDe}", listOf(NhatKy.Lui("viec-them", id)))
                    vua = m.chu to { NhatKy.hoanTac(context, repository, m) }
                }
                lan++
            }
            u.loai == "viec-mai" -> viec.firstOrNull { it.id == u.ds.first() }?.let { t -> Handoff.text = cauLamViec(t.title, t.due, ""); Handoff.tuGui = true; go(Screen.ASSISTANT) }
            else -> the.firstOrNull { it.id == u.ds.first() }?.let { c -> if (c.giao != null) { Handoff.text = c.giao; go(Screen.ASSISTANT) } else phanHoi(c.id, "xong") }
        }
        lan++
    }

    Panel {
        val v = vua
        if (v != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Xong. ${v.first}.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton({ vua = null; scope.launch { v.second(); lan++ } }) { Text("Hoàn tác") }
        } else if (u != null) {
            Text("PAOS đề xuất", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(u.chu, style = MaterialTheme.typography.titleMedium)
            Text(u.lyDo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ lam(u) }) { Text("Làm") }
                OutlinedButton({
                    DeXuat.deSau(context, u.khoa, System.currentTimeMillis() + DeXuat.HOAN_MS)
                    if (u.loai.startsWith("nao-")) phanHoi(u.ds.first(), "sau")
                    lan++
                }) { Text("Để sau") }
                TextButton({
                    DeXuat.datTat(context, u.loai, true)
                    vua = "Thôi nhắc loại “${DeXuat.tenLoai(u.loai)}”" to { DeXuat.datTat(context, u.loai, false) }
                    lan++
                }) { Text("Đừng nhắc loại này") }
            }
        }
    }
}

private suspend fun goiYTheo(c: android.content.Context, key: String): GoiYViec.GoiY? = withContext(Dispatchers.IO) {
    GoiYViec.goiY(InboxStore.social(c).map { GoiYViec.Tin(it.key, if (it.pkg == "com.google.android.gm") "Gmail" else it.from, it.title, it.text, it.time) }, GoiYViec.daXu(c), toiDa = 12).firstOrNull { it.key == key }
}

private data class ViecMayChu(val gio: Long, val ten: String)

/** Mọi việc PAOS đã tự làm trong ngày, trả lại được từng việc; và chỗ bật lại các loại nhắc đã tắt. */
@Composable
fun NhatKyScreen(repository: Repository, go: (Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val z = ZoneId.systemDefault()
    fun gio(t: Long) = Instant.ofEpochMilli(t).atZone(z).let { "%02d:%02d".format(it.hour, it.minute) }
    var ds by remember { mutableStateOf(NhatKy.homNay(context)) }
    val tat = remember { DeXuat.loaiTat(context) }
    val mayChu by produceState<List<ViecMayChu>?>(null) {
        if (Edition.chuan(context) || !com.drtamphuc.aiteam.WidgetApiClient.canCall(context)) return@produceState
        value = withContext(Dispatchers.IO) { runCatching {
            val a = Api(context).getArray("/api/jobs?lite=1"); val nay = LocalDate.now()
            (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("status") == "done" }.map {
                val t = it.optLong("finishedAt").takeIf { x -> x > 0 } ?: it.optLong("createdAt")
                ViecMayChu(t, com.drtamphuc.aiteam.os.brain.ViecNhe.rutGon(LichTrung.tenViec(it.optString("command")), 80))
            }.filter { it.ten.isNotBlank() && !it.ten.startsWith("Nhắc việc") && Instant.ofEpochMilli(it.gio).atZone(z).toLocalDate() == nay }.sortedByDescending { it.gio }.take(20)
        }.getOrDefault(emptyList()) }
    }
    Page("PAOS đã làm gì hôm nay") {
        if (ds.isEmpty() && mayChu.isNullOrEmpty()) item("trong") { Panel { Text("Hôm nay PAOS chưa tự làm việc nào.", style = MaterialTheme.typography.bodyMedium) } }
        if (ds.isNotEmpty()) {
            item("dau-may") { Text("Trên máy này", style = MaterialTheme.typography.titleMedium) }
            ds.forEach { m -> item(m.id) {
                Panel {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(m.chu, style = MaterialTheme.typography.bodyMedium)
                            Text(gio(m.luc) + if (m.daLui) " · đã hoàn tác" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (m.lui.isNotEmpty() && !m.daLui) TextButton({ scope.launch {
                            if (!NhatKy.hoanTac(context, repository, m)) android.widget.Toast.makeText(context, "Mục này đã được xoá hoặc sửa ở nơi khác", android.widget.Toast.LENGTH_SHORT).show()
                            else if (!Edition.chuan(context)) SyncWorker.soon(context)
                            ds = NhatKy.homNay(context)
                        } }) { Text("Hoàn tác") }
                    }
                }
            } }
        }
        mayChu?.takeIf { it.isNotEmpty() }?.let { l -> item("may-chu") {
            Panel(onClick = { go(Screen.TEAM) }) {
                Text("AI Team đã xong ${l.size} việc", style = MaterialTheme.typography.titleSmall)
                l.forEach { Text("${gio(it.gio)}  ${it.ten}", style = MaterialTheme.typography.bodyMedium) }
                Text("Chạm để mở từng việc.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } }
        if (tat.isNotEmpty()) item("tat") {
            Text("Em đang thôi nhắc: ${tat.sorted().joinToString(", ") { DeXuat.tenLoai(it).lowercase() }}. Muốn nhắc lại thì nói \"nhắc lại ${DeXuat.tenLoai(tat.sorted().first()).lowercase()}\".",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
