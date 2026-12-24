package com.drtamphuc.aiteam;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

public class PairActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri data = getIntent() != null ? getIntent().getData() : null;
        String token = data != null && "aiteam".equals(data.getScheme()) ? data.getQueryParameter("token") : null;
        String origin = token != null ? data.getQueryParameter("origin") : null;
        if (token == null || token.isEmpty()) { finish(); return; }
        if (!com.drtamphuc.aiteam.os.LienKet.ghepDuoc(origin)) {
            Toast.makeText(this, "Đã chặn liên kết ghép đôi tới máy chủ lạ.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        // Liên kết này mở được từ bất kỳ trang web nào nên luôn hỏi người dùng trước.
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("Ghép đôi với PAOS?")
                .setMessage("Chỉ đồng ý nếu bạn vừa tự bấm nút ghép đôi trong PAOS.")
                .setPositiveButton("Ghép đôi", (d, w) -> {
                    WidgetApiClient.savePair(this, token, origin);
                    AITeamWidgetProvider.refreshAllAsync(this);
                    Toast.makeText(this, "Đã kích hoạt Widget PAOS!", Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("Không", null)
                .setOnDismissListener(d -> finish())
                .show();
    }
}
