package com.drtamphuc.aiteam.os.ui

import android.content.Context
import android.net.Uri

/** Mở nhanh Google Circle to Search / Google Lens / Google Search trên máy. */
fun moGoogleCircleSearch(context: Context) {
    val thu = listOf(
        android.content.Intent("android.intent.action.VOICE_COMMAND").setPackage("com.google.android.googlequicksearchbox"),
        android.content.Intent(android.content.Intent.ACTION_ASSIST).setPackage("com.google.android.googlequicksearchbox"),
        android.content.Intent(android.content.Intent.ACTION_WEB_SEARCH),
        android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://www.google.com/?hl=vi")),
    )
    for (i in thu) {
        val ok = runCatching { context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
        if (ok) return
    }
}
