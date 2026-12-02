use anyhow::{bail, Result};
use std::collections::{HashMap, HashSet};

pub const RES_STRING_POOL_TYPE: u16 = 0x0001;
pub const RES_XML_TYPE: u16 = 0x0003;
pub const RES_XML_START_NAMESPACE_TYPE: u16 = 0x0100;
pub const RES_XML_END_NAMESPACE_TYPE: u16 = 0x0101;
pub const RES_XML_START_ELEMENT_TYPE: u16 = 0x0102;
pub const RES_XML_END_ELEMENT_TYPE: u16 = 0x0103;
pub const RES_XML_RESOURCE_MAP_TYPE: u16 = 0x0180;

pub const TYPE_REFERENCE: u8 = 0x01;
pub const TYPE_STRING: u8 = 0x03;
pub const TYPE_INT_DEC: u8 = 0x10;
pub const TYPE_INT_HEX: u8 = 0x11;
pub const TYPE_INT_BOOLEAN: u8 = 0x12;

pub const ANDROID_NS: &str = "http://schemas.android.com/apk/res/android";

pub fn android_attr_id(name: &str) -> Option<u32> {
    match name {
        "theme" => Some(0x01010000),
        "label" => Some(0x01010001),
        "icon" => Some(0x01010002),
        "name" => Some(0x01010003),
        "manageSpaceActivity" => Some(0x01010004),
        "permission" => Some(0x01010006),
        "readPermission" => Some(0x01010007),
        "writePermission" => Some(0x01010008),
        "protectionLevel" => Some(0x01010009),
        "exported" => Some(0x01010010),
        "authorities" => Some(0x01010018),
        "syncable" => Some(0x01010019),
        "initOrder" => Some(0x0101001B),
        "value" => Some(0x01010024),
        "resource" => Some(0x01010025),
        "mimeType" => Some(0x01010026),
        "scheme" => Some(0x01010027),
        "host" => Some(0x01010028),
        "pathPattern" => Some(0x0101002C),
        "targetActivity" => Some(0x01010202),
        "roundIcon" => Some(0x0101052C),
        _ => None,
    }
}

#[derive(Clone, Debug)]
pub struct AxmlAttribute {
    pub ns: Option<String>,
    pub name: String,
    pub raw_value: Option<String>,
    pub value_type: u8,
    pub value_data: u32,
    pub str_value: Option<String>,
    pub res_id: Option<u32>,
}

#[derive(Clone, Debug)]
pub struct AxmlElement {
    pub ns: Option<String>,
    pub name: String,
    pub line: u32,
    pub attributes: Vec<AxmlAttribute>,
    pub children: Vec<AxmlElement>,
    pub ns_decls: Vec<(String, String)>,
}

impl AxmlElement {
    pub fn new(name: &str) -> Self {
        Self {
            ns: None,
            name: name.to_string(),
            line: 0,
            attributes: Vec::new(),
            children: Vec::new(),
            ns_decls: Vec::new(),
        }
    }

    pub fn get_attr(&self, name: &str, ns: Option<&str>) -> Option<&AxmlAttribute> {
        self.attributes
            .iter()
            .find(|a| a.name == name && a.ns.as_deref() == ns)
    }

    pub fn set_str_attr(&mut self, name: &str, value: &str, ns: Option<&str>) {
        let res_id = if ns == Some(ANDROID_NS) {
            android_attr_id(name)
        } else {
            None
        };
        if let Some(a) = self
            .attributes
            .iter_mut()
            .find(|a| a.name == name && a.ns.as_deref() == ns)
        {
            a.value_type = TYPE_STRING;
            a.str_value = Some(value.to_string());
            a.raw_value = Some(value.to_string());
            if res_id.is_some() {
                a.res_id = res_id;
            }
        } else {
            self.attributes.push(AxmlAttribute {
                ns: ns.map(|s| s.to_string()),
                name: name.to_string(),
                raw_value: Some(value.to_string()),
                value_type: TYPE_STRING,
                value_data: 0,
                str_value: Some(value.to_string()),
                res_id,
            });
        }
    }

    pub fn set_bool_attr(&mut self, name: &str, value: bool, ns: Option<&str>) {
        let res_id = if ns == Some(ANDROID_NS) {
            android_attr_id(name)
        } else {
            None
        };
        let data = if value { 0xFFFFFFFF } else { 0 };
        if let Some(a) = self
            .attributes
            .iter_mut()
            .find(|a| a.name == name && a.ns.as_deref() == ns)
        {
            a.value_type = TYPE_INT_BOOLEAN;
            a.value_data = data;
            a.str_value = None;
            a.raw_value = None;
            if res_id.is_some() {
                a.res_id = res_id;
            }
        } else {
            self.attributes.push(AxmlAttribute {
                ns: ns.map(|s| s.to_string()),
                name: name.to_string(),
                raw_value: None,
                value_type: TYPE_INT_BOOLEAN,
                value_data: data,
                str_value: None,
                res_id,
            });
        }
    }

    pub fn set_int_attr(&mut self, name: &str, value: u32, ns: Option<&str>) {
        let res_id = if ns == Some(ANDROID_NS) {
            android_attr_id(name)
        } else {
            None
        };
        if let Some(a) = self
            .attributes
            .iter_mut()
            .find(|a| a.name == name && a.ns.as_deref() == ns)
        {
            a.value_type = TYPE_INT_DEC;
            a.value_data = value;
            a.str_value = None;
            a.raw_value = None;
            if res_id.is_some() {
                a.res_id = res_id;
            }
        } else {
            self.attributes.push(AxmlAttribute {
                ns: ns.map(|s| s.to_string()),
                name: name.to_string(),
                raw_value: None,
                value_type: TYPE_INT_DEC,
                value_data: value,
                str_value: None,
                res_id,
            });
        }
    }

    pub fn set_ref_attr(&mut self, name: &str, res_ref: u32, ns: Option<&str>) {
        let res_id = if ns == Some(ANDROID_NS) {
            android_attr_id(name)
        } else {
            None
        };
        self.attributes.push(AxmlAttribute {
            ns: ns.map(|s| s.to_string()),
            name: name.to_string(),
            raw_value: None,
            value_type: TYPE_REFERENCE,
            value_data: res_ref,
            str_value: None,
            res_id,
        });
    }
}

fn u16_le(b: &[u8], o: usize) -> u16 {
    u16::from_le_bytes([b[o], b[o + 1]])
}
fn u32_le(b: &[u8], o: usize) -> u32 {
    u32::from_le_bytes([b[o], b[o + 1], b[o + 2], b[o + 3]])
}

fn decode_len8(b: &[u8], pos: usize) -> (usize, usize) {
    let v = b[pos] as usize;
    if v & 0x80 != 0 {
        (((v & 0x7F) << 8) | (b[pos + 1] as usize), pos + 2)
    } else {
        (v, pos + 1)
    }
}

fn decode_len16(b: &[u8], pos: usize) -> (usize, usize) {
    let v = u16_le(b, pos) as usize;
    if v & 0x8000 != 0 {
        let lo = u16_le(b, pos + 2) as usize;
        (((v & 0x7FFF) << 16) | lo, pos + 4)
    } else {
        (v, pos + 2)
    }
}

fn encode_len8(val: usize, out: &mut Vec<u8>) {
    if val >= 0x80 {
        out.push((((val >> 8) & 0x7F) | 0x80) as u8);
        out.push((val & 0xFF) as u8);
    } else {
        out.push(val as u8);
    }
}

fn parse_string_pool(chunk: &[u8]) -> Vec<String> {
    let hdr_size = u16_le(chunk, 2) as usize;
    let str_count = u32_le(chunk, 8) as usize;
    let flags = u32_le(chunk, 16);
    let strings_start = u32_le(chunk, 20) as usize;
    let is_utf8 = (flags & (1 << 8)) != 0;

    let mut out = Vec::with_capacity(str_count);
    for i in 0..str_count {
        let off = u32_le(chunk, hdr_size + i * 4) as usize;
        let mut pos = strings_start + off;
        if is_utf8 {
            let (_, p1) = decode_len8(chunk, pos);
            let (blen, p2) = decode_len8(chunk, p1);
            pos = p2;
            let s = String::from_utf8_lossy(&chunk[pos..pos + blen]).into_owned();
            out.push(s);
        } else {
            let (clen, p1) = decode_len16(chunk, pos);
            pos = p1;
            let mut u16s = Vec::with_capacity(clen);
            for j in 0..clen {
                u16s.push(u16_le(chunk, pos + j * 2));
            }
            out.push(String::from_utf16_lossy(&u16s));
        }
    }
    out
}

fn build_string_pool(strings: &[String]) -> Vec<u8> {
    let mut entries = Vec::new();
    let mut offsets = Vec::with_capacity(strings.len());
    for s in strings {
        offsets.push(entries.len() as u32);
        let utf16_len = s.encode_utf16().count();
        let bytes = s.as_bytes();
        encode_len8(utf16_len, &mut entries);
        encode_len8(bytes.len(), &mut entries);
        entries.extend_from_slice(bytes);
        entries.push(0);
    }
    while entries.len() % 4 != 0 {
        entries.push(0);
    }
    let hdr_size: u16 = 28;
    let strings_start: u32 = hdr_size as u32 + (strings.len() as u32) * 4;
    let total_size: u32 = strings_start + entries.len() as u32;

    let mut out = Vec::with_capacity(total_size as usize);
    out.extend_from_slice(&RES_STRING_POOL_TYPE.to_le_bytes());
    out.extend_from_slice(&hdr_size.to_le_bytes());
    out.extend_from_slice(&total_size.to_le_bytes());
    out.extend_from_slice(&(strings.len() as u32).to_le_bytes());
    out.extend_from_slice(&0u32.to_le_bytes());
    out.extend_from_slice(&(1u32 << 8).to_le_bytes());
    out.extend_from_slice(&strings_start.to_le_bytes());
    out.extend_from_slice(&0u32.to_le_bytes());
    for o in offsets {
        out.extend_from_slice(&o.to_le_bytes());
    }
    out.extend_from_slice(&entries);
    out
}

pub struct AxmlDocument {
    pub root: AxmlElement,
    pub attr_res_ids: HashMap<String, u32>,
}

impl AxmlDocument {
    pub fn parse(data: &[u8]) -> Result<Self> {
        let ctype = u16_le(data, 0);
        if ctype != RES_XML_TYPE {
            bail!("Not an AXML file");
        }
        let hdr_size = u16_le(data, 2) as usize;
        let total_size = u32_le(data, 4) as usize;

        let mut pos = hdr_size;
        let mut strings: Vec<String> = Vec::new();
        let mut res_map: Vec<u32> = Vec::new();
        let mut attr_res_ids: HashMap<String, u32> = HashMap::new();
        let mut stack: Vec<AxmlElement> = Vec::new();
        let mut pending_ns: Vec<(String, String)> = Vec::new();
        let mut root: Option<AxmlElement> = None;

        while pos < total_size {
            let sub_type = u16_le(data, pos);
            let sub_hdr = u16_le(data, pos + 2) as usize;
            let sub_size = u32_le(data, pos + 4) as usize;
            let chunk = &data[pos..pos + sub_size];

            match sub_type {
                RES_STRING_POOL_TYPE => {
                    strings = parse_string_pool(chunk);
                }
                RES_XML_RESOURCE_MAP_TYPE => {
                    let count = (sub_size - sub_hdr) / 4;
                    res_map.clear();
                    for i in 0..count {
                        let rid = u32_le(chunk, sub_hdr + i * 4);
                        res_map.push(rid);
                        if let Some(s) = strings.get(i) {
                            attr_res_ids.insert(s.clone(), rid);
                        }
                    }
                }
                RES_XML_START_NAMESPACE_TYPE => {
                    let pref = u32_le(chunk, sub_hdr) as usize;
                    let uri = u32_le(chunk, sub_hdr + 4) as usize;
                    pending_ns.push((
                        strings.get(pref).cloned().unwrap_or_default(),
                        strings.get(uri).cloned().unwrap_or_default(),
                    ));
                }
                RES_XML_START_ELEMENT_TYPE => {
                    let line = u32_le(chunk, 8);
                    let ns_idx = u32_le(chunk, sub_hdr) as usize;
                    let name_idx = u32_le(chunk, sub_hdr + 4) as usize;
                    let attr_start = u16_le(chunk, sub_hdr + 8) as usize;
                    let attr_size = u16_le(chunk, sub_hdr + 10) as usize;
                    let attr_count = u16_le(chunk, sub_hdr + 12) as usize;

                    let mut attrs = Vec::with_capacity(attr_count);
                    let mut ap = sub_hdr + attr_start;
                    for _ in 0..attr_count {
                        let a_ns = u32_le(chunk, ap);
                        let a_name = u32_le(chunk, ap + 4) as usize;
                        let a_raw = u32_le(chunk, ap + 8);
                        let a_type = chunk[ap + 15];
                        let a_data = u32_le(chunk, ap + 16);

                        let name_str = strings.get(a_name).cloned().unwrap_or_default();
                        let ns_str = if a_ns == 0xFFFFFFFF {
                            None
                        } else {
                            strings.get(a_ns as usize).cloned()
                        };
                        let raw_str = if a_raw == 0xFFFFFFFF {
                            None
                        } else {
                            strings.get(a_raw as usize).cloned()
                        };
                        let val_str = if a_type == TYPE_STRING {
                            strings.get(a_data as usize).cloned()
                        } else {
                            None
                        };
                        let rid = res_map.get(a_name).copied();
                        attrs.push(AxmlAttribute {
                            ns: ns_str,
                            name: name_str,
                            raw_value: raw_str,
                            value_type: a_type,
                            value_data: a_data,
                            str_value: val_str,
                            res_id: rid,
                        });
                        ap += attr_size;
                    }

                    let el = AxmlElement {
                        ns: if ns_idx == 0xFFFFFFFF {
                            None
                        } else {
                            strings.get(ns_idx).cloned()
                        },
                        name: strings.get(name_idx).cloned().unwrap_or_default(),
                        line,
                        attributes: attrs,
                        children: Vec::new(),
                        ns_decls: std::mem::take(&mut pending_ns),
                    };
                    stack.push(el);
                }
                RES_XML_END_ELEMENT_TYPE => {
                    if let Some(el) = stack.pop() {
                        if let Some(parent) = stack.last_mut() {
                            parent.children.push(el);
                        } else {
                            root = Some(el);
                        }
                    }
                }
                _ => {}
            }
            pos += sub_size;
        }

        let root = root.ok_or_else(|| anyhow::anyhow!("AXML has no root element"))?;
        Ok(Self { root, attr_res_ids })
    }

    pub fn build(&mut self) -> Vec<u8> {
        let mut mapped_names: Vec<String> = Vec::new();
        let mut mapped_set: HashSet<String> = HashSet::new();
        let mut other_strings: Vec<String> = Vec::new();
        let mut other_set: HashSet<String> = HashSet::new();

        fn collect_mapped(
            el: &AxmlElement,
            attr_res_ids: &mut HashMap<String, u32>,
            mapped_names: &mut Vec<String>,
            mapped_set: &mut HashSet<String>,
        ) {
            for attr in &el.attributes {
                let rid = attr.res_id.or_else(|| {
                    if attr.ns.as_deref() == Some(ANDROID_NS) {
                        attr_res_ids
                            .get(&attr.name)
                            .copied()
                            .or_else(|| android_attr_id(&attr.name))
                    } else {
                        None
                    }
                });
                if let Some(id) = rid {
                    if mapped_set.insert(attr.name.clone()) {
                        mapped_names.push(attr.name.clone());
                        attr_res_ids.insert(attr.name.clone(), id);
                    }
                }
            }
            for c in &el.children {
                collect_mapped(c, attr_res_ids, mapped_names, mapped_set);
            }
        }

        fn add_other(
            s: Option<&str>,
            mapped_set: &HashSet<String>,
            other_set: &mut HashSet<String>,
            other_strings: &mut Vec<String>,
        ) {
            if let Some(st) = s {
                if !mapped_set.contains(st) && other_set.insert(st.to_string()) {
                    other_strings.push(st.to_string());
                }
            }
        }

        fn collect_rest(
            el: &AxmlElement,
            mapped_set: &HashSet<String>,
            other_set: &mut HashSet<String>,
            other_strings: &mut Vec<String>,
        ) {
            for (p, u) in &el.ns_decls {
                add_other(Some(p), mapped_set, other_set, other_strings);
                add_other(Some(u), mapped_set, other_set, other_strings);
            }
            add_other(el.ns.as_deref(), mapped_set, other_set, other_strings);
            add_other(Some(&el.name), mapped_set, other_set, other_strings);
            for a in &el.attributes {
                add_other(a.ns.as_deref(), mapped_set, other_set, other_strings);
                add_other(Some(&a.name), mapped_set, other_set, other_strings);
                add_other(a.raw_value.as_deref(), mapped_set, other_set, other_strings);
                if a.value_type == TYPE_STRING {
                    add_other(a.str_value.as_deref(), mapped_set, other_set, other_strings);
                }
            }
            for c in &el.children {
                collect_rest(c, mapped_set, other_set, other_strings);
            }
        }

        collect_mapped(
            &self.root,
            &mut self.attr_res_ids,
            &mut mapped_names,
            &mut mapped_set,
        );
        collect_rest(
            &self.root,
            &mapped_set,
            &mut other_set,
            &mut other_strings,
        );

        let mut strings = mapped_names.clone();
        strings.extend(other_strings);
        let str_idx: HashMap<String, u32> = strings
            .iter()
            .enumerate()
            .map(|(i, s)| (s.clone(), i as u32))
            .collect();

        let pool_chunk = build_string_pool(&strings);

        let mut res_map_chunk = Vec::with_capacity(8 + mapped_names.len() * 4);
        let rm_size = (8 + mapped_names.len() * 4) as u32;
        res_map_chunk.extend_from_slice(&RES_XML_RESOURCE_MAP_TYPE.to_le_bytes());
        res_map_chunk.extend_from_slice(&8u16.to_le_bytes());
        res_map_chunk.extend_from_slice(&rm_size.to_le_bytes());
        for name in &mapped_names {
            res_map_chunk.extend_from_slice(&self.attr_res_ids[name].to_le_bytes());
        }

        let mut nodes = Vec::new();
        fn emit_elem(el: &AxmlElement, str_idx: &HashMap<String, u32>, nodes: &mut Vec<u8>) {
            let idx_of = |s: Option<&str>| -> u32 {
                s.and_then(|v| str_idx.get(v).copied()).unwrap_or(0xFFFFFFFF)
            };
            for (pref, uri) in &el.ns_decls {
                nodes.extend_from_slice(&RES_XML_START_NAMESPACE_TYPE.to_le_bytes());
                nodes.extend_from_slice(&16u16.to_le_bytes());
                nodes.extend_from_slice(&24u32.to_le_bytes());
                nodes.extend_from_slice(&el.line.to_le_bytes());
                nodes.extend_from_slice(&0xFFFFFFFFu32.to_le_bytes());
                nodes.extend_from_slice(&idx_of(Some(pref)).to_le_bytes());
                nodes.extend_from_slice(&idx_of(Some(uri)).to_le_bytes());
            }

            let start_size = (36 + el.attributes.len() * 20) as u32;
            nodes.extend_from_slice(&RES_XML_START_ELEMENT_TYPE.to_le_bytes());
            nodes.extend_from_slice(&16u16.to_le_bytes());
            nodes.extend_from_slice(&start_size.to_le_bytes());
            nodes.extend_from_slice(&el.line.to_le_bytes());
            nodes.extend_from_slice(&0xFFFFFFFFu32.to_le_bytes());
            nodes.extend_from_slice(&idx_of(el.ns.as_deref()).to_le_bytes());
            nodes.extend_from_slice(&idx_of(Some(&el.name)).to_le_bytes());
            nodes.extend_from_slice(&20u16.to_le_bytes());
            nodes.extend_from_slice(&20u16.to_le_bytes());
            nodes.extend_from_slice(&(el.attributes.len() as u16).to_le_bytes());
            nodes.extend_from_slice(&0u16.to_le_bytes());
            nodes.extend_from_slice(&0u16.to_le_bytes());
            nodes.extend_from_slice(&0u16.to_le_bytes());

            for attr in &el.attributes {
                let data_val = if attr.value_type == TYPE_STRING {
                    idx_of(attr.str_value.as_deref())
                } else {
                    attr.value_data
                };
                let raw_idx = if attr.value_type == TYPE_STRING {
                    idx_of(attr.raw_value.as_deref())
                } else {
                    0xFFFFFFFF
                };
                nodes.extend_from_slice(&idx_of(attr.ns.as_deref()).to_le_bytes());
                nodes.extend_from_slice(&idx_of(Some(&attr.name)).to_le_bytes());
                nodes.extend_from_slice(&raw_idx.to_le_bytes());
                nodes.extend_from_slice(&8u16.to_le_bytes());
                nodes.push(0);
                nodes.push(attr.value_type);
                nodes.extend_from_slice(&data_val.to_le_bytes());
            }

            for c in &el.children {
                emit_elem(c, str_idx, nodes);
            }

            nodes.extend_from_slice(&RES_XML_END_ELEMENT_TYPE.to_le_bytes());
            nodes.extend_from_slice(&16u16.to_le_bytes());
            nodes.extend_from_slice(&24u32.to_le_bytes());
            nodes.extend_from_slice(&el.line.to_le_bytes());
            nodes.extend_from_slice(&0xFFFFFFFFu32.to_le_bytes());
            nodes.extend_from_slice(&idx_of(el.ns.as_deref()).to_le_bytes());
            nodes.extend_from_slice(&idx_of(Some(&el.name)).to_le_bytes());

            for (pref, uri) in el.ns_decls.iter().rev() {
                nodes.extend_from_slice(&RES_XML_END_NAMESPACE_TYPE.to_le_bytes());
                nodes.extend_from_slice(&16u16.to_le_bytes());
                nodes.extend_from_slice(&24u32.to_le_bytes());
                nodes.extend_from_slice(&el.line.to_le_bytes());
                nodes.extend_from_slice(&0xFFFFFFFFu32.to_le_bytes());
                nodes.extend_from_slice(&idx_of(Some(pref)).to_le_bytes());
                nodes.extend_from_slice(&idx_of(Some(uri)).to_le_bytes());
            }
        }

        emit_elem(&self.root, &str_idx, &mut nodes);
        let total = (8 + pool_chunk.len() + res_map_chunk.len() + nodes.len()) as u32;
        let mut out = Vec::with_capacity(total as usize);
        out.extend_from_slice(&RES_XML_TYPE.to_le_bytes());
        out.extend_from_slice(&8u16.to_le_bytes());
        out.extend_from_slice(&total.to_le_bytes());
        out.extend_from_slice(&pool_chunk);
        out.extend_from_slice(&res_map_chunk);
        out.extend_from_slice(&nodes);
        out
    }
}
