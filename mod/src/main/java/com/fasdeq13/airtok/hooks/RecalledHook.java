package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class RecalledHook {

    private static final int TAG_CELL_KEY = 0x51A70040;

    public static final class SavedMsg {
        public final String content;
        public final byte[] contentPb;
        public final int msgType;
        public final boolean recalled;

        SavedMsg(String content, byte[] contentPb, int msgType, boolean recalled) {
            this.content = content;
            this.contentPb = contentPb;
            this.msgType = msgType;
            this.recalled = recalled;
        }

        boolean hasPayload() {
            return (content != null && !content.isEmpty())
                    || (contentPb != null && contentPb.length > 0);
        }
    }

    private static final Map<String, SavedMsg> MEM =
            Collections.synchronizedMap(new LinkedHashMap<String, SavedMsg>(512, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, SavedMsg> eldest) {
                    return size() > 2000;
                }
            });

    private static final java.util.Set<String> RECALLED_KEYS =
            Collections.synchronizedSet(new java.util.HashSet<>());

    private static final ConcurrentHashMap<String, WeakReference<View>> BOUND_CELLS =
            new ConcurrentHashMap<>();

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile DbHelper dbHelper;
    private static Field fUuid;
    private static Field fMsgId;
    private static Field fContent;
    private static Field fContentPb;
    private static Field fMsgType;
    private static Field fConvId;
    private static Field fSender;
    private static Field fExt;
    private static Field fDeleted;
    private static Field fMessageStatus;
    private static Method mPbToBytes;
    private static Method mPbOfBytes;
    private static volatile Object statusAvailableConst;
    private static boolean fieldsInit = false;
    private static boolean pbInit = false;

    private RecalledHook() {}

    public static boolean enabled() {
        return Prefs.isKeepDeleted();
    }

    private static DbHelper db() {
        if (dbHelper != null) return dbHelper;
        Context ctx = Prefs.context();
        if (ctx == null) return null;
        synchronized (RecalledHook.class) {
            if (dbHelper == null) {
                dbHelper = new DbHelper(ctx.getApplicationContext());
            }
        }
        return dbHelper;
    }

    private static void initFields(Class<?> cls) {
        if (fieldsInit || cls == null) return;
        synchronized (RecalledHook.class) {
            if (fieldsInit) return;
            fUuid = findField(cls, "uuid");
            fMsgId = findField(cls, "msgId");
            fContent = findField(cls, "content");
            fContentPb = findField(cls, "contentPB");
            fMsgType = findField(cls, "msgType");
            fConvId = findField(cls, "conversationId");
            fSender = findField(cls, "sender");
            fExt = findField(cls, "ext");
            fDeleted = findField(cls, "deleted");
            fMessageStatus = findField(cls, "messageStatus");
            fieldsInit = true;
        }
    }

    private static void initPb(Class<?> pbCls) {
        if (pbInit || pbCls == null) return;
        synchronized (RecalledHook.class) {
            if (pbInit) return;
            try { mPbToBytes = pbCls.getMethod("toByteArray"); } catch (Throwable ignored) {}
            try { mPbOfBytes = pbCls.getMethod("of", byte[].class); } catch (Throwable ignored) {}
            pbInit = true;
        }
    }

    private static Field findField(Class<?> cls, String name) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static byte[] pbToBytes(Object pb) {
        if (pb == null) return null;
        initPb(pb.getClass());
        try {
            if (mPbToBytes != null) {
                Object out = mPbToBytes.invoke(pb);
                if (out instanceof byte[]) {
                    byte[] arr = (byte[]) out;
                    return arr.length > 0 ? arr : null;
                }
            }
            Field fd = findField(pb.getClass(), "data");
            if (fd != null) {
                Object out = fd.get(pb);
                if (out instanceof byte[]) {
                    byte[] arr = (byte[]) out;
                    return arr.length > 0 ? arr : null;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Object bytesToPb(byte[] data, Object sampleOrNull) {
        if (data == null || data.length == 0) return null;
        if (sampleOrNull != null) initPb(sampleOrNull.getClass());
        if (mPbOfBytes == null) {
            try {
                Class<?> bsCls = Class.forName("okio.ByteString");
                initPb(bsCls);
            } catch (Throwable ignored) {}
        }
        try {
            if (mPbOfBytes != null) {
                return mPbOfBytes.invoke(null, new Object[]{data});
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String keyOf(Object msg) {
        if (msg == null) return null;
        initFields(msg.getClass());
        try {
            Object conversation = fConvId != null ? fConvId.get(msg) : null;
            if (!(conversation instanceof String) || ((String) conversation).isEmpty()) return null;
            Object u = fUuid != null ? fUuid.get(msg) : null;
            if (u instanceof String && !((String) u).isEmpty() && !"0".equals(u)) {
                return "v3:" + conversation + ":uuid:" + u;
            }
            Object id = fMsgId != null ? fMsgId.get(msg) : null;
            if (id instanceof Long && ((Long) id) > 0L) return "v3:" + conversation + ":id:" + id;
        } catch (Throwable ignored) {}
        return null;
    }

    @SuppressWarnings("unchecked")
    private static boolean isRawRecalled(Object msg) {
        if (msg == null) return false;
        initFields(msg.getClass());
        try {
            if (fExt != null) {
                Object extObj = fExt.get(msg);
                if (extObj instanceof Map) {
                    Map<?, ?> ext = (Map<?, ?>) extObj;
                    Object r1 = ext.get("s:is_recalled");
                    Object r2 = ext.get("s:recalled");
                    if ("1".equals(r1) || "true".equals(r1) || "1".equals(r2) || "true".equals(r2)) {
                        return true;
                    }
                }
            }
            if (fDeleted != null) {
                Object d = fDeleted.get(msg);
                if (d instanceof Integer && ((Integer) d) != 0) return true;
            }
            if (fMessageStatus != null) {
                Object st = fMessageStatus.get(msg);
                if (isRecalledStatusObj(st)) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean isRecalledStatusObj(Object st) {
        if (st == null) return false;
        String name = st.toString();
        return "RECALLED".equals(name) || "DELETED".equals(name);
    }

    private static Object resolveAvailableStatus(Object sampleStatus) {
        if (statusAvailableConst != null) return statusAvailableConst;
        if (sampleStatus == null) return null;
        try {
            Class<?> cls = sampleStatus.getClass();
            Field f = cls.getField("AVAILABLE");
            Object val = f.get(null);
            if (val != null) {
                statusAvailableConst = val;
                return val;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void saveSnapshot(Object msg, String content, byte[] contentPb, int msgType, boolean recalled) {
        String key = keyOf(msg);
        if (key == null) return;
        String safeC = (content != null && !content.isEmpty() && !isRecallPayload(content)) ? content : null;
        byte[] safePb = (contentPb != null && contentPb.length > 0) ? contentPb : null;

        SavedMsg prev = getSaved(key);
        if (safeC == null && safePb == null && prev == null) return;

        String mergedC = safeC != null ? safeC : (prev != null ? prev.content : null);
        byte[] mergedPb = safePb != null ? safePb : (prev != null ? prev.contentPb : null);
        int mergedType = msgType > 0 ? msgType : (prev != null ? prev.msgType : 0);
        boolean mergedRec = recalled || (prev != null && prev.recalled);

        SavedMsg next = new SavedMsg(mergedC, mergedPb, mergedType, mergedRec);
        if (!next.hasPayload()) return;
        if (prev != null
                && ((mergedC == null && prev.content == null) || (mergedC != null && mergedC.equals(prev.content)))
                && ((mergedPb == null && prev.contentPb == null) || (mergedPb != null && prev.contentPb != null && mergedPb.length == prev.contentPb.length))
                && mergedType == prev.msgType
                && mergedRec == prev.recalled) {
            return;
        }
        MEM.put(key, next);
        persist(key, msg, mergedC, mergedPb, mergedType, mergedRec);
    }

    private static void snapshotCurrent(Object msg, boolean recalled) {
        if (msg == null) return;
        initFields(msg.getClass());
        try {
            Object cObj = fContent != null ? fContent.get(msg) : null;
            String c = cObj instanceof String ? (String) cObj : null;
            Object pbObj = fContentPb != null ? fContentPb.get(msg) : null;
            byte[] pb = pbToBytes(pbObj);
            int t = fMsgType != null && fMsgType.get(msg) instanceof Integer ? (Integer) fMsgType.get(msg) : 0;
            saveSnapshot(msg, c, pb, t, recalled);
        } catch (Throwable ignored) {}
    }

    private static void markRecalled(Object msg) {
        String key = keyOf(msg);
        if (key == null) return;
        if (!RECALLED_KEYS.add(key)) return;
        SavedMsg prev = getSaved(key);
        if (prev != null && !prev.recalled) {
            SavedMsg updated = new SavedMsg(prev.content, prev.contentPb, prev.msgType, true);
            MEM.put(key, updated);
            persist(key, msg, prev.content, prev.contentPb, prev.msgType, true);
        } else if (prev == null) {
            snapshotCurrent(msg, true);
        }
        refreshBoundCell(key);
    }

    private static void refreshBoundCell(final String key) {
        if (key == null || !enabled()) return;
        WeakReference<View> ref = BOUND_CELLS.get(key);
        if (ref == null) return;
        final View row = ref.get();
        if (row == null) return;
        MAIN.post(() -> {
            Object tagKey = row.getTag(TAG_CELL_KEY);
            if (key.equals(tagKey)) {
                com.fasdeq13.airtok.core.SettingsInjector.onBindChatCell(row, true);
            }
        });
    }

    private static SavedMsg getSaved(String key) {
        if (key == null) return null;
        SavedMsg m = MEM.get(key);
        if (m != null) return m;
        DbHelper helper = db();
        if (helper == null) return null;
        try {
            SQLiteDatabase sdb = helper.getReadableDatabase();
            try (Cursor c = sdb.rawQuery(
                    "SELECT content, content_pb, msg_type, recalled FROM msgs WHERE k=? LIMIT 1",
                    new String[]{key})) {
                if (c.moveToFirst()) {
                    SavedMsg loaded = new SavedMsg(
                            c.getString(0), c.getBlob(1), c.getInt(2), c.getInt(3) != 0);
                    MEM.put(key, loaded);
                    return loaded;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void persist(String key, Object msg, String content, byte[] contentPb, int msgType, boolean recalled) {
        DbHelper helper = db();
        if (helper == null) return;
        try {
            String conv = fConvId != null && fConvId.get(msg) != null ? fConvId.get(msg).toString() : "";
            long sender = fSender != null && fSender.get(msg) instanceof Long ? (Long) fSender.get(msg) : 0L;
            ContentValues cv = new ContentValues();
            cv.put("k", key);
            cv.put("conv", conv);
            cv.put("sender", sender);
            cv.put("msg_type", msgType);
            cv.put("content", content);
            cv.put("content_pb", contentPb);
            cv.put("recalled", recalled ? 1 : 0);
            cv.put("ts", System.currentTimeMillis());
            helper.getWritableDatabase().insertWithOnConflict("msgs", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Throwable ignored) {}
    }

    public static void onBeforeSetContent(Object msg, String newVal) {
        if (!enabled()) return;
        if (msg == null) return;
        if (newVal == null || newVal.isEmpty() || isRecallPayload(newVal)) {
            snapshotCurrent(msg, false);
        }
    }

    public static void onBeforeSetContentPB(Object msg, Object newPb) {
        if (!enabled()) return;
        if (msg == null) return;
        if (pbToBytes(newPb) == null) {
            snapshotCurrent(msg, false);
        }
    }

    public static void onAddExt(Object msg, String k, String v) {
        if (!enabled()) return;
        if (msg == null || k == null) return;
        if (("s:is_recalled".equals(k) || "s:recalled".equals(k))
                && ("1".equals(v) || "true".equals(v))) {
            snapshotCurrent(msg, true);
            markRecalled(msg);
        }
    }

    public static void onSetMessageStatus(Object msg, Object status) {
        if (!enabled()) return;
        if (msg == null) return;
        if (isRecalledStatusObj(status)) {
            snapshotCurrent(msg, true);
            markRecalled(msg);
        }
    }

    public static boolean onIsRecalled(Object msg, boolean orig) {
        if (!enabled()) return orig;
        if (msg == null) return orig;
        if (orig) {
            markRecalled(msg);
        } else {
            snapshotCurrent(msg, isRawRecalled(msg));
        }
        if (orig && enabled()) {
            String key = keyOf(msg);
            SavedMsg s = getSaved(key);
            if (s != null && s.hasPayload()) return false;
        }
        return orig;
    }

    public static Object onGetMessageStatus(Object msg, Object orig) {
        if (!enabled()) return orig;
        if (msg == null) return orig;
        boolean rec = isRecalledStatusObj(orig);
        if (rec) {
            markRecalled(msg);
            if (enabled()) {
                String key = keyOf(msg);
                SavedMsg s = getSaved(key);
                if (s != null && s.hasPayload()) {
                    Object avail = resolveAvailableStatus(orig);
                    if (avail != null) return avail;
                }
            }
        }
        return orig;
    }

    public static boolean isMessageRecalled(Object msg) {
        if (msg == null || !enabled()) return false;
        if (isRawRecalled(msg)) return true;
        String key = keyOf(msg);
        if (key == null) return false;
        if (RECALLED_KEYS.contains(key)) return true;
        SavedMsg s = getSaved(key);
        return s != null && s.recalled;
    }

    public static void onBindPowerCell(Object cell, Object item) {
        if (cell == null) return;
        try {
            View row = extractCellView(cell);
            if (row == null) return;
            bindRow(row, findMsgObject(item, 0));
        } catch (Throwable ignored) {}
    }

    public static void onBindSkeletonCell(Object assem, Object item) {
        if (assem == null) return;
        try {
            Object vObj = assem.getClass().getMethod("getContainerView").invoke(assem);
            if (!(vObj instanceof View)) return;
            View row = (View) vObj;
            bindRow(row, findMsgObject(item, 0));
        } catch (Throwable ignored) {}
    }

    private static void bindRow(View row, Object msg) {
        Object oldKey = row.getTag(TAG_CELL_KEY);
        if (oldKey instanceof String) {
            BOUND_CELLS.computeIfPresent((String) oldKey, (key, ref) -> ref.get() == row ? null : ref);
        }
        String key = enabled() ? keyOf(msg) : null;
        row.setTag(TAG_CELL_KEY, key);
        if (key != null) {
            BOUND_CELLS.put(key, new WeakReference<>(row));
        }
        boolean recalled = isMessageRecalled(msg);
        com.fasdeq13.airtok.core.SettingsInjector.onBindChatCell(row, recalled);
    }

    private static View extractCellView(Object cell) {
        try {
            Field f = findField(cell.getClass(), "itemView");
            if (f != null) {
                Object v = f.get(cell);
                if (v instanceof View) return (View) v;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Object findMsgObject(Object obj, int depth) {
        if (obj == null || depth > 2) return null;
        String cn = obj.getClass().getName();
        if ("X.0DJg".equals(cn)) return obj;
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                try {
                    Class<?> ft = f.getType();
                    if (ft.isPrimitive() || ft == String.class || ft.isArray()) continue;
                    f.setAccessible(true);
                    Object val = f.get(obj);
                    if (val == null) continue;
                    String vcn = val.getClass().getName();
                    if ("X.0DJg".equals(vcn)) return val;
                    if (depth < 2 && (vcn.startsWith("X.") || vcn.contains(".im."))) {
                        Object deep = findMsgObject(val, depth + 1);
                        if (deep != null) return deep;
                    }
                } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    public static boolean onIsDeleted(Object msg, boolean orig) {
        if (!enabled()) return orig;
        if (msg == null) return orig;
        if (orig) markRecalled(msg);
        if (orig && enabled()) {
            String key = keyOf(msg);
            SavedMsg s = getSaved(key);
            if (s != null && s.hasPayload()) return false;
        }
        return orig;
    }

    @SuppressWarnings("unchecked")
    public static void onRecallExt(Object msg, Object extObj) {
        if (!enabled()) return;
        if (msg == null) return;
        initFields(msg.getClass());
        try {
            boolean mapRec = false;
            if (extObj instanceof Map) {
                Map<Object, Object> m = (Map<Object, Object>) extObj;
                Object r1 = m.get("s:is_recalled");
                Object r2 = m.get("s:recalled");
                mapRec = "1".equals(r1) || "true".equals(r1) || "1".equals(r2) || "true".equals(r2);
            }
            snapshotCurrent(msg, mapRec || isRawRecalled(msg));
            if (mapRec) {
                markRecalled(msg);
            }
            if (enabled() && extObj instanceof Map && mapRec) {
                Map<Object, Object> m = (Map<Object, Object>) extObj;
                m.remove("s:is_recalled");
                m.remove("s:recalled");
            }
        } catch (Throwable ignored) {}
    }

    public static String onGetContent(Object msg, String orig) {
        if (!enabled()) return orig;
        if (msg == null) return orig;
        initFields(msg.getClass());
        int type = 0;
        byte[] curPb = null;
        try {
            if (fMsgType != null) {
                Object t = fMsgType.get(msg);
                if (t instanceof Integer) type = (Integer) t;
            }
            if (fContentPb != null) {
                curPb = pbToBytes(fContentPb.get(msg));
            }
        } catch (Throwable ignored) {}

        String key = keyOf(msg);
        boolean knownRec = key != null && RECALLED_KEYS.contains(key);
        boolean recalledNow = isRawRecalled(msg) || isRecallPayload(orig) || knownRec;
        if (!recalledNow && orig != null && !orig.isEmpty()) {
            saveSnapshot(msg, orig, curPb, type, false);
            return orig;
        }
        if (isRawRecalled(msg) || isRecallPayload(orig)) {
            markRecalled(msg);
        }
        if (enabled() && key != null) {
            SavedMsg saved = getSaved(key);
            if (saved != null && (saved.recalled || recalledNow)) {
                if (saved.content != null && !saved.content.isEmpty()) {
                    return annotateDeleted(saved.content);
                }
                return orig != null ? orig : "";
            }
        }
        return orig;
    }

    public static Object onGetContentPB(Object msg, Object orig) {
        if (!enabled()) return orig;
        if (msg == null) return orig;
        initFields(msg.getClass());
        byte[] origBytes = pbToBytes(orig);
        String curC = null;
        int type = 0;
        try {
            Object cObj = fContent != null ? fContent.get(msg) : null;
            if (cObj instanceof String) curC = (String) cObj;
            if (fMsgType != null && fMsgType.get(msg) instanceof Integer) {
                type = (Integer) fMsgType.get(msg);
            }
        } catch (Throwable ignored) {}

        String key = keyOf(msg);
        boolean knownRec = key != null && RECALLED_KEYS.contains(key);
        boolean recalledNow = isRawRecalled(msg) || knownRec;
        if (!recalledNow && origBytes != null && origBytes.length > 0) {
            saveSnapshot(msg, curC, origBytes, type, false);
            return orig;
        }
        if (isRawRecalled(msg)) {
            markRecalled(msg);
        }
        if (enabled() && key != null && origBytes == null) {
            SavedMsg saved = getSaved(key);
            if (saved != null && (saved.recalled || recalledNow) && saved.contentPb != null && saved.contentPb.length > 0) {
                Object restored = bytesToPb(saved.contentPb, orig);
                if (restored != null) return restored;
            }
        }
        return orig;
    }

    public static int onGetMsgType(Object msg, int orig) {
        if (msg == null || !enabled()) return orig;
        String key = keyOf(msg);
        if (key == null) return orig;
        SavedMsg saved = getSaved(key);
        if (saved != null && (saved.recalled || isRawRecalled(msg) || RECALLED_KEYS.contains(key)) && saved.msgType > 0) {
            return saved.msgType;
        }
        return orig;
    }

    private static boolean isRecallPayload(String content) {
        if (content == null || content.isEmpty()) return false;
        return content.contains("\"recall_info\"") || (content.contains("\"aweType\":1")
                && content.contains("\"recalled\""));
    }

    private static String annotateDeleted(String raw) {
        if (raw == null || raw.isEmpty()) return raw;
        try {
            JSONObject obj = new JSONObject(raw);
            if (obj.has("text")) {
                String txt = obj.optString("text", "");
                if (!txt.endsWith("(удалено)")) {
                    obj.put("text", txt + " (удалено)");
                }
                return obj.toString();
            }
            return raw;
        } catch (Throwable ignored) {
            return raw.endsWith("(удалено)") ? raw : (raw + " (удалено)");
        }
    }

    private static final class DbHelper extends SQLiteOpenHelper {
        DbHelper(Context ctx) {
            super(ctx, "airtok_im_log.db", null, 2);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS msgs (k TEXT PRIMARY KEY, conv TEXT, sender INTEGER, msg_type INTEGER, content TEXT, content_pb BLOB, recalled INTEGER, ts INTEGER)");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            if (oldVersion < 2) {
                try {
                    db.execSQL("ALTER TABLE msgs ADD COLUMN content_pb BLOB");
                } catch (Throwable ignored) {}
            }
        }
    }
}
