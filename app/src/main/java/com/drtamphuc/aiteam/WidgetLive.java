package com.drtamphuc.aiteam;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

/**
 * Widget "live": Android chỉ cho widget tự cập nhật 30 phút/lần, nên khi tiến trình AI Team đang sống
 * (dịch vụ đọc thông báo, nhận lệnh, hoặc app đang mở) thì tự làm mới mỗi 90 giây lúc màn hình sáng,
 * và làm mới ngay khi sếp mở khoá máy. Màn hình tắt thì nghỉ để đỡ tốn pin.
 */
public final class WidgetLive {
    private static final long EVERY_MS = 90_000L;
    private static Handler handler;
    private static Context app;
    private static boolean started = false;

    private WidgetLive() {}

    public static synchronized void start(Context ctx) {
        if (started || ctx == null) return;
        started = true;
        app = ctx.getApplicationContext();
        handler = new Handler(Looper.getMainLooper());
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_USER_PRESENT);
            BroadcastReceiver r = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) { tick(true); }
            };
            if (android.os.Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
            else app.registerReceiver(r, f);
        } catch (Exception ignored) {}
        handler.postDelayed(LOOP, 3000);
    }

    private static final Runnable LOOP = new Runnable() {
        @Override public void run() {
            tick(false);
            handler.postDelayed(this, EVERY_MS);
        }
    };

    private static long lastMs = 0L;

    private static void tick(boolean force) {
        try {
            if (app == null) return;
            long now = System.currentTimeMillis();
            if (!force && now - lastMs < EVERY_MS - 5000) return;
            PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return;
            if (!AITeamWidgetProvider.hasAnyWidget(app)) return;
            if (!WidgetApiClient.canCall(app)) return;
            lastMs = now;
            AITeamWidgetProvider.refreshAllAsync(app);
        } catch (Exception ignored) {}
    }
}
