//! Pure-Rust phone number normalization, fast matching, formatting, and T9 conversion.
//! Eliminates heavy `libphonenumber` calls on dialpad keystrokes and list scrolling.

pub const DEFAULT_COUNTRY_ISO: &str = "IN";

fn is_bidi_or_invisible(c: char) -> bool {
    matches!(
        c,
        '\u{200E}' | '\u{200F}' | '\u{202A}'..='\u{202E}' | '\u{2066}'..='\u{2069}'
    )
}

/// Removes invisible bidi directional marks, outer whitespace, and optional `tel:` scheme.
pub fn strip_bidi_and_trim(raw: &str) -> String {
    let stripped: String = raw.chars().filter(|c| !is_bidi_or_invisible(*c)).collect();
    let trimmed = stripped.trim();
    if trimmed.len() >= 4 && trimmed[..4].eq_ignore_ascii_case("tel:") {
        trimmed[4..].trim().to_string()
    } else {
        trimmed.to_string()
    }
}

pub fn is_sip_uri(raw: &str) -> bool {
    raw.contains('@')
        || (raw.len() >= 4 && raw[..4].eq_ignore_ascii_case("sip:"))
        || (raw.len() >= 5 && raw[..5].eq_ignore_ascii_case("sips:"))
}

fn vanity_digit(c: char) -> Option<char> {
    match c.to_ascii_lowercase() {
        'a'..='c' => Some('2'),
        'd'..='f' => Some('3'),
        'g'..='i' => Some('4'),
        'j'..='l' => Some('5'),
        'm'..='o' => Some('6'),
        'p'..='s' => Some('7'),
        't'..='v' => Some('8'),
        'w'..='z' => Some('9'),
        _ => None,
    }
}

pub fn char_to_t9(c: char) -> Option<char> {
    if c.is_ascii_digit() {
        Some(c)
    } else {
        vanity_digit(c)
    }
}

pub fn extract_word_t9s(name: &str) -> Vec<String> {
    let mut words = Vec::with_capacity(4);
    for token in name.split_whitespace() {
        let mut t9 = String::with_capacity(token.len());
        for c in token.chars() {
            if let Some(d) = char_to_t9(c) {
                t9.push(d);
            }
        }
        if !t9.is_empty() {
            words.push(t9);
        }
    }
    words
}

fn is_ascii_vanity_candidate(s: &str) -> bool {
    let mut digits = 0usize;
    let mut has_alpha = false;
    for c in s.chars() {
        if c.is_ascii_digit() {
            digits += 1;
        } else if c.is_ascii_alphabetic() {
            has_alpha = true;
        } else if !matches!(
            c,
            '+' | '*' | '#' | '(' | ')' | '-' | ' ' | '\t' | '.' | '\u{00A0}'
        ) {
            return false;
        }
    }
    digits >= 3 && has_alpha
}

/// Converts dialable input (vanity letters, spaces, punctuation, NBSP) to `[0-9+*#]`.
/// Preserves at most one leading `+`, USSD `*...#`, and SIP URIs intact.
pub fn clean_dial_input(number: &str) -> String {
    if number.is_empty() {
        return String::new();
    }
    let trimmed = strip_bidi_and_trim(number);
    if trimmed.is_empty() {
        return String::new();
    }
    if is_sip_uri(&trimmed) {
        return trimmed;
    }

    let expand_vanity = is_ascii_vanity_candidate(&trimmed);
    let mut raw_keep = String::with_capacity(trimmed.len());
    for c in trimmed.chars() {
        if c.is_ascii_digit() || matches!(c, '+' | '*' | '#') {
            raw_keep.push(c);
        } else if expand_vanity {
            if let Some(d) = vanity_digit(c) {
                raw_keep.push(d);
            }
        }
    }

    if raw_keep.is_empty() {
        return String::new();
    }
    if raw_keep.starts_with('*') || raw_keep.starts_with('#') {
        return raw_keep;
    }

    let has_leading_plus = raw_keep.starts_with('+');
    let mut out = String::with_capacity(raw_keep.len());
    if has_leading_plus {
        out.push('+');
    }
    for c in raw_keep.chars() {
        if c != '+' {
            out.push(c);
        }
    }
    out
}

pub fn digits_only(s: &str) -> String {
    s.chars().filter(|c| c.is_ascii_digit()).collect()
}

/// Fast hash bucket key matching `PhoneUtils.lookupBucket`.
pub fn lookup_bucket(number: &str) -> String {
    let clean = clean_dial_input(number);
    if clean.is_empty() {
        return String::new();
    }
    if is_sip_uri(&clean) || clean.starts_with('*') || clean.starts_with('#') {
        return clean
            .split('@')
            .next()
            .unwrap_or("")
            .to_ascii_lowercase();
    }
    let digits = digits_only(&clean);
    if digits.is_empty() {
        clean
    } else if digits.len() <= 5 {
        format!("S:{}", clean)
    } else if digits.len() >= 10 {
        digits[digits.len() - 10..].to_string()
    } else {
        digits
    }
}

/// Suffix bucket (last 7 digits) for O(1) lookup of partial/local numbers without linear scans.
pub fn suffix_7_bucket(digits: &str) -> Option<String> {
    if digits.len() >= 7 {
        Some(digits[digits.len() - 7..].to_string())
    } else {
        None
    }
}

fn default_country_code(region: &str) -> &'static str {
    match region.to_ascii_uppercase().as_str() {
        "US" | "CA" => "1",
        "GB" | "UK" => "44",
        "AU" => "61",
        "DE" => "49",
        "FR" => "33",
        "SG" => "65",
        "AE" => "971",
        "NP" => "977",
        _ => "91",
    }
}

/// Detects the leading country code from a `+CC...` digit string (longest known prefix match).
fn detect_country_code(digits: &str) -> Option<&'static str> {
    if digits.starts_with('1') {
        return Some("1");
    }
    const CC2: &[&str] = &[
        "20", "27", "30", "31", "32", "33", "34", "36", "39", "40", "41", "43", "44", "45", "46",
        "47", "48", "49", "51", "52", "53", "54", "55", "56", "57", "58", "60", "61", "62", "63",
        "64", "65", "66", "81", "82", "84", "86", "90", "91", "92", "93", "94", "95", "98",
    ];
    if digits.len() >= 2 {
        let p2 = &digits[..2];
        if let Some(found) = CC2.iter().copied().find(|c| *c == p2) {
            return Some(found);
        }
    }
    if digits.len() >= 3 {
        const CC3: &[&str] = &[
            "351", "352", "353", "358", "380", "420", "852", "853", "855", "880", "886", "960",
            "961", "962", "966", "968", "971", "972", "974", "977", "992", "994", "995", "998",
        ];
        let p3 = &digits[..3];
        if let Some(found) = CC3.iter().copied().find(|c| *c == p3) {
            return Some(found);
        }
    }
    None
}

/// Generates normalized prefix-stripped search variants for instant T9/digit search.
pub fn search_digit_variants(query: &str, region: &str) -> Vec<String> {
    let clean = clean_dial_input(query);
    let digits = digits_only(&clean);
    if digits.is_empty() {
        return Vec::new();
    }
    let mut variants: Vec<String> = Vec::with_capacity(5);
    let mut push_unique = |s: String| {
        if !s.is_empty() && !variants.iter().any(|v| v == &s) {
            variants.push(s);
        }
    };

    push_unique(digits.clone());
    let default_cc = default_country_code(region);

    if clean.starts_with('+') {
        if let Some(cc) = detect_country_code(&digits) {
            if digits.len() > cc.len() {
                let rest = digits[cc.len()..].trim_start_matches('0');
                if !rest.is_empty() {
                    push_unique(rest.to_string());
                }
            }
        } else if digits.starts_with(default_cc) && digits.len() > default_cc.len() {
            push_unique(digits[default_cc.len()..].to_string());
        }
    }

    if digits.starts_with("00") && digits.len() > 2 {
        let after_idd = &digits[2..];
        push_unique(after_idd.to_string());
        if after_idd.starts_with(default_cc) && after_idd.len() > default_cc.len() {
            push_unique(after_idd[default_cc.len()..].to_string());
        } else if let Some(cc) = detect_country_code(after_idd) {
            if after_idd.len() > cc.len() {
                let rest = after_idd[cc.len()..].trim_start_matches('0');
                if !rest.is_empty() {
                    push_unique(rest.to_string());
                }
            }
        }
    } else if digits.starts_with('0') && digits.len() > 1 {
        push_unique(digits[1..].to_string());
    }

    if digits.len() > 10 {
        push_unique(digits[digits.len() - 10..].to_string());
    }

    variants
}

fn format_in_national(digits: &str) -> Option<String> {
    if digits.starts_with("1800") || digits.starts_with("1860") {
        // Toll-free: 1800 896 9999
        return match digits.len() {
            7 => Some(format!("{} {}", &digits[..4], &digits[4..])),
            10 => Some(format!("{} {} {}", &digits[..4], &digits[4..7], &digits[7..])),
            11 => Some(format!("{} {} {}", &digits[..4], &digits[4..7], &digits[7..])),
            _ if digits.len() > 4 && digits.len() <= 12 => {
                let rest = &digits[4..];
                if rest.len() <= 3 {
                    Some(format!("{} {}", &digits[..4], rest))
                } else {
                    Some(format!("{} {} {}", &digits[..4], &rest[..3], &rest[3..]))
                }
            }
            _ => None,
        };
    }
    if digits.len() == 10 {
        let first = digits.as_bytes()[0];
        if matches!(first, b'6'..=b'9') {
            return Some(format!("{} {}", &digits[..5], &digits[5..]));
        }
        // Landline 10-digit grouping
        return Some(format!("{} {}", &digits[..5], &digits[5..]));
    }
    if digits.len() == 11 && digits.starts_with('0') {
        return Some(format!("{} {}", &digits[..6], &digits[6..]));
    }
    None
}

fn format_us_national(digits: &str) -> String {
    match digits.len() {
        0..=3 => digits.to_string(),
        4..=6 => format!("{}-{}", &digits[..3], &digits[3..]),
        7..=10 => format!("({}) {}-{}", &digits[..3], &digits[3..6], &digits[6..]),
        _ => digits.to_string(),
    }
}

/// Fast zero-libphonenumber phone formatter for Dialpad & list rendering.
/// Handles short codes (`198`), USSD (`*123#`), SIP URIs, Indian mobile (`90001 23456`),
/// `+91 90001 23456`, toll-free (`1800 896 9999`), US (`+1 415-555-0199`), and arbitrary long digits.
pub fn format_display(number: &str, region: &str) -> String {
    if number.is_empty() {
        return String::new();
    }
    let trimmed = strip_bidi_and_trim(number);
    if trimmed.is_empty() {
        return String::new();
    }
    if is_sip_uri(&trimmed) {
        return trimmed;
    }
    let cleaned = clean_dial_input(&trimmed);
    if cleaned.is_empty() {
        return trimmed;
    }
    if cleaned.starts_with('*') || cleaned.starts_with('#') {
        return cleaned;
    }
    let digits = digits_only(&cleaned);
    if digits.len() <= 5 {
        return cleaned;
    }

    if cleaned.starts_with('+') {
        if let Some(cc) = detect_country_code(&digits) {
            let nsn = &digits[cc.len()..];
            if cc == "91" && nsn.len() == 10 {
                return format!("+91 {} {}", &nsn[..5], &nsn[5..]);
            }
            if cc == "1" && nsn.len() == 10 {
                return format!("+1 {}-{}-{}", &nsn[..3], &nsn[3..6], &nsn[6..]);
            }
            if cc == "91" && nsn.len() == 11 && nsn.starts_with('0') {
                return format!("+91 {} {}", &nsn[1..6], &nsn[6..]);
            }
            if cc == "91" && (nsn.starts_with("1800") || nsn.starts_with("1860")) && nsn.len() == 11 {
                return format!("+91 {} {} {}", &nsn[..4], &nsn[4..7], &nsn[7..]);
            }
            if nsn.len() <= 5 {
                return format!("+{} {}", cc, nsn);
            }
            if nsn.len() <= 10 {
                let split = (nsn.len() + 1) / 2;
                return format!("+{} {} {}", cc, &nsn[..split], &nsn[split..]);
            }
            return format!("+{} {}", cc, nsn);
        }
        return cleaned;
    }

    let reg = region.to_ascii_uppercase();
    if reg == "IN" || reg.is_empty() {
        if digits.starts_with("00") && digits.len() > 4 {
            return format!("00 {}", &digits[2..]);
        }
        if let Some(f) = format_in_national(&digits) {
            return f;
        }
        if digits.len() == 12 && digits.starts_with("91") {
            return format!("+91 {} {}", &digits[2..7], &digits[7..]);
        }
    } else if (reg == "US" || reg == "CA") && digits.len() == 10 {
        return format_us_national(&digits);
    }

    cleaned
}

/// Instant As-You-Type formatter designed for zero-lag Dialpad feedback on every keypress.
pub fn format_as_you_type(input: &str, region: &str) -> String {
    let raw = strip_bidi_and_trim(input);
    if raw.is_empty() {
        return String::new();
    }
    if is_sip_uri(&raw) || raw.starts_with('*') || raw.starts_with('#') {
        return raw;
    }
    let cleaned = clean_dial_input(&raw);
    if cleaned.is_empty() {
        return raw;
    }
    let digits = digits_only(&cleaned);
    if !cleaned.starts_with('+') && !cleaned.starts_with('0') && digits.len() < 6 {
        return cleaned;
    }
    // Partial `+CC` typing states
    if cleaned.starts_with('+') {
        if let Some(cc) = detect_country_code(&digits) {
            let nsn = &digits[cc.len()..];
            if nsn.is_empty() {
                return format!("+{}", cc);
            }
            if cc == "91" {
                if nsn.starts_with("1800") || nsn.starts_with("1860") {
                    if let Some(f) = format_in_national(nsn) {
                        return format!("+91 {}", f);
                    }
                }
                return match nsn.len() {
                    1..=5 => format!("+91 {}", nsn),
                    6..=10 => format!("+91 {} {}", &nsn[..5], &nsn[5..]),
                    _ => format!("+91 {} {} {}", &nsn[..5], &nsn[5..10], &nsn[10..]),
                };
            }
            if cc == "1" {
                return match nsn.len() {
                    1..=3 => format!("+1 {}", nsn),
                    4..=6 => format!("+1 {}-{}", &nsn[..3], &nsn[3..]),
                    7..=10 => format!("+1 {}-{}-{}", &nsn[..3], &nsn[3..6], &nsn[6..]),
                    _ => format!("+1 {}", nsn),
                };
            }
            return if nsn.len() <= 5 {
                format!("+{} {}", cc, nsn)
            } else if nsn.len() <= 10 {
                format!("+{} {} {}", cc, &nsn[..5], &nsn[5..])
            } else {
                format!("+{} {}", cc, nsn)
            };
        }
        return cleaned;
    }

    let reg = region.to_ascii_uppercase();
    if reg == "IN" || reg.is_empty() {
        if digits.starts_with("00") {
            return if digits.len() <= 2 {
                digits
            } else {
                format!("00 {}", &digits[2..])
            };
        }
        if digits.starts_with("1800") || digits.starts_with("1860") {
            if let Some(f) = format_in_national(&digits) {
                return f;
            }
        }
        if digits.starts_with('0') {
            return match digits.len() {
                1..=6 => digits,
                7..=11 => format!("{} {}", &digits[..6], &digits[6..]),
                _ => format!("{} {} {}", &digits[..6], &digits[6..11], &digits[11..]),
            };
        }
        // Standard 10-digit Indian number (`9000123456` -> `90001 23456`) and longer arbitrary input
        return match digits.len() {
            1..=5 => digits,
            6..=10 => format!("{} {}", &digits[..5], &digits[5..]),
            11..=15 => format!("{} {} {}", &digits[..5], &digits[5..10], &digits[10..]),
            _ => digits,
        };
    } else if reg == "US" || reg == "CA" {
        return format_us_national(&digits);
    }

    format_display(&cleaned, region)
}

/// Fast phone equivalence check matching `PhoneUtils.matches` semantics without `libphonenumber`.
pub fn match_numbers(num_a: &str, num_b: &str, _region: &str) -> bool {
    let raw_a = strip_bidi_and_trim(num_a);
    let raw_b = strip_bidi_and_trim(num_b);
    if raw_a.is_empty() || raw_b.is_empty() {
        return false;
    }
    let sip_a = is_sip_uri(&raw_a);
    let sip_b = is_sip_uri(&raw_b);
    if sip_a || sip_b {
        if sip_a && sip_b {
            let strip = |s: &str| {
                let s = if s.len() >= 5 && s[..5].eq_ignore_ascii_case("sips:") {
                    &s[5..]
                } else if s.len() >= 4 && s[..4].eq_ignore_ascii_case("sip:") {
                    &s[4..]
                } else {
                    s
                };
                s.split(';').next().unwrap_or("").to_ascii_lowercase()
            };
            return strip(&raw_a) == strip(&raw_b);
        }
        let non_sip = if sip_a { &raw_b } else { &raw_a };
        let sip_raw = if sip_a { &raw_a } else { &raw_b };
        let sip_user = {
            let s = if sip_raw.len() >= 5 && sip_raw[..5].eq_ignore_ascii_case("sips:") {
                &sip_raw[5..]
            } else if sip_raw.len() >= 4 && sip_raw[..4].eq_ignore_ascii_case("sip:") {
                &sip_raw[4..]
            } else {
                sip_raw
            };
            s.split('@').next().unwrap_or("")
        };
        return match_numbers(sip_user, non_sip, _region);
    }

    let clean_a = clean_dial_input(&raw_a);
    let clean_b = clean_dial_input(&raw_b);
    if clean_a.is_empty() || clean_b.is_empty() {
        return false;
    }
    if clean_a.starts_with('*')
        || clean_a.starts_with('#')
        || clean_b.starts_with('*')
        || clean_b.starts_with('#')
    {
        return clean_a == clean_b;
    }

    let digits_a = digits_only(&clean_a);
    let digits_b = digits_only(&clean_b);
    if digits_a.is_empty() || digits_b.is_empty() {
        return clean_a == clean_b;
    }
    // Short codes (<=5 digits) must never mix with +CC or substring-match long numbers.
    if digits_a.len() <= 5 || digits_b.len() <= 5 {
        return clean_a == clean_b;
    }

    // Explicit conflicting country code guard (`+1...` vs `+91...`).
    let cc_a = if clean_a.starts_with('+') {
        detect_country_code(&digits_a)
    } else if clean_a.starts_with("00") && digits_a.len() >= 6 {
        detect_country_code(&digits_a[2..])
    } else {
        None
    };
    let cc_b = if clean_b.starts_with('+') {
        detect_country_code(&digits_b)
    } else if clean_b.starts_with("00") && digits_b.len() >= 6 {
        detect_country_code(&digits_b[2..])
    } else {
        None
    };
    if let (Some(a), Some(b)) = (cc_a, cc_b) {
        if a != b {
            return false;
        }
    }

    if digits_a == digits_b {
        return true;
    }
    if digits_a.len() >= 10 && digits_b.len() >= 10 {
        if digits_a[digits_a.len() - 10..] == digits_b[digits_b.len() - 10..] {
            return true;
        }
    }
    if digits_a.len() >= 7 && digits_b.ends_with(&digits_a) {
        return true;
    }
    if digits_b.len() >= 7 && digits_a.ends_with(&digits_b) {
        return true;
    }
    false
}
