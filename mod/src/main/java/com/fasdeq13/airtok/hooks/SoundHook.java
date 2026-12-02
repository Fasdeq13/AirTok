package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import com.ss.android.ugc.aweme.music.model.Music;

public final class SoundHook {

    private SoundHook() {}

    public static boolean available(Music music) {
        if (music == null) return false;
        return Prefs.isRestoreSound() || music.available();
    }

    public static int getMusicStatus(Music music) {
        if (music == null) return 0;
        return Prefs.isRestoreSound() ? 1 : music.getMusicStatus();
    }

    public static boolean isMuteShare(Music music) {
        if (music == null) return false;
        return !Prefs.isRestoreSound() && music.isMuteShare();
    }

    public static int getMuteType(Music music) {
        if (music == null) return 0;
        return Prefs.isRestoreSound() ? 0 : music.getMuteType();
    }
}
