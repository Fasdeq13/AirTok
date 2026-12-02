package com.fasdeq13.airtok.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.io.InputStream;

public final class CookieAvatarView extends View {

    private final Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cookiePath = new Path();
    private final Matrix matrix = new Matrix();
    private Bitmap avatar;
    private ObjectAnimator spinAnimator;

    public CookieAvatarView(Context ctx, M3Theme theme) {
        super(ctx);
        try (InputStream is = ctx.getAssets().open("airtok/fasdeq.png")) {
            avatar = BitmapFactory.decodeStream(is);
        } catch (Throwable ignored) {}

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(M3Theme.dp(ctx, 3));
        ringPaint.setColor(theme.primary);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (spinAnimator == null) {
            spinAnimator = ObjectAnimator.ofFloat(this, View.ROTATION, 0f, 360f);
            spinAnimator.setDuration(14000L);
            spinAnimator.setRepeatCount(ValueAnimator.INFINITE);
            spinAnimator.setInterpolator(new LinearInterpolator());
            spinAnimator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (spinAnimator != null) {
            spinAnimator.cancel();
            spinAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        buildCookiePath(w, h);
        if (avatar != null && w > 0 && h > 0) {
            BitmapShader shader = new BitmapShader(avatar, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float scale = Math.max((float) w / avatar.getWidth(), (float) h / avatar.getHeight());
            float dx = (w - avatar.getWidth() * scale) / 2f;
            float dy = (h - avatar.getHeight() * scale) / 2f;
            matrix.setScale(scale, scale);
            matrix.postTranslate(dx, dy);
            shader.setLocalMatrix(matrix);
            imgPaint.setShader(shader);
        }
    }

    private void buildCookiePath(int w, int h) {
        cookiePath.reset();
        float cx = w / 2f;
        float cy = h / 2f;
        float baseR = Math.min(w, h) * 0.43f;
        float amp = Math.min(w, h) * 0.045f;
        int lobes = 10;
        int steps = 180;
        for (int i = 0; i <= steps; i++) {
            double angle = (2.0 * Math.PI * i) / steps;
            double r = baseR + amp * Math.cos(lobes * angle);
            float x = (float) (cx + r * Math.cos(angle));
            float y = (float) (cy + r * Math.sin(angle));
            if (i == 0) cookiePath.moveTo(x, y);
            else cookiePath.lineTo(x, y);
        }
        cookiePath.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (avatar != null) {
            canvas.drawPath(cookiePath, imgPaint);
        }
        canvas.drawPath(cookiePath, ringPaint);
    }
}
