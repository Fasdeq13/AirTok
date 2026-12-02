package com.fasdeq13.airtok.hooks;

import java.util.ArrayList;
import java.util.List;

public final class OfflineHook {

    private OfflineHook() {}

    @SuppressWarnings("unchecked")
    public static List<Integer> filterTierList(List<Integer> orig) {
        List<Integer> out = new ArrayList<>();
        if (orig != null) out.addAll(orig);
        if (!out.contains(480) && out.contains(200)) {
            out.add(480);
        }
        if (!out.contains(1000)) {
            out.add(1000);
        }
        return out;
    }
}
