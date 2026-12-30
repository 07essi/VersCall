//! Diagnostics, ITU-T E-model MOS estimator, backoff planner, SIP error classifier,
//! TCP latency probe, and JioFiber virtual MAC/UUID derivation.

use std::net::{SocketAddr, TcpStream, ToSocketAddrs};
use std::time::{Duration, Instant};

/// DJB2-derived JioFiber virtual MAC & instance UUID (matches Jio Juice ONT spec).
pub fn jio_identity_json(hostname: &str) -> String {
    let mut h: u32 = 0;
    for b in hostname.as_bytes() {
        h = h.wrapping_mul(33).wrapping_add(*b as u32);
    }
    let b0 = (h & 0xFF) as u8;
    let b1 = ((h >> 8) & 0xFF) as u8;
    let b2 = ((h >> 16) & 0xFF) as u8;
    let b3 = ((h >> 24) & 0xFF) as u8;
    format!(
        r#"{{"mac":"00:00:{:02x}:{:02x}:{:02x}:{:02x}","uuid":"00000000-0000-1000-8000-0000{:02X}{:02X}{:02X}{:02X}"}}"#,
        b0, b1, b2, b3, b0, b1, b2, b3
    )
}

/// Fast native TCP reachability probe returning round-trip latency in ms, or -1 if unreachable.
pub fn tcp_probe_ms(host: &str, port: u16, timeout_ms: u64) -> i64 {
    let addr_str = format!("{}:{}", host.trim(), port);
    let addrs: Vec<SocketAddr> = match addr_str.to_socket_addrs() {
        Ok(it) => it.collect(),
        Err(_) => return -1,
    };
    let timeout = Duration::from_millis(timeout_ms.clamp(200, 10_000));
    for addr in addrs {
        let start = Instant::now();
        if TcpStream::connect_timeout(&addr, timeout).is_ok() {
            return start.elapsed().as_millis().max(1) as i64;
        }
    }
    -1
}

/// Native ITU-T E-model MOS estimator (1.0 - 4.5).
pub fn calculate_mos(packets: i64, lost: i64, jitter_ms: f64, rtt_ms: f64) -> f64 {
    let total = (packets.max(0) + lost.max(0)) as f64;
    let loss = if total == 0.0 {
        1.0
    } else {
        (lost.max(0) as f64 / total).clamp(0.0, 1.0)
    };
    let delay = rtt_ms.max(0.0) / 2.0 + 270.0 + jitter_ms.max(0.0);
    let id = 0.024 * delay
        + if delay >= 177.3 {
            0.11 * (delay - 177.3)
        } else {
            0.0
        };
    let ie = 19.8 * (1.0 + 29.7 * loss).ln();
    let r = 94.2 - id - ie;
    let mos = if r < 0.0 {
        1.0
    } else if r > 100.0 {
        4.5
    } else {
        1.0 + 0.035 * r + 7.1e-6 * r * (r - 60.0) * (100.0 - r)
    };
    mos.clamp(1.0, 4.5)
}

/// Native capped exponential backoff calculator with deterministic hash jitter.
pub fn compute_backoff_ms(attempt: i32, base_ms: i64, max_ms: i64, code: i32) -> i64 {
    let safe_attempt = attempt.max(1) as u32;
    let safe_base = base_ms.max(1_000);
    let safe_max = max_ms.max(1_000);
    let floor = match code {
        500..=599 => safe_base.saturating_mul(2),
        -100 => safe_base.saturating_mul(3), // TLS error sentinel
        -101 => safe_base.saturating_mul(2), // DNS error sentinel
        _ => safe_base,
    };
    let exp = (safe_attempt - 1).min(6);
    let raw = (floor.saturating_mul(1i64 << exp)).min(safe_max);
    // Light ±15% deterministic variation so clients don't stampede routers.
    let salt = ((attempt.wrapping_mul(2654435761u32 as i32) ^ code) & 0xFF) as f64 / 255.0;
    let factor = 0.85 + salt * 0.30;
    ((raw as f64) * factor)
        .round()
        .clamp(1_000.0, safe_max as f64) as i64
}

pub fn classify_sip_error_json(code: i32, detail: &str, is_jio: bool) -> String {
    let d = detail.to_lowercase();
    let (kind, severity, fix, hint) = if matches!(code, 401 | 407) {
        (
            "AUTH_EXPIRED",
            "ERROR",
            if is_jio { "RENEW_JIO" } else { "OPEN_ACCOUNTS" },
            if is_jio {
                "Temporary Jio credentials expired — tap Renew Jio."
            } else {
                "Verify SIP username, auth ID, and password."
            },
        )
    } else if code == 403 {
        (
            "FORBIDDEN",
            "ERROR",
            if is_jio { "RENEW_JIO" } else { "OPEN_ACCOUNTS" },
            if is_jio {
                "Router session rotated — renew Jio credentials."
            } else {
                "Check Caller ID or auth username."
            },
        )
    } else if (500..=599).contains(&code) {
        (
            "SERVER_5XX",
            "ERROR",
            "RECONNECT",
            "Upstream voice server busy — auto-backoff engaged.",
        )
    } else if code == 408 || d.contains("timeout") || d.contains("timed out") {
        (
            "TIMEOUT",
            "ERROR",
            "RECONNECT",
            if is_jio {
                "Check JioFiber Wi-Fi or VPN route to 192.168.29.0/24."
            } else {
                "Check SIP server host, port, and firewall."
            },
        )
    } else if matches!(code, 488 | 415 | 606) {
        (
            "CODEC_MISMATCH",
            "WARN",
            if is_jio {
                "PRIORITIZE_AMR"
            } else {
                "PRIORITIZE_PCMA"
            },
            if is_jio {
                "Jio IMS requires AMR-WB / AMR octet-align=1."
            } else {
                "Move PCMA (G.711 A-law) to the top for Airtel/BSNL."
            },
        )
    } else if code == 404 {
        (
            "NOT_FOUND",
            "WARN",
            "NONE",
            "Check STD/country code (+91) or dial plan.",
        )
    } else if d.contains("tls") || d.contains("ssl") || d.contains("cert") || d.contains("handshake")
    {
        (
            "TLS_ERROR",
            "ERROR",
            "TEST_ROUTER",
            "TLS handshake failed — verify port 5068 or transport.",
        )
    } else if d.contains("dns")
        || d.contains("unknownhost")
        || d.contains("resolve")
        || d.contains("ejabberd")
    {
        (
            "DNS_ERROR",
            "ERROR",
            "RECONNECT",
            "DNS lookup failed on current network.",
        )
    } else if d.contains("network")
        || d.contains("unreachable")
        || d.contains("enetunreach")
        || d.contains("no route")
        || d.contains("socket")
    {
        (
            "NETWORK_LOST",
            "ERROR",
            "RECONNECT",
            "Network route unavailable — waiting for Wi-Fi or VPN.",
        )
    } else if d.contains("no remote audio") || d.contains("rx=0") {
        (
            "MEDIA_ONE_WAY",
            "WARN",
            "RECONNECT",
            "Outbound audio is flowing but 0 inbound RTP arrived.",
        )
    } else if d.contains("video") && (d.contains("freeze") || d.contains("stall")) {
        (
            "VIDEO_FROZEN",
            "WARN",
            "RECONNECT",
            "Video frames stalled — recovering media stream.",
        )
    } else {
        (
            "UNKNOWN",
            "INFO",
            "OPEN_LOGS",
            "Inspect live SIP packets in Diagnostics.",
        )
    };
    format!(
        r#"{{"kind":"{}","severity":"{}","fix":"{}","hint":"{}"}}"#,
        kind, severity, fix, hint
    )
}
