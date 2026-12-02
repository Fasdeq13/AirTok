package com.fasdeq13.airtok.hooks;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.Editable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextWatcher;
import android.text.style.ReplacementSpan;
import android.widget.TextView;

import java.util.Locale;

public final class NamesHook {

    private static final int TAG_WATCHER = 0x51A7009A;
    private static final int TAG_BUSY = 0x51A7009B;
    private static final int[] GRADIENT_COLORS = new int[] {
            0xFFB88BFF, 0xFFE066FF, 0xFFFE2C55, 0xFF25F4EE
    };

    private NamesHook() {}

    public static void decorateIfSpecial(TextView tv) {
        if (tv == null || tv instanceof android.widget.EditText) return;
        attachWatcherIfNeeded(tv);
        applyToTextView(tv);
    }

    private static void attachWatcherIfNeeded(TextView tv) {
        if (Boolean.TRUE.equals(tv.getTag(TAG_WATCHER))) return;
        tv.setTag(TAG_WATCHER, Boolean.TRUE);
        tv.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (Boolean.TRUE.equals(tv.getTag(TAG_BUSY))) return;
                if (s != null && s.toString().toLowerCase(Locale.ROOT).contains("fasdeq13")) {
                    tv.post(() -> applyToTextView(tv));
                }
            }
        });
    }

    private static void applyToTextView(TextView tv) {
        if (Boolean.TRUE.equals(tv.getTag(TAG_BUSY))) return;
        CharSequence cs = tv.getText();
        if (cs == null || cs.length() == 0) return;

        String raw = cs.toString();
        String lower = raw.toLowerCase(Locale.ROOT);
        int idx = lower.indexOf("fasdeq13");

        if (tv.getPaint() != null && tv.getPaint().getShader() != null) {
            tv.getPaint().setShader(null);
        }

        if (idx < 0) {
            if (cs instanceof Spannable) {
                Spannable sp = (Spannable) cs;
                StaticGradientSpan[] old = sp.getSpans(0, sp.length(), StaticGradientSpan.class);
                if (old != null && old.length > 0) {
                    tv.setTag(TAG_BUSY, Boolean.TRUE);
                    try {
                        for (StaticGradientSpan g : old) sp.removeSpan(g);
                    } finally {
                        tv.setTag(TAG_BUSY, null);
                    }
                }
            }
            return;
        }

        tv.setTag(TAG_BUSY, Boolean.TRUE);
        try {
            Spannable sp;
            boolean replace = false;
            if (cs instanceof Spannable) {
                sp = (Spannable) cs;
                StaticGradientSpan[] old = sp.getSpans(0, sp.length(), StaticGradientSpan.class);
                if (old != null) {
                    for (StaticGradientSpan g : old) sp.removeSpan(g);
                }
            } else {
                sp = new SpannableStringBuilder(cs);
                replace = true;
            }

            int pos = 0;
            while (pos >= 0 && pos < lower.length()) {
                int hit = lower.indexOf("fasdeq13", pos);
                if (hit < 0) break;
                int start = (hit > 0 && lower.charAt(hit - 1) == '@') ? hit - 1 : hit;
                int end = hit + 8;
                sp.setSpan(new StaticGradientSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                pos = end;
            }
            if (replace) {
                tv.setText(sp, TextView.BufferType.SPANNABLE);
            } else {
                tv.invalidate();
            }
        } catch (Throwable ignored) {
        } finally {
            tv.setTag(TAG_BUSY, null);
        }
    }

    private static final class StaticGradientSpan extends ReplacementSpan {
        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null && paint != null) {
                Paint.FontMetricsInt pfm = paint.getFontMetricsInt();
                fm.ascent = pfm.ascent;
                fm.descent = pfm.descent;
                fm.top = pfm.top;
                fm.bottom = pfm.bottom;
                fm.leading = pfm.leading;
            }
            return Math.round(paint.measureText(text, start, end));
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end,
                         float x, int top, int y, int bottom, Paint paint) {
            float w = Math.max(40f, paint.measureText(text, start, end));
            Shader prev = paint.getShader();
            paint.setShader(new LinearGradient(
                    x, 0f, x + w, 0f,
                    GRADIENT_COLORS, null, Shader.TileMode.CLAMP));
            canvas.drawText(text, start, end, x, y, paint);
            paint.setShader(prev);
        }
    }
}
