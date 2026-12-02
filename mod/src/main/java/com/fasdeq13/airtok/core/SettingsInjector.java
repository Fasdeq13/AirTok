package com.fasdeq13.airtok.core;

import com.fasdeq13.airtok.ai.AiManager;
import com.fasdeq13.airtok.hooks.FontsHook;
import com.fasdeq13.airtok.hooks.GhostHook;
import com.fasdeq13.airtok.hooks.NamesHook;
import com.fasdeq13.airtok.plugins.PluginImportActivity;
import com.fasdeq13.airtok.plugins.PluginManager;
import com.fasdeq13.airtok.security.LockManager;
import com.fasdeq13.airtok.security.PinLockActivity;
import com.fasdeq13.airtok.ui.LiquidGlassTabDrawable;
import com.fasdeq13.airtok.ui.M3Theme;
import com.fasdeq13.airtok.ui.SettingsActivity;
import com.fasdeq13.airtok.ui.SvgIcon;
import com.fasdeq13.airtok.ui.WaveProgressDrawable;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SettingsInjector implements Application.ActivityLifecycleCallbacks {

    private static final String TIKTOK_SETTINGS =
            "com.ss.android.ugc.aweme.setting.ui.SettingContainerActivity";
    private static final int ID_SETTINGS_ROOT = 0x7f0a3ced;
    private static final int ID_SETTINGS_HEADER = 0x7f0a3ce6;
    private static final String TAG_BUTTON = "airtok_settings_entry";
    private static final String TAG_AI_BTN = "airtok_ai_btn";
    private static final String TAG_GLASS_BOTTOM = "airtok_glass_bottom";
    private static final int TAG_WATCHING = 0x51A70030;
    private static final int TAG_PADDED = 0x51A70031;
    private static final int TAG_RECALLED_DIM = 0x51A70033;
    private static final int TAG_RECALLED_GUARD = 0x51A70034;
    private static final int TAG_RECALLED_ORIG_FLAGS = 0x51A70035;
    private static final int TAG_TEXT_WATCHER = 0x51A70036;
    private static final int TAG_HIDDEN_TT_TIME = 0x51A70037;
    private static final int TAG_WAVE_WATCH = 0x51A70038;
    private static final int TAG_WIN_HOOK = 0x51A70039;
    private static final int TAG_RECALLED_ROW = 0x51A7003A;
    private static final int TAG_RECALLED_WATCH = 0x51A7003B;
    private static final int TAG_AI_WATCH = 0x51A7003C;
    private static final String TAG_RECALLED_BADGE = "airtok_recalled_badge";

    private static final Pattern TT_TIME_ONLY = Pattern.compile(
            "^\\s*(?:[·•]\\s*\\d+\\s*(?:с|сек|м|мин|ч|д|дн|нед|н|мес|г|s|sec|m|min|h|hr|d|w|mo|y)\\.?|\\d+\\s*(?:мин|ч|д|дн|нед|мес|г|min|hr|d|w|mo|y)\\.?(?:\\s+(?:назад|ago))?|\\d+\\s*(?:с|сек|м|s|sec|m)\\s+(?:назад|ago)|вчера|сегодня|только что|just now|yesterday|today)\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile WeakReference<SettingsInjector> instanceRef;
    private static volatile String activeMainTabTag = "";

    private WeakReference<ViewGroup> activeBottomBarRef;
    private WeakReference<LiquidGlassTabDrawable> activeGlassTabRef;
    private int manualTabIdx = -1;
    private boolean inSyntheticTap = false;
    private boolean trackingBar = false;
    private boolean draggingBar = false;
    private float downRawX = 0f;
    private float downRawY = 0f;
    private int downTabIdx = -1;

    private boolean holdingRecalled = false;
    private boolean recalledLongCanceled = false;
    private float recalledDownX = 0f;
    private float recalledDownY = 0f;
    private Runnable recalledCancelTask = null;

    public SettingsInjector() {
        instanceRef = new WeakReference<>(this);
    }

    public static void onMainTabTag(String tag) {
        if (tag == null || tag.isEmpty()) return;
        activeMainTabTag = tag;
        SettingsInjector inj = instanceRef == null ? null : instanceRef.get();
        if (inj == null) return;
        MAIN.post(() -> {
            ViewGroup vg = inj.activeBottomBarRef == null ? null : inj.activeBottomBarRef.get();
            LiquidGlassTabDrawable gt = inj.activeGlassTabRef == null ? null : inj.activeGlassTabRef.get();
            if (vg != null && gt != null) {
                int idx = inj.mapTagToIndex(vg, tag);
                if (idx >= 0) {
                    inj.manualTabIdx = idx;
                    gt.animateToTab(idx);
                }
                inj.syncSelectedTab(vg, gt);
            }
        });
    }

    public static void onBindChatCell(View row, boolean recalled) {
        if (row == null) return;
        applyRecalledCellState(row, recalled);
        row.post(() -> {
            if (Boolean.TRUE.equals(row.getTag(TAG_RECALLED_ROW)) == recalled) {
                applyRecalledCellState(row, recalled);
            }
        });
        if (recalled) {
            row.postDelayed(() -> {
                if (Boolean.TRUE.equals(row.getTag(TAG_RECALLED_ROW))) {
                    applyRecalledCellState(row, true);
                }
            }, 80L);
        }
    }

    private final ViewGroup.OnHierarchyChangeListener hierarchyListener =
            new ViewGroup.OnHierarchyChangeListener() {
                @Override
                public void onChildViewAdded(View parent, View child) {
                    if (child != null) {
                        applyLiveHooks(child);
                        child.post(() -> applyLiveHooks(child));
                    }
                }

                @Override
                public void onChildViewRemoved(View parent, View child) {}
            };

    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        PluginManager.dispatchCreated(activity);
        if (TIKTOK_SETTINGS.equals(activity.getClass().getName())) {
            scheduleSettingsInject(activity, 0);
        }
    }

    @Override
    public void onActivityStarted(Activity activity) {
        LockManager.onStarted(activity);
    }

    @Override
    public void onActivityResumed(Activity activity) {
        PluginManager.dispatchResumed(activity);
        LockManager.checkAndPrompt(activity);
        if (Prefs.isGhostEnabled()) {
            GhostHook.apply();
        }
        if (activity instanceof SettingsActivity
                || activity instanceof PluginImportActivity
                || activity instanceof PinLockActivity) {
            return;
        }

        try {
            Window w = activity.getWindow();
            if (w != null) {
                w.setNavigationBarColor(Color.BLACK);
                if (Build.VERSION.SDK_INT >= 26) {
                    int f = w.getDecorView().getSystemUiVisibility();
                    w.getDecorView().setSystemUiVisibility(f & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                }
            }
        } catch (Throwable ignored) {}

        ensureWindowCallback(activity);

        if (TIKTOK_SETTINGS.equals(activity.getClass().getName())) {
            scheduleSettingsInject(activity, 0);
        }

        View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
        if (decor == null) return;
        syncAiButtonsVisibility(decor, activity);
        decor.post(() -> {
            applyLiveHooks(decor);
            syncAiButtonsVisibility(decor, activity);
        });
        decor.postDelayed(() -> {
            applyLiveHooks(decor);
            syncAiButtonsVisibility(decor, activity);
        }, 450L);
    }

    private void syncAiButtonsVisibility(View v, Activity act) {
        if (v == null) return;
        boolean show = act != null && !Prefs.isHideAiButton() && AiManager.hasAny(act);
        if (TAG_AI_BTN.equals(v.getTag())) {
            v.setVisibility(show ? View.VISIBLE : View.GONE);
            if (!show && v.getParent() instanceof ViewGroup) {
                ((ViewGroup) v.getParent()).removeView(v);
            }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = vg.getChildCount() - 1; i >= 0; i--) {
                syncAiButtonsVisibility(vg.getChildAt(i), act);
            }
        }
    }

    private void scheduleSettingsInject(Activity activity, int attempt) {
        View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
        if (decor == null) return;
        decor.postDelayed(() -> tryInject(activity, attempt), attempt == 0 ? 120L : 220L);
    }

    private int statusBarHeight(Activity activity) {
        int resId = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resId > 0) {
            return activity.getResources().getDimensionPixelSize(resId);
        }
        return M3Theme.dp(activity, 28);
    }

    private void tryInject(Activity activity, int attempt) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        if (!TIKTOK_SETTINGS.equals(activity.getClass().getName())) return;
        View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;

        int topInset = statusBarHeight(activity);
        View rootCol = content.findViewById(ID_SETTINGS_ROOT);
        View nativeHeader = content.findViewById(ID_SETTINGS_HEADER);

        if (rootCol instanceof LinearLayout && content.findViewWithTag(TAG_BUTTON) == null) {
            if (nativeHeader != null) nativeHeader.setVisibility(View.GONE);
            View btn = buildEntryButton(activity);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, topInset, 0, M3Theme.dp(activity, 6));
            ((LinearLayout) rootCol).addView(btn, 0, lp);

            ((LinearLayout) rootCol).addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                View nh = content.findViewById(ID_SETTINGS_HEADER);
                if (nh != null && nh.getVisibility() != View.GONE) nh.setVisibility(View.GONE);
                if (decor != null) hideTikTokSettingsTitleBar(decor, topInset);
            });
        } else if (content.findViewWithTag(TAG_BUTTON) == null) {
            if (decor != null) hideTikTokSettingsTitleBar(decor, topInset);
            View scrollTarget = findScrollable(content);
            ensureTopPadding(scrollTarget, topInset + M3Theme.dp(activity, 74));
            View btn = buildEntryButton(activity);
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
            flp.setMargins(0, topInset, 0, 0);
            btn.setElevation(M3Theme.dp(activity, 10));
            content.addView(btn, flp);
        }

        if (decor != null) hideTikTokSettingsTitleBar(decor, topInset);
        if (attempt < 6) {
            content.postDelayed(() -> {
                View nh = content.findViewById(ID_SETTINGS_HEADER);
                if (nh != null && nh.getVisibility() != View.GONE) nh.setVisibility(View.GONE);
                if (decor != null) hideTikTokSettingsTitleBar(decor, topInset);
                if (content.findViewWithTag(TAG_BUTTON) == null) {
                    tryInject(activity, attempt + 1);
                }
            }, 250L);
        }
    }

    private void ensureTopPadding(View st, int neededTopPad) {
        if (!(st instanceof ViewGroup)) return;
        if (st.getPaddingTop() < neededTopPad) {
            st.setTag(TAG_PADDED, Boolean.TRUE);
            ((ViewGroup) st).setClipToPadding(false);
            st.setPadding(st.getPaddingLeft(), neededTopPad,
                    st.getPaddingRight(), st.getPaddingBottom());
        }
    }

    private void hideTikTokSettingsTitleBar(View root, int topInset) {
        if (!(root instanceof ViewGroup)) return;
        ViewGroup vg = (ViewGroup) root;
        int maxBarH = topInset + M3Theme.dp(vg.getContext(), 92);
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c == null || TAG_BUTTON.equals(c.getTag()) || isOwnedByMod(c)) continue;
            if (findScrollable(c) == c) continue;
            if (c.getId() == ID_SETTINGS_HEADER) {
                c.setVisibility(View.GONE);
                continue;
            }
            String cn = c.getClass().getName();
            if (cn.contains("TuxNavBar") || cn.contains("TitleBar") || cn.contains("NavBar")) {
                c.setVisibility(View.GONE);
                continue;
            }
            if (c instanceof TextView) {
                CharSequence t = ((TextView) c).getText();
                if (t != null) {
                    String s = t.toString().toLowerCase(Locale.ROOT);
                    if ((s.contains("настройки") || s.contains("settings")) && !s.contains("airtok")) {
                        int[] loc = new int[2];
                        c.getLocationOnScreen(loc);
                        if (loc[1] > maxBarH) continue;
                        View cur = c;
                        for (int depth = 0; depth < 6 && cur.getParent() instanceof ViewGroup; depth++) {
                            ViewGroup p = (ViewGroup) cur.getParent();
                            if (p.getId() == android.R.id.content || p.getId() == ID_SETTINGS_ROOT || findScrollable(p) != null) break;
                            int h = p.getHeight();
                            if (h > 0 && h <= M3Theme.dp(vg.getContext(), 88)) {
                                cur = p;
                            } else {
                                break;
                            }
                        }
                        if (findScrollable(cur) == null) {
                            cur.setVisibility(View.GONE);
                        }
                        continue;
                    }
                }
            }
            if (c instanceof ViewGroup) {
                hideTikTokSettingsTitleBar(c, topInset);
            }
        }
    }

    private boolean isOwnedByMod(View v) {
        for (View cur = v; cur != null; cur = cur.getParent() instanceof View ? (View) cur.getParent() : null) {
            if (TAG_BUTTON.equals(cur.getTag()) || TAG_AI_BTN.equals(cur.getTag())) return true;
        }
        return false;
    }

    private View findScrollable(View v) {
        if (v == null) return null;
        String cn = v.getClass().getName();
        if (cn.contains("RecyclerView") || cn.contains("PowerList") || v instanceof ScrollView) {
            return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View found = findScrollable(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private void applyLiveHooks(View v) {
        if (v == null) return;
        try {
            FontsHook.applyToViewTree(v);
            applyUiHooks(v);
        } catch (Throwable ignored) {}
    }

    private void applyUiHooks(View v) {
        if (v == null) return;
        String cls = v.getClass().getName();
        Activity curAct = unwrapActivity(v.getContext());

        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            NamesHook.decorateIfSpecial(tv);
            attachUnifiedTextWatcher(tv);
            handleDeletedMessageView(tv);
            handleTikTokTimestamp(tv);
        } else if (v instanceof SeekBar) {
            if (Prefs.isWaveSeekbar() && isVideoPlayerSeekBar(v)) {
                ensureWaveSeekBar((SeekBar) v);
            }
        } else if (cls.contains("VideoSeekBarMaskView")) {
            attachAiWatch(v);
            maybeInjectAiButton(v);
        } else if (v instanceof ImageView && (v.isSelected() || v.isActivated())) {
            try {
                if (v.getId() != View.NO_ID) {
                    String resName = v.getResources().getResourceEntryName(v.getId());
                    if (resName != null && (resName.contains("digg") || resName.contains("repost") || resName.contains("like"))) {
                        ((ImageView) v).setColorFilter(Prefs.getAccentColor(), PorterDuff.Mode.SRC_ATOP);
                    }
                }
            } catch (Throwable ignored) {}
        }

        if (curAct != null && TIKTOK_SETTINGS.equals(curAct.getClass().getName()) && !isOwnedByMod(v)) {
            View nh = curAct.findViewById(ID_SETTINGS_HEADER);
            if (nh != null && nh.getVisibility() != View.GONE) nh.setVisibility(View.GONE);
        }

        if (Prefs.isLiquidGlassTabBar() && curAct != null
                && curAct.getClass().getName().contains("MainActivity")
                && !isCameraContext(curAct, v)) {
            maybeApplyGlassBottomTab(v, curAct, false);
        }

        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            if (!Boolean.TRUE.equals(vg.getTag(TAG_WATCHING))) {
                vg.setTag(TAG_WATCHING, Boolean.TRUE);
                vg.setOnHierarchyChangeListener(hierarchyListener);
            }
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyUiHooks(vg.getChildAt(i));
            }
        }
    }

    private void attachUnifiedTextWatcher(TextView tv) {
        if (tv instanceof android.widget.EditText) return;
        if (Boolean.TRUE.equals(tv.getTag(TAG_TEXT_WATCHER))) return;
        tv.setTag(TAG_TEXT_WATCHER, Boolean.TRUE);
        tv.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                handleDeletedMessageView(tv);
                handleTikTokTimestamp(tv);
            }
        });
    }

    private void handleTikTokTimestamp(TextView tv) {
        if ("airtok_video_date".equals(tv.getTag()) || isOwnedByMod(tv)) return;
        Activity act = unwrapActivity(tv.getContext());
        if (!isFeedPlayerActivity(act) || isCameraContext(act, tv)) return;
        CharSequence cs = tv.getText();
        String s = cs == null ? "" : cs.toString();

        if (Prefs.isShowVideoDate()) {
            if (!s.isEmpty() && TT_TIME_ONLY.matcher(s).matches() && isFeedOrProfilePost(tv)) {
                tv.setTag(TAG_HIDDEN_TT_TIME, Boolean.TRUE);
                tv.setVisibility(View.GONE);
            }
        } else if (Boolean.TRUE.equals(tv.getTag(TAG_HIDDEN_TT_TIME))) {
            tv.setTag(TAG_HIDDEN_TT_TIME, null);
            tv.setVisibility(View.VISIBLE);
        }
    }

    private boolean isCameraContext(Activity act, View v) {
        if (act != null) {
            String an = act.getClass().getName().toLowerCase(Locale.ROOT);
            if (an.contains("record") || an.contains("camera") || an.contains("shoot")
                    || an.contains("publish") || an.contains("creation")) {
                return true;
            }
        }
        if (v != null) {
            android.view.ViewParent p = v instanceof ViewGroup ? (android.view.ViewParent) v : v.getParent();
            for (int i = 0; i < 10 && p instanceof View; i++) {
                String cn = p.getClass().getName().toLowerCase(Locale.ROOT);
                if (cn.contains("camera") || cn.contains("record") || cn.contains("shoot")
                        || cn.contains("publish") || cn.contains("effect") || cn.contains("sticker")) {
                    return true;
                }
                p = p.getParent();
            }
        }
        return false;
    }

    private boolean hasCameraModeSiblings(View v) {
        if (!(v.getParent() instanceof ViewGroup)) return false;
        ViewGroup p = (ViewGroup) v.getParent();
        for (int i = 0; i < p.getChildCount(); i++) {
            View sib = p.getChildAt(i);
            if (sib instanceof TextView && sib != v) {
                CharSequence t = ((TextView) sib).getText();
                if (t != null) {
                    String up = t.toString().trim().toUpperCase(Locale.ROOT);
                    if ("ФОТО".equals(up) || "ТЕКСТ".equals(up) || "PHOTO".equals(up)
                            || "TEXT".equals(up) || "60С".equals(up) || "15С".equals(up)
                            || "60S".equals(up) || "15S".equals(up)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isFeedOrProfilePost(View v) {
        if (hasCameraModeSiblings(v)) return false;
        android.view.ViewParent p = v.getParent();
        for (int i = 0; i < 10 && p instanceof View; i++) {
            String cn = p.getClass().getName().toLowerCase(Locale.ROOT);
            if (cn.contains("chat") || cn.contains("inbox") || cn.contains("message")
                    || cn.contains("comment") || cn.contains("camera") || cn.contains("record")
                    || cn.contains("shoot") || cn.contains("publish") || cn.contains("indicator")
                    || cn.contains("timer") || cn.contains("sticker") || cn.contains("tab")) {
                return false;
            }
            if (cn.contains("videoauthor") || cn.contains("videodesc") || cn.contains("feed") || cn.contains("aweme")) {
                return true;
            }
            p = p.getParent();
        }
        return false;
    }

    private boolean isVideoPlayerSeekBar(View v) {
        if (v == null || isOwnedByMod(v)) return false;
        Activity act = unwrapActivity(v.getContext());
        if (isCameraContext(act, v)) return false;
        String cn = v.getClass().getName().toLowerCase(Locale.ROOT);
        if (cn.contains("videoseek") || cn.contains("mutableseek")
                || cn.contains("06pf") || cn.contains("06qw") || cn.contains("004w")) {
            return true;
        }
        android.view.ViewParent p = v.getParent();
        for (int i = 0; i < 4 && p instanceof View; i++) {
            String pn = p.getClass().getName();
            if (pn.contains("VideoSeekBarMaskView") || pn.contains("SeekBar") || pn.contains("06Pf")) {
                return true;
            }
            p = p.getParent();
        }
        try {
            if (v.getId() != View.NO_ID) {
                String rn = v.getResources().getResourceEntryName(v.getId()).toLowerCase(Locale.ROOT);
                if (rn.contains("seek") || rn.contains("progress")) {
                    return isFeedPlayerActivity(act) && !isNonMainTabHierarchy(v);
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private void ensureWaveSeekBar(SeekBar sb) {
        if (sb == null) return;
        Drawable cur = sb.getProgressDrawable();
        if (!(cur instanceof WaveProgressDrawable)) {
            float d = sb.getResources().getDisplayMetrics().density;
            sb.setProgressDrawable(new WaveProgressDrawable(d, sb));
            sb.setThumb(new ColorDrawable(Color.TRANSPARENT));
        }
        android.view.ViewParent p = sb.getParent();
        for (int i = 0; i < 3 && p instanceof ViewGroup; i++) {
            ViewGroup vg = (ViewGroup) p;
            vg.setClipChildren(false);
            vg.setClipToPadding(false);
            p = vg.getParent();
        }
        if (!Boolean.TRUE.equals(sb.getTag(TAG_WAVE_WATCH))) {
            sb.setTag(TAG_WAVE_WATCH, Boolean.TRUE);
            sb.getViewTreeObserver().addOnPreDrawListener(() -> {
                if (!Prefs.isWaveSeekbar()) return true;
                if (!(sb.getProgressDrawable() instanceof WaveProgressDrawable)) {
                    float d = sb.getResources().getDisplayMetrics().density;
                    sb.setProgressDrawable(new WaveProgressDrawable(d, sb));
                    sb.setThumb(new ColorDrawable(Color.TRANSPARENT));
                }
                if (sb.getVisibility() == View.VISIBLE && sb.getAlpha() < 0.99f) {
                    android.view.ViewParent par = sb.getParent();
                    boolean parVisible = !(par instanceof View)
                            || (((View) par).getVisibility() == View.VISIBLE && ((View) par).getAlpha() > 0.5f);
                    if (parVisible) {
                        sb.setAlpha(1.0f);
                    }
                }
                return true;
            });
        }
    }

    private static boolean hasRecalledAncestor(View v) {
        android.view.ViewParent p = v.getParent();
        while (p instanceof View) {
            View pv = (View) p;
            if (Boolean.TRUE.equals(pv.getTag(TAG_RECALLED_ROW))) return true;
            p = pv.getParent();
        }
        return false;
    }

    private static boolean containsDeletedText(View v) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().contains("(удалено)")) return true;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (containsDeletedText(vg.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static void syncRecalledBadge(View row, boolean recalled) {
        if (!(row instanceof ViewGroup)) return;
        View existing = row.findViewWithTag(TAG_RECALLED_BADGE);
        if (!recalled || containsDeletedText(row)) {
            if (existing != null) existing.setVisibility(View.GONE);
            return;
        }
        if (existing != null) {
            existing.setVisibility(View.VISIBLE);
            existing.bringToFront();
            return;
        }
        FrameLayout target = findFirstFrameHost((ViewGroup) row, 0);
        if (target == null) return;
        float d = row.getResources().getDisplayMetrics().density;
        TextView badge = new TextView(row.getContext());
        badge.setTag(TAG_RECALLED_BADGE);
        badge.setText("Удалено");
        badge.setTextColor(0xF5FFFFFF);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xB8000000);
        bg.setCornerRadius(8f * d);
        badge.setBackground(bg);
        badge.setPadding(Math.round(7f * d), Math.round(2f * d), Math.round(7f * d), Math.round(2f * d));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        lp.leftMargin = Math.round(8f * d);
        lp.topMargin = Math.round(8f * d);
        target.addView(badge, lp);
        badge.bringToFront();
    }

    private static FrameLayout findFirstFrameHost(ViewGroup vg, int depth) {
        if (vg == null || depth > 4) return null;
        int minW = M3Theme.dp(vg.getContext(), 48);
        int minH = M3Theme.dp(vg.getContext(), 36);
        if (vg instanceof FrameLayout && vg.getWidth() >= minW && vg.getHeight() >= minH) {
            return (FrameLayout) vg;
        }
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c instanceof ViewGroup) {
                FrameLayout found = findFirstFrameHost((ViewGroup) c, depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void applyRecalledCellState(View row, boolean recalled) {
        if (row == null) return;
        if (recalled) {
            row.setTag(TAG_RECALLED_ROW, Boolean.TRUE);
            if (!hasRecalledAncestor(row)) {
                row.setAlpha(0.40f);
            }
            setRecalledBlockTree(row, true);
            syncRecalledBadge(row, true);
            if (!Boolean.TRUE.equals(row.getTag(TAG_RECALLED_WATCH))) {
                row.setTag(TAG_RECALLED_WATCH, Boolean.TRUE);
                row.getViewTreeObserver().addOnPreDrawListener(() -> {
                    if (Boolean.TRUE.equals(row.getTag(TAG_RECALLED_ROW))) {
                        if (!hasRecalledAncestor(row) && Math.abs(row.getAlpha() - 0.40f) > 0.02f) {
                            row.setAlpha(0.40f);
                        }
                        setRecalledBlockTree(row, true);
                        syncRecalledBadge(row, true);
                    }
                    return true;
                });
            }
        } else {
            if (Boolean.TRUE.equals(row.getTag(TAG_RECALLED_ROW))) {
                row.setTag(TAG_RECALLED_ROW, Boolean.FALSE);
                row.setAlpha(1.0f);
                setRecalledBlockTree(row, false);
            }
            syncRecalledBadge(row, false);
        }
    }

    private static void setRecalledBlockTree(View v, boolean block) {
        if (v == null) return;
        setRecalledBlock(v, block);
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View child = vg.getChildAt(i);
                if (child != null) setRecalledBlockTree(child, block);
            }
        }
    }

    private void handleDeletedMessageView(TextView tv) {
        if (tv instanceof android.widget.EditText) return;
        CharSequence txt = tv.getText();
        boolean isDeleted = txt != null && txt.toString().contains("(удалено)");
        if (isDeleted) {
            tv.setTag(TAG_RECALLED_DIM, Boolean.TRUE);
            tv.setAlpha(0.45f);
            setRecalledBlock(tv, true);
            android.view.ViewParent p = tv.getParent();
            for (int depth = 0; depth < 5 && p instanceof View; depth++) {
                View pv = (View) p;
                String pn = pv.getClass().getName();
                if (pv.getId() == android.R.id.content || pn.contains("RecyclerView") || pn.contains("PowerList")) {
                    break;
                }
                if (depth <= 3) {
                    pv.setTag(TAG_RECALLED_ROW, Boolean.TRUE);
                    pv.setAlpha(0.45f);
                }
                setRecalledBlock(pv, true);
                p = pv.getParent();
            }
        } else if (Boolean.TRUE.equals(tv.getTag(TAG_RECALLED_DIM))) {
            tv.setTag(TAG_RECALLED_DIM, null);
            tv.setAlpha(1f);
            setRecalledBlock(tv, false);
            android.view.ViewParent p = tv.getParent();
            for (int depth = 0; depth < 5 && p instanceof View; depth++) {
                View pv = (View) p;
                if (Boolean.TRUE.equals(pv.getTag(TAG_RECALLED_ROW))) {
                    pv.setTag(TAG_RECALLED_ROW, Boolean.FALSE);
                    pv.setAlpha(1f);
                }
                setRecalledBlock(pv, false);
                p = pv.getParent();
            }
        }
    }

    private static void setRecalledBlock(View target, boolean block) {
        if (target == null) return;
        if (block) {
            if (target.getTag(TAG_RECALLED_ORIG_FLAGS) == null) {
                int flags = (target.isClickable() ? 1 : 0) | (target.isLongClickable() ? 2 : 0);
                target.setTag(TAG_RECALLED_ORIG_FLAGS, flags);
            }
            target.setTag(TAG_RECALLED_DIM, Boolean.TRUE);
            if (target.isLongClickable()) {
                target.setLongClickable(false);
                target.setOnLongClickListener(v -> true);
                target.setLongClickable(false);
            }
            if (!Boolean.TRUE.equals(target.getTag(TAG_RECALLED_GUARD))) {
                target.setTag(TAG_RECALLED_GUARD, Boolean.TRUE);
                target.setOnTouchListener((v, ev) -> {
                    if (Boolean.TRUE.equals(v.getTag(TAG_RECALLED_DIM))) {
                        v.cancelLongPress();
                        return false;
                    }
                    return false;
                });
            }
        } else if (Boolean.TRUE.equals(target.getTag(TAG_RECALLED_DIM))) {
            Object origObj = target.getTag(TAG_RECALLED_ORIG_FLAGS);
            if (origObj instanceof Integer) {
                int flags = (Integer) origObj;
                target.setClickable((flags & 1) != 0);
                target.setLongClickable((flags & 2) != 0);
                target.setTag(TAG_RECALLED_ORIG_FLAGS, null);
            }
            target.setTag(TAG_RECALLED_DIM, null);
        }
    }

    private void maybeApplyGlassBottomTab(View v, Activity act, boolean posted) {
        if (!(v instanceof ViewGroup)) return;
        if (!Prefs.isLiquidGlassTabBar()) return;
        if (isCameraContext(act, v) || isNonMainTabHierarchy(v)) return;
        if (TAG_GLASS_BOTTOM.equals(v.getTag())) return;
        ViewGroup curMain = activeBottomBarRef == null ? null : activeBottomBarRef.get();
        if (curMain != null && curMain != v && curMain.isAttachedToWindow()) {
            return;
        }
        ViewGroup vg = (ViewGroup) v;
        if (vg.getChildCount() != 5 && vg.getChildCount() != 4) return;
        if (!looksLikeHomeBottomTabs(vg)) return;

        if (v.getWidth() == 0 && !posted) {
            v.post(() -> maybeApplyGlassBottomTab(v, act, true));
            return;
        }
        int sw = act.getResources().getDisplayMetrics().widthPixels;
        int sh = act.getResources().getDisplayMetrics().heightPixels;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        boolean posMatch = v.getWidth() >= sw * 0.88f
                && v.getHeight() >= M3Theme.dp(act, 44) && v.getHeight() <= M3Theme.dp(act, 96)
                && loc[1] >= sh - M3Theme.dp(act, 118);
        if (!posMatch) {
            if (!posted) v.post(() -> maybeApplyGlassBottomTab(v, act, true));
            return;
        }

        vg.setTag(TAG_GLASS_BOTTOM);
        vg.setClipToPadding(false);
        activeBottomBarRef = new WeakReference<>(vg);

        final LiquidGlassTabDrawable glassTab = new LiquidGlassTabDrawable(act, Prefs.getAccentColor());
        activeGlassTabRef = new WeakReference<>(glassTab);
        glassTab.setTabCount(vg.getChildCount());
        updateTabPillWidths(vg, glassTab, act);
        syncSelectedTab(vg, glassTab);
        vg.setBackground(glassTab);
        vg.setElevation(M3Theme.dp(act, 10));
        clearTabChildBackgrounds(vg, act);
        ensureWindowCallback(act);

        vg.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (Prefs.isLiquidGlassTabBar()) {
                if (view.getBackground() != glassTab) {
                    view.setBackground(glassTab);
                }
                updateTabPillWidths(vg, glassTab, act);
                clearTabChildBackgrounds(vg, act);
                syncSelectedTab(vg, glassTab);
            } else if (view.getBackground() == glassTab) {
                view.setBackground(null);
                view.setElevation(0f);
            }
        });
        vg.getViewTreeObserver().addOnPreDrawListener(() -> {
            if (Prefs.isLiquidGlassTabBar()) {
                if (vg.getBackground() != glassTab) {
                    vg.setBackground(glassTab);
                    clearTabChildBackgrounds(vg, act);
                }
                if (!draggingBar) {
                    syncSelectedTab(vg, glassTab);
                }
            } else if (vg.getBackground() == glassTab) {
                vg.setBackground(null);
                vg.setElevation(0f);
            }
            return true;
        });
    }

    private boolean looksLikeHomeBottomTabs(ViewGroup vg) {
        int matched = 0;
        for (int i = 0; i < vg.getChildCount(); i++) {
            TextView tv = findPrimaryTabLabel(vg.getChildAt(i));
            if (tv == null || tv.getText() == null) continue;
            String s = tv.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (s.contains("фото") || s.contains("текст") || s.equals("60с") || s.equals("15с")) {
                return false;
            }
            if (s.contains("главн") || s.contains("home")
                    || s.contains("друз") || s.contains("friend")
                    || s.contains("входящ") || s.contains("inbox")
                    || s.contains("профил") || s.contains("profile")
                    || s.contains("shop") || s.contains("магаз")) {
                matched++;
            }
        }
        return matched >= 2;
    }

    private void updateTabPillWidths(ViewGroup vg, LiquidGlassTabDrawable glassTab, Context ctx) {
        int count = vg.getChildCount();
        if (count <= 0 || vg.getWidth() <= 0) return;
        float d = ctx.getResources().getDisplayMetrics().density;
        float mh = glassTab.horizontalMarginPx();
        float padH = 2.5f * d;
        float innerLeft = mh + padH;
        float innerRight = vg.getWidth() - mh - padH;
        float innerW = Math.max(1f, innerRight - innerLeft);
        float fallbackCellW = innerW / count;
        float[] centers = new float[count];
        float[] widths = new float[count];
        for (int i = 0; i < count; i++) {
            View child = vg.getChildAt(i);
            int cw = child != null ? child.getWidth() : 0;
            float cx = cw > 0
                    ? (child.getLeft() + child.getRight()) * 0.5f
                    : (innerLeft + fallbackCellW * (i + 0.5f));
            centers[i] = cx;
            float slotW = cw > 0 ? cw : fallbackCellW;
            TextView tv = findPrimaryTabLabel(child);
            float labelW = 0f;
            if (tv != null && tv.getText() != null && tv.getText().length() > 0) {
                labelW = tv.getPaint().measureText(tv.getText().toString());
            }
            float desired = Math.max(M3Theme.dp(ctx, 56), labelW + M3Theme.dp(ctx, 22));
            float edgeCap = Math.max(M3Theme.dp(ctx, 48), Math.min(cx - innerLeft, innerRight - cx) * 2f);
            float maxW = Math.min(slotW * 0.94f, edgeCap);
            widths[i] = Math.min(maxW, Math.max(slotW * 0.80f, desired));
        }
        glassTab.setTabMetrics(centers, widths);
    }

    private void ensureWindowCallback(Activity act) {
        Window win = act == null ? null : act.getWindow();
        if (win == null) return;
        View decor = win.getDecorView();
        if (decor == null || Boolean.TRUE.equals(decor.getTag(TAG_WIN_HOOK))) return;
        Window.Callback orig = win.getCallback();
        if (orig == null) return;
        decor.setTag(TAG_WIN_HOOK, Boolean.TRUE);
        final int touchSlop = ViewConfiguration.get(act).getScaledTouchSlop();

        Window.Callback proxy = (Window.Callback) Proxy.newProxyInstance(
                Window.Callback.class.getClassLoader(),
                new Class<?>[]{Window.Callback.class},
                (p, method, args) -> {
                    String mName = method.getName();
                    if ("dispatchTouchEvent".equals(mName) && args != null && args.length == 1 && args[0] instanceof MotionEvent) {
                        MotionEvent ev = (MotionEvent) args[0];
                        Boolean recHandled = handleRecalledTouch(ev, orig, decor, touchSlop);
                        if (recHandled != null) {
                            return recHandled;
                        }
                        if (act.getClass().getName().contains("MainActivity")) {
                            Boolean tabHandled = handleTabBarTouch(ev, orig, touchSlop, act);
                            if (tabHandled != null) {
                                return tabHandled;
                            }
                        }
                    } else if ("dispatchKeyEvent".equals(mName) && args != null && args.length == 1 && args[0] instanceof KeyEvent) {
                        KeyEvent kev = (KeyEvent) args[0];
                        if (kev.getKeyCode() == KeyEvent.KEYCODE_BACK && kev.getAction() == KeyEvent.ACTION_UP) {
                            ViewGroup vg = activeBottomBarRef == null ? null : activeBottomBarRef.get();
                            LiquidGlassTabDrawable gt = activeGlassTabRef == null ? null : activeGlassTabRef.get();
                            if (vg != null && gt != null) {
                                manualTabIdx = -1;
                                vg.postDelayed(() -> syncSelectedTab(vg, gt), 90L);
                                vg.postDelayed(() -> syncSelectedTab(vg, gt), 250L);
                            }
                        }
                    }
                    try {
                        return method.invoke(orig, args);
                    } catch (InvocationTargetException ite) {
                        Throwable cause = ite.getCause();
                        if (cause != null) throw cause;
                        throw ite;
                    }
                });
        win.setCallback(proxy);
    }

    private Boolean handleRecalledTouch(MotionEvent ev, Window.Callback orig, View decor, int touchSlop) {
        if (inSyntheticTap) return null;
        int act = ev.getActionMasked();
        switch (act) {
            case MotionEvent.ACTION_DOWN:
                cancelRecalledTimer();
                recalledLongCanceled = false;
                if (ev.getPointerCount() == 1 && isPointInRecalledRow(decor, ev.getRawX(), ev.getRawY())) {
                    holdingRecalled = true;
                    recalledDownX = ev.getRawX();
                    recalledDownY = ev.getRawY();
                    final MotionEvent cancelTemplate = MotionEvent.obtain(ev);
                    cancelTemplate.setAction(MotionEvent.ACTION_CANCEL);
                    recalledCancelTask = () -> {
                        if (holdingRecalled) {
                            holdingRecalled = false;
                            recalledLongCanceled = true;
                            try { orig.dispatchTouchEvent(cancelTemplate); } catch (Throwable ignored) {}
                        }
                        cancelTemplate.recycle();
                    };
                    MAIN.postDelayed(recalledCancelTask, 210L);
                } else {
                    holdingRecalled = false;
                }
                return null;
            case MotionEvent.ACTION_MOVE:
                if (holdingRecalled) {
                    if (Math.abs(ev.getRawX() - recalledDownX) > touchSlop
                            || Math.abs(ev.getRawY() - recalledDownY) > touchSlop) {
                        cancelRecalledTimer();
                        holdingRecalled = false;
                    }
                } else if (recalledLongCanceled) {
                    return Boolean.TRUE;
                }
                return null;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                cancelRecalledTimer();
                holdingRecalled = false;
                if (recalledLongCanceled) {
                    recalledLongCanceled = false;
                    return Boolean.TRUE;
                }
                return null;
        }
        return null;
    }

    private void cancelRecalledTimer() {
        if (recalledCancelTask != null) {
            MAIN.removeCallbacks(recalledCancelTask);
            recalledCancelTask = null;
        }
    }

    private boolean isPointInRecalledRow(View v, float rawX, float rawY) {
        if (v == null || !v.isShown()) return false;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        if (rawX < loc[0] || rawX > loc[0] + v.getWidth()
                || rawY < loc[1] || rawY > loc[1] + v.getHeight()) {
            return false;
        }
        if (Boolean.TRUE.equals(v.getTag(TAG_RECALLED_ROW))
                || Boolean.TRUE.equals(v.getTag(TAG_RECALLED_DIM))) {
            return true;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = vg.getChildCount() - 1; i >= 0; i--) {
                if (isPointInRecalledRow(vg.getChildAt(i), rawX, rawY)) {
                    return true;
                }
            }
        }
        return false;
    }

    private Boolean handleTabBarTouch(MotionEvent ev, Window.Callback orig, int touchSlop, Activity activity) {
        if (inSyntheticTap || !Prefs.isLiquidGlassTabBar()) return null;
        ViewGroup vg = activeBottomBarRef == null ? null : activeBottomBarRef.get();
        LiquidGlassTabDrawable glassTab = activeGlassTabRef == null ? null : activeGlassTabRef.get();
        if (vg == null || glassTab == null || !vg.isAttachedToWindow() || !vg.isShown()
                || vg.getWidth() <= 0 || isCameraContext(activity, vg)) {
            trackingBar = false;
            draggingBar = false;
            return null;
        }
        int count = vg.getChildCount();
        if (count <= 0) return null;

        int[] loc = new int[2];
        vg.getLocationOnScreen(loc);
        int barL = loc[0];
        int barT = loc[1];
        int barR = barL + vg.getWidth();
        int barB = barT + vg.getHeight();
        float rawX = ev.getRawX();
        float rawY = ev.getRawY();
        float mh = glassTab.horizontalMarginPx();
        float innerW = Math.max(1f, vg.getWidth() - mh * 2f);
        float cellW = innerW / count;
        int act = ev.getActionMasked();

        switch (act) {
            case MotionEvent.ACTION_DOWN:
                if (rawX >= barL && rawX <= barR && rawY >= barT && rawY <= barB && ev.getPointerCount() == 1) {
                    trackingBar = true;
                    draggingBar = false;
                    downRawX = rawX;
                    downRawY = rawY;
                    downTabIdx = clampTabIdx((int) ((rawX - barL - mh) / cellW), count);
                } else {
                    trackingBar = false;
                    draggingBar = false;
                }
                return null;
            case MotionEvent.ACTION_MOVE:
                if (!trackingBar) return null;
                if (!draggingBar) {
                    float dx = Math.abs(rawX - downRawX);
                    float dy = Math.abs(rawY - downRawY);
                    if (dx > touchSlop * 0.65f && dx > dy * 0.6f) {
                        draggingBar = true;
                        MotionEvent cancelEv = MotionEvent.obtain(ev);
                        cancelEv.setAction(MotionEvent.ACTION_CANCEL);
                        try { orig.dispatchTouchEvent(cancelEv); } catch (Throwable ignored) {}
                        cancelEv.recycle();
                    }
                }
                if (draggingBar) {
                    glassTab.setTabCount(count);
                    glassTab.dragToFraction(fractionForBarX(vg, rawX - barL, mh, cellW, count));
                    return Boolean.TRUE;
                }
                return null;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (draggingBar) {
                    draggingBar = false;
                    trackingBar = false;
                    int targetIdx = nearestNonPublishTab(vg, rawX - barL, mh, cellW, count);
                    glassTab.animateToTab(targetIdx);
                    if (act == MotionEvent.ACTION_UP) {
                        manualTabIdx = targetIdx;
                        View targetChild = vg.getChildAt(targetIdx);
                        if (targetChild != null) {
                            dispatchSyntheticTabTap(orig, targetChild);
                        }
                        vg.postDelayed(() -> syncSelectedTab(vg, glassTab), 140L);
                    }
                    return Boolean.TRUE;
                }
                if (trackingBar) {
                    trackingBar = false;
                    if (act == MotionEvent.ACTION_UP && downTabIdx >= 0 && downTabIdx < count) {
                        if (!isPublishTabChild(vg.getChildAt(downTabIdx), downTabIdx, count)) {
                            manualTabIdx = downTabIdx;
                            glassTab.animateToTab(downTabIdx);
                        }
                        vg.postDelayed(() -> syncSelectedTab(vg, glassTab), 60L);
                        vg.postDelayed(() -> syncSelectedTab(vg, glassTab), 220L);
                    }
                }
                return null;
        }
        return null;
    }

    private float fractionForBarX(ViewGroup vg, float localX, float mh, float cellW, int count) {
        if (count <= 1) return 0f;
        float prevC = tabChildCenterX(vg, 0, mh, cellW);
        if (localX <= prevC) return 0f;
        for (int i = 1; i < count; i++) {
            float curC = tabChildCenterX(vg, i, mh, cellW);
            if (localX <= curC) {
                float span = Math.max(1f, curC - prevC);
                return (i - 1) + (localX - prevC) / span;
            }
            prevC = curC;
        }
        return count - 1f;
    }

    private float tabChildCenterX(ViewGroup vg, int i, float mh, float cellW) {
        View child = vg.getChildAt(i);
        if (child != null && child.getWidth() > 0) {
            return (child.getLeft() + child.getRight()) * 0.5f;
        }
        return mh + cellW * (i + 0.5f);
    }

    private int nearestNonPublishTab(ViewGroup vg, float localX, float mh, float cellW, int count) {
        int bestIdx = Math.max(0, manualTabIdx);
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            View child = vg.getChildAt(i);
            if (isPublishTabChild(child, i, count)) continue;
            float centerX = tabChildCenterX(vg, i, mh, cellW);
            float dist = Math.abs(localX - centerX);
            if (dist < bestDist) {
                bestDist = dist;
                bestIdx = i;
            }
        }
        return clampTabIdx(bestIdx, count);
    }

    private void dispatchSyntheticTabTap(Window.Callback orig, View target) {
        int[] tLoc = new int[2];
        target.getLocationOnScreen(tLoc);
        float cx = tLoc[0] + target.getWidth() * 0.5f;
        float cy = tLoc[1] + target.getHeight() * 0.5f;
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, cx, cy, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 18L, MotionEvent.ACTION_UP, cx, cy, 0);
        inSyntheticTap = true;
        try {
            orig.dispatchTouchEvent(down);
            orig.dispatchTouchEvent(up);
        } catch (Throwable ignored) {
        } finally {
            inSyntheticTap = false;
            down.recycle();
            up.recycle();
        }
    }

    private static int clampTabIdx(int idx, int count) {
        return Math.max(0, Math.min(count - 1, idx));
    }

    private int mapTagToIndex(ViewGroup vg, String tag) {
        if (vg == null || tag == null) return -1;
        int count = vg.getChildCount();
        String up = tag.toUpperCase(Locale.ROOT);
        if (up.contains("HOME")) return 0;
        if (up.contains("FRIEND") || up.contains("FAMILIAR")) {
            return findTabByLabel(vg, "друз", "friend", count >= 2 ? 1 : 0);
        }
        if (up.contains("NOTIFICATION") || up.contains("INBOX") || up.contains("CHAT")) {
            return findTabByLabel(vg, "входящ", "inbox", count >= 4 ? count - 2 : 1);
        }
        if (up.contains("USER") || up.contains("PROFILE")) {
            return findTabByLabel(vg, "профил", "profile", count - 1);
        }
        return -1;
    }

    private int findTabByLabel(ViewGroup vg, String ruSub, String enSub, int fallbackIdx) {
        int count = vg.getChildCount();
        for (int i = 0; i < count; i++) {
            TextView tv = findPrimaryTabLabel(vg.getChildAt(i));
            if (tv != null && tv.getText() != null) {
                String s = tv.getText().toString().toLowerCase(Locale.ROOT);
                if (s.contains(ruSub) || s.contains(enSub)) return i;
            }
        }
        return clampTabIdx(fallbackIdx, count);
    }

    private boolean isPublishTabChild(View child, int idx, int count) {
        if (child == null) return false;
        TextView tv = findPrimaryTabLabel(child);
        if (tv != null && tv.getVisibility() == View.VISIBLE && tv.getText() != null && tv.getText().length() > 0) {
            return false;
        }
        return count >= 5 && idx == count / 2;
    }

    private TextView findPrimaryTabLabel(View v) {
        if (v == null || v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.length() > 0) return (TextView) v;
            return null;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                TextView found = findPrimaryTabLabel(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private boolean hasSelectedState(View v) {
        if (v == null) return false;
        if (v.isSelected() || v.isActivated()) return true;
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (hasSelectedState(vg.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private void syncSelectedTab(ViewGroup vg, LiquidGlassTabDrawable glassTab) {
        if (draggingBar) return;
        int count = vg.getChildCount();
        glassTab.setTabCount(count);

        int darkLabels = 0;
        int lightLabels = 0;
        int bestAlpha = -1;
        int secondAlpha = -1;
        int bestAlphaIdx = -1;

        for (int i = 0; i < count; i++) {
            View child = vg.getChildAt(i);
            if (child == null || isPublishTabChild(child, i, count)) continue;
            TextView tv = findPrimaryTabLabel(child);
            if (tv != null) {
                int c = tv.getCurrentTextColor();
                int lum = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000;
                if (lum < 110) darkLabels++;
                else lightLabels++;

                int effAlpha = Math.round(Color.alpha(c) * child.getAlpha() * tv.getAlpha());
                if (effAlpha > bestAlpha) {
                    secondAlpha = bestAlpha;
                    bestAlpha = effAlpha;
                    bestAlphaIdx = i;
                } else if (effAlpha > secondAlpha) {
                    secondAlpha = effAlpha;
                }
            }
        }
        glassTab.setLightMode(darkLabels > lightLabels);

        int tagIdx = mapTagToIndex(vg, activeMainTabTag);
        if (tagIdx >= 0 && tagIdx < count && !isPublishTabChild(vg.getChildAt(tagIdx), tagIdx, count)) {
            manualTabIdx = tagIdx;
            glassTab.animateToTab(tagIdx);
            return;
        }

        for (int i = 0; i < count; i++) {
            View child = vg.getChildAt(i);
            if (child != null && !isPublishTabChild(child, i, count) && hasSelectedState(child)) {
                manualTabIdx = i;
                glassTab.animateToTab(i);
                return;
            }
        }

        if (bestAlphaIdx >= 0 && bestAlpha >= 225 && (bestAlpha - Math.max(0, secondAlpha)) >= 20) {
            manualTabIdx = bestAlphaIdx;
            glassTab.animateToTab(bestAlphaIdx);
            return;
        }

        if (manualTabIdx >= 0 && manualTabIdx < count) {
            glassTab.animateToTab(manualTabIdx);
        }
    }

    private void clearTabChildBackgrounds(ViewGroup vg, Context ctx) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c != null && c.getBackground() instanceof ColorDrawable) {
                c.setBackgroundColor(Color.TRANSPARENT);
            }
        }
        if (vg.getParent() instanceof View) {
            View pv = (View) vg.getParent();
            Drawable pbg = pv.getBackground();
            if (pbg != null && pv.getHeight() <= M3Theme.dp(ctx, 110)) {
                pv.setBackgroundColor(Color.TRANSPARENT);
            }
        }
    }

    private boolean isNonMainTabHierarchy(View v) {
        android.view.ViewParent p = v.getParent();
        for (int i = 0; i < 6 && p instanceof View; i++) {
            String cn = p.getClass().getName().toLowerCase(Locale.ROOT);
            if (cn.contains("chat") || cn.contains("im_") || cn.contains("photo")
                    || cn.contains("camera") || cn.contains("edit") || cn.contains("album")
                    || cn.contains("comment") || cn.contains("dialog")) {
                return true;
            }
            p = p.getParent();
        }
        return false;
    }

    private View buildEntryButton(Activity activity) {
        M3Theme theme = M3Theme.of(activity);
        LinearLayout card = new LinearLayout(activity);
        card.setTag(TAG_BUTTON);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(M3Theme.rounded(theme.primaryContainer, M3Theme.dp(activity, 22)));
        int pH = M3Theme.dp(activity, 16);
        int pV = M3Theme.dp(activity, 13);
        card.setPadding(pH, pV, pH, pV);

        FrameLayout backBtn = new FrameLayout(activity);
        backBtn.setBackground(M3Theme.ripple(Color.TRANSPARENT, theme.primary, M3Theme.dp(activity, 18)));
        ImageView backIv = new ImageView(activity);
        backIv.setImageDrawable(SvgIcon.of(activity, SvgIcon.BACK, theme.onPrimaryContainer));
        backBtn.addView(backIv, new FrameLayout.LayoutParams(
                M3Theme.dp(activity, 22), M3Theme.dp(activity, 22), Gravity.CENTER));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                M3Theme.dp(activity, 36), M3Theme.dp(activity, 36));
        blp.rightMargin = M3Theme.dp(activity, 8);
        backBtn.setOnClickListener(v -> activity.onBackPressed());
        card.addView(backBtn, blp);

        TextView title = new TextView(activity);
        title.setText("Настройки AirTok");
        title.setTextColor(theme.onPrimaryContainer);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView arrow = new ImageView(activity);
        arrow.setImageDrawable(SvgIcon.of(activity, SvgIcon.CHEVRON, theme.onPrimaryContainer));
        card.addView(arrow, new LinearLayout.LayoutParams(
                M3Theme.dp(activity, 20), M3Theme.dp(activity, 20)));

        card.setOnClickListener(v ->
                activity.startActivity(new Intent(activity, SettingsActivity.class)));
        return card;
    }

    private boolean isFeedPlayerActivity(Activity act) {
        if (act == null) return false;
        String name = act.getClass().getName();
        return name.contains("MainActivity") || name.contains("DetailActivity");
    }

    private boolean isNonFeedHierarchy(View v) {
        android.view.ViewParent p = v.getParent();
        for (int i = 0; i < 10 && p instanceof View; i++) {
            String cn = p.getClass().getName().toLowerCase(Locale.ROOT);
            if (cn.contains("profile") || cn.contains("inbox") || cn.contains("notification")
                    || cn.contains("search") || cn.contains("shop") || cn.contains("discover")
                    || cn.contains("live") || cn.contains("chat") || cn.contains("camera")
                    || cn.contains("record")) {
                return true;
            }
            p = p.getParent();
        }
        return false;
    }

    private boolean hasFeedActionColumn(View root) {
        if (root == null) return false;
        try {
            if (root.getId() != View.NO_ID) {
                String n = root.getResources().getResourceEntryName(root.getId());
                if (n != null && (n.contains("digg") || n.contains("comment") || n.contains("share"))) {
                    return root.isShown();
                }
            }
        } catch (Throwable ignored) {}
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (hasFeedActionColumn(vg.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private void attachAiWatch(View seekMask) {
        if (seekMask == null || Boolean.TRUE.equals(seekMask.getTag(TAG_AI_WATCH))) return;
        seekMask.setTag(TAG_AI_WATCH, Boolean.TRUE);
        seekMask.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> maybeInjectAiButton(v));
        seekMask.getViewTreeObserver().addOnPreDrawListener(() -> {
            maybeInjectAiButton(seekMask);
            return true;
        });
    }

    private boolean isTargetFeedPaused(View target) {
        if (target == null) return false;
        return hasVisiblePlayIcon(target, 0);
    }

    private boolean hasVisiblePlayIcon(View v, int depth) {
        if (v == null || depth > 7 || !v.isShown() || v.getAlpha() < 0.25f) return false;
        if (v instanceof ImageView && v.getId() != View.NO_ID) {
            try {
                String n = v.getResources().getResourceEntryName(v.getId());
                if (n != null) {
                    String nl = n.toLowerCase(Locale.ROOT);
                    if ((nl.contains("play") || nl.contains("pause"))
                            && !nl.contains("playlist") && !nl.contains("player_cover")
                            && !nl.contains("play_count") && v.getWidth() > 0 && v.getWidth() < M3Theme.dp(v.getContext(), 120)) {
                        return true;
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (hasVisiblePlayIcon(vg.getChildAt(i), depth + 1)) return true;
            }
        }
        return false;
    }

    private void maybeInjectAiButton(View seekMask) {
        if (seekMask == null || !seekMask.isShown()) return;
        Activity act = unwrapActivity(seekMask.getContext());
        if (!isFeedPlayerActivity(act) || isCameraContext(act, seekMask) || isNonFeedHierarchy(seekMask)) return;
        if (Prefs.isHideAiButton() || !AiManager.hasAny(act)) return;

        android.view.ViewParent p = seekMask.getParent();
        FrameLayout target = null;
        FrameLayout fallbackFl = null;
        for (int depth = 0; depth < 6 && p instanceof View; depth++) {
            if (p instanceof FrameLayout) {
                FrameLayout fl = (FrameLayout) p;
                if (fallbackFl == null) fallbackFl = fl;
                if (hasFeedActionColumn(fl)) {
                    target = fl;
                    break;
                }
            }
            p = p.getParent();
        }
        if (target == null) target = fallbackFl;
        if (target == null || !target.isShown()) return;
        if (target.findViewWithTag(TAG_AI_BTN) != null) return;

        final FrameLayout hostTarget = target;
        M3Theme theme = M3Theme.of(act);
        int size = M3Theme.dp(act, 42);
        FrameLayout btn = new FrameLayout(act);
        btn.setTag(TAG_AI_BTN);
        btn.setBackground(M3Theme.glassOrRipple(
                act, 0xCC1B1822, theme.primary, 21f));
        btn.setElevation(M3Theme.dp(act, 10));

        ImageView icon = new ImageView(act);
        icon.setImageDrawable(SvgIcon.of(act, SvgIcon.BOT, theme.primary));
        int pad = M3Theme.dp(act, 9);
        btn.addView(icon, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        btn.setPadding(pad, pad, pad, pad);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                size, size, Gravity.END | Gravity.CENTER_VERTICAL);
        lp.rightMargin = M3Theme.dp(act, 10);
        lp.topMargin = -M3Theme.dp(act, 68);
        btn.setOnClickListener(v -> AiManager.showSummarySheet(act, isTargetFeedPaused(hostTarget)));
        target.addView(btn, lp);
        btn.bringToFront();
    }

    private static Activity unwrapActivity(Context ctx) {
        while (ctx instanceof ContextWrapper) {
            if (ctx instanceof Activity) return (Activity) ctx;
            ctx = ((ContextWrapper) ctx).getBaseContext();
        }
        return null;
    }

    @Override public void onActivityPaused(Activity a) { PluginManager.dispatchPaused(a); }
    @Override public void onActivityStopped(Activity a) { LockManager.onStopped(a); }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle outState) {}
    @Override public void onActivityDestroyed(Activity a) {}
}
