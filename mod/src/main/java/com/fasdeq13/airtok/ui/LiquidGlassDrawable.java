package com.fasdeq13.airtok.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;

public final class LiquidGlassDrawable extends Drawable {

    private static final String GLASS_AGSL =
            "uniform float2 iRes;\n"
            + "uniform float iRadius;\n"
            + "uniform float iBevel;\n"
            + "uniform float iGrain;\n"
            + "uniform float4 iTint;\n"
            + "uniform float4 iAccent;\n"
            + "float sdBox(float2 p, float2 b, float r) {\n"
            + "    float2 q = abs(p) - b + r;\n"
            + "    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "float hash12(float2 p) {\n"
            + "    float3 p3 = fract(float3(p.xyx) * 0.1031);\n"
            + "    p3 += dot(p3, p3.yzx + 33.33);\n"
            + "    return fract((p3.x + p3.y) * p3.z);\n"
            + "}\n"
            + "half4 main(float2 coord) {\n"
            + "    float2 halfSz = iRes * 0.5;\n"
            + "    float2 p = coord - halfSz;\n"
            + "    float r = min(iRadius, min(halfSz.x, halfSz.y));\n"
            + "    float d = sdBox(p, halfSz, r);\n"
            + "    float cov = clamp(0.5 - d, 0.0, 1.0);\n"
            + "    if (cov <= 0.002) return half4(0.0);\n"
            + "    float2 n = float2(sdBox(p + float2(1.5, 0.0), halfSz, r) - sdBox(p - float2(1.5, 0.0), halfSz, r),\n"
            + "                      sdBox(p + float2(0.0, 1.5), halfSz, r) - sdBox(p - float2(0.0, 1.5), halfSz, r));\n"
            + "    float nLen = max(length(n), 0.0001);\n"
            + "    n /= nLen;\n"
            + "    float edgeT = 1.0 - clamp(-d / max(iBevel, 2.0), 0.0, 1.0);\n"
            + "    float slope = edgeT * edgeT * edgeT;\n"
            + "    float spec = pow(max(dot(n, normalize(float2(-0.62, -0.78))), 0.0), 3.0) * (0.28 + 0.65 * slope);\n"
            + "    float rim = smoothstep(0.55, 1.0, edgeT);\n"
            + "    float diag = sin((coord.x * 0.018 + coord.y * 0.031)) * 0.035 + cos((coord.x * 0.011 - coord.y * 0.021)) * 0.025;\n"
            + "    float n1 = (hash12(floor(coord * 0.85)) - 0.5) * iGrain * 2.2;\n"
            + "    float n2 = (hash12(floor(coord * 2.2)) - 0.5) * iGrain * 1.4;\n"
            + "    float3 baseCol = iTint.rgb * (0.86 + diag) + iAccent.rgb * (0.14 + 0.22 * slope);\n"
            + "    baseCol += float3(spec * 0.85 + rim * 0.42 + n1 + n2);\n"
            + "    baseCol.r += slope * 0.085;\n"
            + "    baseCol.b += slope * 0.115;\n"
            + "    float a = clamp(iTint.a + 0.24 * rim + 0.06 * slope, 0.0, 0.96) * cov;\n"
            + "    return half4(clamp(baseCol, 0.0, 1.0), a);\n"
            + "}\n";

    private final float density;
    private final float radiusPx;
    private final int fillColor;
    private final int accentColor;
    private final boolean heavy;
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private Object runtimeShader;

    public LiquidGlassDrawable(Context ctx, int fillColor, int accentColor, float radiusDp, boolean heavy) {
        this.density = ctx.getResources().getDisplayMetrics().density;
        this.radiusPx = radiusDp * this.density;
        this.fillColor = fillColor;
        this.accentColor = accentColor;
        this.heavy = heavy;

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(Math.max(1.5f, (heavy ? 1.8f : 1.3f) * this.density));
        innerRimPaint.setStyle(Paint.Style.STROKE);
        innerRimPaint.setStrokeWidth(Math.max(1f, 0.9f * this.density));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        rect.set(b);
        float r = Math.min(radiusPx, Math.min(rect.width(), rect.height()) / 2f);

        if (Build.VERSION.SDK_INT >= 33 && canvas.isHardwareAccelerated()) {
            try {
                if (runtimeShader == null) {
                    runtimeShader = new RuntimeShader(GLASS_AGSL);
                }
                RuntimeShader sh = (RuntimeShader) runtimeShader;
                sh.setFloatUniform("iRes", rect.width(), rect.height());
                sh.setFloatUniform("iRadius", r);
                sh.setFloatUniform("iBevel", (heavy ? 28f : 20f) * density);
                sh.setFloatUniform("iGrain", heavy ? 0.042f : 0.024f);
                sh.setFloatUniform("iTint",
                        Color.red(fillColor) / 255f,
                        Color.green(fillColor) / 255f,
                        Color.blue(fillColor) / 255f,
                        heavy ? 0.56f : 0.44f);
                sh.setFloatUniform("iAccent",
                        Color.red(accentColor) / 255f,
                        Color.green(accentColor) / 255f,
                        Color.blue(accentColor) / 255f,
                        1f);
                int save = canvas.save();
                canvas.translate(rect.left, rect.top);
                fillPaint.setShader(sh);
                canvas.drawRoundRect(0f, 0f, rect.width(), rect.height(), r, r, fillPaint);
                fillPaint.setShader(null);
                canvas.restoreToCount(save);
                drawCrispRims(canvas, r);
                return;
            } catch (Throwable ignored) {}
        }

        int base = (fillColor & 0x00FFFFFF) | (heavy ? 0x94000000 : 0x74000000);
        int refracted = Color.argb(heavy ? 195 : 155,
                Math.min(255, Color.red(fillColor) + 46),
                Math.min(255, Color.green(fillColor) + 46),
                Math.min(255, Color.blue(fillColor) + 56));
        fillPaint.setShader(new LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                new int[]{refracted, base, refracted},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, r, r, fillPaint);
        fillPaint.setShader(null);

        sheenPaint.setShader(new LinearGradient(
                rect.left, rect.top, rect.left, rect.top + rect.height() * 0.62f,
                new int[]{0x74FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, r, r, sheenPaint);
        sheenPaint.setShader(null);

        grainPaint.setShader(new RadialGradient(
                rect.left + rect.width() * 0.2f, rect.top + rect.height() * 0.15f,
                Math.max(rect.width(), rect.height()) * 0.85f,
                (accentColor & 0x00FFFFFF) | 0x36000000,
                0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, r, r, grainPaint);
        grainPaint.setShader(null);

        drawCrispRims(canvas, r);
    }

    private void drawCrispRims(Canvas canvas, float r) {
        RectF rimR = new RectF(rect);
        float inset = Math.max(1f, 0.8f * density);
        rimR.inset(inset, inset);
        rimPaint.setShader(new LinearGradient(
                rimR.left, rimR.top, rimR.right, rimR.bottom,
                new int[]{0xECFFFFFF, 0x38FFFFFF, 0x98FFFFFF, 0xC4FFFFFF},
                new float[]{0f, 0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rimR, Math.max(0f, r - inset), Math.max(0f, r - inset), rimPaint);
        rimPaint.setShader(null);

        rimR.inset(1.4f * density, 1.4f * density);
        innerRimPaint.setColor(0x30000000);
        canvas.drawRoundRect(rimR, Math.max(0f, r - 2.2f * density), Math.max(0f, r - 2.2f * density), innerRimPaint);
    }

    @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { fillPaint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
