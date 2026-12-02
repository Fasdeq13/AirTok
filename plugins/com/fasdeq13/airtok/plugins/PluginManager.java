package com.fasdeq13.airtok.plugins;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import dalvik.system.DexClassLoader;

public final class PluginManager {

    private static final String DIR_PLUGINS = "airtok_plugins";
    private static final String PREF_ENABLED = "airtok_plugin_enabled";
    private static final long MAX_MANIFEST = 64L * 1024L;
    private static final long MAX_DEX = 16L * 1024L * 1024L;
    private static final long MAX_ICON = 1024L * 1024L;

    public static final class PluginInfo {
        public final String id;
        public final String name;
        public final String version;
        public final String author;
        public final String description;
        public final String entry;
        public final File folder;
        public final File iconFile;
        public boolean enabled;
        public AirTokPlugin instance;
        public String error;

        PluginInfo(String id, String name, String version, String author,
                   String description, String entry, File folder, File iconFile, boolean enabled) {
            this.id = id;
            this.name = name;
            this.version = version;
            this.author = author;
            this.description = description;
            this.entry = entry;
            this.folder = folder;
            this.iconFile = iconFile;
            this.enabled = enabled;
        }

        public Bitmap loadIcon() {
            if (iconFile != null && iconFile.isFile()) {
                return BitmapFactory.decodeFile(iconFile.getAbsolutePath());
            }
            return null;
        }
    }

    private static final Map<String, PluginInfo> LOADED = Collections.synchronizedMap(new LinkedHashMap<>());
    private static volatile boolean started = false;

    private PluginManager() {}

    public static File rootDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), DIR_PLUGINS);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static SharedPreferences enabledPrefs(Context ctx) {
        return ctx.getSharedPreferences(PREF_ENABLED, Context.MODE_PRIVATE);
    }

    public static void startAll(Context ctx) {
        if (started || ctx == null) return;
        started = true;
        reload(ctx);
    }

    public static synchronized void reload(Context ctx) {
        if (ctx == null) return;
        File root = rootDir(ctx);
        File[] dirs = root.listFiles(File::isDirectory);
        SharedPreferences ep = enabledPrefs(ctx);

        for (PluginInfo old : LOADED.values()) {
            if (old.instance != null) {
                try { old.instance.onStop(); } catch (Throwable ignored) {}
            }
        }
        LOADED.clear();

        if (dirs == null) return;
        for (File dir : dirs) {
            File manFile = new File(dir, "manifest.json");
            File dexFile = new File(dir, "classes.dex");
            if (!manFile.isFile() || !dexFile.isFile()) continue;
            try {
                String jsonStr = readText(manFile, MAX_MANIFEST);
                PluginInfo info = parseManifest(jsonStr, dir, ep.getBoolean(dir.getName(), true));
                LOADED.put(info.id, info);
                if (info.enabled) {
                    activate(ctx, info);
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void activate(Context ctx, PluginInfo info) {
        try {
            File dex = new File(info.folder, "classes.dex");
            dex.setReadOnly();
            File opt = new File(info.folder, "oat");
            if (!opt.exists()) opt.mkdirs();
            DexClassLoader loader = new DexClassLoader(
                    dex.getAbsolutePath(),
                    opt.getAbsolutePath(),
                    null,
                    PluginManager.class.getClassLoader()
            );
            Class<?> cls = loader.loadClass(info.entry);
            Object obj = cls.getDeclaredConstructor().newInstance();
            if (!(obj instanceof AirTokPlugin)) {
                info.error = "Не является AirTokPlugin";
                return;
            }
            AirTokPlugin plugin = (AirTokPlugin) obj;
            final Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
            plugin.attach(new PluginContext() {
                @Override public Context context() { return appCtx; }
                @Override public String id() { return info.id; }
                @Override public File folder() { return info.folder; }
                @Override public SharedPreferences prefs() {
                    return appCtx.getSharedPreferences("plugin_" + info.id, Context.MODE_PRIVATE);
                }
                @Override public void log(String message) {}
            });
            plugin.onStart(appCtx);
            info.instance = plugin;
            info.error = null;
        } catch (Throwable t) {
            info.error = t.getClass().getSimpleName() + ": " + t.getMessage();
            info.instance = null;
        }
    }

    public static List<PluginInfo> list(Context ctx) {
        if (!started) startAll(ctx);
        synchronized (LOADED) {
            return new ArrayList<>(LOADED.values());
        }
    }

    public static void setEnabled(Context ctx, String id, boolean enable) {
        enabledPrefs(ctx).edit().putBoolean(id, enable).apply();
        PluginInfo info = LOADED.get(id);
        if (info == null) return;
        info.enabled = enable;
        if (enable && info.instance == null) {
            activate(ctx, info);
        } else if (!enable && info.instance != null) {
            try { info.instance.onStop(); } catch (Throwable ignored) {}
            info.instance = null;
        }
    }

    public static void remove(Context ctx, String id) {
        PluginInfo info = LOADED.remove(id);
        if (info != null && info.instance != null) {
            try { info.instance.onStop(); } catch (Throwable ignored) {}
        }
        enabledPrefs(ctx).edit().remove(id).apply();
        deleteRec(new File(rootDir(ctx), sanitizeId(id)));
    }

    public static PluginInfo inspectStream(InputStream is) throws Exception {
        byte[] manBytes = null;
        byte[] dexBytes = null;
        try (ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                String n = e.getName();
                if ("manifest.json".equals(n)) {
                    manBytes = readBounded(zis, MAX_MANIFEST);
                } else if ("classes.dex".equals(n)) {
                    dexBytes = readBounded(zis, MAX_DEX);
                }
            }
        }
        if (manBytes == null || dexBytes == null) {
            throw new IllegalArgumentException("Некорректный .mtp файл");
        }
        return parseManifest(new String(manBytes, "UTF-8"), null, true);
    }

    public static PluginInfo installFromStream(Context ctx, InputStream is) throws Exception {
        byte[] manBytes = null;
        byte[] dexBytes = null;
        byte[] iconBytes = null;

        try (ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                String n = e.getName();
                if ("manifest.json".equals(n)) {
                    manBytes = readBounded(zis, MAX_MANIFEST);
                } else if ("classes.dex".equals(n)) {
                    dexBytes = readBounded(zis, MAX_DEX);
                } else if ("icon.png".equals(n)) {
                    iconBytes = readBounded(zis, MAX_ICON);
                }
            }
        }
        if (manBytes == null || dexBytes == null) {
            throw new IllegalArgumentException("В плагине отсутствуют manifest.json или classes.dex");
        }
        PluginInfo parsed = parseManifest(new String(manBytes, "UTF-8"), null, true);
        File dir = new File(rootDir(ctx), sanitizeId(parsed.id));
        deleteRec(dir);
        dir.mkdirs();

        writeBytes(new File(dir, "manifest.json"), manBytes);
        writeBytes(new File(dir, "classes.dex"), dexBytes);
        if (iconBytes != null) {
            writeBytes(new File(dir, "icon.png"), iconBytes);
        }
        enabledPrefs(ctx).edit().putBoolean(sanitizeId(parsed.id), true).apply();
        reload(ctx);
        return LOADED.get(parsed.id);
    }

    public static void dispatchCreated(Activity a) {
        for (PluginInfo p : snapshot()) {
            if (p.instance != null) try { p.instance.onActivityCreated(a); } catch (Throwable ignored) {}
        }
    }

    public static void dispatchResumed(Activity a) {
        for (PluginInfo p : snapshot()) {
            if (p.instance != null) try { p.instance.onActivityResumed(a); } catch (Throwable ignored) {}
        }
    }

    public static void dispatchPaused(Activity a) {
        for (PluginInfo p : snapshot()) {
            if (p.instance != null) try { p.instance.onActivityPaused(a); } catch (Throwable ignored) {}
        }
    }

    public static int dispatchColour(int c) {
        for (PluginInfo p : snapshot()) {
            if (p.instance != null) try { c = p.instance.onColour(c); } catch (Throwable ignored) {}
        }
        return c;
    }

    public static String dispatchRegion(String key, String val) {
        for (PluginInfo p : snapshot()) {
            if (p.instance != null) try { val = p.instance.onRegion(key, val); } catch (Throwable ignored) {}
        }
        return val;
    }

    private static List<PluginInfo> snapshot() {
        synchronized (LOADED) {
            return new ArrayList<>(LOADED.values());
        }
    }

    private static PluginInfo parseManifest(String jsonStr, File folder, boolean enabled) throws Exception {
        JSONObject j = new JSONObject(jsonStr);
        String id = sanitizeId(j.getString("id"));
        String lang = Locale.getDefault().getLanguage();
        String name = optLoc(j, "name", lang, id);
        String version = j.optString("version", "1.0");
        String author = j.optString("author", "Unknown");
        String desc = optLoc(j, "description", lang, "");
        String entry = j.getString("entry");
        File icon = folder != null ? new File(folder, "icon.png") : null;
        return new PluginInfo(id, name, version, author, desc, entry, folder, icon, enabled);
    }

    private static String optLoc(JSONObject j, String key, String lang, String def) {
        String loc = j.optString(key + "_" + lang, "");
        if (!loc.isEmpty()) return loc;
        String base = j.optString(key, "");
        return base.isEmpty() ? def : base;
    }

    private static String sanitizeId(String id) {
        return id.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String readText(File f, long max) throws Exception {
        try (FileInputStream fis = new FileInputStream(f)) {
            return new String(readBounded(fis, max), "UTF-8");
        }
    }

    private static byte[] readBounded(InputStream is, long max) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = is.read(buf)) > 0) {
            total += n;
            if (total > max) throw new IllegalArgumentException("Превышен размер файла плагина");
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private static void writeBytes(File f, byte[] data) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(data);
        }
    }

    private static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] ch = f.listFiles();
            if (ch != null) for (File c : ch) deleteRec(c);
        }
        f.delete();
    }
}
