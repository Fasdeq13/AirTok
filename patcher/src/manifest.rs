use anyhow::Result;

use crate::axml::{AxmlDocument, AxmlElement, ANDROID_NS, TYPE_INT_DEC, TYPE_INT_HEX};

pub const MOD_LABEL: &str = "AirTok";
pub const SETTINGS_ACTIVITY: &str = "com.fasdeq13.airtok.ui.SettingsActivity";
pub const PIN_LOCK_ACTIVITY: &str = "com.fasdeq13.airtok.security.PinLockActivity";
pub const PLUGIN_IMPORT_ACTIVITY: &str = "com.fasdeq13.airtok.plugins.PluginImportActivity";
pub const STARTUP_PROVIDER: &str = "com.fasdeq13.airtok.core.AirTokProvider";
pub const THEME_NO_ACTION_BAR: u32 = 0x01030225;

pub fn patch_manifest(doc: &mut AxmlDocument) -> Result<(String, String, u32)> {
    let orig_pkg = doc
        .root
        .get_attr("package", None)
        .and_then(|a| a.str_value.clone())
        .unwrap_or_else(|| "com.zhiliaoapp.musically".to_string());

    let ver_name = doc
        .root
        .get_attr("versionName", Some(ANDROID_NS))
        .and_then(|a| a.str_value.clone())
        .unwrap_or_else(|| "48.0.3".to_string());

    let mut min_sdk = 23u32;
    if let Some(uses_sdk) = doc.root.children.iter().find(|c| c.name == "uses-sdk") {
        if let Some(ms) = uses_sdk.get_attr("minSdkVersion", Some(ANDROID_NS)) {
            if ms.value_type == TYPE_INT_DEC || ms.value_type == TYPE_INT_HEX {
                min_sdk = ms.value_data;
            }
        }
    }

    let has_bat = doc.root.children.iter().any(|c| {
        c.name == "uses-permission"
            && c.get_attr("name", Some(ANDROID_NS))
                .and_then(|a| a.str_value.as_deref())
                == Some("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS")
    });
    if !has_bat {
        let mut perm = AxmlElement::new("uses-permission");
        perm.set_str_attr(
            "name",
            "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
            Some(ANDROID_NS),
        );
        doc.root.children.push(perm);
    }

    let app = doc
        .root
        .children
        .iter_mut()
        .find(|c| c.name == "application")
        .ok_or_else(|| anyhow::anyhow!("No <application> element"))?;

    app.set_str_attr("label", MOD_LABEL, Some(ANDROID_NS));

    let has_settings = app.children.iter().any(|c| {
        c.name == "activity"
            && c.get_attr("name", Some(ANDROID_NS))
                .and_then(|a| a.str_value.as_deref())
                == Some(SETTINGS_ACTIVITY)
    });
    if !has_settings {
        let mut act = AxmlElement::new("activity");
        act.set_str_attr("name", SETTINGS_ACTIVITY, Some(ANDROID_NS));
        act.set_str_attr("label", MOD_LABEL, Some(ANDROID_NS));
        act.set_bool_attr("exported", false, Some(ANDROID_NS));
        act.set_ref_attr("theme", THEME_NO_ACTION_BAR, Some(ANDROID_NS));
        app.children.push(act);
    }

    let has_pin = app.children.iter().any(|c| {
        c.name == "activity"
            && c.get_attr("name", Some(ANDROID_NS))
                .and_then(|a| a.str_value.as_deref())
                == Some(PIN_LOCK_ACTIVITY)
    });
    if !has_pin {
        let mut act = AxmlElement::new("activity");
        act.set_str_attr("name", PIN_LOCK_ACTIVITY, Some(ANDROID_NS));
        act.set_str_attr("label", MOD_LABEL, Some(ANDROID_NS));
        act.set_bool_attr("exported", false, Some(ANDROID_NS));
        act.set_ref_attr("theme", THEME_NO_ACTION_BAR, Some(ANDROID_NS));
        app.children.push(act);
    }

    let has_plugin_act = app.children.iter().any(|c| {
        c.name == "activity"
            && c.get_attr("name", Some(ANDROID_NS))
                .and_then(|a| a.str_value.as_deref())
                == Some(PLUGIN_IMPORT_ACTIVITY)
    });
    if !has_plugin_act {
        let mut act = AxmlElement::new("activity");
        act.set_str_attr("name", PLUGIN_IMPORT_ACTIVITY, Some(ANDROID_NS));
        act.set_str_attr("label", "Плагин AirTok", Some(ANDROID_NS));
        act.set_bool_attr("exported", true, Some(ANDROID_NS));
        act.set_ref_attr("theme", THEME_NO_ACTION_BAR, Some(ANDROID_NS));

        let mut f1 = AxmlElement::new("intent-filter");
        let mut a1 = AxmlElement::new("action");
        a1.set_str_attr("name", "android.intent.action.VIEW", Some(ANDROID_NS));
        let mut c1 = AxmlElement::new("category");
        c1.set_str_attr("name", "android.intent.category.DEFAULT", Some(ANDROID_NS));
        let mut c2 = AxmlElement::new("category");
        c2.set_str_attr("name", "android.intent.category.BROWSABLE", Some(ANDROID_NS));
        let mut d_file = AxmlElement::new("data");
        d_file.set_str_attr("scheme", "file", Some(ANDROID_NS));
        d_file.set_str_attr("host", "*", Some(ANDROID_NS));
        d_file.set_str_attr("pathPattern", ".*\\.mtp", Some(ANDROID_NS));
        d_file.set_str_attr("mimeType", "*/*", Some(ANDROID_NS));
        let mut d_content = AxmlElement::new("data");
        d_content.set_str_attr("scheme", "content", Some(ANDROID_NS));
        d_content.set_str_attr("host", "*", Some(ANDROID_NS));
        d_content.set_str_attr("pathPattern", ".*\\.mtp", Some(ANDROID_NS));
        d_content.set_str_attr("mimeType", "*/*", Some(ANDROID_NS));
        let mut d_mime = AxmlElement::new("data");
        d_mime.set_str_attr("scheme", "content", Some(ANDROID_NS));
        d_mime.set_str_attr("mimeType", "application/octet-stream", Some(ANDROID_NS));

        f1.children.extend([a1, c1, c2, d_file, d_content, d_mime]);
        act.children.push(f1);
        app.children.push(act);
    }

    let has_prov = app.children.iter().any(|c| {
        c.name == "provider"
            && c.get_attr("name", Some(ANDROID_NS))
                .and_then(|a| a.str_value.as_deref())
                == Some(STARTUP_PROVIDER)
    });
    if !has_prov {
        let mut prov = AxmlElement::new("provider");
        prov.set_str_attr("name", STARTUP_PROVIDER, Some(ANDROID_NS));
        prov.set_str_attr(
            "authorities",
            &format!("{orig_pkg}.airtokprovider"),
            Some(ANDROID_NS),
        );
        prov.set_bool_attr("exported", false, Some(ANDROID_NS));
        prov.set_int_attr("initOrder", 99999, Some(ANDROID_NS));
        app.children.push(prov);
    }

    Ok((orig_pkg, ver_name, min_sdk))
}
