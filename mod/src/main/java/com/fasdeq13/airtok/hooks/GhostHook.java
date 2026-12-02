package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CancellationException;

public final class GhostHook {

    private static final Set<Object> INSTALLED = Collections.synchronizedSet(new HashSet<>());

    private GhostHook() {}

    public static boolean hideOnline() {
        return Prefs.isGhostEnabled() && Prefs.isGhostOnline();
    }

    public static boolean hideRead() {
        return Prefs.isGhostEnabled() && Prefs.isGhostRead();
    }

    public static boolean hideTyping() {
        return Prefs.isGhostEnabled() && Prefs.isGhostTyping();
    }

    public static boolean hideStories() {
        return Prefs.isGhostEnabled() && Prefs.isGhostStories();
    }

    public static boolean hideProfiles() {
        return Prefs.isGhostEnabled() && Prefs.isGhostProfiles();
    }

    public static boolean isChannelOn(String channel) {
        if (!Prefs.isGhostEnabled()) return false;
        switch (channel) {
            case "online": return Prefs.isGhostOnline();
            case "read": return Prefs.isGhostRead();
            case "typing": return Prefs.isGhostTyping();
            case "stories": return Prefs.isGhostStories();
            case "profiles": return Prefs.isGhostProfiles();
            default: return false;
        }
    }

    public static void apply() {
        if (!Prefs.isGhostEnabled()) return;
        if (hideProfiles()) {
            hookApi(
                    "com.ss.android.ugc.profile.business.ci.viewer.api.ProfileViewerApiService",
                    "com.ss.android.ugc.profile.business.ci.viewer.api.IProfileViewerApi",
                    "profiles",
                    "reportView"
            );
        }
        if (hideStories()) {
            hookApi(
                    "com.ss.android.ugc.aweme.story.api.StoryApi",
                    "com.ss.android.ugc.aweme.story.api.IStoryApi",
                    "stories",
                    "reportStoryViewed"
            );
        }
    }

    public static Throwable cancelEx() {
        return new CancellationException("AirTok Ghost");
    }

    public static Object suppressReturn(Object orig) {
        if (orig == null) return null;
        try {
            Object empty = buildCanceledReturn(orig.getClass());
            return empty != null ? empty : orig;
        } catch (Throwable ignored) {
            return orig;
        }
    }

    private static void hookApi(String implName, String faceName, String channel, String methodName) {
        try {
            Class<?> implCls = Class.forName(implName);
            Object service = findStaticInstance(implCls);
            if (service == null || INSTALLED.contains(service)) return;

            Class<?> faceCls = Class.forName(faceName);
            Field targetField = findFieldOfType(service.getClass(), faceCls);
            if (targetField == null) return;
            targetField.setAccessible(true);
            Object original = targetField.get(service);
            if (original == null) return;

            Object proxy = Proxy.newProxyInstance(
                    faceCls.getClassLoader(),
                    new Class<?>[]{faceCls},
                    (p, m, a) -> {
                        if (m.getDeclaringClass() == Object.class) {
                            return handleObjectMethod(p, m, a);
                        }
                        if (m.getName().equals(methodName) && isChannelOn(channel)) {
                            Object emptyOrError = buildCanceledReturn(m.getReturnType());
                            if (emptyOrError != null) return emptyOrError;
                        }
                        return m.invoke(original, a);
                    }
            );
            targetField.set(service, proxy);
            INSTALLED.add(service);
        } catch (Throwable ignored) {}
    }

    private static Object findStaticInstance(Class<?> cls) {
        for (Field f : cls.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && cls.isAssignableFrom(f.getType())) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(null);
                    if (v != null) return v;
                } catch (Throwable ignored) {}
            }
        }
        try {
            Class<?> sm = Class.forName("com.ss.android.ugc.aweme.framework.services.ServiceManager");
            Object inst = sm.getMethod("get").invoke(null);
            return sm.getMethod("getService", Class.class).invoke(inst, cls);
        } catch (Throwable ignored) {}
        return null;
    }

    private static Field findFieldOfType(Class<?> owner, Class<?> type) {
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (type.isAssignableFrom(f.getType())) return f;
            }
        }
        return null;
    }

    private static Object buildCanceledReturn(Class<?> retType) {
        try {
            for (String pref : new String[]{"LJIIZILJ", "LJJJ", "error"}) {
                try {
                    Method m = retType.getMethod(pref, Throwable.class);
                    if (java.lang.reflect.Modifier.isStatic(m.getModifiers())
                            && retType.isAssignableFrom(m.getReturnType())) {
                        return m.invoke(null, cancelEx());
                    }
                } catch (Throwable ignored) {}
            }
            for (Method m : retType.getMethods()) {
                if (java.lang.reflect.Modifier.isStatic(m.getModifiers())
                        && retType.isAssignableFrom(m.getReturnType())
                        && m.getParameterTypes().length == 1
                        && m.getParameterTypes()[0] == Throwable.class) {
                    return m.invoke(null, cancelEx());
                }
            }
            for (Method m : retType.getMethods()) {
                if (java.lang.reflect.Modifier.isStatic(m.getModifiers())
                        && retType.isAssignableFrom(m.getReturnType())
                        && m.getParameterTypes().length == 0
                        && ("empty".equals(m.getName()) || "LJJI".equals(m.getName()) || "never".equals(m.getName()))) {
                    return m.invoke(null);
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Object handleObjectMethod(Object proxy, Method m, Object[] args) {
        String name = m.getName();
        if ("hashCode".equals(name)) return System.identityHashCode(proxy);
        if ("equals".equals(name)) return args != null && args.length == 1 && args[0] == proxy;
        if ("toString".equals(name)) return "AirTokGhostProxy";
        return null;
    }
}
