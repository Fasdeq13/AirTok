package com.fasdeq13.airtok.plugins;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

public interface PluginContext {
    Context context();
    String id();
    File folder();
    SharedPreferences prefs();
    void log(String message);
}
