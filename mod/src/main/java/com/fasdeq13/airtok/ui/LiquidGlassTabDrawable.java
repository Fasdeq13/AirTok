package com.fasdeq13.airtok.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import com.fasdeq13.airtok.core.Prefs;

public final class LiquidGlassTabDrawable extends Drawable {

    private final Context ctx;
    private LiquidGlassDrawable baseGlass;
    private final float density;
    private final Paint lensFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lensSheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lensRim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect baseRect = new Rect();
    private final RectF lensRect = new RectF();
    private final Matrix shaderMatrix = new Matrix();

    private Bitmap baseCache;
    private int cacheW = -1;
    private int cacheH = -1;
    private int cacheAccent = 0;
    private boolean cacheLight = false;

    private Shader fillShader;
    private Shader sheenShader;
    private Shader rimShader;
    private int shaderAccent = 0;
    private boolean hasShaders = false;

    private int tabCount = 5;
    private int activeIdx = -1;
    private float currentFraction = 0f;
    private float stretchFactor = 0f;
    private boolean dragging = false;
    private boolean lightMode = false;
    private float[] customPillWidthsPx = null;
    private float[] tabCentersPx = null;
    private ValueAnimator animator;

    public LiquidGlassTabDrawable(Context ctx, int accentColor) {
        this.ctx = ctx;
        this.density = ctx.getResources().getDisplayMetrics().density;
        this.baseGlass = new LiquidGlassDrawable(ctx, 0xCC17141F, accentColor, 24f, true);
        lensRim.setStyle(Paint.Style.STROKE);
        lensRim.setStrokeWidth(Math.max(1.5f, 1.3f * this.density));
    }

    public void setLightMode(boolean light) {
        if (this.lightMode == light) return;
        this.lightMode = light;
        int fill = light ? 0xDDF0EFF6 : 0xCC17141F;
        this.baseGlass = new LiquidGlassDrawable(ctx, fill, Prefs.getAccentColor(), 24f, true);
        if (!baseRect.isEmpty()) {
            this.baseGlass.setBounds(baseRect);
        }
        invalidateBaseCache();
        invalidateSelf();
    }

    private void invalidateBaseCache() {
        cacheW = -1;
        cacheH = -1;
    }

    public void setTabCount(int count) {
        if (count > 0) this.tabCount = count;
    }

    public void setCustomPillWidthsPx(float[] widths) {
        this.customPillWidthsPx = widths;
        invalidateSelf();
    }

    public void setTabMetrics(float[] centersPx, float[] widthsPx) {
        if (java.util.Arrays.equals(tabCentersPx, centersPx) && java.util.Arrays.equals(customPillWidthsPx, widthsPx)) return;
        this.tabCentersPx = centersPx;
        this.customPillWidthsPx = widthsPx;
        invalidateSelf();
    }

    public int getActiveIndex() {
        return activeIdx;
    }

    public void animateToTab(int index) {
        int clamped = Math.max(0, Math.min(tabCount - 1, index));
        if (activeIdx < 0 && !dragging) {
            activeIdx = clamped;
            currentFraction = clamped;
            invalidateSelf();
            return;
        }
        boolean animRunning = animator != null && animator.isRunning();
        if (!dragging && !animRunning && clamped == activeIdx && Math.abs(currentFraction - clamped) < 0.005f) {
            return;
        }
        if (!dragging && animRunning && clamped == activeIdx) {
            return;
        }
        dragging = false;
        activeIdx = clamped;
        final float start = currentFraction;
        final float end = (float) clamped;
        if (animator != null) animator.cancel();
        if (Math.abs(end - start) < 0.005f) {
            currentFraction = end;
            stretchFactor = 0f;
            invalidateSelf();
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(260L);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(va -> {
            float t = (float) va.getAnimatedValue();
            currentFraction = start + (end - start) * t;
            float dist = Math.abs(end - start);
            stretchFactor = (float) Math.sin(Math.min(1f, t) * Math.PI) * Math.min(0.18f, dist * 0.09f);
            invalidateSelf();
        });
        animator.start();
    }

    public void dragToFraction(float frac) {
        if (animator != null) animator.cancel();
        dragging = true;
        float target = Math.max(0f, Math.min(tabCount - 1f, frac));
        float delta = Math.abs(target - currentFraction);
        stretchFactor = Math.min(0.16f, 0.05f + delta * 0.8f);
        currentFraction = target;
        invalidateSelf();
    }

    public float horizontalMarginPx() {
        return 6f * density;
    }

    private void updateBaseRect(Rect bounds) {
        int mh = Math.round(6f * density);
        int mt = Math.round(5.5f * density);
        int mb = Math.round(1.5f * density);
        int l = bounds.left + mh;
        int t = bounds.top + mt;
        int r = Math.max(l + 1, bounds.right - mh);
        int bot = Math.max(t + 1, bounds.bottom - mb);
        baseRect.set(l, t, r, bot);
        baseGlass.setBounds(baseRect);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        updateBaseRect(bounds);
        invalidateBaseCache();
    }

    private void rebuildBaseCache(int bw, int bh, int accent) {
        if (bw <= 0 || bh <= 0) return;
        try {
            if (baseCache != null) {
                baseCache.recycle();
                baseCache = null;
            }
            int fill = lightMode ? 0xDDF0EFF6 : 0xCC17141F;
            if (cacheAccent != accent || cacheLight != lightMode) {
                baseGlass = new LiquidGlassDrawable(ctx, fill, accent, 24f, true);
            }
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            baseGlass.setBounds(0, 0, bw, bh);
            baseGlass.draw(c);
            baseGlass.setBounds(baseRect);
            baseCache = bmp;
            cacheW = bw;
            cacheH = bh;
            cacheAccent = accent;
            cacheLight = lightMode;
        } catch (Throwable ignored) {
            baseCache = null;
        }
    }

    private void ensureLensShaders(int accent) {
        if (hasShaders && shaderAccent == accent) return;
        int cMid = Color.argb(122, Color.red(accent), Color.green(accent), Color.blue(accent));
        fillShader = new RadialGradient(
                0.5f, 0.5f, 0.72f,
                new int[]{0x52FFFFFF, cMid, 0x24FFFFFF},
                new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP);
        sheenShader = new LinearGradient(
                0f, 0f, 0f, 0.55f,
                new int[]{0x70FFFFFF, 0x16FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP);
        rimShader = new LinearGradient(
                0f, 0f, 1f, 1f,
                new int[]{0xFAFFFFFF, 0x45FFFFFF, 0xAAFFFFFF, 0xE6FFFFFF},
                new float[]{0f, 0.34f, 0.7f, 1f}, Shader.TileMode.CLAMP);
        shaderAccent = accent;
        hasShaders = true;
    }

    private float interpolatedCenterX(float frac, float innerLeft, float innerW, float cellW) {
        if (tabCentersPx == null || tabCentersPx.length != tabCount) {
            return innerLeft + cellW * (frac + 0.5f);
        }
        int i0 = Math.max(0, Math.min(tabCount - 1, (int) Math.floor(frac)));
        int i1 = Math.max(0, Math.min(tabCount - 1, i0 + 1));
        float alpha = Math.max(0f, Math.min(1f, frac - i0));
        float c0 = tabCentersPx[i0] > 0f ? tabCentersPx[i0] : (innerLeft + cellW * (i0 + 0.5f));
        float c1 = tabCentersPx[i1] > 0f ? tabCentersPx[i1] : (innerLeft + cellW * (i1 + 0.5f));
        return c0 + (c1 - c0) * alpha;
    }

    private float interpolatedWidth(float frac, float innerW, float cellW) {
        float fallback = cellW * 0.92f;
        if (customPillWidthsPx == null || customPillWidthsPx.length != tabCount) {
            return Math.min(innerW, fallback * (1f + stretchFactor));
        }
        int i0 = Math.max(0, Math.min(tabCount - 1, (int) Math.floor(frac)));
        int i1 = Math.max(0, Math.min(tabCount - 1, i0 + 1));
        float alpha = Math.max(0f, Math.min(1f, frac - i0));
        float w0 = customPillWidthsPx[i0] > 0f ? customPillWidthsPx[i0] : fallback;
        float w1 = customPillWidthsPx[i1] > 0f ? customPillWidthsPx[i1] : fallback;
        float w = w0 + (w1 - w0) * alpha;
        return Math.min(innerW, w * (1f + stretchFactor));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        updateBaseRect(b);

        int accent = Prefs.getAccentColor();
        int bw = baseRect.width();
        int bh = baseRect.height();
        if (bw > 0 && bh > 0) {
            if (baseCache == null || baseCache.isRecycled() || cacheW != bw || cacheH != bh
                    || cacheAccent != accent || cacheLight != lightMode) {
                rebuildBaseCache(bw, bh, accent);
            }
            if (baseCache != null && !baseCache.isRecycled()) {
                canvas.drawBitmap(baseCache, baseRect.left, baseRect.top, null);
            } else {
                baseGlass.draw(canvas);
            }
        }

        float padH = 2.5f * density;
        float padV = 2.5f * density;
        float innerLeft = baseRect.left + padH;
        float innerRight = baseRect.right - padH;
        float innerW = Math.max(1f, innerRight - innerLeft);
        float cellW = innerW / Math.max(1, tabCount);
        float cx = interpolatedCenterX(currentFraction, innerLeft, innerW, cellW);
        float halfW = interpolatedWidth(currentFraction, innerW, cellW) * 0.5f;
        float maxSymHalf = Math.min(cx - innerLeft, innerRight - cx);
        if (maxSymHalf > 6f * density) {
            halfW = Math.min(halfW, maxSymHalf);
        }
        float left = Math.max(innerLeft, cx - halfW);
        float right = Math.min(innerRight, cx + halfW);

        lensRect.set(left, baseRect.top + padV, right, Math.max(baseRect.top + padV + 2f, baseRect.bottom - padV));
        float r = Math.min(22f * density, Math.min(lensRect.width(), lensRect.height()) / 2f);

        ensureLensShaders(accent);
        shaderMatrix.reset();
        shaderMatrix.setScale(Math.max(1f, lensRect.width()), Math.max(1f, lensRect.height()));
        shaderMatrix.postTranslate(lensRect.left, lensRect.top);
        fillShader.setLocalMatrix(shaderMatrix);
        sheenShader.setLocalMatrix(shaderMatrix);
        rimShader.setLocalMatrix(shaderMatrix);

        lensFill.setShader(fillShader);
        canvas.drawRoundRect(lensRect, r, r, lensFill);

        lensSheen.setShader(sheenShader);
        canvas.drawRoundRect(lensRect, r, r, lensSheen);

        lensRim.setShader(rimShader);
        canvas.drawRoundRect(lensRect, r, r, lensRim);
    }

    @Override public void setAlpha(int alpha) { baseGlass.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { baseGlass.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
