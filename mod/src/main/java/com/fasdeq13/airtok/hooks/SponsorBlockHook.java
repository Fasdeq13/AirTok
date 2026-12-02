package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.fasdeq13.airtok.ui.M3Theme;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SponsorBlockHook {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, long[][]> SEGMENTS = Collections.synchronizedMap(
            new LinkedHashMap<String, long[][]>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, long[][]> eldest) {
                    return size() > 300;
                }
            });

    private static volatile String activeAid = "";
    private static volatile long activeDurationMs = 0L;

    private SponsorBlockHook() {}

    public static void setActive(String aid, long durationMs) {
        activeAid = aid == null ? "" : aid;
        activeDurationMs = Math.max(0L, durationMs);
    }

    public static void putSegments(String aid, long[][] parts) {
        if (aid != null && parts != null) {
            SEGMENTS.put(aid, parts);
        }
    }

    public static long[][] currentSegments() {
        if (!Prefs.isSponsorBlock() || activeAid.isEmpty()) return null;
        return SEGMENTS.get(activeAid);
    }

    public static long currentDurationMs() {
        return activeDurationMs;
    }

    public static void showSkippedPill(Activity activity, SeekBar seekBar, int backProgress) {
        if (activity == null || activity.isFinishing()) return;
        MAIN.post(() -> {
            try {
                ViewGroup content = activity.findViewById(android.R.id.content);
                if (content == null) return;
                String tag = "airtok_sb_pill";
                if (content.findViewWithTag(tag) != null) return;

                M3Theme theme = M3Theme.of(activity);
                LinearLayout pill = new LinearLayout(activity);
                pill.setTag(tag);
                pill.setOrientation(LinearLayout.HORIZONTAL);
                pill.setGravity(Gravity.CENTER_VERTICAL);
                pill.setBackground(M3Theme.rounded(theme.surfaceContainerHigh, M3Theme.dp(activity, 20)));
                pill.setPadding(M3Theme.dp(activity, 16), M3Theme.dp(activity, 10),
                        M3Theme.dp(activity, 16), M3Theme.dp(activity, 10));

                TextView msg = new TextView(activity);
                msg.setText("Реклама пропущена · ");
                msg.setTextColor(theme.onSurface);
                msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                pill.addView(msg);

                TextView undo = new TextView(activity);
                undo.setText("Вернуть");
                undo.setTextColor(theme.primary);
                undo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                undo.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                undo.setOnClickListener(v -> {
                    if (seekBar != null) seekBar.setProgress(backProgress);
                    content.removeView(pill);
                });
                pill.addView(undo);

                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                lp.bottomMargin = M3Theme.dp(activity, 96);
                content.addView(pill, lp);

                MAIN.postDelayed(() -> {
                    try { content.removeView(pill); } catch (Throwable ignored) {}
                }, 4000L);
            } catch (Throwable ignored) {}
        });
    }
}
