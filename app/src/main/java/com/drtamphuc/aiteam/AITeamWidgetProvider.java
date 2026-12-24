package com.drtamphuc.aiteam;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AITeamWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "com.drtamphuc.aiteam.WIDGET_REFRESH";
    public static final String ACTION_TOGGLE_BUBBLE = "com.drtamphuc.aiteam.TOGGLE_BUBBLE";
    public static final String ACTION_PC_SHOT = "com.drtamphuc.aiteam.WIDGET_PC_SHOT";
    public static final String ACTION_PHONE_TOGGLE = "com.drtamphuc.aiteam.WIDGET_PHONE_TOGGLE";
    public static final String ACTION_SOCIAL_AI = "com.drtamphuc.aiteam.WIDGET_SOCIAL_AI";
    public static final String ACTION_SOCIAL_CLEAR = "com.drtamphuc.aiteam.WIDGET_SOCIAL_CLEAR";

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private static PendingIntent actionPi(Context ctx, int code, String mode) {
        Intent i = new Intent(ctx, WidgetActionActivity.class).putExtra("mode", mode)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        // Giao diện PAOS (mở thẳng app PAOS, danh sách kéo cuộn), dùng chung bộ vẽ với widget PAOS Live.
        com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions);
        com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null) return;
        String act = intent.getAction();
        final Context app = context.getApplicationContext();

        if (ACTION_REFRESH.equals(act)) {
            refreshLocalOnly(app);
            final Runnable xong = com.drtamphuc.aiteam.os.util.TraSom.hen(goAsync());
            EXEC.execute(() -> {
                try {
                    String summary = WidgetApiClient.fetchSummaryLine(app);
                    pushToAllWidgets(app, summary);
                } finally {
                    xong.run();
                }
            });
        } else if (ACTION_SOCIAL_CLEAR.equals(act)) {
            NotifListener.markAllSocialRead(app);
            Toast.makeText(app, "✓ Đã đánh dấu đã xem thông báo MXH trên Widget", Toast.LENGTH_SHORT).show();
        } else if (ACTION_SOCIAL_AI.equals(act)) {
            if (com.drtamphuc.aiteam.os.Edition.congKhai(app)) {
                Toast.makeText(app, "Bản công khai không đọc thông báo của ứng dụng khác", Toast.LENGTH_LONG).show();
                return;
            }
            if (!NotifListener.isOn()) {
                try {
                    Intent perm = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    app.startActivity(perm);
                    Toast.makeText(app, "Hãy bật mục PAOS để đọc thông báo Facebook, TikTok, Zalo…", Toast.LENGTH_LONG).show();
                } catch (Exception ignored) {}
                return;
            }
            final String prompt = NotifListener.buildSummarizePrompt(app);
            if (prompt.isEmpty()) {
                Toast.makeText(app, "Hiện chưa có thông báo MXH mới cần tóm tắt.", Toast.LENGTH_SHORT).show();
                return;
            }
            final Runnable xong = com.drtamphuc.aiteam.os.util.TraSom.hen(goAsync());
            WidgetActionActivity.notify(app, "PAOS đang tóm tắt thông báo MXH…", "Facebook · TikTok · Zalo · Messenger", false);
            EXEC.execute(() -> {
                try {
                    JSONObject r = WidgetApiClient.postQuick(app, "ask", prompt, null);
                    for (int k = 0; k < 4 && !r.optBoolean("done", false) && !r.optString("id", "").isEmpty(); k++) {
                        try { r = WidgetApiClient.postQuick(app, "wait", r.optString("id"), null); } catch (Exception ignored) { break; }
                    }
                    String reply = r.optString("report", r.optString("reply", "Đã gửi yêu cầu tóm tắt MXH, mở app để xem."));
                    WidgetActionActivity.notify(app, "✨ Tóm tắt Thông báo MXH", reply, true);
                } catch (Exception e) {
                    WidgetActionActivity.notify(app, "Chưa tóm tắt được MXH", "Máy tính PAOS đang tắt hoặc mất mạng.", true);
                } finally {
                    xong.run();
                }
            });
        } else if (ACTION_PHONE_TOGGLE.equals(act)) {
            if (PhoneAgentService.isRunning()) {
                PhoneAgentService.stop(context);
                Toast.makeText(context, "Đã TẮT nhận lệnh trên máy này", Toast.LENGTH_SHORT).show();
            } else {
                try {
                    PhoneAgentService.start(context);
                    Toast.makeText(context, "Đã BẬT nhận lệnh trên máy này", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(context, "Android chặn bật từ widget: mở app PAOS một lần là tự bật.", Toast.LENGTH_LONG).show();
                }
            }
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> refreshLocalOnly(app), 500);
        } else if (ACTION_PC_SHOT.equals(act)) {
            final Runnable xong = com.drtamphuc.aiteam.os.util.TraSom.hen(goAsync());
            WidgetActionActivity.notify(app, "Đang chụp màn hình máy tính…", "Chờ vài giây.", false);
            EXEC.execute(() -> {
                try { pcShot(app); } finally { xong.run(); }
            });
        }
    }

    /** Chụp màn hình máy tính qua máy chủ AI Team rồi hiện ảnh ở thanh thông báo. */
    private static void pcShot(Context ctx) {
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL(WidgetApiClient.getOrigin(ctx) + "/api/pc/screen?w=1280&q=70").openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(25000);
            WidgetApiClient.auth(ctx, c);
            if (c.getResponseCode() != 200) throw new RuntimeException("HTTP " + c.getResponseCode());
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(c.getInputStream());
            if (bmp == null) throw new RuntimeException("ảnh hỏng");
            android.app.NotificationManager nm = (android.app.NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            Intent open = new Intent(ctx, com.drtamphuc.aiteam.os.OsActivity.class).setAction(Intent.ACTION_VIEW)
                    .setData(Uri.parse("aiteam://os/pc")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(ctx, 502, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            android.app.Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(ctx, WidgetActionActivity.CH) : new android.app.Notification.Builder(ctx);
            b.setSmallIcon(R.mipmap.ic_launcher).setContentTitle("Màn hình máy tính")
                    .setContentText(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date()) + " · chạm để điều khiển")
                    .setLargeIcon(bmp).setStyle(new android.app.Notification.BigPictureStyle().bigPicture(bmp))
                    .setContentIntent(pi).setAutoCancel(true);
            nm.notify(7301, b.build());
        } catch (Exception e) {
            WidgetActionActivity.notify(ctx, "Không chụp được màn hình máy tính", WidgetApiClient.canCall(ctx) ? "Máy tính đang tắt hoặc mất mạng." : "Mở app PAOS và đăng nhập một lần.", true);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Cập nhật tức thì bằng dữ liệu cục bộ (thông báo MXH + bộ nhớ đệm), không chờ mạng. */
    public static void refreshLocalOnly(final Context ctx) {
        try {
            Context appCtx = ctx.getApplicationContext();
            pushToAllWidgets(appCtx, null);
        } catch (Exception ignored) {}
    }

    public static void refreshAllAsync(final Context ctx) {
        refreshLocalOnly(ctx.getApplicationContext());
    }

    /** 3 cỡ widget: Lớn (lớp này), Vừa, Nhỏ. */
    static final Class<?>[] SIZES = { AITeamWidgetProvider.class, AITeamWidgetMedium.class, AITeamWidgetSmall.class };

    public static boolean hasAnyWidget(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (Class<?> c : SIZES) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, c));
            if (ids != null && ids.length > 0) return true;
        }
        return false;
    }

    private static void pushToAllWidgets(Context appCtx, String summary) {
        com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(appCtx);
    }

    /** Bố cục cũ (mở bản web), giữ lại để tham khảo; widget giờ vẽ bằng OsWidget. */
    @SuppressWarnings("unused")
    private static void pushToAllWidgetsCu(Context appCtx, String summary) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(appCtx);
        for (int k = 0; k < SIZES.length; k++) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(appCtx, SIZES[k]));
            if (ids == null) continue;
            for (int id : ids) {
                try { renderSized(appCtx, mgr, id, k); } catch (Exception ignored) {}
            }
        }
    }

    /** kind: 0 = Lớn, 1 = Vừa, 2 = Nhỏ. Lớp con ghi đè. */
    protected int kind() { return 0; }

    private static void renderWidget(Context ctx, AppWidgetManager mgr, int widgetId, String summaryText) {
        pushToAllWidgets(ctx.getApplicationContext(), summaryText);
    }

    private static PendingIntent openPi(Context ctx, int code, String hashPath) {
        Intent i = new Intent(ctx, com.drtamphuc.aiteam.os.OsActivity.class).setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("aiteam://os/home"));
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent bcPi(Context ctx, int code, String action) {
        Intent i = new Intent(ctx, AITeamWidgetProvider.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static String greeting(Context ctxXung) {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (h < 5) return "🌙 Khuya rồi " + com.drtamphuc.aiteam.os.Edition.xung(ctxXung) + " ơi";
        if (h < 11) return "☀️ Chào buổi sáng, " + com.drtamphuc.aiteam.os.Edition.xung(ctxXung);
        if (h < 14) return "🍵 Chào buổi trưa, " + com.drtamphuc.aiteam.os.Edition.xung(ctxXung);
        if (h < 18) return "🌤️ Chào buổi chiều, " + com.drtamphuc.aiteam.os.Edition.xung(ctxXung);
        return "🌆 Chào buổi tối, " + com.drtamphuc.aiteam.os.Edition.xung(ctxXung);
    }

    private static int parseColor(String s, int def) {
        try { return android.graphics.Color.parseColor(s); } catch (Exception e) { return def; }
    }

    /** Dòng chấm màu: xanh = sẵn sàng, xám = nghỉ; tên trưởng nhóm in đậm. */
    private static CharSequence teamLine(JSONObject p, boolean shortNames) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        org.json.JSONArray arr = p == null ? null : p.optJSONArray("agents");
        if (arr == null || arr.length() == 0) {
            int ready = p == null ? 0 : p.optInt("readyCount", 0), total = p == null ? 5 : p.optInt("totalAgents", 5);
            sb.append("👥 ").append(String.valueOf(ready)).append('/').append(String.valueOf(total)).append(" AI sẵn sàng");
            return sb;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject a = arr.optJSONObject(i);
            if (a == null) continue;
            boolean ok = a.optBoolean("ready", false);
            int col = ok ? parseColor(a.optString("color", ""), 0xFF22C55E) : 0xFF52605D;
            int st = sb.length();
            sb.append("●");
            sb.setSpan(new android.text.style.ForegroundColorSpan(col), st, sb.length(), 0);
            if (!shortNames) {
                String nm = a.optString("name", "AI");
                int s2 = sb.length();
                sb.append(' ').append(nm);
                sb.setSpan(new android.text.style.ForegroundColorSpan(ok ? 0xFFD7ECE7 : 0xFF6B7C78), s2, sb.length(), 0);
                if (a.optBoolean("lead", false)) sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), s2, sb.length(), 0);
            }
            sb.append(i < arr.length() - 1 ? (shortNames ? " " : "  ") : "");
        }
        return sb;
    }

    private static void renderSized(Context ctx, AppWidgetManager mgr, int widgetId, int kind) {
        int layout = kind == 2 ? R.layout.widget_aiteam_small : (kind == 1 ? R.layout.widget_aiteam_medium : R.layout.widget_aiteam);
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), layout);
        android.content.SharedPreferences sp = WidgetApiClient.prefs(ctx);
        JSONObject p = null;
        try { String raw = sp.getString("cached_payload", ""); if (!raw.isEmpty()) p = new JSONObject(raw); } catch (Exception ignored) {}
        Bundle opts = mgr.getAppWidgetOptions(widgetId);
        int minH = opts != null ? opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 250) : 250;
        int minW = opts != null ? opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) : 250;

        // Năng lượng trưởng nhóm
        int pct = p == null ? 100 : Math.max(0, Math.min(100, p.optInt("leadEnergyPct", 100)));
        String lead = p == null ? "Trưởng nhóm" : p.optString("leadName", "Claude");
        rv.setTextViewText(R.id.w_energy_pct, (p == null ? "--" : String.valueOf(pct)) + "%");
        rv.setTextColor(R.id.w_energy_pct, pct >= 50 ? 0xFFA3E635 : (pct >= 20 ? 0xFFFBBF24 : 0xFFF87171));
        rv.setProgressBar(R.id.w_energy_bar, 100, pct, false);
        if (kind != 2) rv.setTextViewText(R.id.w_energy_label, "⚡ " + lead + " dẫn nhóm" + (p != null ? " · ⟳ " + p.optString("hm", "") : ""));
        rv.setTextViewText(R.id.w_team, teamLine(p, kind == 2 || minW < 300));

        // Việc đang làm
        String jobText = "✓ Đội AI đang rảnh, sẵn sàng nhận lệnh";
        int jobPct = -1;
        org.json.JSONArray running = p == null ? null : p.optJSONArray("running");
        if (running != null && running.length() > 0) {
            JSONObject j0 = running.optJSONObject(0);
            if (j0 != null) {
                jobText = "⚙️ " + j0.optString("agent", "AI") + ": " + j0.optString("cmd", "");
                if (!j0.isNull("pct")) { jobPct = j0.optInt("pct", 0); jobText += " · " + jobPct + "%"; }
                if (running.length() > 1) jobText += " (+" + (running.length() - 1) + ")";
            }
        }
        int outbox = sp.getInt("cached_outbox", 0);
        if (kind == 2) {
            // Nhỏ: ưu tiên việc cần sếp
            String line = outbox > 0 ? ("📤 " + outbox + " nháp chờ duyệt") : jobText;
            String up = upcomingText(p);
            if (!up.isEmpty() && minH >= 150) line += "\n" + up;
            rv.setTextViewText(R.id.w_job, line);
        } else {
            rv.setTextViewText(R.id.w_job, jobText);
        }
        if (kind == 0) {
            boolean busy = running != null && running.length() > 0;
            rv.setViewVisibility(R.id.w_job_bar, busy ? View.VISIBLE : View.GONE);
            if (busy) rv.setProgressBar(R.id.w_job_bar, 100, Math.max(5, jobPct), jobPct < 0);
        }

        // Thẻ tự lật
        if (kind != 2) {
            rv.setTextViewText(R.id.w_today, sp.getString("cached_today", "🌿 Chạm ↻ để tải tiết khí và lời khuyên dưỡng sinh hôm nay"));
            String latest = "✅ Chưa có kết quả mới";
            if (p != null && !p.optString("latestCmd", "").isEmpty()) {
                String gist = p.optString("latestGist", "").replace('\n', ' ').trim();
                latest = "✅ " + p.optString("latestAgent", "AI") + " xong: " + p.optString("latestCmd", "") + (gist.isEmpty() ? "" : " · " + gist);
            }
            rv.setTextViewText(R.id.w_latest, latest);
        }
        if (kind == 0) {
            String up = upcomingText(p);
            String daily = "";
            org.json.JSONArray d = p == null ? null : p.optJSONArray("daily");
            if (d != null && d.length() > 0) daily = "🧠 Nhớ hôm nay: " + d.optJSONObject(0).optString("text") + (d.length() > 1 ? " (+" + (d.length() - 1) + ")" : "");
            String s3 = up.isEmpty() ? (daily.isEmpty() ? "⏰ Hôm nay không còn lịch nhắc" : daily) : (daily.isEmpty() ? up : up + "\n" + daily);
            rv.setTextViewText(R.id.w_summary, s3);
            rv.setTextViewText(R.id.w_greet, greeting(ctx));
            rv.setTextViewText(R.id.w_chip_mail, sp.getString("cached_mail", "📬 Mail"));
            int water = p == null ? 0 : p.optInt("water", 0), goal = p == null ? 8 : p.optInt("waterGoal", 8);
            rv.setTextViewText(R.id.w_chip_water, "💧 " + water + "/" + goal);
            // MXH
            boolean showSocial = minH >= 300;
            rv.setViewVisibility(R.id.w_social_box, showSocial ? View.VISIBLE : View.GONE);
            if (showSocial) {
                int lines = minH >= 420 ? 5 : (minH >= 360 ? 4 : 2);
                rv.setTextViewText(R.id.w_social_badges, NotifListener.socialBannerLine(ctx));
                rv.setTextViewText(R.id.w_social_list, NotifListener.socialDigestLines(ctx, lines));
                rv.setInt(R.id.w_social_list, "setMaxLines", lines);
            }
        }

        // Chờ duyệt: nổi màu cam khi có nháp
        String ob = kind == 2 ? (outbox > 0 ? "📤 " + outbox : "📤")
                : kind == 1 ? (outbox > 0 ? "📤 " + outbox : "📤 0")
                : (outbox > 0 ? "✋ " + outbox + " chờ duyệt ›" : "✓ Không có việc chờ duyệt");
        rv.setTextViewText(R.id.w_chip_outbox, ob);
        rv.setInt(R.id.w_chip_outbox, "setBackgroundResource", outbox > 0 ? R.drawable.widget_btn_warn : R.drawable.widget_btn_soft);

        // Chạm
        PendingIntent home = openPi(ctx, 102, "/");
        rv.setOnClickPendingIntent(R.id.w_header, home);
        rv.setOnClickPendingIntent(R.id.w_job, openPi(ctx, 118, "/#/team"));
        rv.setOnClickPendingIntent(R.id.w_chip_outbox, openPi(ctx, 117, "/cong-duyet.html"));
        rv.setOnClickPendingIntent(R.id.w_btn_voice, actionPi(ctx, 103, "voice"));
        rv.setOnClickPendingIntent(R.id.w_btn_ask, actionPi(ctx, 101, "ask"));
        if (kind != 2) {
            rv.setOnClickPendingIntent(R.id.w_btn_refresh, bcPi(ctx, 106, ACTION_REFRESH));
            rv.setOnClickPendingIntent(R.id.w_btn_note, actionPi(ctx, 104, "note"));
            rv.setOnClickPendingIntent(R.id.w_today, home);
            String lid = p == null ? "" : p.optString("latestId", "");
            rv.setOnClickPendingIntent(R.id.w_latest, lid.isEmpty() ? home : openPi(ctx, 119, "/#/c/" + lid));
        } else {
            rv.setOnClickPendingIntent(R.id.w_energy_bar, bcPi(ctx, 106, ACTION_REFRESH));
        }
        if (kind == 0) {
            rv.setOnClickPendingIntent(R.id.w_summary, home);
            rv.setOnClickPendingIntent(R.id.w_chip_mail, openPi(ctx, 116, "/#/?mail=1"));
            rv.setOnClickPendingIntent(R.id.w_chip_water, home);
            rv.setOnClickPendingIntent(R.id.w_btn_bubble, bcPi(ctx, 105, ACTION_PC_SHOT));
            PendingIntent phonePi = bcPi(ctx, 107, ACTION_PHONE_TOGGLE);
            rv.setOnClickPendingIntent(R.id.w_btn_phone, phonePi);
            rv.setTextViewText(R.id.w_btn_phone, PhoneAgentService.isRunning() ? "📱" : "📵");
            PendingIntent socialBoxPi;
            if (!NotifListener.isOn() && !com.drtamphuc.aiteam.os.Edition.congKhai(ctx)) {
                Intent perm = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                socialBoxPi = PendingIntent.getActivity(ctx, 111, perm, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            } else socialBoxPi = home;
            rv.setOnClickPendingIntent(R.id.w_social_list, socialBoxPi);
            rv.setOnClickPendingIntent(R.id.w_social_badges, socialBoxPi);
            rv.setOnClickPendingIntent(R.id.w_btn_social_ai, bcPi(ctx, 113, ACTION_SOCIAL_AI));
            rv.setOnClickPendingIntent(R.id.w_btn_social_clear, bcPi(ctx, 114, ACTION_SOCIAL_CLEAR));
        }
        mgr.updateAppWidget(widgetId, rv);
    }

    private static String upcomingText(JSONObject p) {
        org.json.JSONArray up = p == null ? null : p.optJSONArray("upcoming");
        if (up == null || up.length() == 0) return "";
        JSONObject s0 = up.optJSONObject(0);
        if (s0 == null) return "";
        return "⏰ " + s0.optString("time") + " · " + s0.optString("text") + (up.length() > 1 ? " (+" + (up.length() - 1) + ")" : "");
    }
}
