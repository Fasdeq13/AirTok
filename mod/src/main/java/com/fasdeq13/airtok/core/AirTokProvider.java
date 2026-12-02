package com.fasdeq13.airtok.core;

import com.fasdeq13.airtok.hooks.StreaksHook;
import com.fasdeq13.airtok.plugins.PluginManager;
import com.fasdeq13.airtok.security.LockManager;

import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

public final class AirTokProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        Context ctx = getContext();
        if (ctx != null) {
            Prefs.init(ctx);
            if (Prefs.isPinLockEnabled()) {
                LockManager.muteAudio(ctx);
            }
            try {
                SharedPreferences modSp = ctx.getSharedPreferences("airtok_settings_v1", Context.MODE_PRIVATE);
                if (!modSp.getBoolean("dark_init", false)) {
                    ctx.getSharedPreferences("sp_dark_mode", Context.MODE_PRIVATE)
                            .edit().putInt("dark_mode", 2).apply();
                    modSp.edit().putBoolean("dark_init", true).apply();
                }
            } catch (Throwable ignored) {}

            Context app = ctx.getApplicationContext();
            if (app instanceof Application) {
                ((Application) app).registerActivityLifecycleCallbacks(new SettingsInjector());
            }
            PluginManager.startAll(ctx);
            StreaksHook.sync();
        }
        return true;
    }

    @Override public Cursor query(Uri uri, String[] p, String s, String[] sa, String so) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String s, String[] sa) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String s, String[] sa) { return 0; }
}
