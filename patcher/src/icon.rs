use anyhow::Result;
use image::imageops::FilterType;
use image::ImageFormat;
use std::io::{Cursor, Read};
use std::process::Command;

use crate::apk_zip::ApkZip;

const ICON_TARGETS: &[(&str, u32)] = &[
    ("res/ap/a.png", 48),
    ("res/am/b.png", 72),
    ("res/an/b.png", 96),
    ("res/ao/b.png", 144),
    ("res/aq/a.png", 192),
    ("res/am/c.png", 72),
    ("res/an/c.png", 96),
    ("res/ao/c.png", 144),
];

const BG_XML: &str = r##"<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#210847"/>
</shape>
"##;

const FG_XML: &str = r##"<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:translateX="2"
        android:translateY="1"
        android:scaleX="0.74"
        android:scaleY="0.74">
        <path
            android:fillColor="#B88BFF"
            android:pathData="M56,28 L64,28 C64,34 68.5,39 75,39.5 L75,47.5 C69.8,47.3 65.8,45.5 63.5,43.2 L63.5,61 C63.5,70.5 55.8,78 46.2,78 C36.7,78 29,70.5 29,61 C29,51.5 36.7,44 46.2,44 C47.3,44 48.3,44.1 49.3,44.3 L49.3,52.6 C48.3,52.2 47.3,52 46.2,52 C41.2,52 37.2,56 37.2,61 C37.2,66 41.2,70 46.2,70 C51.2,70 55.5,66.2 55.5,61.2 L55.5,28 Z"/>
        <path
            android:fillColor="#FFFFFF"
            android:pathData="M31.5,64 C33.2,61.5 36.5,61.2 38.8,63.2 C40.5,64.7 42.8,65 44.8,63.8 C46.8,62.6 49.5,62.8 51.2,64.5 C52.8,66.1 55.5,65.8 57.2,64.2 C59.2,62.3 62,62.8 63.2,64.8 C61.2,72.4 54.4,78 46.2,78 C38.5,78 32.1,72.1 31.5,64 Z"/>
    </group>
</vector>
"##;

const DUMMY_MANIFEST: &str = r#"<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.fasdeq13.tmp">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="36"/>
    <application android:label="tmp"/>
</manifest>
"#;

pub fn patch_icons(apk: &mut ApkZip, logo_path: &str, aapt2_bin: &str, android_jar: &str) -> Result<usize> {
    let src = image::open(logo_path)?;
    let mut replaced = 0usize;

    for (entry, size) in ICON_TARGETS {
        if apk.has(entry) {
            let resized = src.resize_exact(*size, *size, FilterType::Lanczos3);
            let mut buf = Cursor::new(Vec::new());
            resized.write_to(&mut buf, ImageFormat::Png)?;
            apk.replace(entry, buf.into_inner(), None);
            replaced += 1;
        }
    }

    let tmp = tempfile::tempdir()?;
    let res_dir = tmp.path().join("res").join("drawable");
    std::fs::create_dir_all(&res_dir)?;
    std::fs::write(res_dir.join("ap9.xml"), BG_XML)?;
    std::fs::write(res_dir.join("ap_.xml"), FG_XML)?;
    let man_path = tmp.path().join("AndroidManifest.xml");
    std::fs::write(&man_path, DUMMY_MANIFEST)?;

    let compiled_zip = tmp.path().join("compiled.zip");
    let status = Command::new(aapt2_bin)
        .args(["compile", "--dir"])
        .arg(tmp.path().join("res"))
        .args(["-o"])
        .arg(&compiled_zip)
        .status()?;
    anyhow::ensure!(status.success(), "aapt2 compile failed");

    let linked_apk = tmp.path().join("linked.apk");
    let status = Command::new(aapt2_bin)
        .args(["link", "-o"])
        .arg(&linked_apk)
        .args(["-I", android_jar, "--manifest"])
        .arg(&man_path)
        .arg(&compiled_zip)
        .status()?;
    anyhow::ensure!(status.success(), "aapt2 link failed");

    let mut za = zip::ZipArchive::new(std::fs::File::open(&linked_apk)?)?;
    for (src_name, dst_name) in [
        ("res/drawable/ap9.xml", "res/a/ap9.xml"),
        ("res/drawable/ap_.xml", "res/a/ap_.xml"),
    ] {
        let mut zf = za.by_name(src_name)?;
        let mut data = Vec::new();
        zf.read_to_end(&mut data)?;
        if apk.has(dst_name) {
            apk.replace(dst_name, data, None);
            replaced += 1;
        }
    }

    Ok(replaced)
}
