package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import com.bytedance.ies.abmock.SettingsManager;

import java.util.HashMap;
import java.util.Map;

public final class FlagsHook {

    private static final Map<String, Object> OVERRIDES = new HashMap<>();

    static {
        Integer one = 1;
        Integer zero = 0;

        String[] bannerOnes = {
                "profile_banner", "profile_banner_switch", "profile_banner_bypass_check",
                "profile_banner_platform", "enable_profile_banner_force_update_for_cold_start",
                "enable_profile_banner_refresh_bypass_session_block", "enable_profile_banner_check_show_empty_post",
                "profile_banner_force_update_for_cold_start", "profile_banner_refresh_bypass_session_block",
                "profile_banner_action_param_enable", "close_friend_profile_banner_switch",
                "close_friend_debug_profile_banner_bypass_check", "profile_bg_in_allow_list",
                "profile_bg_enable_consumption_group", "profile_bg_delete_enable",
                "profile_bg_image_preview", "profile_bg_status_bar_immersive_fix",
                "profile_bg_translation_range_fix", "show_studio_profile_banner",
                "profile_top_banner", "profile_bottom_banner", "profile_page_banner_status",
                "profile_banner_promote_keva_repo_", "profile_banner_with_same_poi",
                "profile_banner_check_show_empty_post", "banner_unified_render_enable",
                "offline_mode_expand_entrance"
        };
        for (String k : bannerOnes) OVERRIDES.put(k, one);
        OVERRIDES.put("profile_banner_close", zero);
        OVERRIDES.put("profile_banner_freq_control", zero);
        OVERRIDES.put("profile_banner_mobile_block_funnel", zero);

        String[] featureOnes = {
                "im_nudge_enable", "im_quick_interaction_enable", "im_emoji_reaction_enable",
                "im_chat_streak_nudge_enable", "im_streak_nudge_enable", "im_streak_pet_enable",
                "im_message_bubble_layout_setting", "following_inbox_bubble_enable",
                "tt_comment_repost", "tt_comment_repost_interaction", "tt_audio_comment_repost",
                "audio_comment_publish", "enable_self_repost", "long_press_speed_up_enable",
                "long_press_speed_play_component", "long_press_speed_up_and_clear_mode",
                "long_press_speed_up_lock", "comment_auto_translation_enabled"
        };
        for (String k : featureOnes) OVERRIDES.put(k, one);
        OVERRIDES.put("comment_multi_photo_group", 2);
        OVERRIDES.put("studio_publish_limit_hashtag_switch", zero);
        OVERRIDES.put("circle_search_block", zero);

        String[] adFalse = {
                "enable_normal_splash_ad", "enable_normal_splash_ad_ab", "splash_ad_enable",
                "enable_live_splash", "search_ad_refactor_enable", "search_enable_mix_adgap",
                "commerce_enable"
        };
        for (String k : adFalse) OVERRIDES.put(k, Boolean.FALSE);
    }

    private FlagsHook() {}

    public static boolean checkBool(String key, boolean orig) {
        if (key != null) {
            Object v = OVERRIDES.get(key);
            if (v instanceof Boolean) {
                if ((Boolean) v == Boolean.FALSE && !Prefs.isSponsorBlock()) return orig;
                return (Boolean) v;
            }
            if (v instanceof Number) return ((Number) v).intValue() != 0;
        }
        return orig;
    }

    public static int checkInt(String key, int orig) {
        if (key != null) {
            Object v = OVERRIDES.get(key);
            if (v instanceof Number) return ((Number) v).intValue();
            if (v instanceof Boolean) return ((Boolean) v) ? 1 : 0;
        }
        return orig;
    }

    public static String checkString(String key, String orig) {
        if (key != null) {
            Object v = OVERRIDES.get(key);
            if (v instanceof String) return (String) v;
        }
        return orig;
    }

    public static boolean getBool(SettingsManager sm, String key, boolean def) {
        boolean orig = sm == null ? def : sm.LIZ(key, def);
        return checkBool(key, orig);
    }

    public static int getInt(SettingsManager sm, String key, int def) {
        int orig = sm == null ? def : sm.LJ(key, def);
        return checkInt(key, orig);
    }

    public static long getLong(SettingsManager sm, String key, long def) {
        if (key != null) {
            Object v = OVERRIDES.get(key);
            if (v instanceof Number) return ((Number) v).longValue();
        }
        return sm == null ? def : sm.LJFF(key, def);
    }

    public static String getString(SettingsManager sm, String key, String def) {
        String orig = sm == null ? def : sm.LJI(key, def);
        return checkString(key, orig);
    }
}
