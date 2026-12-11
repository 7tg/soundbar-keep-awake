package com.barbarosgoren.soundbarkeepawake;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

/**
 * Foreground service that plays a short, near-silent low-frequency tone every few
 * minutes so a soundbar with an auto-standby timer stays on. It skips a burst when
 * other audio is playing, takes no audio focus, and (optionally) pauses while the
 * screen is off.
 */
public class KeepAliveService extends Service {
    private static final String TAG = "SoundbarKeepAwake";
    private static final String CHANNEL = "keepawake";
    public static final String ACTION_STOP = "com.barbarosgoren.soundbarkeepawake.STOP";
    private static final double BURST_S = 3.0;
    private static final double FADE_S = 0.2;

    private static volatile boolean running;
    private static volatile boolean pausedScreenOff;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AudioManager audioManager;
    private PowerManager powerManager;
    private Prefs prefs;
    private short[] tone;
    private int levelDb, periodS;
    private AudioTrack track;

    public static boolean isRunning() { return running; }
    public static boolean isPausedScreenOff() { return pausedScreenOff; }

    public static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, KeepAliveService.class));
        } catch (Exception e) {
            Log.w(TAG, "cannot start service", e);
        }
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, KeepAliveService.class));
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            burst();
            handler.postDelayed(this, periodS * 1000L);
        }
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!prefs.pauseScreenOff()) return;
            handler.removeCallbacks(tick);
            if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                pausedScreenOff = false;
                handler.postDelayed(tick, 5000);
            } else {
                pausedScreenOff = true;
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        audioManager = getSystemService(AudioManager.class);
        powerManager = getSystemService(PowerManager.class);
        prefs = new Prefs(this);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                getString(R.string.notif_channel), NotificationManager.IMPORTANCE_MIN));
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenReceiver, f);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(1, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);

        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            prefs.setEnabled(false);
            stopSelf();
            return START_NOT_STICKY;
        }

        levelDb = prefs.levelDb();
        periodS = prefs.periodS();
        tone = Tone.make(levelDb, Prefs.FREQ_HZ, BURST_S, FADE_S);
        running = true;
        pausedScreenOff = prefs.pauseScreenOff() && !powerManager.isInteractive();
        Log.i(TAG, "running: level_db=" + levelDb + " period_s=" + periodS);

        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 2000);
        return START_STICKY;
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(this, KeepAliveService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, CHANNEL)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notif_text))
                .setSmallIcon(R.drawable.ic_stat)
                .setContentIntent(openPi)
                .addAction(new Notification.Action.Builder(null,
                        getString(R.string.notif_action_off), stopPi).build())
                .setOngoing(true)
                .build();
    }

    private void burst() {
        if (prefs.pauseScreenOff() && !powerManager.isInteractive()) {
            pausedScreenOff = true;
            return;
        }
        pausedScreenOff = false;
        if (audioManager.isMusicActive()) {
            Log.i(TAG, "skip: other audio active");
            long now = System.currentTimeMillis();
            prefs.setLastBurst(now);
            prefs.addHistory(now, false);
            return;
        }
        releaseTrack();
        try {
            track = Tone.play(tone);
            long now = System.currentTimeMillis();
            prefs.setLastBurst(now);
            prefs.addHistory(now, true);
            Log.i(TAG, "burst: " + levelDb + " dBFS");
            handler.postDelayed(this::releaseTrack, (long) (BURST_S * 1000) + 500);
        } catch (Exception ex) {
            Log.w(TAG, "burst failed", ex);
            releaseTrack();
        }
    }

    private void releaseTrack() {
        Tone.release(track);
        track = null;
    }

    @Override
    public void onDestroy() {
        running = false;
        pausedScreenOff = false;
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(screenReceiver);
        releaseTrack();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
