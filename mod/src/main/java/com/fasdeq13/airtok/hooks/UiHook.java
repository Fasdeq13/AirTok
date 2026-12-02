package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.widget.AbsSeekBar;
import android.widget.ProgressBar;
import android.widget.SeekBar;

import com.fasdeq13.airtok.ui.WaveProgressDrawable;

public final class UiHook {

    private UiHook() {}

    public static void setProgressDrawable(ProgressBar pb, Drawable d) {
        if (pb == null) return;
        if (pb instanceof SeekBar && Prefs.isWaveSeekbar()) {
            float density = pb.getResources().getDisplayMetrics().density;
            pb.setProgressDrawable(new WaveProgressDrawable(density));
            ((AbsSeekBar) pb).setThumb(new ColorDrawable(Color.TRANSPARENT));
            return;
        }
        pb.setProgressDrawable(d);
    }

    public static void setThumb(AbsSeekBar sb, Drawable thumb) {
        if (sb == null) return;
        if (Prefs.isWaveSeekbar()) {
            sb.setThumb(new ColorDrawable(Color.TRANSPARENT));
            return;
        }
        sb.setThumb(thumb);
    }
}
