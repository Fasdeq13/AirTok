package com.fasdeq13.airtok.ui;

import com.fasdeq13.airtok.ai.AiManager;
import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.hooks.BeatHook;
import com.fasdeq13.airtok.hooks.FontsHook;
import com.fasdeq13.airtok.hooks.MassDeleteHook;
import com.fasdeq13.airtok.hooks.RegionData;
import com.fasdeq13.airtok.hooks.StreaksHook;
import com.fasdeq13.airtok.plugins.PluginManager;
import com.fasdeq13.airtok.security.PinLockActivity;

import android.app.Activity;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AlphaAnimation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.fasdeq13.airtok.ui.ColorPickerDialog;
import com.fasdeq13.airtok.ui.CookieAvatarView;
import com.fasdeq13.airtok.ui.FlagDrawable;
import com.fasdeq13.airtok.ui.FontPickerDialog;
import com.fasdeq13.airtok.ui.LiquidGlassDrawable;
import com.fasdeq13.airtok.ui.M3Switch;
import com.fasdeq13.airtok.ui.M3Theme;
import com.fasdeq13.airtok.ui.RegionSheet;
import com.fasdeq13.airtok.ui.SvgIcon;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

public final class SettingsActivity extends Activity {

    private static final int REQ_PICK_FONT = 4103;
    private static final int REQ_PICK_PLUGIN = 4104;
    private static final int REQ_SETUP_PIN = 4105;

    private static final int PAGE_MENU = -1;
    private static final int PAGE_APPEARANCE = 0;
    private static final int PAGE_FEED = 1;
    private static final int PAGE_AI = 2;
    private static final int PAGE_PLUGINS = 3;
    private static final int PAGE_MASS_DELETE = 4;
    private static final int PAGE_SECURITY = 5;
    private static final int PAGE_NOTIFICATIONS = 6;
    private static final int PAGE_ABOUT = 7;

    private static final int[] PRESET_COLORS = new int[] {
            Prefs.DEFAULT_ACCENT, 0xFFFE2C55, 0xFF4F8BFF,
            0xFF2CE5B5, 0xFFFFB74D, 0xFFFF6E6E,
    };

    private M3Theme theme;
    private LinearLayout rootLayout;
    private FrameLayout contentHost;
    private TextView topTitleView;
    private TextView restartBanner;
    private String initialRestartSig;
    private int currentPage = PAGE_MENU;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        if (savedInstanceState != null) {
            currentPage = savedInstanceState.getInt("page", PAGE_MENU);
            initialRestartSig = savedInstanceState.getString("sig", Prefs.restartSignature());
        } else {
            if (getIntent() != null && getIntent().hasExtra("tab")) {
                currentPage = getIntent().getIntExtra("tab", PAGE_MENU);
            }
            initialRestartSig = Prefs.restartSignature();
        }
        buildRoot();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("page", currentPage);
        outState.putString("sig", initialRestartSig);
    }

    @Override
    public void onBackPressed() {
        if (currentPage != PAGE_MENU) {
            openPage(PAGE_MENU, true);
        } else {
            super.onBackPressed();
        }
    }

    private boolean isRestartRequired() {
        return initialRestartSig != null && !initialRestartSig.equals(Prefs.restartSignature());
    }

    private void markRestartNeeded() {
        if (restartBanner != null) {
            restartBanner.setVisibility(isRestartRequired() ? View.VISIBLE : View.GONE);
        }
    }

    private void restartApp() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(launch);
            }
        } catch (Throwable ignored) {}
        finishAffinity();
        System.exit(0);
    }

    private void buildRoot() {
        theme = M3Theme.of(this);
        setupSystemBars();

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        if (Prefs.isLiquidGlassCards()) {
            int ac = theme.primary;
            int c1 = Color.argb(255, Math.min(255, Color.red(theme.background) + (Color.red(ac) >> 3)),
                    Math.min(255, Color.green(theme.background) + (Color.green(ac) >> 3)),
                    Math.min(255, Color.blue(theme.background) + (Color.blue(ac) >> 3)));
            int c2 = Color.argb(255, Math.max(0, Color.red(theme.background) - 6),
                    Math.min(255, Color.green(theme.background) + 12),
                    Math.min(255, Color.blue(theme.background) + 28));
            rootLayout.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{c1, theme.background, c2}));
        } else {
            rootLayout.setBackgroundColor(theme.background);
        }
        rootLayout.setFitsSystemWindows(true);

        View topBar = buildTopBar();
        LinearLayout.LayoutParams tblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (Prefs.isLiquidGlassCards()) {
            tblp.setMargins(M3Theme.dp(this, 14), M3Theme.dp(this, 10),
                    M3Theme.dp(this, 14), M3Theme.dp(this, 4));
        }
        rootLayout.addView(topBar, tblp);

        contentHost = new FrameLayout(this);
        rootLayout.addView(contentHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        restartBanner = new TextView(this);
        restartBanner.setText("Требуется перезапустить мод для применения настроек");
        restartBanner.setTextColor(theme.onPrimary);
        restartBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        restartBanner.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        restartBanner.setGravity(Gravity.CENTER);
        restartBanner.setBackground(M3Theme.ripple(theme.primary, Color.WHITE, M3Theme.dp(this, 16)));
        int bpH = M3Theme.dp(this, 16);
        int bpV = M3Theme.dp(this, 12);
        restartBanner.setPadding(bpH, bpV, bpH, bpV);
        restartBanner.setVisibility(isRestartRequired() ? View.VISIBLE : View.GONE);
        restartBanner.setOnClickListener(v -> restartApp());

        LinearLayout.LayoutParams rblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rblp.setMargins(M3Theme.dp(this, 16), M3Theme.dp(this, 6),
                M3Theme.dp(this, 16), M3Theme.dp(this, 14));
        rootLayout.addView(restartBanner, rblp);

        setContentView(rootLayout);
        openPage(currentPage, false);
        FontsHook.applyToViewTree(rootLayout);
    }

    private void refreshThemeLive() {
        int savedPage = currentPage;
        buildRoot();
        currentPage = savedPage;
        markRestartNeeded();
        openPage(currentPage, false);
        if (rootLayout != null) {
            AlphaAnimation fade = new AlphaAnimation(0.5f, 1f);
            fade.setDuration(240);
            fade.setInterpolator(new DecelerateInterpolator());
            rootLayout.startAnimation(fade);
        }
    }

    private void setupSystemBars() {
        Window w = getWindow();
        if (w == null) return;
        w.setStatusBarColor(theme.background);
        w.setNavigationBarColor(theme.background);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (!theme.dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        if (Prefs.isLiquidGlassCards()) {
            bar.setBackground(M3Theme.card(this, theme.surfaceContainerHigh, theme.primary, 24f, true));
            int pH = M3Theme.dp(this, 14);
            int pV = M3Theme.dp(this, 11);
            bar.setPadding(pH, pV, pH, pV);
        } else {
            int pH = M3Theme.dp(this, 16);
            int pV = M3Theme.dp(this, 14);
            bar.setPadding(pH, pV, pH, pV);
        }

        FrameLayout backWrap = new FrameLayout(this);
        backWrap.setBackground(M3Theme.ripple(Color.TRANSPARENT, theme.primary, M3Theme.dp(this, 20)));
        ImageView backIv = new ImageView(this);
        backIv.setImageDrawable(SvgIcon.of(this, SvgIcon.BACK, theme.onSurface));
        backWrap.addView(backIv, new FrameLayout.LayoutParams(
                M3Theme.dp(this, 24), M3Theme.dp(this, 24), Gravity.CENTER));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 40), M3Theme.dp(this, 40));
        blp.rightMargin = M3Theme.dp(this, 8);
        backWrap.setOnClickListener(v -> onBackPressed());
        bar.addView(backWrap, blp);

        topTitleView = new TextView(this);
        topTitleView.setText("Настройки AirTok");
        topTitleView.setTextColor(theme.onSurface);
        topTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        topTitleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        bar.addView(topTitleView);
        return bar;
    }

    private String pageTitle(int page) {
        switch (page) {
            case PAGE_APPEARANCE: return "Оформление";
            case PAGE_FEED: return "Лента и Видео";
            case PAGE_AI: return "ИИ";
            case PAGE_PLUGINS: return "Плагины";
            case PAGE_MASS_DELETE: return "Массовое удаление";
            case PAGE_SECURITY: return "Безопасность";
            case PAGE_NOTIFICATIONS: return "Уведомления";
            case PAGE_ABOUT: return "О проекте";
            default: return "Настройки AirTok";
        }
    }

    private void openPage(int page, boolean animate) {
        currentPage = page;
        if (topTitleView != null) {
            topTitleView.setText(pageTitle(page));
        }

        contentHost.removeAllViews();
        View view;
        switch (page) {
            case PAGE_APPEARANCE: view = buildAppearancePage(); break;
            case PAGE_FEED: view = buildFeedPage(); break;
            case PAGE_AI: view = buildAiPage(); break;
            case PAGE_PLUGINS: view = buildPluginsPage(); break;
            case PAGE_MASS_DELETE: view = buildMassDeletePage(); break;
            case PAGE_SECURITY: view = buildSecurityPage(); break;
            case PAGE_NOTIFICATIONS: view = buildNotificationsPage(); break;
            case PAGE_ABOUT: view = buildAboutPage(); break;
            default: view = buildMainMenuPage(); break;
        }
        if (animate) {
            AnimationSet anim = new AnimationSet(true);
            anim.setInterpolator(new DecelerateInterpolator(1.5f));
            anim.setDuration(190L);
            anim.addAnimation(new AlphaAnimation(0f, 1f));
            anim.addAnimation(new TranslateAnimation(0, 0, M3Theme.dp(this, 10), 0));
            view.startAnimation(anim);
        }
        contentHost.addView(view);
        FontsHook.applyToViewTree(contentHost);
    }

    private View buildMainMenuPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 6), pad, M3Theme.dp(this, 24));

        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        int cp = M3Theme.dp(this, 6);
        group.setPadding(cp, cp, cp, cp);

        group.addView(buildCategoryRow(SvgIcon.PALETTE, "Оформление",
                "Цвета, Liquid Glass, шрифт", PAGE_APPEARANCE));
        group.addView(buildInnerDivider());
        group.addView(buildCategoryRow(SvgIcon.VIDEO, "Лента и Видео",
                "Регион, пропуск рекламы, автосерия", PAGE_FEED));
        group.addView(buildInnerDivider());
        group.addView(buildCategoryRow(SvgIcon.BOT, "ИИ",
                "OpenAI, OpenAI-подобный, Gemini, Claude", PAGE_AI));
        group.addView(buildInnerDivider());
        group.addView(buildCategoryRow(SvgIcon.PLUG, "Плагины",
                "Установка и управление модулями .mtp", PAGE_PLUGINS));
        group.addView(buildInnerDivider());
        group.addView(buildCategoryRow(SvgIcon.TRASH, "Массовое удаление",
                "Очистка сохранённых, репостов и лайков", PAGE_MASS_DELETE));
        group.addView(buildInnerDivider());
        group.addView(buildCategoryRow(SvgIcon.LOCK, "Безопасность",
                "PIN-код, удалённые сообщения, призрак", PAGE_SECURITY));
        group.addView(buildInnerDivider());
        group.addView(buildCategoryRow(SvgIcon.CHECK, "Уведомления",
                "Выборочное отключение пушей TikTok", PAGE_NOTIFICATIONS));
        group.addView(buildInnerDivider());
        group.addView(buildCategoryRow(SvgIcon.INFO, "О проекте",
                "Автор, ссылки и полный сброс настроек", PAGE_ABOUT));

        list.addView(group, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.addView(list);
        return scroll;
    }

    private View buildCategoryRow(int iconKind, String titleStr, String subStr, int targetPage) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(M3Theme.ripple(Color.TRANSPARENT, theme.primary, M3Theme.dp(this, 18)));
        row.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 14),
                M3Theme.dp(this, 14), M3Theme.dp(this, 14));

        FrameLayout iconBg = new FrameLayout(this);
        iconBg.setBackground(M3Theme.rounded(theme.secondaryContainer, M3Theme.dp(this, 14)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(SvgIcon.of(this, iconKind, theme.onSecondaryContainer));
        iconBg.addView(iv, new FrameLayout.LayoutParams(
                M3Theme.dp(this, 20), M3Theme.dp(this, 20), Gravity.CENTER));
        LinearLayout.LayoutParams iblp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 42), M3Theme.dp(this, 42));
        iblp.rightMargin = M3Theme.dp(this, 14);
        row.addView(iconBg, iblp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(titleStr);
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        texts.addView(title);

        TextView sub = new TextView(this);
        sub.setText(subStr);
        sub.setTextColor(theme.onSurfaceVariant);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chev = new ImageView(this);
        chev.setImageDrawable(SvgIcon.of(this, SvgIcon.CHEVRON, theme.onSurfaceVariant));
        row.addView(chev, new LinearLayout.LayoutParams(M3Theme.dp(this, 20), M3Theme.dp(this, 20)));

        row.setOnClickListener(v -> openPage(targetPage, true));
        return row;
    }

    private View buildResetCircle(Runnable onReset) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackground(M3Theme.ripple(theme.surfaceContainerHigh, theme.primary, M3Theme.dp(this, 16)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(SvgIcon.of(this, SvgIcon.RESET, theme.onSurfaceVariant));
        wrap.addView(iv, new FrameLayout.LayoutParams(
                M3Theme.dp(this, 18), M3Theme.dp(this, 18), Gravity.CENTER));
        wrap.setOnClickListener(v -> {
            v.setEnabled(false);
            iv.animate()
                    .rotationBy(-360f)
                    .setDuration(260)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
            v.animate()
                    .scaleX(0.86f)
                    .scaleY(0.86f)
                    .setDuration(110)
                    .withEndAction(() -> v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(120)
                            .start())
                    .start();
            v.postDelayed(() -> {
                v.setEnabled(true);
                onReset.run();
            }, 220);
        });
        return wrap;
    }

    private View buildAppearancePage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));

        LinearLayout accentCard = new LinearLayout(this);
        accentCard.setOrientation(LinearLayout.VERTICAL);
        accentCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        accentCard.setPadding(M3Theme.dp(this, 18), M3Theme.dp(this, 16),
                M3Theme.dp(this, 18), M3Theme.dp(this, 12));

        LinearLayout accentHeader = new LinearLayout(this);
        accentHeader.setOrientation(LinearLayout.HORIZONTAL);
        accentHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ahlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ahlp.bottomMargin = M3Theme.dp(this, 14);

        TextView accentTitle = new TextView(this);
        accentTitle.setText("Акцентный цвет");
        accentTitle.setTextColor(theme.onSurface);
        accentTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        accentTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        accentHeader.addView(accentTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        accentHeader.addView(buildResetCircle(() -> {
            Prefs.setSystemAccent(false);
            Prefs.setAccentColor(Prefs.DEFAULT_ACCENT);
            markRestartNeeded();
            refreshThemeLive();
        }), new LinearLayout.LayoutParams(M3Theme.dp(this, 32), M3Theme.dp(this, 32)));
        accentCard.addView(accentHeader, ahlp);

        LinearLayout swatchRow = new LinearLayout(this);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        swatchRow.setGravity(Gravity.CENTER_VERTICAL);

        int currentAccent = Prefs.getAccentColor();
        boolean isPreset = false;
        for (int c : PRESET_COLORS) {
            if ((c & 0x00FFFFFF) == (currentAccent & 0x00FFFFFF)) {
                isPreset = true;
                break;
            }
        }
        for (int c : PRESET_COLORS) {
            boolean selected = !Prefs.isSystemAccent()
                    && (c & 0x00FFFFFF) == (currentAccent & 0x00FFFFFF);
            View sw = buildColorSwatch(c, false, selected);
            sw.setOnClickListener(v -> {
                v.setEnabled(false);
                v.animate()
                        .scaleX(1.18f)
                        .scaleY(1.18f)
                        .setDuration(110)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> {
                            Prefs.setSystemAccent(false);
                            Prefs.setAccentColor(c);
                            markRestartNeeded();
                            refreshThemeLive();
                        })
                        .start();
            });
            swatchRow.addView(sw, new LinearLayout.LayoutParams(0, M3Theme.dp(this, 42), 1f));
        }

        View rainbow = buildColorSwatch(currentAccent, true, !Prefs.isSystemAccent() && !isPreset);
        rainbow.setOnClickListener(v -> ColorPickerDialog.show(this, theme, Prefs.getAccentColor(), picked -> {
            Prefs.setSystemAccent(false);
            Prefs.setAccentColor(picked);
            markRestartNeeded();
            refreshThemeLive();
        }));
        swatchRow.addView(rainbow, new LinearLayout.LayoutParams(0, M3Theme.dp(this, 42), 1f));
        accentCard.addView(swatchRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View sysDiv = buildInnerDivider();
        LinearLayout.LayoutParams sdl = (LinearLayout.LayoutParams) sysDiv.getLayoutParams();
        sdl.topMargin = M3Theme.dp(this, 12);
        accentCard.addView(sysDiv);
        accentCard.addView(buildSwitchRow("Цвет из системы (Material You)", Prefs.isSystemAccent(), v -> {
            Prefs.setSystemAccent(v);
            markRestartNeeded();
            refreshThemeLive();
        }));

        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aclp.bottomMargin = M3Theme.dp(this, 14);
        list.addView(buildUiStyleCard(), aclp);
        list.addView(accentCard, aclp);

        LinearLayout waveCard = new LinearLayout(this);
        waveCard.setOrientation(LinearLayout.VERTICAL);
        waveCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        int cp = M3Theme.dp(this, 6);
        waveCard.setPadding(cp, cp, cp, cp);
        waveCard.addView(buildSwitchRow("Волнистая полоса прогресса", Prefs.isWaveSeekbar(), v -> {
            Prefs.setWaveSeekbar(v);
            markRestartNeeded();
        }));
        list.addView(waveCard, aclp);

        LinearLayout fontCard = new LinearLayout(this);
        fontCard.setOrientation(LinearLayout.HORIZONTAL);
        fontCard.setGravity(Gravity.CENTER_VERTICAL);
        fontCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        fontCard.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 14),
                M3Theme.dp(this, 16), M3Theme.dp(this, 14));

        LinearLayout addBtn = new LinearLayout(this);
        addBtn.setOrientation(LinearLayout.HORIZONTAL);
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setBackground(M3Theme.ripple(theme.primaryContainer, theme.primary, M3Theme.dp(this, 16)));
        addBtn.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 9),
                M3Theme.dp(this, 14), M3Theme.dp(this, 9));

        ImageView plusIv = new ImageView(this);
        plusIv.setImageDrawable(SvgIcon.of(this, SvgIcon.PLUS, theme.onPrimaryContainer));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 18), M3Theme.dp(this, 18));
        plp.rightMargin = M3Theme.dp(this, 6);
        addBtn.addView(plusIv, plp);

        TextView addTxt = new TextView(this);
        addTxt.setText("Добавить");
        addTxt.setTextColor(theme.onPrimaryContainer);
        addTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        addTxt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        addBtn.addView(addTxt);

        addBtn.setOnClickListener(v -> FontPickerDialog.showAddMenu(this, theme, new FontPickerDialog.Callback() {
            @Override
            public void onPickCustomFile() {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQ_PICK_FONT);
            }

            @Override
            public void onFontChanged() {
                markRestartNeeded();
                refreshThemeLive();
            }
        }));

        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ablp.rightMargin = M3Theme.dp(this, 12);
        fontCard.addView(addBtn, ablp);

        TextView fontLabel = new TextView(this);
        fontLabel.setText("Шрифт");
        fontLabel.setTextColor(theme.onSurface);
        fontLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        fontLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        fontCard.addView(fontLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        fontCard.addView(buildResetCircle(() -> {
            Prefs.setFont("default", "");
            markRestartNeeded();
            refreshThemeLive();
        }), new LinearLayout.LayoutParams(M3Theme.dp(this, 32), M3Theme.dp(this, 32)));

        list.addView(fontCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.addView(list);
        return scroll;
    }

    private View buildColorSwatch(int color, boolean rainbow, boolean selected) {
        return new View(this) {
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();

            @Override
            protected void onDraw(Canvas canvas) {
                float w = getWidth(), h = getHeight();
                float cx = w / 2f, cy = h / 2f;
                float size = Math.min(w, h);

                if (rainbow) {
                    fill.setShader(new SweepGradient(cx, cy, new int[]{
                            0xFFFF3B30, 0xFFFFCC00, 0xFF34C759,
                            0xFF00C7BE, 0xFF007AFF, 0xFFAF52DE, 0xFFFF3B30
                    }, null));
                } else {
                    fill.setShader(null);
                    fill.setColor(color);
                }

                if (selected) {
                    float baseR = size * 0.40f;
                    float amp = size * 0.055f;
                    path.reset();
                    for (int i = 0; i <= 72; i++) {
                        double a = 2.0 * Math.PI * i / 72.0;
                        double r = baseR + amp * Math.cos(10 * a);
                        float x = (float) (cx + r * Math.cos(a));
                        float y = (float) (cy + r * Math.sin(a));
                        if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    }
                    path.close();
                    canvas.drawPath(path, fill);

                    ring.setStyle(Paint.Style.STROKE);
                    ring.setStrokeWidth(M3Theme.dp(getContext(), 2.5f));
                    ring.setColor(theme.onSurface);
                    canvas.drawPath(path, ring);
                } else {
                    canvas.drawCircle(cx, cy, size * 0.34f, fill);
                }
            }
        };
    }

    private View buildUiStyleCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        card.setPadding(M3Theme.dp(this, 18), M3Theme.dp(this, 16),
                M3Theme.dp(this, 18), M3Theme.dp(this, 16));

        TextView title = new TextView(this);
        title.setText("Стиль интерфейса");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = M3Theme.dp(this, 12);
        card.addView(title, tlp);

        FrameLayout stage = new FrameLayout(this);
        GradientDrawable bgGrad = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF6B38FB, theme.primary, 0xFF00D2B8, 0xFFFF3E7F});
        bgGrad.setCornerRadius(M3Theme.dp(this, 22));
        stage.setBackground(bgGrad);
        int sp = M3Theme.dp(this, 10);
        stage.setPadding(sp, sp, sp, sp);

        LinearLayout pair = new LinearLayout(this);
        pair.setOrientation(LinearLayout.HORIZONTAL);
        pair.setGravity(Gravity.CENTER_VERTICAL);

        boolean glassOn = Prefs.isLiquidGlass();

        LinearLayout matOpt = new LinearLayout(this);
        matOpt.setOrientation(LinearLayout.VERTICAL);
        matOpt.setGravity(Gravity.CENTER);
        matOpt.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 14),
                M3Theme.dp(this, 12), M3Theme.dp(this, 14));
        GradientDrawable matBg = M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(this, 18));
        if (!glassOn) matBg.setStroke(M3Theme.dp(this, 2), theme.primary);
        matOpt.setBackground(matBg);

        TextView matName = new TextView(this);
        matName.setText("Обычный");
        matName.setTextColor(theme.onSurface);
        matName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        matName.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        matOpt.addView(matName);

        TextView matSub = new TextView(this);
        matSub.setText(!glassOn ? "Выбран" : "Material 3");
        matSub.setTextColor(!glassOn ? theme.primary : theme.onSurfaceVariant);
        matSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        matOpt.addView(matSub);

        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                0, M3Theme.dp(this, 78), 1f);
        mlp.rightMargin = M3Theme.dp(this, 8);
        matOpt.setOnClickListener(v -> {
            if (Prefs.isLiquidGlass()) {
                Prefs.setLiquidGlass(false);
                markRestartNeeded();
                refreshThemeLive();
            }
        });
        pair.addView(matOpt, mlp);

        LinearLayout glassOpt = new LinearLayout(this);
        glassOpt.setOrientation(LinearLayout.VERTICAL);
        glassOpt.setGravity(Gravity.CENTER);
        glassOpt.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 14),
                M3Theme.dp(this, 12), M3Theme.dp(this, 14));
        glassOpt.setBackground(new LiquidGlassDrawable(
                this, theme.surfaceContainerHigh, theme.primary, 18f, true));

        TextView glassName = new TextView(this);
        glassName.setText("Liquid Glass");
        glassName.setTextColor(0xFFFFFFFF);
        glassName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        glassName.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        glassName.setShadowLayer(4f, 0f, 1f, 0x80000000);
        glassOpt.addView(glassName);

        TextView glassSub = new TextView(this);
        glassSub.setText(glassOn ? "Выбран" : "Плотное стекло");
        glassSub.setTextColor(glassOn ? theme.primary : 0xE6FFFFFF);
        glassSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        glassSub.setShadowLayer(3f, 0f, 1f, 0x80000000);
        glassOpt.addView(glassSub);

        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                0, M3Theme.dp(this, 78), 1f);
        glassOpt.setOnClickListener(v -> {
            if (!Prefs.isLiquidGlass()) {
                Prefs.setLiquidGlass(true);
                markRestartNeeded();
                refreshThemeLive();
            }
        });
        pair.addView(glassOpt, glp);

        stage.addView(pair, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (glassOn) {
            View div = buildInnerDivider();
            LinearLayout.LayoutParams dlp = (LinearLayout.LayoutParams) div.getLayoutParams();
            dlp.topMargin = M3Theme.dp(this, 12);
            dlp.bottomMargin = M3Theme.dp(this, 4);
            card.addView(div);

            card.addView(buildSwitchRow("Нижняя панель вкладок", Prefs.isLiquidGlassTabBar(), v -> {
                Prefs.setLiquidGlassTabBar(v);
                markRestartNeeded();
            }));
            card.addView(buildInnerDivider());
            card.addView(buildSwitchRow("Карточки и меню AirTok", Prefs.isLiquidGlassCards(), v -> {
                Prefs.setLiquidGlassCards(v);
                markRestartNeeded();
                refreshThemeLive();
            }));
            card.addView(buildInnerDivider());
            card.addView(buildSwitchRow("Кнопка ИИ и элементы", Prefs.isLiquidGlassButtons(), v -> {
                Prefs.setLiquidGlassButtons(v);
                markRestartNeeded();
            }));
        }

        return card;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SETUP_PIN) {
            openPage(PAGE_SECURITY, false);
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (requestCode == REQ_PICK_FONT) {
            try {
                File dir = new File(getFilesDir(), "airtok_fonts");
                if (!dir.exists()) dir.mkdirs();
                File dst = new File(dir, "custom.ttf");
                try (InputStream is = getContentResolver().openInputStream(uri);
                     FileOutputStream os = new FileOutputStream(dst)) {
                    if (is == null) return;
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
                }
                Typeface.createFromFile(dst);
                Prefs.setFont("custom", dst.getAbsolutePath());
                markRestartNeeded();
                refreshThemeLive();
            } catch (Throwable ignored) {}
        } else if (requestCode == REQ_PICK_PLUGIN) {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is != null) {
                    PluginManager.installFromStream(this, is);
                    Toast.makeText(this, "Плагин добавлен", Toast.LENGTH_SHORT).show();
                    markRestartNeeded();
                    openPage(PAGE_PLUGINS, true);
                }
            } catch (Throwable t) {
                Toast.makeText(this, "Ошибка: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private View buildFeedPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));

        LinearLayout regionCard = new LinearLayout(this);
        regionCard.setOrientation(LinearLayout.VERTICAL);
        regionCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        int cp = M3Theme.dp(this, 6);
        regionCard.setPadding(cp, cp, cp, cp);

        regionCard.addView(buildSwitchRow("Менять регион", Prefs.isRegionSpoofEnabled(), v -> {
            Prefs.setRegionSpoofEnabled(v);
            markRestartNeeded();
        }));
        regionCard.addView(buildInnerDivider());
        regionCard.addView(buildRegionButton());

        LinearLayout.LayoutParams rclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rclp.bottomMargin = M3Theme.dp(this, 14);
        list.addView(regionCard, rclp);

        LinearLayout feedCard = new LinearLayout(this);
        feedCard.setOrientation(LinearLayout.VERTICAL);
        feedCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        feedCard.setPadding(cp, cp, cp, cp);

        feedCard.addView(buildSwitchRow("Скачивание без водяных знаков", Prefs.isNoWatermark(), v -> {
            Prefs.setNoWatermark(v);
            markRestartNeeded();
        }));
        feedCard.addView(buildInnerDivider());
        feedCard.addView(buildSwitchRow("Пропуск рекламы", Prefs.isSponsorBlock(), Prefs::setSponsorBlock));
        feedCard.addView(buildInnerDivider());
        feedCard.addView(buildSwitchRow("Скрывать трансляции (LIVE)", Prefs.isHideLive(), v -> {
            Prefs.setHideLive(v);
            markRestartNeeded();
        }));
        feedCard.addView(buildInnerDivider());
        feedCard.addView(buildSwitchRow("Скрывать фото-посты", Prefs.isHidePhoto(), v -> {
            Prefs.setHidePhoto(v);
            markRestartNeeded();
        }));
        feedCard.addView(buildInnerDivider());
        feedCard.addView(buildSwitchRow("Вибрация в такт видео", Prefs.isBeatVibration(), v -> {
            Prefs.setBeatVibration(v);
            if (!v) BeatHook.stop();
        }));
        feedCard.addView(buildInnerDivider());
        feedCard.addView(buildSwitchRow("Дата публикации видео", Prefs.isShowVideoDate(), v -> {
            Prefs.setShowVideoDate(v);
            markRestartNeeded();
        }));
        feedCard.addView(buildInnerDivider());
        feedCard.addView(buildSwitchRow("Возврат отключённого звука", Prefs.isRestoreSound(), v -> {
            Prefs.setRestoreSound(v);
            markRestartNeeded();
        }));
        feedCard.addView(buildInnerDivider());
        feedCard.addView(buildSwitchRow("Без повторов в ленте", Prefs.isNoRepeats(), v -> {
            Prefs.setNoRepeats(v);
            markRestartNeeded();
        }));
        list.addView(feedCard, rclp);

        LinearLayout streakCard = new LinearLayout(this);
        streakCard.setOrientation(LinearLayout.VERTICAL);
        streakCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        streakCard.setPadding(cp, cp, cp, cp);

        final LinearLayout streakSub = new LinearLayout(this);
        streakSub.setOrientation(LinearLayout.VERTICAL);
        streakSub.setVisibility(Prefs.isAutoStreak() ? View.VISIBLE : View.GONE);

        streakCard.addView(buildSwitchRow("Автопродление серии", Prefs.isAutoStreak(), on -> {
            Prefs.setAutoStreak(on);
            streakSub.setVisibility(on ? View.VISIBLE : View.GONE);
            StreaksHook.sync();
            if (on) {
                StreaksHook.requestBatteryExemption(this);
            }
        }));

        streakSub.addView(buildInnerDivider());
        streakSub.addView(buildStreakTimeRow());
        streakSub.addView(buildInnerDivider());
        streakSub.addView(buildStreakStickerRow());
        streakCard.addView(streakSub);

        list.addView(streakCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.addView(list);
        return scroll;
    }

    private View buildStreakTimeRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(M3Theme.ripple(Color.TRANSPARENT, theme.primary, M3Theme.dp(this, 18)));
        row.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 14),
                M3Theme.dp(this, 14), M3Theme.dp(this, 14));

        TextView label = new TextView(this);
        label.setText("Время отправки");
        label.setTextColor(theme.onSurface);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView val = new TextView(this);
        val.setText(StreaksHook.formatTime(Prefs.getStreakMinute()));
        val.setTextColor(theme.primary);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        val.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(val);

        row.setOnClickListener(v -> {
            int cur = Prefs.getStreakMinute();
            new TimePickerDialog(this, (view, hourOfDay, minute) -> {
                int total = hourOfDay * 60 + minute;
                Prefs.setStreakMinute(total);
                val.setText(StreaksHook.formatTime(total));
                StreaksHook.sync();
            }, cur / 60, cur % 60, true).show();
        });
        return row;
    }

    private View buildStreakStickerRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(M3Theme.ripple(Color.TRANSPARENT, theme.primary, M3Theme.dp(this, 18)));
        row.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 14),
                M3Theme.dp(this, 14), M3Theme.dp(this, 14));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView label = new TextView(this);
        label.setText("Стикер для серии");
        label.setTextColor(theme.onSurface);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        col.addView(label);

        final TextView sub = new TextView(this);
        String cur = Prefs.getStreakSticker();
        sub.setText(cur == null || cur.isEmpty() ? "Огонёк TikTok (по умолчанию)" : ("Выбран: " + cur));
        sub.setTextColor(theme.primary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        col.addView(sub);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chev = new ImageView(this);
        chev.setImageDrawable(SvgIcon.of(this, SvgIcon.CHEVRON, theme.onSurfaceVariant));
        row.addView(chev, new LinearLayout.LayoutParams(M3Theme.dp(this, 20), M3Theme.dp(this, 20)));

        row.setOnClickListener(v -> showStickerPickerDialog(chosen ->
                sub.setText(chosen.id.isEmpty() ? "Огонёк TikTok (по умолчанию)" : ("Выбран: " + chosen.label))));
        return row;
    }

    private void showStickerPickerDialog(java.util.function.Consumer<StreaksHook.StickerChoice> onPick) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 28f, true));
        int p = M3Theme.dp(this, 20);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("Стикеры TikTok");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Сканирую сохранённые стикеры...");
        hint.setTextColor(theme.onSurfaceVariant);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = M3Theme.dp(this, 4);
        hlp.bottomMargin = M3Theme.dp(this, 12);
        root.addView(hint, hlp);

        ScrollView scroll = new ScrollView(this);
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listBox);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(this, 320)));

        new Thread(() -> {
            List<StreaksHook.StickerChoice> items = StreaksHook.scanStickers(this);
            runOnUiThread(() -> {
                hint.setText("Найдено вариантов: " + items.size());
                String cur = Prefs.getStreakSticker();
                for (StreaksHook.StickerChoice item : items) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    boolean sel = item.id.equals(cur == null ? "" : cur);
                    row.setBackground(M3Theme.ripple(
                            sel ? theme.secondaryContainer : theme.surfaceContainerHigh,
                            theme.primary, M3Theme.dp(this, 16)));
                    row.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 10),
                            M3Theme.dp(this, 12), M3Theme.dp(this, 10));

                    ImageView iv = new ImageView(this);
                    Bitmap bmp = item.loadThumb();
                    if (bmp != null) {
                        iv.setImageBitmap(bmp);
                    } else {
                        iv.setImageDrawable(SvgIcon.of(this, SvgIcon.VIDEO, theme.primary));
                    }
                    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                            M3Theme.dp(this, 38), M3Theme.dp(this, 38));
                    ilp.rightMargin = M3Theme.dp(this, 12);
                    row.addView(iv, ilp);

                    TextView tv = new TextView(this);
                    tv.setText(item.label);
                    tv.setTextColor(theme.onSurface);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                    row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    row.setOnClickListener(v -> {
                        Prefs.setStreakSticker(item.id);
                        onPick.accept(item);
                        d.dismiss();
                    });

                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = M3Theme.dp(this, 8);
                    listBox.addView(row, rlp);
                }
            });
        }).start();

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.90f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private View buildAiPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));

        LinearLayout addCard = new LinearLayout(this);
        addCard.setOrientation(LinearLayout.HORIZONTAL);
        addCard.setGravity(Gravity.CENTER);
        addCard.setBackground(M3Theme.ripple(theme.primaryContainer, theme.primary, M3Theme.dp(this, 22)));
        addCard.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 14),
                M3Theme.dp(this, 16), M3Theme.dp(this, 14));

        ImageView plus = new ImageView(this);
        plus.setImageDrawable(SvgIcon.of(this, SvgIcon.PLUS, theme.onPrimaryContainer));
        LinearLayout.LayoutParams pilp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 20), M3Theme.dp(this, 20));
        pilp.rightMargin = M3Theme.dp(this, 8);
        addCard.addView(plus, pilp);

        TextView addTxt = new TextView(this);
        addTxt.setText("Добавить модель или ключ ИИ");
        addTxt.setTextColor(theme.onPrimaryContainer);
        addTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        addTxt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        addCard.addView(addTxt);
        addCard.setOnClickListener(v -> showAddAiDialog());

        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aclp.bottomMargin = M3Theme.dp(this, 14);
        list.addView(addCard, aclp);

        LinearLayout toggleCard = new LinearLayout(this);
        toggleCard.setOrientation(LinearLayout.VERTICAL);
        toggleCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        int tcp = M3Theme.dp(this, 6);
        toggleCard.setPadding(tcp, tcp, tcp, tcp);
        toggleCard.addView(buildSwitchRow("Скрыть кнопку ИИ у видео", Prefs.isHideAiButton(), v -> {
            Prefs.setHideAiButton(v);
            Toast.makeText(this, v ? "Кнопка ИИ скрыта" : "Кнопка ИИ включена", Toast.LENGTH_SHORT).show();
        }));
        LinearLayout.LayoutParams tclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tclp.bottomMargin = M3Theme.dp(this, 14);
        list.addView(toggleCard, tclp);

        List<AiManager.Entry> entries = AiManager.list(this);
        if (entries.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 28f, true));
            empty.setPadding(M3Theme.dp(this, 22), M3Theme.dp(this, 36),
                    M3Theme.dp(this, 22), M3Theme.dp(this, 36));

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(SvgIcon.of(this, SvgIcon.BOT, theme.primary));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    M3Theme.dp(this, 52), M3Theme.dp(this, 52));
            ilp.bottomMargin = M3Theme.dp(this, 12);
            empty.addView(iv, ilp);

            TextView tv = new TextView(this);
            tv.setText("Добавьте OpenAI, OpenAI-подобный, Gemini, Claude или локальную модель — рядом с видео появится кнопка ИИ-пересказа.");
            tv.setTextColor(theme.onSurfaceVariant);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setGravity(Gravity.CENTER);
            empty.addView(tv);
            list.addView(empty);
        } else {
            for (int i = 0; i < entries.size(); i++) {
                final int idx = i;
                AiManager.Entry e = entries.get(i);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 22f, true));
                row.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 14),
                        M3Theme.dp(this, 14), M3Theme.dp(this, 14));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView t = new TextView(this);
                t.setText(e.title() + (i == 0 ? " (Активная)" : ""));
                t.setTextColor(theme.onSurface);
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                info.addView(t);

                TextView sub = new TextView(this);
                sub.setText(e.model);
                sub.setTextColor(theme.onSurfaceVariant);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                info.addView(sub);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView del = new TextView(this);
                del.setText("Удалить");
                del.setTextColor(0xFFFF6E6E);
                del.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                del.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                del.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 8),
                        M3Theme.dp(this, 12), M3Theme.dp(this, 8));
                del.setOnClickListener(v -> {
                    AiManager.removeAt(this, idx);
                    openPage(PAGE_AI, false);
                });
                row.addView(del);

                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = M3Theme.dp(this, 10);
                list.addView(row, rlp);
            }
        }

        scroll.addView(list);
        return scroll;
    }

    private void showAddAiDialog() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 28f, true));
        int p = M3Theme.dp(this, 20);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("Добавить провайдера ИИ");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);

        String[] keys = {
                AiManager.PROV_OPENAI, AiManager.PROV_CUSTOM,
                AiManager.PROV_GEMINI, AiManager.PROV_CLAUDE
        };
        String[] labels = {
                "OpenAI", "OpenAI-подобный", "Gemini", "Claude"
        };

        final int[] chosenIdx = {-1};
        final TextView[] pills = new TextView[keys.length];

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout pillRow = new LinearLayout(this);
        pillRow.setOrientation(LinearLayout.HORIZONTAL);
        pillRow.setPadding(0, M3Theme.dp(this, 14), 0, M3Theme.dp(this, 10));

        final LinearLayout apiBox = new LinearLayout(this);
        apiBox.setOrientation(LinearLayout.VERTICAL);
        final EditText baseUrlEt = new EditText(this);
        baseUrlEt.setHint("Base URL (например https://api.groq.com/openai/v1)");
        baseUrlEt.setTextColor(theme.onSurface);
        baseUrlEt.setHintTextColor(theme.onSurfaceVariant);
        baseUrlEt.setBackground(M3Theme.rounded(theme.surfaceContainerHigh, M3Theme.dp(this, 14)));
        baseUrlEt.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 10),
                M3Theme.dp(this, 12), M3Theme.dp(this, 10));
        baseUrlEt.setVisibility(View.GONE);
        LinearLayout.LayoutParams etlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etlp.bottomMargin = M3Theme.dp(this, 8);
        apiBox.addView(baseUrlEt, etlp);

        final EditText keyEt = new EditText(this);
        keyEt.setHint("API ключ");
        keyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        keyEt.setTextColor(theme.onSurface);
        keyEt.setHintTextColor(theme.onSurfaceVariant);
        keyEt.setBackground(M3Theme.rounded(theme.surfaceContainerHigh, M3Theme.dp(this, 14)));
        keyEt.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 10),
                M3Theme.dp(this, 12), M3Theme.dp(this, 10));
        apiBox.addView(keyEt, etlp);

        final LinearLayout modelsWrap = new LinearLayout(this);
        modelsWrap.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < keys.length; i++) {
            if (AiManager.hasProvider(this, keys[i])) continue;
            final int idx = i;
            if (chosenIdx[0] < 0) chosenIdx[0] = i;
            TextView chip = new TextView(this);
            chip.setText(labels[i]);
            chip.setSingleLine(true);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 8),
                    M3Theme.dp(this, 14), M3Theme.dp(this, 8));
            boolean sel = chosenIdx[0] == idx;
            chip.setBackground(M3Theme.rounded(sel ? theme.primary : theme.surfaceContainerHigh, M3Theme.dp(this, 16)));
            chip.setTextColor(sel ? theme.onPrimary : theme.onSurface);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = M3Theme.dp(this, 8);
            chip.setOnClickListener(v -> {
                chosenIdx[0] = idx;
                for (int k = 0; k < pills.length; k++) {
                    if (pills[k] == null) continue;
                    boolean s = k == idx;
                    pills[k].setBackground(M3Theme.rounded(s ? theme.primary : theme.surfaceContainerHigh, M3Theme.dp(this, 16)));
                    pills[k].setTextColor(s ? theme.onPrimary : theme.onSurface);
                }
                baseUrlEt.setVisibility(AiManager.PROV_CUSTOM.equals(keys[idx]) ? View.VISIBLE : View.GONE);
                modelsWrap.removeAllViews();
            });
            pills[i] = chip;
            pillRow.addView(chip, clp);
        }

        if (chosenIdx[0] < 0) {
            Toast.makeText(this, "Все доступные провайдеры уже добавлены", Toast.LENGTH_SHORT).show();
            return;
        }
        baseUrlEt.setVisibility(AiManager.PROV_CUSTOM.equals(keys[chosenIdx[0]]) ? View.VISIBLE : View.GONE);

        hsv.addView(pillRow);
        root.addView(hsv);
        root.addView(apiBox);

        TextView actionBtn = new TextView(this);
        actionBtn.setText("Загрузить список моделей");
        actionBtn.setGravity(Gravity.CENTER);
        actionBtn.setTextColor(theme.onPrimary);
        actionBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        actionBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        actionBtn.setBackground(M3Theme.glassOrRipple(this, theme.primary, Color.WHITE, 16f));
        actionBtn.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 12),
                M3Theme.dp(this, 14), M3Theme.dp(this, 12));
        root.addView(actionBtn, etlp);

        ScrollView modelScroll = new ScrollView(this);
        modelScroll.addView(modelsWrap);
        LinearLayout.LayoutParams mslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(this, 180));
        root.addView(modelScroll, mslp);

        actionBtn.setOnClickListener(v -> {
            String prov = keys[chosenIdx[0]];
            String key = keyEt.getText().toString().trim();
            String url = baseUrlEt.getText().toString().trim();
            if (key.isEmpty()) {
                Toast.makeText(this, "Введите API ключ", Toast.LENGTH_SHORT).show();
                return;
            }
            modelsWrap.removeAllViews();
            TextView loading = new TextView(this);
            loading.setText("Получение списка моделей...");
            loading.setTextColor(theme.onSurfaceVariant);
            modelsWrap.addView(loading);
            new Thread(() -> {
                try {
                    List<String> list = AiManager.fetchModels(prov, url, key);
                    runOnUiThread(() -> {
                        modelsWrap.removeAllViews();
                        if (list.isEmpty()) {
                            TextView empty = new TextView(this);
                            empty.setText("Модели не найдены");
                            empty.setTextColor(theme.onSurfaceVariant);
                            modelsWrap.addView(empty);
                            return;
                        }
                        for (String m : list) {
                            TextView row = new TextView(this);
                            row.setText(m);
                            row.setTextColor(theme.onSurface);
                            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                            row.setBackground(M3Theme.ripple(theme.surfaceContainerHigh, theme.primary, M3Theme.dp(this, 12)));
                            row.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 10),
                                    M3Theme.dp(this, 12), M3Theme.dp(this, 10));
                            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                            rlp.bottomMargin = M3Theme.dp(this, 6);
                            row.setOnClickListener(mv -> {
                                try {
                                    AiManager.addEntry(SettingsActivity.this,
                                            new AiManager.Entry(prov, url, key, m));
                                    d.dismiss();
                                    openPage(PAGE_AI, false);
                                } catch (Throwable ex) {
                                    Toast.makeText(SettingsActivity.this, ex.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            });
                            modelsWrap.addView(row, rlp);
                        }
                    });
                } catch (Throwable t) {
                    runOnUiThread(() -> {
                        modelsWrap.removeAllViews();
                        TextView err = new TextView(this);
                        err.setText("Ошибка: " + t.getMessage());
                        err.setTextColor(0xFFFF6E6E);
                        modelsWrap.addView(err);
                    });
                }
            }).start();
        });

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.90f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private View buildPluginsPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));

        LinearLayout addCard = new LinearLayout(this);
        addCard.setOrientation(LinearLayout.HORIZONTAL);
        addCard.setGravity(Gravity.CENTER);
        addCard.setBackground(M3Theme.ripple(theme.primaryContainer, theme.primary, M3Theme.dp(this, 22)));
        addCard.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 14),
                M3Theme.dp(this, 16), M3Theme.dp(this, 14));

        ImageView plus = new ImageView(this);
        plus.setImageDrawable(SvgIcon.of(this, SvgIcon.PLUS, theme.onPrimaryContainer));
        LinearLayout.LayoutParams pilp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 20), M3Theme.dp(this, 20));
        pilp.rightMargin = M3Theme.dp(this, 8);
        addCard.addView(plus, pilp);

        TextView addTxt = new TextView(this);
        addTxt.setText("Добавить плагин (.mtp)");
        addTxt.setTextColor(theme.onPrimaryContainer);
        addTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        addTxt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        addCard.addView(addTxt);

        addCard.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_PICK_PLUGIN);
        });

        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aclp.bottomMargin = M3Theme.dp(this, 16);
        list.addView(addCard, aclp);

        List<PluginManager.PluginInfo> plugins = PluginManager.list(this);
        if (plugins.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 28f, true));
            empty.setPadding(M3Theme.dp(this, 24), M3Theme.dp(this, 48),
                    M3Theme.dp(this, 24), M3Theme.dp(this, 48));

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(SvgIcon.of(this, SvgIcon.PLUG, theme.primary));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    M3Theme.dp(this, 56), M3Theme.dp(this, 56));
            ilp.bottomMargin = M3Theme.dp(this, 14);
            empty.addView(iv, ilp);

            TextView tv = new TextView(this);
            tv.setText("Плагинов пока нет");
            tv.setTextColor(theme.onSurfaceVariant);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            empty.addView(tv);
            list.addView(empty);
        } else {
            for (PluginManager.PluginInfo p : plugins) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 22f, true));
                row.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 14),
                        M3Theme.dp(this, 14), M3Theme.dp(this, 14));

                Bitmap icon = p.loadIcon();
                ImageView iv = new ImageView(this);
                if (icon != null) iv.setImageBitmap(icon);
                else iv.setImageDrawable(SvgIcon.of(this, SvgIcon.PLUG, theme.primary));
                LinearLayout.LayoutParams iplp = new LinearLayout.LayoutParams(
                        M3Theme.dp(this, 40), M3Theme.dp(this, 40));
                iplp.rightMargin = M3Theme.dp(this, 12);
                row.addView(iv, iplp);

                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                TextView name = new TextView(this);
                name.setText(p.name + " v" + p.version);
                name.setTextColor(theme.onSurface);
                name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                texts.addView(name);

                TextView sub = new TextView(this);
                sub.setText(p.error != null ? p.error : ("Автор: " + p.author));
                sub.setTextColor(p.error != null ? 0xFFFF6E6E : theme.onSurfaceVariant);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                texts.addView(sub);
                row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                M3Switch sw = new M3Switch(this, theme, p.enabled);
                sw.setOnCheckedChangeListener(on -> {
                    PluginManager.setEnabled(this, p.id, on);
                    markRestartNeeded();
                });
                row.addView(sw);

                FrameLayout del = new FrameLayout(this);
                del.setBackground(M3Theme.ripple(Color.TRANSPARENT, 0xFFFF6E6E, M3Theme.dp(this, 16)));
                ImageView delIv = new ImageView(this);
                delIv.setImageDrawable(SvgIcon.of(this, SvgIcon.TRASH, 0xFFFF6E6E));
                del.addView(delIv, new FrameLayout.LayoutParams(
                        M3Theme.dp(this, 18), M3Theme.dp(this, 18), Gravity.CENTER));
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        M3Theme.dp(this, 34), M3Theme.dp(this, 34));
                dlp.leftMargin = M3Theme.dp(this, 8);
                del.setOnClickListener(v -> {
                    PluginManager.remove(this, p.id);
                    markRestartNeeded();
                    openPage(PAGE_PLUGINS, false);
                });
                row.addView(del, dlp);

                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = M3Theme.dp(this, 10);
                list.addView(row, rlp);
            }
        }

        scroll.addView(list);
        return scroll;
    }

    private View buildMassDeletePage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));

        LinearLayout warn = new LinearLayout(this);
        warn.setOrientation(LinearLayout.VERTICAL);
        warn.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        warn.setPadding(M3Theme.dp(this, 18), M3Theme.dp(this, 16),
                M3Theme.dp(this, 18), M3Theme.dp(this, 16));

        TextView wt = new TextView(this);
        wt.setText("Осторожно: удаление элементов с вашего аккаунта требует двойного подтверждения и не может быть отменено.");
        wt.setTextColor(theme.onSurfaceVariant);
        wt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        warn.addView(wt);

        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.bottomMargin = M3Theme.dp(this, 16);
        list.addView(warn, wlp);

        list.addView(buildDangerButton("Удалить все сохранённые",
                () -> MassDeleteHook.startWithDoubleConfirm(this, theme, MassDeleteHook.KIND_SAVED)));
        list.addView(buildDangerButton("Удалить все репосты",
                () -> MassDeleteHook.startWithDoubleConfirm(this, theme, MassDeleteHook.KIND_REPOSTS)));
        list.addView(buildDangerButton("Удалить все лайки",
                () -> MassDeleteHook.startWithDoubleConfirm(this, theme, MassDeleteHook.KIND_LIKES)));

        scroll.addView(list);
        return scroll;
    }

    private View buildDangerButton(String titleStr, Runnable action) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER_VERTICAL);
        btn.setBackground(M3Theme.ripple(0x28FF5252, 0xFFFF5252, M3Theme.dp(this, 22)));
        btn.setPadding(M3Theme.dp(this, 18), M3Theme.dp(this, 16),
                M3Theme.dp(this, 18), M3Theme.dp(this, 16));

        ImageView iv = new ImageView(this);
        iv.setImageDrawable(SvgIcon.of(this, SvgIcon.TRASH, 0xFFFF6E6E));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 22), M3Theme.dp(this, 22));
        ilp.rightMargin = M3Theme.dp(this, 14);
        btn.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(titleStr);
        tv.setTextColor(0xFFFF6E6E);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.addView(tv);

        btn.setOnClickListener(v -> action.run());

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.bottomMargin = M3Theme.dp(this, 12);
        btn.setLayoutParams(blp);
        return btn;
    }

    private View buildSecurityPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));
        int cp = M3Theme.dp(this, 6);

        LinearLayout lockCard = new LinearLayout(this);
        lockCard.setOrientation(LinearLayout.VERTICAL);
        lockCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        lockCard.setPadding(cp, cp, cp, cp);

        final LinearLayout bioRowWrap = new LinearLayout(this);
        bioRowWrap.setOrientation(LinearLayout.VERTICAL);
        bioRowWrap.setVisibility(Prefs.isPinLockEnabled() ? View.VISIBLE : View.GONE);

        lockCard.addView(buildSwitchRow("Вход по паролю", Prefs.isPinLockEnabled(), on -> {
            if (on) {
                if (Prefs.getPinCode().length() != 4) {
                    Intent i = new Intent(this, PinLockActivity.class);
                    i.putExtra("setup", true);
                    startActivityForResult(i, REQ_SETUP_PIN);
                } else {
                    Prefs.setPinLockEnabled(true);
                    bioRowWrap.setVisibility(View.VISIBLE);
                }
            } else {
                Prefs.setPinLockEnabled(false);
                bioRowWrap.setVisibility(View.GONE);
            }
        }));

        bioRowWrap.addView(buildInnerDivider());
        bioRowWrap.addView(buildSwitchRow("Вход по биометрии", Prefs.isBiometricEnabled(), Prefs::setBiometricEnabled));
        bioRowWrap.addView(buildInnerDivider());
        bioRowWrap.addView(buildPinBypassRow());
        bioRowWrap.addView(buildInnerDivider());

        TextView changePin = new TextView(this);
        changePin.setText("Изменить пароль");
        changePin.setTextColor(theme.primary);
        changePin.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        changePin.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        changePin.setBackground(M3Theme.ripple(Color.TRANSPARENT, theme.primary, M3Theme.dp(this, 18)));
        changePin.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 14),
                M3Theme.dp(this, 14), M3Theme.dp(this, 14));
        changePin.setOnClickListener(v -> {
            Intent i = new Intent(this, PinLockActivity.class);
            i.putExtra("setup", true);
            startActivityForResult(i, REQ_SETUP_PIN);
        });
        bioRowWrap.addView(changePin);
        lockCard.addView(bioRowWrap);

        LinearLayout.LayoutParams lclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lclp.bottomMargin = M3Theme.dp(this, 14);
        list.addView(lockCard, lclp);

        LinearLayout deletedCard = new LinearLayout(this);
        deletedCard.setOrientation(LinearLayout.VERTICAL);
        deletedCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        deletedCard.setPadding(cp, cp, cp, M3Theme.dp(this, 14));

        deletedCard.addView(buildSwitchRow("Сохранять удалённые сообщения", Prefs.isKeepDeleted(), on -> {
            Prefs.setKeepDeleted(on);
            markRestartNeeded();
        }));
        deletedCard.addView(buildDeletedChatPreview());
        list.addView(deletedCard, lclp);

        LinearLayout masterCard = new LinearLayout(this);
        masterCard.setOrientation(LinearLayout.VERTICAL);
        masterCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        masterCard.setPadding(cp, cp, cp, cp);

        final LinearLayout subCard = new LinearLayout(this);
        subCard.setOrientation(LinearLayout.VERTICAL);
        subCard.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        subCard.setPadding(cp, cp, cp, cp);
        subCard.setVisibility(Prefs.isGhostEnabled() ? View.VISIBLE : View.GONE);

        masterCard.addView(buildSwitchRow("Режим призрака", Prefs.isGhostEnabled(), on -> {
            Prefs.setGhostEnabled(on);
            subCard.setVisibility(on ? View.VISIBLE : View.GONE);
            markRestartNeeded();
        }));
        list.addView(masterCard, lclp);

        subCard.addView(buildSwitchRow("Скрыть онлайн", Prefs.isGhostOnline(), v -> { Prefs.setGhostOnline(v); markRestartNeeded(); }));
        subCard.addView(buildInnerDivider());
        subCard.addView(buildSwitchRow("Скрыть прочтение", Prefs.isGhostRead(), v -> { Prefs.setGhostRead(v); markRestartNeeded(); }));
        subCard.addView(buildInnerDivider());
        subCard.addView(buildSwitchRow("Скрыть «печатает...»", Prefs.isGhostTyping(), v -> { Prefs.setGhostTyping(v); markRestartNeeded(); }));
        subCard.addView(buildInnerDivider());
        subCard.addView(buildSwitchRow("Скрыть просмотр историй", Prefs.isGhostStories(), v -> { Prefs.setGhostStories(v); markRestartNeeded(); }));
        subCard.addView(buildInnerDivider());
        subCard.addView(buildSwitchRow("Скрыть просмотр профиля", Prefs.isGhostProfiles(), v -> { Prefs.setGhostProfiles(v); markRestartNeeded(); }));

        list.addView(subCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.addView(list);
        return scroll;
    }

    private View buildDeletedChatPreview() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(M3Theme.rounded(theme.surfaceContainerHigh, M3Theme.dp(this, 20)));
        box.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 12),
                M3Theme.dp(this, 14), M3Theme.dp(this, 12));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(M3Theme.dp(this, 10), M3Theme.dp(this, 6), M3Theme.dp(this, 10), 0);
        box.setLayoutParams(blp);

        TextView msg1 = new TextView(this);
        msg1.setText("Коч (удалено)");
        msg1.setTextColor(theme.onSurface);
        msg1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        msg1.setBackground(M3Theme.rounded(theme.surfaceContainerHighest, M3Theme.dp(this, 14)));
        msg1.setAlpha(0.56f);
        msg1.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 7),
                M3Theme.dp(this, 12), M3Theme.dp(this, 7));
        LinearLayout.LayoutParams m1lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        m1lp.gravity = Gravity.START;
        m1lp.bottomMargin = M3Theme.dp(this, 8);
        box.addView(msg1, m1lp);

        TextView msg2 = new TextView(this);
        msg2.setText("Как дела");
        msg2.setTextColor(theme.onSurface);
        msg2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        msg2.setBackground(M3Theme.rounded(theme.surfaceContainerHighest, M3Theme.dp(this, 14)));
        msg2.setPadding(M3Theme.dp(this, 12), M3Theme.dp(this, 7),
                M3Theme.dp(this, 12), M3Theme.dp(this, 7));
        LinearLayout.LayoutParams m2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        m2lp.gravity = Gravity.START;
        box.addView(msg2, m2lp);

        return box;
    }

    private View buildPinBypassRow() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(M3Theme.dp(this, 14), M3Theme.dp(this, 12),
                M3Theme.dp(this, 14), M3Theme.dp(this, 12));

        TextView title = new TextView(this);
        title.setText("Отключить пароль на время");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        col.addView(title);

        final TextView stateTv = new TextView(this);
        long left = Prefs.getPinBypassUntil() - System.currentTimeMillis();
        stateTv.setText(left > 0L
                ? ("Пауза активна: осталось " + Math.max(1L, left / 60_000L) + " мин")
                : "Всегда запрашивать при выходе");
        stateTv.setTextColor(theme.onSurfaceVariant);
        stateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = M3Theme.dp(this, 2);
        slp.bottomMargin = M3Theme.dp(this, 10);
        col.addView(stateTv, slp);

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        int[] mins = {0, 5, 10, 20};
        String[] labels = {"Всегда", "5 мин", "10 мин", "20 мин"};
        final TextView[] views = new TextView[mins.length];
        int active = left > 0L ? Prefs.getPinBypassMins() : 0;

        for (int i = 0; i < mins.length; i++) {
            final int mVal = mins[i];
            TextView ch = new TextView(this);
            ch.setText(labels[i]);
            ch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            ch.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            ch.setGravity(Gravity.CENTER);
            boolean sel = (mVal == active);
            ch.setBackground(M3Theme.rounded(sel ? theme.primary : theme.surfaceContainerHigh, M3Theme.dp(this, 14)));
            ch.setTextColor(sel ? theme.onPrimary : theme.onSurface);
            ch.setPadding(M3Theme.dp(this, 10), M3Theme.dp(this, 8),
                    M3Theme.dp(this, 10), M3Theme.dp(this, 8));
            ch.setOnClickListener(v -> {
                Prefs.setPinBypassMins(mVal);
                for (int k = 0; k < views.length; k++) {
                    boolean s = mins[k] == mVal;
                    views[k].setBackground(M3Theme.rounded(s ? theme.primary : theme.surfaceContainerHigh, M3Theme.dp(this, 14)));
                    views[k].setTextColor(s ? theme.onPrimary : theme.onSurface);
                }
                stateTv.setText(mVal > 0
                        ? ("Пауза активна на " + mVal + " мин")
                        : "Всегда запрашивать при выходе");
            });
            views[i] = ch;
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < mins.length - 1) clp.rightMargin = M3Theme.dp(this, 6);
            chips.addView(ch, clp);
        }
        col.addView(chips);
        return col;
    }

    private View buildNotificationsPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));
        int cp = M3Theme.dp(this, 6);

        TextView note = new TextView(this);
        note.setText("Отключайте только выбранные типы уведомлений TikTok — остальные продолжат приходить как обычно.");
        note.setTextColor(theme.onSurfaceVariant);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        note.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 20f, true));
        note.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 12),
                M3Theme.dp(this, 16), M3Theme.dp(this, 12));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.bottomMargin = M3Theme.dp(this, 14);
        list.addView(note, nlp);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 24f, true));
        card.setPadding(cp, cp, cp, cp);

        card.addView(buildSwitchRow("Рекомендации и статистика видео", Prefs.isNotifyRecs(), Prefs::setNotifyRecs));
        card.addView(buildInnerDivider());
        card.addView(buildSwitchRow("Лайки", Prefs.isNotifyLikes(), Prefs::setNotifyLikes));
        card.addView(buildInnerDivider());
        card.addView(buildSwitchRow("Комментарии и @упоминания", Prefs.isNotifyComments(), Prefs::setNotifyComments));
        card.addView(buildInnerDivider());
        card.addView(buildSwitchRow("Новые подписчики", Prefs.isNotifyFollows(), Prefs::setNotifyFollows));
        card.addView(buildInnerDivider());
        card.addView(buildSwitchRow("Трансляции (LIVE)", Prefs.isNotifyLive(), Prefs::setNotifyLive));
        card.addView(buildInnerDivider());
        card.addView(buildSwitchRow("Системные, акции и Shop", Prefs.isNotifySystem(), Prefs::setNotifySystem));
        card.addView(buildInnerDivider());
        card.addView(buildSwitchRow("Личные сообщения (DM)", Prefs.isNotifyDm(), Prefs::setNotifyDm));

        list.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.addView(list);
        return scroll;
    }

    private View buildAboutPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = M3Theme.dp(this, 16);
        list.setPadding(pad, M3Theme.dp(this, 8), pad, M3Theme.dp(this, 24));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 28f, true));
        card.setPadding(M3Theme.dp(this, 24), M3Theme.dp(this, 28),
                M3Theme.dp(this, 24), M3Theme.dp(this, 24));

        CookieAvatarView cookie = new CookieAvatarView(this, theme);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 128), M3Theme.dp(this, 128));
        clp.bottomMargin = M3Theme.dp(this, 18);
        card.addView(cookie, clp);

        TextView author = new TextView(this);
        author.setText("Автор: Fasdeq13");
        author.setTextColor(theme.onSurface);
        author.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        author.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        author.setGravity(Gravity.CENTER);
        card.addView(author);

        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = M3Theme.dp(this, 14);
        list.addView(card, tlp);

        list.addView(buildLinkCard(SvgIcon.LINK, "Открытый исходный код", "https://github.com/Fasdeq13/AirTok"));
        list.addView(buildLinkCard(SvgIcon.LINK, "Keep Android Open", "https://keepandroidopen.org/"));
        list.addView(buildLinkCard(SvgIcon.TELEGRAM, "Telegram канал", "https://t.me/airtokmod"));

        LinearLayout resetAll = new LinearLayout(this);
        resetAll.setOrientation(LinearLayout.HORIZONTAL);
        resetAll.setGravity(Gravity.CENTER);
        resetAll.setBackground(M3Theme.ripple(theme.surfaceContainerHigh, theme.primary, M3Theme.dp(this, 22)));
        resetAll.setPadding(M3Theme.dp(this, 18), M3Theme.dp(this, 15),
                M3Theme.dp(this, 18), M3Theme.dp(this, 15));

        ImageView riv = new ImageView(this);
        riv.setImageDrawable(SvgIcon.of(this, SvgIcon.RESET, 0xFFFF6E6E));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 20), M3Theme.dp(this, 20));
        rlp.rightMargin = M3Theme.dp(this, 10);
        resetAll.addView(riv, rlp);

        TextView rtv = new TextView(this);
        rtv.setText("Сброс всех настроек");
        rtv.setTextColor(0xFFFF6E6E);
        rtv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        rtv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        resetAll.addView(rtv);

        resetAll.setOnClickListener(v -> {
            v.setEnabled(false);
            riv.animate()
                    .rotationBy(-360f)
                    .setDuration(260)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
            v.animate()
                    .scaleX(0.96f)
                    .scaleY(0.96f)
                    .setDuration(110)
                    .withEndAction(() -> v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(120)
                            .start())
                    .start();
            v.postDelayed(() -> {
                v.setEnabled(true);
                showResetAllConfirm();
            }, 220);
        });
        LinearLayout.LayoutParams ralp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ralp.topMargin = M3Theme.dp(this, 4);
        list.addView(resetAll, ralp);

        scroll.addView(list);
        return scroll;
    }

    private View buildLinkCard(int iconKind, String titleStr, String url) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(M3Theme.ripple(theme.surfaceContainer, theme.primary, M3Theme.dp(this, 22)));
        row.setPadding(M3Theme.dp(this, 18), M3Theme.dp(this, 15),
                M3Theme.dp(this, 18), M3Theme.dp(this, 15));

        ImageView iv = new ImageView(this);
        iv.setImageDrawable(SvgIcon.of(this, iconKind, theme.primary));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 22), M3Theme.dp(this, 22));
        ilp.rightMargin = M3Theme.dp(this, 14);
        row.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(titleStr);
        tv.setTextColor(theme.onSurface);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView ch = new ImageView(this);
        ch.setImageDrawable(SvgIcon.of(this, SvgIcon.CHEVRON, theme.onSurfaceVariant));
        row.addView(ch, new LinearLayout.LayoutParams(M3Theme.dp(this, 20), M3Theme.dp(this, 20)));

        row.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Throwable ignored) {}
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = M3Theme.dp(this, 10);
        row.setLayoutParams(lp);
        return row;
    }

    private void showResetAllConfirm() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.card(this, theme.surfaceContainer, theme.primary, 28f, true));
        int p = M3Theme.dp(this, 22);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("Сбросить все настройки?");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);

        TextView msg = new TextView(this);
        msg.setText("Цвет, шрифт, регион и остальные параметры вернутся к стандартным значениям.");
        msg.setTextColor(theme.onSurfaceVariant);
        msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = M3Theme.dp(this, 8);
        mlp.bottomMargin = M3Theme.dp(this, 20);
        root.addView(msg, mlp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);

        TextView no = new TextView(this);
        no.setText("Отмена");
        no.setTextColor(theme.onSurfaceVariant);
        no.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        no.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 10),
                M3Theme.dp(this, 16), M3Theme.dp(this, 10));
        no.setOnClickListener(v -> d.dismiss());
        row.addView(no);

        TextView yes = new TextView(this);
        yes.setText("Сбросить");
        yes.setTextColor(0xFFFF6E6E);
        yes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        yes.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        yes.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 10),
                M3Theme.dp(this, 16), M3Theme.dp(this, 10));
        yes.setOnClickListener(v -> {
            d.dismiss();
            Prefs.resetAll();
            markRestartNeeded();
            refreshThemeLive();
            Toast.makeText(this, "Настройки сброшены", Toast.LENGTH_SHORT).show();
        });
        row.addView(yes);

        root.addView(row);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private View buildInnerDivider() {
        View d = new View(this);
        d.setBackgroundColor(theme.outlineVariant);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(this, 1));
        lp.setMargins(M3Theme.dp(this, 14), 0, M3Theme.dp(this, 14), 0);
        d.setLayoutParams(lp);
        return d;
    }

    private View buildSwitchRow(String label, boolean initial, M3Switch.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(M3Theme.ripple(Color.TRANSPARENT, theme.primary, M3Theme.dp(this, 18)));
        int pH = M3Theme.dp(this, 14);
        int pV = M3Theme.dp(this, 14);
        row.setPadding(pH, pV, pH, pV);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(theme.onSurface);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        M3Switch sw = new M3Switch(this, theme, initial);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);

        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    private View buildRegionButton() {
        RegionData.Region current = RegionData.current();

        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER_VERTICAL);
        btn.setBackground(M3Theme.ripple(theme.surfaceContainerHigh, theme.primary, M3Theme.dp(this, 18)));
        int pH = M3Theme.dp(this, 14);
        int pV = M3Theme.dp(this, 14);
        btn.setPadding(pH, pV, pH, pV);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int m = M3Theme.dp(this, 4);
        blp.setMargins(m, m, m, m);
        btn.setLayoutParams(blp);

        ImageView flag = new ImageView(this);
        flag.setImageDrawable(FlagDrawable.rounded(this, current.iso, 6));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 36), M3Theme.dp(this, 24));
        flp.rightMargin = M3Theme.dp(this, 14);
        btn.addView(flag, flp);

        TextView name = new TextView(this);
        name.setText(current.nameRu);
        name.setTextColor(theme.onSurface);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(SvgIcon.of(this, SvgIcon.CHEVRON, theme.onSurfaceVariant));
        btn.addView(chevron, new LinearLayout.LayoutParams(
                M3Theme.dp(this, 20), M3Theme.dp(this, 20)));

        btn.setOnClickListener(v -> RegionSheet.show(this, theme, selected -> {
            flag.setImageDrawable(FlagDrawable.rounded(this, selected.iso, 6));
            name.setText(selected.nameRu);
            markRestartNeeded();
        }));
        return btn;
    }
}
