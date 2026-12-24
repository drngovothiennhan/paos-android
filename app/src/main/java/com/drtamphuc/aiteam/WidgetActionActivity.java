package com.drtamphuc.aiteam;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.ArrayList;

/**
 * Hộp nhập nhỏ mở từ widget (không mở cả app):
 *  - "ask": gõ câu hỏi → gửi đội AI → câu trả lời hiện ở thanh thông báo
 *  - "voice": nói câu hỏi (micro của Android) → gửi như "ask"
 *  - "note": ghi nhớ cho hôm nay (tự xoá sau 00:00)
 */
public class WidgetActionActivity extends Activity {
    static final String CH = "aiteam_widget_reply";
    private static final int REQ_SPEECH = 41;
    private String mode = "ask";
    private EditText inputBox;
    private TextView answerView;
    private android.widget.ScrollView answerScroll;
    private Button okBtn;
    private boolean working = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "ask";
        if (!WidgetApiClient.canCall(this)) {
            Toast.makeText(this, "Mở app PAOS và đăng nhập một lần để dùng widget.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if ("voice".equals(mode)) {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói lệnh cho PAOS");
            try { startActivityForResult(i, REQ_SPEECH); }
            catch (Exception e) { mode = "ask"; buildBox(); }
            return;
        }
        buildBox();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SPEECH) return;
        ArrayList<String> r = data == null ? null : data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (res == RESULT_OK && r != null && !r.isEmpty() && !r.get(0).trim().isEmpty()) {
            mode = "ask"; buildBox();
            inputBox.setText(r.get(0).trim());
            runInline(r.get(0).trim(), true);
        } else finish();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void buildBox() {
        boolean note = "note".equals(mode);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#111F1D"));
        bg.setCornerRadius(dp(18));
        box.setBackground(bg);
        TextView title = new TextView(this);
        title.setText(note ? "📝 Ghi nhớ cho hôm nay" : "💬 Hỏi đội AI");
        title.setTextColor(Color.parseColor("#EDF5F3"));
        title.setTextSize(16);
        box.addView(title);
        TextView sub = new TextView(this);
        sub.setText(note ? "Tự xoá sau 00:00. Lưu xong là đóng." : "Câu trả lời hiện ngay trong hộp này, kéo để đọc hết.");
        sub.setTextColor(Color.parseColor("#8FB0A9"));
        sub.setTextSize(12.5f);
        sub.setPadding(0, dp(2), 0, dp(8));
        box.addView(sub);
        final EditText in = new EditText(this);
        in.setHint(note ? "Ví dụ: 15h họp khoa, mang báo cáo" : "Ví dụ: 3 vị thuốc bổ huyết thường dùng?");
        in.setTextColor(Color.WHITE);
        in.setHintTextColor(Color.parseColor("#5F7F78"));
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        in.setMaxLines(5);
        in.setImeOptions(EditorInfo.IME_ACTION_SEND);
        box.addView(in);
        inputBox = in;
        if (!note) {
            answerScroll = new android.widget.ScrollView(this);
            answerView = new TextView(this);
            answerView.setTextColor(Color.parseColor("#EDF5F3"));
            answerView.setTextSize(14.5f);
            answerView.setTextIsSelectable(true);
            answerView.setPadding(0, dp(10), 0, dp(4));
            answerScroll.addView(answerView);
            answerScroll.setVisibility(android.view.View.GONE);
            box.addView(answerScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    Math.min(dp(360), (int) (getResources().getDisplayMetrics().heightPixels * 0.45f))));
        }
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        row.setPadding(0, dp(8), 0, 0);
        Button cancel = new Button(this);
        cancel.setText(note ? "Huỷ" : "Đóng");
        cancel.setOnClickListener(v -> finish());
        Button ok = new Button(this);
        ok.setText(note ? "Lưu" : "Gửi");
        okBtn = ok;
        ok.setOnClickListener(v -> {
            String t = in.getText().toString().trim();
            if (t.isEmpty() || working) return;
            if (note) { send(t, "daily", false); finish(); }
            else runInline(t, false);
        });
        in.setOnEditorActionListener((v, id, e) -> { ok.performClick(); return true; });
        row.addView(cancel);
        row.addView(ok);
        box.addView(row);
        setContentView(box);
        getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9), WindowManager.LayoutParams.WRAP_CONTENT);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        in.requestFocus();
    }

    /** Hỏi và hiện câu trả lời ngay trong hộp (kéo cuộn được); hộp không tự đóng. */
    private void runInline(final String text, final boolean voice) {
        working = true;
        okBtn.setEnabled(false);
        answerScroll.setVisibility(android.view.View.VISIBLE);
        answerView.setText("⏳ Đội AI đang làm…");
        final Context app = getApplicationContext();
        new Thread(() -> {
            String body;
            try {
                JSONObject r = WidgetApiClient.postQuick(app, "ask", text, null);
                for (int k = 0; k < 24 && !r.optBoolean("done", false) && !r.optString("id", "").isEmpty(); k++) {
                    final int n = k;
                    runOnUiThread(() -> answerView.setText("⏳ Đội AI đang làm… (" + ((n + 1) * 10) + " giây)"));
                    try { r = WidgetApiClient.postQuick(app, "wait", r.optString("id"), null); } catch (Exception ignored) { break; }
                }
                body = r.optString("report", r.optString("reply", ""));
                if (body.isEmpty()) body = r.optString("message", "Đội AI đã nhận việc, đang làm. Mở app để xem kết quả.");
            } catch (Exception e) {
                body = String.valueOf(e.getMessage()).contains("NO_TOKEN") ? "Mở app PAOS và đăng nhập một lần." : "Mất kết nối với máy tính PAOS. Thử lại sau.";
            }
            final String out = body;
            runOnUiThread(() -> {
                working = false;
                if (okBtn != null) { okBtn.setEnabled(true); okBtn.setText("Hỏi tiếp"); }
                if (answerView != null) answerView.setText(out);
                if (inputBox != null) inputBox.setText("");
            });
            if (voice) VoiceReply.speak(app, out);
            notify(app, "PAOS trả lời", out, true);
            AITeamWidgetProvider.refreshAllAsync(app);
        }, "aiteam-widget-ask").start();
    }

    /** Gửi trong nền; hộp nhập đóng ngay. Kết quả: thông báo (hỏi) hoặc dòng nhắc nhanh (ghi nhớ). */
    private void send(final String text, final String action, final boolean voice) {
        final Context app = getApplicationContext();
        if ("ask".equals(action)) notify(app, "Đang hỏi đội AI…", text, false);
        else Toast.makeText(app, "Đang lưu…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String title, body;
            boolean okFlag = true;
            try {
                JSONObject r = WidgetApiClient.postQuick(app, action, text, null);
                if ("ask".equals(action)) {
                    // Việc lâu (điều khiển điện thoại, tìm kiếm…): chờ tiếp tối đa ~5 phút
                    for (int k = 0; k < 6 && !r.optBoolean("done", false) && !r.optString("id", "").isEmpty(); k++) {
                        notify(app, "Đội AI đang làm…", text, false);
                        try { r = WidgetApiClient.postQuick(app, "wait", r.optString("id"), null); } catch (Exception ignored) { break; }
                    }
                    String reply = r.optString("report", r.optString("reply", ""));
                    if (reply.isEmpty()) reply = r.optString("message", "Đội AI đã nhận việc, đang làm. Mở app để xem kết quả.");
                    title = "PAOS trả lời";
                    body = reply;
                } else {
                    title = "Đã ghi nhớ";
                    body = r.optString("message", "Đã ghi nhớ cho hôm nay.");
                }
            } catch (Exception e) {
                okFlag = false;
                title = "Chưa gửi được";
                body = String.valueOf(e.getMessage()).contains("NO_TOKEN") ? "Mở app PAOS và đăng nhập một lần." : "Mất kết nối với máy tính PAOS. Thử lại sau.";
            }
            if ("ask".equals(action) || !okFlag) notify(app, title, body, true);
            if (voice) VoiceReply.speak(app, body);
            else { final String m = body; new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app, m, Toast.LENGTH_SHORT).show()); }
            AITeamWidgetProvider.refreshAllAsync(app);
        }, "aiteam-widget-send").start();
    }

    static void notify(Context ctx, String title, String body, boolean done) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CH) == null) {
            nm.createNotificationChannel(new NotificationChannel(CH, "PAOS trả lời (widget)", NotificationManager.IMPORTANCE_DEFAULT));
        }
        // Chạm thông báo trả lời → mở Trợ lý trong app điện thoại (không mở bản web)
        Intent open = new Intent(ctx, com.drtamphuc.aiteam.os.OsActivity.class)
                .setAction(Intent.ACTION_VIEW).setData(Uri.parse("aiteam://os/assistant"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 501, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? new Notification.Builder(ctx, CH) : new Notification.Builder(ctx);
        b.setSmallIcon(R.mipmap.ic_launcher).setContentTitle(title).setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(pi).setAutoCancel(done).setOngoing(!done);
        try { nm.notify(7301, b.build()); } catch (SecurityException ignored) { }
    }
}
