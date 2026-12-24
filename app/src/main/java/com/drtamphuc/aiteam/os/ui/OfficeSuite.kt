package com.drtamphuc.aiteam.os.ui

import com.drtamphuc.aiteam.os.util.loiViet
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.drtamphuc.aiteam.os.util.Docx
import com.drtamphuc.aiteam.os.util.Xlsx
import java.io.File
import java.io.FileOutputStream

/**
 * Tích hợp bộ Văn phòng miễn phí (Collabora Office / ONLYOFFICE / Google Docs) + trình tạo & soạn thảo DOCX/XLSX ngoại tuyến.
 */
object OfficeSuite {
    data class FreeApp(val ten: String, val pkg: String, val moTa: String)

    val FREE_APPS = listOf(
        FreeApp("Collabora Office", "com.collabora.libreoffice", "Miễn phí, mã nguồn mở (LibreOffice), sửa đầy đủ Word/Excel/PowerPoint không quảng cáo"),
        FreeApp("ONLYOFFICE Documents", "com.onlyoffice.documents", "Miễn phí, giữ chuẩn bố cục Microsoft Office (.docx/.xlsx/.pptx)"),
        FreeApp("Google Tài liệu", "com.google.android.apps.docs.editors.docs", "Soạn thảo văn bản Word/Docs quen thuộc"),
        FreeApp("Google Trang tính", "com.google.android.apps.docs.editors.sheets", "Chỉnh sửa bảng tính Excel/Sheets"),
    )

    fun daCai(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    fun appMienPhiDaCai(context: Context): List<FreeApp> = FREE_APPS.filter { daCai(context, it.pkg) }

    /** Mở tệp để chỉnh sửa bằng app Văn phòng miễn phí ưu tiên (Collabora -> ONLYOFFICE -> chọn app hệ thống). */
    fun moBangAppMienPhi(context: Context, file: File, mimeType: String, pkgUuTien: String? = null): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val pkg = pkgUuTien?.takeIf { daCai(context, it) } ?: appMienPhiDaCai(context).firstOrNull()?.pkg
        val intent = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (pkg != null) setPackage(pkg)
        }
        val opened = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (opened) return true
        // Fallback sang ACTION_VIEW (một số app nhận sửa qua ACTION_VIEW)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (pkg != null) setPackage(pkg)
        }
        return runCatching { context.startActivity(if (pkg != null) view else Intent.createChooser(view, "Mở ${file.name} bằng")); true }.getOrDefault(false)
    }

    /** Mở Play Store để cài đặt miễn phí Collabora Office hoặc ONLYOFFICE. */
    fun moCaiDatMienPhi(context: Context, pkg: String) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(market) }.onFailure {
            runCatching { context.startActivity(web) }.onFailure {
                Toast.makeText(context, "Không mở được kho ứng dụng", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Tạo file .docx hoặc .xlsx thật từ nội dung Markdown/bảng biểu vào thư mục Documents của PAOS. */
    fun taoTaiLieu(dir: File, tenGoc: String, loai: String, noiDung: String): File {
        dir.mkdirs()
        val duoi = when (loai) { "xlsx" -> ".xlsx"; "pptx" -> ".pptx"; else -> ".docx" }
        val sach = tenGoc.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { when (loai) { "xlsx" -> "Bang_tinh_moi"; "pptx" -> "Bai_trinh_chieu_moi"; else -> "Tai_lieu_moi" } }
        val ten = if (sach.endsWith(duoi, ignoreCase = true)) sach else sach + duoi
        return LocalOffice.createCopy(dir, ten) { tep ->
            when (loai) { "xlsx" -> Xlsx.ghi(noiDung, tep); "pptx" -> com.drtamphuc.aiteam.os.util.Pptx.ghi(noiDung, tep); else -> Docx.ghi(noiDung, tep) }
        }
    }

    /** Tiêu đề và nội dung người dùng gõ → văn bản có đề mục; không bắt họ biết ký hiệu #. */
    fun vanBan(tieuDe: String, noiDung: String): String =
        (if (tieuDe.isBlank() || noiDung.trimStart().startsWith("# ")) "" else "# ${tieuDe.trim()}\n\n") + noiDung

    /** "Tên, Lớp, Điểm" → bảng có sẵn hàng tiêu đề và 5 hàng đánh số để điền. */
    fun bangTheoCot(cot: String): String {
        val c = listOf("STT") + cot.split(',', ';').map { it.trim().replace("|", "/") }.filter { it.isNotEmpty() && !it.equals("STT", true) }.ifEmpty { listOf("Nội dung") }
        val hang = (1..5).joinToString("\n") { i -> "| $i |" + " |".repeat(c.size - 1) }
        return "| ${c.joinToString(" | ")} |\n|${" --- |".repeat(c.size)}\n$hang\n"
    }

    const val MAU_ND30 = """# BÁO CÁO CÔNG TÁC

## I. Tình hình chung
- Thời gian thực hiện:
- Đơn vị phụ trách:

## II. Kết quả đạt được
1. Công tác chuyên môn:
2. Công tác phối hợp:

## III. Đề xuất, kiến nghị
- Nội dung đề xuất:
"""

    const val MAU_BANG_TINH = """| STT | Hạng mục | Số lượng | Ghi chú |
| --- | --- | --- | --- |
| 1 | Mục thứ nhất | 10 | Đang thực hiện |
| 2 | Mục thứ hai | 5 | Hoàn thành |
"""
}

/** Hộp thoại tạo và soạn thảo nhanh tài liệu Word (.docx) hoặc Excel (.xlsx) ngay trong PAOS. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TaoTaiLieuDialog(
    loai: String,
    dir: File,
    onXong: (File) -> Unit,
    onDong: () -> Unit,
) {
    var ten by remember { mutableStateOf("") }
    var noiDung by remember { mutableStateOf(when (loai) { "xlsx" -> "Nội dung, Số lượng, Ghi chú"; "pptx" -> "## Mục 1\n- Ý chính\n\n## Mục 2\n- Ý chính"; else -> "" }) }
    var loi by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDong,
        title = { Text(when (loai) { "xlsx" -> "Tạo bảng tính Excel"; "pptx" -> "Tạo bài trình chiếu"; else -> "Tạo văn bản Word" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ten,
                    onValueChange = { ten = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Tiêu đề") },
                )
                if (loai == "docx") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = { noiDung = "## Mở đầu\n\n\n## Nội dung\n\n\n## Kết luận\n\n" }, label = { Text("Bài tiểu luận") })
                        AssistChip(onClick = { noiDung = OfficeSuite.MAU_ND30 }, label = { Text("Báo cáo NĐ30") })
                    }
                }
                OutlinedTextField(
                    value = noiDung,
                    onValueChange = { noiDung = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = if (loai == "xlsx") 1 else 6,
                    maxLines = 10,
                    label = { Text(if (loai == "xlsx") "Tên các cột, cách nhau bằng dấu phẩy" else if (loai == "pptx") "Mỗi dòng ## là một trang" else "Nội dung (viết sau cũng được)") },
                )
                loi?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = {
                runCatching { OfficeSuite.taoTaiLieu(dir, ten.take(80), loai, if (loai == "xlsx") OfficeSuite.bangTheoCot(noiDung) else OfficeSuite.vanBan(ten, noiDung)) }
                    .onSuccess { onXong(it) }
                    .onFailure { loi = it.loiViet("Không tạo được tệp") }
            }) { Text("Lưu tệp") }
        },
        dismissButton = { TextButton(onDong) { Text("Huỷ") } },
    )
}
