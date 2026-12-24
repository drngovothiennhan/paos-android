package com.drtamphuc.aiteam;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import com.drtamphuc.aiteam.os.ui.BongRobot;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.graphics.Bitmap;
import android.content.SharedPreferences;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Bóng Trợ Lý Tương Tác AI Team (Android):
 * - Kéo thả 60fps + hít mép mượt mà (ValueAnimator), kéo xuống đáy để ẩn
 * - Hiển thị chấm thông báo & bong bóng xem trước khi AI trả lời xong / tới lịch nhắc
 * - Chạm bóng -> Mở khung Trợ lý tương tác nổi ngay trên ứng dụng đang dùng (chat, nói lệnh, đọc giọng nói TTS, nhớ 00:00, chụp màn hình, mở PC)
 */
public class FloatingBubbleService extends Service {
    public static final String ACTION_STOP = "com.drtamphuc.aiteam.STOP_BUBBLE";
    public static final String ACTION_EXPAND = "com.drtamphuc.aiteam.EXPAND_BUBBLE";
    public static final String ACTION_INCOMING = "com.drtamphuc.aiteam.INCOMING_BUBBLE";
    public static final String ACTION_VIEN = "com.drtamphuc.aiteam.VIEN_BUBBLE";
    public static final String PREF = "bong_chat";
    /** Chế độ bóng: luon (luôn hiện khi đã bật), khi_co_tb (chỉ hiện khi có thông báo), tat. */
    public static final String CHE_DO_LUON = "luon", CHE_DO_KHI_CO_TB = "khi_co_tb", CHE_DO_TAT = "tat";
    private static final long TU_TAT_MS = 120_000L;
    private static final String CH_ID = "paos_bong_an";
    public static volatile boolean isRunning = false;
    private static volatile FloatingBubbleService self;

    private WindowManager wm;
    private Handler mainHandler;
    private ScheduledExecutorService poller;

    // 1. Bóng nổi + chấm báo mới
    private FrameLayout orbContainer;
    private TextView orbBadge;
    private ImageView orbImg;
    private ImageView panelRobot;
    private Runnable stopWatchingRobot;
    private Bitmap[] orbFrames;
    private int orbFrame = 0;
    private String orbExpr = "VUI";
    private int unread = 0;
    /** Tin PAOS đã báo trên bóng mà chưa mở: chạm robot là thấy lại đủ, không mất theo viên tin. */
    private final java.util.LinkedHashMap<String, Object[]> choXem = new java.util.LinkedHashMap<>();
    private static String khoaTin(String title, String body, long sid) { return sid > 0 ? "id:" + sid : title + "|" + body; }

    /** Người dùng đã xem ({@code soTin} < 0) hoặc đã đọc/xoá {@code soTin} tin: số trên robot giảm theo. */
    public static void daXemThongBao(int soTin) {
        FloatingBubbleService s = self;
        if (s == null) return;
        s.mainHandler.post(() -> {
            s.unread = soTin < 0 ? 0 : Math.max(0, s.unread - soTin);
            if (s.unread == 0) s.choXem.clear();
            s.veSo();
        });
    }
    public static boolean dangChay() { return self != null; }

    /** Số thật lấy từ hộp thông báo, cùng nguồn với linh vật trên thẻ: hai nơi luôn hiện cùng một số. */
    public static void datSo(int so) {
        FloatingBubbleService s = self;
        if (s == null) return;
        s.mainHandler.post(() -> { s.unread = Math.max(0, so); if (s.unread == 0) s.choXem.clear(); s.veSo(); });
    }
    private void veSo() {
        if (orbBadge == null) return;
        if (unread > 0) orbBadge.setText(unread > 99 ? "99+" : String.valueOf(unread));
        orbBadge.setVisibility(unread > 0 && !panelExpanded ? View.VISIBLE : View.GONE);
    }
    private WindowManager.LayoutParams orbParams;

    // 2. Vùng kéo xuống đáy để ẩn bóng
    private TextView dismissView;
    private WindowManager.LayoutParams dismissParams;
    private boolean dismissVisible = false;

    // 3. Bong bóng thông báo trượt cạnh bóng nổi
    private LinearLayout notifPill;
    // Viên thuốc sống kiểu Dynamic Island: hiện cạnh bóng khi PAOS đang chạy việc.
    private TextView liveIsland;
    // Viên nổi: số liệu lần hỏi gần nhất, loại đang hiện, loại sếp đã vuốt thu gọn (hiện lại khi đổi loại hoặc số).
    private int vienDangLam, vienChoDuyet;
    private String vienLoai, vienKhoa = "";
    // Giữ qua các lần bật/tắt dịch vụ: viên sếp đã vuốt bỏ không hiện lại cho tới khi trạng thái đổi.
    private static volatile String vienThuGon;
    private String vienXong, vienXongDich; private long vienXongLuc;
    private final Runnable vienTick = this::lamMoiVien;
    private WindowManager.LayoutParams islandParams;
    private boolean islandVisible = false;
    private View notifStatusDot;
    private TextView notifTitleTv;
    private TextView notifBodyTv;
    private TextView notifActionTv;
    private WindowManager.LayoutParams notifParams;
    private boolean notifVisible = false;
    private String pillTarget = "";   // nơi mở khi chạm bong bóng thông báo ("" = khung trợ lý)
    private long pillServerId = 0L;   // id thông báo server để đánh dấu đã xem + gỡ trên thanh trạng thái
    private long pillHideMs = 12000L; // việc chờ duyệt giữ lâu hơn để sếp kịp chạm

    // 4. Khung Trợ lý tương tác nổi ngay trên ứng dụng đang mở
    private FrameLayout panelRoot;
    private WindowManager.LayoutParams panelParams;
    private LinearLayout panelCard;   // thẻ trợ lý (để làm hiệu ứng phóng ra / thu vào)
    private LinearLayout notifBox;    // danh sách thông báo MXH ngay trong bóng chat
    private ScrollView notifScroll;   // vùng cuộn có chiều cao tối đa cho notifBox
    private boolean panelAttached = false;
    private boolean panelExpanded = false;
    private TextView panelSubTv;
    private View guiBtn;          // chỉ hiện khi đã có chữ, lúc trống thì chỗ đó là micro
    private View ngheBtn;         // "Nghe lại": chỉ hiện khi đã có câu trả lời
    private View dauCho;          // ba chấm nhấp nhô trong lúc chờ trả lời
    private String nhacToi = "";  // việc sắp tới, một dòng nhỏ; trống thì không chiếm chỗ
    private TextView panelSummaryTv;
    private LinearLayout chatFeed;
    private ScrollView chatScroll;
    private EditText panelInput;
    private ImageView voiceBtn;
    private com.drtamphuc.aiteam.os.ui.BongMau mau;   // màu theo bộ giao diện đang chọn
    private final ArrayList<String[]> nhatKyChat = new ArrayList<>(); // giữ hội thoại khi dựng lại khung vì đổi giao diện

    // Trạng thái hội thoại & giọng nói
    private String lastSeenJobId = "";
    private String lastAiReply = "";
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private SpeechRecognizer speechRecognizer;
    private boolean isListening = false;

    /** Giấu bóng trong lúc chụp để không che nội dung. Trả false khi không có bóng nào đang hiện. */
    public static boolean anTam(boolean an) {
        FloatingBubbleService s = self;
        if (s == null || s.orbContainer == null || s.mainHandler == null) return false;
        s.mainHandler.post(() -> { try { s.orbContainer.setAlpha(an ? 0f : 1f); if (s.liveIsland != null) s.liveIsland.setAlpha(an ? 0f : 1f); if (s.notifPill != null) s.notifPill.setAlpha(an ? 0f : 1f); } catch (Exception ignored) { } });
        return true;
    }

    public static String cheDo(Context c) {
        return c.getSharedPreferences(PREF, MODE_PRIVATE).getString("che_do", CHE_DO_LUON);
    }

    public static void datCheDo(Context c, String cheDo) {
        c.getSharedPreferences(PREF, MODE_PRIVATE).edit().putString("che_do", cheDo).apply();
    }

    /** Bóng robot sẽ hiện tin này không (chế độ bật, có quyền nổi, chưa bị tắt tay). Có thì thanh trạng thái không bật nổi trùng. */
    public static boolean seHienBong(Context c) {
        try {
            Context app = c.getApplicationContext();
            String cd = cheDo(app);
            if (CHE_DO_TAT.equals(cd)) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(app)) return false;
            return !(CHE_DO_LUON.equals(cd) && !isRunning);
        } catch (Throwable t) { return false; }
    }

    /** Có thông báo mới (từ máy chủ, từ app MXH, việc chờ duyệt): bóng robot hiện ra/nhảy lên ngay, không chờ vòng hỏi. */
    public static void incoming(Context c, String title, String body, boolean urgent) {
        incoming(c, title, body, urgent, "");
    }

    /**
     * target: nơi mở khi chạm vào bong bóng — "pkg:<tên gói>" (mở app gốc, ví dụ Zalo/Facebook),
     * "aiteam://os/inbox" (hộp thông báo), "aiteam://os/duyet" (màn Duyệt). Rỗng = mở khung trợ lý như cũ.
     */
    public static void incoming(Context c, String title, String body, boolean urgent, String target) {
        incoming(c, title, body, urgent, target, 0L);
    }

    public static void incoming(Context c, String title, String body, boolean urgent, String target, long serverId) {
        try {
            Context app = c.getApplicationContext();
            String cd = cheDo(app);
            if (CHE_DO_TAT.equals(cd)) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(app)) return;
            if (CHE_DO_LUON.equals(cd) && !isRunning) return; // sếp đã tắt bóng bằng tay: không tự bật lại
            // PAOS đang mở trước mặt: tin đã có trong app, không nổi bóng đè lên giao diện (trừ nút Thử bóng robot trong Cài đặt).
            if (com.drtamphuc.aiteam.os.ThongBaoDedup.getAppDangMo() && (title == null || !title.startsWith("PAOS: thử"))) return;
            Intent i = new Intent(app, FloatingBubbleService.class).setAction(ACTION_INCOMING)
                    .putExtra("title", title == null ? "" : title).putExtra("body", body == null ? "" : body).putExtra("urgent", urgent)
                    .putExtra("target", target == null ? "" : target)
                    .putExtra("tbId", serverId);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) app.startForegroundService(i); else app.startService(i);
        } catch (Throwable ignored) { }
    }

    /**
     * Rời PAOS ở chế độ "Chỉ khi có thông báo": đang ghi âm, có việc chờ duyệt hoặc AI đang làm thì gọi bóng ra kèm viên trạng thái.
     * Không có gì đang diễn ra thì không hiện gì. Chế độ "Luôn hiện" đã có dịch vụ chạy sẵn nên bỏ qua.
     */
    public static void roiApp(Context c) {
        try {
            final Context app = c.getApplicationContext();
            if (self != null || !CHE_DO_KHI_CO_TB.equals(cheDo(app))) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(app)) return;
            com.drtamphuc.aiteam.os.record.RecorderService.State st = com.drtamphuc.aiteam.os.record.RecorderService.Companion.getState().getValue();
            if (st != null) {
                if (!khoaVien(com.drtamphuc.aiteam.os.VienNoi.GHI_AM, st, 0, 0, null).equals(vienThuGon)) goiVien(app, 0, 0);
                return;
            }
            PowerManager pm = (PowerManager) app.getSystemService(POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return;
            new Thread(() -> {
                JSONObject o = WidgetApiClient.fetchSummaryJson(app);
                if (o == null || self != null || com.drtamphuc.aiteam.os.ThongBaoDedup.getAppDangMo()) return;
                int lam = com.drtamphuc.aiteam.os.VienNoi.demDangLam(app, o.optInt("runningCount", 0)), cho = o.optInt("choDuyetCount", 0);
                String loai = com.drtamphuc.aiteam.os.VienNoi.loai(-1, cho, lam);
                if (com.drtamphuc.aiteam.os.VienNoi.conSong(loai, khoaVien(loai, null, cho, lam, null), vienThuGon)) goiVien(app, lam, cho);
            }, "paos-vien").start();
        } catch (Throwable ignored) { }
    }

    private static void goiVien(Context app, int lam, int cho) {
        try {
            Intent i = new Intent(app, FloatingBubbleService.class).setAction(ACTION_VIEN).putExtra("lam", lam).putExtra("cho", cho);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) app.startForegroundService(i); else app.startService(i);
        } catch (Throwable ignored) { }
    }

    /** Khoá của trạng thái đang hiện: đổi lần ghi âm, đổi số việc hoặc đổi tin là khoá khác, viên đã vuốt bỏ được hiện lại. */
    private static String khoaVien(String loai, com.drtamphuc.aiteam.os.record.RecorderService.State st, int cho, int lam, String xong) {
        return loai + ":" + (com.drtamphuc.aiteam.os.VienNoi.GHI_AM.equals(loai) ? String.valueOf(st == null ? 0 : st.getStartedElapsed())
                : com.drtamphuc.aiteam.os.VienNoi.CHO_DUYET.equals(loai) ? String.valueOf(cho)
                : com.drtamphuc.aiteam.os.VienNoi.DANG_LAM.equals(loai) ? String.valueOf(lam) : String.valueOf(xong));
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mainHandler = new Handler(Looper.getMainLooper());
        self = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        // Callback có thể chạy ngay trong hàm dựng, lúc biến tts chưa gán xong → dùng mảng tham chiếu + chạy lại trên luồng chính.
        final TextToSpeech[] ref = new TextToSpeech[1];
        ref[0] = new TextToSpeech(this, status -> mainHandler.post(() -> {
            TextToSpeech t = ref[0];
            if (status != TextToSpeech.SUCCESS || t == null) return;
            try {
                int r = t.setLanguage(new Locale("vi", "VN"));
                ttsReady = (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED);
            } catch (Exception ignored) { ttsReady = false; }
        }));
        tts = ref[0];
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {
                mainHandler.post(() -> {
                    if (self == FloatingBubbleService.this && !isListening) datBieuCam("NOI", 0);
                });
            }
            @Override public void onDone(String id) { finishSpeaking(); }
            @Override public void onError(String id) { finishSpeaking(); }
            @Override public void onStop(String id, boolean interrupted) { finishSpeaking(); }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startBubbleForeground();
        if (orbContainer == null) {
            createOrbOverlay();
            createDismissZone();
            createNotifPill();
            createLiveIsland();
            createInteractivePanel();
            startSummaryPoller();
        }
        isRunning = true;
        // Dịch vụ có thể được dựng lại khi PAOS đang ở trước (cập nhật app, hệ thống khởi động lại): phải giấu ngay từ đầu.
        dongBoHienBong();
        if (intent != null && ACTION_EXPAND.equals(intent.getAction())) {
            mainHandler.post(this::expandPanel);
        }
        if (intent != null && ACTION_INCOMING.equals(intent.getAction())) {
            final String t = intent.getStringExtra("title"), b = intent.getStringExtra("body");
            final boolean urgent = intent.getBooleanExtra("urgent", false);
            final String target = intent.getStringExtra("target");
            xuLyThongBao(t, b, urgent, target, intent.getLongExtra("tbId", 0L));
        } else {
            if (intent != null && ACTION_VIEN.equals(intent.getAction()))
                updateLiveIsland(intent.getIntExtra("lam", 0), intent.getIntExtra("cho", 0));
            datLichTuTat();
        }
        return CHE_DO_KHI_CO_TB.equals(cheDo(this)) ? START_NOT_STICKY : START_STICKY;
    }

    private int overlayWindowType() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private void startBubbleForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            // Sếp dặn 20/12: không để dòng "Bóng trợ lý đang bật" hiện trên thanh trạng thái. Android bắt buộc dịch vụ nổi có
            // thông báo, nên dùng kênh MIN: không biểu tượng trên thanh trạng thái, không nổi, thu gọn cuối ngăn thông báo.
            try { nm.deleteNotificationChannel("aiteam_bubble_ch"); } catch (Exception ignored) { }
            NotificationChannel ch = new NotificationChannel(CH_ID, "Bóng Trợ Lý PAOS (ẩn)", NotificationManager.IMPORTANCE_MIN);
            ch.setDescription("Bắt buộc để bóng trợ lý chạy; đã ẩn khỏi thanh trạng thái");
            ch.setShowBadge(false);
            ch.enableVibration(false);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
        Intent stopIntent = new Intent(this, FloatingBubbleService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 201, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent expandIntent = new Intent(this, FloatingBubbleService.class);
        expandIntent.setAction(ACTION_EXPAND);
        PendingIntent expandPi = PendingIntent.getService(this, 202, expandIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CH_ID)
                : new Notification.Builder(this);
        nb.setSmallIcon(R.mipmap.ic_launcher)
          .setContentTitle("Bóng trợ lý")
          .setShowWhen(false)
          .setPriority(Notification.PRIORITY_MIN)
          .setContentIntent(expandPi)
          .addAction(new Notification.Action.Builder(null, "Mở nhanh", expandPi).build())
          .addAction(new Notification.Action.Builder(null, "Tắt bóng", stopPi).build())
          .setOngoing(true);

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(9101, nb.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(9101, nb.build());
        }
    }

    private Typeface phong(boolean dam) {
        try {
            Typeface t = androidx.core.content.res.ResourcesCompat.getFont(this, dam ? R.font.bvp_semibold : R.font.bvp_regular);
            if (t != null) return t;
        } catch (Throwable ignored) { }
        return dam ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    private void chu(TextView v, float co, int mauChu, boolean dam) {
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, co * mau.co);
        v.setTextColor(mauChu);
        v.setTypeface(phong(dam));
        v.setIncludeFontPadding(false);
        v.setLineSpacing(0f, 1.18f);
    }

    private GradientDrawable nen(int mauNen, float bo) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(mauNen);
        g.setCornerRadius(dp(Math.round(bo > 900 || bo < 6 ? bo : bo * mau.heBo)));
        return g;
    }

    private GradientDrawable nenChinh(float bo) {
        return nen(mau.chinh, bo);
    }

    /** Mặt kính theo bộ giao diện; bo tính bằng dp. */
    private com.drtamphuc.aiteam.os.ui.KinhLong kinh(float bo, float duc) {
        return new com.drtamphuc.aiteam.os.ui.KinhLong(mau, getResources().getDisplayMetrics().density, dp(Math.round(bo > 900 ? bo : bo * mau.heBo)), duc);
    }

    /** Mặt bóng: tròn kính, vuông bo hoặc ấn triện tuỳ bộ giao diện; vòng ngoài chuyển sắc để nổi trên mọi nền. */
    private android.graphics.drawable.Drawable nenBong() {
        boolean vuong = mau.kieu == com.drtamphuc.aiteam.os.ui.IconStyle.SOLID_PRO;
        GradientDrawable vong = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{mau.phu, mau.chinh});
        vong.setCornerRadius(vuong ? dp(17) : dp(999));
        android.graphics.drawable.LayerDrawable l = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{vong,
                new com.drtamphuc.aiteam.os.ui.KinhLong(mau, getResources().getDisplayMetrics().density, dp(vuong ? 15 : 999), 0.9f)});
        int v = Math.max(1, dp(3) / 2);
        l.setLayerInset(1, v, v, v, v);
        return l;
    }

    /** Đổi bộ giao diện, sáng/tối hoặc cỡ chữ trong app: dựng lại thẻ tin, viên và khung (khi khung không mở), giữ hội thoại. */
    private void theoGiaoDien() {
        if (orbContainer == null || panelExpanded || panelAttached) return;
        com.drtamphuc.aiteam.os.ui.BongMau moi = com.drtamphuc.aiteam.os.ui.BongMau.lay(this);
        if (mau != null && moi.dau.equals(mau.dau)) return;
        mau = moi;
        goNotifPill();
        goLiveIsland();
        orbImg.setBackground(nenBong());
        createNotifPill();
        createLiveIsland();
        String dangGo = panelInput == null ? "" : panelInput.getText().toString();
        createInteractivePanel();
        panelInput.setText(dangGo);
        for (String[] x : nhatKyChat) themBong(x[0], x[1], "1".equals(x[2]), false);
        for (TextView a : panelAlerts.values()) toTin(a);
        lamMoiVien();
    }

    private void toTin(TextView row) {
        chu(row, 14f, mau.chu, false);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setBackground(nen(mau.nhat, 18));
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        try { theoGiaoDien(); } catch (Throwable ignored) { }
    }

    private void createOrbOverlay() {
        mau = com.drtamphuc.aiteam.os.ui.BongMau.lay(this);
        int sizePx = dp(72);
        orbContainer = new FrameLayout(this);

        // Robot đồng bộ với app và widget: cùng kiểu mặt sếp chọn, đổi biểu cảm theo việc đang xảy ra.
        // Vòng chuyển sắc ôm mặt tròn: nổi rõ trên cả màn hình sáng lẫn tối.
        orbImg = new ImageView(this);
        orbImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        orbImg.setPadding(dp(2), dp(2), dp(2), dp(2));
        orbImg.setBackground(nenBong());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) orbImg.setElevation(dp(6));
        FrameLayout.LayoutParams orbLp = new FrameLayout.LayoutParams(dp(60), dp(60));
        orbLp.gravity = Gravity.CENTER;
        orbContainer.addView(orbImg, orbLp);
        if (stopWatchingRobot == null) stopWatchingRobot = BongRobot.theoDoi(this, this::renderRobot);
        datBieuCam("VUI", 0);

        // Chấm đỏ báo có phản hồi / thông báo mới
        orbBadge = new TextView(this);
        orbBadge.setText("1");
        orbBadge.setTextColor(Color.WHITE);
        // Cỡ cố định: chữ hệ thống phóng lớn cũng không tràn khỏi chấm.
        orbBadge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        orbBadge.setIncludeFontPadding(false);
        orbBadge.setMaxLines(1);
        orbBadge.setMinWidth(dp(23));
        orbBadge.setPadding(dp(6), 0, dp(6), 0);
        orbBadge.setTypeface(phong(true));
        orbBadge.setGravity(Gravity.CENTER);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(12));
        badgeBg.setColor(Color.parseColor("#D92D20"));
        badgeBg.setStroke(dp(2), Color.WHITE);
        orbBadge.setBackground(badgeBg);
        // Mặt bóng có độ nổi: số phải nổi cao hơn, nếu không Android vẽ mặt đè lên số.
        orbBadge.setElevation(dp(8));
        orbBadge.setOutlineProvider(null);
        orbBadge.setVisibility(View.GONE);
        FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, dp(23));
        bLp.gravity = Gravity.TOP | Gravity.END;
        orbContainer.addView(orbBadge, bLp);

        orbParams = new WindowManager.LayoutParams(
                sizePx, sizePx, overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        orbParams.gravity = Gravity.TOP | Gravity.START;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        orbParams.x = dm.widthPixels - sizePx - dp(2);
        orbParams.y = dm.heightPixels / 3;

        orbContainer.setContentDescription("Mở trợ lý PAOS");
        orbContainer.setFocusable(true);
        orbContainer.setOnClickListener(v -> {
            hideNotifPill();
            expandPanel();
        });
        orbContainer.setOnTouchListener(new View.OnTouchListener() {
            private int initX, initY;
            private float touchX, touchY;
            private boolean dragged;
            // Vận tốc tính từ tọa độ màn hình (không dùng tọa độ cục bộ vì bóng đang di chuyển)
            private long lastT;
            private float lastRx, lastRy, vx, vy;

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                DisplayMetrics m = getResources().getDisplayMetrics();
                long now = ev.getEventTime();
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        cancelOrbAnim();
                        datLichTuTat();
                        initX = orbParams.x;
                        initY = orbParams.y;
                        touchX = ev.getRawX();
                        touchY = ev.getRawY();
                        lastRx = touchX; lastRy = touchY; lastT = now;
                        vx = 0f; vy = 0f;
                        dragged = false;
                        v.animate().scaleX(0.9f).scaleY(0.9f).setInterpolator(new DecelerateInterpolator()).setDuration(110).start();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dtMs = Math.max(1, now - lastT);
                        vx = 0.6f * vx + 0.4f * ((ev.getRawX() - lastRx) / dtMs * 1000f);
                        vy = 0.6f * vy + 0.4f * ((ev.getRawY() - lastRy) / dtMs * 1000f);
                        lastRx = ev.getRawX(); lastRy = ev.getRawY(); lastT = now;
                        int dx = (int) (ev.getRawX() - touchX);
                        int dy = (int) (ev.getRawY() - touchY);
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) {
                            if (!dragged) {
                                dragged = true;
                                hideNotifPill();
                                showDismissZone(true);
                            }
                        }
                        if (dragged && wm != null) {
                            orbParams.x = Math.max(-dp(4), Math.min(initX + dx, m.widthPixels - sizePx + dp(4)));
                            orbParams.y = Math.max(dp(26), Math.min(initY + dy, m.heightPixels - sizePx - dp(12)));
                            scheduleOrbLayout();
                            updateDismissHighlight(orbParams.y > m.heightPixels - dp(125));
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().scaleX(1f).scaleY(1f).setInterpolator(LO_XO).setDuration(420).start();
                        showDismissZone(false);
                        if (ev.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
                        if (!dragged) {
                            v.performClick();
                        } else if (orbParams.y > m.heightPixels - dp(125)) {
                            vienThuGon = vienKhoa;
                            Toast.makeText(FloatingBubbleService.this, "Đã ẩn Bóng Trợ Lý PAOS", Toast.LENGTH_SHORT).show();
                            stopSelf();
                        } else {
                            snapOrb(vx, vy, m);
                        }
                        return true;
                }
                return false;
            }
        });

        orbContainer.setAlpha(0f);
        orbContainer.setScaleX(0.75f);
        orbContainer.setScaleY(0.75f);
        wm.addView(orbContainer, orbParams);
        orbContainer.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator(2.0f)).start();
    }

    /** Lò xo tắt dần: đi nhanh lúc đầu, quá đích một chút rồi êm về chỗ. */
    static final android.view.animation.Interpolator LO_XO = t -> t >= 1f ? 1f : (float) (1 - Math.exp(-7 * t) * Math.cos(6 * t));
    private ValueAnimator orbAnim;
    private boolean orbLayoutQueued;
    /** Cập nhật vị trí bóng tối đa một lần mỗi khung hình (tránh gọi hệ thống nhiều lần giữa các khung → giật). */
    private final Choreographer.FrameCallback orbLayoutFrame = frameTimeNanos -> {
        orbLayoutQueued = false;
        if (wm != null && orbContainer != null && orbContainer.isAttachedToWindow()) {
            try { wm.updateViewLayout(orbContainer, orbParams); } catch (Exception ignored) {}
        }
    };

    private void scheduleOrbLayout() {
        if (orbLayoutQueued) return;
        orbLayoutQueued = true;
        Choreographer.getInstance().postFrameCallback(orbLayoutFrame);
    }

    private void cancelOrbAnim() {
        if (orbAnim != null) { orbAnim.cancel(); orbAnim = null; }
    }

    /** Thả tay: bóng trượt theo đà (quán tính) rồi hít vào mép gần nhất, giống Zalo/Messenger. */
    private void snapOrb(float vx, float vy, DisplayMetrics m) {
        int sz = orbParams.width;            // kích thước bóng (sizePx của createOrb)
        int minY = dp(26);
        int maxY = m.heightPixels - sz - dp(12);
        int fromX = orbParams.x;
        int fromY = orbParams.y;
        float projX = fromX + vx * 0.18f;   // đích dự đoán theo đà vuốt
        float projY = fromY + vy * 0.18f;
        int toX = (projX + sz / 2f < m.widthPixels / 2f) ? 0 : (m.widthPixels - sz);
        int toY = (int) Math.max(minY, Math.min(projY, maxY));
        float dist = Math.abs(toX - fromX) + Math.abs(toY - fromY);
        long dur = (long) Math.max(380f, Math.min(620f, 360f + dist * 0.2f));
        animateOrb(fromX, toX, fromY, toY, dur);
    }

    private void animateOrb(int fx, int tx, int fy, int ty, long durMs) {
        cancelOrbAnim();
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(durMs);
        va.setInterpolator(LO_XO);
        va.addUpdateListener(anim -> {
            float f = (Float) anim.getAnimatedValue();
            orbParams.x = Math.round(fx + (tx - fx) * f);
            orbParams.y = Math.round(fy + (ty - fy) * f);
            scheduleOrbLayout();
        });
        orbAnim = va;
        va.start();
    }

    private final Runnable animRunnable = new Runnable() {
        @Override public void run() {
            if (orbImg == null || orbFrames == null) return;
            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            boolean visible = panelExpanded || (orbContainer != null && orbContainer.getVisibility() == View.VISIBLE);
            if (visible && BongRobot.hieuUng(FloatingBubbleService.this)
                    && (power == null || (power.isInteractive() && !power.isPowerSaveMode()))) {
                orbFrame = (orbFrame + 1) % orbFrames.length;
                showRobotFrame();
            } else if (visible && orbFrame != 0) {
                orbFrame = 0;
                showRobotFrame();
            }
            mainHandler.postDelayed(this, visible ? orbDelay() : 1500L);
        }
    };
    private final Runnable veVuiRunnable = () -> datBieuCam("VUI", 0);

    private static final long[] NHIP_MAT = {2600L, 1400L, 700L, 1700L, 1300L, 130L, 750L, 2200L};

    private long orbDelay() {
        if ("NGHE".equals(orbExpr) || "NOI".equals(orbExpr)) return 180L;
        // Nhịp như người: nhìn yên vài giây, liếc nhẹ, chớp mắt thật nhanh.
        return orbFrames != null && orbFrames.length == NHIP_MAT.length ? NHIP_MAT[orbFrame] : 450L;
    }

    private void showRobotFrame() {
        if (orbImg != null) orbImg.setImageBitmap(orbFrames[orbFrame]);
        if (panelRobot != null) panelRobot.setImageBitmap(orbFrames[orbFrame]);
    }

    private void renderRobot() {
        if (orbImg == null) return;
        try {
            orbFrames = BongRobot.khung(this, orbExpr, dp(62));
            orbFrame = 0;
            showRobotFrame();
        } catch (Exception ignored) { }
        mainHandler.removeCallbacks(animRunnable);
        mainHandler.postDelayed(animRunnable, orbDelay());
    }

    /** Đổi biểu cảm ngay. Hẹn quay về vui khi phản ứng chỉ cần kéo dài ít giây. */
    private void datBieuCam(String bieuCam, long veVuiSau) {
        if (!bieuCam.equals(orbExpr) || orbFrames == null) {
            orbExpr = bieuCam;
            renderRobot();
        }
        mainHandler.removeCallbacks(veVuiRunnable);
        if (veVuiSau > 0) mainHandler.postDelayed(veVuiRunnable, veVuiSau);
    }

    private void finishSpeaking() {
        mainHandler.post(() -> {
            if (self == this && "NOI".equals(orbExpr)) datBieuCam("VUI", 0);
        });
    }

    /** Toàn văn thông báo đang hiện trên bong bóng (bong bóng chỉ đủ chỗ vài dòng). */
    private String pillTitle = "", pillBody = "";

    private android.animation.ObjectAnimator orbShake;
    private final java.util.LinkedHashMap<String, TextView> panelAlerts = new java.util.LinkedHashMap<>();

    private void stopShake() {
        if (orbShake != null) { orbShake.cancel(); orbShake = null; }
        if (orbImg != null) orbImg.setRotation(0f);
    }

    /** Nguồn duy nhất quyết định bóng hiện hay ẩn: đang ở trong PAOS hoặc khung trợ lý đang mở thì ẩn. */
    private int hienBong() {
        return panelExpanded || com.drtamphuc.aiteam.os.ThongBaoDedup.getAppDangMo() ? View.GONE : View.VISIBLE;
    }

    private void dongBoHienBong() {
        if (orbContainer != null) orbContainer.setVisibility(hienBong());
        if (notifPill != null && com.drtamphuc.aiteam.os.ThongBaoDedup.getAppDangMo()) notifPill.setVisibility(View.GONE);
        if (liveIsland != null && com.drtamphuc.aiteam.os.ThongBaoDedup.getAppDangMo()) liveIsland.setVisibility(View.GONE);
    }

    private void xuLyThongBao(String title, String body, boolean urgent, String target, long sid) {
        if (orbContainer == null) return;
        if (panelExpanded) {
            if (target != null && target.startsWith("pkg:")) {
                refreshNotifBox(true);
                notifScroll.scrollTo(0, 0);
            } else showPanelAlert(title, body, target, sid, false);
            return;
        }
        pillServerId = sid;
        pillTarget = target == null ? "" : target;
        pillHideMs = urgent ? 60000L : 12000L;
        if (com.drtamphuc.aiteam.os.VienNoi.laTinKetQua(pillTarget)) {
            vienXong = title == null ? "" : title; vienXongDich = pillTarget; vienXongLuc = android.os.SystemClock.elapsedRealtime();
        }
        unread++;
        if (orbBadge != null && !panelExpanded) {
            veSo();
            orbBadge.animate().cancel();
            orbBadge.setScaleX(0.4f); orbBadge.setScaleY(0.4f);
            orbBadge.animate().scaleX(1f).scaleY(1f).setInterpolator(LO_XO).setDuration(460).start();
        }
        try { com.drtamphuc.aiteam.os.widget.OsWidget.Companion.lamMoiTatCa(this); } catch (Throwable ignored) { }
        datBieuCam(urgent ? "BAO_DONG" : "NGAC_NHIEN", 15000);
        // Bóng đang bị ẩn (quá 2 phút không có thông báo) thì hiện lại ngay
        if (!panelExpanded && orbContainer.getVisibility() != View.VISIBLE) {
            orbContainer.setVisibility(View.VISIBLE);
            orbContainer.setScaleX(1f);
            orbContainer.setScaleY(1f);
            orbContainer.setAlpha(1f);
        }
        // Rung độc lập để không hủy hiệu ứng phóng/thu của bóng.
        stopShake();
        orbShake = android.animation.ObjectAnimator.ofFloat(orbImg, View.ROTATION, 0f, 9f, -7f, 4f, -2f, 0f);
        orbShake.setDuration(620);
        orbShake.start();
        String t = title == null ? "" : title.trim();
        String b = body == null ? "" : body.trim();
        pillTitle = t.isEmpty() ? "PAOS" : t;
        pillBody = b;
        if (!pillTarget.startsWith("pkg:")) {
            choXem.put(khoaTin(pillTitle, pillBody, sid), new Object[]{pillTitle, pillBody, pillTarget, sid});
            if (choXem.size() > 10) choXem.remove(choXem.keySet().iterator().next());
        }
        String goi = pillTarget.startsWith("pkg:") ? "Mở app ›"
                : pillTarget.contains("/duyet") ? "Duyệt ngay ›"
                : pillTarget.contains("/team") ? "Xem việc ›"
                : pillTarget.contains("/office") ? "Mở tệp ›"
                : b.length() > 120 ? "Đọc hết ›" : "Mở nhanh ›";
        showNotifPill(pillTitle, pillBody, goi, urgent);
        // Chỉ chế độ "chỉ khi có thông báo" mới đếm 2 phút rồi tự ẩn
        if (CHE_DO_KHI_CO_TB.equals(cheDo(this))) henAnBong();
    }

    /** Sau 2 phút kể từ thông báo gần nhất thì bóng tự ẩn; thông báo mới sẽ hiện lại bóng. */
    private void henAnBong() {
        mainHandler.removeCallbacks(tuTatRunnable);
        mainHandler.postDelayed(tuTatRunnable, TU_TAT_MS);
    }

    /** Chế độ "chỉ hiện khi có thông báo": chạm bóng thì gia hạn thêm 2 phút, không ai chạm thì bóng tự tắt. */
    private void datLichTuTat() {
        if (!CHE_DO_KHI_CO_TB.equals(cheDo(this))) return;
        mainHandler.removeCallbacks(tuTatRunnable);
        mainHandler.postDelayed(tuTatRunnable, TU_TAT_MS);
    }

    private final Runnable tuTatRunnable = () -> {
        // Chế độ "luôn hiện" không bao giờ tự ẩn bóng
        if (!CHE_DO_KHI_CO_TB.equals(cheDo(this))) return;
        if (panelExpanded || com.drtamphuc.aiteam.os.VienNoi.conSong(vienLoai, vienKhoa, vienThuGon)) { henAnBong(); return; }
        stopSelf();
    };

    private void createDismissZone() {
        dismissView = new TextView(this);
        dismissView.setText("Kéo xuống đây để ẩn bóng");
        dismissView.setTextColor(Color.WHITE);
        dismissView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        dismissView.setTypeface(Typeface.DEFAULT_BOLD);
        dismissView.setGravity(Gravity.CENTER);
        dismissView.setPadding(dp(18), dp(10), dp(18), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#CC1F2937"));
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), Color.parseColor("#66FFFFFF"));
        dismissView.setBackground(bg);

        dismissParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
        );
        dismissParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        dismissParams.y = dp(34);
    }

    private void showDismissZone(boolean show) {
        if (wm == null || dismissView == null) return;
        if (show && !dismissVisible) {
            try { wm.addView(dismissView, dismissParams); dismissVisible = true; } catch (Exception ignored) {}
        } else if (!show && dismissVisible) {
            try { wm.removeView(dismissView); dismissVisible = false; } catch (Exception ignored) {}
        }
    }

    private void updateDismissHighlight(boolean active) {
        if (dismissView == null) return;
        GradientDrawable bg = (GradientDrawable) dismissView.getBackground();
        if (bg != null) bg.setColor(Color.parseColor(active ? "#E6DC2626" : "#CC1F2937"));
    }

    private void createNotifPill() {
        notifPill = new LinearLayout(this);
        notifPill.setOrientation(LinearLayout.VERTICAL);
        notifPill.setPadding(dp(16), dp(13), dp(16), dp(13));
        notifPill.setBackground(kinh(24, 0.94f));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) notifPill.setElevation(dp(10));

        // Hàng đầu: chấm trạng thái PAOS + tiêu đề ngắn gọn
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        notifStatusDot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.parseColor("#34D399"));
        notifStatusDot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.rightMargin = dp(7);
        topRow.addView(notifStatusDot, dotLp);

        notifTitleTv = new TextView(this);
        chu(notifTitleTv, 14.5f, mau.chu, true);
        notifTitleTv.setMaxLines(1);
        notifTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        topRow.addView(notifTitleTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        notifPill.addView(topRow);

        // Tóm tắt nội dung
        notifBodyTv = new TextView(this);
        chu(notifBodyTv, 13.5f, mau.chuPhu, false);
        notifBodyTv.setMaxLines(3);
        notifBodyTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(4);
        notifPill.addView(notifBodyTv, bodyLp);

        // Nút mở nhanh nổi bật
        notifActionTv = new TextView(this);
        chu(notifActionTv, 13f, mau.trenChinh, true);
        notifActionTv.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable actBg = nenChinh(999);
        notifActionTv.setBackground(actBg);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(10);
        actLp.gravity = Gravity.END;
        notifPill.addView(notifActionTv, actLp);

        notifPill.setOnClickListener(v -> {
            v.setClickable(false);
            String tg = pillTarget;
            String ti = pillTitle, bo = pillBody;
            long sid = pillServerId;
            pillServerId = 0L;
            choXem.remove(khoaTin(ti, bo, sid));
            hideNotifPill();
            markAlertSeen(sid);
            // Tin MXH mở app gốc; việc chờ duyệt mở màn Duyệt. Còn lại (thông báo PAOS): mở khung trợ lý
            // và hiện toàn văn ngay đó, không nhảy sang Hộp thông báo (tin có thể chưa tải hoặc đã bị ẩn ở đó).
            if (tg != null && (tg.startsWith("pkg:") || tg.contains("/duyet") || tg.contains("/team") || tg.contains("/office"))) { openTarget(tg); return; }
            expandPanel();
            showPanelAlert(ti, bo, tg, sid, true);
        });

        DisplayMetrics dm = getResources().getDisplayMetrics();
        notifParams = new WindowManager.LayoutParams(
                Math.min(dp(280), dm.widthPixels - dp(88)),
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        notifParams.gravity = Gravity.TOP | Gravity.START;
    }

    private void createLiveIsland() {
        liveIsland = new TextView(this);
        chu(liveIsland, 13.5f, mau.chu, true);
        liveIsland.setMaxLines(1);
        liveIsland.setEllipsize(TextUtils.TruncateAt.END);
        liveIsland.setGravity(Gravity.CENTER_VERTICAL);
        liveIsland.setPadding(dp(16), dp(10), dp(16), dp(10));
        liveIsland.setBackground(kinh(999, 0.94f));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) liveIsland.setElevation(dp(8));
        liveIsland.setOnClickListener(v -> { hideLiveIsland(); openTarget(com.drtamphuc.aiteam.os.VienNoi.XONG.equals(vienLoai) && vienXongDich != null ? vienXongDich : com.drtamphuc.aiteam.os.VienNoi.dich(vienLoai)); });
        // Vuốt ngang viên → thu về bóng tròn (chạm vẫn mở như cũ).
        liveIsland.setOnTouchListener(new View.OnTouchListener() {
            float x0; boolean keo;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: x0 = e.getRawX(); keo = false; return false;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - x0;
                        if (Math.abs(dx) > dp(10)) { keo = true; v.setTranslationX(dx); v.setAlpha(Math.max(0.25f, 1f - Math.abs(dx) / Math.max(1f, v.getWidth()))); }
                        return keo;
                    case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                        if (!keo) return false;
                        float d = e.getRawX() - x0;
                        if (com.drtamphuc.aiteam.os.VienNoi.vuotThuGon(d, v.getWidth())) {
                            vienThuGon = vienKhoa;
                            if (Build.VERSION.SDK_INT >= 30) v.performHapticFeedback(android.view.HapticFeedbackConstants.GESTURE_END);
                            hideLiveIsland();
                        } else {
                            v.animate().translationX(0f).alpha(1f).setDuration(160).start();
                        }
                        return true;
                }
                return false;
            }
        });
        islandParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        islandParams.gravity = Gravity.TOP | Gravity.START;
    }

    /** Lần hỏi máy chủ mới: ghi số liệu rồi vẽ lại viên. */
    private void updateLiveIsland(int running, int choDuyet) {
        vienDangLam = running; vienChoDuyet = choDuyet;
        lamMoiVien();
    }

    /** Đang ghi âm / có việc chờ duyệt / AI đang làm: bóng nở thành viên thuốc trạng thái sống; hết thì thu về bóng tròn. */
    private void lamMoiVien() {
        if (mainHandler != null) mainHandler.removeCallbacks(vienTick);
        int giay = -1; boolean tamDung = false;
        com.drtamphuc.aiteam.os.record.RecorderService.State st = null;
        if (vienXong != null && android.os.SystemClock.elapsedRealtime() - vienXongLuc > TU_TAT_MS) vienXong = null;
        try {
            st = com.drtamphuc.aiteam.os.record.RecorderService.Companion.getState().getValue();
            if (st != null) { giay = st.giay(android.os.SystemClock.elapsedRealtime()); tamDung = st.getPaused(); }
        } catch (Throwable ignored) { }
        String loai = com.drtamphuc.aiteam.os.VienNoi.loai(giay, vienChoDuyet, vienDangLam, vienXong);
        String chu = com.drtamphuc.aiteam.os.VienNoi.noiDung(giay, tamDung, vienChoDuyet, vienDangLam, vienXong);
        vienLoai = loai;
        vienKhoa = khoaVien(loai, st, vienChoDuyet, vienDangLam, vienXong);
        // Đang ghi âm: đồng hồ chạy từng giây (chỉ khi đang hiện), dừng ghi là thôi.
        if (giay >= 0 && mainHandler != null) mainHandler.postDelayed(vienTick, 1000);
        if (wm == null || liveIsland == null || orbParams == null) return;
        boolean thuGon = vienKhoa.equals(vienThuGon);
        if (chu == null || thuGon || panelExpanded || notifVisible) { hideLiveIsland(); return; }
        android.text.SpannableString t = new android.text.SpannableString(chu);
        int mauDau = com.drtamphuc.aiteam.os.VienNoi.GHI_AM.equals(loai) ? (tamDung ? 0xFFE08A00 : 0xFFE5484D)
                : com.drtamphuc.aiteam.os.VienNoi.CHO_DUYET.equals(loai) ? 0xFFE08A00 : mau.chinh;
        t.setSpan(new android.text.style.ForegroundColorSpan(mauDau), 0, Math.min(2, chu.length()), 0);
        liveIsland.setText(t);
        liveIsland.setTranslationX(0f);
        DisplayMetrics m = getResources().getDisplayMetrics();
        boolean orbOnRight = (orbParams.x + dp(30) > m.widthPixels / 2);
        liveIsland.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int w = Math.min(liveIsland.getMeasuredWidth(), dp(230));
        islandParams.width = w;
        islandParams.x = orbOnRight ? Math.max(dp(8), orbParams.x - w - dp(6)) : (orbParams.x + orbParams.width - dp(2));
        islandParams.y = Math.max(dp(32), orbParams.y + dp(12));
        liveIsland.setPivotX(orbOnRight ? w : 0);
        liveIsland.setVisibility(com.drtamphuc.aiteam.os.ThongBaoDedup.getAppDangMo() ? View.GONE : View.VISIBLE);
        if (!islandVisible) {
            liveIsland.setAlpha(0f);
            liveIsland.setScaleX(0.3f);
            if (Build.VERSION.SDK_INT >= 30) liveIsland.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
            try { wm.addView(liveIsland, islandParams); islandVisible = true; } catch (Exception ignored) { return; }
            liveIsland.animate().alpha(1f).scaleX(1f).setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(0.8f)).start();
        } else {
            try { wm.updateViewLayout(liveIsland, islandParams); } catch (Exception ignored) {}
        }
    }

    private void hideLiveIsland() {
        if (wm == null || liveIsland == null || !islandVisible) return;
        liveIsland.animate().cancel();
        liveIsland.animate().alpha(0f).scaleX(0.3f).setDuration(180)
                .setInterpolator(new AccelerateInterpolator(1.4f))
                .withEndAction(this::goLiveIsland).start();
    }

    private void goLiveIsland() {
        if (wm != null && liveIsland != null && islandVisible) {
            try { wm.removeView(liveIsland); } catch (Exception ignored) {}
            islandVisible = false;
        }
    }

    private void showNotifPill(String title, String body, String actionLabel, boolean urgent) {
        hideLiveIsland();
        try { theoGiaoDien(); } catch (Throwable ignored) { }
        if (panelExpanded || wm == null || notifPill == null) return;
        DisplayMetrics m = getResources().getDisplayMetrics();
        boolean orbOnRight = (orbParams.x + dp(30) > m.widthPixels / 2);
        int pillW = Math.min(dp(280), m.widthPixels - dp(88));
        notifParams.width = pillW;
        notifParams.x = orbOnRight ? Math.max(dp(10), orbParams.x - pillW - dp(8)) : (orbParams.x + dp(64));
        notifParams.y = Math.max(dp(32), orbParams.y + dp(2));
        notifPill.setClickable(true);
        if (notifStatusDot != null && notifStatusDot.getBackground() instanceof GradientDrawable) {
            ((GradientDrawable) notifStatusDot.getBackground()).setColor(
                    Color.parseColor(urgent ? "#F87171" : "#34D399"));
        }
        if (notifTitleTv != null) notifTitleTv.setText(title);
        if (notifBodyTv != null) {
            if (body == null || body.isEmpty()) {
                notifBodyTv.setVisibility(View.GONE);
            } else {
                notifBodyTv.setVisibility(View.VISIBLE);
                notifBodyTv.setText(body);
            }
        }
        if (notifActionTv != null) notifActionTv.setText(actionLabel);
        notifPill.animate().cancel();
        if (!notifVisible) {
            // Trượt nhẹ từ phía bóng ra và hiện dần, như bong bóng tin của launcher.
            notifPill.setAlpha(0f);
            notifPill.setTranslationX(orbOnRight ? dp(14) : -dp(14));
            notifPill.setScaleX(0.92f); notifPill.setScaleY(0.92f);
            try { wm.addView(notifPill, notifParams); notifVisible = true; } catch (Exception ignored) {}
        } else {
            try { wm.updateViewLayout(notifPill, notifParams); } catch (Exception ignored) {}
        }
        notifPill.animate().alpha(1f).translationX(0f).scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator(2.0f)).start();
        mainHandler.removeCallbacks(hideNotifRunnable);
        mainHandler.postDelayed(hideNotifRunnable, pillHideMs);
    }

    /** Chạm bong bóng thông báo: mở đúng nơi chứa nội dung (app gốc hoặc màn PAOS), không mở khung trợ lý. */
    private void openTarget(String tg) {
        try {
            Intent it;
            if (tg.startsWith("pkg:")) {
                it = getPackageManager().getLaunchIntentForPackage(tg.substring(4));
                if (it == null) { expandPanel(); return; }
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            } else {
                it = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
                it.setAction(Intent.ACTION_VIEW);
                it.setData(Uri.parse(tg));
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            }
            startActivity(it);
        } catch (Exception e) {
            expandPanel();
        }
    }

    private final Runnable hideNotifRunnable = this::hideNotifPill;

    private void hideNotifPill() {
        if (wm == null || notifPill == null || !notifVisible) return;
        // Mờ dần rồi mới gỡ, không biến mất đột ngột.
        notifPill.animate().cancel();
        notifPill.animate().alpha(0f).scaleX(0.94f).scaleY(0.94f).setDuration(160)
                .setInterpolator(new AccelerateInterpolator(1.4f))
                .withEndAction(this::goNotifPill).start();
    }

    private void goNotifPill() {
        if (wm != null && notifPill != null && notifVisible) {
            try { wm.removeView(notifPill); } catch (Exception ignored) {}
            notifVisible = false;
            if (isRunning) lamMoiVien(); // thẻ tin vừa ẩn: viên trạng thái hiện lại ngay
        }
    }

    private void createInteractivePanel() {
        panelRoot = new FrameLayout(this) {
            // Nút Quay lại (Back) khi bóng chat đang mở: thu nhỏ về bóng, không thoát app đang dùng.
            @Override
            public boolean dispatchKeyEvent(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                    if (e.getAction() == KeyEvent.ACTION_UP) collapsePanel();
                    return true;
                }
                return super.dispatchKeyEvent(e);
            }
            @Override protected void onMeasure(int w, int h) {
                datCho(View.MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight(), View.MeasureSpec.getSize(h) - getPaddingTop() - getPaddingBottom());
                super.onMeasure(w, h);
            }
        };
        choKhung = com.drtamphuc.aiteam.os.ui.ChoKhung.doc(this);
        // Không phủ nền mờ toàn màn: lớp mờ này mờ dần chậm hơn khung chat nên gây cảm giác chớp màn khi thu lại
        panelRoot.setBackgroundColor(Color.TRANSPARENT);
        panelRoot.setOnClickListener(v -> collapsePanel());

        DisplayMetrics dm = getResources().getDisplayMetrics();
        // Bàn phím hoặc thanh điều hướng che đáy thì đẩy khung lên (chỉ khi hệ thống chưa tự chừa chỗ).
        panelRoot.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom());
            return in;
        });

        LinearLayout card = new KhungKeo(this);
        panelCard = card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), 0, dp(12), dp(12));
        card.setOnClickListener(v -> {}); // chặn bấm xuyên ra nền
        com.drtamphuc.aiteam.os.ui.KinhLong mat = kinh(32, com.drtamphuc.aiteam.os.ui.KinhMo.DUC);
        card.setBackground(mat);
        new com.drtamphuc.aiteam.os.ui.KinhMo(card, mat, dp(Math.round(32 * mau.heBo)));

        // Đầu khung: nắm để dời đi bất cứ đâu, chạm để thu, góc phải kéo để đổi cỡ
        FrameLayout tay = new FrameLayout(this);
        View vach = new View(this);
        vach.setBackground(nen(mau.vien, 3));
        FrameLayout.LayoutParams vLp = new FrameLayout.LayoutParams(dp(40), dp(5));
        vLp.gravity = Gravity.CENTER;
        tay.addView(vach, vLp);
        tay.setContentDescription("Thu gọn. Giữ và kéo để dời khung");
        tay.setOnClickListener(v -> collapsePanel());
        View goc = new com.drtamphuc.aiteam.os.ui.GocCo(this, mau.chuPhu);
        goc.setContentDescription("Đổi cỡ khung. Giữ lâu để về chỗ ban đầu");
        goc.setOnClickListener(v -> {
            boolean lon = choKhung.cao > 0;
            choKhung.rong = 0;
            choKhung.cao = lon ? 0 : Math.round(panelRoot.getHeight() * 0.82f / getResources().getDisplayMetrics().density);
            choKhung.neoTren = false; choKhung.lech = 10f; xepLai();
        });
        goc.setOnTouchListener(new KeoCo());
        FrameLayout.LayoutParams gLp = new FrameLayout.LayoutParams(dp(52), LinearLayout.LayoutParams.MATCH_PARENT);
        gLp.gravity = Gravity.END;
        tay.addView(goc, gLp);
        card.addView(tay, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)));

        // Việc sắp tới: một dòng chữ nhỏ, chỉ khi có
        panelSummaryTv = dongNho();
        card.addView(panelSummaryTv);

        // Tin mới và hội thoại chung một vùng co được: bàn phím mở thì vùng này nhường chỗ, ô nhắn luôn còn nguyên.
        LinearLayout giua = new LinearLayout(this);
        giua.setOrientation(LinearLayout.VERTICAL);
        giua.setGravity(Gravity.BOTTOM);
        card.addView(giua, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        notifScroll = cuonToiDa(Math.min(dp(300), dm.heightPixels * 38 / 100));
        notifBox = new LinearLayout(this);
        notifBox.setOrientation(LinearLayout.VERTICAL);
        notifScroll.addView(notifBox);
        giua.addView(notifScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        chatScroll = cuonToiDa(Math.min(dp(360), dm.heightPixels * 42 / 100));
        chatScroll.setVerticalScrollBarEnabled(false);
        chatScroll.setVerticalFadingEdgeEnabled(true);
        chatScroll.setFadingEdgeLength(dp(20));
        chatFeed = new LinearLayout(this);
        chatFeed.setOrientation(LinearLayout.VERTICAL);
        chatFeed.setPadding(dp(4), dp(4), dp(4), dp(4));
        chatScroll.addView(chatFeed);
        giua.addView(chatScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Trạng thái: chỉ hiện khi đang nghe hoặc có trục trặc
        panelSubTv = dongNho();
        card.addView(panelSubTv);

        // Gợi ý nhỏ, một màu
        HorizontalScrollView cuonGoiY = new HorizontalScrollView(this);
        cuonGoiY.setHorizontalScrollBarEnabled(false);
        LinearLayout hang = new LinearLayout(this);
        ngheBtn = goiY(R.drawable.lu_volume_2, "Nghe lại", v -> speakLastReply());
        ngheBtn.setVisibility(nhatKyChat.isEmpty() || lastAiReply.isEmpty() ? View.GONE : View.VISIBLE);
        hang.addView(ngheBtn);
        hang.addView(goiY(R.drawable.lu_file_text, "Đọc trang", v -> {
            AIAccessibilityService svc = AIAccessibilityService.get();
            if (svc == null) {
                Toast.makeText(FloatingBubbleService.this, "Bật Trợ năng PAOS trong Thiết bị → Điện thoại để đọc nhanh không cần chụp ảnh", Toast.LENGTH_LONG).show();
                return;
            }
            collapsePanel();
            mainHandler.postDelayed(() -> {
                String txt = svc.dumpScreen();
                expandPanel();
                if (txt == null || txt.trim().isEmpty()) {
                    addChatBubble("Lưu ý", "Không đọc được chữ trên màn hình hiện tại.", false);
                } else {
                    panelInput.setText("Tóm tắt và hỗ trợ nhanh nội dung màn hình sau:\n" + (txt.length() > 2600 ? txt.substring(0, 2600) : txt));
                    submitFromOverlay("ask");
                }
            }, 320);
        }));
        hang.addView(goiY(R.drawable.lu_may_anh, "Chụp hỏi", v -> {
            collapsePanel();
            Intent qa = new Intent(FloatingBubbleService.this, QuickAssistActivity.class);
            qa.putExtra("start_screen_capture", true);
            qa.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(qa);
        }));
        if (!com.drtamphuc.aiteam.os.Edition.INSTANCE.chuan(this))
            hang.addView(goiY(R.drawable.lu_monitor, "Máy tính", v -> openMainApp("https://ai.drtamphuc.com/#/pc")));
        cuonGoiY.addView(hang);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hLp.topMargin = dp(4);
        card.addView(cuonGoiY, hLp);

        // Ô nhắn: linh vật (chạm để mở PAOS), chữ, và một nút duy nhất đổi giữa micro và gửi
        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(6), dp(5), dp(5), dp(5));
        composer.setBackground(nen(mau.o, 28));
        panelRobot = new ImageView(this);
        panelRobot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        panelRobot.setContentDescription("Mở PAOS");
        panelRobot.setOnClickListener(v -> openMainApp("https://ai.drtamphuc.com/"));
        composer.addView(panelRobot, new LinearLayout.LayoutParams(dp(46), dp(46)));
        if (orbFrames != null) showRobotFrame();
        panelInput = new EditText(this);
        panelInput.setHint("Nhắn PAOS…");
        chu(panelInput, 16f, mau.chu, false);
        panelInput.setHintTextColor(mau.chuPhu);
        panelInput.setMaxLines(4);
        panelInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        panelInput.setPadding(dp(8), dp(11), dp(8), dp(11));
        panelInput.setBackground(null);
        composer.addView(panelInput, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout nut = new FrameLayout(this);
        voiceBtn = nutTron(R.drawable.lu_mic, "Nói", Color.TRANSPARENT, mau.chinh, 46, v -> toggleInlineVoice());
        guiBtn = nutTron(R.drawable.lu_arrow_up, "Gửi", mau.chinh, mau.trenChinh, 46, v -> submitFromOverlay("ask"));
        guiBtn.setVisibility(View.GONE);
        nut.addView(voiceBtn, new FrameLayout.LayoutParams(dp(46), dp(46)));
        nut.addView(guiBtn, new FrameLayout.LayoutParams(dp(46), dp(46)));
        composer.addView(nut);
        panelInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(android.text.Editable e) { doiNut(); }
        });
        LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cpLp.topMargin = dp(10);
        card.addView(composer, cpLp);
        gonKhung();

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        panelRoot.addView(card, cardLp);

        panelParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                0,
                PixelFormat.TRANSLUCENT
        );
        panelParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
    }

    private static final android.view.animation.Interpolator MEM = new android.view.animation.PathInterpolator(0.05f, 0.7f, 0.1f, 1f);

    private TextView dongNho() {
        TextView t = new TextView(this);
        chu(t, 13.5f, mau.chuPhu, false);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(dp(8), dp(2), dp(8), dp(8));
        t.setVisibility(View.GONE);
        return t;
    }

    private void trangThai(String t) {
        if (panelSubTv == null) return;
        if (t.contentEquals(panelSubTv.getText())) return;
        muot();
        panelSubTv.setText(t);
        panelSubTv.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Thứ gì trống thì không chiếm chỗ: việc sắp tới chỉ hiện khi chưa có tin và chưa trò chuyện. */
    private void gonKhung() {
        if (panelSummaryTv == null || chatFeed == null || notifBox == null) return;
        boolean co = !nhacToi.isEmpty() && chatFeed.getChildCount() == 0 && notifBox.getChildCount() == 0;
        panelSummaryTv.setText(nhacToi);
        panelSummaryTv.setVisibility(co ? View.VISIBLE : View.GONE);
    }

    /** Khung cao thấp theo nội dung: chuyển mềm thay vì nhảy. */
    private void muot() {
        if (!panelExpanded || panelCard == null || panelRoot == null || !panelRoot.isLaidOut() || !panelRoot.isAttachedToWindow()) return;
        android.transition.TransitionSet t = new android.transition.TransitionSet()
                .addTransition(new android.transition.ChangeBounds())
                .addTransition(new android.transition.Fade(android.transition.Fade.IN));
        t.setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER);
        t.setDuration(260).setInterpolator(MEM);
        android.transition.TransitionManager.beginDelayedTransition(panelRoot, t);
    }

    /** Có chữ thì nút là Gửi, trống hoặc đang nghe thì là micro. */
    private void doiNut() {
        if (guiBtn == null || voiceBtn == null || panelInput == null) return;
        boolean gui = !isListening && panelInput.getText().toString().trim().length() > 0;
        if (gui == (guiBtn.getVisibility() == View.VISIBLE)) return;
        View vao = gui ? guiBtn : voiceBtn, ra = gui ? voiceBtn : guiBtn;
        ra.animate().cancel(); vao.animate().cancel();
        ra.setVisibility(View.GONE);
        vao.setVisibility(View.VISIBLE);
        vao.setScaleX(0.6f); vao.setScaleY(0.6f); vao.setAlpha(0f);
        vao.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200).setInterpolator(MEM).start();
    }

    private com.drtamphuc.aiteam.os.ui.ChoKhung choKhung;

    /** Đặt khung theo chỗ và cỡ người dùng đã chọn, luôn nằm trọn trong vùng còn trống. */
    private void datCho(int w, int h) {
        if (panelCard == null || choKhung == null || w <= 0 || h <= 0) return;
        com.drtamphuc.aiteam.os.ui.ChoKhung.Ra ra = choKhung.tinh(w, h, getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) panelCard.getLayoutParams();
        lp.gravity = (choKhung.neoTren ? Gravity.TOP : Gravity.BOTTOM) | Gravity.LEFT;
        lp.width = ra.rong;
        lp.height = ra.cao > 0 ? ra.cao : FrameLayout.LayoutParams.WRAP_CONTENT;
        lp.leftMargin = ra.trai;
        lp.topMargin = choKhung.neoTren ? ra.mep : dp(10);
        lp.bottomMargin = choKhung.neoTren ? dp(10) : ra.mep;
    }

    private void xepLai() { choKhung.luu(this); muot(); panelCard.requestLayout(); xuongCuoi(); }

    /** Kéo góc phải trên: mép trái và mép dưới đứng yên, khung rộng hẹp cao thấp theo ngón tay. Chạm: đổi nhanh gọn hoặc lớn. */
    private class KeoCo implements View.OnTouchListener {
        private float x0, y0; private int r0, c0, trai, day; private boolean keo;
        private final Runnable giu = () -> { if (panelCard != null) { keo = true; choKhung = new com.drtamphuc.aiteam.os.ui.ChoKhung(); xepLai(); } };
        @Override public boolean onTouch(View v, MotionEvent e) {
            float d = getResources().getDisplayMetrics().density;
            int w = panelRoot.getWidth() - panelRoot.getPaddingLeft() - panelRoot.getPaddingRight(), h = panelRoot.getHeight() - panelRoot.getPaddingTop() - panelRoot.getPaddingBottom();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    x0 = e.getRawX(); y0 = e.getRawY(); keo = false; r0 = panelCard.getWidth(); c0 = panelCard.getHeight();
                    trai = panelCard.getLeft() - panelRoot.getPaddingLeft(); day = h - (panelCard.getBottom() - panelRoot.getPaddingTop());
                    v.postDelayed(giu, 600);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - x0, dy = e.getRawY() - y0;
                    if (!keo && Math.hypot(dx, dy) < dp(8)) return true;
                    if (!keo) { keo = true; v.removeCallbacks(giu); }
                    int rong = Math.max(dp(com.drtamphuc.aiteam.os.ui.ChoKhung.RONG_IT), Math.min(Math.round(r0 + dx), w - dp(8) - trai));
                    int cao = Math.max(dp(com.drtamphuc.aiteam.os.ui.ChoKhung.CAO_IT), Math.min(Math.round(c0 - dy), h - day - dp(10)));
                    choKhung.rong = Math.round(rong / d); choKhung.cao = Math.round(cao / d); choKhung.neoTren = false; choKhung.lech = day / d;
                    float du = w - dp(16) - rong; choKhung.x = du < 1 ? 0.5f : Math.max(0f, Math.min(1f, (trai - dp(8)) / du));
                    panelCard.requestLayout();
                    return true;
                case MotionEvent.ACTION_UP:
                    v.removeCallbacks(giu);
                    if (keo) { choKhung.luu(FloatingBubbleService.this); xuongCuoi(); } else v.performClick();
                    return true;
                case MotionEvent.ACTION_CANCEL: v.removeCallbacks(giu); return true;
            }
            return true;
        }
    }

    /** Thẻ kéo xuống để thu. Vùng tin và trò chuyện đang cuộn dở thì nhường cho cuộn. */
    private class KhungKeo extends LinearLayout {
        private float x0, y0; private boolean keo, oDau;
        private android.view.VelocityTracker toc;
        KhungKeo(Context c) { super(c); }
        private boolean conCuon(MotionEvent e) {
            for (View v : new View[]{notifScroll, chatScroll}) {
                if (v == null || v.getVisibility() != View.VISIBLE) continue;
                int[] o = new int[2]; v.getLocationOnScreen(o);
                if (e.getRawY() >= o[1] && e.getRawY() <= o[1] + v.getHeight() && v.canScrollVertically(-1)) return true;
            }
            return false;
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0 = e.getRawX(); y0 = e.getRawY(); keo = false; oDau = e.getY() <= dp(36); return false; }
            if (e.getActionMasked() != MotionEvent.ACTION_MOVE || keo) return keo;
            float dy = e.getRawY() - y0, dx = e.getRawX() - x0;
            // Đầu khung: kéo hướng nào cũng dời. Trong nội dung: chỉ kéo xuống, để không giành cuộn chữ và hàng gợi ý.
            if (oDau ? Math.hypot(dx, dy) > dp(8) : dy > dp(10) && dy > Math.abs(dx) * 1.3f && !conCuon(e)) batDau(e);
            return keo;
        }
        private void batDau(MotionEvent e) {
            keo = true; x0 = e.getRawX() - getTranslationX(); y0 = e.getRawY() - getTranslationY();
            animate().cancel();
            if (toc == null) toc = android.view.VelocityTracker.obtain(); else toc.clear();
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x0 = e.getRawX(); y0 = e.getRawY(); return true;
                case MotionEvent.ACTION_MOVE:
                    if (!keo && Math.hypot(e.getRawX() - x0, e.getRawY() - y0) > dp(10)) batDau(e);
                    if (keo) {
                        them(e); setTranslationX(e.getRawX() - x0); setTranslationY(e.getRawY() - y0);
                        setAlpha(1f - Math.max(0f, Math.min(0.5f, (quaDay() - dp(20)) / (float) dp(260))));
                    }
                    return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    if (!keo) return true;
                    keo = false;
                    toc.computeCurrentVelocity(1000);
                    float vy = toc.getYVelocity(), vx = toc.getXVelocity();
                    toc.recycle(); toc = null;
                    // Hất xuống nhanh hoặc đẩy qua đáy màn hình thì thu; còn lại thả đâu nằm đó.
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && (quaDay() > dp(80) || vy > dp(1100) && vy > Math.abs(vx) * 1.5f)) { collapsePanel(); return true; }
                    View cha = (View) getParent();
                    float l = getX() - cha.getPaddingLeft(), t = getY() - cha.getPaddingTop();
                    int w = cha.getWidth() - cha.getPaddingLeft() - cha.getPaddingRight(), h = cha.getHeight() - cha.getPaddingTop() - cha.getPaddingBottom();
                    float d = getResources().getDisplayMetrics().density;
                    choKhung.tha(l, t, getWidth(), getHeight(), w, h, d);
                    com.drtamphuc.aiteam.os.ui.ChoKhung.Ra ra = choKhung.tinh(w, h, d);
                    choKhung.lech = ra.mep / d; choKhung.luu(getContext());
                    float dich = choKhung.neoTren ? ra.mep : h - ra.mep - Math.min(getHeight(), ra.tran);
                    setTranslationX(l - ra.trai); setTranslationY(t - dich); requestLayout();
                    animate().translationX(0f).translationY(0f).alpha(1f).setDuration(260).setInterpolator(MEM).start();
                    return true;
            }
            return true;
        }
        private float quaDay() { View cha = (View) getParent(); return getY() + getHeight() - (cha.getHeight() - cha.getPaddingBottom()); }
        // Thẻ đang tự dời theo ngón tay nên phải đo tốc độ bằng toạ độ màn hình.
        private void them(MotionEvent e) { MotionEvent m = MotionEvent.obtain(e); m.setLocation(e.getRawX(), e.getRawY()); toc.addMovement(m); m.recycle(); }
    }

    /** Ba chấm nhấp nhô trong lúc chờ trả lời. Máy tắt hiệu ứng thì đứng yên. */
    private class BaCham extends View {
        private final android.graphics.Paint son = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator chay; private float pha = 0.25f;
        BaCham(Context c) { super(c); son.setColor(mau.chinh); setContentDescription("Đang trả lời"); }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return;
            chay = ValueAnimator.ofFloat(0f, 1f);
            chay.setDuration(1100); chay.setRepeatCount(ValueAnimator.INFINITE); chay.setInterpolator(null);
            chay.addUpdateListener(a -> { pha = (float) a.getAnimatedValue(); invalidate(); });
            chay.start();
        }
        @Override protected void onDetachedFromWindow() { if (chay != null) chay.cancel(); chay = null; super.onDetachedFromWindow(); }
        @Override protected void onDraw(android.graphics.Canvas k) {
            for (int i = 0; i < 3; i++) {
                float l = (float) Math.max(0, Math.sin((pha - i * 0.16f) * 2 * Math.PI));
                son.setAlpha(Math.round(90 + 165 * l));
                k.drawCircle(dp(6) + i * dp(13), getHeight() * 0.6f - l * dp(5), dp(4), son);
            }
        }
    }

    private void cho(boolean bat) {
        if (chatFeed == null) return;
        if (dauCho != null) { chatFeed.removeView(dauCho); dauCho = null; }
        if (!bat) return;
        muot();
        dauCho = new BaCham(this);
        chatFeed.addView(dauCho, new LinearLayout.LayoutParams(dp(44), dp(30)));
        xuongCuoi();
    }

    private void xuongCuoi() {
        final ScrollView cuon = chatScroll; final LinearLayout trong = chatFeed;
        if (cuon != null) cuon.post(() -> cuon.smoothScrollTo(0, trong.getBottom()));
    }

    /** Vùng cuộn cao tối đa cho trước, và tự nhường chỗ khi bàn phím mở để ô nhắn không bị đẩy mất. */
    private ScrollView cuonToiDa(final int cao) {
        ScrollView v = new ScrollView(this) {
            @Override
            protected void onMeasure(int wSpec, int hSpec) {
                int co = View.MeasureSpec.getMode(hSpec) == View.MeasureSpec.UNSPECIFIED ? cao : Math.min(choKhung != null && choKhung.cao > 0 ? Integer.MAX_VALUE : cao, View.MeasureSpec.getSize(hSpec));
                super.onMeasure(wSpec, View.MeasureSpec.makeMeasureSpec(co, View.MeasureSpec.AT_MOST));
            }
        };
        v.setVisibility(View.GONE);
        return v;
    }

    private ImageView nutTron(int hinh, String nhan, int mauNen, int mauHinh, int kich, View.OnClickListener bam) {
        ImageView b = new ImageView(this);
        b.setImageResource(hinh);
        b.setColorFilter(mauHinh);
        int le = dp(kich * 26 / 100);
        b.setPadding(le, le, le, le);
        b.setBackground(nen(mauNen, 999));
        b.setContentDescription(nhan);
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(bam);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(kich), dp(kich));
        lp.leftMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    /** Gợi ý nhỏ một màu: hình nét và chữ, viền mảnh. */
    private View goiY(int hinh, String nhan, View.OnClickListener bam) {
        TextView t = new TextView(this);
        t.setText(nhan);
        chu(t, 13.5f, mau.chu, false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(40));
        t.setPadding(dp(12), 0, dp(14), 0);
        android.graphics.drawable.Drawable d = androidx.core.content.ContextCompat.getDrawable(this, hinh);
        if (d != null) {
            d = d.mutate();
            d.setTint(mau.chuPhu);
            int k = Math.round(dp(18) * Math.min(1.2f, mau.co));
            d.setBounds(0, 0, k, k);
            t.setCompoundDrawables(d, null, null, null);
            t.setCompoundDrawablePadding(dp(7));
        }
        GradientDrawable g = nen(Color.TRANSPARENT, 999);
        g.setStroke(dp(1), mau.vien);
        t.setBackground(g);
        t.setFocusable(true);
        t.setOnClickListener(bam);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    /** Nút chữ trong thẻ tin. */
    private Button makeChip(String label, int mauNen, int mauChu) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        chu(b, 13.5f, mauChu, true);
        b.setMinHeight(dp(40));
        b.setMinWidth(0);
        b.setMinimumHeight(dp(40));
        b.setMinimumWidth(0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) b.setStateListAnimator(null);
        b.setBackground(nen(mauNen, 999));
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private void addChatBubble(String who, String text, boolean isUser) {
        mainHandler.post(() -> {
            nhatKyChat.add(new String[]{who, text, isUser ? "1" : "0"});
            if (nhatKyChat.size() > 14) nhatKyChat.remove(0);
            themBong(who, text, isUser, true);
        });
    }

    private void themBong(String who, String text, boolean isUser, boolean dong) {
        if (chatFeed == null) return;
        if (dong) muot();
        cho(false);
        if (chatFeed.getChildCount() >= 14) chatFeed.removeViewAt(0);
        TextView tv = new TextView(this);
        // Câu của mình nằm trong bong bóng nhạt bên phải; câu trả lời là chữ thường, không khung, cho dễ đọc.
        String sach = isUser ? text : text.replaceAll("\\*\\*|__|`", "").replaceAll("(?m)^#{1,6}\\s*", "");
        tv.setText((who.isEmpty() || "Bạn".equals(who) || "PAOS".equals(who) ? "" : (who + "\n")) + sach);
        chu(tv, 15.5f, mau.chu, false);
        tv.setLineSpacing(0f, 1.28f);
        tv.setTextIsSelectable(!isUser);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (isUser) {
            tv.setPadding(dp(16), dp(10), dp(16), dp(10));
            tv.setBackground(nen(mau.nhat, 22));
            lp.gravity = Gravity.END;
            lp.leftMargin = dp(56);
            lp.topMargin = dp(6);
        } else {
            tv.setPadding(dp(4), dp(4), dp(4), dp(4));
            lp.topMargin = dp(4);
        }
        lp.bottomMargin = dp(8);
        chatFeed.addView(tv, lp);
        if (chatScroll != null) chatScroll.setVisibility(View.VISIBLE);
        if (ngheBtn != null && !isUser && !lastAiReply.isEmpty()) ngheBtn.setVisibility(View.VISIBLE);
        gonKhung();
        xuongCuoi();
    }

    /** OsActivity gọi khi vào/ra màn hình trước: app đang mở thì giấu bóng, viên Đang làm và thẻ tin để không đè giao diện PAOS. */
    public static void datAppTruoc(boolean dangMo) {
        FloatingBubbleService s = self;
        if (s == null || s.mainHandler == null) return;
        s.mainHandler.post(() -> {
            int v = dangMo ? View.GONE : View.VISIBLE;
            if (dangMo) s.vienXong = null; // đã vào app là đã xem kết quả
            try { if (s.orbContainer != null) s.orbContainer.setVisibility(v); } catch (Exception ignored) { }
            try { if (s.liveIsland != null) s.liveIsland.setVisibility(v); } catch (Exception ignored) { }
            try { if (s.notifPill != null) s.notifPill.setVisibility(v); } catch (Exception ignored) { }
            // Rời app (ví dụ vừa bấm ghi âm rồi về màn hình chính): vẽ lại viên ngay, không chờ lượt hỏi máy chủ.
            if (!dangMo) try { s.lamMoiVien(); } catch (Exception ignored) { }
        });
    }

    /** Dịch vụ đang chạy, để PanelActivity gọi lại khi mở/Back. */
    static FloatingBubbleService current() { return self; }

    /** PanelActivity gọi khi mở: đưa khung trợ lý vào Activity trong suốt. */
    boolean attachPanelTo(android.app.Activity a) {
        if (panelRoot == null || !panelExpanded) return false;
        if (panelOverlay) { // đang là cửa sổ nổi dự phòng: gỡ ra để chuyển vào Activity
            try { wm.removeViewImmediate(panelRoot); } catch (Throwable ignored) { }
            panelOverlay = false;
        }
        if (panelRoot.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) panelRoot.getParent()).removeView(panelRoot);
        }
        a.setContentView(panelRoot);
        panelRoot.setFocusableInTouchMode(true);
        panelRoot.requestFocus();
        return true;
    }

    /** Nút Back trong khung trợ lý: thu bóng chat lại. */
    void collapseFromBack() { collapsePanel(true); }

    /** Activity khung trợ lý bị đóng/ẩn không qua Back (về Home, mở app khác): thu khung lại và hiện lại bóng. */
    void onPanelActivityGone() {
        if (panelExpanded) collapsePanel(true);
    }

    private boolean panelOverlay = false; // true: khung đang hiện bằng cửa sổ nổi dự phòng

    private final Runnable kiemTraKhung = () -> {
        if (!panelExpanded || panelRoot == null || wm == null || panelOverlay) return;
        if (panelRoot.isAttachedToWindow()) return; // Activity đã nhận khung
        try {
            if (panelRoot.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) panelRoot.getParent()).removeView(panelRoot);
            }
            wm.addView(panelRoot, panelParams);
            panelOverlay = true;
            panelRoot.setFocusableInTouchMode(true);
            panelRoot.requestFocus();
        } catch (Throwable e) {
            // Không mở được khung nào: trả lại bóng để không bị mất
            panelAttached = false;
            collapsePanel(false);
        }
    };

    private void expandPanel() {
        try { theoGiaoDien(); } catch (Throwable ignored) { }
        if (panelExpanded || wm == null || panelRoot == null) return;
        hideNotifPill();
        // Mở khung chat chưa phải là đã đọc tin: giữ số, chỉ ẩn tạm; đọc ở Thông báo thì số tự giảm.
        if (orbBadge != null) orbBadge.setVisibility(View.GONE);
        hideOrbAnimated();
        mainHandler.removeCallbacks(tuTatRunnable);
        try {
            panelRoot.animate().cancel();
            if (panelCard != null) panelCard.animate().cancel();
            // Khung trợ lý mở như một Activity trong suốt (PanelActivity) để Back hoạt động đúng, không chớp màn.
            // Mở lại nếu Activity chưa có (kể cả khi cờ panelAttached còn sót từ lần trước).
            if (!panelAttached || (PanelActivity.current == null && !panelOverlay)) {
                panelAttached = true;
                try {
                    startActivity(new Intent(this, PanelActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION));
                } catch (Throwable e) {
                    mainHandler.post(kiemTraKhung);
                }
            }
            panelExpanded = true;
            // Nếu hệ thống chặn mở Activity (ví dụ trên màn hình chính) thì dùng cửa sổ nổi thay thế, không để mất bóng
            mainHandler.removeCallbacks(kiemTraKhung);
            mainHandler.postDelayed(kiemTraKhung, 700);
            // Khung trợ lý phóng ra từ bóng, nền mờ hiện dần (cùng kiểu với Messenger/Zalo)
            panelRoot.setAlpha(1f);
            if (panelCard != null) {
                panelCard.setAlpha(0f);
                panelCard.setScaleX(0.96f);
                panelCard.setScaleY(0.96f);
                panelCard.setTranslationX(0f);
                panelCard.setTranslationY(dp(72));
                panelCard.animate().withLayer().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                        .setDuration(380).setInterpolator(MEM).start();
            }
            refreshOverlaySummaryOnce();
            refreshNotifBox();
            // Chạm robot (không chạm viên tin) thì các tin vừa báo vẫn phải nằm sẵn trong khung.
            for (Object[] x : new java.util.ArrayList<>(choXem.values())) showPanelAlert((String) x[0], (String) x[1], (String) x[2], (Long) x[3], false);
            choXem.clear();
        } catch (Exception ignored) {}
    }

    private void collapsePanel() { collapsePanel(true); }

    /** animated = false: gỡ ngay (dùng khi dừng dịch vụ). */
    private void collapsePanel(boolean animated) {
        stopInlineVoice();
        datLichTuTat();
        boolean was = panelExpanded;
        panelExpanded = false;
        veSo();
        if ((was || !animated) && wm != null && panelRoot != null && panelAttached) {
            if (animated && panelCard != null) {
                panelRoot.animate().cancel();
                panelCard.animate().cancel();
                panelCard.animate().withLayer().alpha(0f).scaleX(0.96f).scaleY(0.96f).translationY(panelCard.getTranslationY() + dp(90))
                        .setDuration(200).setInterpolator(new AccelerateInterpolator(1.2f))
                        .withEndAction(this::removePanelView).start();
            } else {
                removePanelView();
            }
        }
        if (animated && was) {
            showOrbAnimated();
        } else if (orbContainer != null) {
            orbContainer.animate().cancel();
            orbContainer.setVisibility(hienBong());
            orbContainer.setScaleX(1f);
            orbContainer.setScaleY(1f);
            orbContainer.setAlpha(1f);
        }
    }

    private void removePanelView() {
        if (!panelAttached || panelRoot == null || panelExpanded) return; // đã mở lại trong lúc đang thu
        panelAttached = false;
        mainHandler.removeCallbacks(kiemTraKhung);
        if (panelOverlay) {
            try { wm.removeViewImmediate(panelRoot); } catch (Throwable ignored) { }
            panelOverlay = false;
        }
        PanelActivity.dong();
        panelRoot.setAlpha(1f);
    }

    /** Bóng thu nhỏ và mờ dần khi mở khung trợ lý. */
    private void hideOrbAnimated() {
        if (orbContainer == null) return;
        orbContainer.animate().cancel();
        orbContainer.animate().scaleX(0.5f).scaleY(0.5f).alpha(0f).setDuration(160)
                .setInterpolator(new AccelerateInterpolator(1.2f))
                .withEndAction(() -> { if (panelExpanded && orbContainer != null) orbContainer.setVisibility(View.GONE); })
                .start();
    }

    /** Bóng phóng ra lại với hiệu ứng nảy nhẹ khi thu khung trợ lý. */
    private void showOrbAnimated() {
        if (orbContainer == null) return;
        orbContainer.animate().cancel();
        orbContainer.setVisibility(hienBong());
        orbContainer.setScaleX(0.5f);
        orbContainer.setScaleY(0.5f);
        orbContainer.setAlpha(0f);
        orbContainer.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240)
                .setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    private void markAlertSeen(long sid) {
        if (sid > 0L) {
            try {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null) nm.cancel((int) (sid & 0x7fffffff));
            } catch (Exception ignored) {}
            if (poller != null) poller.execute(() -> {
                try {
                    new com.drtamphuc.aiteam.os.data.Api(getApplicationContext())
                            .post("/api/notify/xem", new JSONObject().put("ids", new JSONArray().put(sid)).put("all", false));
                } catch (Exception ignored) {}
            });
        }
    }

    // Tin PAOS ở vùng thông báo, không trộn vào lượt hỏi đáp. MXH dùng InboxStore.
    private void showPanelAlert(String title, String body, String target, long sid, boolean alreadySeen) {
        String text = (title == null || title.trim().isEmpty() ? "PAOS" : title.trim())
                + (body == null || body.trim().isEmpty() ? "" : "\n" + body.trim());
        String key = sid > 0 ? "id:" + sid : "text:" + target + ":" + text;
        TextView row = panelAlerts.remove(key);
        if (row == null) {
            row = new TextView(this);
            toTin(row);
            LinearLayout.LayoutParams alertLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            alertLp.bottomMargin = dp(8);
            row.setLayoutParams(alertLp);
        }
        android.text.SpannableString chuTin = new android.text.SpannableString(text);
        int het = text.indexOf('\n') < 0 ? text.length() : text.indexOf('\n');
        chuTin.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, het, 0);
        row.setText(chuTin);
        row.setOnClickListener(v -> {
            panelAlerts.remove(key);
            refreshNotifBox();
            if (!alreadySeen) markAlertSeen(sid);
            if (target != null && !target.isEmpty()) openTarget(target);
        });
        panelAlerts.put(key, row);
        // Chỉ giữ các bản xem trước gần nhất trong dịch vụ.
        if (panelAlerts.size() > 20) panelAlerts.remove(panelAlerts.keySet().iterator().next());
        refreshNotifBox();
        notifScroll.scrollTo(0, 0);
    }

    private void refreshNotifBox() { refreshNotifBox(false); }

    private void refreshNotifBox(boolean socialFirst) {
        if (notifBox == null) return;
        notifBox.removeAllViews();
        Set<String> daAn = com.drtamphuc.aiteam.os.ui.InboxStore.INSTANCE.hidden(this);
        java.util.List<com.drtamphuc.aiteam.os.ui.InboxItem> mxh = com.drtamphuc.aiteam.os.ui.InboxStore.INSTANCE.social(this, true);
        int shown = 0;
        for (com.drtamphuc.aiteam.os.ui.InboxItem item : mxh) {
            if (item.getSeen() || daAn.contains(item.getKey())) continue;
            JSONObject o = new JSONObject();
            try {
                o.put("pkg", item.getPkg());
                o.put("key", item.getNkey());
                o.put("app", item.getFrom());
                o.put("title", item.getTitle());
                o.put("text", item.getText());
            } catch (Exception ignored) {}
            notifBox.addView(buildNotifRow(o, item.getKey()));
            shown++;
        }
        for (TextView alert : panelAlerts.values()) notifBox.addView(alert, socialFirst ? shown : 0);
        shown += panelAlerts.size();
        notifScroll.setVisibility(shown == 0 ? View.GONE : View.VISIBLE);
        if (chatScroll != null) chatScroll.setVisibility(chatFeed != null && chatFeed.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        gonKhung();
    }

    private View buildNotifRow(JSONObject o, String key) {
        final String pkg = o.optString("pkg");
        final String nkey = o.optString("key");
        final String app = o.optString("app", o.optString("platform", ""));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(14), dp(12), dp(10), dp(10));
        row.setBackground(nen(mau.o, 20));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(8);
        row.setLayoutParams(rlp);

        TextView head = new TextView(this);
        head.setText(app + " · " + o.optString("title"));
        chu(head, 13.5f, mau.chinh, true);
        head.setMaxLines(1);
        head.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(head);

        TextView body = new TextView(this);
        body.setText(o.optString("text"));
        chu(body, 14.5f, mau.chu, false);
        body.setPadding(0, dp(5), 0, dp(8));
        body.setMaxLines(3);
        body.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(body);

        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        acts.setGravity(Gravity.END);
        Button bOpen = makeChip("Mở app", mau.nhat, mau.chinh);
        bOpen.setOnClickListener(v -> { danhDauDaXem(key); openSourceApp(pkg); });
        acts.addView(bOpen);
        Button bReply = makeChip("Trả lời", mau.chinh, mau.trenChinh);
        acts.addView(bReply);
        Button bDel = makeChip("Xoá", mau.doNhat, mau.do_);
        bDel.setOnClickListener(v -> xoaThongBao(key, nkey));
        acts.addView(bDel);
        row.addView(acts);

        // Ô trả lời ngay trong bóng: gửi thẳng qua nút trả lời của thông báo (nếu app hỗ trợ)
        final LinearLayout replyBox = new LinearLayout(this);
        replyBox.setOrientation(LinearLayout.HORIZONTAL);
        replyBox.setGravity(Gravity.CENTER_VERTICAL);
        replyBox.setVisibility(View.GONE);
        final EditText et = new EditText(this);
        et.setHint("Trả lời " + app + "…");
        chu(et, 15f, mau.chu, false);
        et.setHintTextColor(mau.chuPhu);
        et.setMaxLines(3);
        et.setPadding(dp(14), dp(10), dp(14), dp(10));
        et.setBackground(nen(mau.nen, 20));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = dp(6);
        replyBox.addView(et, etLp);
        Button bSend = makeChip("Gửi", mau.chinh, mau.trenChinh);
        bSend.setOnClickListener(v -> {
            String txt = et.getText().toString().trim();
            if (txt.isEmpty()) return;
            if (NotifListener.traLoi(FloatingBubbleService.this, nkey, txt)) {
                et.setText("");
                danhDauDaXem(key);
                Toast.makeText(FloatingBubbleService.this, "Đã gửi tới " + app, Toast.LENGTH_SHORT).show();
                refreshNotifBox();
            } else {
                // App không kèm nút trả lời, hoặc PAOS vừa khởi động lại nên mất nút của tin cũ: chép nội dung rồi mở app để dán gửi
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("PAOS", txt));
                Toast.makeText(FloatingBubbleService.this, "Tin này không còn nút trả lời trực tiếp. Đã chép nội dung, dán vào " + app + " để gửi", Toast.LENGTH_LONG).show();
                openSourceApp(pkg);
            }
        });
        replyBox.addView(bSend);
        row.addView(replyBox);

        bReply.setOnClickListener(v -> replyBox.setVisibility(replyBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        return row;
    }

    /** Xóa thông báo: ẩn khỏi bóng chat và hộp Thông báo, đồng thời gỡ thông báo đó khỏi thanh trạng thái. */
    private void xoaThongBao(String key, String nkey) {
        com.drtamphuc.aiteam.os.ui.InboxStore.INSTANCE.hide(this, java.util.Collections.singletonList(key));
        NotifListener.xoaTrenMay(nkey);
        refreshNotifBox();
    }

    private void danhDauDaXem(String key) {
        com.drtamphuc.aiteam.os.ui.InboxStore.INSTANCE.markSocialSeen(this, key);
    }

    /** Mở đúng app có thông báo để đọc. */
    private void openSourceApp(String pkg) {
        collapsePanel();
        if (pkg == null || pkg.isEmpty()) return;
        Intent it = getPackageManager().getLaunchIntentForPackage(pkg);
        if (it == null) {
            Toast.makeText(this, "Không mở được app này", Toast.LENGTH_SHORT).show();
            return;
        }
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(it); } catch (Exception e) { Toast.makeText(this, "Không mở được app này", Toast.LENGTH_SHORT).show(); }
    }

    private void openMainApp(String url) {
        collapsePanel();
        // Mở thẳng màn Trợ lý native trong OsActivity thay vì WebView cũ (trừ các đường dẫn web chuyên biệt như /pc, /agy).
        if (url == null || (!url.contains("#/pc") && !url.contains("tab=pc") && !url.contains("agy"))) {
            Intent nativeApp = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
            nativeApp.setAction(Intent.ACTION_VIEW);
            nativeApp.setData(Uri.parse("aiteam://os/assistant"));
            nativeApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(nativeApp);
            return;
        }
        Intent launch = new Intent(this, MainWebActivity.class);
        launch.setAction(Intent.ACTION_VIEW);
        launch.setData(Uri.parse(url));
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(launch);
    }

    private void submitFromOverlay(final String action) {
        final String txt = panelInput.getText().toString().trim();
        if (txt.isEmpty()) {
            Toast.makeText(this, "Hãy gõ hoặc bấm Mic để nói nội dung trước", Toast.LENGTH_SHORT).show();
            return;
        }
        if ("ask".equals(action) && PhoneCommandExecutor.looksLikePhoneCommand(txt)) {
            panelInput.setText("");
            addChatBubble("Bạn", txt, true);
            collapsePanel();
            mainHandler.postDelayed(() -> {
                String res = PhoneCommandExecutor.execute(getApplicationContext(), txt);
                Toast.makeText(FloatingBubbleService.this, res, Toast.LENGTH_SHORT).show();
                addChatBubble("PAOS", res, false);
            }, 260);
            return;
        }
        if (WidgetApiClient.getToken(this).isEmpty()) {
            String prefix = "daily".equals(action) ? "Ghi nhớ cho hôm nay (tự xoá 00:00): " : ("long".equals(action) ? "Ghi nhớ lại lâu dài: " : "");
            // Bản thường: hỏi ngay trong Trợ lý của PAOS, không qua trang web máy chủ.
            if (com.drtamphuc.aiteam.os.Edition.chuan(this)) {
                com.drtamphuc.aiteam.os.ui.HoiTuNgoai.hoi(this, prefix + txt);
                collapsePanel();
                panelInput.setText("");
                return;
            }
            openMainApp("https://ai.drtamphuc.com/?send=1&q=" + Uri.encode(prefix + txt));
            return;
        }
        panelInput.setText("");
        String label = "daily".equals(action) ? "Nhớ 00:00" : ("long".equals(action) ? "Nhớ lâu dài" : "Bạn");
        addChatBubble(label, txt, true);
        if ("ask".equals(action)) {
            trangThai("");
            mainHandler.post(() -> cho(true)); // sau khi câu vừa nhắn đã vào khung
            datBieuCam("NGHI", 60000);
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                JSONObject res = WidgetApiClient.postQuick(getApplicationContext(), action, txt, null);
                AITeamWidgetProvider.refreshAllAsync(getApplicationContext());
                String rep = "ask".equals(action)
                        ? res.optString("report", res.optString("message", "Đã gửi lệnh cho đội AI."))
                        : res.optString("message", "Đã lưu thành công!");
                if ("ask".equals(action)) {
                    lastAiReply = rep;
                    try {
                        java.util.List<com.drtamphuc.aiteam.os.ui.LichSuTroLy.Luot> luot = java.util.Collections.singletonList(
                                new com.drtamphuc.aiteam.os.ui.LichSuTroLy.Luot(txt, rep));
                        String cid = "bong-" + System.currentTimeMillis();
                        com.drtamphuc.aiteam.os.ui.LichSuTroLy.INSTANCE.ghi(
                                getApplicationContext(),
                                new com.drtamphuc.aiteam.os.ui.LichSuTroLy.Cuoc(
                                        cid,
                                        com.drtamphuc.aiteam.os.ui.LichSuTroLy.INSTANCE.tieuDe(txt),
                                        System.currentTimeMillis(),
                                        "chu",
                                        res.optString("id", "").isEmpty() ? null : res.optString("id"),
                                        luot));
                    } catch (Throwable ignored) {}
                }
                mainHandler.post(() -> {
                    trangThai("");
                    datBieuCam("VUI", 0);
                    addChatBubble("PAOS", rep.length() > 750 ? rep.substring(0, 750) + "…" : rep, false);
                });
                refreshOverlaySummaryOnce();
            } catch (Exception e) {
                mainHandler.post(() -> {
                    addChatBubble("Lưu ý", "Chưa ghép nối thiết bị — mở PAOS → Đội AI → bấm 'Kích hoạt'.", false);
                });
            }
        });
    }

    private void toggleInlineVoice() {
        if (isListening) {
            stopInlineVoice();
            return;
        }
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Thiết bị chưa bật nhận dạng giọng nói Google", Toast.LENGTH_SHORT).show();
            return;
        }
        mainHandler.post(() -> {
            try {
                if (speechRecognizer == null) {
                    speechRecognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(this);
                    speechRecognizer.setRecognitionListener(new RecognitionListener() {
                        @Override public void onReadyForSpeech(Bundle params) {
                            if (!isListening) return;
                            nutMic(true);
                            datBieuCam("NGHE", 0);
                        }
                        @Override public void onBeginningOfSpeech() {}
                        @Override public void onRmsChanged(float rmsdB) {}
                        @Override public void onBufferReceived(byte[] buffer) {}
                        @Override public void onEndOfSpeech() { finishListening(); }
                        @Override public void onError(int error) { finishListening(); }
                        @Override public void onResults(Bundle results) {
                            finishListening();
                            ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                            if (list != null && !list.isEmpty()) {
                                String cur = panelInput.getText().toString().trim();
                                panelInput.setText(cur.isEmpty() ? list.get(0) : (cur + " " + list.get(0)));
                                panelInput.setSelection(panelInput.getText().length());
                            }
                        }
                        @Override public void onPartialResults(Bundle partialResults) {}
                        @Override public void onEvent(int eventType, Bundle params) {}
                    });
                }
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
                isListening = true;
                speechRecognizer.startListening(intent);
            } catch (Exception e) {
                finishListening();
                Toast.makeText(this, "Hãy cấp quyền Micro cho PAOS trong cài đặt ứng dụng", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void stopInlineVoice() {
        if (speechRecognizer != null && isListening) {
            try { speechRecognizer.stopListening(); } catch (Exception ignored) {}
        }
        finishListening();
    }

    /** Micro: đang nghe thì đỏ và thành nút dừng, dòng trạng thái báo đang nghe. */
    private void nutMic(boolean nghe) {
        if (voiceBtn == null) return;
        voiceBtn.setImageResource(nghe ? R.drawable.lu_square : R.drawable.lu_mic);
        voiceBtn.setColorFilter(nghe ? Color.WHITE : mau.chinh);
        voiceBtn.setBackground(nen(nghe ? 0xFFE5484D : Color.TRANSPARENT, 999));
        voiceBtn.setContentDescription(nghe ? "Dừng nghe" : "Nói");
        trangThai(nghe ? "Đang nghe…" : "");
        doiNut();
    }

    private void finishListening() {
        isListening = false;
        nutMic(false);
        if ("NGHE".equals(orbExpr)) datBieuCam("VUI", 0);
    }

    private void speakLastReply() {
        if (!ttsReady || tts == null) {
            Toast.makeText(this, "Chưa có giọng đọc tiếng Việt trên máy này", Toast.LENGTH_SHORT).show();
            return;
        }
        if (tts.isSpeaking()) {
            tts.stop();
            return;
        }
        if (lastAiReply == null || lastAiReply.trim().isEmpty()) {
            Toast.makeText(this, "Chưa có câu trả lời mới để đọc", Toast.LENGTH_SHORT).show();
            return;
        }
        String clean = lastAiReply.replaceAll("[#*_`>]+", " ").trim();
        if (clean.length() > 900) clean = clean.substring(0, 900);
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "aiteam_tts");
    }

    private void startSummaryPoller() {
        if (poller != null) return;
        poller = Executors.newSingleThreadScheduledExecutor();
        poller.scheduleWithFixedDelay(() -> {
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null && !pm.isInteractive()) return;
                pollSummaryInternal(false);
            } catch (Exception ignored) {}
        }, 3, 22, TimeUnit.SECONDS);
    }

    private void refreshOverlaySummaryOnce() {
        Executors.newSingleThreadExecutor().execute(() -> pollSummaryInternal(true));
    }

    private void pollSummaryInternal(boolean silentNotif) {
        JSONObject obj = WidgetApiClient.fetchSummaryJson(getApplicationContext());
        if (obj == null) return;
        String lead = obj.optString("leadName", "Claude");
        int ready = obj.optInt("readyCount", 5);
        int total = obj.optInt("totalAgents", 5);
        int running = com.drtamphuc.aiteam.os.VienNoi.demDangLam(getApplicationContext(), obj.optInt("runningCount", 0));
        String latestId = obj.optString("latestId", "");
        String latestAgent = obj.optString("latestAgent", lead);
        String latestGist = obj.optString("latestGist", "");

        final String sumLine = com.drtamphuc.aiteam.os.ui.ChoKhung.sapToi(this); // lịch học thật, không phải lệnh tự chạy
        final int runningNow = running;
        final int choDuyetNow = obj.optInt("choDuyetCount", 0);
        mainHandler.post(() -> {
            updateLiveIsland(runningNow, choDuyetNow);
            if (!sumLine.equals(nhacToi)) { nhacToi = sumLine; muot(); gonKhung(); }
        });

        // Chỉ cập nhật bản tóm tắt mới nhất (không tự bật pill/badge trùng với NotifyPollService).
        if (!latestId.isEmpty() && !latestId.equals(lastSeenJobId)) {
            lastSeenJobId = latestId;
            if (!latestGist.isEmpty()) lastAiReply = latestGist;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        if (self == this) self = null;
        if (stopWatchingRobot != null) stopWatchingRobot.run();
        isListening = false;
        if (speechRecognizer != null) {
            try { speechRecognizer.destroy(); } catch (Exception ignored) {}
            speechRecognizer = null;
        }
        if (tts != null) {
            try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {}
            tts = null;
        }
        if (poller != null) {
            poller.shutdownNow();
            poller = null;
        }
        cancelOrbAnim();
        stopShake();
        Choreographer.getInstance().removeFrameCallback(orbLayoutFrame);
        if (panelCard != null) panelCard.animate().cancel();
        if (panelRoot != null) panelRoot.animate().cancel();
        collapsePanel(false);
        mainHandler.removeCallbacksAndMessages(null);
        if (notifPill != null) notifPill.animate().cancel();
        goNotifPill();
        if (liveIsland != null) liveIsland.animate().cancel();
        if (mainHandler != null) mainHandler.removeCallbacks(vienTick);
        goLiveIsland();
        showDismissZone(false);
        if (wm != null && orbContainer != null) {
            try { wm.removeView(orbContainer); } catch (Exception ignored) {}
            orbContainer = null;
        }
        super.onDestroy();
    }
}
