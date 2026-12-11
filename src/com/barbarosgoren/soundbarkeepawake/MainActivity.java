package com.barbarosgoren.soundbarkeepawake;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.view.View;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;

/** The single settings screen; works with a D-pad on TV and touch on phones. */
public class MainActivity extends Activity {
    /** Ask for a rating only after the app has been installed this long and has played tones. */
    private static final long RATE_AFTER_MS = 3 * 24 * 60 * 60 * 1000L;
    private static final int[] PRESET_VIEWS = {R.id.preset_standard, R.id.preset_stubborn, R.id.preset_quick};

    private Prefs prefs;
    private Switch enable, pauseScreenOff;
    private TextView status, levelValue, periodValue, customValues, historyCount, historyEvery;
    private View customBox;
    private HistoryView history;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            updateStatus();
            handler.postDelayed(this, 2000);
        }
    };
    private AudioTrack testTrack;
    private boolean syncing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = new Prefs(this);

        enable = findViewById(R.id.enable);
        pauseScreenOff = findViewById(R.id.pause_screen_off);
        status = findViewById(R.id.status);
        levelValue = findViewById(R.id.level_value);
        periodValue = findViewById(R.id.period_value);
        customValues = findViewById(R.id.preset_custom_values);
        customBox = findViewById(R.id.custom_box);
        history = findViewById(R.id.history);
        historyCount = findViewById(R.id.history_count);
        historyEvery = findViewById(R.id.history_every);

        enable.setChecked(prefs.enabled());
        enable.setOnCheckedChangeListener((b, on) -> {
            if (syncing) return;
            prefs.setEnabled(on);
            if (on) KeepAliveService.start(this); else KeepAliveService.stop(this);
            updateStatus();
        });

        pauseScreenOff.setChecked(prefs.pauseScreenOff());
        pauseScreenOff.setOnCheckedChangeListener((b, on) -> {
            prefs.setPauseScreenOff(on);
            restartIfRunning();
        });

        for (int i = 0; i < PRESET_VIEWS.length; i++) {
            String id = Prefs.PRESETS[i];
            View card = findViewById(PRESET_VIEWS[i]);
            ((TextView) card.findViewWithTag("values")).setText(getString(R.string.preset_values,
                    Prefs.PRESET_LEVEL_DB[i], Prefs.PRESET_PERIOD_MIN[i]));
            card.setOnClickListener(v -> choosePreset(id));
        }
        findViewById(R.id.preset_custom).setOnClickListener(v -> choosePreset(Prefs.CUSTOM));

        findViewById(R.id.level_down).setOnClickListener(v -> stepLevel(-1));
        findViewById(R.id.level_up).setOnClickListener(v -> stepLevel(1));
        findViewById(R.id.period_down).setOnClickListener(v -> stepPeriod(-1));
        findViewById(R.id.period_up).setOnClickListener(v -> stepPeriod(1));
        findViewById(R.id.test).setOnClickListener(v -> playTest());
        findViewById(R.id.rate).setOnClickListener(v -> { openPlayListing(); hideRateCard(); });
        findViewById(R.id.rate_later).setOnClickListener(v -> hideRateCard());
        if (!fromPlay()) {
            // Sideloaded (GitHub) build: ask for support instead of a rating.
            ((TextView) findViewById(R.id.rate_title)).setText(R.string.support_title);
            ((TextView) findViewById(R.id.rate_hint)).setText(R.string.support_hint);
            ((TextView) findViewById(R.id.rate)).setText(R.string.support);
        }

        showValues();
        enable.requestFocus();

        if (!prefs.isTv() && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        if (prefs.enabled()) KeepAliveService.start(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(refresh);
        findViewById(R.id.rate_card).setVisibility(shouldAskRating() ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresh);
        Tone.release(testTrack);
        testTrack = null;
    }

    private static int indexOf(int[] arr, int v) {
        int best = 0;
        for (int i = 0; i < arr.length; i++) {
            if (Math.abs(arr[i] - v) < Math.abs(arr[best] - v)) best = i;
        }
        return best;
    }

    private void choosePreset(String id) {
        prefs.setPreset(id);
        showValues();
        restartIfRunning();
    }

    private void stepLevel(int d) {
        int i = indexOf(Prefs.LEVELS_DB, prefs.levelDb()) + d;
        i = Math.max(0, Math.min(Prefs.LEVELS_DB.length - 1, i));
        prefs.setLevelDb(Prefs.LEVELS_DB[i]);
        showValues();
        restartIfRunning();
    }

    private void stepPeriod(int d) {
        int i = indexOf(Prefs.PERIODS_MIN, prefs.periodS() / 60) + d;
        i = Math.max(0, Math.min(Prefs.PERIODS_MIN.length - 1, i));
        prefs.setPeriodS(Prefs.PERIODS_MIN[i] * 60);
        showValues();
        restartIfRunning();
    }

    private void restartIfRunning() {
        if (prefs.enabled()) KeepAliveService.start(this);
    }

    private void showValues() {
        String preset = prefs.preset();
        for (int i = 0; i < PRESET_VIEWS.length; i++) {
            findViewById(PRESET_VIEWS[i]).setSelected(Prefs.PRESETS[i].equals(preset));
        }
        boolean custom = Prefs.CUSTOM.equals(preset);
        findViewById(R.id.preset_custom).setSelected(custom);
        customBox.setVisibility(custom ? View.VISIBLE : View.GONE);
        customValues.setText(custom
                ? getString(R.string.preset_values, prefs.levelDb(), prefs.periodS() / 60)
                : getString(R.string.preset_custom_hint));
        levelValue.setText(getString(R.string.level_value, prefs.levelDb()));
        periodValue.setText(getString(R.string.min_short, prefs.periodS() / 60));
        updateStatus();
    }

    private void updateStatus() {
        // The notification's Turn off action changes the saved state behind our back.
        if (enable.isChecked() != prefs.enabled()) {
            syncing = true;
            enable.setChecked(prefs.enabled());
            syncing = false;
        }
        boolean ok = false;
        if (!prefs.enabled()) {
            status.setText(R.string.status_off);
        } else if (!KeepAliveService.isRunning()) {
            status.setText(R.string.status_starting);
        } else if (KeepAliveService.isPausedScreenOff()) {
            status.setText(R.string.status_paused);
        } else {
            ok = true;
            long last = prefs.lastBurst();
            if (last == 0) {
                status.setText(R.string.status_running_none);
            } else {
                long agoMin = (System.currentTimeMillis() - last) / 60000;
                long nextMin = Math.max(0, (last + prefs.periodS() * 1000L - System.currentTimeMillis()) / 60000);
                String ago = agoMin == 0 ? getString(R.string.just_now) : getString(R.string.min_ago, agoMin);
                status.setText(getString(R.string.status_running, ago, getString(R.string.min_short, nextMin + 1)));
            }
        }
        status.setTextColor(getColor(ok ? R.color.ok : R.color.muted));
        updateHistory();
    }

    private void updateHistory() {
        List<Long> h = prefs.history();
        int playedCount = 0, skippedCount = 0;
        for (long v : h) {
            if (v > 0) playedCount++; else skippedCount++;
        }
        String count = h.isEmpty() ? getString(R.string.history_none)
                : getResources().getQuantityString(R.plurals.history_tones, playedCount, playedCount);
        if (skippedCount > 0) count += getString(R.string.history_skipped, skippedCount);
        historyCount.setText(count);
        historyEvery.setText(getString(R.string.history_every, prefs.periodS() / 60));
        history.setData(h, System.currentTimeMillis());
    }

    private boolean shouldAskRating() {
        if (prefs.rateDone() || prefs.lastBurst() == 0) return false;
        try {
            long installed = getPackageManager().getPackageInfo(getPackageName(), 0).firstInstallTime;
            return System.currentTimeMillis() - installed >= RATE_AFTER_MS;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** True when Google Play installed the app (the paid build); false for sideloaded APKs. */
    private boolean fromPlay() {
        try {
            String installer = Build.VERSION.SDK_INT >= 30
                    ? getPackageManager().getInstallSourceInfo(getPackageName()).getInstallingPackageName()
                    : getPackageManager().getInstallerPackageName(getPackageName());
            return "com.android.vending".equals(installer);
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void hideRateCard() {
        prefs.setRateDone();
        findViewById(R.id.rate_card).setVisibility(View.GONE);
        enable.requestFocus();
    }

    private void openPlayListing() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + getPackageName())));
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=" + getPackageName())));
        }
    }

    private void playTest() {
        Tone.release(testTrack);
        testTrack = Tone.play(Tone.make(-20, 440, 1.0, 0.05));
        handler.postDelayed(() -> { Tone.release(testTrack); testTrack = null; }, 1300);
    }
}
