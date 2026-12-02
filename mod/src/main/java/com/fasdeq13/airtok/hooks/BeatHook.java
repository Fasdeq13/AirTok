package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.security.LockManager;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import java.nio.ByteBuffer;

public final class BeatHook {

    private static volatile Vibrator vibrator;
    private static float lowPass = 0f;
    private static float avgBass = 0.03f;
    private static float avgEnergy = 0.045f;
    private static long lastAudioMs = 0L;
    private static long lastBeatMs = 0L;

    private BeatHook() {}

    public static void stop() {
        lowPass = 0f;
        avgBass = 0.03f;
        avgEnergy = 0.045f;
        try {
            if (vibrator != null) vibrator.cancel();
        } catch (Throwable ignored) {}
    }

    private static void analyzePcm16(AudioTrack track, byte[] data, int offset, int len) {
        if (data == null || offset < 0 || len < 4 || offset + len > data.length) return;
        if (track.getAudioFormat() != AudioFormat.ENCODING_PCM_16BIT) return;
        int channels = Math.max(1, track.getChannelCount());
        int frameBytes = channels * 2;
        int frames = len / frameBytes;
        if (frames <= 0) return;

        int stride = Math.max(1, frames / 256);
        int byteStep = stride * frameBytes;
        float lpAlpha = Math.min(0.45f, 0.06f * stride);
        float lp = lowPass;

        double sumSq = 0.0;
        double bassSq = 0.0;
        int count = 0;

        for (int pos = offset; pos + 1 < offset + len; pos += byteStep) {
            short s = (short) ((data[pos] & 0xFF) | (data[pos + 1] << 8));
            float x = s / 32768.0f;
            lp += lpAlpha * (x - lp);
            sumSq += x * x;
            bassSq += lp * lp;
            count++;
        }
        lowPass = lp;
        if (count > 0) {
            processBeat((float) Math.sqrt(sumSq / count), (float) Math.sqrt(bassSq / count));
        }
    }

    private static void analyzeShorts(AudioTrack track, short[] data, int offset, int len) {
        if (data == null || offset < 0 || len < 2 || offset + len > data.length) return;
        int channels = Math.max(1, track.getChannelCount());
        int frames = len / channels;
        if (frames <= 0) return;

        int stride = Math.max(1, frames / 256);
        int step = stride * channels;
        float lpAlpha = Math.min(0.45f, 0.06f * stride);
        float lp = lowPass;

        double sumSq = 0.0;
        double bassSq = 0.0;
        int count = 0;

        for (int i = offset; i < offset + len; i += step) {
            float x = data[i] / 32768.0f;
            lp += lpAlpha * (x - lp);
            sumSq += x * x;
            bassSq += lp * lp;
            count++;
        }
        lowPass = lp;
        if (count > 0) {
            processBeat((float) Math.sqrt(sumSq / count), (float) Math.sqrt(bassSq / count));
        }
    }

    private static void analyzeFloats(AudioTrack track, float[] data, int offset, int len) {
        if (data == null || offset < 0 || len < 2 || offset + len > data.length) return;
        int channels = Math.max(1, track.getChannelCount());
        int frames = len / channels;
        if (frames <= 0) return;

        int stride = Math.max(1, frames / 256);
        int step = stride * channels;
        float lpAlpha = Math.min(0.45f, 0.06f * stride);
        float lp = lowPass;

        double sumSq = 0.0;
        double bassSq = 0.0;
        int count = 0;

        for (int i = offset; i < offset + len; i += step) {
            float x = Math.max(-1f, Math.min(1f, data[i]));
            lp += lpAlpha * (x - lp);
            sumSq += x * x;
            bassSq += lp * lp;
            count++;
        }
        lowPass = lp;
        if (count > 0) {
            processBeat((float) Math.sqrt(sumSq / count), (float) Math.sqrt(bassSq / count));
        }
    }

    private static synchronized void processBeat(float rms, float bass) {
        long now = System.currentTimeMillis();
        if (now - lastAudioMs > 450L) {
            lowPass = 0f;
            avgBass = Math.max(0.02f, bass);
            avgEnergy = Math.max(0.03f, rms);
        }
        lastAudioMs = now;

        avgBass = avgBass * 0.86f + bass * 0.14f;
        avgEnergy = avgEnergy * 0.88f + rms * 0.12f;

        if (bass > 0.045f && bass > avgBass * 1.28f && (now - lastBeatMs) >= 135L) {
            lastBeatMs = now;
            float ratio = bass / Math.max(0.01f, avgBass);
            int amp = Math.min(255, Math.max(170, Math.round(140f + (ratio - 1.2f) * 180f)));
            pulse(amp);
        }
    }

    private static void pulse(int amplitude) {
        try {
            Vibrator v = vibrator;
            if (v == null) {
                Context ctx = Prefs.context();
                if (ctx == null) return;
                v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
                vibrator = v;
            }
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(28L, amplitude));
            } else {
                v.vibrate(28L);
            }
        } catch (Throwable ignored) {}
    }

    public static int write(AudioTrack t, byte[] audioData, int offsetInBytes, int sizeInBytes) {
        int written = t.write(audioData, offsetInBytes, sizeInBytes);
        if (written > 0 && Prefs.isBeatVibration() && LockManager.isUnlocked()) {
            analyzePcm16(t, audioData, offsetInBytes, written);
        }
        return written;
    }

    public static int write(AudioTrack t, byte[] audioData, int offsetInBytes, int sizeInBytes, int writeMode) {
        int written = Build.VERSION.SDK_INT >= 23
                ? t.write(audioData, offsetInBytes, sizeInBytes, writeMode)
                : t.write(audioData, offsetInBytes, sizeInBytes);
        if (written > 0 && Prefs.isBeatVibration() && LockManager.isUnlocked()) {
            analyzePcm16(t, audioData, offsetInBytes, written);
        }
        return written;
    }

    public static int write(AudioTrack t, short[] audioData, int offsetInShorts, int sizeInShorts) {
        int written = t.write(audioData, offsetInShorts, sizeInShorts);
        if (written > 0 && Prefs.isBeatVibration() && LockManager.isUnlocked()) {
            analyzeShorts(t, audioData, offsetInShorts, written);
        }
        return written;
    }

    public static int write(AudioTrack t, short[] audioData, int offsetInShorts, int sizeInShorts, int writeMode) {
        int written = Build.VERSION.SDK_INT >= 23
                ? t.write(audioData, offsetInShorts, sizeInShorts, writeMode)
                : t.write(audioData, offsetInShorts, sizeInShorts);
        if (written > 0 && Prefs.isBeatVibration() && LockManager.isUnlocked()) {
            analyzeShorts(t, audioData, offsetInShorts, written);
        }
        return written;
    }

    public static int write(AudioTrack t, float[] audioData, int offsetInFloats, int sizeInFloats, int writeMode) {
        int written = t.write(audioData, offsetInFloats, sizeInFloats, writeMode);
        if (written > 0 && Prefs.isBeatVibration() && LockManager.isUnlocked()) {
            analyzeFloats(t, audioData, offsetInFloats, written);
        }
        return written;
    }

    public static int write(AudioTrack t, ByteBuffer audioData, int sizeInBytes, int writeMode) {
        int pos = audioData != null ? audioData.position() : 0;
        int written = t.write(audioData, sizeInBytes, writeMode);
        if (written > 0 && Prefs.isBeatVibration() && LockManager.isUnlocked() && audioData != null && audioData.hasArray()) {
            analyzePcm16(t, audioData.array(), audioData.arrayOffset() + pos, written);
        }
        return written;
    }

    public static int write(AudioTrack t, ByteBuffer audioData, int sizeInBytes, int writeMode, long timestamp) {
        int pos = audioData != null ? audioData.position() : 0;
        int written = Build.VERSION.SDK_INT >= 23
                ? t.write(audioData, sizeInBytes, writeMode, timestamp)
                : t.write(audioData, sizeInBytes, writeMode);
        if (written > 0 && Prefs.isBeatVibration() && LockManager.isUnlocked() && audioData != null && audioData.hasArray()) {
            analyzePcm16(t, audioData.array(), audioData.arrayOffset() + pos, written);
        }
        return written;
    }
}
