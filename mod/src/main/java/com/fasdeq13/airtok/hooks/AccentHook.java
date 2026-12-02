package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.plugins.PluginManager;

import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

public final class AccentHook {

    private AccentHook() {}

    public static int accent() {
        return Prefs.getAccentColor();
    }

    public static int remap(int color) {
        int alpha = Color.alpha(color);
        if (alpha == 0) return color;

        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);

        if ((r > 215 && g < 85 && b > 55 && b < 130)
                || (color & 0x00FFFFFF) == 0x00FE2C55
                || (color & 0x00FFFFFF) == 0x00FF2C55
                || (color & 0x00FFFFFF) == 0x00EA284E
                || (color & 0x00FFFFFF) == 0x00FACE15) {
            int accent = Prefs.getAccentColor();
            color = (alpha << 24) | (accent & 0x00FFFFFF);
        }
        return PluginManager.dispatchColour(color);
    }

    public static void paintColor(Paint paint, int color) {
        if (paint != null) {
            paint.setColor(remap(color));
        }
    }

    public static void drawableTint(Drawable drawable, int color) {
        if (drawable != null) {
            drawable.setTint(remap(color));
        }
    }

    public static void imageColorFilter(ImageView iv, int color) {
        if (iv != null) {
            iv.setColorFilter(remap(color), PorterDuff.Mode.SRC_IN);
        }
    }
}
