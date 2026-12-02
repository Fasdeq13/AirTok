package com.fasdeq13.airtok.ai;

import com.fasdeq13.airtok.core.Prefs;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.fasdeq13.airtok.ui.LiquidGlassDrawable;
import com.fasdeq13.airtok.ui.M3Theme;
import com.ss.android.ugc.aweme.feed.model.Aweme;
import com.ss.android.ugc.aweme.feed.model.Video;
import com.ss.android.ugc.aweme.music.model.Music;
import com.ss.android.ugc.aweme.profile.model.User;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AiManager {

    public static final String PROV_OPENAI = "openai";
    public static final String PROV_CUSTOM = "openai_compatible";
    public static final String PROV_GEMINI = "gemini";
    public static final String PROV_CLAUDE = "claude";

    private static final String PREF_NAME = "airtok_ai_v1";
    private static final String KEY_LIST = "providers_json";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile String activeAid = "";
    private static volatile String activeDesc = "";
    private static volatile String activeAuthor = "";
    private static volatile String activeMusic = "";
    private static volatile int activeDurationSec = 0;
    private static volatile boolean activeIsPhoto = false;

    public static final class Entry {
        public final String provider;
        public final String baseUrl;
        public final String apiKey;
        public final String model;

        public Entry(String provider, String baseUrl, String apiKey, String model) {
            this.provider = provider;
            this.baseUrl = baseUrl == null ? "" : baseUrl;
            this.apiKey = apiKey == null ? "" : apiKey;
            this.model = model == null ? "" : model;
        }

        public String title() {
            switch (provider) {
                case PROV_OPENAI: return "OpenAI";
                case PROV_CUSTOM: return "OpenAI-подобный";
                case PROV_GEMINI: return "Gemini";
                case PROV_CLAUDE: return "Claude";
                default: return provider;
            }
        }
    }

    private AiManager() {}

    public static void setActiveVideo(String aid, String desc) {
        if (aid != null && !aid.isEmpty()) activeAid = aid;
        if (desc != null) activeDesc = desc;
    }

    public static void setActiveAweme(Aweme aweme, String desc) {
        if (aweme == null) return;
        try {
            String aid = aweme.getAid();
            if (aid != null && !aid.isEmpty()) activeAid = aid;
            activeDesc = desc == null ? (aweme.getDesc() == null ? "" : aweme.getDesc()) : desc;
            User u = aweme.getAuthor();
            if (u != null) {
                String nick = u.getNickname();
                String uniq = u.getUniqueId();
                activeAuthor = (nick != null ? nick : "")
                        + (uniq != null && !uniq.isEmpty() ? " (@" + uniq + ")" : "");
            } else {
                activeAuthor = "";
            }
            Music m = aweme.getMusic();
            if (m != null) {
                String mn = m.getMusicName();
                String ma = m.getAuthorName();
                activeMusic = (mn != null ? mn : "") + (ma != null && !ma.isEmpty() ? " — " + ma : "");
            } else {
                activeMusic = "";
            }
            Video v = aweme.getVideo();
            if (v != null && v.getDuration() > 0) {
                int d = v.getDuration();
                activeDurationSec = d > 1000 ? d / 1000 : d;
            } else {
                activeDurationSec = 0;
            }
            activeIsPhoto = aweme.getAwemeType() == 150 || aweme.getPhotoModeImageInfo() != null;
        } catch (Throwable ignored) {}
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static List<Entry> list(Context ctx) {
        List<Entry> out = new ArrayList<>();
        if (ctx == null) return out;
        try {
            String raw = sp(ctx).getString(KEY_LIST, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String prov = o.getString("provider");
                if ("local".equals(prov)) continue;
                out.add(new Entry(
                        prov,
                        o.optString("baseUrl", ""),
                        o.optString("apiKey", ""),
                        o.optString("model", "")
                ));
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static boolean hasAny(Context ctx) {
        return !list(ctx).isEmpty();
    }

    public static boolean hasProvider(Context ctx, String provider) {
        for (Entry e : list(ctx)) {
            if (e.provider.equals(provider)) return true;
        }
        return false;
    }

    public static void addEntry(Context ctx, Entry entry) throws Exception {
        List<Entry> cur = list(ctx);
        for (Entry e : cur) {
            if (e.provider.equals(entry.provider)) {
                throw new IllegalArgumentException("Этот провайдер уже добавлен");
            }
            if (!entry.apiKey.isEmpty() && entry.apiKey.equals(e.apiKey)) {
                throw new IllegalArgumentException("Этот API ключ уже используется");
            }
        }
        cur.add(entry);
        saveList(ctx, cur);
    }

    public static void removeAt(Context ctx, int idx) {
        List<Entry> cur = list(ctx);
        if (idx >= 0 && idx < cur.size()) {
            cur.remove(idx);
            saveList(ctx, cur);
        }
    }

    private static void saveList(Context ctx, List<Entry> list) {
        JSONArray arr = new JSONArray();
        for (Entry e : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("provider", e.provider);
                o.put("baseUrl", e.baseUrl);
                o.put("apiKey", e.apiKey);
                o.put("model", e.model);
                arr.put(o);
            } catch (Throwable ignored) {}
        }
        sp(ctx).edit().putString(KEY_LIST, arr.toString()).apply();
    }

    public static List<String> fetchModels(String provider, String baseUrl, String apiKey) throws Exception {
        List<String> models = new ArrayList<>();
        if (PROV_GEMINI.equals(provider)) {
            String url = "https://generativelanguage.googleapis.com/v1beta/models?key=" + apiKey;
            JSONObject resp = new JSONObject(httpGet(url, null, null, null, null));
            JSONArray arr = resp.optJSONArray("models");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    String name = arr.getJSONObject(i).optString("name", "").replace("models/", "");
                    if (name.contains("gemini")) models.add(name);
                }
            }
        } else if (PROV_CLAUDE.equals(provider)) {
            JSONObject resp = new JSONObject(httpGet(
                    "https://api.anthropic.com/v1/models",
                    "x-api-key", apiKey,
                    "anthropic-version", "2023-06-01"));
            JSONArray arr = resp.optJSONArray("data");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    models.add(arr.getJSONObject(i).getString("id"));
                }
            }
        } else {
            String base = PROV_OPENAI.equals(provider)
                    ? "https://api.openai.com/v1"
                    : baseUrl.replaceAll("/+$", "");
            if (!base.endsWith("/v1")) base = base + "/v1";
            JSONObject resp = new JSONObject(httpGet(
                    base + "/models",
                    "Authorization", "Bearer " + apiKey, null, null));
            JSONArray arr = resp.optJSONArray("data");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    models.add(arr.getJSONObject(i).getString("id"));
                }
            }
        }
        Collections.sort(models);
        return models;
    }

    public static void showSummarySheet(Activity activity) {
        showSummarySheet(activity, false);
    }

    public static void showSummarySheet(Activity activity, boolean isPaused) {
        if (activity == null || activity.isFinishing()) return;
        M3Theme theme = M3Theme.of(activity);
        List<Entry> entries = list(activity);
        if (entries.isEmpty()) return;
        Entry active = entries.get(0);
        final boolean imageMode = activeIsPhoto || isPaused;

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Prefs.isLiquidGlassCards()
                ? new LiquidGlassDrawable(activity, theme.surfaceContainer, theme.primary, 28f, true)
                : M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(activity, 28)));
        int p = M3Theme.dp(activity, 20);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(activity);
        title.setText("ИИ · " + active.title());
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);

        TextView subModel = new TextView(activity);
        subModel.setText(active.model);
        subModel.setTextColor(theme.onSurfaceVariant);
        subModel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        root.addView(subModel);

        ScrollView scroll = new ScrollView(activity);
        TextView body = new TextView(activity);
        body.setTextColor(theme.onSurface);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        body.setPadding(0, M3Theme.dp(activity, 14), 0, M3Theme.dp(activity, 14));
        scroll.addView(body);

        int hBody = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.50f);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, hBody));

        TextView retryBtn = new TextView(activity);
        retryBtn.setText("Повторить анализ");
        retryBtn.setGravity(Gravity.CENTER);
        retryBtn.setTextColor(theme.onPrimary);
        retryBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        retryBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        retryBtn.setBackground(M3Theme.ripple(theme.primary, Color.WHITE, M3Theme.dp(activity, 16)));
        retryBtn.setPadding(M3Theme.dp(activity, 14), M3Theme.dp(activity, 11),
                M3Theme.dp(activity, 14), M3Theme.dp(activity, 11));
        retryBtn.setVisibility(View.GONE);
        root.addView(retryBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Runnable runTask = new Runnable() {
            @Override
            public void run() {
                body.setText("Сканирую и анализирую " + (imageMode ? "изображение" : "видео") + "...");
                retryBtn.setVisibility(View.GONE);
                final String contextSnapshot = buildVideoContext(imageMode);
                new Thread(() -> {
                    String answer;
                    boolean ok = true;
                    try {
                        answer = querySummaryWithRetry(activity, active, contextSnapshot, imageMode);
                    } catch (Throwable t) {
                        ok = false;
                        String m = t.getMessage() == null ? "" : t.getMessage();
                        if (m.contains("503")) {
                            answer = "Произошла ошибка: сервер Gemini временно перегружен (HTTP 503). Нажмите «Повторить» через пару секунд или выберите модель Gemini Flash.";
                        } else {
                            answer = "Произошла ошибка: " + m;
                        }
                    }
                    final String outText = answer;
                    final boolean showRetry = !ok;
                    MAIN.post(() -> {
                        body.setText(outText);
                        retryBtn.setVisibility(View.VISIBLE);
                        if (!showRetry) {
                            retryBtn.setText("Обновить разбор");
                        } else {
                            retryBtn.setText("Повторить");
                        }
                    });
                }, "airtok-ai-run").start();
            }
        };

        retryBtn.setOnClickListener(v -> runTask.run());

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.70f));
        }
        dialog.show();
        runTask.run();
    }

    private static String buildVideoContext(boolean imageMode) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID: ").append(activeAid).append('\n');
        sb.append("Тип: ").append(imageMode ? "Изображение / фото / пауза" : "Видео").append('\n');
        if (!activeAuthor.isEmpty()) sb.append("Автор: ").append(activeAuthor).append('\n');
        if (!activeMusic.isEmpty()) sb.append("Звук/музыка: ").append(activeMusic).append('\n');
        if (!imageMode && activeDurationSec > 0) sb.append("Длительность: ").append(activeDurationSec).append(" сек\n");
        sb.append("Описание: ").append(activeDesc.isEmpty() ? "(нет текста)" : activeDesc);
        return sb.toString();
    }

    private static String querySummaryWithRetry(Context ctx, Entry e, String videoCtx, boolean imageMode) throws Exception {
        Exception lastErr = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return querySummary(ctx, e, videoCtx, imageMode);
            } catch (Exception ex) {
                lastErr = ex;
                String msg = ex.getMessage();
                boolean transientErr = msg != null && (msg.contains("503") || msg.contains("502")
                        || msg.contains("500") || msg.contains("429"));
                if (!transientErr || attempt == 2) throw ex;
                try { Thread.sleep(800L * (attempt + 1)); } catch (InterruptedException ignored) {}
            }
        }
        throw lastErr;
    }

    private static String querySummary(Context ctx, Entry e, String videoCtx, boolean imageMode) throws Exception {
        String prompt = imageMode
                ? "Кратко опиши на русском языке, что изображено или о чём эта публикация TikTok по доступным данным:\n"
                        + videoCtx + "\n\nОтвет строго в формате:\nНа данном изображении показано:\n\n1. ..."
                : "Кратко расскажи на русском языке о чем этот ролик TikTok по доступным данным:\n"
                        + videoCtx + "\n\nОтвет строго в формате:\nВ данном видео говорится о:\n\n"
                        + "1. 00:00 — ...\n2. ...";

        if (PROV_GEMINI.equals(e.provider)) {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                    + e.model + ":generateContent?key=" + e.apiKey;
            JSONObject payload = new JSONObject()
                    .put("contents", new JSONArray().put(new JSONObject()
                            .put("parts", new JSONArray().put(new JSONObject().put("text", prompt)))));
            JSONObject resp = new JSONObject(httpPost(url, payload.toString(), null, null, null, null));
            return resp.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                    .getString("text");
        } else if (PROV_CLAUDE.equals(e.provider)) {
            JSONObject payload = new JSONObject()
                    .put("model", e.model)
                    .put("max_tokens", 512)
                    .put("messages", new JSONArray().put(new JSONObject()
                            .put("role", "user").put("content", prompt)));
            JSONObject resp = new JSONObject(httpPost(
                    "https://api.anthropic.com/v1/messages",
                    payload.toString(),
                    "x-api-key", e.apiKey,
                    "anthropic-version", "2023-06-01"));
            return resp.getJSONArray("content").getJSONObject(0).getString("text");
        } else {
            String base = PROV_OPENAI.equals(e.provider)
                    ? "https://api.openai.com/v1"
                    : e.baseUrl.replaceAll("/+$", "");
            if (!base.endsWith("/v1")) base = base + "/v1";
            return callOpenAi(base, e.apiKey, e.model, prompt);
        }
    }

    private static String callOpenAi(String base, String key, String model, String prompt) throws Exception {
        JSONObject payload = new JSONObject()
                .put("model", model)
                .put("messages", new JSONArray().put(new JSONObject()
                        .put("role", "user").put("content", prompt)));
        JSONObject resp = new JSONObject(httpPost(
                base + "/chat/completions",
                payload.toString(),
                "Authorization", "Bearer " + key, null, null));
        return resp.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content");
    }

    private static String httpGet(String urlStr, String h1, String v1, String h2, String v2) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setRequestMethod("GET");
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        if (h1 != null) c.setRequestProperty(h1, v1);
        if (h2 != null) c.setRequestProperty(h2, v2);
        return readStream(c);
    }

    private static String httpPost(String urlStr, String body, String h1, String v1, String h2, String v2) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        if (h1 != null) c.setRequestProperty(h1, v1);
        if (h2 != null) c.setRequestProperty(h2, v2);
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.getBytes("UTF-8"));
        }
        return readStream(c);
    }

    private static String readStream(HttpURLConnection c) throws Exception {
        int code = c.getResponseCode();
        InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
        if (is == null) throw new IllegalStateException("HTTP " + code);
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        if (code >= 400) throw new IllegalStateException("HTTP " + code + ": " + sb);
        return sb.toString();
    }
}
