package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import android.content.Intent

/** App One Uni của trường. PAOS không đọc màn hình One Uni; lịch đi qua Google Lịch ([LichGoogle]). */
object OneUni {
    const val GOI = "vn.com.oneuni"
    fun coApp(c: Context) = c.packageManager.getLaunchIntentForPackage(GOI) != null
    fun mo(c: Context) = runCatching { c.startActivity(c.packageManager.getLaunchIntentForPackage(GOI)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}
