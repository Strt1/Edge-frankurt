package com.edgefrankfurt.monitor;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class PingMonitorService extends Service {
    static final String PREFERENCES = "edge_monitor";
    static final String KEY_MONITORING = "monitoring";
    static final String KEY_SAMPLES = "samples";
    static final String KEY_LAST_LATENCY = "last_latency";
    static final String KEY_LAST_POP = "last_pop";
    static final String KEY_LAST_ERROR = "last_error";

    static final String ACTION_START = "com.edgefrankfurt.monitor.START";
    static final String ACTION_RESULT = "com.edgefrankfurt.monitor.RESULT";

    private static final String CHANNEL_ID = "ping_monitor";
    private static final int NOTIFICATION_ID = 1;
    private static final String PROBE_URL = "https://www.cloudflare.com/cdn-cgi/trace";
    private static final int SAMPLE_LIMIT = 30;
    private static final long MONITOR_INTERVAL_SECONDS = 2;

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    private volatile boolean monitoring;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        boolean enabled = getPreferences().getBoolean(KEY_MONITORING, false);
        if (intent != null && ACTION_START.equals(intent.getAction())) enabled = true;
        if (!enabled) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (monitoring) return START_STICKY;

        monitoring = true;
        getPreferences().edit().putBoolean(KEY_MONITORING, true).apply();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification("Menghubungkan…"));
        executor.execute(this::runProbe);
        return START_STICKY;
    }

    private void runProbe() {
        if (!monitoring) return;

        Integer latency = null;
        String pop = "";
        String error = "";
        HttpURLConnection connection = null;
        try {
            URL url = new URL(PROBE_URL + "?_edge_ping=" + System.nanoTime());
            long started = System.nanoTime();
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setUseCaches(false);
            connection.setRequestProperty("Cache-Control", "no-cache");
            connection.setRequestProperty("User-Agent", "EdgeFrankfurt/1.0 Android");
            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 400) {
                throw new java.io.IOException("Server merespons HTTP " + responseCode);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("colo=")) pop = line.substring(5).trim();
                }
            }
            latency = (int) Math.max(0, Math.round((System.nanoTime() - started) / 1_000_000.0));
        } catch (Exception exception) {
            error = exception instanceof java.net.SocketTimeoutException
                    ? "Waktu permintaan habis."
                    : "Tes gagal: " + exception.getMessage();
        } finally {
            if (connection != null) connection.disconnect();
        }

        if (!monitoring) return;
        saveResult(latency, pop, error);
        broadcastResult();
        String notificationText = latency == null
                ? "Tes gagal · " + error
                : "Ping " + latency + " ms" + (pop.isEmpty() ? "" : " · POP " + pop);
        updateNotification(notificationText);
        executor.schedule(this::runProbe, MONITOR_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    private void saveResult(Integer latency, String pop, String error) {
        SharedPreferences prefs = getPreferences();
        List<String> samples = new ArrayList<>();
        String saved = prefs.getString(KEY_SAMPLES, "");
        if (saved != null && !saved.isEmpty()) {
            for (String sample : saved.split(",")) {
                if (!sample.isEmpty()) samples.add(sample);
            }
        }
        samples.add(latency == null ? "-1" : String.valueOf(latency));
        while (samples.size() > SAMPLE_LIMIT) samples.remove(0);

        StringBuilder history = new StringBuilder();
        for (String sample : samples) {
            if (history.length() > 0) history.append(',');
            history.append(sample);
        }
        prefs.edit()
                .putString(KEY_SAMPLES, history.toString())
                .putInt(KEY_LAST_LATENCY, latency == null ? -1 : latency)
                .putString(KEY_LAST_POP, pop)
                .putString(KEY_LAST_ERROR, error)
                .apply();
    }

    private void broadcastResult() {
        Intent intent = new Intent(ACTION_RESULT).setPackage(getPackageName());
        sendBroadcast(intent);
    }

    private SharedPreferences getPreferences() {
        return getSharedPreferences(PREFERENCES, MODE_PRIVATE);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Pemantauan ping", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Menampilkan status pemantauan ping yang berjalan di latar belakang.");
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification buildNotification(String status) {
        Intent openApp = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, openApp, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return builder
                .setContentTitle("Edge Frankfurt · Monitor aktif")
                .setContentText(status)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String status) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.notify(NOTIFICATION_ID, buildNotification(status));
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        monitoring = false;
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
