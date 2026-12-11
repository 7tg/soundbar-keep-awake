package com.barbarosgoren.soundbarkeepawake;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Builds and plays a faded sine burst on the media stream without taking audio focus. */
public final class Tone {
    public static final int SAMPLE_RATE = 48000;

    private Tone() { }

    public static short[] make(int db, int freqHz, double seconds, double fadeS) {
        int frames = (int) (SAMPLE_RATE * seconds);
        int fade = Math.max(1, (int) (SAMPLE_RATE * fadeS));
        double amp = 32767.0 * Math.pow(10.0, db / 20.0);
        short[] buf = new short[frames * 2];
        for (int i = 0; i < frames; i++) {
            double g = Math.min(1.0, Math.min(i / (double) fade, (frames - 1 - i) / (double) fade));
            short v = (short) Math.round(amp * g * Math.sin(2 * Math.PI * freqHz * i / SAMPLE_RATE));
            buf[2 * i] = v;
            buf[2 * i + 1] = v;
        }
        return buf;
    }

    /** Returns a playing track; the caller must stop() and release() it after the burst. */
    public static AudioTrack play(short[] pcm) {
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.length * 2)
                .build();
        t.write(pcm, 0, pcm.length);
        t.play();
        return t;
    }

    public static void release(AudioTrack t) {
        if (t == null) return;
        try { t.stop(); } catch (Exception ignored) { }
        t.release();
    }
}
