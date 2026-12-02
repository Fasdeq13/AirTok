package com.fasdeq13.airtok.ui;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public final class M3Switch extends View {

    public interface OnCheckedChangeListener {
        void onCheckedChanged(boolean checked);
    }

    private final M3Theme theme;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final ArgbEvaluator argb = new ArgbEvaluator();

    private boolean checked;
    private float progress;
    private ValueAnimator animator;
    private OnCheckedChangeListener listener;

    public M3Switch(Context ctx, M3Theme theme, boolean initial) {
        super(ctx);
        this.theme = theme;
        this.checked = initial;
        this.progress = initial ? 1f : 0f;

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(M3Theme.dp(ctx, 2));

        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> toggle());
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
        this.listener = l;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean value, boolean animate) {
        if (this.checked == value) return;
        this.checked = value;
        float target = value ? 1f : 0f;
        if (animator != null) animator.cancel();
        if (!animate) {
            progress = target;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(progress, target);
        animator.setDuration(220L);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public void toggle() {
        setChecked(!checked, true);
        if (listener != null) listener.onCheckedChanged(checked);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = M3Theme.dp(getContext(), 52);
        int h = M3Theme.dp(getContext(), 32);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float stroke = borderPaint.getStrokeWidth();
        trackRect.set(stroke / 2f, stroke / 2f, w - stroke / 2f, h - stroke / 2f);
        float radius = h / 2f;

        int trackOff = theme.surfaceContainerHighest;
        int trackOn = theme.primary;
        trackPaint.setColor((int) argb.evaluate(progress, trackOff, trackOn));
        canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

        if (progress < 0.99f) {
            int alpha = Math.round(255 * (1f - progress));
            borderPaint.setColor((theme.outline & 0x00FFFFFF) | (alpha << 24));
            canvas.drawRoundRect(trackRect, radius, radius, borderPaint);
        }

        float thumbOffR = M3Theme.dp(getContext(), 8);
        float thumbOnR = M3Theme.dp(getContext(), 12);
        float thumbR = thumbOffR + (thumbOnR - thumbOffR) * progress;

        float startX = h / 2f;
        float endX = w - h / 2f;
        float cx = startX + (endX - startX) * progress;
        float cy = h / 2f;

        int thumbOff = theme.outline;
        int thumbOn = theme.onPrimary;
        thumbPaint.setColor((int) argb.evaluate(progress, thumbOff, thumbOn));
        canvas.drawCircle(cx, cy, thumbR, thumbPaint);
    }
}
