use crate::apk_zip::ApkZip;
use anyhow::Result;
use image::GenericImageView;
use regex::{Captures, Regex};
use std::io::Cursor;

pub fn recolor_arsc(apk: &mut ApkZip, target_rgb: u32) -> Result<usize> {
    let mut arsc = apk.read("resources.arsc")?;
    let r = ((target_rgb >> 16) & 0xFF) as u8;
    let g = ((target_rgb >> 8) & 0xFF) as u8;
    let b = (target_rgb & 0xFF) as u8;
    let repl = [b, g, r, 0xFF];

    let mut count = 0usize;
    let mut i = 0usize;
    while i + 8 <= arsc.len() {
        if arsc[i] == 0x08
            && arsc[i + 1] == 0x00
            && arsc[i + 2] == 0x00
            && (arsc[i + 3] == 0x1C || arsc[i + 3] == 0x1D)
            && arsc[i + 4] == 0x55
            && arsc[i + 5] == 0x2C
            && arsc[i + 6] == 0xFE
            && arsc[i + 7] == 0xFF
        {
            arsc[i + 4..i + 8].copy_from_slice(&repl);
            count += 1;
            i += 8;
        } else {
            i += 1;
        }
    }
    if count > 0 {
        apk.replace("resources.arsc", arsc, Some(false));
    }
    count += recolor_like_assets(apk, target_rgb)?;
    Ok(count)
}

fn recolor_like_assets(apk: &mut ApkZip, target_rgb: u32) -> Result<usize> {
    let tr = ((target_rgb >> 16) & 0xFF) as f64 / 255.0;
    let tg = ((target_rgb >> 8) & 0xFF) as f64 / 255.0;
    let tb = (target_rgb & 0xFF) as f64 / 255.0;
    let mut changed = 0usize;

    let color_re = Regex::new(
        r"\[(\s*\d+(?:\.\d+)?\s*),(\s*\d+(?:\.\d+)?\s*),(\s*\d+(?:\.\d+)?\s*)(?:,(\s*\d+(?:\.\d+)?\s*))?\]"
    )?;
    let lottie_names: Vec<String> = apk
        .names()
        .into_iter()
        .filter(|n| n.starts_with("assets/") && n.ends_with(".json") && n.contains("like") && !n.contains("dislike"))
        .collect();

    for name in lottie_names {
        let Ok(raw) = apk.read(&name) else { continue };
        let Ok(text) = std::str::from_utf8(&raw) else { continue };
        let mut modified = false;
        let replaced = color_re.replace_all(text, |caps: &Captures| {
            let r: f64 = caps[1].trim().parse().unwrap_or(-1.0);
            let g: f64 = caps[2].trim().parse().unwrap_or(-1.0);
            let b: f64 = caps[3].trim().parse().unwrap_or(-1.0);
            if r >= 0.75 && r <= 1.0 && g >= 0.05 && g <= 0.45 && b >= 0.15 && b <= 0.60 && (r - g) > 0.35 {
                modified = true;
                let lum = (r * 0.299 + g * 0.587 + b * 0.114).max(0.45);
                let nr = (tr * (0.75 + 0.25 * lum)).min(1.0);
                let ng = (tg * (0.75 + 0.25 * lum)).min(1.0);
                let nb = (tb * (0.75 + 0.25 * lum)).min(1.0);
                if let Some(a) = caps.get(4) {
                    format!("[{nr:.4},{ng:.4},{nb:.4},{}]", a.as_str().trim())
                } else {
                    format!("[{nr:.4},{ng:.4},{nb:.4}]")
                }
            } else {
                caps[0].to_string()
            }
        });
        if modified {
            apk.replace(&name, replaced.into_owned().into_bytes(), Some(true));
            changed += 1;
        }
    }

    let png_targets = [
        "assets/images/ic_home_like_after.png",
        "assets/images/ic_like_fill_1_new.png",
        "assets/images/ic_like_fill_2_new.png",
        "assets/images/icon_like_shadow_alt.png",
    ];
    for name in png_targets {
        let Ok(raw) = apk.read(name) else { continue };
        let Ok(img) = image::load_from_memory(&raw) else { continue };
        let (w, h) = img.dimensions();
        let mut rgba = img.to_rgba8();
        let mut touched = false;
        for px in rgba.pixels_mut() {
            let [pr, pg, _pb, pa] = px.0;
            if pa > 10 && pr > 150 && (pr as i32 - pg as i32) > 45 {
                let scale = pr as f64 / 254.0;
                px.0 = [
                    (tr * 255.0 * scale).min(255.0) as u8,
                    (tg * 255.0 * scale).min(255.0) as u8,
                    (tb * 255.0 * scale).min(255.0) as u8,
                    pa,
                ];
                touched = true;
            }
        }
        if touched && w > 0 && h > 0 {
            let mut buf = Vec::new();
            let mut cur = Cursor::new(&mut buf);
            if image::DynamicImage::ImageRgba8(rgba).write_to(&mut cur, image::ImageFormat::Png).is_ok() {
                apk.replace(name, buf, Some(false));
                changed += 1;
            }
        }
    }
    Ok(changed)
}
