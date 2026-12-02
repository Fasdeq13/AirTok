use anyhow::{ensure, Result};
use memchr::memmem;
use rayon::prelude::*;
use regex::Regex;
use std::fs;
use std::path::{Path, PathBuf};
use std::process::Command;
use std::sync::atomic::{AtomicUsize, Ordering};

use crate::apk_zip::ApkZip;

const TELEPHONY: &str = "Landroid/telephony/TelephonyManager;";
const FEED_ITEM_LIST: &str = "Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;";
const AWEME: &str = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;";
const AUDIO_TRACK: &str = "Landroid/media/AudioTrack;";
const GOOGLE_AUTH: &str = "Lcom/bytedance/lobby/google/GoogleAuth;";
const MUSIC: &str = "Lcom/ss/android/ugc/aweme/music/model/Music;";
const VIDEO: &str = "Lcom/ss/android/ugc/aweme/feed/model/Video;";
const SETTINGS_MANAGER: &str = "Lcom/bytedance/ies/abmock/SettingsManager;";
const NOTIFY_MANAGER: &str = "Landroid/app/NotificationManager;";

const REGION_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/RegionHook;";
const FEED_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/FeedHook;";
const BEAT_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/BeatHook;";
const SOUND_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/SoundHook;";
const DOWNLOAD_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/DownloadHook;";
const FLAGS_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/FlagsHook;";
const OFFLINE_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/OfflineHook;";
const RECALLED_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/RecalledHook;";
const GHOST_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/GhostHook;";
const ACCENT_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/AccentHook;";
const NOTIFY_HOOK: &str = "Lcom/fasdeq13/airtok/hooks/NotifyHook;";
const SETTINGS_INJECTOR: &str = "Lcom/fasdeq13/airtok/core/SettingsInjector;";

struct RewriteRule {
    needle: String,
    target_owner: &'static str,
    target_method: &'static str,
    target_sig: String,
}

fn build_rules() -> Vec<RewriteRule> {
    let raw: &[(&str, &str, &str, &str, &str, String)] = &[
        (TELEPHONY, "getSimCountryIso", "()Ljava/lang/String;", REGION_HOOK, "getSimCountryIso", format!("({TELEPHONY})Ljava/lang/String;")),
        (TELEPHONY, "getNetworkCountryIso", "()Ljava/lang/String;", REGION_HOOK, "getNetworkCountryIso", format!("({TELEPHONY})Ljava/lang/String;")),
        (TELEPHONY, "getSimOperator", "()Ljava/lang/String;", REGION_HOOK, "getSimOperator", format!("({TELEPHONY})Ljava/lang/String;")),
        (TELEPHONY, "getNetworkOperator", "()Ljava/lang/String;", REGION_HOOK, "getNetworkOperator", format!("({TELEPHONY})Ljava/lang/String;")),
        (TELEPHONY, "getSimOperatorName", "()Ljava/lang/String;", REGION_HOOK, "getSimOperatorName", format!("({TELEPHONY})Ljava/lang/String;")),
        (TELEPHONY, "getNetworkOperatorName", "()Ljava/lang/String;", REGION_HOOK, "getNetworkOperatorName", format!("({TELEPHONY})Ljava/lang/String;")),
        (TELEPHONY, "hasIccCard", "()Z", REGION_HOOK, "hasIccCard", format!("({TELEPHONY})Z")),
        (TELEPHONY, "getSimState", "()I", REGION_HOOK, "getSimState", format!("({TELEPHONY})I")),
        (TELEPHONY, "getSimState", "(I)I", REGION_HOOK, "getSimState", format!("({TELEPHONY}I)I")),
        (FEED_ITEM_LIST, "getItems", "()Ljava/util/List;", FEED_HOOK, "filterItems", format!("({FEED_ITEM_LIST})Ljava/util/List;")),
        (AWEME, "getDesc", "()Ljava/lang/String;", FEED_HOOK, "getDesc", format!("({AWEME})Ljava/lang/String;")),
        (AUDIO_TRACK, "write", "([BII)I", BEAT_HOOK, "write", format!("({AUDIO_TRACK}[BII)I")),
        (AUDIO_TRACK, "write", "([BIII)I", BEAT_HOOK, "write", format!("({AUDIO_TRACK}[BIII)I")),
        (AUDIO_TRACK, "write", "([SII)I", BEAT_HOOK, "write", format!("({AUDIO_TRACK}[SII)I")),
        (AUDIO_TRACK, "write", "([SIII)I", BEAT_HOOK, "write", format!("({AUDIO_TRACK}[SIII)I")),
        (AUDIO_TRACK, "write", "([FIII)I", BEAT_HOOK, "write", format!("({AUDIO_TRACK}[FIII)I")),
        (AUDIO_TRACK, "write", "(Ljava/nio/ByteBuffer;II)I", BEAT_HOOK, "write", format!("({AUDIO_TRACK}Ljava/nio/ByteBuffer;II)I")),
        (AUDIO_TRACK, "write", "(Ljava/nio/ByteBuffer;IIJ)I", BEAT_HOOK, "write", format!("({AUDIO_TRACK}Ljava/nio/ByteBuffer;IIJ)I")),
        (MUSIC, "available", "()Z", SOUND_HOOK, "available", format!("({MUSIC})Z")),
        (MUSIC, "getMusicStatus", "()I", SOUND_HOOK, "getMusicStatus", format!("({MUSIC})I")),
        (MUSIC, "isMuteShare", "()Z", SOUND_HOOK, "isMuteShare", format!("({MUSIC})Z")),
        (MUSIC, "getMuteType", "()I", SOUND_HOOK, "getMuteType", format!("({MUSIC})I")),
        (VIDEO, "getDownloadAddr", "()Lcom/ss/android/ugc/aweme/base/model/UrlModel;", DOWNLOAD_HOOK, "getDownloadAddr", format!("({VIDEO})Lcom/ss/android/ugc/aweme/base/model/UrlModel;")),
        (SETTINGS_MANAGER, "LIZ", "(Ljava/lang/String;Z)Z", FLAGS_HOOK, "getBool", format!("({SETTINGS_MANAGER}Ljava/lang/String;Z)Z")),
        (SETTINGS_MANAGER, "LJ", "(Ljava/lang/String;I)I", FLAGS_HOOK, "getInt", format!("({SETTINGS_MANAGER}Ljava/lang/String;I)I")),
        (SETTINGS_MANAGER, "LJFF", "(Ljava/lang/String;J)J", FLAGS_HOOK, "getLong", format!("({SETTINGS_MANAGER}Ljava/lang/String;J)J")),
        (SETTINGS_MANAGER, "LJI", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", FLAGS_HOOK, "getString", format!("({SETTINGS_MANAGER}Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")),
        (NOTIFY_MANAGER, "notify", "(ILandroid/app/Notification;)V", NOTIFY_HOOK, "notify", format!("({NOTIFY_MANAGER}ILandroid/app/Notification;)V")),
        (NOTIFY_MANAGER, "notify", "(Ljava/lang/String;ILandroid/app/Notification;)V", NOTIFY_HOOK, "notify", format!("({NOTIFY_MANAGER}Ljava/lang/String;ILandroid/app/Notification;)V")),
    ];

    raw.iter()
        .map(|(o, m, s, to, tm, ts)| RewriteRule {
            needle: format!("{o}->{m}{s}"),
            target_owner: to,
            target_method: tm,
            target_sig: ts.clone(),
        })
        .collect()
}

pub fn next_dex_name(names: &[String]) -> String {
    let max_n = names
        .iter()
        .filter_map(|n| {
            let rest = n.strip_prefix("classes")?.strip_suffix(".dex")?;
            if rest.is_empty() {
                Some(1u32)
            } else {
                rest.parse::<u32>().ok()
            }
        })
        .max()
        .unwrap_or(0);
    let nxt = max_n + 1;
    if nxt == 1 {
        "classes.dex".to_string()
    } else {
        format!("classes{nxt}.dex")
    }
}

fn collect_java(dir: &Path, out: &mut Vec<PathBuf>) -> Result<()> {
    if !dir.is_dir() {
        return Ok(());
    }
    for entry in fs::read_dir(dir)? {
        let p = entry?.path();
        if p.is_dir() {
            collect_java(&p, out)?;
        } else if p.extension().and_then(|e| e.to_str()) == Some("java") {
            out.push(p);
        }
    }
    Ok(())
}

pub fn compile_mod_dex(
    java_dir: &Path,
    plugins_dir: &Path,
    stubs_dir: &Path,
    android_jar: &str,
    min_sdk: u32,
    javac_bin: &str,
    d8_bin: &str,
) -> Result<Vec<u8>> {
    let tmp = tempfile::tempdir()?;
    let stub_cls = tmp.path().join("stub_classes");
    let mod_cls = tmp.path().join("mod_classes");
    let dex_out = tmp.path().join("dex");
    fs::create_dir_all(&stub_cls)?;
    fs::create_dir_all(&mod_cls)?;
    fs::create_dir_all(&dex_out)?;

    let mut stub_files = Vec::new();
    collect_java(stubs_dir, &mut stub_files)?;
    stub_files.sort();
    if !stub_files.is_empty() {
        let st = Command::new(javac_bin)
            .args(["--release", "8", "-cp", android_jar, "-d"])
            .arg(&stub_cls)
            .args(&stub_files)
            .status()?;
        ensure!(st.success(), "javac stubs failed");
    }

    let mut mod_files = Vec::new();
    collect_java(java_dir, &mut mod_files)?;
    collect_java(plugins_dir, &mut mod_files)?;
    mod_files.sort();
    ensure!(!mod_files.is_empty(), "No Java files in mod");

    let cp = if stub_files.is_empty() {
        android_jar.to_string()
    } else {
        format!("{android_jar}:{}", stub_cls.display())
    };
    let st = Command::new(javac_bin)
        .args(["--release", "8", "-encoding", "UTF-8", "-cp", &cp, "-d"])
        .arg(&mod_cls)
        .args(&mod_files)
        .status()?;
    ensure!(st.success(), "javac mod failed");

    let mut class_files = Vec::new();
    fn collect_cls(dir: &Path, out: &mut Vec<PathBuf>) -> Result<()> {
        for e in fs::read_dir(dir)? {
            let p = e?.path();
            if p.is_dir() {
                collect_cls(&p, out)?;
            } else if p.extension().and_then(|x| x.to_str()) == Some("class") {
                out.push(p);
            }
        }
        Ok(())
    }
    collect_cls(&mod_cls, &mut class_files)?;

    let st = Command::new(d8_bin)
        .args(["--min-api", &min_sdk.to_string(), "--lib", android_jar, "--classpath"])
        .arg(&stub_cls)
        .args(["--output"])
        .arg(&dex_out)
        .args(&class_files)
        .status()?;
    ensure!(st.success(), "d8 failed");

    Ok(fs::read(dex_out.join("classes.dex"))?)
}

fn patch_method_body(src: &str, method_prefix: &str, mut xform: impl FnMut(&str) -> String) -> String {
    let mut out = String::with_capacity(src.len());
    let mut pos = 0usize;
    while let Some(rel) = src[pos..].find(".method ") {
        let m_start = pos + rel;
        out.push_str(&src[pos..m_start]);
        let Some(end_rel) = src[m_start..].find("\n.end method") else {
            out.push_str(&src[m_start..]);
            return out;
        };
        let m_end = m_start + end_rel + "\n.end method".len();
        let block = &src[m_start..m_end];
        let first_line_end = block.find('\n').unwrap_or(block.len());
        let header = &block[..first_line_end];
        if header.contains(method_prefix) {
            out.push_str(&xform(block));
        } else {
            out.push_str(block);
        }
        pos = m_end;
    }
    out.push_str(&src[pos..]);
    out
}

fn inject_after_registers(block: &str, new_regs: Option<u32>, snippet: &str) -> String {
    let mut out = String::with_capacity(block.len() + snippet.len() + 16);
    let mut injected = false;
    for line in block.split_inclusive('\n') {
        let trimmed = line.trim();
        if !injected && trimmed.starts_with(".registers ") {
            if let Some(min_n) = new_regs {
                let cur_n = trimmed
                    .strip_prefix(".registers ")
                    .and_then(|s| s.trim().parse::<u32>().ok())
                    .unwrap_or(0);
                out.push_str(&format!("    .registers {}\n", cur_n.max(min_n)));
            } else {
                out.push_str(line);
            }
            out.push('\n');
            out.push_str(snippet);
            out.push('\n');
            injected = true;
            continue;
        }
        out.push_str(line);
    }
    out
}

fn wrap_returns_with_cast(
    block: &str,
    ret_op: &str,
    move_op: &str,
    key_reg: Option<&str>,
    hook_cls: &str,
    hook_method: &str,
    hook_sig: &str,
    cast_type: Option<&str>,
) -> String {
    let mut out = String::with_capacity(block.len() + 256);
    for line in block.split_inclusive('\n') {
        let t = line.trim();
        if let Some(reg) = t.strip_prefix(ret_op).map(str::trim) {
            let regs = match key_reg {
                Some(kr) => format!("{kr}, {reg}"),
                None => reg.to_string(),
            };
            out.push_str(&format!(
                "    invoke-static {{{regs}}}, {hook_cls}->{hook_method}{hook_sig}\n    {move_op} {reg}\n"
            ));
            if let Some(ty) = cast_type {
                out.push_str(&format!("    check-cast {reg}, {ty}\n"));
            }
            out.push_str(&format!("    {ret_op} {reg}\n"));
        } else {
            out.push_str(line);
        }
    }
    out
}

fn wrap_returns_with_key(
    block: &str,
    ret_op: &str,
    move_op: &str,
    key_reg: Option<&str>,
    hook_cls: &str,
    hook_method: &str,
    hook_sig: &str,
) -> String {
    wrap_returns_with_cast(block, ret_op, move_op, key_reg, hook_cls, hook_method, hook_sig, None)
}

fn inject_before_return_void(block: &str, snippet: &str) -> String {
    let mut out = String::with_capacity(block.len() + snippet.len() + 32);
    for line in block.split_inclusive('\n') {
        if line.trim() == "return-void" {
            out.push_str(snippet);
            out.push('\n');
        }
        out.push_str(line);
    }
    out
}

fn patch_ms4_m(src: String) -> String {
    let specs: &[(&str, &str, &str, &str, &str, &str)] = &[
        ("LIZIZ(IILjava/lang/String;ZZ)Z", "return ", "move-result", "p3", "checkBool", "(Ljava/lang/String;Z)Z"),
        ("LIZJ(ILjava/lang/String;ZZ)Z", "return ", "move-result", "p2", "checkBool", "(Ljava/lang/String;Z)Z"),
        ("LIZLLL(Ljava/lang/String;Z)Z", "return ", "move-result", "p1", "checkBool", "(Ljava/lang/String;Z)Z"),
        ("LJIIJ(IIILjava/lang/String;Z)I", "return ", "move-result", "p4", "checkInt", "(Ljava/lang/String;I)I"),
        ("LJIIJJI(IILjava/lang/String;Z)I", "return ", "move-result", "p3", "checkInt", "(Ljava/lang/String;I)I"),
        ("LJIILL(IILjava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;", "return-object ", "move-result-object", "p3", "checkString", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"),
        ("LJIILLIIL(ILjava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;", "return-object ", "move-result-object", "p2", "checkString", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"),
    ];
    let mut cur = src;
    for (sig, rop, mop, kr, hm, hsig) in specs {
        cur = patch_method_body(&cur, sig, |b| wrap_returns_with_key(b, rop, mop, Some(kr), FLAGS_HOOK, hm, hsig));
    }
    cur
}

fn patch_recalled_djg(src: String) -> String {
    let mut cur = patch_method_body(&src, "isRecalled()Z", |b| {
        wrap_returns_with_key(b, "return ", "move-result", Some("p0"), RECALLED_HOOK, "onIsRecalled", "(Ljava/lang/Object;Z)Z")
    });
    cur = patch_method_body(&cur, "isDeleted()Z", |b| {
        wrap_returns_with_key(b, "return ", "move-result", Some("p0"), RECALLED_HOOK, "onIsDeleted", "(Ljava/lang/Object;Z)Z")
    });
    cur = patch_method_body(&cur, "getMessageStatus()LX/0H3k;", |b| {
        wrap_returns_with_cast(b, "return-object ", "move-result-object", Some("p0"), RECALLED_HOOK, "onGetMessageStatus", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", Some("LX/0H3k;"))
    });
    cur = patch_method_body(&cur, "getContent()Ljava/lang/String;", |b| {
        wrap_returns_with_key(b, "return-object ", "move-result-object", Some("p0"), RECALLED_HOOK, "onGetContent", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/String;")
    });
    cur = patch_method_body(&cur, "getContentPB()Lokio/ByteString;", |b| {
        wrap_returns_with_cast(b, "return-object ", "move-result-object", Some("p0"), RECALLED_HOOK, "onGetContentPB", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", Some("Lokio/ByteString;"))
    });
    cur = patch_method_body(&cur, "getMsgType()I", |b| {
        wrap_returns_with_key(b, "return ", "move-result", Some("p0"), RECALLED_HOOK, "onGetMsgType", "(Ljava/lang/Object;I)I")
    });
    let set_content_snip = format!("    invoke-static {{p0, p1}}, {RECALLED_HOOK}->onBeforeSetContent(Ljava/lang/Object;Ljava/lang/String;)V");
    let set_pb_snip = format!("    invoke-static {{p0, p1}}, {RECALLED_HOOK}->onBeforeSetContentPB(Ljava/lang/Object;Ljava/lang/Object;)V");
    let add_ext_snip = format!("    invoke-static {{p0, p1, p2}}, {RECALLED_HOOK}->onAddExt(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;)V");
    let set_status_snip = format!("    invoke-static {{p0, p1}}, {RECALLED_HOOK}->onSetMessageStatus(Ljava/lang/Object;Ljava/lang/Object;)V");
    cur = patch_method_body(&cur, "setContent(Ljava/lang/String;)V", |b| inject_after_registers(b, None, &set_content_snip));
    cur = patch_method_body(&cur, "setContentPB(Lokio/ByteString;)V", |b| inject_after_registers(b, None, &set_pb_snip));
    cur = patch_method_body(&cur, "addExt(Ljava/lang/String;Ljava/lang/String;)V", |b| inject_after_registers(b, None, &add_ext_snip));
    cur = patch_method_body(&cur, "setMessageStatus(LX/0H3k;)V", |b| inject_after_registers(b, None, &set_status_snip));
    cur
}

fn patch_offline_enum(mut src: String) -> String {
    if src.contains("DOWNLOAD_1000_VIDEOS") {
        return src;
    }
    let enum_marker = ".field public static final enum DOWNLOAD_200_VIDEOS:LX/1MfA;";
    if let Some(idx) = src.find(enum_marker) {
        let insert_at = idx + enum_marker.len();
        src.insert_str(
            insert_at,
            "\n\n.field public static final enum DOWNLOAD_1000_VIDEOS:LX/1MfA;",
        );
    }
    src = src.replace("const/16 v0, 0x8", "const/16 v0, 0x9");
    let arr_sput = "sput-object v1, LX/1MfA;->LLJJIJIL:[LX/1MfA;";
    if let Some(idx) = src.find(arr_sput) {
        let add_entry = "    new-instance v2, LX/1MfA;\n    const-string v3, \"DOWNLOAD_1000_VIDEOS\"\n    const/16 v4, 0x8\n    const/16 v5, 0x3e8\n    const/16 v6, 0x1f4\n    const/16 v7, 0xd02\n    invoke-direct/range {v2 .. v7}, LX/1MfA;-><init>(Ljava/lang/String;IIII)V\n    sput-object v2, LX/1MfA;->DOWNLOAD_1000_VIDEOS:LX/1MfA;\n    const/16 v3, 0x8\n    aput-object v2, v1, v3\n\n    ";
        src.insert_str(idx, add_entry);
    }
    src
}

fn patch_specific_smali(fpath: &Path, mut new_src: String, ga_re: &Regex, set_ext_re: &Regex, const_accent_re: &Regex, call_sites: &AtomicUsize, ga_hits: &AtomicUsize) -> String {
    let fname = fpath.file_name().and_then(|s| s.to_str()).unwrap_or("");
    let fpath_str = fpath.to_string_lossy();

    if fname == "GoogleAuth.smali" && new_src.contains(GOOGLE_AUTH) {
        let replaced = ga_re.replace_all(
            &new_src,
            "${1}    .registers 1\n    const/4 v0, 0x0\n    return v0${3}",
        );
        if replaced.as_ref() != new_src {
            new_src = replaced.into_owned();
            ga_hits.fetch_add(1, Ordering::Relaxed);
        }
    }

    if fpath_str.ends_with("/ms4/m.smali") {
        new_src = patch_ms4_m(new_src);
        call_sites.fetch_add(7, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/094h.smali") {
        new_src = patch_method_body(&new_src, "LJFF()Ljava/util/List;", |b| {
            wrap_returns_with_key(b, "return-object ", "move-result-object", None, OFFLINE_HOOK, "filterTierList", "(Ljava/util/List;)Ljava/util/List;")
        });
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/1MfA.smali") {
        new_src = patch_offline_enum(new_src);
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0DJg.smali") {
        new_src = patch_recalled_djg(new_src);
        call_sites.fetch_add(10, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0ouo.smali") && new_src.contains("setExt(Ljava/util/Map;)V") {
        let replaced = set_ext_re.replace_all(
            &new_src,
            format!("${{1}}invoke-static {{$2, $3}}, {RECALLED_HOOK}->onRecallExt(Ljava/lang/Object;Ljava/lang/Object;)V\n\n$0"),
        );
        if replaced.as_ref() != new_src {
            new_src = replaced.into_owned();
            call_sites.fetch_add(1, Ordering::Relaxed);
        }
    } else if fpath_str.ends_with("/X/0p1I.smali") {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideTyping()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_typing\n    return-void\n    :cond_airtok_typing"
        );
        new_src = patch_method_body(&new_src, "onSuccess(Ljava/lang/Object;)V", |b| inject_after_registers(b, None, &snip));
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "IMActiveStatusImpl.smali" {
        let s2 = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideOnline()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_online_b\n    return-void\n    :cond_airtok_online_b"
        );
        new_src = patch_method_body(&new_src, "LJIILIIL(LX/0H2i;)V", |b| inject_after_registers(b, Some(3), &s2));
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "ActivityStatusContainer.smali" {
        let s_void = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideOnline()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_as_void\n    return-void\n    :cond_airtok_as_void"
        );
        new_src = patch_method_body(&new_src, "LJI(Ljava/lang/String;)V", |b| inject_after_registers(b, None, &s_void));
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0GlZ.smali") {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideOnline()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_glz\n    const/4 v0, 0x1\n    return v0\n    :cond_airtok_glz"
        );
        new_src = patch_method_body(&new_src, "LIZ(Ljava/lang/String;Ljava/lang/String;)Z", |b| inject_after_registers(b, None, &snip));
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0JD0.smali") {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideOnline()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_jd0\n    const/16 p4, 0x0\n    :cond_airtok_jd0"
        );
        new_src = patch_method_body(&new_src, "LIZ(Ljava/util/List;LX/03CM;ZZ)Ljava/lang/Object;", |b| inject_after_registers(b, None, &snip));
        new_src = patch_method_body(&new_src, "LIZIZ(Ljava/util/List;LX/03CM;ZZ)Ljava/lang/Object;", |b| inject_after_registers(b, None, &snip));
        call_sites.fetch_add(2, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0H2g.smali") {
        let snip1 = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideOnline()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_h2ga\n    new-instance v0, LX/0IAw;\n    new-instance v1, Ljava/util/ArrayList;\n    invoke-direct {{v1}}, Ljava/util/ArrayList;-><init>()V\n    invoke-direct {{v0, v1}}, LX/0IAw;-><init>(Ljava/util/List;)V\n    return-object v0\n    :cond_airtok_h2ga"
        );
        let snip2 = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideOnline()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_h2g\n    new-instance v0, Ljava/util/ArrayList;\n    invoke-direct {{v0}}, Ljava/util/ArrayList;-><init>()V\n    return-object v0\n    :cond_airtok_h2g"
        );
        new_src = patch_method_body(&new_src, "LIZ(Ljava/lang/String;Ljava/lang/String;LX/03CM;)Ljava/lang/Object;", |b| inject_after_registers(b, None, &snip1));
        new_src = patch_method_body(&new_src, "LIZIZ(Ljava/lang/String;Ljava/lang/Integer;Ljava/lang/String;LX/03CM;)Ljava/lang/Object;", |b| inject_after_registers(b, None, &snip2));
        call_sites.fetch_add(2, Ordering::Relaxed);
    } else if fpath_str.ends_with("/feed/model/Aweme.smali") {
        new_src = patch_method_body(&new_src, "isPreventDownload()Z", |b| {
            wrap_returns_with_key(b, "return ", "move-result", Some("p0"), DOWNLOAD_HOOK, "isPreventDownload", "(Lcom/ss/android/ugc/aweme/feed/model/Aweme;Z)Z")
        });
        new_src = patch_method_body(&new_src, "getDownloadWithoutWatermark()Z", |b| {
            wrap_returns_with_key(b, "return ", "move-result", Some("p0"), DOWNLOAD_HOOK, "getDownloadWithoutWatermark", "(Lcom/ss/android/ugc/aweme/feed/model/Aweme;Z)Z")
        });
        new_src = patch_method_body(&new_src, "needTTSWatermarkWhenDownload()Z", |b| {
            wrap_returns_with_key(b, "return ", "move-result", Some("p0"), DOWNLOAD_HOOK, "needTTSWatermark", "(Lcom/ss/android/ugc/aweme/feed/model/Aweme;Z)Z")
        });
        call_sites.fetch_add(3, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0NgB.smali") {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideRead()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_ngb_read\n    return-void\n    :cond_airtok_ngb_read"
        );
        new_src = patch_method_body(&new_src, "LJIIJJI(ILcom/bytedance/im/core/proto/MarkConversationReadRequestBody;Ljava/lang/String;I)V", |b| inject_after_registers(b, None, &snip));
        new_src = patch_method_body(&new_src, "LJIILIIL(LX/0BqH;[Lcom/bytedance/im/core/conversation/core/model/Conversation;)V", |b| inject_after_registers(b, None, &snip));
        call_sites.fetch_add(2, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0opZ.smali") {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideRead()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_read_z\n    const/4 v0, 0x0\n    return-object v0\n    :cond_airtok_read_z"
        );
        new_src = patch_method_body(&new_src, "LIZ()Ljava/lang/Object;", |b| inject_after_registers(b, None, &snip));
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0ome.smali") {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideRead()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_read_m\n    sget-object v0, Lkotlin/Unit;->LIZ:Lkotlin/Unit;\n    return-object v0\n    :cond_airtok_read_m"
        );
        new_src = patch_method_body(&new_src, "LIZ(", |b| inject_after_registers(b, None, &snip));
        new_src = patch_method_body(&new_src, "LIZIZ(", |b| inject_after_registers(b, None, &snip));
        call_sites.fetch_add(2, Ordering::Relaxed);
    } else if fpath_str.ends_with("/X/0omG.smali") || fpath_str.ends_with("/X/0omE.smali") {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideRead()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_read_coro\n    sget-object v0, Lkotlin/Unit;->LIZ:Lkotlin/Unit;\n    return-object v0\n    :cond_airtok_read_coro"
        );
        new_src = patch_method_body(&new_src, "invokeSuspend(Ljava/lang/Object;)Ljava/lang/Object;", |b| inject_after_registers(b, None, &snip));
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "StoryApi.smali" {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideStories()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_story\n    invoke-static {{}}, {GHOST_HOOK}->cancelEx()Ljava/lang/Throwable;\n    move-result-object v0\n    invoke-static {{v0}}, LX/074J;->LJIIZILJ(Ljava/lang/Throwable;)LX/1BgA;\n    move-result-object v0\n    return-object v0\n    :cond_airtok_story"
        );
        new_src = patch_method_body(&new_src, "reportStoryViewed(Ljava/lang/String;Ljava/lang/String;)LX/074J;", |b| {
            inject_after_registers(b, None, &snip)
        });
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "ProfileViewerApiService.smali" {
        let snip = format!(
            "    invoke-static {{}}, {GHOST_HOOK}->hideProfiles()Z\n    move-result v0\n    if-eqz v0, :cond_airtok_prof\n    invoke-static {{}}, {GHOST_HOOK}->cancelEx()Ljava/lang/Throwable;\n    move-result-object v0\n    invoke-static {{v0}}, LX/03B3;->LJJJ(Ljava/lang/Throwable;)LX/1BgB;\n    move-result-object v0\n    return-object v0\n    :cond_airtok_prof"
        );
        new_src = patch_method_body(&new_src, "reportView(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)LX/03B3;", |b| {
            inject_after_registers(b, None, &snip)
        });
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "WaterMarkServiceImpl.smali" {
        let img_snip = format!(
            "    move-object/from16 v0, p2\n    move-object/from16 v1, p3\n    invoke-static {{v0, v1}}, {DOWNLOAD_HOOK}->skipImageWatermark(Ljava/lang/String;Ljava/lang/String;)Z\n    move-result v0\n    if-eqz v0, :cond_airtok_wm_img\n    return-void\n    :cond_airtok_wm_img"
        );
        let vid_snip = format!(
            "    invoke-static {{p1}}, {DOWNLOAD_HOOK}->skipVideoWatermark(Ljava/lang/Object;)Z\n    move-result v0\n    if-eqz v0, :cond_airtok_wm_vid\n    return-void\n    :cond_airtok_wm_vid"
        );
        new_src = patch_method_body(&new_src, "addWaterMarkToImage(LX/05Mb;Ljava/lang/String;Ljava/lang/String;ZIZ)V", |b| {
            inject_after_registers(b, None, &img_snip)
        });
        new_src = patch_method_body(&new_src, "waterMark(Lcom/ss/android/ugc/aweme/services/watermark/WaterMarkBuilder;)V", |b| {
            inject_after_registers(b, None, &vid_snip)
        });
        new_src = patch_method_body(&new_src, "watermarkForTikTokNow(Lcom/ss/android/ugc/aweme/services/watermark/WaterMarkBuilder;)V", |b| {
            inject_after_registers(b, None, &vid_snip)
        });
        call_sites.fetch_add(3, Ordering::Relaxed);
    } else if fname == "VideoDescAssem.smali" {
        let snip = format!("    invoke-static {{p0, p2}}, {FEED_HOOK}->onBindPost(Ljava/lang/Object;Ljava/lang/Object;)V");
        new_src = patch_method_body(&new_src, "f4(ILcom/ss/android/ugc/aweme/feed/model/Aweme;)V", |b| {
            inject_after_registers(b, None, &snip)
        });
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "VideoAuthorInfoRelationAssem.smali" {
        let snip1 = format!("    invoke-static/range {{p0 .. p1}}, {FEED_HOOK}->onBindPost(Ljava/lang/Object;Ljava/lang/Object;)V");
        let snip2 = format!("    invoke-static/range {{p0 .. p0}}, {FEED_HOOK}->onBindAuthor(Ljava/lang/Object;)V");
        new_src = patch_method_body(&new_src, "a7(Ljava/lang/Object;)V", |b| inject_after_registers(b, None, &snip1));
        new_src = patch_method_body(&new_src, "zs(Lcom/bytedance/tux/input/TuxTextView;Ljava/lang/CharSequence;)V", |b| {
            inject_after_registers(b, None, &snip2)
        });
        call_sites.fetch_add(2, Ordering::Relaxed);
    } else if fname == "TabChangeManager.smali" {
        let snip = format!("    invoke-static/range {{p1 .. p1}}, {SETTINGS_INJECTOR}->onMainTabTag(Ljava/lang/String;)V");
        new_src = patch_method_body(&new_src, "ea3(Ljava/lang/String;ZIZLandroid/os/Bundle;Ljava/lang/String;)V", |b| {
            inject_after_registers(b, None, &snip)
        });
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "IMSkeletonLayoutReusedUISlotAssem.smali" {
        let snip = format!("    invoke-static/range {{p0 .. p1}}, {RECALLED_HOOK}->onBindSkeletonCell(Ljava/lang/Object;Ljava/lang/Object;)V");
        new_src = patch_method_body(&new_src, "Hr(LX/0OFq;LX/1H4u;)V", |b| {
            inject_before_return_void(b, &snip)
        });
        call_sites.fetch_add(1, Ordering::Relaxed);
    } else if fname == "IMSkeletonLayoutPowerCell.smali" {
        let snip = format!("    invoke-static/range {{p0 .. p1}}, {RECALLED_HOOK}->onBindPowerCell(Ljava/lang/Object;Ljava/lang/Object;)V");
        new_src = patch_method_body(&new_src, "i6(LX/0OFq;)V", |b| {
            inject_before_return_void(b, &snip)
        });
        call_sites.fetch_add(1, Ordering::Relaxed);
    }

    if !fpath_str.contains("/com/fasdeq13/airtok/") && new_src.contains("-0x1d3ab") {
        let replaced = const_accent_re.replace_all(
            &new_src,
            format!("${{1}}invoke-static {{}}, {ACCENT_HOOK}->accent()I\n${{1}}move-result $2"),
        );
        if replaced.as_ref() != new_src {
            new_src = replaced.into_owned();
            call_sites.fetch_add(1, Ordering::Relaxed);
        }
    }

    new_src
}

pub fn patch_apk_dexes(
    apk: &mut ApkZip,
    baksmali_jar: &str,
    smali_jar: &str,
    java_bin: &str,
    min_sdk: u32,
    work_root: &Path,
) -> Result<(usize, usize, usize, usize)> {
    let markers: &[&[u8]] = &[
        TELEPHONY.as_bytes(),
        FEED_ITEM_LIST.as_bytes(),
        AUDIO_TRACK.as_bytes(),
        GOOGLE_AUTH.as_bytes(),
        MUSIC.as_bytes(),
        VIDEO.as_bytes(),
        AWEME.as_bytes(),
        SETTINGS_MANAGER.as_bytes(),
        NOTIFY_MANAGER.as_bytes(),
        b"Lms4/m;",
        b"LX/0DJg;",
        b"s:is_recalled",
        b"MarkConversationReadRequestBody",
        b"LX/0NgB;",
        b"SendInputStatusRequestBody",
        b"IMActiveStatusImpl",
        b"ActivityStatusContainer;",
        b"LX/0GlZ;",
        b"LX/0JD0;",
        b"LX/0H2g;",
        b"IStoryApi",
        b"IProfileViewerApi",
        b"WaterMarkServiceImpl;",
        b"DOWNLOAD_480_VIDEOS",
        b"TabChangeManager;",
        b"IMSkeletonLayoutReusedUISlotAssem;",
        &[0x55, 0x2c, 0xfe, 0xff],
    ];

    let dex_names: Vec<String> = apk
        .names()
        .into_iter()
        .filter(|n| n.starts_with("classes") && n.ends_with(".dex"))
        .collect();
    let scanned = dex_names.len();

    let candidates: Vec<(String, Vec<u8>)> = dex_names
        .into_iter()
        .filter_map(|name| {
            let raw = apk.read(&name).ok()?;
            if markers.iter().any(|m| memmem::find(&raw, m).is_some()) {
                Some((name, raw))
            } else {
                None
            }
        })
        .collect();

    let rules = build_rules();
    let invoke_re = Regex::new(r"^(\s*)invoke-virtual(/range)?\s+(\{[^}]+\}),\s*(\S+)\s*$")?;
    let ga_re = Regex::new(r"(?s)(\.method\s+[^\n]*\bisAvailable\(\)Z\n)(.*?)(\n\.end method)")?;
    let set_ext_re = Regex::new(r"(?m)^(\s*)invoke-virtual\s+\{([^,]+),\s*([^}]+)\},\s*LX/0DJg;->setExt\(Ljava/util/Map;\)V\s*$")?;
    let const_accent_re = Regex::new(r"(?m)^(\s*)const\s+(v\d+|p\d+),\s*-0x1d3ab\s*$")?;

    let call_sites = AtomicUsize::new(0);
    let ga_hits = AtomicUsize::new(0);

    let work_dir = work_root.join(".tmp_dex");
    let _ = fs::remove_dir_all(&work_dir);
    fs::create_dir_all(&work_dir)?;

    let pool = rayon::ThreadPoolBuilder::new().num_threads(4).build()?;
    let patched_dexes: Vec<(String, Vec<u8>)> = pool.install(|| {
        candidates
            .into_par_iter()
            .filter_map(|(dex_name, raw)| {
                let tmp = tempfile::tempdir_in(&work_dir).ok()?;
                let dex_path = tmp.path().join(&dex_name);
                let smali_dir = tmp.path().join("smali");
                fs::write(&dex_path, &raw).ok()?;

                let st = Command::new(java_bin)
                    .args(["-Xmx2g", "-jar", baksmali_jar, "d", "--debug-info", "false"])
                    .arg(&dex_path)
                    .args(["-o"])
                    .arg(&smali_dir)
                    .status()
                    .ok()?;
                if !st.success() {
                    eprintln!("smali FAILED on {dex_name}");
                    return None;
                }

                let mut smali_files = Vec::new();
                fn walk_smali(d: &Path, out: &mut Vec<PathBuf>) {
                    if let Ok(rd) = fs::read_dir(d) {
                        for e in rd.flatten() {
                            let p = e.path();
                            if p.is_dir() {
                                walk_smali(&p, out);
                            } else if p.extension().and_then(|x| x.to_str()) == Some("smali") {
                                out.push(p);
                            }
                        }
                    }
                }
                walk_smali(&smali_dir, &mut smali_files);

                let mut dex_modified = false;
                for fpath in smali_files {
                    let Ok(src) = fs::read_to_string(&fpath) else { continue };
                    let mut new_src = patch_specific_smali(
                        &fpath,
                        src.clone(),
                        &ga_re,
                        &set_ext_re,
                        &const_accent_re,
                        &call_sites,
                        &ga_hits,
                    );

                    if new_src.contains("invoke-virtual") {
                        let mut out_buf = String::with_capacity(new_src.len());
                        let mut lines_changed = false;
                        for line in new_src.split_inclusive('\n') {
                            let trimmed = line.trim_end_matches(['\r', '\n']);
                            if trimmed.contains("invoke-virtual") {
                                if let Some(caps) = invoke_re.captures(trimmed) {
                                    let target = &caps[4];
                                    if let Some(rule) = rules.iter().find(|r| r.needle == target) {
                                        let indent = &caps[1];
                                        let rng = caps.get(2).map(|m| m.as_str()).unwrap_or("");
                                        let regs = &caps[3];
                                        let nl = if line.ends_with('\n') { "\n" } else { "" };
                                        out_buf.push_str(&format!(
                                            "{indent}invoke-static{rng} {regs}, {}->{}{}{nl}",
                                            rule.target_owner, rule.target_method, rule.target_sig
                                        ));
                                        call_sites.fetch_add(1, Ordering::Relaxed);
                                        lines_changed = true;
                                        continue;
                                    }
                                }
                            }
                            out_buf.push_str(line);
                        }
                        if lines_changed {
                            new_src = out_buf;
                        }
                    }

                    if new_src != src {
                        let _ = fs::write(&fpath, new_src);
                        dex_modified = true;
                    }
                }

                if !dex_modified {
                    return None;
                }

                let out_dex = tmp.path().join("out.dex");
                let st = Command::new(java_bin)
                    .args(["-Xmx4g", "-jar", smali_jar, "a", "-a", &min_sdk.to_string()])
                    .arg(&smali_dir)
                    .args(["-o"])
                    .arg(&out_dex)
                    .status()
                    .ok()?;
                if !st.success() {
                    eprintln!("smali FAILED on {dex_name}");
                    return None;
                }
                fs::read(&out_dex).ok().map(|b| (dex_name, b))
            })
            .collect()
    });
    let _ = fs::remove_dir_all(&work_dir);

    let patched_count = patched_dexes.len();
    for (name, bytes) in patched_dexes {
        apk.replace(&name, bytes, None);
    }

    Ok((
        scanned,
        patched_count,
        call_sites.load(Ordering::Relaxed),
        ga_hits.load(Ordering::Relaxed),
    ))
}
