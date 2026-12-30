mod contact_index;
mod diagnostics;
mod dialplan;
mod phone;

use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jdouble, jint, jintArray, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

fn jstr(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(|v| v.into()).unwrap_or_default()
}

fn out_str(env: &mut JNIEnv, s: String) -> jstring {
    env.new_string(s)
        .map(|v| v.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn out_int_array(env: &mut JNIEnv, vals: &[i32]) -> jintArray {
    match env.new_int_array(vals.len() as i32) {
        Ok(arr) => {
            if !vals.is_empty() {
                let _ = env.set_int_array_region(&arr, 0, vals);
            }
            arr.into_raw()
        }
        Err(_) => std::ptr::null_mut(),
    }
}

// ------------------------------------------------------------------ Diagnostics

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeVersion(
    mut env: JNIEnv,
    _cls: JClass,
) -> jstring {
    out_str(
        &mut env,
        format!("verscall-core {} (rust)", env!("CARGO_PKG_VERSION")),
    )
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeTcpProbeMs(
    mut env: JNIEnv,
    _cls: JClass,
    host: JString,
    port: jint,
    timeout_ms: jint,
) -> jlong {
    let h = jstr(&mut env, &host);
    if port <= 0 || port > 65535 {
        return -1;
    }
    diagnostics::tcp_probe_ms(&h, port as u16, timeout_ms.max(200) as u64)
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeCalculateMos(
    _env: JNIEnv,
    _cls: JClass,
    packets: jlong,
    lost: jlong,
    jitter_ms: jdouble,
    rtt_ms: jdouble,
) -> jdouble {
    diagnostics::calculate_mos(packets, lost, jitter_ms, rtt_ms)
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeBackoffMs(
    _env: JNIEnv,
    _cls: JClass,
    attempt: jint,
    base_ms: jlong,
    max_ms: jlong,
    code: jint,
) -> jlong {
    diagnostics::compute_backoff_ms(attempt, base_ms, max_ms, code)
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeClassifyError(
    mut env: JNIEnv,
    _cls: JClass,
    code: jint,
    detail: JString,
    is_jio: jint,
) -> jstring {
    let d = jstr(&mut env, &detail);
    out_str(&mut env, diagnostics::classify_sip_error_json(code, &d, is_jio != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeJioIdentity(
    mut env: JNIEnv,
    _cls: JClass,
    hostname: JString,
) -> jstring {
    let h = jstr(&mut env, &hostname);
    out_str(&mut env, diagnostics::jio_identity_json(&h))
}

// ------------------------------------------------------------------ Phone engine

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeCleanDialInput(
    mut env: JNIEnv,
    _cls: JClass,
    raw: JString,
) -> jstring {
    let s = jstr(&mut env, &raw);
    out_str(&mut env, phone::clean_dial_input(&s))
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeLookupBucket(
    mut env: JNIEnv,
    _cls: JClass,
    raw: JString,
) -> jstring {
    let s = jstr(&mut env, &raw);
    out_str(&mut env, phone::lookup_bucket(&s))
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeFormatDisplay(
    mut env: JNIEnv,
    _cls: JClass,
    raw: JString,
    region: JString,
) -> jstring {
    let s = jstr(&mut env, &raw);
    let r = jstr(&mut env, &region);
    out_str(&mut env, phone::format_display(&s, &r))
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeFormatAsYouType(
    mut env: JNIEnv,
    _cls: JClass,
    raw: JString,
    region: JString,
) -> jstring {
    let s = jstr(&mut env, &raw);
    let r = jstr(&mut env, &region);
    out_str(&mut env, phone::format_as_you_type(&s, &r))
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeSearchDigitVariants(
    mut env: JNIEnv,
    _cls: JClass,
    query: JString,
    region: JString,
) -> jstring {
    let q = jstr(&mut env, &query);
    let r = jstr(&mut env, &region);
    let variants = phone::search_digit_variants(&q, &r);
    out_str(&mut env, variants.join("\n"))
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeMatchNumbers(
    mut env: JNIEnv,
    _cls: JClass,
    num_a: JString,
    num_b: JString,
    region: JString,
) -> jboolean {
    let a = jstr(&mut env, &num_a);
    let b = jstr(&mut env, &num_b);
    let r = jstr(&mut env, &region);
    if phone::match_numbers(&a, &b, &r) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

// ------------------------------------------------------------------ Contact Index

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeIndexContacts(
    mut env: JNIEnv,
    _cls: JClass,
    payload: JString,
) -> jint {
    let p = jstr(&mut env, &payload);
    contact_index::replace_global_index(&p) as jint
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeResolveContactIndex(
    mut env: JNIEnv,
    _cls: JClass,
    number: JString,
) -> jint {
    let n = jstr(&mut env, &number);
    contact_index::global_resolve_index(&n)
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeSearchDialIndices(
    mut env: JNIEnv,
    _cls: JClass,
    query: JString,
    limit: jint,
) -> jintArray {
    let q = jstr(&mut env, &query);
    let hits = contact_index::global_search_dial(&q, limit.max(0) as usize);
    out_int_array(&mut env, &hits)
}

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeSearchContactIndices(
    mut env: JNIEnv,
    _cls: JClass,
    query: JString,
) -> jintArray {
    let q = jstr(&mut env, &query);
    let hits = contact_index::global_search_contacts(&q);
    out_int_array(&mut env, &hits)
}

// ------------------------------------------------------------------ Dial Plan

#[no_mangle]
pub extern "system" fn Java_com_pp_jiocall_health_RustCoreBridge_nativeFormatDialPlan(
    mut env: JNIEnv,
    _cls: JClass,
    number: JString,
    prefix: JString,
    plan: JString,
) -> jstring {
    let n = jstr(&mut env, &number);
    let p = jstr(&mut env, &prefix);
    let pl = jstr(&mut env, &plan);
    match dialplan::format_number(&n, &p, &pl) {
        Some(res) => out_str(&mut env, res),
        None => std::ptr::null_mut(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::Instant;

    #[test]
    fn phone_formatting_and_cleaning() {
        assert_eq!(phone::format_as_you_type("9000123456", "IN"), "90001 23456");
        assert_eq!(phone::format_display("9000123456", "IN"), "90001 23456");
        assert_eq!(phone::format_display("+919000123456", "IN"), "+91 90001 23456");
        assert_eq!(phone::format_as_you_type("+919000123456", "IN"), "+91 90001 23456");
        assert_eq!(phone::format_display("198", "IN"), "198");
        assert_eq!(phone::format_display("1 98", "IN"), "198");
        assert_eq!(phone::format_display("*123#", "IN"), "*123#");
        assert_eq!(phone::format_display("18008969999", "IN"), "1800 896 9999");
        assert_eq!(phone::format_display("+14155550199", "IN"), "+1 415-555-0199");
        assert_eq!(phone::clean_dial_input("tel:+91 (900) 012-3456"), "+919000123456");
        assert_eq!(phone::clean_dial_input("1-800-FLOWERS"), "18003569377");
        assert_eq!(phone::lookup_bucket("1 98"), "S:198");
        assert_eq!(phone::lookup_bucket("+91 90001 23456"), "9000123456");
    }

    #[test]
    fn phone_matching_semantics() {
        assert!(phone::match_numbers("+919000123456", "09000123456", "IN"));
        assert!(phone::match_numbers("9000123456", "+91 90001 23456", "IN"));
        assert!(!phone::match_numbers("+19000123456", "+919000123456", "IN"));
        assert!(!phone::match_numbers("198", "+91198", "IN"));
        assert!(!phone::match_numbers("198", "9876543198", "IN"));
        assert!(phone::match_numbers("sip:9876543210@ims.jio.com", "09876543210", "IN"));
    }

    #[test]
    fn contact_index_t9_and_10k_perf() {
        let mut pairs = Vec::with_capacity(10_005);
        pairs.push(("Amit Sharma".to_string(), "+919876543210".to_string()));
        pairs.push(("Amit Sharma".to_string(), "+919876543210".to_string()));
        pairs.push(("Pooja Verma".to_string(), "9123456789".to_string()));
        pairs.push(("Jio Care".to_string(), "198".to_string()));
        pairs.push(("Demo User 🚀".to_string(), "+919000123456".to_string()));
        for i in 0..10_000 {
            pairs.push((
                format!("Contact User {}", i),
                format!("+9170{:08}", i),
            ));
        }

        let idx = contact_index::ContactIndex::build(pairs);

        assert_eq!(idx.resolve_index("9000123456"), Some(4));
        assert_eq!(idx.resolve_index("09000123456"), Some(4));
        assert_eq!(idx.resolve_index("9999999999"), None);
        assert_eq!(idx.resolve_index("198"), Some(3));
        assert_eq!(idx.search_dial("2648", 10), vec![0, 1, 2653]); // [0,1] T9 "Amit" first, then +917000002648
        assert_eq!(idx.search_dial("091234", 10), vec![2]);
        assert_eq!(idx.search_dial("9000123456", 10), vec![4]);
        assert_eq!(idx.search_dial("+", 3).len(), 3);

        let t0 = Instant::now();
        for q in ["9", "90", "900", "9000", "90001", "900012", "9000123", "90001234", "900012345", "9000123456"] {
            let _ = idx.search_dial(q, 30);
            let _ = idx.resolve_index(q);
            let _ = phone::format_as_you_type(q, "IN");
        }
        let elapsed = t0.elapsed();
        println!("10-digit progressive search+resolve+format across 10,005 contacts: {:?}", elapsed);
        assert!(elapsed.as_millis() < 50, "too slow: {:?}", elapsed);
    }

    #[test]
    fn length_prefixed_roundtrip_unicode() {
        let mut payload = String::new();
        let samples = vec![
            ("Demo \"User\"\n🚀", "+919000123456"),
            ("Mom:Home", "09876543210"),
        ];
        for (n, p) in &samples {
            payload.push_str(&format!("{}:{}{}:{}", n.len(), n, p.len(), p));
        }
        let decoded = contact_index::decode_length_prefixed_pairs(&payload);
        assert_eq!(decoded.len(), 2);
        assert_eq!(decoded[0].0, samples[0].0);
        assert_eq!(decoded[0].1, samples[0].1);
        assert_eq!(decoded[1].0, samples[1].0);
    }

    #[test]
    fn dialplan_and_diagnostics() {
        assert_eq!(
            dialplan::format_number("09876543210", "", "<0:91>x."),
            Some("919876543210".to_string())
        );
        assert_eq!(
            dialplan::format_number("9876543210", "", "<:91>x."),
            Some("919876543210".to_string())
        );
        assert_eq!(
            dialplan::format_number("12345", "", "[2-9]xxxxxxxxx"),
            None
        );
        let mos = diagnostics::calculate_mos(1000, 0, 5.0, 20.0);
        assert!(mos > 3.0 && mos <= 4.5, "unexpected mos={}", mos);
        let mos_zero = diagnostics::calculate_mos(0, 0, 10.0, 20.0);
        assert!(mos_zero >= 1.0 && mos_zero < 1.05, "unexpected mos_zero={}", mos_zero);
        let id = diagnostics::jio_identity_json("Pixel-9");
        assert!(id.contains("\"mac\":\"00:00:"));
        assert!(id.contains("\"uuid\":\"00000000-0000-1000-8000-0000"));
        let err = diagnostics::classify_sip_error_json(401, "Unauthorized", true);
        assert!(err.contains("RENEW_JIO"));
        let backoff = diagnostics::compute_backoff_ms(2, 2000, 60000, 503);
        assert!(backoff >= 6000 && backoff <= 10000, "backoff={}", backoff);
    }
}
