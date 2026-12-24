package com.drtamphuc.aiteam;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.concurrent.Executors;

public class QuickAssistActivity extends Activity {
    private static final int REQ_SPEECH = 301;
    private static final int REQ_PROJECTION = 302;
    private static final int REQ_OVERLAY = 303;

    private EditText inputBox;
    private ImageView previewImg;
    private TextView statusTv;
    private TextView replyTv;
    private Button bubbleBtn;
    private String pendingImageB64 = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        buildUi();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        if (intent.getBooleanExtra("toggle_bubble", false)) {
            intent.removeExtra("toggle_bubble"); // Bóng trợ lý đã bỏ
        }
        if (intent.getBooleanExtra("start_screen_capture", false)) {
            intent.removeExtra("start_screen_capture");
            requestOneShotScreenCapture();
        }
        if (intent.getBooleanExtra("has_capture", false) && OneShotCaptureService.lastBitmap != null) {
            pendingImageB64 = OneShotCaptureService.lastBase64;
            previewImg.setImageBitmap(OneShotCaptureService.lastBitmap);
            previewImg.setVisibility(View.VISIBLE);
            if (TextUtils.isEmpty(inputBox.getText().toString().trim())) {
                inputBox.setText("Đọc nội dung trên màn hình này và hỗ trợ tôi: ");
                inputBox.setSelection(inputBox.getText().length());
            }
            statusTv.setText("✓ Đã chụp 1 ảnh xem trước. Bấm 'Giao việc' nếu bạn đồng ý gửi cho PAOS.");
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        card.setPadding(p, p, p, p);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#121B19"));
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), Color.parseColor("#25423D"));
        card.setBackground(cardBg);

        TextView title = new TextView(this);
        title.setText("✨ Trợ lý Nhanh PAOS");
        title.setTextColor(Color.parseColor("#2DD4BF"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Ghi nhớ tạm tự động xoá sạch lúc 00:00 · Chỉ chụp màn hình khi bạn cho phép");
        sub.setTextColor(Color.parseColor("#9CB0AA"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setPadding(0, dp(3), 0, dp(10));
        card.addView(sub);

        inputBox = new EditText(this);
        inputBox.setHint("Gõ hoặc bấm Mic để giao việc, ghi nhớ…");
        inputBox.setHintTextColor(Color.parseColor("#6D807A"));
        inputBox.setTextColor(Color.parseColor("#EDF5F3"));
        inputBox.setMinLines(3);
        inputBox.setMaxLines(5);
        inputBox.setGravity(Gravity.TOP | Gravity.START);
        inputBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable inBg = new GradientDrawable();
        inBg.setColor(Color.parseColor("#0A100F"));
        inBg.setCornerRadius(dp(12));
        inBg.setStroke(dp(1), Color.parseColor("#263834"));
        inputBox.setBackground(inBg);
        card.addView(inputBox);

        previewImg = new ImageView(this);
        previewImg.setVisibility(View.GONE);
        previewImg.setAdjustViewBounds(true);
        previewImg.setMaxHeight(dp(150));
        previewImg.setPadding(0, dp(8), 0, dp(4));
        card.addView(previewImg);

        // Hàng nút chính
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setPadding(0, dp(10), 0, dp(6));
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);

        Button bAsk = makeBtn("Giao việc", "#0F766E", "#FFFFFF");
        bAsk.setOnClickListener(v -> sendQuick("ask"));
        row1.addView(bAsk);

        Button bMic = makeBtn("🎙️ Nói", "#1E2D2A", "#EDF5F3");
        bMic.setOnClickListener(v -> startVoiceInput());
        row1.addView(bMic);

        Button bDaily = makeBtn("Nhớ 00:00", "#1E2D2A", "#2DD4BF");
        bDaily.setOnClickListener(v -> sendQuick("daily"));
        row1.addView(bDaily);

        Button bLong = makeBtn("📌 Nhớ lâu dài", "#1E2D2A", "#EDF5F3");
        bLong.setOnClickListener(v -> sendQuick("long"));
        row1.addView(bLong);

        hsv.addView(row1);
        card.addView(hsv);

        // Hàng nút Đọc màn hình & Bóng nổi
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, dp(4), 0, dp(6));

        Button bScreen = makeBtn("📸 Chụp đọc màn hình", "#1D283A", "#93C5FD");
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = dp(6);
        bScreen.setLayoutParams(lp1);
        bScreen.setOnClickListener(v -> requestOneShotScreenCapture());
        row2.addView(bScreen);

        bubbleBtn = makeBtn(FloatingBubbleService.isRunning ? "Tắt Bóng nổi" : "🫧 Bật Bóng nổi", "#1E2D2A", "#EDF5F3");
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        bubbleBtn.setLayoutParams(lp2);
        bubbleBtn.setOnClickListener(v -> toggleFloatingBubble());
        bubbleBtn.setVisibility(View.GONE); // Bóng trợ lý đã bỏ
        row2.addView(bubbleBtn);
        card.addView(row2);

        statusTv = new TextView(this);
        statusTv.setTextColor(Color.parseColor("#9CB0AA"));
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        statusTv.setPadding(0, dp(4), 0, dp(4));
        card.addView(statusTv);

        replyTv = new TextView(this);
        replyTv.setVisibility(View.GONE);
        replyTv.setTextColor(Color.parseColor("#EDF5F3"));
        replyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        replyTv.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable repBg = new GradientDrawable();
        repBg.setColor(Color.parseColor("#162623"));
        repBg.setCornerRadius(dp(10));
        replyTv.setBackground(repBg);
        card.addView(replyTv);

        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.END);
        foot.setPadding(0, dp(8), 0, 0);

        Button bFull = makeBtn("Mở App đầy đủ", "#192522", "#9CB0AA");
        bFull.setOnClickListener(v -> {
            Intent launch = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
            launch.setAction(Intent.ACTION_VIEW);
            launch.setData(Uri.parse("aiteam://os/assistant"));
            startActivity(launch);
            finish();
        });
        foot.addView(bFull);

        Button bClose = makeBtn("Đóng", "#192522", "#9CB0AA");
        bClose.setOnClickListener(v -> finish());
        foot.addView(bClose);
        card.addView(foot);

        scroll.addView(card);
        setContentView(scroll);
    }

    private Button makeBtn(String label, String bgHex, String fgHex) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextColor(Color.parseColor(fgHex));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setCornerRadius(dp(10));
        gd.setStroke(dp(1), Color.parseColor("#2B413C"));
        b.setBackground(gd);
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    private void startVoiceInput() {
        try {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Mời " + com.drtamphuc.aiteam.os.Edition.xung(this) + " nói lệnh…");
            startActivityForResult(i, REQ_SPEECH);
        } catch (Exception e) {
            Toast.makeText(this, "Thiết bị chưa bật nhập liệu giọng nói Google", Toast.LENGTH_SHORT).show();
        }
    }

    private void requestOneShotScreenCapture() {
        if (getResources().getBoolean(R.bool.paos_cong_khai)) {
            Toast.makeText(this, "Bản PAOS công khai không chụp màn hình. Hãy dùng ảnh chụp sẵn trong máy.", Toast.LENGTH_LONG).show();
            return;
        }
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mpm == null) return;
        statusTv.setText("Hệ thống Android sẽ hỏi xác nhận trước khi chụp 1 ảnh màn hình…");
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_PROJECTION);
    }

    private void toggleFloatingBubble() {
        if (FloatingBubbleService.isRunning) {
            Intent stop = new Intent(this, FloatingBubbleService.class);
            stop.setAction(FloatingBubbleService.ACTION_STOP);
            startService(stop);
            bubbleBtn.setText("🫧 Bật Bóng nổi");
            Toast.makeText(this, "Đã tắt Bóng Trợ Lý nổi", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Hãy bật quyền 'Hiển thị trên ứng dụng khác' cho PAOS", Toast.LENGTH_LONG).show();
            Intent p = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivityForResult(p, REQ_OVERLAY);
            return;
        }
        startBubbleServiceNow();
    }

    private void startBubbleServiceNow() {
        Intent svc = new Intent(this, FloatingBubbleService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(svc);
        } else {
            startService(svc);
        }
        bubbleBtn.setText("Tắt Bóng nổi");
        Toast.makeText(this, "Đã bật Bóng Trợ Lý nổi trên màn hình!", Toast.LENGTH_SHORT).show();
    }

    private void sendQuick(final String action) {
        final String txt = inputBox.getText().toString().trim();
        if (txt.isEmpty() && pendingImageB64 == null) {
            statusTv.setText("Hãy nhập nội dung hoặc bấm Mic nói trước.");
            return;
        }
        // Nếu chưa kích hoạt token Widget, mở thẳng vào TWA đã đăng nhập Cloudflare Access
        if (WidgetApiClient.getToken(this).isEmpty() && pendingImageB64 == null) {
            String prefix = "daily".equals(action) ? "Ghi nhớ cho hôm nay (tự xoá 00:00): " : ("long".equals(action) ? "Ghi nhớ lại lâu dài: " : "");
            // Bản thường: hỏi ngay trong Trợ lý của PAOS, không qua trang web máy chủ.
            if (com.drtamphuc.aiteam.os.Edition.chuan(this)) {
                com.drtamphuc.aiteam.os.ui.HoiTuNgoai.hoi(this, prefix + txt);
                finish();
                return;
            }
            Intent launch = new Intent(this, MainWebActivity.class);
            launch.setAction(Intent.ACTION_VIEW);
            launch.setData(Uri.parse("https://ai.drtamphuc.com/?send=1&q=" + Uri.encode(prefix + txt)));
            startActivity(launch);
            finish();
            return;
        }

        statusTv.setText("Đang gửi tới PAOS…");
        replyTv.setVisibility(View.GONE);
        final String imgB64 = pendingImageB64;
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                final JSONObject res = WidgetApiClient.postQuick(getApplicationContext(), action, txt, imgB64);
                AITeamWidgetProvider.refreshAllAsync(getApplicationContext());
                runOnUiThread(() -> {
                    pendingImageB64 = null;
                    OneShotCaptureService.lastBitmap = null;
                    OneShotCaptureService.lastBase64 = null;
                    previewImg.setVisibility(View.GONE);
                    inputBox.setText("");
                    if ("ask".equals(action)) {
                        String rep = res.optString("report", res.optString("message", "Đã gửi lệnh cho đội AI."));
                        statusTv.setText("✓ Phản hồi từ PAOS:");
                        replyTv.setText(rep.length() > 900 ? rep.substring(0, 900) + "…" : rep);
                        replyTv.setVisibility(View.VISIBLE);
                    } else {
                        statusTv.setText("✓ " + res.optString("message", "Đã lưu thành công!"));
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> statusTv.setText("Chưa ghép nối thiết bị — hãy mở PAOS → Đội AI → bấm 'Kích hoạt'."));
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> list = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (list != null && !list.isEmpty()) {
                String cur = inputBox.getText().toString().trim();
                inputBox.setText(cur.isEmpty() ? list.get(0) : (cur + " " + list.get(0)));
                inputBox.setSelection(inputBox.getText().length());
            }
        } else if (requestCode == REQ_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                // Ẩn hộp thoại này trước để chụp đúng màn hình bên dưới
                Intent cap = new Intent(this, OneShotCaptureService.class);
                cap.putExtra("resultCode", resultCode);
                cap.putExtra("resultData", data);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(cap);
                } else {
                    startService(cap);
                }
                moveTaskToBack(true);
            } else {
                statusTv.setText("Đã huỷ chụp màn hình.");
            }
        } else if (requestCode == REQ_OVERLAY) {
            // Bóng trợ lý đã bỏ
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
