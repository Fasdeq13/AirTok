use anyhow::{Context, Result};
use crc32fast::Hasher;
use flate2::write::DeflateEncoder;
use flate2::Compression;
use std::collections::{HashMap, HashSet};
use std::fs::File;
use std::io::{BufReader, BufWriter, Read, Seek, SeekFrom, Write};
use std::path::Path;
use zip::CompressionMethod;

#[derive(Clone)]
struct RawEntryMeta {
    name: String,
    compression: u16,
    crc: u32,
    comp_size: u64,
    uncomp_size: u64,
    data_start: u64,
    dos_time: u16,
    dos_date: u16,
    ext_attr: u32,
}

#[derive(Clone)]
struct OverrideEntry {
    data: Vec<u8>,
    deflate: bool,
}

pub struct ApkZip {
    src_path: String,
    order: Vec<String>,
    entries: HashMap<String, RawEntryMeta>,
    overrides: HashMap<String, OverrideEntry>,
    removed: HashSet<String>,
}

impl ApkZip {
    pub fn open(path: &str) -> Result<Self> {
        let file = File::open(path).with_context(|| format!("Failed to open APK: {path}"))?;
        let mut reader = BufReader::new(file);
        let mut za = zip::ZipArchive::new(&mut reader)?;

        let mut order = Vec::with_capacity(za.len());
        let mut entries = HashMap::with_capacity(za.len());

        for i in 0..za.len() {
            let zf = za.by_index_raw(i)?;
            let name = zf.name().to_string();
            let compression = match zf.compression() {
                CompressionMethod::Stored => 0,
                CompressionMethod::Deflated => 8,
                _ => 8,
            };
            let lm = zf.last_modified();
            let (dos_time, dos_date) = match lm {
                Some(dt) => {
                    let t = ((dt.hour() as u16) << 11)
                        | ((dt.minute() as u16) << 5)
                        | ((dt.second() as u16) / 2);
                    let y = dt.year().max(1980) as u16 - 1980;
                    let d = (y << 9) | ((dt.month() as u16) << 5) | (dt.day() as u16);
                    (t, d)
                }
                None => (0, (1 << 5) | 1),
            };
            let meta = RawEntryMeta {
                name: name.clone(),
                compression,
                crc: zf.crc32(),
                comp_size: zf.compressed_size(),
                uncomp_size: zf.size(),
                data_start: zf.data_start(),
                dos_time,
                dos_date,
                ext_attr: zf.unix_mode().map(|m| m << 16).unwrap_or(0),
            };
            order.push(name.clone());
            entries.insert(name, meta);
        }

        Ok(Self {
            src_path: path.to_string(),
            order,
            entries,
            overrides: HashMap::new(),
            removed: HashSet::new(),
        })
    }

    pub fn names(&self) -> Vec<String> {
        let mut out: Vec<String> = self
            .order
            .iter()
            .filter(|n| !self.removed.contains(*n))
            .cloned()
            .collect();
        let mut extra: Vec<String> = self
            .overrides
            .keys()
            .filter(|n| !self.entries.contains_key(*n) && !self.removed.contains(*n))
            .cloned()
            .collect();
        extra.sort();
        out.extend(extra);
        out
    }

    pub fn has(&self, name: &str) -> bool {
        !self.removed.contains(name)
            && (self.overrides.contains_key(name) || self.entries.contains_key(name))
    }

    pub fn read(&self, name: &str) -> Result<Vec<u8>> {
        anyhow::ensure!(!self.removed.contains(name), "Entry removed: {name}");
        if let Some(ov) = self.overrides.get(name) {
            return Ok(ov.data.clone());
        }
        let file = File::open(&self.src_path)?;
        let mut za = zip::ZipArchive::new(BufReader::new(file))?;
        let mut zf = za.by_name(name)?;
        let mut buf = Vec::with_capacity(zf.size() as usize);
        zf.read_to_end(&mut buf)?;
        Ok(buf)
    }

    pub fn replace(&mut self, name: &str, data: Vec<u8>, deflate: Option<bool>) {
        self.removed.remove(name);
        let use_deflate = deflate.unwrap_or_else(|| {
            if name == "resources.arsc" {
                false
            } else {
                self.entries
                    .get(name)
                    .map(|m| m.compression != 0)
                    .unwrap_or(true)
            }
        });
        self.overrides.insert(
            name.to_string(),
            OverrideEntry {
                data,
                deflate: use_deflate,
            },
        );
    }

    pub fn add(&mut self, name: &str, data: Vec<u8>, deflate: bool) {
        self.replace(name, data, Some(deflate));
    }

    pub fn remove(&mut self, name: &str) {
        self.overrides.remove(name);
        if self.entries.contains_key(name) {
            self.removed.insert(name.to_string());
        }
    }

    pub fn drop_signature_and_profiles(&mut self) -> usize {
        let to_drop: Vec<String> = self
            .names()
            .into_iter()
            .filter(|n| {
                n.starts_with("META-INF/")
                    || n == "assets/dexopt/baseline.prof"
                    || n == "assets/dexopt/baseline.profm"
            })
            .collect();
        let count = to_drop.len();
        for n in to_drop {
            self.remove(&n);
        }
        count
    }

    pub fn write(&self, out_path: &str) -> Result<()> {
        if let Some(parent) = Path::new(out_path).parent() {
            std::fs::create_dir_all(parent)?;
        }
        let mut src_file = BufReader::new(File::open(&self.src_path)?);
        let mut out_fp = BufWriter::with_capacity(1024 * 1024, File::create(out_path)?);
        let mut offset: u64 = 0;
        let mut cd_records: Vec<Vec<u8>> = Vec::with_capacity(self.order.len() + self.overrides.len());

        for name in self.names() {
            let fname = name.as_bytes();
            let (ctype, crc, comp_size, uncomp_size, dos_time, dos_date, ext_attr, payload) =
                if let Some(ov) = self.overrides.get(&name) {
                    let mut h = Hasher::new();
                    h.update(&ov.data);
                    let crc = h.finalize();
                    let uncomp = ov.data.len() as u32;
                    let (ctype, payload) = if ov.deflate && name != "resources.arsc" {
                        let mut enc = DeflateEncoder::new(Vec::new(), Compression::default());
                        enc.write_all(&ov.data)?;
                        (8u16, enc.finish()?)
                    } else {
                        (0u16, ov.data.clone())
                    };
                    let comp = payload.len() as u32;
                    (ctype, crc, comp, uncomp, 0u16, (1 << 5) | 1, 0u32, payload)
                } else {
                    let meta = &self.entries[&name];
                    src_file.seek(SeekFrom::Start(meta.data_start))?;
                    let mut payload = vec![0u8; meta.comp_size as usize];
                    src_file.read_exact(&mut payload)?;
                    (
                        meta.compression,
                        meta.crc,
                        meta.comp_size as u32,
                        meta.uncomp_size as u32,
                        meta.dos_time,
                        meta.dos_date,
                        meta.ext_attr,
                        payload,
                    )
                };

            let mut extra_len: u16 = 0;
            if ctype == 0 {
                let align: u64 = if name.ends_with(".so") {
                    4096
                } else if name == "resources.arsc" {
                    4
                } else {
                    0
                };
                if align > 0 {
                    let data_start = offset + 30 + fname.len() as u64;
                    let pad = (align - (data_start % align)) % align;
                    extra_len = pad as u16;
                }
            }

            let flags: u16 = 1 << 11;
            let mut lh = [0u8; 30];
            lh[0..4].copy_from_slice(&0x04034B50u32.to_le_bytes());
            lh[4..6].copy_from_slice(&20u16.to_le_bytes());
            lh[6..8].copy_from_slice(&flags.to_le_bytes());
            lh[8..10].copy_from_slice(&ctype.to_le_bytes());
            lh[10..12].copy_from_slice(&dos_time.to_le_bytes());
            lh[12..14].copy_from_slice(&dos_date.to_le_bytes());
            lh[14..18].copy_from_slice(&crc.to_le_bytes());
            lh[18..22].copy_from_slice(&comp_size.to_le_bytes());
            lh[22..26].copy_from_slice(&uncomp_size.to_le_bytes());
            lh[26..28].copy_from_slice(&(fname.len() as u16).to_le_bytes());
            lh[28..30].copy_from_slice(&extra_len.to_le_bytes());

            out_fp.write_all(&lh)?;
            out_fp.write_all(fname)?;
            if extra_len > 0 {
                out_fp.write_all(&vec![0u8; extra_len as usize])?;
            }
            out_fp.write_all(&payload)?;

            let mut cd = Vec::with_capacity(46 + fname.len());
            cd.extend_from_slice(&0x02014B50u32.to_le_bytes());
            cd.extend_from_slice(&20u16.to_le_bytes());
            cd.extend_from_slice(&20u16.to_le_bytes());
            cd.extend_from_slice(&flags.to_le_bytes());
            cd.extend_from_slice(&ctype.to_le_bytes());
            cd.extend_from_slice(&dos_time.to_le_bytes());
            cd.extend_from_slice(&dos_date.to_le_bytes());
            cd.extend_from_slice(&crc.to_le_bytes());
            cd.extend_from_slice(&comp_size.to_le_bytes());
            cd.extend_from_slice(&uncomp_size.to_le_bytes());
            cd.extend_from_slice(&(fname.len() as u16).to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&ext_attr.to_le_bytes());
            cd.extend_from_slice(&(offset as u32).to_le_bytes());
            cd.extend_from_slice(fname);
            cd_records.push(cd);

            offset += 30 + fname.len() as u64 + extra_len as u64 + payload.len() as u64;
        }

        let cd_offset = offset as u32;
        let mut cd_size: u32 = 0;
        for rec in &cd_records {
            out_fp.write_all(rec)?;
            cd_size += rec.len() as u32;
        }

        let count = cd_records.len() as u16;
        let mut eocd = [0u8; 22];
        eocd[0..4].copy_from_slice(&0x06054B50u32.to_le_bytes());
        eocd[8..10].copy_from_slice(&count.to_le_bytes());
        eocd[10..12].copy_from_slice(&count.to_le_bytes());
        eocd[12..16].copy_from_slice(&cd_size.to_le_bytes());
        eocd[16..20].copy_from_slice(&cd_offset.to_le_bytes());
        out_fp.write_all(&eocd)?;
        out_fp.flush()?;
        Ok(())
    }
}
