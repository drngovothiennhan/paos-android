package com.drtamphuc.aiteam.os.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.util.DocTaiLieu
import com.drtamphuc.aiteam.os.util.loiViet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val CHU = setOf("txt", "md", "srt", "csv", "json")
internal fun duoi(ten: String) = ten.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
/** Loại tệp xem được ngay trong PAOS. */
internal fun xemDuoc(ten: String) = DinhKem.laAnh(ten) || duoi(ten).let { it == "pdf" || it in CHU || it in DocTaiLieu.DUOI }

private sealed interface NoiDung {
    class Khoi(val ds: List<DocTaiLieu.Khoi>) : NoiDung
    class Pdf(val doc: PdfDoc) : NoiDung
    class Anh(val anh: Bitmap) : NoiDung
    class Chu(val chu: String, val md: Boolean) : NoiDung
}

/** Chạm tên tệp là xem ngay: Word, Excel, PowerPoint, PDF, chữ. Sửa, Chia sẻ, mở app khác nằm ngay trong màn xem. */
@Composable
internal fun XemTep(api: Api, duong: String, onDong: () -> Unit) {
    if (DinhKem.laAnh(duong)) { XemAnh(api, duong, onDong); return }
    val context = LocalContext.current
    var lan by remember { mutableIntStateOf(0) }
    var loi by remember(lan) { mutableStateOf<String?>(null) }
    var tep by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(duong, lan) { runCatching { tepCuocVeMay(context, api, duong, choBanCu = true) }.onSuccess { tep = it }.onFailure { loi = it.loiViet("Chưa tải được tệp") } }
    XemTepCoSan(duong.substringAfterLast('/'), tep, loi, { lan++ }, onDong)
}

/** Xem tệp theo địa chỉ trên máy chủ (màn Thư mục): tải về bộ nhớ tạm rồi mở cùng một khung xem như trong chat. */
@Composable
internal fun XemTepUrl(api: Api, ten: String, url: String, onDong: () -> Unit) {
    val context = LocalContext.current
    var lan by remember { mutableIntStateOf(0) }
    var loi by remember(lan) { mutableStateOf<String?>(null) }
    var tep by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(url, lan) {
        runCatching {
            withContext(Dispatchers.IO) {
                val thu = File(File(context.cacheDir, "tep-cuoc"), Integer.toHexString(url.hashCode())).apply { mkdirs() }
                val f = File(thu, ten.replace(Regex("[\\\\/:*?\"<>|]"), "_"))
                runCatching { f.writeBytes(api.getBytes(url)) }.onFailure { if (f.length() == 0L) throw it }
                f
            }
        }.onSuccess { tep = it }.onFailure { loi = it.loiViet("Chưa tải được tệp") }
    }
    XemTepCoSan(ten, tep, loi, { lan++ }, onDong)
}

/** Khung xem toàn màn cho tệp đã nằm trên máy. */
@Composable
internal fun XemTepCoSan(ten: String, tep: File?, loi: String? = null, thuLai: () -> Unit = {}, onDong: () -> Unit) {
    Dialog(onDismissRequest = onDong, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) { XemTepTrongMay(ten, tep, loi, thuLai, onDong) }
    }
}

@Composable
internal fun XemTepTrongMay(ten: String, tep: File?, loiTai: String?, thuLai: () -> Unit, onDong: () -> Unit) {
    val context = LocalContext.current
    var sua by remember { mutableStateOf<File?>(null) }
    var loi by remember(tep) { mutableStateOf<String?>(null) }
    var co by rememberSaveable { mutableFloatStateOf(1f) }
    sua?.let { f -> Dialog({}, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) { Surface { DeviceEditor(f) { sua = null } } } }
    val nd by produceState<NoiDung?>(null, tep) {
        value = tep?.let { f -> withContext(Dispatchers.IO) {
            runCatching {
                if (DinhKem.laAnh(f.name)) NoiDung.Anh(DinhKem.giaiMaAnh(f.readBytes(), 2048) ?: error("ảnh hỏng"))
                else when (duoi(f.name)) {
                    "pdf" -> NoiDung.Pdf(PdfDoc(f))
                    in DocTaiLieu.DUOI -> NoiDung.Khoi(DocTaiLieu.doc(f))
                    else -> NoiDung.Chu(f.bufferedReader().use { r -> CharArray(200_000).let { b -> String(b, 0, r.read(b).coerceAtLeast(0)) } }, duoi(f.name) == "md")
                }
            }.onFailure { loi = "Chưa đọc được tệp này trong PAOS. Chạm Mở bằng app khác." }.getOrNull()
        } }
    }
    DisposableEffect(nd) { onDispose { (nd as? NoiDung.Pdf)?.doc?.close() } }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onDong) { ChuHinh("‹ Đóng") }
            Text(ten, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            TextButton({ co = (co - 0.15f).coerceAtLeast(0.7f) }, Modifier.semantics { contentDescription = "Thu nhỏ" }) { Text("A−") }
            TextButton({ co = (co + 0.15f).coerceAtMost(2.2f) }, Modifier.semantics { contentDescription = "Phóng to" }) { Text("A+") }
        }
        HorizontalDivider()
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val l = loiTai ?: loi
            when (val n = nd) {
                null -> if (l == null) CircularProgressIndicator(Modifier.align(Alignment.Center)) else Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(l, textAlign = TextAlign.Center); if (loiTai != null) TextButton(thuLai) { Text("Thử lại") }
                }
                is NoiDung.Pdf -> TrangPdf(n.doc, co)
                is NoiDung.Anh -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    // A+ phóng to thì kéo ngang để xem hết ảnh
                    LazyColumn(Modifier.horizontalScroll(rememberScrollState())) { item { Image(n.anh.asImageBitmap(), ten, Modifier.width(maxWidth * co), contentScale = ContentScale.FillWidth) } }
                }
                is NoiDung.Khoi -> CoChu(co) { TrangTaiLieu(n.ds) }
                is NoiDung.Chu -> CoChu(co) { LazyColumn(Modifier.widthIn(max = 760.dp), contentPadding = PaddingValues(16.dp)) { item { if (n.md) MarkdownText(n.chu) else SelectionContainer { Text(n.chu) } } } }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (suaDuocTrongPaos(ten)) TextButton({ tep?.let { f -> runCatching { LocalOffice.copy(f, localDocs(context)) }.onSuccess { sua = it }.onFailure { loi = "Chưa mở được để sửa." } } }, enabled = tep != null) { Text("Sửa") }
            TextButton({ tep?.let { runCatching { chiaSeTep(context, it) } } }, enabled = tep != null) { Text("Chia sẻ") }
            TextButton({ tep?.let { f -> runCatching { moTepNgoai(context, f) } } }, enabled = tep != null) { Text("Mở bằng app khác") }
        }
    }
}

@Composable
private fun CoChu(co: Float, nd: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * co), content = nd)
}

@Composable
private fun TrangTaiLieu(ds: List<DocTaiLieu.Khoi>) {
    if (ds.isEmpty()) { Text("Tệp chưa có nội dung.", Modifier.padding(24.dp)); return }
    LazyColumn(Modifier.fillMaxHeight().widthIn(max = 760.dp), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(ds) { _, k ->
            when (k) {
                is DocTaiLieu.Doan -> SelectionContainer {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (k.dau.isNotEmpty()) Text(k.dau, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
                        Text(
                            remember(k) { buildAnnotatedString { k.chu.forEach { withStyle(SpanStyle(fontWeight = if (it.dam) FontWeight.SemiBold else null, fontStyle = if (it.nghieng) FontStyle.Italic else null)) { append(it.chu) } } } },
                            Modifier.weight(1f), textAlign = if (k.giua) TextAlign.Center else TextAlign.Start,
                            style = when (k.cap) { 1 -> MaterialTheme.typography.titleLarge; 2 -> MaterialTheme.typography.titleMedium; 3 -> MaterialTheme.typography.titleSmall; else -> MaterialTheme.typography.bodyLarge },
                        )
                    }
                }
                is DocTaiLieu.Bang -> BangTep(k)
                is DocTaiLieu.Anh -> {
                    val a by produceState<Bitmap?>(null, k) { value = withContext(Dispatchers.IO) { runCatching { DinhKem.giaiMaAnh(k.bytes, 1400) }.getOrNull() } }
                    a?.let { Image(it.asImageBitmap(), "Ảnh trong tài liệu", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
                }
            }
        }
    }
}

/** Bảng vừa màn thì chia đều theo độ dài chữ, nhiều cột quá thì vuốt ngang. */
private val LA_SO = Regex("-?[0-9.]+(,[0-9]+)?%?")

@Composable
private fun BangTep(b: DocTaiLieu.Bang) {
    val cot = b.hang.maxOf { it.size }.coerceAtLeast(1)
    // Hàng chỉ có một ô đầu (tên bảng, ghi chú) trải hết bề ngang, không kéo cột đầu rộng ra.
    val moTo = remember(b) { b.hang.map { h -> b.vien && cot > 1 && h.firstOrNull().orEmpty().isNotBlank() && h.drop(1).all { it.isBlank() } } }
    val dauBang = remember(b) { b.hang.indices.firstOrNull { !moTo[it] } ?: 0 }
    val dai = remember(b) { val thuong = b.hang.filterIndexed { i, _ -> !moTo[i] }.ifEmpty { b.hang }; (0 until cot).map { c -> thuong.maxOf { h -> h.getOrNull(c).orEmpty().lines().maxOf(String::length) }.coerceIn(5, 42) } }
    val vien = MaterialTheme.colorScheme.outlineVariant
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val can = dai.sumOf { it.coerceAtMost(14) } * 8 + cot * 12
        val rong = maxOf(maxWidth, can.dp)
        val tong = dai.sum().toFloat()
        SelectionContainer {
            Column(if (rong > maxWidth) Modifier.horizontalScroll(rememberScrollState()) else Modifier) {
                b.hang.forEachIndexed { i, h ->
                    Row(Modifier.width(rong).height(IntrinsicSize.Min)) {
                        if (moTo[i]) Text(h.first(), Modifier.weight(1f).border(0.5.dp, vien).padding(6.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = if (i < dauBang) FontWeight.SemiBold else null)
                        else for (c in 0 until cot) Text(
                            h.getOrNull(c).orEmpty(),
                            Modifier.weight(dai[c] / tong).fillMaxHeight().then(if (b.vien) Modifier.border(0.5.dp, vien) else Modifier).padding(6.dp),
                            style = MaterialTheme.typography.bodyMedium, fontWeight = if (i == dauBang && b.vien) FontWeight.SemiBold else null, textAlign = if (!b.vien) TextAlign.Center else if (LA_SO.matches(h.getOrNull(c).orEmpty())) TextAlign.End else TextAlign.Start,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrangPdf(doc: PdfDoc, co: Float) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rong = minOf(maxWidth, 900.dp) * co
        val px = with(LocalDensity.current) { rong.roundToPx() }.coerceIn(200, 2400)
        LazyColumn(Modifier.fillMaxHeight().horizontalScroll(rememberScrollState()).widthIn(min = maxWidth), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(doc.pages) { i ->
                val a by produceState<Bitmap?>(null, i, px) { value = runCatching { doc.render(i, px) }.getOrNull() }
                a?.let { Image(it.asImageBitmap(), "Trang ${i + 1} trên ${doc.pages}", Modifier.width(rong), contentScale = ContentScale.FillWidth) } ?: Box(Modifier.width(rong).height(rong * 1.4f), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
    }
}
