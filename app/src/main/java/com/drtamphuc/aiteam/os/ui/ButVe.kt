package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.view.InputDevice
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerType

/** Phần thuần của bút cảm ứng: phân loại đầu chạm, làm mượt nét, tẩy theo đoạn nét, lực nhấn. */
object ButVe {
    /** Đầu chạm: bút, đầu tẩy của bút (S Pen, USI…), ngón tay, chuột. */
    enum class Con { BUT, DAU_TAY, NGON, CHUOT }

    fun con(t: PointerType): Con = when (t) {
        PointerType.Stylus -> Con.BUT
        PointerType.Eraser -> Con.DAU_TAY
        PointerType.Mouse -> Con.CHUOT
        else -> Con.NGON
    }

    /** Đã có bút thì ngón tay dành cho cuộn trang và cử chỉ, chạm tay vào trang không để lại nét (chống tì bàn tay). */
    /** Ngón tay chỉ để cuộn khi đang "bút viết, ngón cuộn"; riêng công cụ Chữ thì ngón chạm vẫn đặt chữ được. */
    fun boQuaNgon(chiBut: Boolean, con: Con, congCuChu: Boolean = false): Boolean = chiBut && con == Con.NGON && !congCuChu

    /** Máy có bút cảm ứng (nguồn nhập SOURCE_STYLUS): máy tính bảng Samsung, Xiaomi, Huawei, màn hình USI… */
    fun mayCoBut(c: Context): Boolean = runCatching {
        InputDevice.getDeviceIds().any { id -> InputDevice.getDevice(id)?.supportsSource(InputDevice.SOURCE_STYLUS) == true }
    }.getOrDefault(false)

    /** Lực nhấn 0..1 → bề dày: nhẹ mảnh, nhấn mạnh đậm (khoảng 0,5–1,7 lần bề dày gốc). Không có lực thì giữ nguyên. */
    fun day(goc: Float, luc: Float?): Float = if (luc == null) goc else goc * (0.45f + 1.25f * luc.coerceIn(0f, 1f))

    /** Một vòng làm mượt Chaikin (cắt góc 1/4–3/4), bỏ điểm trùng; lực nhấn đi theo từng điểm. Giữ nguyên hai đầu nét. */
    fun lamMuot(diem: List<Offset>, luc: List<Float>): Pair<List<Offset>, List<Float>> {
        val coLuc = luc.size == diem.size && luc.isNotEmpty()
        val d = ArrayList<Offset>(); val l = ArrayList<Float>()
        diem.forEachIndexed { i, p ->
            if (d.isEmpty() || d.last() != p) { d += p; if (coLuc) l += luc[i] }
        }
        if (d.size < 3) return d to l
        val rd = ArrayList<Offset>(); val rl = ArrayList<Float>()
        rd += d.first(); if (coLuc) rl += l.first()
        for (i in 0 until d.size - 1) {
            val a = d[i]; val b = d[i + 1]
            val q = Offset(a.x * 0.75f + b.x * 0.25f, a.y * 0.75f + b.y * 0.25f)
            val r = Offset(a.x * 0.25f + b.x * 0.75f, a.y * 0.25f + b.y * 0.75f)
            if (i > 0) { rd += q; if (coLuc) rl += l[i] * 0.75f + l[i + 1] * 0.25f }
            if (i < d.size - 2) { rd += r; if (coLuc) rl += l[i] * 0.25f + l[i + 1] * 0.75f }
        }
        rd += d.last(); if (coLuc) rl += l.last()
        return rd to rl
    }
}
