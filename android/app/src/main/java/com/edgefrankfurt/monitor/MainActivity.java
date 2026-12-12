package com.edgefrankfurt.monitor;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String PROBE_URL = "https://www.cloudflare.com/cdn-cgi/trace";
    private static final int GREEN = Color.rgb(103, 230, 171);
    private static final int BACKGROUND = Color.rgb(9, 13, 19);
    private static final int PANEL = Color.rgb(16, 23, 32);
    private static final int MUTED = Color.rgb(139, 153, 165);
    private static final int SAMPLE_LIMIT = 30;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Integer> samples = new ArrayList<>();
    private TextView latencyText;
    private TextView statusText;
    private TextView popText;
    private TextView detailText;
    private TextView minText;
    private TextView maxText;
    private TextView jitterText;
    private TextView failuresText;
    private Button testButton;
    private Button monitorButton;
    private boolean receiverRegistered;
    private boolean monitoring;
    private boolean requestRunning;
    private final BroadcastReceiver monitorReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshMonitorState();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildScreen();
        monitoring = preferences().getBoolean(PingMonitorService.KEY_MONITORING, false);
        updateMonitorButton();
        if (monitoring) startMonitorService();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(28), dp(22), dp(20));
        scroll.addView(page);

        TextView brand = text("◆  EDGE / FRANKFURT", 13, GREEN, true);
        brand.setLetterSpacing(0.08f);
        page.addView(brand);
        page.addView(space(30));

        page.addView(text("NETWORK MONITOR", 10, GREEN, true));
        TextView title = text("Ping ke edge\nFrankfurt", 31, Color.WHITE, true);
        title.setLineSpacing(dp(2), 1f);
        page.addView(title);
        page.addView(space(8));
        page.addView(text("Ukur waktu respons dari jaringan perangkat Anda.", 13, MUTED, false));
        page.addView(space(22));

        LinearLayout mainCard = card();
        page.addView(mainCard);
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.addView(text("LATENSI HTTP", 10, MUTED, true), new LinearLayout.LayoutParams(0, -2, 1));
        statusText = text("SIAP DIUJI", 10, GREEN, true);
        statusRow.addView(statusText);
        mainCard.addView(statusRow);

        LinearLayout latencyRow = new LinearLayout(this);
        latencyRow.setGravity(Gravity.BOTTOM);
        latencyRow.setPadding(0, dp(18), 0, dp(4));
        latencyText = text("--", 62, Color.WHITE, false);
        latencyText.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        latencyRow.addView(latencyText);
        TextView unit = text(" ms", 15, MUTED, false);
        unit.setPadding(0, 0, 0, dp(9));
        latencyRow.addView(unit);
        mainCard.addView(latencyRow);
        detailText = text("Tekan Tes sekarang untuk memulai.", 12, MUTED, false);
        mainCard.addView(detailText);
        page.addView(space(18));

        LinearLayout popCard = card();
        page.addView(popCard);
        popCard.addView(text("EDGE POINT OF PRESENCE", 10, MUTED, true));
        LinearLayout popRow = new LinearLayout(this);
        popRow.setGravity(Gravity.CENTER_VERTICAL);
        popRow.setPadding(0, dp(10), 0, 0);
        TextView locationIcon = text("⌖", 25, GREEN, true);
        locationIcon.setPadding(0, 0, dp(10), 0);
        popRow.addView(locationIcon);
        LinearLayout popLabels = new LinearLayout(this);
        popLabels.setOrientation(LinearLayout.VERTICAL);
        popText = text("POP belum diketahui", 17, Color.WHITE, true);
        popLabels.addView(popText);
        TextView popCaption = text("Lokasi edge aktual mengikuti routing jaringan", 11, MUTED, false);
        popCaption.setPadding(0, dp(3), 0, 0);
        popLabels.addView(popCaption);
        popRow.addView(popLabels);
        popCard.addView(popRow);
        page.addView(space(14));

        LinearLayout statsCard = card();
        page.addView(statsCard);
        statsCard.addView(text("RINGKASAN SESI", 10, MUTED, true));
        LinearLayout stats = new LinearLayout(this);
        stats.setPadding(0, dp(16), 0, 0);
        stats.addView(statColumn("TERENDAH", "-- ms"), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(statColumn("TERTINGGI", "-- ms"), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(statColumn("JITTER", "-- ms"), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(statColumn("GAGAL", "0%"), new LinearLayout.LayoutParams(0, -2, 1));
        statsCard.addView(stats);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.VERTICAL);
        buttons.setPadding(0, dp(16), 0, 0);
        page.addView(buttons);
        testButton = button("Tes sekarang", true);
        buttons.addView(testButton, matchWrap());
        LinearLayout.LayoutParams monitorParams = matchWrap();
        monitorParams.topMargin = dp(9);
        monitorButton = button("Mulai monitor", false);
        buttons.addView(monitorButton, monitorParams);
        testButton.setOnClickListener(view -> runProbe());
        monitorButton.setOnClickListener(view -> toggleMonitor());

        page.addView(space(18));
        TextView note = text("8 ms adalah sasaran, bukan jaminan. Aplikasi mengukur HTTP RTT ke Cloudflare; edge terdekat belum tentu berada di Frankfurt. Lokasi ditampilkan dari POP aktual.", 11, MUTED, false);
        note.setLineSpacing(dp(3), 1f);
        page.addView(note);
        page.addView(space(18));
        TextView footer = text("EDGE / FRANKFURT  ·  BROWSER-FREE NATIVE PROBE", 9, Color.rgb(83, 97, 109), true);
        page.addView(footer);
        setContentView(scroll);
    }

    private LinearLayout statColumn(String label, String initial) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView labelView = text(label, 8, MUTED, true);
        column.addView(labelView);
        TextView value = text(initial, 13, Color.WHITE, true);
        value.setPadding(0, dp(6), 0, 0);
        column.addView(value);
        switch (label) {
            case "TERENDAH": minText = value; break;
            case "TERTINGGI": maxText = value; break;
            case "JITTER": jitterText = value; break;
            case "GAGAL": failuresText = value; break;
        }
        return column;
    }

    private void runProbe() {
        if (requestRunning) return;
        requestRunning = true;
        testButton.setEnabled(false);
        detailText.setText("Mengukur respons endpoint Frankfurt…");
        executor.execute(() -> {
            Integer latency = null;
            String pop = null;
            String error = null;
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

            final Integer result = latency;
            final String popCode = pop;
            final String errorMessage = error;
            runOnUiThread(() -> {
                requestRunning = false;
                testButton.setEnabled(true);
                if (result != null) {
                    if (samples.size() == SAMPLE_LIMIT) samples.remove(0);
                    samples.add(result);
                    latencyText.setText(String.valueOf(result));
                    statusText.setText(monitoring ? "MONITOR AKTIF" : "TES SELESAI");
                    popText.setText(popCode == null || popCode.isEmpty() ? "POP tidak tersedia" : "POP " + popCode);
                    detailText.setText(result <= 8 ? "Memenuhi sasaran 8 ms." : "Di atas sasaran 8 ms.");
                    updateStats();
                } else {
                    if (samples.size() == SAMPLE_LIMIT) samples.remove(0);
                    samples.add(null);
                    statusText.setText(monitoring ? "MONITOR AKTIF" : "TES GAGAL");
                    detailText.setText(errorMessage == null ? "Tes gagal." : errorMessage);
                    updateStats();
                }
            });
        });
    }

    private void updateStats() {
        List<Integer> values = new ArrayList<>();
        int failures = 0;
        for (Integer sample : samples) {
            if (sample == null) failures++;
            else values.add(sample);
        }
        if (!values.isEmpty()) {
            int minimum = values.get(0);
            int maximum = values.get(0);
            long deltaSum = 0;
            for (int i = 0; i < values.size(); i++) {
                int value = values.get(i);
                minimum = Math.min(minimum, value);
                maximum = Math.max(maximum, value);
                if (i > 0) deltaSum += Math.abs(value - values.get(i - 1));
            }
            minText.setText(minimum + " ms");
            maxText.setText(maximum + " ms");
            jitterText.setText(values.size() < 2 ? "-- ms" : String.format(Locale.US, "%.1f ms", deltaSum / (double) (values.size() - 1)));
        }
        failuresText.setText(String.format(Locale.US, "%d%%", samples.isEmpty() ? 0 : Math.round(failures * 100f / samples.size())));
    }

    private void toggleMonitor() {
        if (monitoring) {
            monitoring = false;
            preferences().edit().putBoolean(PingMonitorService.KEY_MONITORING, false).apply();
            stopService(new Intent(this, PingMonitorService.class));
            updateMonitorButton();
            statusText.setText("MONITOR DIHENTIKAN");
            detailText.setText("Pemantauan latensi telah dihentikan.");
            return;
        }

        monitoring = true;
        preferences().edit().putBoolean(PingMonitorService.KEY_MONITORING, true).apply();
        updateMonitorButton();
        statusText.setText("MONITOR AKTIF");
        detailText.setText("Pemantauan berjalan di latar belakang.");
        startMonitorService();
    }

    private void startMonitorService() {
        Intent intent = new Intent(this, PingMonitorService.class)
                .setAction(PingMonitorService.ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (RuntimeException exception) {
            monitoring = false;
            preferences().edit().putBoolean(PingMonitorService.KEY_MONITORING, false).apply();
            updateMonitorButton();
            statusText.setText("MONITOR GAGAL");
            detailText.setText("Layanan latar belakang tidak dapat dimulai: " + exception.getMessage());
        }
    }

    private SharedPreferences preferences() {
        return getSharedPreferences(PingMonitorService.PREFERENCES, MODE_PRIVATE);
    }

    private void updateMonitorButton() {
        monitorButton.setText(monitoring ? "Hentikan monitor" : "Aktifkan monitor");
    }

    private void refreshMonitorState() {
        SharedPreferences prefs = preferences();
        monitoring = prefs.getBoolean(PingMonitorService.KEY_MONITORING, false);
        updateMonitorButton();

        samples.clear();
        String savedSamples = prefs.getString(PingMonitorService.KEY_SAMPLES, "");
        if (savedSamples != null && !savedSamples.isEmpty()) {
            for (String savedSample : savedSamples.split(",")) {
                try {
                    int sample = Integer.parseInt(savedSample);
                    samples.add(sample < 0 ? null : sample);
                } catch (NumberFormatException ignored) {
                    // Skip malformed persisted samples and keep rendering the remaining history.
                }
            }
        }
        while (samples.size() > SAMPLE_LIMIT) samples.remove(0);

        int latency = prefs.getInt(PingMonitorService.KEY_LAST_LATENCY, -1);
        String pop = prefs.getString(PingMonitorService.KEY_LAST_POP, "");
        String error = prefs.getString(PingMonitorService.KEY_LAST_ERROR, "");
        if (latency >= 0) {
            latencyText.setText(String.valueOf(latency));
            popText.setText(pop == null || pop.isEmpty() ? "POP tidak tersedia" : "POP " + pop);
            detailText.setText(latency <= 8 ? "Memenuhi sasaran 8 ms." : "Di atas sasaran 8 ms.");
            statusText.setText(monitoring ? "MONITOR AKTIF" : "TES SELESAI");
        } else if (error != null && !error.isEmpty()) {
            detailText.setText(error);
            statusText.setText(monitoring ? "MONITOR AKTIF" : "TES GAGAL");
        } else if (monitoring) {
            statusText.setText("MONITOR AKTIF");
            detailText.setText("Pemantauan berjalan di latar belakang.");
        }
        updateStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(PingMonitorService.ACTION_RESULT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(monitorReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(monitorReceiver, filter);
        }
        receiverRegistered = true;
        refreshMonitorState();
    }

    @Override
    protected void onPause() {
        if (receiverRegistered) {
            unregisterReceiver(monitorReceiver);
            receiverRegistered = false;
        }
        super.onPause();
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(18), dp(17), dp(18), dp(17));
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(9));
        background.setStroke(dp(1), Color.rgb(32, 43, 55));
        layout.setBackground(background);
        return layout;
    }

    private Button button(String label, boolean primary) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(primary ? Color.rgb(10, 23, 18) : Color.rgb(208, 219, 226));
        button.setBackground(roundRect(primary ? GREEN : Color.rgb(23, 33, 43), primary ? GREEN : Color.rgb(51, 65, 75)));
        button.setMinHeight(dp(48));
        button.setPadding(dp(12), 0, dp(12), 0);
        return button;
    }

    private GradientDrawable roundRect(int fill, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(6));
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private View space(int height) {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(1, dp(height)));
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
