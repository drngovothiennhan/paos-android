package com.drtamphuc.aiteam;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Trợ năng của AI Team: chỉ làm khi máy chủ gửi lệnh (đọc màn hình / bấm / gõ / cuộn / phím hệ thống / chụp màn hình).
 * Không tự theo dõi hay ghi lại gì khi không có lệnh. Ngoại lệ duy nhất: người dùng tự bật "Tự cập nhật từ One Uni" thì đọc lịch học khi app đó đang mở.
 */
public class AIAccessibilityService extends AccessibilityService {
    private static volatile AIAccessibilityService instance;
    /** Danh sách phần tử của lần đọc màn hình gần nhất, để lệnh tap/type dùng số thứ tự [n]. */
    private static final List<AccessibilityNodeInfo> lastNodes = new ArrayList<>();

    public static AIAccessibilityService get() { return instance; }
    public static boolean isOn() { return instance != null; }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        // Thanh vuốt thay phím điều hướng (nếu sếp bật trong Cài đặt PAOS)
        try { com.drtamphuc.aiteam.os.launcher.GestureBar.attach(this); } catch (Throwable ignored) { }
        // Phím âm lượng làm phím tắt (chỉ khi người dùng tự bật trong Cài đặt PAOS)
        try { com.drtamphuc.aiteam.os.ngay.PhimNong.gan(this); } catch (Throwable ignored) { }
    }

    /** Tên gói ứng dụng đang ở trên cùng (chỉ ghi nhớ TÊN GÓI, không đọc nội dung) để chặn app nhạy cảm. */
    private static volatile String foregroundPkg = "";
    private volatile boolean sawPassword = false;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = event.getPackageName();
        if (p == null) return;
        String s = p.toString();
        if (s.equals("com.android.systemui") || s.equals(getPackageName()) || s.contains("inputmethod") || s.contains("keyboard")) return;
        foregroundPkg = s;
    }

    /**
     * Hiến pháp Điều 33: ứng dụng nhạy cảm (ngân hàng, ví, chứng khoán, mật khẩu, xác thực, định danh, sức khoẻ…) đang mở thì
     * AI Team ngừng đọc/bấm/gõ/chụp. Trả về lời giải thích nếu phải chặn, null nếu được làm.
     */
    public String guardReason() {
        String pkg = null;
        try {
            AccessibilityNodeInfo r = getRootInActiveWindow();
            if (r != null && r.getPackageName() != null) pkg = r.getPackageName().toString();
        } catch (Exception ignored) { }
        if (pkg == null || pkg.equals("com.android.systemui") || pkg.equals(getPackageName())) pkg = foregroundPkg;
        SensitiveGuard.Result g = SensitiveGuard.byPackage(pkg, null);
        return g.sensitive ? g.message() : null;
    }

    /** Tên gói app đang mở, để phím tắt nhường phím âm lượng cho máy ảnh. */
    public static String dangMo() { return foregroundPkg; }

    @Override
    protected boolean onKeyEvent(android.view.KeyEvent event) {
        try { return com.drtamphuc.aiteam.os.ngay.PhimNong.phim(event); } catch (Throwable t) { return false; }
    }

    @Override
    public void onInterrupt() { }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        try { com.drtamphuc.aiteam.os.launcher.GestureBar.detach(); } catch (Throwable ignored) { }
        try { com.drtamphuc.aiteam.os.ngay.PhimNong.thao(); } catch (Throwable ignored) { }
        instance = null;
        synchronized (lastNodes) { lastNodes.clear(); }
        return super.onUnbind(intent);
    }

    // ---------- Đọc màn hình ----------
    public String dumpScreen() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "Không đọc được màn hình (màn hình đang tắt hoặc đang khoá).";
        CharSequence pkg = root.getPackageName();
        // Lớp 1: theo tên gói. Ứng dụng nhạy cảm thì KHÔNG đọc gì cả.
        SensitiveGuard.Result gp = SensitiveGuard.byPackage(pkg == null ? null : pkg.toString(), null);
        if (gp.sensitive) { synchronized (lastNodes) { lastNodes.clear(); } return gp.message(); }
        StringBuilder sb = new StringBuilder();
        sb.append("App đang mở: ").append(pkg == null ? "?" : pkg).append("\n");
        synchronized (lastNodes) {
            lastNodes.clear();
            sawPassword = false;
            walk(root, sb, 0);
            // Lớp 2-3: app lạ nhưng màn hình có ô mật khẩu hoặc chữ nhạy cảm (OTP, PIN, số dư, CCCD…) → bỏ toàn bộ nội dung vừa đọc
            SensitiveGuard.Result gc = SensitiveGuard.classify(pkg == null ? null : pkg.toString(), null, null, sb.toString(), sawPassword, false, null);
            if (gc.sensitive) { lastNodes.clear(); return gc.message(); }
            if (lastNodes.isEmpty()) sb.append("(Không thấy chữ hay nút nào đọc được trên màn hình.)\n");
        }
        return sb.toString();
    }

    private void walk(AccessibilityNodeInfo n, StringBuilder sb, int depth) {
        if (n == null || depth > 40 || lastNodes.size() >= 250) return;
        if (!n.isVisibleToUser()) return;
        if (n.isPassword()) sawPassword = true;
        String text = n.getText() == null ? "" : n.getText().toString();
        String desc = n.getContentDescription() == null ? "" : n.getContentDescription().toString();
        boolean useful = n.isClickable() || n.isEditable() || n.isCheckable() || n.isScrollable() || !text.isEmpty() || !desc.isEmpty();
        if (useful) {
            int idx = lastNodes.size();
            lastNodes.add(n);
            sb.append('[').append(idx).append("] ");
            if (n.isEditable()) sb.append(n.isPassword() ? "Ô MẬT KHẨU " : "Ô NHẬP ");
            else if (n.isClickable()) sb.append("NÚT ");
            if (n.isCheckable()) sb.append(n.isChecked() ? "(đang bật) " : "(đang tắt) ");
            String shown = n.isPassword() ? "••••" : text;
            if (!shown.isEmpty()) sb.append('"').append(trim(shown, 200)).append('"');
            if (!desc.isEmpty() && !desc.equals(text)) sb.append(" {").append(trim(desc, 120)).append('}');
            if (n.isScrollable()) sb.append(" <cuộn được>");
            if (n.isFocused()) sb.append(" *đang chọn*");
            sb.append('\n');
        }
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), sb, depth + 1);
    }

    private static String trim(String s, int max) {
        s = s.replace('\n', ' ');
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    public static String describeNode(AccessibilityNodeInfo n) {
        String t = n.getText() == null ? "" : n.getText().toString();
        String d = n.getContentDescription() == null ? "" : n.getContentDescription().toString();
        return (t + " " + d).trim();
    }

    /** Tìm phần tử theo số thứ tự của lần đọc gần nhất, hoặc theo chữ (không phân biệt dấu/hoa thường). */
    public AccessibilityNodeInfo find(int index, String text) {
        if (index >= 0) {
            synchronized (lastNodes) {
                if (index < lastNodes.size()) {
                    AccessibilityNodeInfo n = lastNodes.get(index);
                    if (n != null && n.refresh()) return n;
                }
            }
            return null;
        }
        if (text == null || text.isEmpty()) return null;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        String want = PhoneAgentService.fold(text);
        AccessibilityNodeInfo best = null;
        List<AccessibilityNodeInfo> stack = new ArrayList<>();
        stack.add(root);
        int seen = 0;
        while (!stack.isEmpty() && seen < 2000) {
            AccessibilityNodeInfo n = stack.remove(stack.size() - 1);
            seen++;
            if (n == null) continue;
            String label = PhoneAgentService.fold(describeNode(n));
            if (!label.isEmpty() && n.isVisibleToUser()) {
                if (label.equals(want)) return n;
                if (best == null && label.contains(want)) best = n;
            }
            for (int i = 0; i < n.getChildCount(); i++) stack.add(n.getChild(i));
        }
        return best;
    }

    public boolean click(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo c = n;
        for (int i = 0; i < 6 && c != null; i++) {
            if (c.isClickable()) return c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            c = c.getParent();
        }
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        return tapAt(r.centerX(), r.centerY());
    }

    public boolean tapAt(int x, int y) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 60)).build();
        return dispatchGesture(g, null, null);
    }

    /** Trả về null nếu gõ được, ngược lại là lý do. */
    public String type(int index, String text) {
        AccessibilityNodeInfo n = index >= 0 ? find(index, null) : findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (n == null) return "Không tìm thấy ô nhập (chạy 'screen' để lấy số thứ tự ô).";
        if (n.isPassword()) return "Không gõ vào ô mật khẩu. " + com.drtamphuc.aiteam.os.Edition.Xung(this) + " tự nhập phần này.";
        if (!n.isEditable()) return "Phần tử này không phải ô nhập chữ.";
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b) ? null : "Ô nhập không nhận chữ.";
    }

    public boolean scroll(boolean down) {
        AccessibilityNodeInfo target = findScrollable(getRootInActiveWindow());
        if (target != null) {
            return target.performAction(down ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int x = dm.widthPixels / 2;
        int y1 = (int) (dm.heightPixels * (down ? 0.75 : 0.3));
        int y2 = (int) (dm.heightPixels * (down ? 0.3 : 0.75));
        Path p = new Path();
        p.moveTo(x, y1);
        p.lineTo(x, y2);
        return dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 350)).build(), null, null);
    }

    private AccessibilityNodeInfo findScrollable(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if (n.isScrollable() && n.isVisibleToUser()) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo r = findScrollable(n.getChild(i));
            if (r != null) return r;
        }
        return null;
    }

    public boolean key(String k) {
        if ("back".equals(k)) return performGlobalAction(GLOBAL_ACTION_BACK);
        if ("home".equals(k)) return performGlobalAction(GLOBAL_ACTION_HOME);
        if ("recents".equals(k)) return performGlobalAction(GLOBAL_ACTION_RECENTS);
        if ("notifications".equals(k)) return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        if ("lock".equals(k) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
        return false;
    }

    /** Chụp màn hình (Android 11+). Trả về JPEG hoặc null (lý do ghi vào err). */
    /** Kích thước thật của màn hình (cả thanh trạng thái, thanh điều hướng) — khớp với ảnh chụp. */
    public int[] realSize() {
        DisplayMetrics dm = new DisplayMetrics();
        try {
            ((android.view.WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        } catch (Exception e) {
            dm = getResources().getDisplayMetrics();
        }
        return new int[] { dm.widthPixels, dm.heightPixels };
    }

    public boolean longPressAt(int x, int y) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;
        Path p = new Path();
        p.moveTo(x, y);
        return dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 700)).build(), null, null);
    }

    public byte[] screenshotJpeg(StringBuilder err) { return screenshotJpeg(err, 1600); }

    public byte[] screenshotJpeg(StringBuilder err, final int maxSide) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            err.append("Chụp màn hình bằng Trợ năng cần Android 11 trở lên.");
            return null;
        }
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<byte[]> out = new AtomicReference<>();
        final AtomicReference<String> fail = new AtomicReference<>();
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override
            public void onSuccess(ScreenshotResult r) {
                try {
                    Bitmap hw = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
                    Bitmap bmp = hw.copy(Bitmap.Config.ARGB_8888, false);
                    r.getHardwareBuffer().close();
                    out.set(PhoneAgentService.toJpeg(bmp, maxSide));
                } catch (Exception e) {
                    fail.set(String.valueOf(e.getMessage()));
                }
                latch.countDown();
            }

            @Override
            public void onFailure(int code) {
                String why = code == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT ? " (chụp quá nhanh, thử lại sau 1 giây)"
                        : code == ERROR_TAKE_SCREENSHOT_SECURE_WINDOW ? " (app này chặn chụp màn hình)" : "";
                fail.set("mã lỗi " + code + why);
                latch.countDown();
            }
        });
        try { latch.await(8, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        if (out.get() == null) err.append("Không chụp được màn hình: ").append(fail.get() == null ? "quá thời gian" : fail.get());
        return out.get();
    }
}
