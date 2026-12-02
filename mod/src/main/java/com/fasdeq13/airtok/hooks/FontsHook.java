package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.io.File;

public final class FontsHook {

    private static volatile Typeface cachedBase;
    private static volatile boolean loaded = false;

    private FontsHook() {}

    public static void invalidate() {
        cachedBase = null;
        loaded = false;
    }

    public static Typeface customBase() {
        if (loaded) return cachedBase;
        String mode = Prefs.getFontMode();
        String val = Prefs.getFontValue();
        Typeface tf = null;
        try {
            if ("custom".equals(mode) && val != null && !val.isEmpty()) {
                File f = new File(val);
                if (f.isFile()) {
                    tf = Typeface.createFromFile(f);
                }
            } else if ("system".equals(mode) && val != null && !val.isEmpty()) {
                if (val.startsWith("/")) {
                    File f = new File(val);
                    if (f.isFile()) tf = Typeface.createFromFile(f);
                } else {
                    tf = Typeface.create(val, Typeface.NORMAL);
                }
            }
        } catch (Throwable ignored) {}
        cachedBase = tf;
        loaded = true;
        return tf;
    }

    public static void setTypeface(TextView tv, Typeface tf) {
        if (tv == null) return;
        Typeface custom = customBase();
        if (custom != null) {
            int style = tf != null ? tf.getStyle() : Typeface.NORMAL;
            tv.setTypeface(Typeface.create(custom, style));
        } else {
            tv.setTypeface(tf);
        }
    }

    public static void setTypeface(TextView tv, Typeface tf, int style) {
        if (tv == null) return;
        Typeface custom = customBase();
        if (custom != null) {
            tv.setTypeface(custom, style);
        } else {
            tv.setTypeface(tf, style);
        }
    }

    public static Typeface setPaintTypeface(Paint paint, Typeface tf) {
        if (paint == null) return tf;
        Typeface custom = customBase();
        if (custom != null) {
            int style = tf != null ? tf.getStyle() : Typeface.NORMAL;
            return paint.setTypeface(Typeface.create(custom, style));
        }
        return paint.setTypeface(tf);
    }

    public static void applyToViewTree(View v) {
        Typeface custom = customBase();
        if (custom == null || v == null) return;
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            Typeface cur = tv.getTypeface();
            int style = cur != null ? cur.getStyle() : Typeface.NORMAL;
            tv.setTypeface(custom, style);
        } else if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyToViewTree(vg.getChildAt(i));
            }
        }
    }
}
