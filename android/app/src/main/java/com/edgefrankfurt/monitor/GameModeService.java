package com.edgefrankfurt.monitor;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;

public class GameModeService extends Service {
    static final String PREFERENCES = "game_mode";
    static final String KEY_ENABLED = "enabled";
    static final String ACTION_START = "com.edgefrankfurt.monitor.GAME_MODE_START";
    static final String ACTION_STOP = "com.edgefrankfurt.monitor.GAME_MODE_STOP";

    private static final String CHANNEL_ID = "game_mode";
    private static final int NOTIFICATION_ID = 2;

    private WifiManager.WifiLock wifiLock;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            preferences().edit().putBoolean(KEY_ENABLED, false).apply();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (intent != null && ACTION_START.equals(intent.getAction())) {
            preferences().edit().putBoolean(KEY_ENABLED, true).apply();
        }
        if (!preferences().getBoolean(KEY_ENABLED, false)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
        acquireLowLatencyWifiLock();
        return START_STICKY;
    }

    private void acquireLowLatencyWifiLock() {
        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (wifiManager == null) {
            throw new IllegalStateException("Wi-Fi tidak tersedia di perangkat ini.");
        }

        int mode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                : WifiManager.WIFI_MODE_FULL_HIGH_PERF;
        if (wifiLock == null) {
            wifiLock = wifiManager.createWifiLock(mode, "EdgeFrankfurt:GameMode");
            wifiLock.setReferenceCounted(false);
        }
        if (!wifiLock.isHeld()) wifiLock.acquire();
    }

    private Notification buildNotification() {
        Intent openApp = new Intent(this, MainActivity.class);
        PendingIntent openPendingIntent = PendingIntent.getActivity(
                this, 0, openApp, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stopIntent = new Intent(this, GameModeService.class).setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        return builder
                .setContentTitle("Mode game aktif")
                .setContentText("Performa latensi Wi-Fi aktif; hasil bergantung perangkat dan jaringan.")
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentIntent(openPendingIntent)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Nonaktifkan", stopPendingIntent)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Mode game", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Menjaga Wi-Fi pada mode performa latensi rendah saat bermain.");
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private SharedPreferences preferences() {
        return getSharedPreferences(PREFERENCES, MODE_PRIVATE);
    }

    @Override
    public void onDestroy() {
        if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
