package com.fasdeq13.airtok.security;

import com.fasdeq13.airtok.core.Prefs;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;

public final class LockManager {

    private static volatile boolean unlocked = false;
    private static int startedActivities = 0;
    private static int savedVolume = -1;

    private LockManager() {}

    public static boolean isLockedOut() {
        return System.currentTimeMillis() < Prefs.getPinLockUntil();
    }

    public static long remainingLockMs() {
        long left = Prefs.getPinLockUntil() - System.currentTimeMillis();
        return Math.max(0L, left);
    }

    public static long recordFailure() {
        int fails = Prefs.getPinFailCount() + 1;
        Prefs.setPinFailCount(fails);
        long lockMs = 0L;
        if (fails == 3) lockMs = 30_000L;
        else if (fails == 4) lockMs = 60_000L;
        else if (fails == 5) lockMs = 5L * 60_000L;
        else if (fails == 6) lockMs = 15L * 60_000L;
        else if (fails >= 7) {
            int mult = Math.min(4, fails - 6);
            lockMs = mult * 30L * 60_000L;
        }
        if (lockMs > 0L) {
            Prefs.setPinLockUntil(System.currentTimeMillis() + lockMs);
        }
        return lockMs;
    }

    public static boolean isUnlocked() {
        if (!Prefs.isPinLockEnabled()) return true;
        if (isLockedOut()) return false;
        if (System.currentTimeMillis() < Prefs.getPinBypassUntil()) return true;
        return unlocked;
    }

    public static void unlock(Context ctx) {
        unlocked = true;
        Prefs.setPinFailCount(0);
        Prefs.setPinLockUntil(0L);
        restoreAudio(ctx);
    }

    public static void lock() {
        unlocked = false;
    }

    public static void muteAudio(Context ctx) {
        if (ctx == null) return;
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (savedVolume < 0) {
                savedVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            }
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
        } catch (Throwable ignored) {}
    }

    public static void restoreAudio(Context ctx) {
        if (ctx == null || savedVolume < 0) return;
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, savedVolume, 0);
            }
        } catch (Throwable ignored) {}
        savedVolume = -1;
    }

    public static void onStarted(Activity a) {
        if (a instanceof PinLockActivity) return;
        startedActivities++;
    }

    public static void onStopped(Activity a) {
        if (a instanceof PinLockActivity) return;
        startedActivities = Math.max(0, startedActivities - 1);
        if (startedActivities == 0) {
            lock();
        }
    }

    public static void checkAndPrompt(Activity a) {
        if (a == null || a instanceof PinLockActivity) return;
        if (Prefs.isPinLockEnabled() && !isUnlocked()) {
            muteAudio(a);
            Intent i = new Intent(a, PinLockActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            a.startActivity(i);
        }
    }
}
