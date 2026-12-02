mod apk_zip;
mod arsc_color;
mod axml;
mod dex;
mod icon;
mod manifest;

use anyhow::{ensure, Result};
use clap::Parser;
use std::fs;
use std::path::PathBuf;
use std::process::Command;
use std::time::Instant;

const JDK_BIN: &str = "/Users/fasdeq/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2/bin";
const SDK_ROOT: &str = "/Users/fasdeq/Android/Sdk";

#[derive(Parser)]
#[command(name = "airtok-patcher", about = "Build AirTok APK from clean TikTok APK")]
struct Args {
    #[arg(short, long)]
    input: Option<PathBuf>,
    #[arg(short, long)]
    output: Option<PathBuf>,
}

fn main() -> Result<()> {
    let t0 = Instant::now();
    let args = Args::parse();
    let root = PathBuf::from(env!("CARGO_MANIFEST_DIR"))
        .parent()
        .unwrap()
        .to_path_buf();

    let input_apk = args
        .input
        .unwrap_or_else(|| root.join("offtiktok").join("tiktok-48-0-3.apk"));
    let output_apk = args
        .output
        .unwrap_or_else(|| root.join("out").join("AirTok.apk"));

    let cur_path = std::env::var("PATH").unwrap_or_default();
    std::env::set_var("PATH", format!("{JDK_BIN}:{cur_path}"));

    let java_bin = format!("{JDK_BIN}/java");
    let javac_bin = format!("{JDK_BIN}/javac");
    let build_tools = format!("{SDK_ROOT}/build-tools/36.1.0");
    let aapt2_bin = format!("{build_tools}/aapt2");
    let d8_bin = format!("{build_tools}/d8");
    let apksigner_bin = format!("{build_tools}/apksigner");
    let android_jar = format!("{SDK_ROOT}/platforms/android-36/android.jar");
    let baksmali_jar = root.join("tools").join("baksmali.jar");
    let smali_jar = root.join("tools").join("smali.jar");
    let keystore_path = root.join("keystore").join("airtok-release.jks");

    println!("[1/6] Opening {}...", input_apk.file_name().unwrap().to_string_lossy());
    let mut apk = apk_zip::ApkZip::open(input_apk.to_str().unwrap())?;

    println!("[2/6] Patching AndroidManifest.xml (keeping {}=original, label=AirTok)...", "package");
    let mut man_doc = axml::AxmlDocument::parse(&apk.read("AndroidManifest.xml")?)?;
    let (orig_pkg, ver_name, min_sdk) = manifest::patch_manifest(&mut man_doc)?;
    apk.replace("AndroidManifest.xml", man_doc.build(), None);
    println!("      Base: {orig_pkg} v{ver_name} (minSdk={min_sdk})");

    println!("[3/6] Patching launcher icons & accent colours in resources.arsc...");
    let logo_path = root.join("assets").join("logo.png");
    let icon_count = icon::patch_icons(&mut apk, logo_path.to_str().unwrap(), &aapt2_bin, &android_jar)?;
    let arsc_recolored = arsc_color::recolor_arsc(&mut apk, 0xB88BFF)?;
    println!("      Replaced {icon_count} launcher icon entries, recolored {arsc_recolored} #FE2C55 values");

    println!("[4/6] Bundling mod assets (avatar + 125 country flags)...");
    let fasdeq_bytes = fs::read(root.join("assets").join("fasdeq.png"))?;
    apk.add("assets/airtok/fasdeq.png", fasdeq_bytes, true);
    let mut flag_count = 0usize;
    for entry in fs::read_dir(root.join("assets").join("flags"))? {
        let p = entry?.path();
        if p.extension().and_then(|e| e.to_str()) == Some("png") {
            let name = p.file_name().unwrap().to_string_lossy();
            apk.add(&format!("assets/airtok/flags/{name}"), fs::read(&p)?, true);
            flag_count += 1;
        }
    }
    println!("      Added {flag_count} flag PNGs + fasdeq.png");

    println!("[5/6] Compiling AirTok mod DEX & patching TikTok bytecode (parallel)...");
    let mod_dex = dex::compile_mod_dex(
        &root.join("mod").join("src").join("main").join("java"),
        &root.join("plugins"),
        &root.join("mod").join("stubs"),
        &android_jar,
        min_sdk,
        &javac_bin,
        &d8_bin,
    )?;
    let (scanned, patched, call_sites, ga_hits) = dex::patch_apk_dexes(
        &mut apk,
        baksmali_jar.to_str().unwrap(),
        smali_jar.to_str().unwrap(),
        &java_bin,
        min_sdk,
        &root,
    )?;
    let next_dex = dex::next_dex_name(&apk.names());
    let mod_kb = mod_dex.len() / 1024;
    apk.add(&next_dex, mod_dex, true);
    println!("      Patched {patched}/{scanned} DEX files ({call_sites} call sites, GoogleAuth={ga_hits}), added {next_dex} ({mod_kb} KB)");

    println!("[6/6] Writing and signing APK...");
    apk.drop_signature_and_profiles();
    apk.write(output_apk.to_str().unwrap())?;

    let st = Command::new(&apksigner_bin)
        .args(["sign", "--ks"])
        .arg(&keystore_path)
        .args([
            "--ks-key-alias", "airtok",
            "--ks-pass", "pass:airtok13",
            "--key-pass", "pass:airtok13",
            "--v2-signing-enabled", "true",
            "--v3-signing-enabled", "true",
        ])
        .arg(&output_apk)
        .status()?;
    ensure!(st.success(), "apksigner failed");

    let size_mb = fs::metadata(&output_apk)?.len() as f64 / (1024.0 * 1024.0);
    println!("Done in {:.1}s -> {} ({size_mb:.1} MB)", t0.elapsed().as_secs_f64(), output_apk.display());
    Ok(())
}
