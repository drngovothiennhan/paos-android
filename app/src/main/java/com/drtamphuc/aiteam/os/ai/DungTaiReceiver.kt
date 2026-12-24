package com.drtamphuc.aiteam.os.ai

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Nút "Dừng tải" trên thông báo tải AI: dừng hẳn, giữ phần đã tải để tải tiếp sau. */
class DungTaiReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pack = ModelPack.entries.firstOrNull { it.name == intent.getStringExtra("pack") } ?: return
        ModelDownloads.cancel(context, pack)
    }
}
