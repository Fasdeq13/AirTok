package com.fasdeq13.airtok.hooks;

import android.app.Notification;
import android.app.NotificationManager;
import android.os.Build;
import android.os.Bundle;

import com.fasdeq13.airtok.core.Prefs;

import java.util.Locale;

public final class NotifyHook {

    private NotifyHook() {}

    public static void notify(NotificationManager nm, int id, Notification n) {
        if (nm == null || n == null) return;
        if (shouldBlock(n)) return;
        nm.notify(id, n);
    }

    public static void notify(NotificationManager nm, String tag, int id, Notification n) {
        if (nm == null || n == null) return;
        if (shouldBlock(n)) return;
        nm.notify(tag, id, n);
    }

    private static boolean shouldBlock(Notification n) {
        try {
            StringBuilder sb = new StringBuilder();
            if (Build.VERSION.SDK_INT >= 26 && n.getChannelId() != null) {
                sb.append(n.getChannelId()).append(' ');
            }
            Bundle ex = n.extras;
            if (ex != null) {
                appendObj(sb, ex.getCharSequence(Notification.EXTRA_TITLE));
                appendObj(sb, ex.getCharSequence(Notification.EXTRA_TEXT));
                appendObj(sb, ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
                appendObj(sb, ex.getCharSequence(Notification.EXTRA_SUB_TEXT));
            }
            appendObj(sb, n.tickerText);
            String s = sb.toString().toLowerCase(Locale.ROOT);
            if (s.isEmpty()) return false;

            if (!Prefs.isNotifyDm() && (s.contains("direct_message") || s.contains("chat")
                    || s.contains("im_") || s.contains("написал") || s.contains("прислал")
                    || s.contains("сообщение") || s.contains("отправил вам") || s.contains("sent you a message"))) {
                return true;
            }
            if (!Prefs.isNotifyLive() && (s.contains("live") || s.contains("эфир")
                    || s.contains("трансляц") || s.contains("в эфире") || s.contains("started a live"))) {
                return true;
            }
            if (!Prefs.isNotifyComments() && (s.contains("comment") || s.contains("mention")
                    || s.contains("replied") || s.contains("коммент") || s.contains("ответил")
                    || s.contains("упомянул"))) {
                return true;
            }
            if (!Prefs.isNotifyLikes() && (s.contains("digg") || s.contains("like")
                    || s.contains("лайк") || s.contains("понравил"))) {
                return true;
            }
            if (!Prefs.isNotifyFollows() && (s.contains("follow") || s.contains("friend")
                    || s.contains("подпис") || s.contains("друг"))) {
                return true;
            }
            if (!Prefs.isNotifySystem() && (s.contains("shop") || s.contains("promo")
                    || s.contains("system") || s.contains("account") || s.contains("обновлен")
                    || s.contains("акци") || s.contains("скидк") || s.contains("систем")
                    || s.contains("безопас"))) {
                return true;
            }
            if (!Prefs.isNotifyRecs() && (s.contains("recommend") || s.contains("digest")
                    || s.contains("view") || s.contains("watch") || s.contains("trending")
                    || s.contains("популяр") || s.contains("набрал") || s.contains("просмотр")
                    || s.contains("рекоменд") || s.contains("посмотрите") || s.contains("выложил"))) {
                return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static void appendObj(StringBuilder sb, CharSequence cs) {
        if (cs != null && cs.length() > 0) {
            sb.append(cs).append(' ');
        }
    }
}
