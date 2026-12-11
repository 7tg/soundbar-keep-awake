package com.barbarosgoren.soundbarkeepawake;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.List;

/** All persisted settings, with the limits the service enforces. */
public final class Prefs {
    public static final int[] LEVELS_DB = {-60, -55, -50, -45, -40, -35, -30};
    public static final int[] PERIODS_MIN = {2, 3, 4, 5, 6, 7, 8, 9};
    public static final int DEFAULT_LEVEL_DB = -50;
    public static final int DEFAULT_PERIOD_S = 300;
    public static final int FREQ_HZ = 50;
    public static final long HISTORY_MS = 60 * 60 * 1000L;

    /** Soundbar presets (level dB, period minutes). CUSTOM keeps the user's own values. */
    public static final String STANDARD = "standard", STUBBORN = "stubborn", QUICK = "quick", CUSTOM = "custom";
    public static final String[] PRESETS = {STANDARD, STUBBORN, QUICK};
    public static final int[] PRESET_LEVEL_DB = {-50, -35, -50};
    public static final int[] PRESET_PERIOD_MIN = {5, 3, 2};

    private final SharedPreferences sp;
    private final boolean tv;

    public Prefs(Context c) {
        sp = c.getSharedPreferences("config", Context.MODE_PRIVATE);
        tv = c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    public boolean isTv() { return tv; }

    public boolean enabled() { return sp.getBoolean("enabled", true); }
    public void setEnabled(boolean v) { sp.edit().putBoolean("enabled", v).apply(); }

    public int levelDb() { return Math.max(-90, Math.min(-20, sp.getInt("level_db", DEFAULT_LEVEL_DB))); }
    public void setLevelDb(int v) { sp.edit().putInt("level_db", v).apply(); }

    public int periodS() { return Math.max(30, sp.getInt("period_s", DEFAULT_PERIOD_S)); }
    public void setPeriodS(int v) { sp.edit().putInt("period_s", v).apply(); }

    /** Default: pause on TV (tone is pointless with the TV off), keep going on phones. */
    public boolean pauseScreenOff() { return sp.getBoolean("pause_screen_off", tv); }
    public void setPauseScreenOff(boolean v) { sp.edit().putBoolean("pause_screen_off", v).apply(); }

    public boolean rateDone() { return sp.getBoolean("rate_done", false); }
    public void setRateDone() { sp.edit().putBoolean("rate_done", true).apply(); }

    public long lastBurst() { return sp.getLong("last_burst", 0); }
    public void setLastBurst(long t) { sp.edit().putLong("last_burst", t).apply(); }

    /** The chosen preset; installs from before presets get the one matching their values. */
    public String preset() {
        String p = sp.getString("preset", null);
        if (p != null) return p;
        for (int i = 0; i < PRESETS.length; i++) {
            if (PRESET_LEVEL_DB[i] == levelDb() && PRESET_PERIOD_MIN[i] * 60 == periodS()) return PRESETS[i];
        }
        return CUSTOM;
    }

    public void setPreset(String id) {
        SharedPreferences.Editor e = sp.edit().putString("preset", id);
        for (int i = 0; i < PRESETS.length; i++) {
            if (PRESETS[i].equals(id)) {
                e.putInt("level_db", PRESET_LEVEL_DB[i]).putInt("period_s", PRESET_PERIOD_MIN[i] * 60);
            }
        }
        e.apply();
    }

    /** Tone times of the last hour: positive = tone played, negative = skipped (other audio). */
    public List<Long> history() {
        long cutoff = System.currentTimeMillis() - HISTORY_MS;
        List<Long> out = new ArrayList<>();
        for (String s : sp.getString("history", "").split(",")) {
            if (s.isEmpty()) continue;
            long v = Long.parseLong(s);
            if (Math.abs(v) >= cutoff) out.add(v);
        }
        return out;
    }

    public void addHistory(long t, boolean played) {
        StringBuilder sb = new StringBuilder();
        for (long v : history()) sb.append(v).append(',');
        sb.append(played ? t : -t);
        sp.edit().putString("history", sb.toString()).apply();
    }
}
