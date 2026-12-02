package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.plugins.PluginManager;

import android.telephony.TelephonyManager;

public final class RegionHook {

    private RegionHook() {}

    public static String getSimCountryIso(TelephonyManager tm) {
        String v = !Prefs.isRegionSpoofEnabled()
                ? (tm == null ? "" : tm.getSimCountryIso())
                : RegionData.current().iso;
        return PluginManager.dispatchRegion("sim_country", v);
    }

    public static String getNetworkCountryIso(TelephonyManager tm) {
        String v = !Prefs.isRegionSpoofEnabled()
                ? (tm == null ? "" : tm.getNetworkCountryIso())
                : RegionData.current().iso;
        return PluginManager.dispatchRegion("network_country", v);
    }

    public static String getSimOperator(TelephonyManager tm) {
        String v = !Prefs.isRegionSpoofEnabled()
                ? (tm == null ? "" : tm.getSimOperator())
                : RegionData.current().mccmnc;
        return PluginManager.dispatchRegion("sim_operator", v);
    }

    public static String getNetworkOperator(TelephonyManager tm) {
        String v = !Prefs.isRegionSpoofEnabled()
                ? (tm == null ? "" : tm.getNetworkOperator())
                : RegionData.current().mccmnc;
        return PluginManager.dispatchRegion("network_operator", v);
    }

    public static String getSimOperatorName(TelephonyManager tm) {
        String v = !Prefs.isRegionSpoofEnabled()
                ? (tm == null ? "" : tm.getSimOperatorName())
                : RegionData.current().carrier;
        return PluginManager.dispatchRegion("sim_operator_name", v);
    }

    public static String getNetworkOperatorName(TelephonyManager tm) {
        String v = !Prefs.isRegionSpoofEnabled()
                ? (tm == null ? "" : tm.getNetworkOperatorName())
                : RegionData.current().carrier;
        return PluginManager.dispatchRegion("network_operator_name", v);
    }

    public static boolean hasIccCard(TelephonyManager tm) {
        if (!Prefs.isRegionSpoofEnabled()) {
            return tm != null && tm.hasIccCard();
        }
        return true;
    }

    public static int getSimState(TelephonyManager tm) {
        if (!Prefs.isRegionSpoofEnabled()) {
            return tm == null ? TelephonyManager.SIM_STATE_UNKNOWN : tm.getSimState();
        }
        return TelephonyManager.SIM_STATE_READY;
    }

    public static int getSimState(TelephonyManager tm, int slotIndex) {
        if (!Prefs.isRegionSpoofEnabled()) {
            if (tm == null) return TelephonyManager.SIM_STATE_UNKNOWN;
            return android.os.Build.VERSION.SDK_INT >= 26
                    ? tm.getSimState(slotIndex)
                    : tm.getSimState();
        }
        return TelephonyManager.SIM_STATE_READY;
    }
}
