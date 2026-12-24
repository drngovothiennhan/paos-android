package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color

/** Bộ vẽ cho bóng chat nổi. Cùng mẫu và biểu cảm với Trợ lý. */
object BongRobot {
    @JvmStatic fun bieuCam(ten: String?): Expr = Expr.entries.firstOrNull { it.name == ten } ?: Expr.VUI

    @JvmStatic fun hieuUng(c: Context): Boolean {
        Look.load(c)
        return Look.hieuUngApp
    }

    @JvmStatic fun theoDoi(c: Context, khiDoi: Runnable): Runnable = RobotLook.observe(c, khiDoi)

    @JvmStatic fun khung(c: Context, ten: String?, px: Int): Array<Bitmap> {
        val expr = bieuCam(ten)
        val face = RobotLook.saved(c)
        val tint = Color(0xFF0B6B58)
        val normal = robotBitmap(face, expr, tint, px)
        if (expr == Expr.NGU) return arrayOf(normal)
        if (expr == Expr.NOI || expr == Expr.NGHE) {
            val phases = listOf(0.16f, 0.52f, 0.88f)
            return phases.map { robotBitmap(face, expr, tint, px, RobotAnim(pulse = it)) }.toTypedArray()
        }
        val blink = robotBitmap(face, expr, tint, px, RobotAnim(blink = 0.08f))
        val left = robotBitmap(face, expr, tint, px, RobotAnim(look = -1f, pulse = 0.8f))
        val right = robotBitmap(face, expr, tint, px, RobotAnim(look = 1f, pulse = 0.2f))
        return arrayOf(normal, normal, left, normal, normal, blink, right, normal)
    }
}
