package com.drtamphuc.aiteam;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.app.DownloadManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Process;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.Executors;
import org.json.JSONObject;

public class MainWebActivity extends Activity {
    public static final String DEFAULT_URL = "https://ai.drtamphuc.com/";
    private static final int REQ_FILE_CHOOSER = 401;
    private static final int REQ_OVERLAY = 402;
    private static final int REQ_AUDIO_PERM = 403;
    private static final int REQ_HEALTH_PERM = 404;
    private static final int REQ_LOC_PERM = 405;
    private String pendingGeoOrigin;
    private android.webkit.GeolocationPermissions.Callback pendingGeoCb;

    private WebView webView;
    private android.speech.SpeechRecognizer sp;
    private boolean torchOn = false;

    private void releaseSpeech() {
        try { if (sp != null) sp.destroy(); } catch (Exception ignored) { }
        sp = null;
    }

    // Gọi hàm JavaScript trên trang (giọng nói) từ luồng chính
    private void emitVoice(final String fn, final String arg) {
        runOnUiThread(() -> {
            try { if (webView != null) webView.evaluateJavascript("window." + fn + " && window." + fn + "(" + arg + ")", null); }
            catch (Exception ignored) { }
        });
    }
    private ProgressBar progressBar;
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingWebPerm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (chuyenVeGoogle(getIntent())) { finish(); return; }
        if (veHuongDan(getIntent())) { finish(); return; }
        WidgetLive.start(getApplicationContext());
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.parseColor("#0F766E"));
            getWindow().setNavigationBarColor(Color.parseColor("#0E1514"));
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#F5F7F6"));

        // Khởi tạo CookieManager sớm trước khi tạo WebView để đảm bảo nhận & giữ cookie phiên
        CookieManager earlyCm = CookieManager.getInstance();
        earlyCm.setAcceptCookie(true);

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(3));
        progressBar.setLayoutParams(plp);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);

        root.addView(webView);
        root.addView(progressBar);
        setContentView(root);

        setupWebView();
        restoreAuthCookies();
        boolean restored = savedInstanceState != null && webView.restoreState(savedInstanceState) != null;
        loadFromIntent(getIntent(), !restored);
        // Thông báo: xin quyền hiện thông báo đúng 1 lần (Android 13+), rồi bật dịch vụ nhận thông báo từ máy chủ
        try {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    && !askedRecently("notif", 365L * 86400000L)) {
                markAsked("notif");
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF_PERM);
            }
        } catch (Throwable ignored) { }
        NotifyPollService.start(this);
    }

    // Chống hỏi quyền lặp lại: nhớ thời điểm đã hỏi từng quyền (lưu trên máy)
    private static final int REQ_NOTIF_PERM = 406;
    private boolean askedRecently(String key, long ms) {
        long last = getSharedPreferences("aiteam_perm", MODE_PRIVATE).getLong(key, 0L);
        return last > 0 && System.currentTimeMillis() - last < ms;
    }
    private void markAsked(String key) {
        getSharedPreferences("aiteam_perm", MODE_PRIVATE).edit().putLong(key, System.currentTimeMillis()).apply();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        persistAuthCookie(DEFAULT_URL);
        flushCookiesSafe();
    }

    @Override
    protected void onStop() {
        super.onStop();
        flushCookiesSafe();
    }

    private void flushCookiesSafe() {
        try {
            CookieManager.getInstance().flush();
        } catch (Exception ignored) {}
    }

    // ---- Giữ phiên Cloudflare Access qua lần tắt app ----
    // Cloudflare đặt CF_Authorization là cookie phiên (không có Expires), nên WebView
    // bỏ nó mỗi khi tiến trình app bị tắt. Ta ghi lại cookie có Expires = hạn JWT
    // và giữ bản sao trong SharedPreferences để khôi phục khi mở app.
    private static final String AUTH_PREFS = "aiteam_auth";
    private static final String AUTH_COOKIE = "CF_Authorization";

    private static String extractCookie(String all, String name) {
        if (all == null) return null;
        for (String part : all.split(";")) {
            String p = part.trim();
            if (p.startsWith(name + "=")) {
                String v = p.substring(name.length() + 1);
                return v.isEmpty() ? null : v;
            }
        }
        return null;
    }

    private static long jwtExpMs(String jwt) {
        try {
            String[] parts = jwt.split("\\.");
            if (parts.length != 3) return 0;
            byte[] b = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
            return new JSONObject(new String(b, "UTF-8")).optLong("exp", 0) * 1000L;
        } catch (Exception e) {
            return 0;
        }
    }

    private static void writePersistentCookie(String base, String jwt, long expMs) {
        SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT"));
        CookieManager.getInstance().setCookie(base, AUTH_COOKIE + "=" + jwt
                + "; Path=/; Expires=" + f.format(new Date(expMs)) + "; Secure; HttpOnly; SameSite=None");
    }

    private void persistAuthCookie(String url) {
        try {
            if (url == null) return;
            String host = Uri.parse(url).getHost();
            if (host == null) return;
            host = host.toLowerCase(Locale.ROOT);
            if (!isAllowedInAppHost(host) || host.equals("localhost") || host.equals("127.0.0.1")) return;
            String base = "https://" + host + "/";
            String jwt = extractCookie(CookieManager.getInstance().getCookie(base), AUTH_COOKIE);
            if (jwt == null) return;
            long expMs = jwtExpMs(jwt);
            if (expMs <= System.currentTimeMillis() + 60000L) return;
            SharedPreferences sp = getSharedPreferences(AUTH_PREFS, MODE_PRIVATE);
            String rec = expMs + "|" + jwt;
            if (!rec.equals(sp.getString(base, ""))) {
                sp.edit().putString(base, rec).apply();
                writePersistentCookie(base, jwt, expMs);
                flushCookiesSafe();
            }
        } catch (Exception ignored) {}
    }

    private void restoreAuthCookies() {
        try {
            SharedPreferences sp = getSharedPreferences(AUTH_PREFS, MODE_PRIVATE);
            SharedPreferences.Editor ed = sp.edit();
            long now = System.currentTimeMillis();
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                String rec = String.valueOf(e.getValue());
                int i = rec.indexOf('|');
                long expMs = 0;
                try { expMs = i > 0 ? Long.parseLong(rec.substring(0, i)) : 0; } catch (Exception ignored) {}
                if (expMs <= now + 60000L) { ed.remove(e.getKey()); continue; }
                String base = e.getKey();
                if (extractCookie(CookieManager.getInstance().getCookie(base), AUTH_COOKIE) == null) {
                    writePersistentCookie(base, rec.substring(i + 1), expMs);
                }
            }
            ed.apply();
            flushCookiesSafe();
        } catch (Exception ignored) {}
    }

    private void clearSavedAuth() {
        try { getSharedPreferences(AUTH_PREFS, MODE_PRIVATE).edit().clear().apply(); } catch (Exception ignored) {}
    }

    private static boolean isHostOrSubdomain(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    private static boolean isAllowedInAppHost(String host) {
        if (host == null || host.isEmpty()) return false;
        return isHostOrSubdomain(host, "drtamphuc.com")
                || isHostOrSubdomain(host, "cloudflareaccess.com")
                || host.equals("challenges.cloudflare.com")
                || host.equals("localhost")
                || host.equals("127.0.0.1");
    }

    /** Bước cuối của đăng nhập Google không phải trang để xem: giao cho CongDongLinkActivity làm nốt. */
    /** Bản thường chưa có máy chủ: mở hướng dẫn trong PAOS, không hiện trang đăng nhập máy chủ của người khác. */
    private boolean veHuongDan(Intent i) {
        if (!com.drtamphuc.aiteam.os.Edition.congKhai(this) || !com.drtamphuc.aiteam.os.Edition.chuan(this)) return false;
        String s = i == null ? null : i.getDataString();
        boolean noi = s != null && (s.contains("voice=1") || s.contains("send=1"));
        startActivity(new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class).setAction(Intent.ACTION_VIEW).setData(Uri.parse("aiteam://os/" + (noi ? "assistant" : "may-chu-rieng"))));
        return true;
    }

    private boolean chuyenVeGoogle(Intent i) {
        String s = i == null ? null : i.getDataString();
        if (!com.drtamphuc.aiteam.os.LienKet.veTuGoogle(s)) return false;
        startActivity(new Intent(this, CongDongLinkActivity.class).setData(Uri.parse(s)));
        return true;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (chuyenVeGoogle(intent)) return;
        if (veHuongDan(intent)) { finish(); return; }
        setIntent(intent);
        loadFromIntent(intent, false);
    }

    // Chữ "Giao cho PAOS máy tính" chờ trang lấy đúng một lần.
    private volatile String chuChiaSe;

    private void loadFromIntent(Intent intent, boolean initial) {
        String chu = intent == null ? null : intent.getStringExtra("chiaSeChu");
        if (chu != null) {
            chuChiaSe = chu;
            intent.removeExtra("chiaSeChu");
        }
        String target = DEFAULT_URL;
        if (intent != null && intent.getData() != null) {
            String s = intent.getData().toString();
            // Intent từ app khác cũng tới được đây: chỉ mở địa chỉ được tin, vì trang có cầu nối điều khiển máy.
            if (com.drtamphuc.aiteam.os.LienKet.tinCay(s)) target = s;
        }
        if (initial || !target.equals(DEFAULT_URL)) {
            webView.loadUrl(target);
        }
    }

    private void setupWebView() {
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setSupportZoom(false);
        ws.setBuiltInZoomControls(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        // Xoá dấu "; wv" khỏi User-Agent để tương thích tốt hơn với Cloudflare Access & đăng nhập
        String ua = ws.getUserAgentString();
        if (ua != null) {
            ws.setUserAgentString(ua.replace("; wv", "").replace("Version/4.0 ", ""));
        }

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cm.setAcceptThirdPartyCookies(webView, true);
        }

        webView.addJavascriptInterface(new AndroidBridge(), "AITeamAndroid");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) return false;
                String scheme = uri.getScheme();
                if ("aiteam".equals(scheme) && "pair".equals(uri.getHost())) {
                    String token = uri.getQueryParameter("token");
                    String origin = uri.getQueryParameter("origin");
                    if (token != null && !token.isEmpty() && com.drtamphuc.aiteam.os.LienKet.ghepDuoc(origin)) {
                        WidgetApiClient.savePair(MainWebActivity.this, token, origin);
                        AITeamWidgetProvider.refreshAllAsync(MainWebActivity.this);
                        Toast.makeText(MainWebActivity.this, "Đã kích hoạt Widget PAOS!", Toast.LENGTH_LONG).show();
                        toggleFloatingBubbleInternal(true);
                    }
                    return true;
                }
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    String host = uri.getHost() != null ? uri.getHost().toLowerCase() : "";
                    if (isAllowedInAppHost(host)) {
                        return false;
                    }
                    // Mở liên kết ngoài (hoặc Google OAuth nếu có) bằng trình duyệt hệ thống
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                        return true;
                    } catch (Exception ignored) {
                        return false;
                    }
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    return true;
                } catch (Exception ignored) {
                    return true;
                }
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (url != null && url.contains("/cdn-cgi/access/logout")) clearSavedAuth();
                flushCookiesSafe();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                persistAuthCookie(url);
                persistAuthCookie(DEFAULT_URL);
                flushCookiesSafe();
                PhoneAgentService.autoStart(MainWebActivity.this);
                toggleFloatingBubbleInternal(false);
                AITeamWidgetProvider.refreshAllAsync(MainWebActivity.this);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = filePathCallback;
                try {
                    Intent i = fileChooserParams.createIntent();
                    startActivityForResult(i, REQ_FILE_CHOOSER);
                    return true;
                } catch (Exception e) {
                    fileCallback = null;
                    Toast.makeText(MainWebActivity.this, "Không mở được trình chọn tệp", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, android.webkit.GeolocationPermissions.Callback callback) {
                // Vị trí cho trang AI Team: chỉ hỏi quyền hệ thống (gần đúng); trang chỉ gọi khi sếp đã bật "Vị trí gần đúng"
                // Xin cả vị trí chính xác (GPS) và gần đúng; có chính xác thì trang lấy vị trí chính xác
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    // Đã hỏi trong 6 giờ qua mà chưa cấp: từ chối im lặng, không bật hộp thoại lặp lại
                    if (askedRecently("geo", 6L * 3600000L)) { callback.invoke(origin, false, false); return; }
                    markAsked("geo");
                    pendingGeoOrigin = origin;
                    pendingGeoCb = callback;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC_PERM);
                    return;
                }
                callback.invoke(origin, true, false);
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return;
                boolean wantsAudio = false;
                for (String r : request.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) wantsAudio = true;
                }
                if (wantsAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                        checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    if (askedRecently("mic", 6L * 3600000L)) { request.deny(); return; }
                    markAsked("mic");
                    pendingWebPerm = request;
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO_PERM);
                    return;
                }
                runOnUiThread(() -> request.grant(request.getResources()));
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                if (url != null && url.endsWith("AI-Team.apk")) {
                    downloadAndInstallApkInternal(url);
                    return;
                }
                try {
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                    String cookies = CookieManager.getInstance().getCookie(url);
                    if (cookies != null) req.addRequestHeader("Cookie", cookies);
                    req.addRequestHeader("User-Agent", userAgent);
                    String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
                    req.setTitle(fileName);
                    req.setDescription("Đang tải từ PAOS…");
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                    DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                    if (dm != null) {
                        dm.enqueue(req);
                        Toast.makeText(MainWebActivity.this, "Đang tải về: " + fileName, Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
                }
            }
        });
    }

    /** Bóng trợ lý đã bỏ (30/11/2026): chỉ còn việc tắt nếu bản cũ đang bật. */
    private void toggleFloatingBubbleInternal(boolean forceOn) {
        if (FloatingBubbleService.isRunning) {
            Intent stop = new Intent(this, FloatingBubbleService.class);
            stop.setAction(FloatingBubbleService.ACTION_STOP);
            startService(stop);
        }
    }

    private void oldToggleFloatingBubble(boolean forceOn) {
        if (!forceOn && FloatingBubbleService.isRunning) {
            Intent stop = new Intent(this, FloatingBubbleService.class);
            stop.setAction(FloatingBubbleService.ACTION_STOP);
            startService(stop);
            Toast.makeText(this, "Đã tắt Bóng Trợ Lý tương tác", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Hãy bật quyền 'Hiển thị trên ứng dụng khác' cho PAOS để hiện Bóng Trợ Lý", Toast.LENGTH_LONG).show();
            Intent p = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivityForResult(p, REQ_OVERLAY);
            return;
        }
        Intent svc = new Intent(this, FloatingBubbleService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc);
        else startService(svc);
        Toast.makeText(this, "Đã bật Bóng Trợ Lý tương tác!", Toast.LENGTH_SHORT).show();
    }

    private void downloadAndInstallApkInternal(final String apkUrl) {
        // Một đường cập nhật chung với app gốc: tải tiếp được, kiểm SHA-256, xin quyền cài khi cần.
        com.drtamphuc.aiteam.os.ota.Updater.startFromJava(this);
        if (true) return;
        final String cookies = CookieManager.getInstance().getCookie(apkUrl);
        runOnUiThread(() -> Toast.makeText(MainWebActivity.this, "Đang tải gói cập nhật AI-Team.apk…", Toast.LENGTH_SHORT).show());
        Executors.newSingleThreadExecutor().execute(() -> {
            HttpURLConnection conn = null;
            try {
                File dir = new File(getCacheDir(), "updates");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, "AI-Team-update.apk");
                conn = (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(30000);
                if (cookies != null && !cookies.isEmpty()) conn.setRequestProperty("Cookie", cookies);
                int code = conn.getResponseCode();
                if (code != 200) throw new RuntimeException("HTTP " + code);
                long expected = conn.getContentLengthLong();
                long written = 0;
                try (InputStream is = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = is.read(buf)) != -1) { fos.write(buf, 0, n); written += n; }
                    fos.flush();
                }
                // Tải thiếu (mạng đứt giữa chừng) thì không cài: Android sẽ báo "chưa được cài đặt"
                if (expected > 0 && written != expected) {
                    out.delete();
                    throw new RuntimeException("tải thiếu dữ liệu (" + written + "/" + expected + " byte), thử lại");
                }
                android.content.pm.PackageInfo pi = getPackageManager().getPackageArchiveInfo(out.getPath(), 0);
                if (pi == null) {
                    out.delete();
                    throw new RuntimeException("file cập nhật bị lỗi, thử lại");
                }
                final Uri apkUri = FileProvider.getUriForFile(MainWebActivity.this, "com.drtamphuc.aiteam.fileprovider", out);
                runOnUiThread(() -> {
                    Intent install = new Intent(Intent.ACTION_VIEW);
                    install.setDataAndType(apkUri, "application/vnd.android.package-archive");
                    install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(install);
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainWebActivity.this, "Chưa tải được bản cập nhật: " + e.getMessage(), Toast.LENGTH_LONG).show());
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    public class AndroidBridge {
        @JavascriptInterface
        public String layChuChiaSe() {
            String chu = chuChiaSe;
            chuChiaSe = null;
            return chu == null ? "" : chu;
        }

        // ----- Cảm biến & sức khoẻ (06/12/2026): chỉ đọc, chỉ khi sếp bật nguồn trong app -----
        @JavascriptInterface
        public String healthStatus() { return HealthBridge.status(MainWebActivity.this); }

        @JavascriptInterface
        public void requestHealthPermissions(String key) { HealthBridge.requestPermission(MainWebActivity.this, key, REQ_HEALTH_PERM); }

        @JavascriptInterface
        public String readHealthJson() { return HealthBridge.readJson(MainWebActivity.this); }

        @JavascriptInterface
        public float readLightLux() { return HealthBridge.readLightLux(MainWebActivity.this); }

        @JavascriptInterface
        public String getAppVersionName() {
            // Đọc số phiên bản thật đã cài (từ build.gradle), không ghi cứng — trước đây quên sửa nên app báo sai và đòi cập nhật mãi.
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
        }

        @JavascriptInterface
        public int getAppVersionCode() {
            try {
                android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
            } catch (Exception e) { return 0; }
        }

        @JavascriptInterface
        public void openNotificationAccessSettings() {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public int getDeviceScreenTimeMinutes() {
            try {
                AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
                if (appOps == null) return -1;
                int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName());
                if (mode != AppOpsManager.MODE_ALLOWED) return -1;
                UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
                if (usm == null) return -1;
                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                long startMs = cal.getTimeInMillis();
                long nowMs = System.currentTimeMillis();
                Map<String, UsageStats> map = usm.queryAndAggregateUsageStats(startMs, nowMs);
                if (map == null || map.isEmpty()) return 0;
                long totalMs = 0L;
                for (UsageStats us : map.values()) {
                    if (us != null && us.getTotalTimeInForeground() > 0) {
                        totalMs += us.getTotalTimeInForeground();
                    }
                }
                return (int) Math.min(1440L, Math.max(0L, totalMs / 60000L));
            } catch (Exception ignored) {
                return -1;
            }
        }

        @JavascriptInterface
        public void openUsageAccessSettings() {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public boolean hasAuthCookie() {
            try {
                String cookies = CookieManager.getInstance().getCookie(DEFAULT_URL);
                return cookies != null && (cookies.contains("aiteam_sess=") || cookies.contains("CF_Authorization="));
            } catch (Exception ignored) {
                return false;
            }
        }

        @JavascriptInterface
        public void flushCookies() {
            flushCookiesSafe();
        }

        @JavascriptInterface
        public boolean isBubbleRunning() {
            return FloatingBubbleService.isRunning;
        }

        @JavascriptInterface
        public void toggleBubble() {
            runOnUiThread(() -> toggleFloatingBubbleInternal(false));
        }

        @JavascriptInterface
        public boolean isAccessibilityEnabled() {
            return AIAccessibilityService.isOn();
        }

        @JavascriptInterface
        public void openAccessibilitySettings() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public void openPhoneSetup() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(MainWebActivity.this, PhoneSetupActivity.class));
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public void setKeepScreenOn(final boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        // Đọc to bằng giọng máy (không qua máy chủ)
        @JavascriptInterface
        public void speak(final String text) { VoiceReply.speak(MainWebActivity.this, text); }

        // Khoá sinh trắc học (vân tay/khuôn mặt, hoặc mã khoá màn hình) cho màn hình nhạy cảm
        @JavascriptInterface
        public boolean canAuth() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
            android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        }

        @JavascriptInterface
        @android.annotation.SuppressLint("NewApi")
        public void authenticate(final String reason) {
            runOnUiThread(() -> {
                if (!canAuth()) { emitVoice("onAndroidAuth", "false"); return; }
                try {
                    android.hardware.biometrics.BiometricPrompt.Builder b = new android.hardware.biometrics.BiometricPrompt.Builder(MainWebActivity.this)
                            .setTitle("PAOS")
                            .setDescription(reason == null || reason.isEmpty() ? "Xác nhận để mở màn hình này" : reason);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        b.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
                                | android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL);
                    } else {
                        b.setDeviceCredentialAllowed(true);
                    }
                    b.build().authenticate(new android.os.CancellationSignal(), getMainExecutor(),
                            new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                                @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult r) { emitVoice("onAndroidAuth", "true"); }
                                @Override public void onAuthenticationError(int code, CharSequence msg) { emitVoice("onAndroidAuth", "false"); }
                            });
                } catch (Exception e) { emitVoice("onAndroidAuth", "false"); }
            });
        }

        // Nhận dạng chữ trong ảnh ngay trên máy (ML Kit, không gửi ảnh đi đâu); kết quả: window.onAndroidOcr(text)
        @JavascriptInterface
        public void ocrImage(final String base64) {
            runOnUiThread(() -> {
                try {
                    byte[] raw = android.util.Base64.decode(base64, android.util.Base64.DEFAULT);
                    android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length);
                    if (bm == null) { emitVoice("onAndroidOcrError", "'decode'"); return; }
                    com.google.mlkit.vision.text.TextRecognizer rec = com.google.mlkit.vision.text.TextRecognition.getClient(
                            com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);
                    rec.process(com.google.mlkit.vision.common.InputImage.fromBitmap(bm, 0))
                            .addOnSuccessListener(t -> emitVoice("onAndroidOcr", JSONObject.quote(t.getText())))
                            .addOnFailureListener(e -> emitVoice("onAndroidOcrError", "'ocr'"));
                } catch (Exception e) { emitVoice("onAndroidOcrError", "'ocr'"); }
            });
        }

        // Rung nhẹ báo sự kiện (ví dụ có việc chờ sếp duyệt)
        @JavascriptInterface
        public void vibrate(final int ms) {
            try {
                android.os.Vibrator v = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v == null || !v.hasVibrator()) return;
                long d = Math.max(20, Math.min(ms, 1500));
                android.os.VibrationEffect eff = null;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    eff = android.os.VibrationEffect.createOneShot(d, android.os.VibrationEffect.DEFAULT_AMPLITUDE);
                    // Gắn loại âm báo "thông báo" để Android không chặn rung của app (rung không gắn loại có thể bị tắt theo cài đặt)
                    android.media.AudioAttributes aa = new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build();
                    v.cancel();
                    v.vibrate(eff, aa);
                } else {
                    v.vibrate(d);
                }
            } catch (Exception ignored) { }
        }

        // Bật/tắt đèn pin (không cần quyền camera). Trả về trạng thái sau khi bấm.
        @JavascriptInterface
        public boolean toggleTorch() {
            try {
                android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager) getSystemService(CAMERA_SERVICE);
                if (cm == null) return false;
                String id = null;
                for (String c : cm.getCameraIdList()) {
                    Boolean f = cm.getCameraCharacteristics(c).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (Boolean.TRUE.equals(f)) { id = c; break; }
                }
                if (id == null) return false;
                torchOn = !torchOn;
                cm.setTorchMode(id, torchOn);
                return torchOn;
            } catch (Exception e) { torchOn = false; return false; }
        }

        @JavascriptInterface
        public boolean canListen() { return android.speech.SpeechRecognizer.isRecognitionAvailable(MainWebActivity.this); }

        // Nghe giọng nói tiếng Việt bằng bộ nhận dạng của máy; kết quả gửi về window.onAndroidSpeech(text)
        @JavascriptInterface
        public void listen() {
            runOnUiThread(() -> {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO_PERM);
                    emitVoice("onAndroidSpeechError", "'mic'");
                    return;
                }
                if (!android.speech.SpeechRecognizer.isRecognitionAvailable(MainWebActivity.this)) {
                    emitVoice("onAndroidSpeechError", "'unavailable'");
                    return;
                }
                releaseSpeech();
                sp = android.speech.SpeechRecognizer.createSpeechRecognizer(MainWebActivity.this);
                android.content.Intent it = new android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                it.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                it.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
                it.putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                sp.setRecognitionListener(new android.speech.RecognitionListener() {
                    @Override public void onReadyForSpeech(android.os.Bundle p) { emitVoice("onAndroidSpeechState", "'listening'"); }
                    @Override public void onBeginningOfSpeech() { }
                    @Override public void onRmsChanged(float rms) { }
                    @Override public void onBufferReceived(byte[] buf) { }
                    @Override public void onEndOfSpeech() { }
                    @Override public void onError(int code) { emitVoice("onAndroidSpeechError", String.valueOf(code)); releaseSpeech(); }
                    @Override public void onResults(android.os.Bundle r) {
                        java.util.ArrayList<String> l = r.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                        String t = (l != null && !l.isEmpty()) ? l.get(0) : "";
                        emitVoice("onAndroidSpeech", JSONObject.quote(t));
                        releaseSpeech();
                    }
                    @Override public void onPartialResults(android.os.Bundle r) {
                        java.util.ArrayList<String> l = r.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                        if (l != null && !l.isEmpty()) emitVoice("onAndroidSpeechPartial", JSONObject.quote(l.get(0)));
                    }
                    @Override public void onEvent(int type, android.os.Bundle params) { }
                });
                sp.startListening(it);
            });
        }

        @JavascriptInterface
        public void stopListening() { runOnUiThread(() -> { if (sp != null) sp.stopListening(); }); }

        @JavascriptInterface
        public String getPhoneStatusJson() {
            try {
                android.content.IntentFilter ifilter = new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED);
                Intent bs = registerReceiver(null, ifilter);
                int pct = -1;
                boolean charging = false;
                if (bs != null) {
                    int lvl = bs.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                    int scl = bs.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
                    if (lvl >= 0 && scl > 0) pct = Math.round(lvl * 100f / scl);
                    int st = bs.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                    charging = (st == android.os.BatteryManager.BATTERY_STATUS_CHARGING || st == android.os.BatteryManager.BATTERY_STATUS_FULL);
                }
                JSONObject o = new JSONObject();
                o.put("battery", pct);
                o.put("charging", charging);
                o.put("model", Build.MODEL);
                o.put("android", Build.VERSION.RELEASE);
                o.put("accessibilityOn", AIAccessibilityService.isOn());
                o.put("bubbleOn", FloatingBubbleService.isRunning);
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public String listInstalledAppsJson() {
            return PhoneCommandExecutor.listInstalledAppsJson(MainWebActivity.this);
        }

        @JavascriptInterface
        public boolean launchAndroidApp(String pkg) {
            return PhoneCommandExecutor.launchPackage(MainWebActivity.this, pkg);
        }

        @JavascriptInterface
        public String runPhoneAction(String cmd) {
            return PhoneCommandExecutor.execute(MainWebActivity.this, cmd);
        }

        @JavascriptInterface
        public String readScreenText() {
            AIAccessibilityService svc = AIAccessibilityService.get();
            return svc != null ? svc.dumpScreen() : "";
        }

        @JavascriptInterface
        public void clearWebCache() {
            runOnUiThread(() -> {
                if (webView != null) webView.clearCache(true);
            });
        }

        @JavascriptInterface
        public void downloadAndInstallApk(String url) {
            downloadAndInstallApkInternal(url != null && !url.isEmpty() ? url : "https://ai.drtamphuc.com/downloads/AI-Team.apk");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE_CHOOSER) {
            if (fileCallback != null) {
                Uri[] res = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                fileCallback.onReceiveValue(res);
                fileCallback = null;
            }
        } else if (requestCode == REQ_OVERLAY) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) {
                toggleFloatingBubbleInternal(true);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOC_PERM && pendingGeoCb != null) {
            boolean geoOk = false;
            for (int g : grantResults) if (g == PackageManager.PERMISSION_GRANTED) geoOk = true;
            pendingGeoCb.invoke(pendingGeoOrigin, geoOk, false);
            pendingGeoCb = null;
            pendingGeoOrigin = null;
        }
        if (requestCode == REQ_AUDIO_PERM && pendingWebPerm != null) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pendingWebPerm.grant(pendingWebPerm.getResources());
            } else {
                pendingWebPerm.deny();
            }
            pendingWebPerm = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
