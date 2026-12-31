<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/verscall-banner-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="assets/verscall-banner-light.svg">
    <img src="assets/verscall-banner-light.svg" alt="VersCall v1.0.4 — Zero-lag VoIP & HD video calling for Android powered by Rust" width="100%">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/07essi/VersCall/releases/latest"><img alt="Latest Release" src="https://img.shields.io/github/v/release/07essi/VersCall?style=flat-square&color=047857"></a>
  <a href="https://github.com/07essi/VersCall/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/07essi/VersCall/total?style=flat-square&color=007A6E"></a>
  <img alt="Package" src="https://img.shields.io/badge/package-com.vers.call-0f766e?style=flat-square">
  <img alt="Android" src="https://img.shields.io/badge/Android-9--16%20(API%2028--36)-1E8E3E?style=flat-square">
  <img alt="Rust Core" src="https://img.shields.io/badge/Rust-verscall--core%200.2.0-C2410C?style=flat-square">
  <img alt="Tests" src="https://img.shields.io/badge/tests-185%20JVM%20%2B%205%20Rust-047857?style=flat-square">
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-MIT-0369A1?style=flat-square"></a>
</p>

<p align="center">
  <a href="https://07essi.github.io/VersCall/"><b>Live Website</b></a> ·
  <a href="#download--install"><b>Download APK</b></a> ·
  <a href="#architecture--rust-core"><b>Rust Core</b></a> ·
  <a href="#organized-settings-hub"><b>Settings</b></a> ·
  <a href="#screenshots"><b>Screenshots</b></a> ·
  <a href="#build-from-source"><b>Build</b></a> ·
  <a href="CHANGELOG.md"><b>Changelog</b></a>
</p>

> VersCall is an independent, MIT-licensed community app created by [Sanchit Sharma (@07essi)](https://github.com/07essi). It is not affiliated with, endorsed by, or sponsored by Jio, Reliance, Airtel, BSNL, or any telecom provider. Use only with lines and accounts you own or are authorised to use.

---

## What's New in v1.0.4

- **No All files access (`MANAGE_EXTERNAL_STORAGE` removed):** Android 10+ call recordings save directly to `Music/JioCall` via Scoped Storage `MediaStore`, and the startup All-files permission dialog is gone (`WRITE_EXTERNAL_STORAGE maxSdkVersion=29`, `READ_EXTERNAL_STORAGE maxSdkVersion=32`).
- **`GlassScope` Caching & Nav Bar Fix:** Static dot-grid backdrops stay cached across animations while automatically refreshing once when glass elements attach/detach or lack a `contentLayer` — fixing a blank floating nav bar after returning from `Accounts`.
- **Unified Theme & WCAG Contrast:** Replaced hardcoded olive-green colors in `SearchBar`, `Recents`, and `Contacts` with active palette roles, raised card/keypad opacity to stop dot bleed-through, switched `onPrimary` to exact WCAG contrast comparison, and updated `GlassStudioSheet` (`skipPartiallyExpanded = true`, matching theme surface).
- **`Doctor & Settings` Polish & SIP Log Privacy:** Removed duplicate quick-hub row, split inline save banners per card, hid dead `Manage` button on Android 10+ `Recording Folder`, lowered PJSIP log level (`5 → 3`), and redacted auth headers & SIP numbers.
- **Built on `v1.0.3`:** Modular `verscall-core 0.2.0` Rust O(1) dialer (`1.43 ms` / `10,005` contacts), 4-tab Settings hub, and `settings.copy(...)` persistence fix.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/verscall-perf-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="assets/verscall-perf-light.svg">
    <img src="assets/verscall-perf-light.svg" alt="Dialer benchmark comparing v1.0.2 O(N) libphonenumber scan vs v1.0.3 Rust O(1) index at 1.43 ms total across 10,005 contacts" width="100%">
  </picture>
</p>

## Architecture & Rust Core

VersCall uses an honest hybrid stack: **native Rust** for all hot-path non-UI logic, **PJSIP C++** for battle-tested SIP/RTP media, and **Kotlin + Jetpack Compose** for Material 3 Expressive UI, AGSL liquid glass, Android Telecom, and Camera2.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/verscall-arch-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="assets/verscall-arch-light.svg">
    <img src="assets/verscall-arch-light.svg" alt="VersCall Hybrid Architecture: Kotlin Compose UI Shell, verscall-core 0.2.0 Rust JNI, and libpjsua2.so PJSIP C++ Media" width="100%">
  </picture>
</p>

| Rust Module | Responsibility | Wired Into |
| :--- | :--- | :--- |
| `src/phone.rs` | Bidirection stripping, bucket hashing, number matching, instant `90001 23456` as-you-type formatting | `PhoneUtils.kt`, `DialerScreen.kt` |
| `src/contact_index.rs` | Thread-safe `RwLock<ContactIndex>`, 7-digit suffix maps, inverted T9/digit index, lossless UTF-8 sync | `UiModels.kt`, `AppViewModel.kt` |
| `src/dialplan.rs` | Zero-regex, backtracking-safe Linksys/Cisco `<match:replace>` dial plan engine | `DialPlan.kt` |
| `src/diagnostics.rs` | TCP latency probes, ITU-T E-model MOS, deterministic jitter backoff, SIP error classifier, DJB2 MAC/UUID | `ErrorDoctor.kt`, `AutoReconnectManager.kt`, `CallQuality.kt`, `JioRouter.kt` |

## Supported Providers

| Provider | Setup |
| :--- | :--- |
| **JioFiber / AirFiber** | Automatic Wi-Fi router discovery → permanent OTP registration or instant temporary no-OTP mode with auto-renewal |
| **Airtel Xstream Fiber** | Guided preset in **Accounts** (`PCMA/8000/1` prioritized) |
| **BSNL Bharat Fibre** | Guided preset in **Accounts** for FTTH SIP credentials |
| **Generic SIP / PBX** | Asterisk, FreePBX, VoIP.ms, Grandstream, or any custom SIP server with STUN, codecs & dial plan |

## Organized Settings Hub

| Tab | What Lives There |
| :--- | :--- |
| **Doctor** | Health score ring (0–100), `ONT HTTP :8080` & SIP port TCP latency probes, Auto-Reconnect engine, live SIP errors & one-tap auto-fix |
| **Calls** | DND (SIP 486), Call Waiting, Call Forwarding (validated SIP 302), Speaker/Echo/Ringtone, silent WAV Auto-Record (`Music/JioCall` via MediaStore — no All files access needed), Rust Dial Plan |
| **Network** | Manage Accounts shortcut, JioFiber **This Device** (name + Rust MAC) & auto-refresh, valid codec presets, STUN/User-Agent, Remote Landline Gateway (`:8088` + PIN + mDNS) |
| **App** | Display name & Setup Wizard, Dark Mode & Glass Studio (6 live palettes), App Lock (4-digit salted SHA-256 PIN), Background/Boot/Telecom/CallLog sync, live `ON_RESUME` Battery & Lock-screen alert status, SIP Logs & About |

## Download & Install

Prebuilt APKs for **v1.0.4** are built and published on [GitHub Releases](https://github.com/07essi/VersCall/releases/latest) with `SHA256SUMS.txt` (automated builds via [`.github/workflows/release.yml`](.github/workflows/release.yml)).

<!-- DOWNLOADS_TABLE_START -->
| Build | Size | Direct Download | SHA-256 |
| :--- | :---: | :--- | :--- |
| **arm64-v8a** *(recommended)* | 66.1 MiB | [VersCall-v1.0.4-arm64-v8a-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.4/VersCall-v1.0.4-arm64-v8a-debug.apk) | `ed054634726ea737ec0e37c90e98ae5bcbdeafe826f4c9ef5d0c31c0af470a5e` |
| **universal** *(all ABIs)* | 75.0 MiB | [VersCall-v1.0.4-universal-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.4/VersCall-v1.0.4-universal-debug.apk) | `b73e37760cab731b17d16b3c57f3a5cd1b074503b6e3e1cad1eb0fb8ca75286d` |
| **armeabi-v7a** *(32-bit)* | 65.5 MiB | [VersCall-v1.0.4-armeabi-v7a-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.4/VersCall-v1.0.4-armeabi-v7a-debug.apk) | `587bb2f302c56ff0c97def5f212038372cfaaa67c48c44642d00168bab2d3ede` |
| **x86** *(emulators)* | 66.5 MiB | [VersCall-v1.0.4-x86-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.4/VersCall-v1.0.4-x86-debug.apk) | `d4d6571f5b7907d0deb938c3e8cb4bd26ce4bc54e40232651e512ea99c3cfaac` |
<!-- DOWNLOADS_TABLE_END -->

```bash
sha256sum -c SHA256SUMS.txt --ignore-missing
```

## Package & Build Info

| Field | Value |
| :--- | :--- |
| **Package ID (`applicationId`)** | `com.vers.call` |
| **Version** | `1.0.4` (`versionCode = 5`) |
| **Android Support** | Android 9.0+ (`minSdk = 28`, `compileSdk`/`targetSdk = 36`) |
| **UI Stack** | Kotlin `2.3.20` · Jetpack Compose · Material 3 Expressive · AGSL Liquid Glass |
| **Native Cores** | `libverscall_core.so` (`verscall-core 0.2.0`, Rust) + `libpjsua2.so` (PJSIP C++) |
| **Verification** | `185/185` JVM unit tests · `5/5` Rust release tests |
| **License** | [MIT License](LICENSE) |

<sub>Note: the internal Kotlin/JNI namespace (`com.pp.jiocall`) is preserved solely for native `libpjsua2.so` and `libverscall_core.so` symbol bindings. The installed Android package ID is `com.vers.call`.</sub>

## Demo & Screenshots

<p align="center"><img src="verscall-launch-user.gif" alt="VersCall demo walkthrough" width="680"></p>
<p align="center">Full walkthrough with sound: <a href="verscall-demo-user-final.mp4"><b>verscall-demo-user-final.mp4</b></a></p>

| Welcome & Glass | Provider Setup | Dialer (Dark) | Dialer (Light) | Recents |
| :---: | :---: | :---: | :---: | :---: |
| <img src="assets/screenshots/phone/01-welcome-glass.png" alt="Welcome, glass themes and App Lock" width="155"> | <img src="assets/screenshots/phone/02-providers-popup.png" alt="Inline provider setup popup" width="155"> | <img src="assets/screenshots/phone/03-dial-dark.png" alt="Dialer dark glass theme" width="155"> | <img src="assets/screenshots/phone/04-dial-light.png" alt="Dialer light glass theme" width="155"> | <img src="assets/screenshots/phone/05-recents.png" alt="Recents call history" width="155"> |
| **Accounts** | **Connect JioFiber** | **Health Doctor** | **System & VoIP** | **About** |
| <img src="assets/screenshots/phone/06-accounts.png" alt="Accounts screen" width="155"> | <img src="assets/screenshots/phone/07-connect-jiofiber.png" alt="Connect JioFiber screen" width="155"> | <img src="assets/screenshots/phone/08-doctor.png" alt="Rust Health Doctor overview" width="155"> | <img src="assets/screenshots/phone/09-system-voip.png" alt="System native VoIP and gateway" width="155"> | <img src="assets/screenshots/phone/10-about-07essi.png" alt="About VersCall" width="155"> |

<sub>Personal numbers, contacts, router IPs, serials, and MAC addresses are blurred for privacy.</sub>

## Build from Source

```bash
git clone https://github.com/07essi/VersCall.git
cd VersCall

# (Optional) Rebuild native Rust core for all Android ABIs
cd native/verscall-rust
cargo test --release
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86 -o ../../app/src/main/jniLibs build --release
cd ../..

# Run 185 JVM unit tests & build APKs
./gradlew testDebugUnitTest assembleDebug
```

## License & Maintainer

Released under the [MIT License](LICENSE). Built and maintained by [Sanchit Sharma (@07essi)](https://github.com/07essi). Contributions welcome via [Issues](https://github.com/07essi/VersCall/issues) and [Discussions](https://github.com/07essi/VersCall/discussions).

Collaborator: [@agrimsrivats](https://github.com/agrimsrivats).
