package com.drtamphuc.aiteam;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public class OneShotCaptureService extends Service {
    public static final String ACTION_CAPTURED = "com.drtamphuc.aiteam.SCREEN_CAPTURED";
    public static volatile Bitmap lastBitmap = null;
    public static volatile String lastBase64 = null;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startCaptureForeground();
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        final int resultCode = intent.getIntExtra("resultCode", Activity.RESULT_CANCELED);
        final Intent resultData = intent.getParcelableExtra("resultData");
        if (resultData == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        // Chờ 220ms để hộp thoại xin quyền của hệ thống kịp đóng hẳn trước khi chụp 1 khung hình
        new Handler(Looper.getMainLooper()).postDelayed(() -> captureSingleFrame(resultCode, resultData), 220);
        return START_NOT_STICKY;
    }

    private void startCaptureForeground() {
        String chId = "aiteam_cap_ch";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(chId, "Chụp màn hình theo yêu cầu", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, chId)
                : new Notification.Builder(this);
        nb.setSmallIcon(R.mipmap.ic_launcher)
          .setContentTitle("PAOS đang chụp 1 ảnh màn hình")
          .setContentText("Chụp xong sẽ tự tắt ngay lập tức");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(9102, nb.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(9102, nb.build());
        }
    }

    private void captureSingleFrame(int resultCode, Intent data) {
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mpm == null) { stopSelf(); return; }
        final MediaProjection mp;
        try {
            mp = mpm.getMediaProjection(resultCode, data);
        } catch (Exception e) {
            stopSelf();
            return;
        }
        if (mp == null) { stopSelf(); return; }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        // Thu gọn kích thước vừa đủ nét (tối đa chiều ngang 1080px) để tải lên nhanh và tiết kiệm RAM
        float scale = dm.widthPixels > 1080 ? (1080f / dm.widthPixels) : 1f;
        final int w = Math.max(320, Math.round(dm.widthPixels * scale));
        final int h = Math.max(320, Math.round(dm.heightPixels * scale));
        final int density = dm.densityDpi;

        final ImageReader reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
        mp.registerCallback(new MediaProjection.Callback() {}, new Handler(Looper.getMainLooper()));
        final VirtualDisplay vd = mp.createVirtualDisplay(
                "AITeamOneShot", w, h, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.getSurface(), null, null
        );

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Image img = null;
            try {
                img = reader.acquireLatestImage();
                if (img != null) {
                    Image.Plane[] planes = img.getPlanes();
                    ByteBuffer buf = planes[0].getBuffer();
                    int pixelStride = planes[0].getPixelStride();
                    int rowStride = planes[0].getRowStride();
                    int rowPadding = rowStride - pixelStride * w;
                    Bitmap full = Bitmap.createBitmap(w + rowPadding / pixelStride, h, Bitmap.Config.ARGB_8888);
                    full.copyPixelsFromBuffer(buf);
                    Bitmap clean = Bitmap.createBitmap(full, 0, 0, w, h);
                    if (clean != full) full.recycle();

                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    clean.compress(Bitmap.CompressFormat.PNG, 90, bos);
                    lastBase64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
                    lastBitmap = clean;
                }
            } catch (Exception ignored) {
            } finally {
                if (img != null) img.close();
                try { vd.release(); } catch (Exception ignored) {}
                try { reader.close(); } catch (Exception ignored) {}
                try { mp.stop(); } catch (Exception ignored) {}

                Intent reopen = new Intent(OneShotCaptureService.this, QuickAssistActivity.class);
                reopen.putExtra("has_capture", lastBase64 != null);
                reopen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(reopen);
                stopSelf();
            }
        }, 260);
    }
}
