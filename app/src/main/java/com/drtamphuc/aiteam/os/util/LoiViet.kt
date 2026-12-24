package com.drtamphuc.aiteam.os.util

import com.drtamphuc.aiteam.os.brain.ViecLoi

private val CO_DAU = Regex("[àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ]", RegexOption.IGNORE_CASE)

/**
 * Câu báo lỗi cho người dùng: mất mạng nói rõ, lỗi do PAOS/máy chủ viết sẵn tiếng Việt thì giữ nguyên,
 * còn chữ kỹ thuật (tiếng Anh, tên lớp Java, "The coroutine scope left the composition") thì thay bằng [macDinh].
 */
fun Throwable?.loiViet(macDinh: String = "có trục trặc, bạn thử lại nhé"): String = when {
    this is java.util.concurrent.CancellationException -> "đã dừng"
    ViecLoi.laLoiMang(this) -> ViecLoi.loiMangThanThien(this)
    else -> this?.message?.lineSequence()?.firstOrNull()?.trim()?.takeIf { CO_DAU.containsMatchIn(it) }?.take(160) ?: macDinh
}

/** Rời màn hoặc tải lại làm lượt cũ bị huỷ: không phải lỗi, ném tiếp để coroutine dừng đúng cách. */
fun <T> Result<T>.boQuaHuy(): Result<T> = also {
    val e = exceptionOrNull()
    if (e is java.util.concurrent.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
}
