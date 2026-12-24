package com.drtamphuc.aiteam;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.BloodPressureRecord;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.OxygenSaturationRecord;
import android.health.connect.datatypes.SleepSessionRecord;
import android.health.connect.datatypes.StepsRecord;
import android.health.connect.datatypes.WeightRecord;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.OutcomeReceiver;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;

/**
 * Đọc dữ liệu sức khoẻ qua Health Connect của hệ điều hành (Android 14+ có sẵn trong hệ thống;
 * Google Fit, Samsung Health, Huawei Health... ghi vào đó thì app này đọc được).
 * Chỉ ĐỌC, chỉ khi sếp đã cấp từng quyền và đã bật nguồn trong app. Hàm đọc chạy trên luồng nền của WebView, chặn có hạn giờ.
 */
final class HealthBridge {
    private HealthBridge() {}

    static final String P = "android.permission.health.";
    // khoá giao diện -> quyền Health Connect
    static String permOf(String key) {
        switch (key) {
            case "hc_steps": return P + "READ_STEPS";
            case "hc_sleep": return P + "READ_SLEEP";
            case "hc_hr": return P + "READ_HEART_RATE";
            case "hc_bp": return P + "READ_BLOOD_PRESSURE";
            case "hc_spo2": return P + "READ_OXYGEN_SATURATION";
            case "hc_weight": return P + "READ_WEIGHT";
            default: return null;
        }
    }

    static boolean supported() { return Build.VERSION.SDK_INT >= 34; }

    static HealthConnectManager mgr(Context c) {
        if (!supported()) return null;
        try { return (HealthConnectManager) c.getSystemService(Context.HEALTHCONNECT_SERVICE); } catch (Throwable t) { return null; }
    }

    static boolean has(Context c, String key) {
        String p = permOf(key);
        return p != null && c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    /** "khong-ho-tro" (Android < 14), "chua-cap-quyen", "san-sang" */
    static String status(Context c) {
        if (!supported() || mgr(c) == null) return "khong-ho-tro (cần Android 14 trở lên)";
        int n = 0;
        for (String k : new String[]{"hc_steps", "hc_sleep", "hc_hr", "hc_bp", "hc_spo2", "hc_weight"}) if (has(c, k)) n++;
        return n == 0 ? "chua-cap-quyen" : ("san-sang (" + n + "/6 quyền)");
    }

    static void requestPermission(Activity a, String key, int reqCode) {
        String p = permOf(key);
        if (p == null || !supported()) return;
        if (a.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return;
        a.runOnUiThread(() -> a.requestPermissions(new String[]{p}, reqCode));
    }

    private static final Executor DIRECT = Runnable::run;

    private static <T> T await(AtomicReference<T> ref, CountDownLatch latch) {
        try { latch.await(8, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        return ref.get();
    }

    private static TimeInstantRangeFilter range(Instant from, Instant to) {
        return new TimeInstantRangeFilter.Builder().setStartTime(from).setEndTime(to).build();
    }

    /** Đọc tóm tắt: bước hôm nay, ngủ đêm qua, nhịp tim 24g, HA/SpO2/cân nặng mới nhất (7 ngày/30 ngày). Thiếu quyền hoặc không có dữ liệu thì bỏ qua mục đó. */
    static String readJson(Context c) {
        JSONObject out = new JSONObject();
        HealthConnectManager m = mgr(c);
        if (m == null) return "{}";
        Instant now = Instant.now();
        try {
            if (has(c, "hc_steps")) {
                java.time.ZonedDateTime z = java.time.ZonedDateTime.now().toLocalDate().atStartOfDay(java.time.ZoneId.systemDefault());
                Long v = aggLong(m, range(z.toInstant(), now), StepsRecord.STEPS_COUNT_TOTAL);
                if (v != null) out.put("steps", v);
            }
            if (has(c, "hc_sleep")) {
                Long ms = aggLong(m, range(now.minus(Duration.ofHours(30)), now), SleepSessionRecord.SLEEP_DURATION_TOTAL); // tổng thời lượng ngủ, đơn vị mili giây
                if (ms != null && ms >= 60000L) out.put("sleepMin", ms / 60000L);
            }
            if (has(c, "hc_hr")) {
                TimeInstantRangeFilter f = range(now.minus(Duration.ofHours(24)), now);
                Long avg = aggLong(m, f, HeartRateRecord.BPM_AVG), mn = aggLong(m, f, HeartRateRecord.BPM_MIN), mx = aggLong(m, f, HeartRateRecord.BPM_MAX);
                if (avg != null) { out.put("hrAvg", avg); if (mn != null) out.put("hrMin", mn); if (mx != null) out.put("hrMax", mx); }
            }
            if (has(c, "hc_bp")) {
                BloodPressureRecord r = latest(m, BloodPressureRecord.class, now.minus(Duration.ofDays(7)), now);
                if (r != null) { out.put("bpSys", Math.round(r.getSystolic().getInMillimetersOfMercury())); out.put("bpDia", Math.round(r.getDiastolic().getInMillimetersOfMercury())); }
            }
            if (has(c, "hc_spo2")) {
                OxygenSaturationRecord r = latest(m, OxygenSaturationRecord.class, now.minus(Duration.ofDays(7)), now);
                if (r != null) out.put("spo2", r.getPercentage().getValue());
            }
            if (has(c, "hc_weight")) {
                WeightRecord r = latest(m, WeightRecord.class, now.minus(Duration.ofDays(30)), now);
                if (r != null) out.put("weightKg", r.getWeight().getInGrams() / 1000.0);
            }
        } catch (Throwable t) {
            try { out.put("loi", String.valueOf(t.getMessage())); } catch (Exception ignored) {}
        }
        return out.toString();
    }

    private static Long aggLong(HealthConnectManager m, TimeInstantRangeFilter f, android.health.connect.datatypes.AggregationType<Long> type) {
        AtomicReference<Long> ref = new AtomicReference<>();
        CountDownLatch l = new CountDownLatch(1);
        AggregateRecordsRequest<Long> req = new AggregateRecordsRequest.Builder<Long>(f).addAggregationType(type).build();
        m.aggregate(req, DIRECT, new OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException>() {
            @Override public void onResult(AggregateRecordsResponse<Long> r) { ref.set(r.get(type)); l.countDown(); }
            @Override public void onError(HealthConnectException e) { l.countDown(); }
        });
        return await(ref, l);
    }

    private static Duration aggDuration(HealthConnectManager m, TimeInstantRangeFilter f, android.health.connect.datatypes.AggregationType<Duration> type) {
        AtomicReference<Duration> ref = new AtomicReference<>();
        CountDownLatch l = new CountDownLatch(1);
        AggregateRecordsRequest<Duration> req = new AggregateRecordsRequest.Builder<Duration>(f).addAggregationType(type).build();
        m.aggregate(req, DIRECT, new OutcomeReceiver<AggregateRecordsResponse<Duration>, HealthConnectException>() {
            @Override public void onResult(AggregateRecordsResponse<Duration> r) { ref.set(r.get(type)); l.countDown(); }
            @Override public void onError(HealthConnectException e) { l.countDown(); }
        });
        return await(ref, l);
    }

    private static <R extends android.health.connect.datatypes.Record> R latest(HealthConnectManager m, Class<R> cls, Instant from, Instant to) {
        AtomicReference<R> ref = new AtomicReference<>();
        CountDownLatch l = new CountDownLatch(1);
        ReadRecordsRequestUsingFilters<R> req = new ReadRecordsRequestUsingFilters.Builder<>(cls)
                .setTimeRangeFilter(range(from, to)).setAscending(false).setPageSize(1).build();
        m.readRecords(req, DIRECT, new OutcomeReceiver<ReadRecordsResponse<R>, HealthConnectException>() {
            @Override public void onResult(ReadRecordsResponse<R> r) {
                List<R> list = r.getRecords();
                if (list != null && !list.isEmpty()) ref.set(list.get(0));
                l.countDown();
            }
            @Override public void onError(HealthConnectException e) { l.countDown(); }
        });
        return await(ref, l);
    }

    /** Ánh sáng môi trường (lux) bằng cảm biến thật của máy; -1 nếu máy không có. */
    static float readLightLux(Context c) {
        SensorManager sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return -1f;
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_LIGHT);
        if (s == null) return -1f;
        final float[] val = {-1f};
        final CountDownLatch l = new CountDownLatch(1);
        SensorEventListener ls = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) { val[0] = e.values[0]; l.countDown(); }
            @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };
        Handler h = new Handler(Looper.getMainLooper());
        sm.registerListener(ls, s, SensorManager.SENSOR_DELAY_NORMAL, h);
        try { l.await(2, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        sm.unregisterListener(ls);
        return val[0];
    }
}
