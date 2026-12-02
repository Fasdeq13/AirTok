package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class StreaksHook {

    private static final String STREAK_STORE = "airtok_streak_sent_days";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean scheduled = false;

    public static final class StickerChoice {
        public final String id;
        public final String label;
        public final String filePath;

        public StickerChoice(String id, String label, String filePath) {
            this.id = id;
            this.label = label;
            this.filePath = filePath;
        }

        public Bitmap loadThumb() {
            if (filePath == null || filePath.isEmpty()) return null;
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                return BitmapFactory.decodeFile(filePath, opts);
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            if (!Prefs.isAutoStreak()) {
                scheduled = false;
                return;
            }
            new Thread(StreaksHook::checkAndSend, "airtok-streaks").start();
            MAIN.postDelayed(this, 10L * 60L * 1000L);
        }
    };

    private StreaksHook() {}

    public static void sync() {
        if (Prefs.isAutoStreak()) {
            if (!scheduled) {
                scheduled = true;
                MAIN.postDelayed(TICK, 5000L);
            }
        } else {
            scheduled = false;
            MAIN.removeCallbacks(TICK);
        }
    }

    public static boolean hasBatteryExemption(Context ctx) {
        if (ctx == null || Build.VERSION.SDK_INT < 23) return true;
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static void requestBatteryExemption(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < 23) return;
        try {
            if (!hasBatteryExemption(activity)) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(i);
            }
        } catch (Throwable ignored) {}
    }

    public static String formatTime(int minuteOfDay) {
        int h = (minuteOfDay / 60) % 24;
        int m = minuteOfDay % 60;
        return String.format(Locale.ROOT, "%02d:%02d", h, m);
    }

    public static List<StickerChoice> scanStickers(Context ctx) {
        List<StickerChoice> list = new ArrayList<>();
        list.add(new StickerChoice("", "Огонёк TikTok (по умолчанию)", null));
        if (ctx == null) return list;

        Set<String> seen = new LinkedHashSet<>();
        collectFavoriteStickersFromService(ctx, list, seen);
        collectFavoriteStickersFromDb(ctx, list, seen);
        if (list.size() <= 1) {
            collectCachedStickers(ctx.getFilesDir(), list, seen, 0);
            collectCachedStickers(ctx.getCacheDir(), list, seen, 0);
        }
        return list;
    }

    private static void collectCachedStickers(File dir, List<StickerChoice> out, Set<String> seen, int depth) {
        if (dir == null || !dir.isDirectory() || depth > 7 || out.size() >= 48) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (out.size() >= 48) return;
            if (f.isDirectory()) {
                String dn = f.getName().toLowerCase(Locale.ROOT);
                if ("lib".equals(dn) || "dex".equals(dn) || "oat".equals(dn)
                        || "code_cache".equals(dn) || "shared_prefs".equals(dn)
                        || "databases".equals(dn) || dn.contains("webview") || dn.contains("chromium")) {
                    continue;
                }
                collectCachedStickers(f, out, seen, depth + 1);
            } else {
                String full = f.getAbsolutePath().toLowerCase(Locale.ROOT);
                if (!full.contains("im_sticker") && !full.contains("favourite") && !full.contains("favorite")) {
                    continue;
                }
                long len = f.length();
                if (len < 1200L || len > 3_000_000L) continue;
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
                if (opts.outWidth < 24 || opts.outHeight < 24 || opts.outWidth > 640 || opts.outHeight > 640) {
                    continue;
                }
                if (seen.add(f.getName())) {
                    String id = f.getName().replaceFirst("\\.[^.]+$", "");
                    out.add(new StickerChoice(id, "Стикер #" + id, f.getAbsolutePath()));
                }
            }
        }
    }

    private static void collectFavoriteStickersFromService(Context ctx, List<StickerChoice> out, Set<String> seen) {
        try {
            Class<?> sm = Class.forName("com.ss.android.ugc.aweme.framework.services.ServiceManager");
            Object inst = sm.getMethod("get").invoke(null);
            Class<?> apiCls = Class.forName("com.ss.android.ugc.aweme.im.sticker.api.IMStickerApi");
            Object api = sm.getMethod("getService", Class.class).invoke(inst, apiCls);
            if (api == null) return;
            for (Method gm : apiCls.getMethods()) {
                if (gm.getParameterTypes().length != 0) continue;
                Object sub = gm.invoke(api);
                if (sub == null) continue;
                for (Method m : sub.getClass().getMethods()) {
                    if (m.getParameterTypes().length != 0) continue;
                    String mn = m.getName();
                    if (!mn.contains("Favourite") && !mn.contains("Favorite")) continue;
                    try {
                        Object res = m.invoke(sub);
                        Object val = unwrapFlowOrList(res);
                        if (val instanceof List<?>) {
                            for (Object item : (List<?>) val) {
                                addStickerObject(ctx, item, out, seen);
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
    }

    private static Object unwrapFlowOrList(Object res) {
        if (res == null) return null;
        if (res instanceof List<?>) return res;
        for (String name : new String[]{"getValue", "getReplayCache"}) {
            try {
                Object v = res.getClass().getMethod(name).invoke(res);
                if (v instanceof List<?>) return v;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static void addStickerObject(Context ctx, Object item, List<StickerChoice> out, Set<String> seen) {
        if (item == null || out.size() >= 64) return;
        String sid = invokeStr(item, "getId", "getStickerId", "getSticker_id");
        if (sid == null || sid.isEmpty()) sid = findIdField(item);
        String path = invokeStr(item, "getLocalPath", "getFilePath", "getPath");
        if (path == null || path.isEmpty()) {
            String url = extractStickerUrl(item);
            if (url != null) path = cacheUrlThumb(ctx, sid, url);
        }
        if (sid != null && !sid.isEmpty() && seen.add("fav_" + sid)) {
            String label = invokeStr(item, "getDisplayName", "getName", "getTitle");
            out.add(new StickerChoice(sid, label != null && !label.isEmpty() ? label : ("Избранный #" + sid), path));
        }
    }

    private static String findIdField(Object obj) {
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if ("id".equals(n) || "stickerid".equals(n) || "sticker_id".equals(n)) {
                    try {
                        f.setAccessible(true);
                        Object v = f.get(obj);
                        if (v != null && !v.toString().isEmpty()) return v.toString();
                    } catch (Throwable ignored) {}
                }
            }
        }
        return null;
    }

    private static String extractStickerUrl(Object item) {
        for (String mName : new String[]{"getAnimateUrl", "getStaticUrl", "getThumbnailUrl", "getUrlModel", "getStickerUrl"}) {
            try {
                Object um = item.getClass().getMethod(mName).invoke(item);
                if (um != null) {
                    Object urls = um.getClass().getMethod("getUrlList").invoke(um);
                    if (urls instanceof List<?> && !((List<?>) urls).isEmpty()) {
                        Object first = ((List<?>) urls).get(0);
                        if (first != null) return first.toString();
                    }
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static String cacheUrlThumb(Context ctx, String sid, String url) {
        if (ctx == null || sid == null || url == null || url.isEmpty()) return null;
        try {
            File dir = new File(ctx.getCacheDir(), "airtok_fav_stickers");
            if (!dir.exists()) dir.mkdirs();
            File dst = new File(dir, sid + ".img");
            if (dst.isFile() && dst.length() > 200) return dst.getAbsolutePath();
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(6000);
            try (java.io.InputStream is = c.getInputStream();
                 java.io.FileOutputStream os = new java.io.FileOutputStream(dst)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
            }
            return dst.isFile() ? dst.getAbsolutePath() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void collectFavoriteStickersFromDb(Context ctx, List<StickerChoice> out, Set<String> seen) {
        String[] dbs = ctx.databaseList();
        if (dbs == null) return;
        for (String dbName : dbs) {
            if (dbName == null) continue;
            String low = dbName.toLowerCase(Locale.ROOT);
            if (!low.contains("stick") && !low.contains("im_") && !low.contains("emo") && !low.contains("fav")) {
                continue;
            }
            if (low.endsWith("-journal") || low.endsWith("-wal") || low.endsWith("-shm")) continue;
            File dbFile = ctx.getDatabasePath(dbName);
            if (!dbFile.isFile()) continue;
            try (android.database.sqlite.SQLiteDatabase db = android.database.sqlite.SQLiteDatabase.openDatabase(
                    dbFile.getAbsolutePath(), null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)) {
                try (android.database.Cursor tc = db.rawQuery(
                        "SELECT name FROM sqlite_master WHERE type='table' AND (lower(name) LIKE '%fav%' OR lower(name) LIKE '%sticker%')", null)) {
                    while (tc.moveToNext()) {
                        String table = tc.getString(0);
                        if (table == null || !table.toLowerCase(Locale.ROOT).contains("fav")) continue;
                        readFavoriteStickerTable(ctx, db, table, out, seen);
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void readFavoriteStickerTable(
            Context ctx, android.database.sqlite.SQLiteDatabase db,
            String table, List<StickerChoice> out, Set<String> seen) {
        try (android.database.Cursor c = db.rawQuery("SELECT * FROM \"" + table + "\" LIMIT 64", null)) {
            int cols = c.getColumnCount();
            while (c.moveToNext()) {
                String sid = null;
                String path = null;
                String url = null;
                for (int i = 0; i < cols; i++) {
                    String cn = c.getColumnName(i).toLowerCase(Locale.ROOT);
                    String val = c.getType(i) == android.database.Cursor.FIELD_TYPE_BLOB ? null : c.getString(i);
                    if (val == null || val.isEmpty()) continue;
                    if (sid == null && (cn.contains("sticker_id") || "id".equals(cn))) {
                        sid = val;
                    } else if (cn.contains("path") && new File(val).isFile()) {
                        path = val;
                    } else if (url == null && val.startsWith("http")) {
                        url = val;
                    }
                }
                if (sid != null && !sid.isEmpty() && seen.add("fav_" + sid)) {
                    if (path == null && url != null) path = cacheUrlThumb(ctx, sid, url);
                    out.add(new StickerChoice(sid, "Избранный #" + sid, path));
                }
            }
        } catch (Throwable ignored) {}
    }

    private static String invokeStr(Object obj, String... names) {
        for (String n : names) {
            try {
                Object v = obj.getClass().getMethod(n).invoke(obj);
                if (v != null && !v.toString().isEmpty()) return v.toString();
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static boolean isDueNow() {
        Calendar c = Calendar.getInstance();
        int curMin = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        return curMin >= Prefs.getStreakMinute();
    }

    private static void checkAndSend() {
        try {
            Context ctx = Prefs.context();
            if (ctx == null || !Prefs.isAutoStreak() || !isDueNow()) return;

            Class<?> sm = Class.forName("com.ss.android.ugc.aweme.framework.services.ServiceManager");
            Object inst = sm.getMethod("get").invoke(null);
            Class<?> streakCls = Class.forName("com.ss.android.ugc.aweme.im.streak.api.IStreakService");
            Object svc = sm.getMethod("getService", Class.class).invoke(inst, streakCls);
            if (svc == null) return;

            Map<?, ?> streaks = null;
            for (Method m : streakCls.getMethods()) {
                if (m.getParameterTypes().length == 0 && Map.class.isAssignableFrom(m.getReturnType())) {
                    Object res = m.invoke(svc);
                    if (res instanceof Map && !((Map<?, ?>) res).isEmpty()) {
                        streaks = (Map<?, ?>) res;
                        break;
                    }
                }
            }
            if (streaks == null || streaks.isEmpty()) return;

            int todayKey = todayDayKey();
            SharedPreferences sent = ctx.getSharedPreferences(STREAK_STORE, Context.MODE_PRIVATE);
            String chosenSticker = Prefs.getStreakSticker();

            Object nudgeSvc = null;
            try {
                Class<?> nudgeCls = Class.forName("com.ss.android.ugc.aweme.im.service.service.IIMNudgeAndStreakService");
                nudgeSvc = sm.getMethod("getService", Class.class).invoke(inst, nudgeCls);
            } catch (Throwable ignored) {}

            for (Map.Entry<?, ?> entry : streaks.entrySet()) {
                String convId = String.valueOf(entry.getKey());
                if (convId.isEmpty() || sent.getInt(convId, -1) == todayKey) continue;

                boolean dispatched = false;
                if (chosenSticker != null && !chosenSticker.isEmpty()) {
                    dispatched = trySendCustomSticker(sm, inst, convId, chosenSticker);
                }
                if (!dispatched && nudgeSvc != null) {
                    for (Method m : nudgeSvc.getClass().getMethods()) {
                        Class<?>[] pt = m.getParameterTypes();
                        if (pt.length == 1 && pt[0] == String.class) {
                            try {
                                m.invoke(nudgeSvc, convId);
                                dispatched = true;
                                break;
                            } catch (Throwable ignored) {}
                        }
                    }
                }
                if (!dispatched) {
                    for (Method m : streakCls.getMethods()) {
                        Class<?>[] pt = m.getParameterTypes();
                        if (pt.length == 1 && pt[0] == String.class && m.getReturnType() == void.class) {
                            try {
                                m.invoke(svc, convId);
                                dispatched = true;
                                break;
                            } catch (Throwable ignored) {}
                        }
                    }
                }
                if (dispatched) {
                    sent.edit().putInt(convId, todayKey).apply();
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean trySendCustomSticker(Class<?> sm, Object inst, String convId, String stickerId) {
        try {
            Class<?> apiCls = Class.forName("com.ss.android.ugc.aweme.im.sticker.api.IMStickerApi");
            Object api = sm.getMethod("getService", Class.class).invoke(inst, apiCls);
            if (api == null) return false;
            Object msgSvc = apiCls.getMethod("getImStickerMessageService").invoke(api);
            if (msgSvc == null) return false;
            for (Method m : msgSvc.getClass().getMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 2 && pt[0] == String.class && pt[1] == String.class) {
                    m.invoke(msgSvc, convId, stickerId);
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static int todayDayKey() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR);
    }
}
