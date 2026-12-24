package com.drtamphuc.aiteam.os.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.ai.DichMay
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ngay.NhoNhanh
import com.drtamphuc.aiteam.os.ngay.NoiNhanh
import kotlinx.coroutines.launch

/** Phần nghe không dính giao diện để thử được: ghép các câu đã nghe thành đoạn, và hiểu câu "nói để nhớ". */
object NgheLoi {
    /** Thêm câu mới vào đoạn đang có. Máy nghe hay trả lại đúng câu vừa xong: không chép hai lần. */
    fun ghep(cu: String, moi: String): String {
        val m = moi.trim()
        if (m.isEmpty() || cu.trimEnd('.', ' ').endsWith(m.trimEnd('.'), true) && m.length > 8) return cu
        val hoa = m.replaceFirstChar { it.uppercase() }
        return if (cu.isBlank()) hoa else cu.trimEnd().let { if (it.last() in ".?!。？！…") "$it $hoa" else "$it. $hoa" }
    }

    /** Có ngày giờ thì thành việc có nhắc; không thì là điều cần nhớ. */
    fun hieu(cau: String): NhoNhanh.Viec? = NoiNhanh.phanLoai(cau).takeIf { it.loai == NoiNhanh.Loai.VIEC && it.han.isNotBlank() }?.let { NhoNhanh.Viec(NhoNhanh.gonTen(it.noiDung), it.han) }
}

/**
 * Tấm nghe nổi trên app đang dùng. Hai cách mở: "Nói để nhớ" (nói xong tự nhớ rồi tự đóng) và "Chép lời"
 * (nghe liên tục cho tới khi bấm Dừng, dịch theo từng câu nếu muốn).
 */
class NgheActivity : ComponentActivity() {
    private var nho = false
    private var ngon by mutableStateOf("vi")
    private var chu by mutableStateOf("")
    private var dangNoi by mutableStateOf("")
    private var ban by mutableStateOf("")
    private var dich by mutableStateOf(false)
    private var nghe by mutableStateOf(false)
    private var muc by mutableFloatStateOf(0f)
    private var loi by mutableStateOf<String?>(null)
    private var xong by mutableStateOf<String?>(null)
    private var may: VoiceInput? = null
    private var imLang = 0
    private val hoiMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) batDau() else loi = "Cần cho PAOS dùng micro để nghe." }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nho = intent?.getBooleanExtra("nho", false) == true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { OsTheme { Tam() } }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) batDau() else hoiMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onStop() { super.onStop(); if (!isChangingConfigurations) dung() }
    override fun onDestroy() { if (daDoc) giong.nha(); may?.release(); may = null; super.onDestroy() }

    private var nho2 by mutableStateOf(false)
    private var daDoc = false
    private val giong by lazy { DocNhanh(this, ::bao) }
    private val coNoi get() = !nho && android.os.Build.VERSION.SDK_INT >= 26 && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    /** Thu thành phụ đề nổi để xem tiếp app khác. Máy không cho thì báo, không im lặng. */
    private fun thuNho() {
        if (!coNoi || android.os.Build.VERSION.SDK_INT < 26) return
        val ok = runCatching { enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(21, 9)).build()) }.getOrDefault(false)
        if (!ok) bao("Máy chưa cho PAOS dùng cửa sổ nổi. Bật trong Cài đặt, Hình trong hình.")
    }
    override fun onUserLeaveHint() { super.onUserLeaveHint(); if (nghe && !nho) thuNho() }
    override fun onPictureInPictureModeChanged(trong: Boolean, cau: android.content.res.Configuration) { super.onPictureInPictureModeChanged(trong, cau); nho2 = trong }

    private fun batDau() {
        loi = null; nghe = true; imLang = 0
        may?.release()
        may = VoiceInput(this, onListening = {}, onLevel = { muc = it }, onText = { dangNoi = it; imLang = 0 },
            onError = { loi = it; nghe = false }, onFinal = { cauXong(it) },
            onKhongNghe = { if (++imLang >= (if (nho) 2 else 6)) { nghe = false; if (chu.isBlank()) loi = "Chưa nghe thấy gì. Chạm Nghe tiếp rồi nói lại." } else ngheTiep() }, ngonNgu = MA[ngon] ?: "vi-VN")
        may?.toggle()
    }

    private fun ngheTiep() { if (nghe) window.decorView.postDelayed({ if (nghe && !isFinishing) may?.toggle() }, 120) }
    private fun dung() { nghe = false; muc = 0f; may?.stop(); if (dangNoi.isNotBlank()) { chu = NgheLoi.ghep(chu, dangNoi); dangNoi = "" } }

    private fun cauXong(s: String) {
        dangNoi = ""; chu = NgheLoi.ghep(chu, s)
        if (nho) { nghe = false; luuNho(chu) } else { if (dich) dichThem(s); ngheTiep() }
    }

    private fun luuNho(s: String) = lifecycleScope.launch {
        val em = if (Edition.chuan(this@NgheActivity)) "PAOS" else "Em"
        val v = NgheLoi.hieu(s)
        if (v != null) { val n = NhoNhanh.them(applicationContext, listOf(v)); xong = if (n == 0) "Việc này $em đã nhớ từ trước" else "$em nhớ rồi: ${v.ten}, ${NhoNhanh.ngayDoc(v.han)}" }
        else { KhongGian.themChu(applicationContext, s, KhongGian.NOI); xong = "$em nhớ rồi" }
        window.decorView.postDelayed({ if (!isFinishing && !nghe) finish() }, 1900)
    }

    private fun sang() = if (ngon == "vi") "en" else "vi"
    private fun dichThem(s: String) = lifecycleScope.launch {
        runCatching { DichMay.dich(listOf(s), ngon, sang()) { loi = "Đang tải gói dịch lần đầu, khoảng 30 MB…" }.first() }
            .onSuccess { ban = NgheLoi.ghep(ban, it); loi = null }.onFailure { loi = it.message }
    }

    private fun bao(s: String) = Toast.makeText(applicationContext, s, Toast.LENGTH_SHORT).show()

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    @Composable
    private fun Tam() {
        val cs = MaterialTheme.colorScheme
        val co = chu.isNotBlank() || dangNoi.isNotBlank()
        LaunchedEffect(Unit) { coChu = soCo().getInt("co_phu_de", 0).coerceIn(CO.indices) }
        if (nho2) {
            val hien = (if (dich && ban.isNotBlank()) ban else (chu + " " + dangNoi)).trim().takeLast(DAI[coChu]).let { if (it.length < DAI[coChu]) it else it.substringAfter(' ') }
            Box(Modifier.fillMaxSize().background(Color(0xFF121212)).padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                androidx.compose.material3.Text(hien.ifBlank { loi ?: "Đang nghe…" }, color = Color.White, fontSize = CO[coChu].sp, lineHeight = (CO[coChu] * 1.36f).sp)
            }
            return
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .28f)).clickable(remember { MutableInteractionSource() }, null) { if (!co) finish() }, contentAlignment = Alignment.BottomCenter) {
            Surface(Modifier.widthIn(max = 640.dp).fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) {}, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), cs.surface) {
                Column(Modifier.navigationBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PaosRobot(if (nghe) RobotState.LISTENING else RobotState.IDLE, 56.dp) {}
                        Text(xong ?: if (nghe) (if (nho) "Nói đi, em nhớ giúp" else "Đang chép lời").let { if (Edition.chuan(this@NgheActivity)) it.replace("em nhớ", "PAOS nhớ") else it } else if (nho) "Nói để nhớ" else "Chép lời",
                            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton({ dung(); finish() }) { Text("Đóng") }
                    }
                    if (!nho) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MA.keys.forEach { k -> FilterChip(ngon == k, { if (ngon != k) { val dang = nghe; dung(); ngon = k; if (dang) batDau() } }, { Text(DichMay.TEN[k].orEmpty()) }) }
                        FilterChip(dich, { dich = !dich; if (dich && chu.isNotBlank()) { ban = ""; dichThem(chu) } }, { Text(if (ngon == "vi") "Dịch sang Anh" else "Dịch sang Việt") })
                    }
                    if (nghe) LiveWaveform(muc)
                    if (nghe && coNoi) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip({ thuNho() }, { Text("Phụ đề nổi trên app khác") })
                        AssistChip({ coChu = (coChu + 1) % CO.size; soCo().edit().putInt("co_phu_de", coChu).apply() }, { Text("Cỡ phụ đề: " + listOf("vừa", "lớn", "rất lớn")[coChu]) })
                    }
                    val cuon = rememberScrollState()
                    LaunchedEffect(chu, dangNoi, ban) { cuon.animateScrollTo(cuon.maxValue) }
                    if (co) Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(cuon), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelectionContainer { Text((chu + " " + dangNoi).trim(), style = MaterialTheme.typography.bodyLarge) }
                        if (dich && ban.isNotBlank()) SelectionContainer { Text(ban, style = MaterialTheme.typography.bodyLarge, color = cs.primary) }
                    }
                    loi?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
                    if (xong == null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (nghe) Button({ dung(); if (nho && chu.isNotBlank()) luuNho(chu) }) { Text(if (nho) "Xong" else "Dừng") } else Button({ batDau() }) { Text("Nghe tiếp") }
                        if (!nghe && chu.isNotBlank()) {
                            val het = if (dich && ban.isNotBlank()) "$chu\n\n$ban" else chu
                            OutlinedButton({ getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("PAOS", het)); bao("Đã chép") }) { Text("Chép") }
                            if (dich && ban.isNotBlank()) OutlinedButton({ daDoc = true; giong.bam(ban, sang()) }) { Text(if (giong.dangDoc) "Dừng đọc" else "Đọc bản dịch") }
                            OutlinedButton({ KhongGian.themChu(applicationContext, het, KhongGian.NOI); bao((if (Edition.chuan(this@NgheActivity)) "PAOS" else "Em") + " nhớ rồi"); finish() }) { Text("Lưu lại") }
                            OutlinedButton({ startActivity(Intent(this@NgheActivity, SuaChuActivity::class.java).putExtra(Intent.EXTRA_PROCESS_TEXT, chu).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)); finish() }) { Text("Sửa, tóm tắt") }
                        }
                    }
                }
            }
        }
    }

    private fun soCo() = getSharedPreferences("paos_nho_nhanh", MODE_PRIVATE)
    private var coChu by androidx.compose.runtime.mutableIntStateOf(0)

    private companion object { val CO = intArrayOf(13, 17, 21); val DAI = intArrayOf(150, 90, 60); val MA = linkedMapOf("vi" to "vi-VN", "en" to "en-US", "zh" to "zh-CN") }
}
