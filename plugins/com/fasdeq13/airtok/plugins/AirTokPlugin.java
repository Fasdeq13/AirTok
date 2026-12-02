package com.fasdeq13.airtok.plugins;

import android.app.Activity;
import android.content.Context;

public abstract class AirTokPlugin {

    private PluginContext ctx;

    public final void attach(PluginContext context) {
        this.ctx = context;
    }

    protected final PluginContext airtok() {
        return ctx;
    }

    public void onStart(Context context) {}
    public void onActivityCreated(Activity activity) {}
    public void onActivityResumed(Activity activity) {}
    public void onActivityPaused(Activity activity) {}
    public int onColour(int colour) { return colour; }
    public String onRegion(String key, String value) { return value; }
    public void onStop() {}
}
