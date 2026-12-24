package com.drtamphuc.aiteam.os.ota

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.drtamphuc.aiteam.os.data.Fetch
import java.io.File
import java.security.MessageDigest

/**
 * Quét gói cập nhật TRƯỚC khi gọi trình cài của Android, để lúc cài không phải xác nhận lại điều gì.
 * Chặn khi: thiếu hoặc lệch mã SHA-256, sai tên gói, mã bản thấp hơn bản công bố, hoặc khoá ký khác bản đang cài.
 * (Android cũng tự từ chối gói khác khoá ký; quét trước để báo rõ lý do và không bật hộp cài rồi mới thất bại.)
 */
internal object QuetGoi {
    class Ket(val ok: Boolean, val lyDo: String = "", val quyenMoi: List<String> = emptyList())

    /** Phần quyết định thuần tuý, dễ kiểm thử. Trả lý do chặn hoặc null nếu đạt. */
    fun danhGia(
        shaCongBo: String, shaTai: String, tenGoi: String?, tenMay: String, maGoi: Long, maCongBo: Long,
        khoaGoi: Set<String>, khoaMay: Set<String>,
    ): String? = when {
        shaCongBo.isBlank() -> "Máy chủ chưa gửi mã kiểm tra, PAOS không cài gói chưa kiểm"
        !shaCongBo.equals(shaTai, ignoreCase = true) -> "Mã kiểm tra SHA-256 không khớp"
        tenGoi != tenMay -> "Gói không phải của PAOS"
        maGoi < maCongBo -> "Mã bản trong gói thấp hơn bản công bố"
        khoaGoi.isEmpty() -> "Gói chưa được ký"
        khoaMay.isNotEmpty() && khoaGoi != khoaMay -> "Khoá ký của gói khác bản đang cài"
        else -> null
    }

    fun quet(context: Context, file: File, shaCongBo: String, maCongBo: Long): Ket {
        val pm = context.packageManager
        val daCai = runCatching { khoa(pm, pm.getPackageInfoCompat(context.packageName)) }.getOrDefault(emptySet())
        val info = pm.getArchiveInfoCompat(file.path)
        val ma = if (info == null) -1L else if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        val ly = danhGia(shaCongBo, Fetch.sha256(file), info?.packageName, context.packageName, ma, maCongBo, khoa(pm, info), daCai)
        if (ly != null) return Ket(false, ly)
        val cu = runCatching { pm.getPackageInfoCompat(context.packageName).requestedPermissions?.toSet() }.getOrNull().orEmpty()
        return Ket(true, quyenMoi = info?.requestedPermissions?.filter { it !in cu }.orEmpty())
    }

    @Suppress("DEPRECATION")
    private fun PackageManager.getPackageInfoCompat(pkg: String) =
        if (Build.VERSION.SDK_INT >= 28) getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_PERMISSIONS)
        else getPackageInfo(pkg, PackageManager.GET_SIGNATURES or PackageManager.GET_PERMISSIONS)

    @Suppress("DEPRECATION")
    private fun PackageManager.getArchiveInfoCompat(path: String) =
        if (Build.VERSION.SDK_INT >= 28) getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_PERMISSIONS)
        else getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES or PackageManager.GET_PERMISSIONS)

    @Suppress("DEPRECATION")
    private fun khoa(pm: PackageManager, info: android.content.pm.PackageInfo?): Set<String> {
        if (info == null) return emptySet()
        val sigs = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        return sigs.orEmpty().map { s -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
    }
}
