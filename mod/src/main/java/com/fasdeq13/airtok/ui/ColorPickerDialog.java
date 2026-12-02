package com.fasdeq13.airtok.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.fasdeq13.airtok.core.Prefs;

public final class ColorPickerDialog {

    public interface OnColorSelected {
        void onSelected(int color);
    }

    private ColorPickerDialog() {}

    public static void show(Context ctx, M3Theme theme, int initialColor, OnColorSelected callback) {
        final float[] hsv = new float[3];
        Color.colorToHSV(initialColor, hsv);

        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(ctx, 28)));
        int pad = M3Theme.dp(ctx, 20);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = M3Theme.dp(ctx, 16);

        TextView title = new TextView(ctx);
        title.setText("Акцентный цвет");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final View previewCookie = new View(ctx) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            @Override
            protected void onDraw(Canvas canvas) {
                float w = getWidth(), h = getHeight();
                float cx = w / 2f, cy = h / 2f;
                float r0 = Math.min(w, h) * 0.42f, amp = Math.min(w, h) * 0.06f;
                path.reset();
                for (int i = 0; i <= 90; i++) {
                    double a = 2.0 * Math.PI * i / 90.0;
                    double r = r0 + amp * Math.cos(10 * a);
                    float x = (float) (cx + r * Math.cos(a));
                    float y = (float) (cy + r * Math.sin(a));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                p.setColor(Color.HSVToColor(hsv));
                canvas.drawPath(path, p);
            }
        };
        header.addView(previewCookie, new LinearLayout.LayoutParams(
                M3Theme.dp(ctx, 40), M3Theme.dp(ctx, 40)));
        root.addView(header, hlp);

        final View svBox = new View(ctx) {
            private final Paint satPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();
            private float rPx = M3Theme.dp(ctx, 18);

            @Override
            protected void onDraw(Canvas canvas) {
                rect.set(0, 0, getWidth(), getHeight());
                int pureHue = Color.HSVToColor(new float[]{hsv[0], 1f, 1f});
                satPaint.setShader(new LinearGradient(0, 0, getWidth(), 0,
                        Color.WHITE, pureHue, Shader.TileMode.CLAMP));
                valPaint.setShader(new LinearGradient(0, 0, 0, getHeight(),
                        Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP));

                canvas.drawRoundRect(rect, rPx, rPx, satPaint);
                canvas.drawRoundRect(rect, rPx, rPx, valPaint);

                float kx = Math.max(rPx * 0.5f, Math.min(getWidth() - rPx * 0.5f, hsv[1] * getWidth()));
                float ky = Math.max(rPx * 0.5f, Math.min(getHeight() - rPx * 0.5f, (1f - hsv[2]) * getHeight()));

                knobPaint.setStyle(Paint.Style.FILL);
                knobPaint.setColor(Color.HSVToColor(hsv));
                canvas.drawCircle(kx, ky, M3Theme.dp(ctx, 11), knobPaint);

                knobPaint.setStyle(Paint.Style.STROKE);
                knobPaint.setStrokeWidth(M3Theme.dp(ctx, 3));
                knobPaint.setColor(Color.WHITE);
                canvas.drawCircle(kx, ky, M3Theme.dp(ctx, 11), knobPaint);
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                getParent().requestDisallowInterceptTouchEvent(true);
                if (e.getAction() == MotionEvent.ACTION_DOWN
                        || e.getAction() == MotionEvent.ACTION_MOVE
                        || e.getAction() == MotionEvent.ACTION_UP) {
                    hsv[1] = Math.max(0f, Math.min(1f, e.getX() / Math.max(1f, getWidth())));
                    hsv[2] = Math.max(0f, Math.min(1f, 1f - e.getY() / Math.max(1f, getHeight())));
                    invalidate();
                    previewCookie.invalidate();
                    int chosen = Color.HSVToColor(hsv);
                    Prefs.setAccentColor(chosen);
                    if (e.getAction() == MotionEvent.ACTION_UP && callback != null) {
                        callback.onSelected(chosen);
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(ctx, 210));
        svLp.bottomMargin = M3Theme.dp(ctx, 16);
        root.addView(svBox, svLp);

        final View hueSlider = new View(ctx) {
            private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();
            private final int[] hues = new int[]{
                    0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF,
                    0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
            };

            @Override
            protected void onSizeChanged(int w, int h, int ow, int oh) {
                barPaint.setShader(new LinearGradient(0, 0, w, 0, hues, null, Shader.TileMode.CLAMP));
            }

            @Override
            protected void onDraw(Canvas canvas) {
                float h = getHeight();
                rect.set(0, h * 0.25f, getWidth(), h * 0.75f);
                canvas.drawRoundRect(rect, h * 0.25f, h * 0.25f, barPaint);

                float r = h * 0.42f;
                float kx = Math.max(r, Math.min(getWidth() - r, (hsv[0] / 360f) * getWidth()));
                float cy = h / 2f;

                knobPaint.setStyle(Paint.Style.FILL);
                knobPaint.setColor(Color.HSVToColor(new float[]{hsv[0], 1f, 1f}));
                canvas.drawCircle(kx, cy, r, knobPaint);

                knobPaint.setStyle(Paint.Style.STROKE);
                knobPaint.setStrokeWidth(M3Theme.dp(ctx, 3));
                knobPaint.setColor(Color.WHITE);
                canvas.drawCircle(kx, cy, r, knobPaint);
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                getParent().requestDisallowInterceptTouchEvent(true);
                if (e.getAction() == MotionEvent.ACTION_DOWN
                        || e.getAction() == MotionEvent.ACTION_MOVE
                        || e.getAction() == MotionEvent.ACTION_UP) {
                    hsv[0] = Math.max(0f, Math.min(359.9f, (e.getX() / Math.max(1f, getWidth())) * 360f));
                    invalidate();
                    svBox.invalidate();
                    previewCookie.invalidate();
                    int chosen = Color.HSVToColor(hsv);
                    Prefs.setAccentColor(chosen);
                    if (e.getAction() == MotionEvent.ACTION_UP && callback != null) {
                        callback.onSelected(chosen);
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        LinearLayout.LayoutParams hueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(ctx, 34));
        hueLp.bottomMargin = M3Theme.dp(ctx, 18);
        root.addView(hueSlider, hueLp);

        TextView done = new TextView(ctx);
        done.setText("Готово");
        done.setTextColor(theme.onPrimary);
        done.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        done.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        done.setGravity(Gravity.CENTER);
        done.setBackground(M3Theme.ripple(theme.primary, theme.onPrimary, M3Theme.dp(ctx, 20)));
        done.setPadding(0, M3Theme.dp(ctx, 12), 0, M3Theme.dp(ctx, 12));
        done.setOnClickListener(v -> {
            int chosen = Color.HSVToColor(hsv);
            Prefs.setAccentColor(chosen);
            dialog.dismiss();
            if (callback != null) callback.onSelected(chosen);
        });
        root.addView(done, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.90f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }
}
