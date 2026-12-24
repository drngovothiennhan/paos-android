package com.drtamphuc.aiteam.os.ai

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context

/** Khi nào giữ, khi nào trả bộ nhớ mô hình. Chỉ là quy tắc (không đụng thư viện gốc) để kiểm thử được. */
internal object GiuMoHinh {
    enum class Nen { GIU, HEN, NHA }
    /** App vào nền mà máy còn dư bộ nhớ: giữ thêm chừng này rồi mới trả. */
    const val GIU_NEN_MS = 10 * 60_000L

    fun boNho(c: Context) = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }

    /**
     * Android 14 trở lên báo TRIM_MEMORY_BACKGROUND mỗi lần app vào nền, không phải vì thiếu bộ nhớ.
     * Trước đây coi đó là thiếu bộ nhớ nên nhả mô hình: quay lại app là phải nạp lại từ đầu.
     */
    fun vaoNen(napSan: Boolean, muc: Int, trong: Long, tong: Long, thieu: Boolean): Nen = when {
        !napSan -> if (muc >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) Nen.NHA else Nen.GIU
        muc < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> Nen.GIU
        // Dịch vụ thông báo chạy thường trực nên Android không bao giờ báo mức BACKGROUND: phải hẹn trả ngay từ lúc màn PAOS khuất.
        muc < ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> if (thieu) Nen.NHA else Nen.HEN
        muc > ComponentCallbacks2.TRIM_MEMORY_BACKGROUND || thieu || trong < tong * 15 / 100 -> Nen.NHA
        else -> Nen.HEN
    }

    /** Việc AI vừa xong mà không có màn PAOS nào mở: phải tự hẹn trả bộ nhớ. */
    fun phaiHen(appDangMo: Boolean, coMoHinh: Boolean) = !appDangMo && coMoHinh

    /** Giữ bộ định tuyến (khoảng 0,6 GB khi chạy) cạnh mô hình khác: còn trống từ 3 GB khi đã có mô hình khác, từ 1,5 GB khi chạy một mình. */
    fun giuDinhTuyen(trong: Long, thieu: Boolean, coMoHinh: Boolean = false): Boolean = !thieu && trong >= if (coMoHinh) 3_000_000_000L else 1_500_000_000L

    /** Giữ cả Brain lẫn Gemma để đổi qua lại không phải nạp lại: chỉ máy RAM từ 16 GB. Đo 22/12 trên máy 12 GB: giữ hai mô hình thì PAOS chiếm 4,8 GB, một nửa bị đẩy ra bộ nhớ tạm, đọc lời nhắc mất 30 giây. */
    const val RAM_GIU_HAI = 14_000_000_000L
    fun giuHai(goiSapNap: Long, trong: Long, tong: Long, thieu: Boolean): Boolean =
        tong >= RAM_GIU_HAI && !thieu && trong >= goiSapNap * 3 / 2 + 1_500_000_000L
}
