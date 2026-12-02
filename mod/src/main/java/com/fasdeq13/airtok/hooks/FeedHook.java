package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.ai.AiManager;
import com.fasdeq13.airtok.core.Prefs;

import com.ss.android.ugc.aweme.feed.model.Aweme;
import com.ss.android.ugc.aweme.feed.model.FeedItemList;

import java.lang.reflect.Field;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class FeedHook {

    private static final int MAX_SEEN = 4000;
    private static final long REPEAT_COOLDOWN_MS = 6000L;
    private static final Map<String, Long> SEEN_AIDS =
            Collections.synchronizedMap(new LinkedHashMap<String, Long>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Long> eldest) {
                    return size() > MAX_SEEN;
                }
            });
    private static final ThreadLocal<SimpleDateFormat> DATE_FMT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()));

    private FeedHook() {}

    public static List<Aweme> filterItems(FeedItemList feed) {
        if (feed == null) return null;
        List<Aweme> items = feed.getItems();
        if (items == null || items.isEmpty()) return items;

        boolean hideLive = Prefs.isHideLive();
        boolean hidePhoto = Prefs.isHidePhoto();
        boolean noRepeats = Prefs.isNoRepeats();
        boolean skipAds = Prefs.isSponsorBlock();

        long now = System.currentTimeMillis();
        try {
            java.util.List<Aweme> out = new java.util.ArrayList<>(items.size());
            boolean modified = false;
            for (Aweme item : items) {
                if (item == null) continue;
                DownloadHook.unlockAweme(item);
                if (skipAds && isSponsoredItem(item)) {
                    modified = true;
                    continue;
                }
                int type = item.getAwemeType();
                if (hideLive && (type == 101 || item.isLiveReplay() || item.getLiveId() > 0L)) {
                    modified = true;
                    continue;
                }
                if (hidePhoto && (type == 150 || item.getPhotoModeImageInfo() != null)) {
                    modified = true;
                    continue;
                }
                if (noRepeats && items.size() > 1) {
                    String aid = item.getAid();
                    if (aid != null && !aid.isEmpty()) {
                        Long seenAt = SEEN_AIDS.get(aid);
                        if (seenAt != null && (now - seenAt) > REPEAT_COOLDOWN_MS) {
                            modified = true;
                            continue;
                        }
                    }
                }
                out.add(item);
            }
            if (modified) {
                try {
                    items.clear();
                    items.addAll(out);
                } catch (Throwable ignored) {
                    try {
                        feed.setItems(out);
                    } catch (Throwable ignored2) {}
                    return out;
                }
            }
        } catch (Throwable ignored) {}
        return items;
    }

    private static boolean isSponsoredItem(Aweme item) {
        if (item == null) return false;
        try {
            if (item.isAd() || item.getAwemeRawAd() != null || item.isWithPromotionalMusic()) {
                return true;
            }
            int type = item.getAwemeType();
            if (type == 53) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    public static String getDesc(Aweme aweme) {
        if (aweme == null) return null;
        DownloadHook.unlockAweme(aweme);
        try {
            String aid = aweme.getAid();
            if (aid != null && !aid.isEmpty()) {
                SponsorBlockHook.setActive(aid, 0L);
                if (Prefs.isNoRepeats() && !SEEN_AIDS.containsKey(aid)) {
                    SEEN_AIDS.put(aid, System.currentTimeMillis());
                }
            }
        } catch (Throwable ignored) {}
        String desc = aweme.getDesc();
        try {
            AiManager.setActiveAweme(aweme, desc);
        } catch (Throwable ignored) {}
        return desc;
    }

    public static void onBindPost(Object holder, Object item) {
        try {
            Aweme aweme = extractAweme(item);
            if (aweme == null) aweme = extractAweme(holder);
            if (aweme == null) return;
            DownloadHook.unlockAweme(aweme);
            String aid = aweme.getAid();
            long dur = 0L;
            try {
                if (aweme.getVideo() != null) dur = aweme.getVideo().getDuration();
            } catch (Throwable ignored) {}
            if (aid != null && !aid.isEmpty()) {
                SponsorBlockHook.setActive(aid, dur);
            }
            AiManager.setActiveAweme(aweme, aweme.getDesc());
            boolean createBadge = holder != null && (holder.getClass().getName().contains("VideoDesc")
                    || holder.getClass().getName().contains("VideoAuthorInfo"));
            attachDateBadge(holder, aweme, createBadge);
        } catch (Throwable ignored) {}
    }

    public static void onBindAuthor(Object holder) {
        try {
            if (holder == null) return;
            Aweme aweme = extractAweme(holder);
            if (aweme != null) {
                attachDateBadge(holder, aweme, true);
            }
        } catch (Throwable ignored) {}
    }

    private static void attachDateBadge(Object holder, Aweme aweme, boolean createIfMissing) {
        if (holder == null) return;
        android.view.View root = extractView(holder);
        if (root == null) return;
        String dateText = Prefs.isShowVideoDate() ? formatAwemeDate(aweme) : null;
        root.post(() -> updateDateViewTree(root, dateText, createIfMissing));
    }

    private static void updateDateViewTree(android.view.View root, String dateText, boolean createIfMissing) {
        if (!(root instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup vg = (android.view.ViewGroup) root;
        android.widget.TextView existing = findDateBadgeGlobal(vg);
        if (dateText == null) {
            if (existing != null) existing.setVisibility(android.view.View.GONE);
            return;
        }
        android.widget.TextView tv = existing;
        if (tv == null) {
            if (!createIfMissing) return;
            android.view.ViewGroup targetParent = findBestVerticalHost(vg);
            if (targetParent == null) return;
            float d = vg.getResources().getDisplayMetrics().density;
            tv = new android.widget.TextView(vg.getContext());
            tv.setTag("airtok_video_date");
            tv.setSingleLine(true);
            tv.setMaxLines(1);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tv.setTextColor(0xF5FFFFFF);
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tv.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            tv.setShadowLayer(2f, 0f, 1f, 0x99000000);
            android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
            pill.setColor(0x5A000000);
            pill.setCornerRadius(10f * d);
            pill.setStroke(Math.max(1, Math.round(0.8f * d)), 0x44FFFFFF);
            tv.setBackground(pill);
            tv.setPadding(Math.round(8f * d), Math.round(2.5f * d), Math.round(8f * d), Math.round(2.5f * d));
            android.view.ViewGroup.MarginLayoutParams lp = new android.view.ViewGroup.MarginLayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(3f * d);
            lp.bottomMargin = Math.round(13f * d);
            int insertIdx = Math.min(1, targetParent.getChildCount());
            targetParent.addView(tv, insertIdx, lp);
        }
        tv.setVisibility(android.view.View.VISIBLE);
        String pillText = "\uD83D\uDD52 " + dateText;
        if (!pillText.equals(tv.getText().toString())) {
            tv.setText(pillText);
        }
    }

    private static android.widget.TextView findDateBadgeGlobal(android.view.ViewGroup vg) {
        android.view.View cur = vg;
        for (int i = 0; i < 4 && cur != null; i++) {
            android.view.View found = cur.findViewWithTag("airtok_video_date");
            if (found instanceof android.widget.TextView) return (android.widget.TextView) found;
            android.view.ViewParent p = cur.getParent();
            cur = p instanceof android.view.View ? (android.view.View) p : null;
        }
        return null;
    }

    private static android.view.ViewGroup findBestVerticalHost(android.view.ViewGroup root) {
        android.view.ViewParent p = root.getParent();
        android.view.ViewGroup sharedVertical = null;
        for (int depth = 0; depth < 4 && p instanceof android.view.ViewGroup; depth++) {
            android.view.ViewGroup pg = (android.view.ViewGroup) p;
            if (pg.getVisibility() == android.view.View.VISIBLE
                    && pg instanceof android.widget.LinearLayout
                    && ((android.widget.LinearLayout) pg).getOrientation() == android.widget.LinearLayout.VERTICAL) {
                sharedVertical = pg;
            }
            p = pg.getParent();
        }
        if (sharedVertical != null) {
            return sharedVertical;
        }
        if (root.getVisibility() == android.view.View.VISIBLE
                && root instanceof android.widget.LinearLayout
                && ((android.widget.LinearLayout) root).getOrientation() == android.widget.LinearLayout.VERTICAL) {
            return root;
        }
        for (int i = 0; i < root.getChildCount(); i++) {
            android.view.View c = root.getChildAt(i);
            if (c.getVisibility() == android.view.View.VISIBLE
                    && c instanceof android.widget.LinearLayout
                    && ((android.widget.LinearLayout) c).getOrientation() == android.widget.LinearLayout.VERTICAL) {
                return (android.view.ViewGroup) c;
            }
        }
        return null;
    }

    private static android.view.View extractView(Object obj) {
        if (obj == null) return null;
        if (obj instanceof android.view.View) return (android.view.View) obj;
        String[] getters = {"getContainerView", "getView", "LJJIIJ", "LJJIII"};
        for (String name : getters) {
            try {
                java.lang.reflect.Method m = obj.getClass().getMethod(name);
                Object r = m.invoke(obj);
                if (r instanceof android.view.View) return (android.view.View) r;
            } catch (Throwable ignored) {}
        }
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (android.view.View.class.isAssignableFrom(f.getType())) {
                    try {
                        f.setAccessible(true);
                        Object v = f.get(obj);
                        if (v instanceof android.view.View) return (android.view.View) v;
                    } catch (Throwable ignored) {}
                }
            }
        }
        return null;
    }

    private static Aweme extractAweme(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Aweme) return (Aweme) obj;
        try {
            java.lang.reflect.Method m = obj.getClass().getMethod("getAweme");
            Object r = m.invoke(obj);
            if (r instanceof Aweme) return (Aweme) r;
        } catch (Throwable ignored) {}
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(obj);
                    if (v instanceof Aweme) return (Aweme) v;
                    if (v != null && v.getClass().getName().contains("VideoItemParams")) {
                        Aweme inner = extractAwemeDirect(v);
                        if (inner != null) return inner;
                    }
                } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    private static Aweme extractAwemeDirect(Object obj) {
        try {
            java.lang.reflect.Method m = obj.getClass().getMethod("getAweme");
            Object r = m.invoke(obj);
            if (r instanceof Aweme) return (Aweme) r;
        } catch (Throwable ignored) {}
        for (Field f : obj.getClass().getDeclaredFields()) {
            if (Aweme.class.isAssignableFrom(f.getType())) {
                try {
                    f.setAccessible(true);
                    return (Aweme) f.get(obj);
                } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    private static String formatAwemeDate(Aweme aweme) {
        try {
            long sec = aweme.getCreateTime();
            if (sec > 100000000000L) sec /= 1000L;
            if (sec <= 1000000000L) return null;
            return DATE_FMT.get().format(new Date(sec * 1000L));
        } catch (Throwable ignored) {
            return null;
        }
    }
}
