package com.fasdeq13.airtok.core;

import com.fasdeq13.airtok.hooks.FontsHook;
import com.fasdeq13.airtok.hooks.GhostHook;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;

public final class Prefs {
    private static final String PREFS_NAME = "airtok_settings_v1";

    public static final int DEFAULT_ACCENT = 0xFFB88BFF;

    public static final String KEY_SPOOF_REGION = "spoof_region";
    public static final String KEY_REGION_ISO = "region_iso";
    public static final String KEY_HIDE_LIVE = "hide_live";
    public static final String KEY_HIDE_PHOTO = "hide_photo";
    public static final String KEY_BEAT_VIBRATION = "beat_vibration";
    public static final String KEY_SHOW_VIDEO_DATE = "show_video_date";
    public static final String KEY_RESTORE_SOUND = "restore_sound";
    public static final String KEY_NO_REPEATS = "no_repeats";
    public static final String KEY_NO_WATERMARK = "no_watermark";
    public static final String KEY_SPONSOR_BLOCK = "sponsor_block";
    public static final String KEY_AUTO_STREAK = "auto_streak";
    public static final String KEY_STREAK_MINUTE = "streak_minute";
    public static final String KEY_STREAK_STICKER = "streak_sticker";
    public static final String KEY_KEEP_DELETED = "keep_deleted";
    public static final String KEY_HIDE_AI_BTN = "hide_ai_btn";

    public static final String KEY_ACCENT_COLOR = "accent_color";
    public static final String KEY_SYSTEM_ACCENT = "system_accent";
    public static final String KEY_AVATAR_SHAPE = "avatar_shape";
    public static final String KEY_AVATAR_SPIN = "avatar_spin";
    public static final String KEY_WAVE_SEEKBAR = "wave_seekbar";
    public static final String KEY_LIQUID_GLASS = "liquid_glass";
    public static final String KEY_LG_TABBAR = "lg_tabbar";
    public static final String KEY_LG_CARDS = "lg_cards";
    public static final String KEY_LG_BUTTONS = "lg_buttons";
    public static final String KEY_FONT_MODE = "font_mode";
    public static final String KEY_FONT_VALUE = "font_value";

    public static final String KEY_PIN_ENABLED = "pin_enabled";
    public static final String KEY_PIN_CODE = "pin_code";
    public static final String KEY_BIOMETRIC = "biometric_enabled";
    public static final String KEY_PIN_FAIL_COUNT = "pin_fail_count";
    public static final String KEY_PIN_LOCK_UNTIL = "pin_lock_until";
    public static final String KEY_PIN_BYPASS_MINS = "pin_bypass_mins";
    public static final String KEY_PIN_BYPASS_UNTIL = "pin_bypass_until";

    public static final String KEY_GHOST = "ghost_enabled";
    public static final String KEY_GHOST_ONLINE = "ghost_online";
    public static final String KEY_GHOST_READ = "ghost_read";
    public static final String KEY_GHOST_TYPING = "ghost_typing";
    public static final String KEY_GHOST_STORIES = "ghost_stories";
    public static final String KEY_GHOST_PROFILES = "ghost_profiles";
    public static final String KEY_GHOST_RECALLED = "ghost_recalled";

    public static final String KEY_NOTIFY_RECS = "notify_recs";
    public static final String KEY_NOTIFY_LIKES = "notify_likes";
    public static final String KEY_NOTIFY_COMMENTS = "notify_comments";
    public static final String KEY_NOTIFY_FOLLOWS = "notify_follows";
    public static final String KEY_NOTIFY_LIVE = "notify_live";
    public static final String KEY_NOTIFY_SYSTEM = "notify_system";
    public static final String KEY_NOTIFY_DM = "notify_dm";

    private static volatile Context appContext;

    private Prefs() {}

    public static void init(Context ctx) {
        if (ctx != null) {
            appContext = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        }
    }

    public static Context context() {
        if (appContext != null) return appContext;
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Application app = (Application) at.getMethod("currentApplication").invoke(null);
            if (app != null) {
                appContext = app;
                return app;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static SharedPreferences sp() {
        Context c = context();
        if (c == null) return null;
        return c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isRegionSpoofEnabled() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_SPOOF_REGION, true);
    }

    public static void setRegionSpoofEnabled(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_SPOOF_REGION, v).apply();
    }

    public static String getRegionIso() {
        SharedPreferences p = sp();
        return p == null ? "kz" : p.getString(KEY_REGION_ISO, "kz");
    }

    public static void setRegionIso(String iso) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putString(KEY_REGION_ISO, iso).apply();
    }

    public static boolean isHideLive() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_HIDE_LIVE, false);
    }

    public static void setHideLive(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_HIDE_LIVE, v).apply();
    }

    public static boolean isHidePhoto() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_HIDE_PHOTO, false);
    }

    public static void setHidePhoto(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_HIDE_PHOTO, v).apply();
    }

    public static boolean isBeatVibration() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_BEAT_VIBRATION, false);
    }

    public static void setBeatVibration(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_BEAT_VIBRATION, v).apply();
    }

    public static boolean isShowVideoDate() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_SHOW_VIDEO_DATE, true);
    }

    public static void setShowVideoDate(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_SHOW_VIDEO_DATE, v).apply();
    }

    public static boolean isSystemAccent() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_SYSTEM_ACCENT, false);
    }

    public static void setSystemAccent(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_SYSTEM_ACCENT, v).apply();
    }

    public static int getAccentColor() {
        if (isSystemAccent() && Build.VERSION.SDK_INT >= 31) {
            Context c = context();
            if (c != null) {
                try {
                    int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                    int res = (night == Configuration.UI_MODE_NIGHT_YES)
                            ? android.R.color.system_accent1_200
                            : android.R.color.system_accent1_600;
                    return c.getColor(res) | 0xFF000000;
                } catch (Throwable ignored) {}
            }
        }
        SharedPreferences p = sp();
        return p == null ? DEFAULT_ACCENT : p.getInt(KEY_ACCENT_COLOR, DEFAULT_ACCENT);
    }

    public static void setAccentColor(int color) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putInt(KEY_ACCENT_COLOR, color | 0xFF000000).apply();
    }

    public static boolean isWaveSeekbar() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_WAVE_SEEKBAR, true);
    }

    public static void setWaveSeekbar(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_WAVE_SEEKBAR, v).apply();
    }

    public static boolean isLiquidGlass() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_LIQUID_GLASS, false);
    }

    public static void setLiquidGlass(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_LIQUID_GLASS, v).apply();
    }

    public static boolean isLiquidGlassTabBar() {
        if (!isLiquidGlass()) return false;
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_LG_TABBAR, true);
    }

    public static void setLiquidGlassTabBar(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_LG_TABBAR, v).apply();
    }

    public static boolean isLiquidGlassCards() {
        if (!isLiquidGlass()) return false;
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_LG_CARDS, true);
    }

    public static void setLiquidGlassCards(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_LG_CARDS, v).apply();
    }

    public static boolean isLiquidGlassButtons() {
        if (!isLiquidGlass()) return false;
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_LG_BUTTONS, true);
    }

    public static void setLiquidGlassButtons(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_LG_BUTTONS, v).apply();
    }

    public static String getFontMode() {
        SharedPreferences p = sp();
        return p == null ? "default" : p.getString(KEY_FONT_MODE, "default");
    }

    public static String getFontValue() {
        SharedPreferences p = sp();
        return p == null ? "" : p.getString(KEY_FONT_VALUE, "");
    }

    public static void setFont(String mode, String value) {
        SharedPreferences p = sp();
        if (p != null) {
            p.edit()
                    .putString(KEY_FONT_MODE, mode)
                    .putString(KEY_FONT_VALUE, value == null ? "" : value)
                    .apply();
        }
        FontsHook.invalidate();
    }

    public static boolean isRestoreSound() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_RESTORE_SOUND, true);
    }

    public static void setRestoreSound(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_RESTORE_SOUND, v).apply();
    }

    public static boolean isNoRepeats() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NO_REPEATS, true);
    }

    public static void setNoRepeats(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NO_REPEATS, v).apply();
    }

    public static boolean isNoWatermark() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NO_WATERMARK, true);
    }

    public static void setNoWatermark(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NO_WATERMARK, v).apply();
    }

    public static boolean isSponsorBlock() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_SPONSOR_BLOCK, true);
    }

    public static void setSponsorBlock(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_SPONSOR_BLOCK, v).apply();
    }

    public static boolean isAutoStreak() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_AUTO_STREAK, false);
    }

    public static void setAutoStreak(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_AUTO_STREAK, v).apply();
    }

    public static int getStreakMinute() {
        SharedPreferences p = sp();
        return p == null ? 720 : p.getInt(KEY_STREAK_MINUTE, 720);
    }

    public static void setStreakMinute(int min) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putInt(KEY_STREAK_MINUTE, Math.max(0, Math.min(1439, min))).apply();
    }

    public static String getStreakSticker() {
        SharedPreferences p = sp();
        return p == null ? "" : p.getString(KEY_STREAK_STICKER, "");
    }

    public static void setStreakSticker(String sticker) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putString(KEY_STREAK_STICKER, sticker == null ? "" : sticker).apply();
    }

    public static boolean isKeepDeleted() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_KEEP_DELETED, false);
    }

    public static void setKeepDeleted(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_KEEP_DELETED, v).apply();
    }

    public static boolean isPinLockEnabled() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_PIN_ENABLED, false) && getPinCode().length() == 4;
    }

    public static void setPinLockEnabled(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_PIN_ENABLED, v).apply();
    }

    public static String getPinCode() {
        SharedPreferences p = sp();
        return p == null ? "" : p.getString(KEY_PIN_CODE, "");
    }

    public static void setPinCode(String code) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putString(KEY_PIN_CODE, code == null ? "" : code).apply();
    }

    public static boolean isBiometricEnabled() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_BIOMETRIC, false);
    }

    public static void setBiometricEnabled(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_BIOMETRIC, v).apply();
    }

    public static boolean isHideAiButton() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_HIDE_AI_BTN, false);
    }

    public static void setHideAiButton(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_HIDE_AI_BTN, v).apply();
    }

    public static int getPinFailCount() {
        SharedPreferences p = sp();
        return p == null ? 0 : p.getInt(KEY_PIN_FAIL_COUNT, 0);
    }

    public static void setPinFailCount(int n) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putInt(KEY_PIN_FAIL_COUNT, Math.max(0, n)).apply();
    }

    public static long getPinLockUntil() {
        SharedPreferences p = sp();
        return p == null ? 0L : p.getLong(KEY_PIN_LOCK_UNTIL, 0L);
    }

    public static void setPinLockUntil(long ms) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putLong(KEY_PIN_LOCK_UNTIL, Math.max(0L, ms)).apply();
    }

    public static int getPinBypassMins() {
        SharedPreferences p = sp();
        return p == null ? 0 : p.getInt(KEY_PIN_BYPASS_MINS, 0);
    }

    public static void setPinBypassMins(int mins) {
        SharedPreferences p = sp();
        if (p != null) {
            long until = mins > 0 ? (System.currentTimeMillis() + mins * 60_000L) : 0L;
            p.edit().putInt(KEY_PIN_BYPASS_MINS, mins).putLong(KEY_PIN_BYPASS_UNTIL, until).apply();
        }
    }

    public static long getPinBypassUntil() {
        SharedPreferences p = sp();
        return p == null ? 0L : p.getLong(KEY_PIN_BYPASS_UNTIL, 0L);
    }

    public static String restartSignature() {
        return getRegionIso() + "|" + isRegionSpoofEnabled() + "|" + getFontMode() + "|" + getFontValue()
                + "|" + isGhostEnabled() + "|" + isGhostOnline() + "|" + isGhostRead()
                + "|" + isGhostTyping() + "|" + isGhostStories() + "|" + isGhostProfiles()
                + "|" + isNoWatermark() + "|" + isNoRepeats() + "|" + isRestoreSound()
                + "|" + isLiquidGlass() + "|" + isLiquidGlassTabBar() + "|" + isLiquidGlassCards()
                + "|" + isLiquidGlassButtons() + "|" + getAccentColor() + "|" + isSystemAccent();
    }

    public static void resetAll() {
        SharedPreferences p = sp();
        if (p != null) {
            p.edit().clear().putBoolean("dark_init", true).apply();
        }
        FontsHook.invalidate();
    }

    public static int getAvatarShape() {
        SharedPreferences p = sp();
        return p == null ? 0 : p.getInt(KEY_AVATAR_SHAPE, 0);
    }

    public static void setAvatarShape(int shape) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putInt(KEY_AVATAR_SHAPE, shape).apply();
    }

    public static boolean isAvatarSpin() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_AVATAR_SPIN, false);
    }

    public static void setAvatarSpin(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_AVATAR_SPIN, v).apply();
    }

    public static boolean isGhostEnabled() {
        SharedPreferences p = sp();
        return p != null && p.getBoolean(KEY_GHOST, false);
    }

    public static void setGhostEnabled(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_GHOST, v).apply();
        if (v) GhostHook.apply();
    }

    public static boolean isGhostOnline() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_GHOST_ONLINE, true);
    }

    public static void setGhostOnline(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_GHOST_ONLINE, v).apply();
    }

    public static boolean isGhostRead() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_GHOST_READ, true);
    }

    public static void setGhostRead(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_GHOST_READ, v).apply();
    }

    public static boolean isGhostTyping() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_GHOST_TYPING, true);
    }

    public static void setGhostTyping(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_GHOST_TYPING, v).apply();
    }

    public static boolean isGhostStories() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_GHOST_STORIES, true);
    }

    public static void setGhostStories(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_GHOST_STORIES, v).apply();
    }

    public static boolean isGhostProfiles() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_GHOST_PROFILES, true);
    }

    public static void setGhostProfiles(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_GHOST_PROFILES, v).apply();
    }

    public static boolean isGhostRecalled() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_GHOST_RECALLED, true);
    }

    public static void setGhostRecalled(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_GHOST_RECALLED, v).apply();
    }

    public static boolean isNotifyRecs() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NOTIFY_RECS, true);
    }

    public static void setNotifyRecs(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NOTIFY_RECS, v).apply();
    }

    public static boolean isNotifyLikes() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NOTIFY_LIKES, true);
    }

    public static void setNotifyLikes(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NOTIFY_LIKES, v).apply();
    }

    public static boolean isNotifyComments() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NOTIFY_COMMENTS, true);
    }

    public static void setNotifyComments(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NOTIFY_COMMENTS, v).apply();
    }

    public static boolean isNotifyFollows() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NOTIFY_FOLLOWS, true);
    }

    public static void setNotifyFollows(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NOTIFY_FOLLOWS, v).apply();
    }

    public static boolean isNotifyLive() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NOTIFY_LIVE, true);
    }

    public static void setNotifyLive(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NOTIFY_LIVE, v).apply();
    }

    public static boolean isNotifySystem() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NOTIFY_SYSTEM, true);
    }

    public static void setNotifySystem(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NOTIFY_SYSTEM, v).apply();
    }

    public static boolean isNotifyDm() {
        SharedPreferences p = sp();
        return p == null || p.getBoolean(KEY_NOTIFY_DM, true);
    }

    public static void setNotifyDm(boolean v) {
        SharedPreferences p = sp();
        if (p != null) p.edit().putBoolean(KEY_NOTIFY_DM, v).apply();
    }
}
