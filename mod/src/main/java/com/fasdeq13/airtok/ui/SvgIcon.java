package com.fasdeq13.airtok.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

public final class SvgIcon {

    public static final int BACK = 1;
    public static final int CHEVRON = 2;
    public static final int PALETTE = 3;
    public static final int VIDEO = 4;
    public static final int INFO = 5;
    public static final int PLUS = 6;
    public static final int FONT = 7;
    public static final int CHECK = 8;
    public static final int PLUG = 9;
    public static final int TRASH = 10;
    public static final int GHOST = 11;
    public static final int RESET = 12;
    public static final int LINK = 13;
    public static final int TELEGRAM = 14;
    public static final int LOCK = 15;
    public static final int FINGERPRINT = 16;
    public static final int BOT = 17;

    private SvgIcon() {}

    public static Drawable of(Context ctx, int kind, int color) {
        float d = ctx.getResources().getDisplayMetrics().density;
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();

            {
                p.setColor(color);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeWidth(2.0f * d);
            }

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                if (b.width() <= 0 || b.height() <= 0) return;
                float s = Math.min(b.width(), b.height()) / 24f;
                canvas.save();
                canvas.translate(b.left + (b.width() - 24f * s) / 2f, b.top + (b.height() - 24f * s) / 2f);
                canvas.scale(s, s);
                p.setStrokeWidth(2.0f);
                path.reset();

                switch (kind) {
                    case BACK:
                        path.moveTo(19, 12); path.lineTo(5, 12);
                        path.moveTo(11, 6); path.lineTo(5, 12); path.lineTo(11, 18);
                        break;
                    case CHEVRON:
                        path.moveTo(9, 6); path.lineTo(15, 12); path.lineTo(9, 18);
                        break;
                    case PLUS:
                        path.moveTo(12, 5); path.lineTo(12, 19);
                        path.moveTo(5, 12); path.lineTo(19, 12);
                        break;
                    case CHECK:
                        path.moveTo(5, 12.5f); path.lineTo(10, 17.5f); path.lineTo(19, 7.5f);
                        break;
                    case PALETTE:
                        path.addCircle(12, 12, 9, Path.Direction.CW);
                        canvas.drawPath(path, p);
                        p.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(8.5f, 10f, 1.4f, p);
                        canvas.drawCircle(12f, 8f, 1.4f, p);
                        canvas.drawCircle(15.5f, 10f, 1.4f, p);
                        canvas.drawCircle(14.5f, 14.5f, 1.6f, p);
                        p.setStyle(Paint.Style.STROKE);
                        canvas.restore();
                        return;
                    case VIDEO:
                        path.addRoundRect(3, 5, 21, 19, 4, 4, Path.Direction.CW);
                        path.moveTo(10, 9.2f); path.lineTo(15.5f, 12f); path.lineTo(10, 14.8f); path.close();
                        break;
                    case INFO:
                        path.addCircle(12, 12, 9, Path.Direction.CW);
                        path.moveTo(12, 11); path.lineTo(12, 16);
                        canvas.drawPath(path, p);
                        p.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(12, 8, 1.2f, p);
                        p.setStyle(Paint.Style.STROKE);
                        canvas.restore();
                        return;
                    case FONT:
                        path.moveTo(4, 18); path.lineTo(8.5f, 6); path.lineTo(13, 18);
                        path.moveTo(5.8f, 14); path.lineTo(11.2f, 14);
                        path.addCircle(17.5f, 14.5f, 3.2f, Path.Direction.CW);
                        path.moveTo(20.7f, 11.3f); path.lineTo(20.7f, 18);
                        break;
                    case PLUG:
                        path.moveTo(9, 3); path.lineTo(9, 8);
                        path.moveTo(15, 3); path.lineTo(15, 8);
                        path.moveTo(6, 8); path.lineTo(18, 8);
                        path.lineTo(18, 12); path.cubicTo(18, 15.5f, 15.5f, 17.5f, 12, 17.5f);
                        path.cubicTo(8.5f, 17.5f, 6, 15.5f, 6, 12); path.close();
                        path.moveTo(12, 17.5f); path.lineTo(12, 21);
                        break;
                    case TRASH:
                        path.moveTo(4, 7); path.lineTo(20, 7);
                        path.moveTo(9, 7); path.lineTo(9, 4); path.lineTo(15, 4); path.lineTo(15, 7);
                        path.moveTo(6, 7); path.lineTo(7, 20); path.lineTo(17, 20); path.lineTo(18, 7);
                        break;
                    case GHOST:
                        path.moveTo(5, 20); path.lineTo(5, 11);
                        path.cubicTo(5, 6.5f, 8.1f, 3.5f, 12, 3.5f);
                        path.cubicTo(15.9f, 3.5f, 19, 6.5f, 19, 11);
                        path.lineTo(19, 20); path.lineTo(16, 18); path.lineTo(12, 20); path.lineTo(8, 18); path.close();
                        canvas.drawPath(path, p);
                        p.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(9.5f, 11f, 1.3f, p);
                        canvas.drawCircle(14.5f, 11f, 1.3f, p);
                        p.setStyle(Paint.Style.STROKE);
                        canvas.restore();
                        return;
                    case RESET:
                        path.addArc(4.5f, 4.5f, 19.5f, 19.5f, -55f, 290f);
                        path.moveTo(15.5f, 4.2f); path.lineTo(18.5f, 7.2f); path.lineTo(14.5f, 8.2f);
                        break;
                    case LINK:
                        path.addCircle(12, 12, 9, Path.Direction.CW);
                        path.moveTo(3.5f, 12); path.lineTo(20.5f, 12);
                        path.addOval(8f, 3.2f, 16f, 20.8f, Path.Direction.CW);
                        break;
                    case TELEGRAM:
                        path.moveTo(20.5f, 4.5f); path.lineTo(3.5f, 11.2f);
                        path.lineTo(9.5f, 13.6f); path.lineTo(17.5f, 7.2f);
                        path.moveTo(9.5f, 13.6f); path.lineTo(16.5f, 19.2f); path.lineTo(20.5f, 4.5f);
                        path.moveTo(9.5f, 13.6f); path.lineTo(9.5f, 18.5f); path.lineTo(12.5f, 15.8f);
                        break;
                    case LOCK:
                        path.addRoundRect(5, 11, 19, 21, 3, 3, Path.Direction.CW);
                        path.moveTo(8, 11); path.lineTo(8, 7.5f);
                        path.cubicTo(8, 5, 9.8f, 3.5f, 12, 3.5f);
                        path.cubicTo(14.2f, 3.5f, 16, 5, 16, 7.5f);
                        path.lineTo(16, 11);
                        break;
                    case FINGERPRINT:
                        path.addArc(2f, 2f, 22f, 22f, 180f, 143.13f);
                        path.moveTo(21.8f, 10f); path.cubicTo(22.0f, 12.2f, 22.0f, 14.2f, 21.8f, 16f);
                        path.moveTo(5f, 19.5f); path.cubicTo(5.5f, 18f, 6f, 15f, 6f, 12f);
                        path.cubicTo(6f, 11.3f, 6.1f, 10.6f, 6.34f, 10f);
                        path.addArc(6f, 6f, 18f, 18f, 240f, 120f);
                        path.lineTo(18f, 14f);
                        path.moveTo(17.79f, 18f); path.cubicTo(17.72f, 18.72f, 17.41f, 20.42f, 17.29f, 21.02f);
                        path.addArc(10f, 10f, 14f, 14f, 270f, -90f);
                        path.cubicTo(10f, 13.02f, 9.9f, 14.51f, 9.74f, 16f);
                        path.moveTo(9.22f, 20f); path.cubicTo(9.10f, 20.68f, 8.86f, 21.34f, 8.65f, 22f);
                        path.moveTo(14f, 13.12f); path.cubicTo(14f, 15.5f, 14f, 19.5f, 13f, 22f);
                        path.moveTo(2f, 16f); path.lineTo(2.05f, 16f);
                        break;
                    case BOT:
                        path.moveTo(12, 3); path.lineTo(12, 6);
                        path.addRoundRect(4.5f, 6, 19.5f, 18.5f, 3.5f, 3.5f, Path.Direction.CW);
                        path.moveTo(2, 11); path.lineTo(4.5f, 11);
                        path.moveTo(19.5f, 11); path.lineTo(22, 11);
                        path.moveTo(9, 15); path.lineTo(15, 15);
                        canvas.drawPath(path, p);
                        p.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(9.2f, 10.8f, 1.3f, p);
                        canvas.drawCircle(14.8f, 10.8f, 1.3f, p);
                        p.setStyle(Paint.Style.STROKE);
                        canvas.restore();
                        return;
                }
                canvas.drawPath(path, p);
                canvas.restore();
            }

            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }
}
