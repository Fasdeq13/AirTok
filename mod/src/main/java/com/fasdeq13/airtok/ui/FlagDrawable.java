package com.fasdeq13.airtok.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public final class FlagDrawable {

    private static final Map<String, Bitmap> CACHE = new HashMap<>();

    private FlagDrawable() {}

    public static Bitmap loadBitmap(Context ctx, String iso) {
        if (iso == null) return null;
        synchronized (CACHE) {
            if (CACHE.containsKey(iso)) return CACHE.get(iso);
        }
        Bitmap bmp = null;
        try (InputStream is = ctx.getAssets().open("airtok/flags/" + iso + ".png")) {
            bmp = BitmapFactory.decodeStream(is);
        } catch (Throwable ignored) {}
        synchronized (CACHE) {
            CACHE.put(iso, bmp);
        }
        return bmp;
    }

    public static Drawable rounded(Context ctx, String iso, float cornerDp) {
        Bitmap bmp = loadBitmap(ctx, iso);
        float cornerPx = M3Theme.dp(ctx, cornerDp);
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            private final RectF rect = new RectF();
            private final Matrix matrix = new Matrix();

            @Override
            public void draw(Canvas canvas) {
                if (bmp == null) return;
                rect.set(getBounds());
                BitmapShader shader = new BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                float scaleX = rect.width() / bmp.getWidth();
                float scaleY = rect.height() / bmp.getHeight();
                float scale = Math.max(scaleX, scaleY);
                float dx = rect.left + (rect.width() - bmp.getWidth() * scale) / 2f;
                float dy = rect.top + (rect.height() - bmp.getHeight() * scale) / 2f;
                matrix.setScale(scale, scale);
                matrix.postTranslate(dx, dy);
                shader.setLocalMatrix(matrix);
                paint.setShader(shader);
                canvas.drawRoundRect(rect, cornerPx, cornerPx, paint);
            }

            @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }
}
