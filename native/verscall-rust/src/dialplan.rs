//! Zero-regex Linksys/Cisco dial plan engine in pure Rust.
//! Supports `|`-separated rules, `x`/`X` digits, `.` repetition, `[a-b]` character classes,
//! and `<match:replace>` substitution semantics.

#[derive(Debug, Clone)]
enum Token {
    Literal(char),
    AnyDigit,
    Class(Vec<(char, char)>),
    OpenCapture,
    CloseCapture(String),
}

fn is_pstn(number: &str) -> bool {
    number
        .chars()
        .all(|c| c.is_ascii_digit() || c.is_whitespace() || "+*#.-()/".contains(c))
}

fn parse_class(chars: &[char], start: usize) -> Option<(Vec<(char, char)>, usize)> {
    let mut ranges = Vec::new();
    let mut i = start + 1;
    while i < chars.len() && chars[i] != ']' {
        let c = chars[i];
        if i + 2 < chars.len() && chars[i + 1] == '-' && chars[i + 2] != ']' {
            ranges.push((c.to_ascii_lowercase(), chars[i + 2].to_ascii_lowercase()));
            i += 3;
        } else {
            let lc = c.to_ascii_lowercase();
            ranges.push((lc, lc));
            i += 1;
        }
    }
    if i < chars.len() && chars[i] == ']' {
        Some((ranges, i + 1))
    } else {
        None
    }
}

fn parse_rule(rule: &str) -> (Vec<(Token, bool)>, usize) {
    // Each item is (Token, repeat_zero_or_more).
    let chars: Vec<char> = rule.chars().collect();
    let mut items: Vec<(Token, bool)> = Vec::new();
    let mut captures = 0usize;
    let mut i = 0;

    while i < chars.len() {
        let c = chars[i];
        if c == '<' {
            if let Some(end) = chars[i + 1..].iter().position(|&ch| ch == '>') {
                let end_idx = i + 1 + end;
                let inner: String = chars[i + 1..end_idx].iter().collect();
                if let Some(colon) = inner.find(':') {
                    let matched_part: Vec<char> = inner[..colon].chars().collect();
                    let replacement = inner[colon + 1..].to_string();
                    items.push((Token::OpenCapture, false));
                    push_atoms(&matched_part, &mut items);
                    items.push((Token::CloseCapture(replacement), false));
                    captures += 1;
                } else {
                    let inner_chars: Vec<char> = inner.chars().collect();
                    push_atoms(&inner_chars, &mut items);
                }
                i = end_idx + 1;
                continue;
            }
        }
        if c == '.' {
            if let Some(last) = items.last_mut() {
                if !matches!(last.0, Token::OpenCapture | Token::CloseCapture(_)) {
                    last.1 = true;
                }
            }
            i += 1;
            continue;
        }
        if c == '[' {
            if let Some((ranges, next_i)) = parse_class(&chars, i) {
                items.push((Token::Class(ranges), false));
                i = next_i;
                continue;
            }
        }
        if c == 'x' || c == 'X' {
            items.push((Token::AnyDigit, false));
        } else {
            items.push((Token::Literal(c.to_ascii_lowercase()), false));
        }
        i += 1;
    }
    (items, captures)
}

fn push_atoms(chars: &[char], items: &mut Vec<(Token, bool)>) {
    let mut i = 0;
    while i < chars.len() {
        let c = chars[i];
        if c == '.' {
            if let Some(last) = items.last_mut() {
                if !matches!(last.0, Token::OpenCapture | Token::CloseCapture(_)) {
                    last.1 = true;
                }
            }
        } else if c == '[' {
            if let Some((ranges, next_i)) = parse_class(chars, i) {
                items.push((Token::Class(ranges), false));
                i = next_i;
                continue;
            } else {
                items.push((Token::Literal('['), false));
            }
        } else if c == 'x' || c == 'X' {
            items.push((Token::AnyDigit, false));
        } else {
            items.push((Token::Literal(c.to_ascii_lowercase()), false));
        }
        i += 1;
    }
}

fn matches_token(tok: &Token, ch: char) -> bool {
    match tok {
        Token::Literal(l) => ch.to_ascii_lowercase() == *l,
        Token::AnyDigit => ch.is_ascii_digit(),
        Token::Class(ranges) => {
            let lc = ch.to_ascii_lowercase();
            ranges.iter().any(|(a, b)| lc >= *a && lc <= *b)
        }
        Token::OpenCapture | Token::CloseCapture(_) => false,
    }
}

fn eval_backtrack(
    items: &[(Token, bool)],
    item_idx: usize,
    input: &[char],
    in_idx: usize,
    open_pos: Option<usize>,
    spans: &mut Vec<(usize, usize, String)>,
    budget: &mut usize,
) -> bool {
    if *budget == 0 {
        return false;
    }
    *budget -= 1;

    if item_idx == items.len() {
        return in_idx == input.len();
    }

    let (ref tok, star) = items[item_idx];
    match tok {
        Token::OpenCapture => eval_backtrack(
            items,
            item_idx + 1,
            input,
            in_idx,
            Some(in_idx),
            spans,
            budget,
        ),
        Token::CloseCapture(repl) => {
            let start = open_pos.unwrap_or(in_idx);
            spans.push((start, in_idx, repl.clone()));
            if eval_backtrack(items, item_idx + 1, input, in_idx, None, spans, budget) {
                true
            } else {
                spans.pop();
                false
            }
        }
        _ if !star => {
            if in_idx < input.len() && matches_token(tok, input[in_idx]) {
                eval_backtrack(
                    items,
                    item_idx + 1,
                    input,
                    in_idx + 1,
                    open_pos,
                    spans,
                    budget,
                )
            } else {
                false
            }
        }
        _ => {
            let mut max_end = in_idx;
            while max_end < input.len() && matches_token(tok, input[max_end]) {
                max_end += 1;
            }
            // Greedy match first (matches standard regex semantics).
            let mut end = max_end;
            loop {
                if eval_backtrack(items, item_idx + 1, input, end, open_pos, spans, budget) {
                    return true;
                }
                if end == in_idx {
                    break;
                }
                end -= 1;
            }
            false
        }
    }
}

fn apply_rule(rule: &str, number: &str) -> Option<String> {
    let (items, _caps) = parse_rule(rule);
    let chars: Vec<char> = number.chars().collect();
    let mut spans = Vec::new();
    let mut budget = 10_000usize;
    if !eval_backtrack(&items, 0, &chars, 0, None, &mut spans, &mut budget) {
        return None;
    }
    let mut out = String::with_capacity(number.len() + 8);
    let mut last = 0usize;
    for (s, e, repl) in spans {
        for &c in &chars[last..s] {
            out.push(c);
        }
        out.push_str(&repl);
        last = e;
    }
    for &c in &chars[last..] {
        out.push(c);
    }
    Some(out)
}

/// Formats `number` using an optional dialing prefix and Linksys/Cisco dial `plan`.
/// Returns `None` if a dial plan is specified and no rule matches (call blocked).
pub fn format_number(number: &str, prefix: &str, plan: &str) -> Option<String> {
    let trimmed = number.trim();
    if trimmed.contains('<') && trimmed.contains('>') {
        return Some(trimmed.to_string());
    }
    let mut formatted = trimmed.to_string();
    if is_pstn(trimmed) {
        formatted = trimmed
            .chars()
            .filter(|c| !c.is_whitespace() && !".-()/".contains(*c))
            .collect();
        if !prefix.is_empty() && formatted.len() > 3 {
            if let Some(stripped) = formatted.strip_prefix('+') {
                formatted = stripped.to_string();
            }
            formatted = format!("{}{}", prefix, formatted);
        }
    }

    let clean_plan = plan.trim().trim_matches(|c| c == '(' || c == ')' || c == ' ');
    if clean_plan.is_empty() {
        return Some(formatted);
    }
    let candidate = if is_pstn(trimmed) && !clean_plan.contains('+') {
        formatted.strip_prefix('+').unwrap_or(&formatted)
    } else {
        formatted.as_str()
    };

    for rule in clean_plan.split('|').filter(|r| !r.trim().is_empty()) {
        if let Some(res) = apply_rule(rule.trim(), candidate) {
            return Some(res);
        }
    }
    None
}
