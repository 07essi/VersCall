//! O(1) indexed contact lookup & ultra-fast T9/digit search engine living in native Rust heap.
//! Keeps zero `libphonenumber` overhead on every dialpad tap and scales smoothly to 50,000+ contacts.

use crate::phone::{
    clean_dial_input, digits_only, extract_word_t9s, lookup_bucket, match_numbers,
    search_digit_variants, suffix_7_bucket, DEFAULT_COUNTRY_ISO,
};
use std::collections::HashMap;
use std::sync::{OnceLock, RwLock};

#[derive(Debug, Clone)]
pub struct IndexedContact {
    pub digits_only: String,
    pub raw_number: String,
    pub word_t9s: Vec<String>,
    pub name_lower: String,
}

#[derive(Debug, Default)]
pub struct ContactIndex {
    pub contacts: Vec<IndexedContact>,
    exact_buckets: HashMap<String, Vec<usize>>,
    suffix_7_buckets: HashMap<String, Vec<usize>>,
    /// Inverted index keyed by the first T9 digit ('0'..='9') -> contact indices that have a word starting with it.
    t9_first_digit: [Vec<usize>; 10],
    /// Inverted index keyed by digit ('0'..='9') -> contact indices containing that digit in their number.
    digit_presence: [Vec<usize>; 10],
    /// Cached order with `+` numbers prioritized for bare `+` dialer query.
    plus_first_order: Vec<usize>,
}

static GLOBAL_INDEX: OnceLock<RwLock<ContactIndex>> = OnceLock::new();

fn global_index() -> &'static RwLock<ContactIndex> {
    GLOBAL_INDEX.get_or_init(|| RwLock::new(ContactIndex::default()))
}

impl ContactIndex {
    /// Builds the full index from parallel slices of `(name, number)`.
    pub fn build(entries: Vec<(String, String)>) -> Self {
        let count = entries.len();
        let mut idx = ContactIndex {
            contacts: Vec::with_capacity(count),
            exact_buckets: HashMap::with_capacity(count * 2),
            suffix_7_buckets: HashMap::with_capacity(count),
            t9_first_digit: Default::default(),
            digit_presence: Default::default(),
            plus_first_order: Vec::with_capacity(count),
        };
        let mut non_plus = Vec::with_capacity(count);

        for (i, (name, number)) in entries.into_iter().enumerate() {
            let trimmed_num = number.trim_start();
            let starts_with_plus = trimmed_num.starts_with('+');
            let clean = clean_dial_input(&number);
            let digits = digits_only(&clean);
            let bucket = lookup_bucket(&number);
            if !bucket.is_empty() {
                idx.exact_buckets.entry(bucket).or_default().push(i);
            }
            if let Some(s7) = suffix_7_bucket(&digits) {
                idx.suffix_7_buckets.entry(s7).or_default().push(i);
            }

            let word_t9s = extract_word_t9s(&name);
            let mut t9_seen = 0u16;
            for w in &word_t9s {
                if let Some(b) = w.as_bytes().first() {
                    if b.is_ascii_digit() {
                        let d = (b - b'0') as usize;
                        if (t9_seen & (1 << d)) == 0 {
                            t9_seen |= 1 << d;
                            idx.t9_first_digit[d].push(i);
                        }
                    }
                }
            }

            let mut d_seen = 0u16;
            for b in digits.bytes() {
                if b.is_ascii_digit() {
                    let d = (b - b'0') as usize;
                    if (d_seen & (1 << d)) == 0 {
                        d_seen |= 1 << d;
                        idx.digit_presence[d].push(i);
                    }
                }
            }

            if starts_with_plus {
                idx.plus_first_order.push(i);
            } else {
                non_plus.push(i);
            }

            idx.contacts.push(IndexedContact {
                digits_only: digits,
                raw_number: number,
                word_t9s,
                name_lower: name.to_lowercase(),
            });
        }
        idx.plus_first_order.extend(non_plus);
        idx
    }

    /// O(1) bucketed contact resolution — NEVER falls back to an O(N) full scan!
    pub fn resolve_index(&self, number: &str) -> Option<usize> {
        if number.trim().is_empty() || self.contacts.is_empty() {
            return None;
        }
        let bucket = lookup_bucket(number);
        if !bucket.is_empty() {
            if let Some(candidates) = self.exact_buckets.get(&bucket) {
                for &ci in candidates {
                    if match_numbers(number, &self.contacts[ci].raw_number, DEFAULT_COUNTRY_ISO) {
                        return Some(ci);
                    }
                }
            }
        }
        let digits = digits_only(&clean_dial_input(number));
        if digits.len() >= 7 {
            if let Some(s7) = suffix_7_bucket(&digits) {
                if let Some(candidates) = self.suffix_7_buckets.get(&s7) {
                    for &ci in candidates {
                        if match_numbers(number, &self.contacts[ci].raw_number, DEFAULT_COUNTRY_ISO) {
                            return Some(ci);
                        }
                    }
                }
            }
        }
        None
    }

    /// Ultra-fast Dialpad T9 + digit search returning up to `limit` matched contact indices.
    pub fn search_dial(&self, query: &str, limit: usize) -> Vec<usize> {
        if limit == 0 || self.contacts.is_empty() {
            return Vec::new();
        }
        let trimmed = query.trim();
        if trimmed.is_empty() {
            return (0..limit.min(self.contacts.len())).collect();
        }
        let clean_digits: String = trimmed.chars().filter(|c| c.is_ascii_digit()).collect();
        if clean_digits.is_empty() {
            if trimmed == "+" {
                return self.plus_first_order.iter().copied().take(limit).collect();
            }
            return (0..limit.min(self.contacts.len())).collect();
        }

        let variants = search_digit_variants(trimmed, DEFAULT_COUNTRY_ISO);
        let q_variants = if variants.is_empty() {
            vec![clean_digits.clone()]
        } else {
            variants
        };

        // Fast candidate narrowing for instant response on full 10-digit numbers:
        // For length >= 7, check exact/suffix buckets first before any broader scan.
        let mut out = Vec::with_capacity(limit.min(32));
        let mut seen = vec![false; 0]; // Lazy allocated only if needed.

        let first_byte = clean_digits.as_bytes()[0];
        let first_d = if first_byte.is_ascii_digit() {
            (first_byte - b'0') as usize
        } else {
            return Vec::new();
        };

        // Single-pass candidate evaluation over T9 first-digit bucket + digit presence buckets
        // preserves original contact order for short queries while avoiding scanning irrelevant contacts.
        if self.contacts.len() <= 250 {
            for (i, c) in self.contacts.iter().enumerate() {
                let hit = c.word_t9s.iter().any(|w| w.starts_with(&clean_digits))
                    || q_variants.iter().any(|v| c.digits_only.contains(v.as_str()));
                if hit {
                    out.push(i);
                    if out.len() >= limit {
                        break;
                    }
                }
            }
            return out;
        }

        // For large contact lists (251..50,000+):
        // Check exact/last-7 candidates first if query is long (>=7 digits).
        if clean_digits.len() >= 7 {
            seen.resize(self.contacts.len(), false);
            for v in &q_variants {
                if v.len() >= 10 {
                    let b = &v[v.len() - 10..];
                    if let Some(list) = self.exact_buckets.get(b) {
                        for &ci in list {
                            if !seen[ci] && self.contacts[ci].digits_only.contains(v.as_str()) {
                                seen[ci] = true;
                                out.push(ci);
                                if out.len() >= limit {
                                    return out;
                                }
                            }
                        }
                    }
                }
                if v.len() >= 7 {
                    let s7 = &v[v.len() - 7..];
                    if let Some(list) = self.suffix_7_buckets.get(s7) {
                        for &ci in list {
                            if !seen[ci] && self.contacts[ci].digits_only.contains(v.as_str()) {
                                seen[ci] = true;
                                out.push(ci);
                                if out.len() >= limit {
                                    return out;
                                }
                            }
                        }
                    }
                }
            }
        }

        // Narrow candidate pool using the least-common digit present in the query!
        let mut best_digit = first_d;
        let mut best_len = self.digit_presence[first_d].len();
        for b in clean_digits.bytes().skip(1) {
            if b.is_ascii_digit() {
                let d = (b - b'0') as usize;
                let len = self.digit_presence[d].len();
                if len < best_len {
                    best_len = len;
                    best_digit = d;
                }
            }
        }

        if seen.is_empty() {
            seen.resize(self.contacts.len(), false);
        }

        // 1. T9 prefix hits (only contacts that have a word starting with the first query digit).
        for &ci in &self.t9_first_digit[first_d] {
            if seen[ci] {
                continue;
            }
            if self.contacts[ci]
                .word_t9s
                .iter()
                .any(|w| w.starts_with(&clean_digits))
            {
                seen[ci] = true;
                out.push(ci);
                if out.len() >= limit {
                    return out;
                }
            }
        }

        // 2. Digit substring hits across the rarest digit bucket.
        for &ci in &self.digit_presence[best_digit] {
            if seen[ci] {
                continue;
            }
            let c = &self.contacts[ci];
            if q_variants.iter().any(|v| c.digits_only.contains(v.as_str())) {
                seen[ci] = true;
                out.push(ci);
                if out.len() >= limit {
                    return out;
                }
            }
        }

        // 3. Also check alternate variant rarest digit (e.g. if query started with +91 or 0 and contact omitted it).
        if q_variants.len() > 1 {
            let alt = &q_variants[q_variants.len() - 1];
            if let Some(alt_b) = alt.bytes().min_by_key(|b| {
                if b.is_ascii_digit() {
                    self.digit_presence[(b - b'0') as usize].len()
                } else {
                    usize::MAX
                }
            }) {
                if alt_b.is_ascii_digit() {
                    let ad = (alt_b - b'0') as usize;
                    if ad != best_digit {
                        for &ci in &self.digit_presence[ad] {
                            if seen[ci] {
                                continue;
                            }
                            if self.contacts[ci].digits_only.contains(alt.as_str()) {
                                seen[ci] = true;
                                out.push(ci);
                                if out.len() >= limit {
                                    return out;
                                }
                            }
                        }
                    }
                }
            }
        }

        out
    }

    /// Fast Contacts-tab search by name substring or normalized phone digits.
    pub fn search_contacts(&self, query: &str) -> Vec<usize> {
        let q = query.trim().to_lowercase();
        if q.is_empty() {
            return (0..self.contacts.len()).collect();
        }
        let q_digits = digits_only(&q);
        let mut out = Vec::new();
        for (i, c) in self.contacts.iter().enumerate() {
            if c.name_lower.contains(&q)
                || c.raw_number.to_lowercase().contains(&q)
                || (!q_digits.is_empty() && c.digits_only.contains(&q_digits))
            {
                out.push(i);
            }
        }
        out
    }
}

fn read_lp_field(bytes: &[u8], pos: &mut usize) -> Option<String> {
    let start = *pos;
    while *pos < bytes.len() && bytes[*pos].is_ascii_digit() {
        *pos += 1;
    }
    if *pos == start || *pos >= bytes.len() || bytes[*pos] != b':' {
        return None;
    }
    let len_str = std::str::from_utf8(&bytes[start..*pos]).ok()?;
    let len: usize = len_str.parse().ok()?;
    *pos += 1; // skip ':'
    let end = pos.checked_add(len)?;
    if end > bytes.len() {
        return None;
    }
    let s = std::str::from_utf8(&bytes[*pos..end]).ok()?.to_string();
    *pos = end;
    Some(s)
}

/// Decodes a length-prefixed flat UTF-8 payload: `<byte_len>:<utf8><byte_len>:<utf8>...`
/// Pairs are `[name, number]`. 100% lossless for emoji, newlines, quotes, and non-ASCII names.
pub fn decode_length_prefixed_pairs(payload: &str) -> Vec<(String, String)> {
    let bytes = payload.as_bytes();
    let mut pos = 0usize;
    let mut pairs = Vec::new();
    while pos < bytes.len() {
        let Some(name) = read_lp_field(bytes, &mut pos) else {
            break;
        };
        let Some(number) = read_lp_field(bytes, &mut pos) else {
            break;
        };
        pairs.push((name, number));
    }
    pairs
}

pub fn replace_global_index(payload: &str) -> usize {
    let pairs = decode_length_prefixed_pairs(payload);
    let len = pairs.len();
    let built = ContactIndex::build(pairs);
    if let Ok(mut guard) = global_index().write() {
        *guard = built;
    }
    len
}

pub fn global_resolve_index(number: &str) -> i32 {
    global_index()
        .read()
        .ok()
        .and_then(|g| g.resolve_index(number))
        .map(|i| i as i32)
        .unwrap_or(-1)
}

pub fn global_search_dial(query: &str, limit: usize) -> Vec<i32> {
    global_index()
        .read()
        .ok()
        .map(|g| g.search_dial(query, limit).into_iter().map(|i| i as i32).collect())
        .unwrap_or_default()
}

pub fn global_search_contacts(query: &str) -> Vec<i32> {
    global_index()
        .read()
        .ok()
        .map(|g| g.search_contacts(query).into_iter().map(|i| i as i32).collect())
        .unwrap_or_default()
}
