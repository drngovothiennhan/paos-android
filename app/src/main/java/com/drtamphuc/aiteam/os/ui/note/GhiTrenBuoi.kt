package com.drtamphuc.aiteam.os.ui.note

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.note.CAO
import com.drtamphuc.aiteam.os.note.CongCu
import com.drtamphuc.aiteam.os.note.GhiNet
import com.drtamphuc.aiteam.os.note.Hinh
import com.drtamphuc.aiteam.os.note.HopChu
import com.drtamphuc.aiteam.os.note.KhoAnh
import com.drtamphuc.aiteam.os.note.KhoGhi
import com.drtamphuc.aiteam.os.note.KhungNhin
import com.drtamphuc.aiteam.os.note.MauGiay
import com.drtamphuc.aiteam.os.note.Net
import com.drtamphuc.aiteam.os.note.SoGhi
import com.drtamphuc.aiteam.os.note.Trang
import com.drtamphuc.aiteam.os.note.VeTrang
import com.drtamphuc.aiteam.os.ui.ButVe
import com.drtamphuc.aiteam.os.ui.PdfDoc
import com.drtamphuc.aiteam.os.ui.Text
import com.drtamphuc.aiteam.os.ui.Vat
import com.drtamphuc.aiteam.os.util.loiViet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Phần ghi chú của một buổi học hay cuộc họp: cùng trình viết với app Ghi chú, đặt trên PDF hoặc giấy trắng của buổi. */
@Stable
class GhiBuoi internal constructor(c: Context, ten: String, internal val doc: PdfDoc?, private val batDau: Int) {
    val s = SoGhi(LessonStore.netBuoi(c, ten)); val kn = KhungNhin(); internal val kho = KhoAnh(doc?.let { d -> { i, w -> d.render(i, w) } }) { KhoGhi.anh(c, it) }
    private var daDen = false
    init { s.hang = KhoGhi::hang; KhoGhi.coMay(c).let { (co, dong) -> s.coChu = co; s.dongKe = dong }; if (!s.coTrang()) s.trang.clear(); if (s.trang.isEmpty()) s.trang.addAll(nap(c, ten, doc?.pages ?: 1, { doc?.cao(it) ?: CAO }, s::ma)); ThoiQuen.doc(c, s) }
    val trang get() = if (!daDen) batDau.coerceIn(0, s.trang.size - 1) else kn.trangGiua(s.trang)
    fun den(i: Int) { daDen = true; kn.denTrang(s.trang, i.coerceIn(s.trang.indices)) }
    internal fun veCho() { if (!daDen) den(batDau) }
    fun tomLuoc() = tomLuoc(s)
    companion object {
        /** Buổi mở lần đầu bằng trình mới: mang toàn bộ nét, chữ, hình đã ghi bằng trình cũ sang. */
        internal fun nap(c: Context, ten: String, so: Int, cao: (Int) -> Float, ma: () -> String): List<Trang> {
            val f = LessonStore.ghiChuPdf(c, ten); val cu = if (f.isFile) runCatching { GhiNet.tuBanCu(JSONObject(f.readText()), cao, ma) }.getOrDefault(emptyMap()) else emptyMap()
            // Giấy trắng chưa viết gì: dùng giấy của trình mới để đổi mẫu, thêm trang được.
            if (cu.isEmpty() && ten.contains("-giay-")) { val g = when (LessonStore.chu(c, "kieuGiay")) { "CHAM" -> MauGiay.CHAM; "TRON" -> MauGiay.TRON; else -> MauGiay.KE }; return listOf(Trang(ma(), giay = g, dong = KhoGhi.coMay(c).second)) }
            return List(so) { Trang(ma(), cu[it].orEmpty(), cao = cao(it), pdf = it) }
        }
        fun tomLuoc(c: Context, ten: String): String { val f = LessonStore.netBuoi(c, ten); KhoGhi.cho()
            if (f.isFile) return tomLuoc(SoGhi(f)); val s = SoGhi(null); val n = (LessonStore.ghiChuPdf(c, ten).takeIf { it.isFile } ?: return "").let { GhiNet.tuBanCu(JSONObject(it.readText()), { CAO }, s::ma) }
            s.trang.clear(); repeat((n.keys.maxOrNull() ?: -1) + 1) { s.trang += Trang(s.ma(), n[it].orEmpty()) }; return tomLuoc(s) }
        /** Bản chữ gửi AI để tóm tắt biết người học chú ý chỗ nào. */
        fun tomLuoc(s: SoGhi): String {
            val ds = s.trang.mapIndexedNotNull { i, t -> if (t.vat.isEmpty()) null else { val chu = (t.vat.filterIsInstance<HopChu>().map { it.chu } + listOfNotNull(s.chuNet[t.id])).filter { it.isNotBlank() }.joinToString("; "); val net = t.vat.count { it is Net }; val h = t.vat.filterIsInstance<Hinh>(); val anh = h.count { it.loai != "am" }; val am = h.size - anh
                "- Trang ${i + 1}: " + listOfNotNull(chu.ifBlank { null }, if (net > 0) "$net chỗ vẽ/đánh dấu" else null, if (anh > 0) "$anh hình" else null, if (am > 0) "$am đoạn âm thanh" else null).joinToString(" · ") } }
            return if (ds.isEmpty()) "" else "Ghi chú trên PDF:\n" + ds.joinToString("\n")
        }
    }
}
private fun SoGhi.coTrang() = tep?.isFile == true && trang.isNotEmpty()

@Composable
fun GhiTrenBuoi(g: GhiBuoi, modifier: Modifier, ten: String, hienThanh: Boolean = true, toiGiay: Float = -1f, tepNghe: String = "", nghe: ((Int) -> Unit)? = null) {
    val c = LocalContext.current; val sc = rememberCoroutineScope(); val s = g.s; var bao by remember { mutableStateOf<String?>(null) }; var menu by remember { mutableStateOf(false) }; var bang by remember { mutableStateOf("") }
    LaunchedEffect(g) { androidx.compose.runtime.snapshotFlow { g.kn.rong }.first { it > 0 }; g.veCho() }
    DisposableEffect(g) { onDispose { ThoiQuen.luu(c, s); s.luu() } }
    fun datAnh(t: String?) { if (t == null) { bao = "Không đọc được hình này."; return }; val b = KhoGhi.anh(c, t); val i = g.trang; val v = Hinh(s.ma(), 220f, 80f, 560f, if (b != null) 560f * b.height / b.width else 400f, t); s.them(i, v); s.cc = CongCu.CHON; s.boChon(); s.chon.add(v.id); s.trangChon = i }
    val anh = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) sc.launch { datAnh(withContext(Dispatchers.IO) { Vat.chepAnh(c, u) }) } }
    // Chụp thẳng vào ghi chú bằng ứng dụng máy ảnh của máy.
    val oChup = remember { java.io.File(java.io.File(c.cacheDir, "scan").apply { mkdirs() }, "ghi-chup.jpg") }; val uChup = remember { runCatching { androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", oChup) }.getOrNull() }
    val chupAnh = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok && uChup != null) sc.launch { datAnh(withContext(Dispatchers.IO) { Vat.chepAnh(c, uChup) }) } }
    fun moMayAnh() { if (uChup != null) runCatching { chupAnh.launch(uChup) }.onFailure { bao = "Không mở được máy ảnh." } }
    val am = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) sc.launch { withContext(Dispatchers.IO) { Vat.chepAm(c, u) }?.let { (t, n) -> s.them(g.trang, Hinh(s.ma(), 40f, 24f, 300f, 60f, t, "am", n)) } ?: run { bao = "Không đọc được tệp âm thanh này." } } }
    val xuat = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u: Uri? -> if (u != null) sc.launch { val ds = s.trang.toList(); bao = runCatching { withContext(Dispatchers.IO) { c.contentResolver.openOutputStream(u)!!.use { o -> KhoGhi.xuatPdf(ds, o, { i, w -> runBlocking { g.doc?.render(i, w) } }) { KhoGhi.anh(c, it) } } } }.fold({ "Đã lưu PDF có ghi chú ($it trang)." }, { "Chưa lưu được: ${it.loiViet()}" }) } }
    Column(modifier) {
        bao?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        SoanGhi(s, g.kn, g.kho, Modifier.weight(1f).fillMaxWidth(), hienThanh = hienThanh, toiGiay = toiGiay, tepNghe = tepNghe, moc = { n -> if (n.giay >= 0 && n.ghi == tepNghe) nghe?.invoke(n.giay.toInt()) }, phat = { Vat.phat(c, it.tep) }) {
            NutHinh(R.drawable.nt_trang, "Các trang") { bang = "trang" }
            Box { NutHinh(R.drawable.lu_plus, "Chèn, xuất") { menu = true }; DropdownMenu(menu, { menu = false }) {
                @Composable fun d(t: String, f: () -> Unit) = DropdownMenuItem({ Text(t) }, { menu = false; f() })
                d("Ảnh") { anh.launch("image/*") }; d("Chụp ảnh") { moMayAnh() }; d("Tệp âm thanh") { am.launch("audio/*") }; if (s.trang.any { it.pdf < 0 }) d("Mẫu giấy") { bang = "giay" }; d("Lưu PDF có ghi chú") { xuat.launch("$ten - ghi chu.pdf") }
            } }
        }
    }
    when (bang) { "trang" -> BangTrang(s, g.kn, g.kho, { i, w -> runBlocking { g.doc?.render(i, w) } }) { bang = "" }; "giay" -> BangGiay(s, g.kn, null) { bang = "" } }
}
