<p align="center"><img src="assets/logo.png" alt="VersCall logo" width="120"></p>
<h1 align="center">VersCall</h1>
<p align="center"><b>Liquid-glass VoIP &amp; HD video calling for Android — your fiber landline, in your pocket.</b></p>
<p align="center">Created &amp; maintained by <a href="https://github.com/07essi"><b>Sanchit Sharma (@07essi)</b></a></p>
<p align="center">
  <a href="https://github.com/07essi/VersCall/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/07essi/VersCall?color=2ea44f"></a>
  <a href="https://github.com/07essi/VersCall/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/07essi/VersCall/total?color=2ea44f"></a>
  <img alt="Package" src="https://img.shields.io/badge/package-com.vers.call-0f766e">
  <img alt="Android" src="https://img.shields.io/badge/Android-9%2B%20(API%2028--36)-3DDC84">
  <img alt="Rust core" src="https://img.shields.io/badge/Rust-verscall--core%200.1.0-DEA584">
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-MIT-38bdf8"></a>
</p>
<p align="center">
  <a href="https://07essi.github.io/VersCall/">Website</a> ·
  <a href="#download--install">Download APK</a> ·
  <a href="#package--build-info">Package Info</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#build-from-source">Build</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="#credits--contributions">Credits</a>
</p>
<p align="center"><img src="verscall-launch-user.gif" alt="VersCall demo walkthrough" width="720"></p>

> VersCall is an independent, community-built app. It is not affiliated with, endorsed by, or sponsored by Jio, Reliance, Airtel, BSNL, or any other provider named here. All provider names and trademarks belong to their respective owners. Use it only with lines and accounts you own or are authorised to use.

## Supported Providers

| Provider | How you connect |
| :--- | :--- |
| **JioFiber / AirFiber** | Automatic router discovery on your Wi-Fi, then permanent OTP registration or temporary no-OTP mode with auto-renewal |
| **Airtel** | Guided setup from the **Accounts** screen with your SIP details |
| **BSNL** | Guided setup from the **Accounts** screen with your SIP details |
| **Any generic SIP provider** | Add the SIP account manually with your own server, username, and password |

## Package & Build Info

| Field | Value |
| :--- | :--- |
| **App Name** | VersCall |
| **Package ID (`applicationId`)** | `com.vers.call` |
| **Version** | `1.0.0` (`versionCode = 1`) |
| **Android Support** | Android 9.0+ (`minSdk = 28`, `compileSdk` / `targetSdk = 36`) |
| **UI Stack** | Kotlin `2.3.20` · Jetpack Compose BOM `2024.12.01` · Material 3 `1.3.1` |
| **Native Cores** | `libpjsua2.so` (PJSIP) + `libverscall_core.so` (`verscall-core 0.1.0`, Rust) |
| **Build Tooling** | Gradle `8.11.1` · AGP `8.10.1` · JDK `21` |
| **Supported ABIs** | `arm64-v8a`, `armeabi-v7a`, `x86`, `universal` |
| **Unit Tests** | `183` tests (`./gradlew testDebugUnitTest`, excludes live-router `RouterHttpTest.kt`) |
| **License** | [MIT License](LICENSE) |

<sub>Note: the internal Kotlin/JNI namespace (`com.pp.jiocall`) is kept unchanged solely to preserve existing native `libpjsua2.so` and `libverscall_core.so` symbol bindings. The user-facing Android package installed on devices is always `com.vers.call`.</sub>

## Download & Install

Prebuilt APKs for **v1.0.0** are published on [GitHub Releases](https://github.com/07essi/VersCall/releases/tag/v1.0.0) and verified with [`SHA256SUMS.txt`](https://github.com/07essi/VersCall/releases/download/v1.0.0/SHA256SUMS.txt):

| Build | Size | Direct download | SHA-256 |
| :--- | :---: | :--- | :--- |
| **arm64-v8a** *(recommended)* | 65.9 MiB | [VersCall-v1.0.0-arm64-v8a-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-arm64-v8a-debug.apk) | `c68a5fd165fd843f9d374094b9b94b72accd6ecb0d71f47a7efd4407d68773c3` |
| **Universal** *(if unsure)* | 74.9 MiB | [VersCall-v1.0.0-universal-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-universal-debug.apk) | `e99c472916043ecd54ab254433bd8255277bd1805e966fb62ac9c7e7c3c9fdc4` |
| **armeabi-v7a** *(older 32-bit)* | 65.3 MiB | [VersCall-v1.0.0-armeabi-v7a-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-armeabi-v7a-debug.apk) | `9dbcbc8e82e8d01831fb0362e9658161f2794d73683f2c87b8cfbc556bd09bb2` |
| **x86** *(emulators & x86)* | 66.3 MiB | [VersCall-v1.0.0-x86-debug.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-x86-debug.apk) | `a417fe73f27a9013a48d2bf110fa7bcaa6b0d9e66c92c592914caf8fcab932a7` |

1. Download the APK matching your device (`arm64-v8a` for most modern phones, or **Universal** if unsure).
2. Optionally verify its checksum against [`SHA256SUMS.txt`](https://github.com/07essi/VersCall/releases/download/v1.0.0/SHA256SUMS.txt):
   ```bash
   sha256sum -c SHA256SUMS.txt --ignore-missing
   ```
3. Install the APK, open VersCall, pick your liquid-glass theme, and optionally enable the 4-digit **App Lock**.
4. Connect your line from **Accounts** — JioFiber/AirFiber auto-discovery, Airtel, BSNL, or a manual SIP account.

> **Release build note:** All four `VersCall-v1.0.0-<abi>-debug.apk` files are built automatically from clean source by [`.github/workflows/release.yml`](.github/workflows/release.yml) (`183` tests green). Original `VersCall-v1.0.0-<abi>.apk` builds are also preserved on the release and verified in `SHA256SUMS.txt`. Signed `-release.apk` builds publish automatically when keystore secrets are configured.

Full demo video with sound: [verscall-demo-user-final.mp4](verscall-demo-user-final.mp4)

## Screenshots

| Welcome & Glass Themes | Provider Popup | Dialer (Dark) | Dialer (Light) | Recents |
| :---: | :---: | :---: | :---: | :---: |
| <img src="assets/screenshots/phone/01-welcome-glass.png" alt="Welcome, glass themes and App Lock" width="160"> | <img src="assets/screenshots/phone/02-providers-popup.png" alt="Inline provider setup popup" width="160"> | <img src="assets/screenshots/phone/03-dial-dark.png" alt="Dialer dark glass theme" width="160"> | <img src="assets/screenshots/phone/04-dial-light.png" alt="Dialer light glass theme" width="160"> | <img src="assets/screenshots/phone/05-recents.png" alt="Recents call history" width="160"> |
| **Accounts** | **Connect JioFiber** | **Health Doctor** | **System & VoIP** | **About & Shortcuts** |
| <img src="assets/screenshots/phone/06-accounts.png" alt="Accounts screen" width="160"> | <img src="assets/screenshots/phone/07-connect-jiofiber.png" alt="Connect JioFiber screen" width="160"> | <img src="assets/screenshots/phone/08-doctor.png" alt="Rust Health Doctor overview" width="160"> | <img src="assets/screenshots/phone/09-system-voip.png" alt="System native VoIP and gateway" width="160"> | <img src="assets/screenshots/phone/10-about-07essi.png" alt="About VersCall and shortcuts" width="160"> |

<sub>Personal numbers, contacts, router IPs, serials, and MAC addresses in the screenshots above are blurred for privacy.</sub>

## Features

- **Dialer, Recents & Contacts** — smart dialling, call-history filters, and contact quick actions in one calling surface.
- **HD Audio & Video Calling** — PJSIP calling engine (`libpjsua2.so`) with foreground call services, Bluetooth audio routing, and call recording support.
- **Connect JioFiber / AirFiber** — automatic router discovery on Wi-Fi with permanent OTP or temporary auto-renewing no-OTP registration.
- **Accounts & Auto-Deduplication** — clean account management across JioFiber, AirFiber, Airtel, BSNL, and manual SIP with live registration status dots and duplicate-entry cleanup.
- **Rust Health Doctor (`verscall-core 0.1.0`)** — native TCP latency probes, ITU-T E-model MOS estimator, live health score, full scan, and automatic reconnect organized under **All · Health · Calling · System**.
- **Native Android Telecom** — registers as a system VoIP `PhoneAccount`, with **Default Dialer**, **Battery**, **Notifications**, **App Info & Perms**, and **Call Log Sync** shortcuts.
- **Remote Landline Gateway** — optional local HTTP REST API (`:8088`) with mDNS discovery (`_verscall._tcp`).
- **Liquid-Glass UI & Themes** — Material 3 Expressive shell with six live palettes (**Green**, **Blue**, **Purple**, **Coral**, **Pink**, **Teal**), instant Light/Dark switching, optional refraction shader, and a static DotGrid stage (`0.0%` idle CPU).
- **App Lock** — optional 4-digit salted SHA-256 PIN protecting calls and contacts (auto re-locks on background without blocking active or incoming calls).

## How Provisioning Works

1. **Discovery** — on JioFiber or AirFiber Wi-Fi, VersCall locates the router and reads provisioned line details.
2. **Registration** — choose permanent mode (single OTP) or temporary no-OTP mode with automatic credential renewal.
3. **Calling account** — the line registers with Android Telecom so calls behave like a native phone line.
4. **Health checks** — the Rust core continuously probes reachability and reconnects automatically if registration drops.

For Airtel, BSNL, or any other SIP provider, add the account directly from the **Accounts** screen.

## Repository Structure

```text
VersCall/
├── app/                         # Android app (com.vers.call), Compose UI, Telecom, PJSIP, jniLibs
├── native/verscall-rust/        # Native Rust core (verscall-core 0.1.0 -> libverscall_core.so)
├── test-sip/                    # Local Python SIP/ONT mock servers & smoke test script
├── assets/                      # Logo and privacy-blurred screenshots
├── .github/workflows/release.yml# GitHub Actions CI for unit tests, debug & signed release APKs
├── index.html                   # GitHub Pages landing site (07essi.github.io/VersCall)
├── CHANGELOG.md                 # Release notes
├── LICENSE                      # MIT License
├── verscall-demo-user-final.mp4 # Full demo walkthrough video with audio
└── verscall-launch-user.gif     # Short looping walkthrough GIF
```

## Build from Source

Requirements: **JDK 21**, **Android SDK 36**, and Gradle (via `./gradlew`). Prebuilt `libverscall_core.so` and `libpjsua2.so` binaries for `arm64-v8a`, `armeabi-v7a`, and `x86` are already included in `app/src/main/jniLibs/`.

```bash
git clone https://github.com/07essi/VersCall.git
cd VersCall
chmod +x gradlew

# Run unit tests (183 JVM tests)
./gradlew testDebugUnitTest

# Build per-ABI + universal debug APKs
./gradlew assembleDebug
```

Generated APKs appear under `app/build/outputs/apk/debug/`.

To rebuild the optional Rust core (`native/verscall-rust/`), install Rust with the Android NDK (`cargo-ndk`) and target `arm64-v8a`, `armeabi-v7a`, and `x86` (`i686-linux-android`).

### Automated Signed Releases (CI)

Tagging a commit as `v*` (or running the workflow manually from GitHub Actions) triggers [`.github/workflows/release.yml`](.github/workflows/release.yml), which runs unit tests, builds all ABIs + universal APKs, generates `SHA256SUMS.txt`, and publishes a GitHub Release. To enable signed release APKs automatically, configure these repository secrets:

- `RELEASE_KEYSTORE_BASE64`
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

## Permissions

VersCall only requests permissions required for VoIP calling, contacts, local router discovery, and call notifications — credentials stay on your device:

- **Audio, Camera & Bluetooth** — HD voice/video calls and headset routing.
- **Phone, Call Phone & Manage Own Calls** — native Android Telecom calling-account integration.
- **Contacts & Call Log** — caller lookup, dialer quick actions, and optional system call-log sync.
- **Local Network, Wi-Fi & Internet** — router discovery on your LAN and SIP signaling.
- **Notifications, Full-Screen Intent & Foreground Services** — reliable incoming and ongoing call UI.
- **Battery Optimization Exemption** *(optional)* — keeps SIP registration alive in the background.
- **Storage / Audio Media** *(optional)* — saving local call recordings.

## FAQ

**Is VersCall an official Jio / Airtel / BSNL app?**  
No. VersCall is an independent community project and is not affiliated with any telecom provider.

**What is the Android package ID?**  
`com.vers.call` (`v1.0.0`).

**Which APK should I download?**  
`arm64-v8a` works on most modern Android phones. Pick **Universal** if you are unsure.

**Do I need an OTP for JioFiber?**  
Only for permanent registration. Temporary no-OTP mode works without an OTP and renews automatically.

**Where are my credentials stored?**  
Locally on your device (`android:allowBackup="false"`). VersCall does not upload your SIP credentials to any VersCall server.

**Why might Android show an "unverified app" / unknown source warning on sideload?**  
Sideloaded community debug APKs are not distributed through Google Play. You can verify the APK checksum against [`SHA256SUMS.txt`](https://github.com/07essi/VersCall/releases/download/v1.0.0/SHA256SUMS.txt) or build and sign VersCall yourself from this repository.

## License

VersCall is released under the **MIT License** — see [LICENSE](LICENSE). Provider names describe compatibility only; trademarks belong to their respective owners.

## Credits & Contributions

- **Creator & Maintainer:** [Sanchit Sharma (@07essi)](https://github.com/07essi)

Contributions, bug reports, and pull requests are welcome via [GitHub Issues](https://github.com/07essi/VersCall/issues).

---

## More Projects by [@07essi](https://github.com/07essi)

| Project | Description | Release |
|---|---|---|
| [Vers-Spotify](https://github.com/07essi/Vers-Spotify) | Customized GPL-3.0 fork of BitChord (`com.music.vers`) with Rust core & Discord VR status | [v1.10.1](https://github.com/07essi/Vers-Spotify/releases/tag/v1.10.1) |
| [MetaLens](https://github.com/07essi/MetaLens) | Android camera HUD & EXIF/XMP metadata studio for smart-glasses captures | [v1.0.0](https://github.com/07essi/MetaLens/releases/tag/v1.0.0) |
| [VersMusic](https://github.com/07essi/VersMusic) | Spotify OAuth PKCE desktop & web player with PipeWire audio & LRCLIB lyrics | [v1.0.0](https://github.com/07essi/VersMusic/releases/tag/v1.0.0) |
| [VersBot](https://github.com/07essi/VersBot) | Discord In-App Activity & music bot with WebSocket party sync | [v1.0.0](https://github.com/07essi/VersBot/releases/tag/v1.0.0) |
| [discord-rpc-suite](https://github.com/07essi/discord-rpc-suite) | Zero-dependency Node.js Discord Rich Presence web studio & CLI | [v1.0.0](https://github.com/07essi/discord-rpc-suite/releases/tag/v1.0.0) |
| [jio-pc-dialer](https://github.com/07essi/jio-pc-dialer) | Linux C++/Qt & Python JioFiber LAN SIP landline dialer | [v1.0.0](https://github.com/07essi/jio-pc-dialer/releases/tag/v1.0.0) |
| [chess-mcp](https://github.com/07essi/chess-mcp) | MCP server & Chrome/Brave MV3 extension for Chess.com & Lichess | [v1.0.0](https://github.com/07essi/chess-mcp/releases/tag/v1.0.0) |
