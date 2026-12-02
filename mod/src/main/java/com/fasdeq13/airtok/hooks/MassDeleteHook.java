package com.fasdeq13.airtok.hooks;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.CookieManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.ui.M3Theme;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class MassDeleteHook {

    public static final int KIND_SAVED = 1;
    public static final int KIND_REPOSTS = 2;
    public static final int KIND_LIKES = 3;

    private static volatile boolean running = false;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String DEFAULT_HOST = "https://api16-normal-c-useast1a.tiktokv.com";

    public interface ProgressSink {
        boolean isCancelled();
        void onPhase(String text, boolean indeterminate, float progress);
    }

    private MassDeleteHook() {}

    public static void startWithDoubleConfirm(Activity activity, M3Theme theme, int kind) {
        if (running) {
            Toast.makeText(activity, "Удаление уже выполняется...", Toast.LENGTH_SHORT).show();
            return;
        }
        String label = kindName(kind);
        showConfirmDialog(activity, theme,
                "Удалить все " + label + "?",
                "Действие затронет все элементы в вашем аккаунте.",
                "Продолжить",
                () -> showConfirmDialog(activity, theme,
                        "Точно удалить " + label + "?",
                        "Отменить это действие будет невозможно.",
                        "Удалить навсегда",
                        () -> execute(activity, theme, kind)));
    }

    private static String kindName(int kind) {
        switch (kind) {
            case KIND_SAVED: return "сохранённые";
            case KIND_REPOSTS: return "репосты";
            default: return "лайки";
        }
    }

    private static String tabTitle(int kind) {
        switch (kind) {
            case KIND_SAVED: return "Сохранённые";
            case KIND_REPOSTS: return "Репосты";
            default: return "Лайки";
        }
    }

    private static void showConfirmDialog(
            Activity activity, M3Theme theme,
            String titleStr, String msgStr, String yesStr, Runnable onYes) {
        Dialog d = new Dialog(activity);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(activity, 28)));
        int p = M3Theme.dp(activity, 22);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(activity);
        title.setText(titleStr);
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);

        TextView msg = new TextView(activity);
        msg.setText(msgStr);
        msg.setTextColor(theme.onSurfaceVariant);
        msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = M3Theme.dp(activity, 8);
        mlp.bottomMargin = M3Theme.dp(activity, 20);
        root.addView(msg, mlp);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);

        TextView no = new TextView(activity);
        no.setText("Отмена");
        no.setTextColor(theme.onSurfaceVariant);
        no.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        no.setPadding(M3Theme.dp(activity, 16), M3Theme.dp(activity, 10),
                M3Theme.dp(activity, 16), M3Theme.dp(activity, 10));
        no.setOnClickListener(v -> d.dismiss());
        row.addView(no);

        TextView yes = new TextView(activity);
        yes.setText(yesStr);
        yes.setTextColor(0xFFFFFFFF);
        yes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        yes.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        yes.setBackground(M3Theme.ripple(0xFFD32F2F, 0xFFFFFFFF, M3Theme.dp(activity, 20)));
        yes.setPadding(M3Theme.dp(activity, 18), M3Theme.dp(activity, 10),
                M3Theme.dp(activity, 18), M3Theme.dp(activity, 10));
        yes.setOnClickListener(v -> {
            d.dismiss();
            onYes.run();
        });
        row.addView(yes);

        root.addView(row);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.88f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private static void execute(Activity activity, M3Theme theme, int kind) {
        running = true;
        final String tabName = tabTitle(kind);
        final boolean[] cancelled = new boolean[]{false};

        Dialog dlg = new Dialog(activity);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(false);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(activity, 28)));
        int p = M3Theme.dp(activity, 22);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(activity);
        title.setText("Удаление · " + tabName);
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);

        final WavyLoaderView waveView = new WavyLoaderView(activity);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(activity, 26));
        wlp.topMargin = M3Theme.dp(activity, 16);
        wlp.bottomMargin = M3Theme.dp(activity, 12);
        root.addView(waveView, wlp);

        final TextView statusTv = new TextView(activity);
        statusTv.setText("Поиск видео во вкладке " + tabName + "...");
        statusTv.setTextColor(theme.onSurfaceVariant);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = M3Theme.dp(activity, 16);
        root.addView(statusTv, slp);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        final TextView actionBtn = new TextView(activity);
        actionBtn.setText("Отмена");
        actionBtn.setTextColor(theme.primary);
        actionBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        actionBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        actionBtn.setBackground(M3Theme.ripple(theme.surfaceContainerHigh, theme.primary, M3Theme.dp(activity, 16)));
        actionBtn.setPadding(M3Theme.dp(activity, 18), M3Theme.dp(activity, 9),
                M3Theme.dp(activity, 18), M3Theme.dp(activity, 9));
        actionBtn.setOnClickListener(v -> {
            cancelled[0] = true;
            dlg.dismiss();
        });
        btnRow.addView(actionBtn);
        root.addView(btnRow);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.88f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();

        ProgressSink sink = new ProgressSink() {
            @Override public boolean isCancelled() { return cancelled[0]; }
            @Override
            public void onPhase(String text, boolean indeterminate, float progress) {
                MAIN.post(() -> {
                    if (dlg.isShowing()) {
                        statusTv.setText(text);
                        waveView.setState(indeterminate, progress);
                    }
                });
            }
        };

        new Thread(() -> {
            String resultMsg;
            float endProg = 1f;
            try {
                Object userSvc = getUserService();
                String uid = readUserString(userSvc, "getCurUserId");
                String secUid = readCurSecUid(userSvc);
                if (uid == null || uid.isEmpty()) {
                    resultMsg = "Сначала войдите в аккаунт TikTok";
                    endProg = 0f;
                } else {
                    int[] res = runPurge(uid, secUid == null ? "" : secUid, kind, sink);
                    int found = res[0];
                    int removed = res[1];
                    if (cancelled[0]) {
                        resultMsg = "Остановлено. Удалено: " + removed;
                    } else if (found == 0) {
                        resultMsg = "Во вкладке " + tabName + " нету видео";
                        endProg = 0f;
                    } else if (removed == 0) {
                        resultMsg = "Найдено видео: " + found + ", но TikTok отклонил удаление. Переоткройте профиль и повторите.";
                        endProg = 0f;
                    } else {
                        resultMsg = "Готово! Удалено видео: " + removed;
                        endProg = 1f;
                    }
                }
            } catch (Throwable t) {
                resultMsg = "Ошибка очистки: " + t.getMessage();
                endProg = 0f;
            } finally {
                running = false;
            }
            final String finalMsg = resultMsg;
            final float fp = endProg;
            MAIN.post(() -> {
                if (!dlg.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
                waveView.setState(false, fp);
                statusTv.setText(finalMsg);
                actionBtn.setText("ОК");
                dlg.setCancelable(true);
                actionBtn.setOnClickListener(v -> dlg.dismiss());
            });
        }, "airtok-mass-delete").start();
    }

    private static final class WavyLoaderView extends View {
        private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wavePath = new Path();
        private final float density;
        private boolean indeterminate = true;
        private float progress = 0f;
        private boolean attached = false;
        private final Runnable ticker = () -> {
            if (attached && isShown()) {
                invalidate();
            }
        };

        WavyLoaderView(Context ctx) {
            super(ctx);
            density = ctx.getResources().getDisplayMetrics().density;
            activePaint.setStyle(Paint.Style.STROKE);
            activePaint.setStrokeCap(Paint.Cap.ROUND);
            activePaint.setStrokeWidth(3.4f * density);
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);
            trackPaint.setStrokeWidth(3.2f * density);
        }

        void setState(boolean indet, float prog) {
            this.indeterminate = indet;
            this.progress = Math.max(0f, Math.min(1f, prog));
            invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            attached = true;
            invalidate();
        }

        @Override
        protected void onDetachedFromWindow() {
            attached = false;
            removeCallbacks(ticker);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            int accent = Prefs.getAccentColor();
            activePaint.setColor(accent);
            trackPaint.setColor(Color.argb(64, Color.red(accent), Color.green(accent), Color.blue(accent)));

            float cy = h * 0.5f;
            float pad = 4f * density;
            float startX = pad;
            float endX = Math.max(startX + 1f, w - pad);
            float totalW = endX - startX;

            float segStart;
            float segEnd;
            if (indeterminate) {
                float cycle = (SystemClock.uptimeMillis() % 1400L) / 1400f;
                float span = totalW * 0.42f;
                float center = startX - span * 0.5f + cycle * (totalW + span);
                segStart = Math.max(startX, center - span * 0.5f);
                segEnd = Math.min(endX, center + span * 0.5f);
                canvas.drawLine(startX, cy, endX, cy, trackPaint);
            } else {
                segStart = startX;
                segEnd = startX + totalW * progress;
                if (segEnd < endX - 2f * density) {
                    canvas.drawLine(segEnd + 2.5f * density, cy, endX, cy, trackPaint);
                }
            }

            if (segEnd > segStart + 2f * density) {
                float phase = (SystemClock.uptimeMillis() % 1200L) / 1200f * (float) (2.0 * Math.PI);
                float amp = 3.2f * density;
                float waveLen = 20f * density;
                wavePath.reset();
                float step = 2.2f * density;
                boolean first = true;
                for (float x = segStart; x <= segEnd; x += step) {
                    float fadeL = Math.min(1f, (x - segStart) / (6f * density));
                    float fadeR = indeterminate ? Math.min(1f, (segEnd - x) / (6f * density)) : 1f;
                    float y = cy + (float) Math.sin((x - startX) / waveLen * 2.0 * Math.PI - phase)
                            * amp * Math.min(fadeL, fadeR);
                    if (first) {
                        wavePath.moveTo(x, y);
                        first = false;
                    } else {
                        wavePath.lineTo(x, y);
                    }
                }
                canvas.drawPath(wavePath, activePaint);
            }

            if (attached && (indeterminate || (progress > 0f && progress < 1f))) {
                removeCallbacks(ticker);
                postDelayed(ticker, 36L);
            }
        }
    }

    private static String resolveHost() {
        try {
            Object v = Class.forName("X.04Bf").getField("LIZJ").get(null);
            if (v instanceof String && ((String) v).startsWith("http")) {
                return ((String) v).replaceAll("/+$", "");
            }
        } catch (Throwable ignored) {}
        return DEFAULT_HOST;
    }

    private static Object getUserService() {
        try {
            Class<?> holder = Class.forName("X.04E7");
            for (Method m : holder.getMethods()) {
                if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0) {
                    Object svc = m.invoke(null);
                    if (hasValidUid(svc)) return svc;
                }
            }
        } catch (Throwable ignored) {}
        try {
            Class<?> sm = Class.forName("com.ss.android.ugc.aweme.framework.services.ServiceManager");
            Object inst = sm.getMethod("get").invoke(null);
            Class<?> accCls = Class.forName("com.ss.android.ugc.aweme.IAccountService");
            Object acc = sm.getMethod("getService", Class.class).invoke(inst, accCls);
            if (acc != null) {
                for (Method m : acc.getClass().getMethods()) {
                    if (m.getParameterTypes().length == 0 && !m.getReturnType().isPrimitive()) {
                        try {
                            Object svc = m.invoke(acc);
                            if (hasValidUid(svc)) return svc;
                        } catch (Throwable ignored) {}
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean hasValidUid(Object svc) {
        if (svc == null) return false;
        String uid = readUserString(svc, "getCurUserId");
        return uid != null && !uid.isEmpty();
    }

    private static String readCurSecUid(Object svc) {
        String s = readUserString(svc, "getCurSecUserId");
        if (s != null && !s.isEmpty()) return s;
        try {
            Object u = svc.getClass().getMethod("getCurUser").invoke(svc);
            if (u != null) {
                Object sec = u.getClass().getMethod("getSecUid").invoke(u);
                if (sec != null && !sec.toString().isEmpty()) return sec.toString();
            }
        } catch (Throwable ignored) {}
        return "";
    }

    private static String readUserString(Object svc, String method) {
        if (svc == null) return null;
        try {
            Object v = svc.getClass().getMethod(method).invoke(svc);
            if (v != null && !v.toString().isEmpty() && !"0".equals(v.toString())) {
                return v.toString();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static int[] runPurge(String uid, String secUid, int kind, ProgressSink sink) {
        String cookie = collectCookies();
        if (kind == KIND_LIKES) {
            return purgeLikes(uid, secUid, cookie, sink);
        } else if (kind == KIND_SAVED) {
            return purgeSaved(uid, secUid, cookie, sink);
        } else {
            return purgeReposts(uid, secUid, cookie, sink);
        }
    }

    private static String collectCookies() {
        try {
            CookieManager cm = CookieManager.getInstance();
            if (cm == null) return "";
            String host = resolveHost();
            StringBuilder sb = new StringBuilder();
            for (String h : new String[]{"https://www.tiktok.com", host, DEFAULT_HOST}) {
                String c = cm.getCookie(h);
                if (c != null && !c.isEmpty()) {
                    if (sb.length() > 0) sb.append("; ");
                    sb.append(c);
                }
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static int[] purgeLikes(String uid, String secUid, String cookie, ProgressSink sink) {
        int foundTotal = 0;
        int removed = 0;
        long cursor = 0L;
        for (int page = 0; page < 50 && !sink.isCancelled(); page++) {
            List<String> aids = new ArrayList<>();
            long nextCursor = -1L;
            boolean hasMore = false;
            try {
                Class<?> apiCls = Class.forName("X.1UtR");
                Object inst = apiCls.getField("LIZIZ").get(null);
                Object obs = null;
                for (Method m : apiCls.getMethods()) {
                    if ("LIZLLL".equals(m.getName()) && m.getParameterTypes().length == 5) {
                        obs = m.invoke(inst, 0, 1, cursor, secUid == null ? "" : secUid, 30);
                        break;
                    }
                }
                Object resp = invokeBlocking(obs);
                if (resp != null) {
                    extractAidsFromObject(resp, aids, 0);
                    nextCursor = readCursor(resp);
                    hasMore = readHasMore(resp);
                }
            } catch (Throwable ignored) {}

            if (aids.isEmpty() && !sink.isCancelled()) {
                aids = fetchAidPage("/aweme/v1/aweme/favorite/?invalid_item_count=0"
                        + "&is_hiding_invalid_item=1&max_cursor=" + cursor
                        + "&sec_user_id=" + secUid + "&count=30"
                        + "&aid=1233&app_name=musical_ly&version_code=2024800030", cookie);
            }
            if (aids.isEmpty()) break;
            foundTotal += aids.size();
            for (int i = 0; i < aids.size() && !sink.isCancelled(); i++) {
                String aid = aids.get(i);
                if (unlikeItem(aid, cookie)) removed++;
                sink.onPhase("Удаление лайков: " + removed + " / " + foundTotal,
                        false, Math.min(0.98f, removed / (float) Math.max(1, foundTotal)));
            }
            cursor = (nextCursor > cursor) ? nextCursor : (cursor + aids.size());
            if (!hasMore && aids.size() < 5) break;
        }
        return new int[]{foundTotal, removed};
    }

    private static int[] purgeSaved(String uid, String secUid, String cookie, ProgressSink sink) {
        int foundTotal = 0;
        int removed = 0;
        long cursor = 0L;
        Object agent = newCollectionAgent();
        for (int page = 0; page < 40 && !sink.isCancelled(); page++) {
            List<String> aids = new ArrayList<>();
            long nextCursor = -1L;
            boolean hasMore = false;
            try {
                Class<?> apiCls = Class.forName("X.1UtR");
                Object inst = apiCls.getField("LIZIZ").get(null);
                Object obs = null;
                for (Method m : apiCls.getMethods()) {
                    if ("LIZ".equals(m.getName()) && m.getParameterTypes().length == 2) {
                        obs = m.invoke(inst, cursor, 30);
                        break;
                    }
                }
                Object resp = invokeBlocking(obs);
                if (resp != null) {
                    extractAidsFromObject(resp, aids, 0);
                    nextCursor = readCursor(resp);
                    hasMore = readHasMore(resp);
                }
            } catch (Throwable ignored) {}

            if (aids.isEmpty() && !sink.isCancelled()) {
                aids = fetchAidPage("/aweme/v1/aweme/listcollection/?user_id=" + uid
                        + "&sec_user_id=" + secUid + "&count=30&cursor=" + cursor
                        + "&aid=1233&app_name=musical_ly&version_code=2024800030", cookie);
            }
            if (aids.isEmpty()) break;
            foundTotal += aids.size();
            for (int i = 0; i < aids.size() && !sink.isCancelled(); i++) {
                String aid = aids.get(i);
                if (uncollectItem(agent, aid, cookie)) removed++;
                sink.onPhase("Удаление сохранённых: " + removed + " / " + foundTotal,
                        false, Math.min(0.98f, removed / (float) Math.max(1, foundTotal)));
            }
            cursor = (nextCursor > cursor) ? nextCursor : (cursor + aids.size());
            if (!hasMore && aids.size() < 5) break;
        }
        return new int[]{foundTotal, removed};
    }

    private static int[] purgeReposts(String uid, String secUid, String cookie, ProgressSink sink) {
        int foundTotal = 0;
        int removed = 0;
        long cursor = 0L;
        for (int page = 0; page < 40 && !sink.isCancelled(); page++) {
            List<String> aids = new ArrayList<>();
            long nextCursor = -1L;
            boolean hasMore = false;
            try {
                Class<?> apiCls = Class.forName("com.ss.android.ugc.aweme.upvote.api.UpvoteApi");
                Object inst = apiCls.getField("LIZIZ").get(null);
                Object obs = null;
                for (Method m : apiCls.getMethods()) {
                    if ("getRepostVideoList".equals(m.getName()) && m.getParameterTypes().length == 8) {
                        obs = m.invoke(inst, uid, cursor, 20, 0, null, null, null, null);
                        break;
                    }
                }
                Object resp = invokeBlocking(obs);
                if (resp != null) {
                    extractAidsFromObject(resp, aids, 0);
                    nextCursor = readCursor(resp);
                    hasMore = readHasMore(resp);
                }
            } catch (Throwable ignored) {}

            if (aids.isEmpty() && !sink.isCancelled()) {
                aids = fetchAidPage("/tiktok/v1/upvote/item/list?user_id=" + uid
                        + "&offset=" + cursor + "&count=20&scene=0"
                        + "&aid=1233&app_name=musical_ly&version_code=2024800030", cookie);
            }
            if (aids.isEmpty()) break;
            foundTotal += aids.size();
            for (int i = 0; i < aids.size() && !sink.isCancelled(); i++) {
                String aid = aids.get(i);
                if (deleteRepostItem(aid, cookie)) removed++;
                sink.onPhase("Удаление репостов: " + removed + " / " + foundTotal,
                        false, Math.min(0.98f, removed / (float) Math.max(1, foundTotal)));
            }
            cursor = (nextCursor > cursor) ? nextCursor : (cursor + aids.size());
            if (!hasMore && aids.size() < 5) break;
        }
        return new int[]{foundTotal, removed};
    }

    private static Object invokeBlocking(Object obs) {
        if (obs == null) return null;
        for (String bn : new String[]{"LIZLLL", "LJFF", "blockingFirst", "blockingSingle", "blockingGet"}) {
            try {
                Method m = obs.getClass().getMethod(bn);
                Object r = m.invoke(obs);
                if (r != null) return r;
            } catch (Throwable ignored) {}
        }
        try {
            for (Method m : obs.getClass().getMethods()) {
                if ("LIZJ".equals(m.getName()) && m.getParameterTypes().length == 1) {
                    Class<?> cbCls = m.getParameterTypes()[0];
                    if (!cbCls.isInterface()) continue;
                    final Object[] box = new Object[1];
                    final CountDownLatch latch = new CountDownLatch(1);
                    Object cb = java.lang.reflect.Proxy.newProxyInstance(
                            cbCls.getClassLoader(),
                            new Class<?>[]{cbCls},
                            (p, method, args) -> {
                                String mn = method.getName();
                                if ("onNext".equals(mn) || "onSuccess".equals(mn)) {
                                    if (args != null && args.length > 0 && box[0] == null) box[0] = args[0];
                                } else if ("onComplete".equals(mn) || "onError".equals(mn)) {
                                    latch.countDown();
                                }
                                return null;
                            });
                    m.invoke(obs, cb);
                    latch.await(5, TimeUnit.SECONDS);
                    if (box[0] != null) return box[0];
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void extractAidsFromObject(Object obj, List<String> out, int depth) {
        if (obj == null || depth > 3) return;
        if (obj instanceof Collection) {
            for (Object item : (Collection<?>) obj) {
                extractAidsFromObject(item, out, depth + 1);
            }
            return;
        }
        try {
            Method getAid = obj.getClass().getMethod("getAid");
            Object aid = getAid.invoke(obj);
            if (aid instanceof String && !((String) aid).isEmpty() && !out.contains(aid)) {
                out.add((String) aid);
                return;
            }
        } catch (Throwable ignored) {}
        for (String mn : new String[]{"getItemId", "getAwemeId", "getItems", "getAwemeList", "getList", "getData", "getUpvotes"}) {
            try {
                Method m = obj.getClass().getMethod(mn);
                Object v = m.invoke(obj);
                if (v instanceof String && !((String) v).isEmpty()) {
                    if (!out.contains(v)) out.add((String) v);
                    return;
                }
                if (v instanceof Collection) {
                    extractAidsFromObject(v, out, depth + 1);
                }
            } catch (Throwable ignored) {}
        }
        if (depth >= 2) return;
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                try {
                    Class<?> ft = f.getType();
                    if (ft.isPrimitive() || ft.isArray()) continue;
                    f.setAccessible(true);
                    Object v = f.get(obj);
                    if (v instanceof Collection) {
                        extractAidsFromObject(v, out, depth + 1);
                    } else if (v instanceof String && ("aid".equals(f.getName()) || "itemId".equals(f.getName()) || "awemeId".equals(f.getName()))) {
                        String s = (String) v;
                        if (!s.isEmpty() && !out.contains(s)) out.add(s);
                    }
                } catch (Throwable ignored) {}
            }
        }
    }

    private static long readCursor(Object resp) {
        for (String mn : new String[]{"getMaxCursor", "getCursor", "getOffset"}) {
            try {
                Object v = resp.getClass().getMethod(mn).invoke(resp);
                if (v instanceof Number) return ((Number) v).longValue();
            } catch (Throwable ignored) {}
        }
        return -1L;
    }

    private static boolean readHasMore(Object resp) {
        for (String mn : new String[]{"isHasMore", "getHasMore"}) {
            try {
                Object v = resp.getClass().getMethod(mn).invoke(resp);
                if (v instanceof Boolean) return (Boolean) v;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static List<String> fetchAidPage(String path, String cookie) {
        List<String> out = new ArrayList<>();
        String body = apiRequest(path, "GET", cookie);
        if (body == null || body.isEmpty()) return out;
        try {
            JSONObject obj = new JSONObject(body);
            Set<String> seen = new LinkedHashSet<>();
            String[] keys = {"aweme_list", "data", "upvote_list", "awemes", "items"};
            for (String k : keys) {
                JSONArray arr = obj.optJSONArray(k);
                if (arr != null && arr.length() > 0) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.optJSONObject(i);
                        if (item == null) continue;
                        String aid = item.optString("aweme_id", "");
                        if (aid.isEmpty()) aid = item.optString("item_id", "");
                        if (aid.isEmpty() && item.has("aweme_info")) {
                            JSONObject inner = item.optJSONObject("aweme_info");
                            if (inner != null) aid = inner.optString("aweme_id", "");
                        }
                        if (!aid.isEmpty()) seen.add(aid);
                    }
                    if (!seen.isEmpty()) break;
                }
            }
            out.addAll(seen);
        } catch (Throwable ignored) {}
        return out;
    }

    private static boolean unlikeItem(String aid, String cookie) {
        Map<String, String> params = new HashMap<>();
        params.put("aweme_id", aid);
        params.put("type", "0");
        params.put("channel_id", "0");
        try {
            Class<?> faCls = Class.forName("com.ss.android.ugc.aweme.feed.api.FeedActionApi");
            Object api = faCls.getField("LIZIZ").get(null);
            if (api != null) {
                Method m = api.getClass().getMethod("LIZJ", Map.class);
                Object fut = m.invoke(api, params);
                if (fut instanceof Future) {
                    ((Future<?>) fut).get(5, TimeUnit.SECONDS);
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return apiRequest("/aweme/v1/commit/item/digg/?aweme_id=" + aid
                + "&type=0&channel_id=0&aid=1233&app_name=musical_ly&version_code=2024800030", "POST", cookie) != null;
    }

    private static Object newCollectionAgent() {
        try {
            Class<?> cls = Class.forName("com.ss.android.ugc.aweme.favorites.business.aweme.AwemeCollectionAgent");
            return cls.getDeclaredConstructor().newInstance();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean uncollectItem(Object agent, String aid, String cookie) {
        if (agent != null) {
            try {
                for (Method m : agent.getClass().getMethods()) {
                    if ("unCollect".equals(m.getName()) && m.getParameterTypes().length == 4) {
                        m.invoke(agent, aid, Collections.emptyMap(), null, null);
                        return true;
                    }
                }
            } catch (Throwable ignored) {}
        }
        return apiRequest("/aweme/v1/aweme/collect/?aweme_id=" + aid
                + "&action=0&aid=1233&app_name=musical_ly&version_code=2024800030", "POST", cookie) != null;
    }

    private static boolean deleteRepostItem(String aid, String cookie) {
        try {
            Class<?> apiCls = Class.forName("com.ss.android.ugc.aweme.upvote.api.UpvoteApi");
            Object inst = apiCls.getField("LIZIZ").get(null);
            for (Method m : apiCls.getMethods()) {
                if ("deleteUpvote".equals(m.getName()) && m.getParameterTypes().length == 4) {
                    Object res = m.invoke(inst, aid, null, null, null);
                    if (res != null) {
                        invokeBlocking(res);
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return apiRequest("/tiktok/v1/upvote/delete?item_id=" + aid
                + "&aid=1233&app_name=musical_ly&version_code=2024800030", "POST", cookie) != null;
    }

    private static String apiRequest(String path, String method, String cookie) {
        Context ctx = Prefs.context();
        String host = resolveHost();
        String fullUrl = host + path;
        if (ctx != null) {
            try {
                Class<?> ttCls = Class.forName("com.tts.oecverify.ttnet.TTNetHttpClient");
                Object client = ttCls.getConstructor(Context.class).newInstance(ctx);
                Map<String, String> headers = new HashMap<>();
                byte[] raw;
                if ("POST".equalsIgnoreCase(method)) {
                    raw = (byte[]) ttCls.getMethod("post", String.class, Map.class, byte[].class)
                            .invoke(client, fullUrl, headers, new byte[0]);
                } else {
                    raw = (byte[]) ttCls.getMethod("get", String.class, Map.class)
                            .invoke(client, fullUrl, headers);
                }
                if (raw != null && raw.length > 0) {
                    return new String(raw, "UTF-8");
                }
            } catch (Throwable ignored) {}
        }
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(fullUrl).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(3500);
            c.setReadTimeout(5000);
            c.setRequestProperty("User-Agent", "com.zhiliaoapp.musically/2024800030 (Linux; Android 14)");
            if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
            int code = c.getResponseCode();
            if (code >= 200 && code < 400) {
                try (InputStream is = c.getInputStream();
                     BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    return sb.toString();
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
