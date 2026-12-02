package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;
import com.ss.android.ugc.aweme.base.model.UrlModel;
import com.ss.android.ugc.aweme.feed.model.Aweme;
import com.ss.android.ugc.aweme.feed.model.Video;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

public final class DownloadHook {

    private DownloadHook() {}

    public static UrlModel getDownloadAddr(Video video) {
        if (video == null) return null;
        if (!Prefs.isNoWatermark()) return video.getDownloadAddr();
        try {
            UrlModel clean = video.getDownloadNoWatermarkAddr();
            if (hasUrls(clean)) return clean;
            UrlModel play = video.getPlayAddr();
            if (hasUrls(play)) return play;
        } catch (Throwable ignored) {}
        return video.getDownloadAddr();
    }

    public static boolean isPreventDownload(Aweme aweme, boolean orig) {
        if (Prefs.isNoWatermark()) return false;
        return orig;
    }

    public static boolean getDownloadWithoutWatermark(Aweme aweme, boolean orig) {
        if (Prefs.isNoWatermark()) return true;
        return orig;
    }

    public static boolean needTTSWatermark(Aweme aweme, boolean orig) {
        if (Prefs.isNoWatermark()) return false;
        return orig;
    }

    public static void unlockAweme(Aweme aweme) {
        if (aweme == null || !Prefs.isNoWatermark()) return;
        try {
            setBoolField(aweme, "preventDownload", false);
            setBoolField(aweme, "downloadWithoutWatermark", true);
            setBoolField(aweme, "needTTSWatermarkWhenDownload", false);

            Object vc = readField(aweme, "videoControl");
            if (vc != null) {
                setObjField(vc, "allowDownload", Boolean.TRUE);
                setIntField(vc, "preventDownloadType", 0);
                setIntField(vc, "shareType", 0);
            }
            Object st = readField(aweme, "status");
            if (st != null) {
                setIntField(st, "downloadStatus", 0);
            }
            Object acl = readField(aweme, "awemeACLShareInfo");
            if (acl != null) {
                unlockAclStruct(readField(acl, "downloadGeneral"));
                unlockAclStruct(readField(acl, "downloadMaskPanel"));
                unlockAclStruct(readField(acl, "downloadExtra"));
            }
        } catch (Throwable ignored) {}
    }

    private static void unlockAclStruct(Object s) {
        if (s == null) return;
        setIntField(s, "code", 0);
        setIntField(s, "showType", 2);
        setBoolField(s, "mute", false);
        setObjField(s, "toastMsg", "");
        setObjField(s, "extra", "");
    }

    public static boolean skipImageWatermark(String srcPath, String dstPath) {
        if (!Prefs.isNoWatermark()) return false;
        if (srcPath == null || dstPath == null || srcPath.isEmpty() || dstPath.isEmpty()) return false;
        return copyCleanFile(srcPath, dstPath);
    }

    public static boolean skipVideoWatermark(Object builder) {
        if (!Prefs.isNoWatermark() || builder == null) return false;
        try {
            String inPath = readStringField(builder, "inputPath");
            String outPath = readStringField(builder, "outPath");
            if (inPath == null || inPath.isEmpty() || outPath == null || outPath.isEmpty()) {
                return false;
            }
            if (!copyCleanFile(inPath, outPath)) return false;
            Object listener = readField(builder, "listener");
            if (listener != null) {
                for (Method m : listener.getClass().getMethods()) {
                    if ("onSuccess".equals(m.getName()) && m.getParameterTypes().length == 1
                            && m.getParameterTypes()[0] == String.class) {
                        m.invoke(listener, outPath);
                        break;
                    }
                }
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean copyCleanFile(String srcPath, String dstPath) {
        File src = new File(srcPath);
        if (!src.isFile() || src.length() == 0L) return false;
        File dst = new File(dstPath);
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        if (src.getAbsolutePath().equals(dst.getAbsolutePath())) return true;
        try (FileInputStream is = new FileInputStream(src);
             FileOutputStream os = new FileOutputStream(dst)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = is.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean hasUrls(UrlModel u) {
        if (u == null) return false;
        List<String> urls = u.getUrlList();
        return urls != null && !urls.isEmpty();
    }

    private static String readStringField(Object obj, String name) {
        Object v = readField(obj, name);
        return v instanceof String ? (String) v : null;
    }

    private static Object readField(Object obj, String name) {
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(obj);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static void setBoolField(Object obj, String name, boolean val) {
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.setBoolean(obj, val);
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static void setIntField(Object obj, String name, int val) {
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.setInt(obj, val);
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static void setObjField(Object obj, String name, Object val) {
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.set(obj, val);
                return;
            } catch (Throwable ignored) {}
        }
    }
}
