package com.fasdeq13.airtok.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;

import com.fasdeq13.airtok.core.Prefs;

public final class M3Theme {

    public final boolean dark;
    public final int background;
    public final int surfaceContainer;
    public final int surfaceContainerHigh;
    public final int surfaceContainerHighest;
    public final int onSurface;
    public final int onSurfaceVariant;
    public final int primary;
    public final int onPrimary;
    public final int primaryContainer;
    public final int onPrimaryContainer;
    public final int secondaryContainer;
    public final int onSecondaryContainer;
    public final int outline;
    public final int outlineVariant;

    private M3Theme(Context ctx) {
        int night = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        this.dark = (night == Configuration.UI_MODE_NIGHT_YES);

        int accent = Prefs.getAccentColor();
        float[] hsv = new float[3];
        Color.colorToHSV(accent, hsv);

        if (dark) {
            background = blend(0xFF121116, accent, 0.03f);
            surfaceContainer = blend(0xFF1D1B22, accent, 0.05f);
            surfaceContainerHigh = blend(0xFF28252E, accent, 0.07f);
            surfaceContainerHighest = blend(0xFF332F3B, accent, 0.09f);
            onSurface = 0xFFE8E3EE;
            onSurfaceVariant = 0xFFC8C1D2;

            primary = Color.HSVToColor(new float[]{hsv[0], Math.min(hsv[1], 0.55f), Math.max(0.88f, hsv[2])});
            onPrimary = Color.HSVToColor(new float[]{hsv[0], Math.min(hsv[1], 0.70f), 0.22f});
            primaryContainer = Color.HSVToColor(new float[]{hsv[0], Math.min(hsv[1], 0.65f), 0.40f});
            onPrimaryContainer = Color.HSVToColor(new float[]{hsv[0], 0.25f, 0.96f});
            secondaryContainer = Color.HSVToColor(new float[]{hsv[0], 0.32f, 0.34f});
            onSecondaryContainer = Color.HSVToColor(new float[]{hsv[0], 0.20f, 0.94f});
            outline = 0xFF938F99;
            outlineVariant = 0xFF474350;
        } else {
            background = blend(0xFFFCF9FF, accent, 0.03f);
            surfaceContainer = blend(0xFFF3EEF8, accent, 0.05f);
            surfaceContainerHigh = blend(0xFFECE6F3, accent, 0.07f);
            surfaceContainerHighest = blend(0xFFE4DDED, accent, 0.09f);
            onSurface = 0xFF1D1B20;
            onSurfaceVariant = 0xFF49454F;

            primary = Color.HSVToColor(new float[]{hsv[0], Math.max(0.45f, hsv[1]), Math.min(0.68f, Math.max(0.45f, hsv[2]))});
            onPrimary = 0xFFFFFFFF;
            primaryContainer = Color.HSVToColor(new float[]{hsv[0], 0.24f, 0.94f});
            onPrimaryContainer = Color.HSVToColor(new float[]{hsv[0], 0.85f, 0.24f});
            secondaryContainer = Color.HSVToColor(new float[]{hsv[0], 0.20f, 0.91f});
            onSecondaryContainer = Color.HSVToColor(new float[]{hsv[0], 0.55f, 0.22f});
            outline = 0xFF79747E;
            outlineVariant = 0xFFCAC4D0;
        }
    }

    public static M3Theme of(Context ctx) {
        return new M3Theme(ctx);
    }

    private static int blend(int base, int tint, float ratio) {
        int r = Math.round(Color.red(base) * (1f - ratio) + Color.red(tint) * ratio);
        int g = Math.round(Color.green(base) * (1f - ratio) + Color.green(tint) * ratio);
        int b = Math.round(Color.blue(base) * (1f - ratio) + Color.blue(tint) * ratio);
        return Color.rgb(r, g, b);
    }

    public static int dp(Context ctx, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable rounded(int fillColor, float radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    public static Drawable card(Context ctx, int fillColor, int accentColor, float radiusDp, boolean heavy) {
        if (Prefs.isLiquidGlassCards()) {
            return new LiquidGlassDrawable(ctx, fillColor, accentColor, radiusDp, heavy);
        }
        return rounded(fillColor, dp(ctx, radiusDp));
    }

    public static Drawable glassOrRipple(Context ctx, int fillColor, int rippleColor, float radiusDp) {
        if (Prefs.isLiquidGlassButtons()) {
            return new LiquidGlassDrawable(ctx, fillColor, rippleColor, radiusDp, false);
        }
        return ripple(fillColor, rippleColor, dp(ctx, radiusDp));
    }

    public static Drawable ripple(int fillColor, int rippleColor, float radiusPx) {
        GradientDrawable content = rounded(fillColor, radiusPx);
        GradientDrawable mask = rounded(Color.WHITE, radiusPx);
        int rColor = Color.argb(40, Color.red(rippleColor), Color.green(rippleColor), Color.blue(rippleColor));
        return new RippleDrawable(ColorStateList.valueOf(rColor), content, mask);
    }
}
