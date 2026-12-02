package com.fasdeq13.airtok.ui;

import com.fasdeq13.airtok.core.Prefs;

public final class UiStyle {

    public final boolean glass;
    public final float cardRadiusDp;
    public final float sheetRadiusDp;
    public final float smallRadiusDp;
    public final float refractDp;
    public final float bevelDp;
    public final float dispersion;
    public final float grain;
    public final float blurDp;
    public final float rimStrokeDp;

    private UiStyle(boolean glass, float cardRadiusDp, float sheetRadiusDp, float smallRadiusDp,
                    float refractDp, float bevelDp, float dispersion, float grain,
                    float blurDp, float rimStrokeDp) {
        this.glass = glass;
        this.cardRadiusDp = cardRadiusDp;
        this.sheetRadiusDp = sheetRadiusDp;
        this.smallRadiusDp = smallRadiusDp;
        this.refractDp = refractDp;
        this.bevelDp = bevelDp;
        this.dispersion = dispersion;
        this.grain = grain;
        this.blurDp = blurDp;
        this.rimStrokeDp = rimStrokeDp;
    }

    public static final UiStyle MATERIAL = new UiStyle(
            false, 24f, 28f, 16f, 0f, 0f, 0f, 0f, 0f, 0f);

    public static final UiStyle LIQUID = new UiStyle(
            true, 26f, 30f, 18f, 30f, 24f, 0.24f, 0.026f, 24f, 1.5f);

    public static UiStyle current() {
        return Prefs.isLiquidGlass() ? LIQUID : MATERIAL;
    }
}
