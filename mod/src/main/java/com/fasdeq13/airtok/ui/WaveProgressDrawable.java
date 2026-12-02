package com.fasdeq13.airtok.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.widget.ProgressBar;

import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.hooks.SponsorBlockHook;

public final class WaveProgressDrawable extends Drawable {

    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sponsorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();
    private final float density;
    private final java.lang.ref.WeakReference<android.view.View> hostRef;
    private final Runnable tick = this::invalidateSelf;

    public WaveProgressDrawable(float density) {
        this(density, null);
    }

    public WaveProgressDrawable(float density, android.view.View host) {
        this.density = density > 0 ? density : 3f;
        this.hostRef = host == null ? null : new java.lang.ref.WeakReference<>(host);
        activePaint.setStyle(Paint.Style.STROKE);
        activePaint.setStrokeCap(Paint.Cap.ROUND);
        activePaint.setStrokeWidth(3.0f * this.density);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setStrokeWidth(2.8f * this.density);

        sponsorPaint.setStyle(Paint.Style.STROKE);
        sponsorPaint.setStrokeCap(Paint.Cap.ROUND);
        sponsorPaint.setStrokeWidth(3.4f * this.density);

        thumbPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected boolean onLevelChange(int level) {
        invalidateSelf();
        return true;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;

        int accent = Prefs.getAccentColor();
        activePaint.setColor(accent);
        thumbPaint.setColor(accent);
        trackPaint.setColor(Color.argb(92, Color.red(accent), Color.green(accent), Color.blue(accent)));

        float cy = Math.max(3.5f * density, b.exactCenterY() - 1.5f * density);
        float pad = 6f * density;
        float startX = b.left + pad;
        float endX = Math.max(startX + 1f, b.right - pad);
        float totalW = endX - startX;

        float frac = Math.max(0f, Math.min(1f, getLevel() / 10000f));
        android.view.View host = hostRef == null ? null : hostRef.get();
        if (host instanceof ProgressBar) {
            ProgressBar pb = (ProgressBar) host;
            int max = pb.getMax();
            if (max > 0) {
                frac = Math.max(0f, Math.min(1f, pb.getProgress() / (float) max));
            }
        }
        float splitX = startX + totalW * frac;

        if (splitX < endX - 2f * density) {
            canvas.drawLine(splitX + 2.5f * density, cy, endX, cy, trackPaint);
        }

        if (splitX > startX + density) {
            float phase = (SystemClock.uptimeMillis() % 1800L) / 1800f * (float) (2.0 * Math.PI);
            float amp = 2.1f * density;
            float waveLen = 18f * density;

            wavePath.reset();
            wavePath.moveTo(startX, cy);
            float step = 2.4f * density;
            for (float x = startX; x <= splitX; x += step) {
                float edgeFade = Math.min(1f, (x - startX) / (7f * density));
                float y = cy + (float) Math.sin((x - startX) / waveLen * 2.0 * Math.PI - phase) * amp * edgeFade;
                wavePath.lineTo(x, y);
            }
            canvas.drawPath(wavePath, activePaint);
            boolean activeOnScreen = isVisible()
                    && (host == null || (host.isAttachedToWindow() && host.isShown()));
            if (activeOnScreen) {
                unscheduleSelf(tick);
                scheduleSelf(tick, SystemClock.uptimeMillis() + 50L);
            } else {
                unscheduleSelf(tick);
            }
        } else {
            unscheduleSelf(tick);
        }

        long[][] segs = SponsorBlockHook.currentSegments();
        long dur = SponsorBlockHook.currentDurationMs();
        if (segs != null && dur > 0L) {
            for (long[] s : segs) {
                if (s.length < 2) continue;
                float x1 = startX + totalW * Math.max(0f, Math.min(1f, s[0] / (float) dur));
                float x2 = startX + totalW * Math.max(0f, Math.min(1f, s[1] / (float) dur));
                if (x2 > x1) {
                    boolean reached = splitX >= x1;
                    sponsorPaint.setColor(reached ? 0xFFFF2D20 : 0xCCFF3B30);
                    canvas.drawLine(x1, cy, x2, cy, sponsorPaint);
                }
            }
        }

        float thumbW = 3.8f * density;
        float thumbH = 12f * density;
        canvas.drawRoundRect(
                splitX - thumbW / 2f,
                cy - thumbH / 2f,
                splitX + thumbW / 2f,
                cy + thumbH / 2f,
                thumbW / 2f,
                thumbW / 2f,
                thumbPaint
        );
    }

    @Override public int getIntrinsicHeight() { return Math.round(16f * density); }
    @Override public void setAlpha(int alpha) { activePaint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { activePaint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
