<p align="center"><img src="assets/logo.png" alt="VersCall logo" width="120"></p>
<h1 align="center">VersCall</h1>
<p align="center"><b>Liquid-glass VoIP calling for Android — your fiber landline, in your pocket.</b></p>
<p align="center">Built by <a href="https://github.com/07essi">Sanchit Sharma (@07essi)</a></p>
<p align="center"><a href="https://github.com/07essi/VersCall/releases"><img alt="Release" src="https://img.shields.io/github/v/release/07essi/VersCall"></a> <a href="https://github.com/07essi/VersCall/releases"><img alt="Downloads" src="https://img.shields.io/badge/downloads-v1.0.0-2ea44f"></a> <img alt="Android" src="https://img.shields.io/badge/Android-9%2B-3DDC84"> <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Android-7F52FF"></p>
<p align="center"><a href="https://07essi.github.io/VersCall/">Website</a> · <a href="#download--install">Download APK</a> · <a href="#features">Features</a> · <a href="#how-provisioning-works">How it works</a> · <a href="#faq">FAQ</a></p>
<p align="center"><img src="verscall-launch-user.gif" alt="VersCall demo walkthrough" width="720"></p>

> VersCall is an independent, community-built app. It is not affiliated with, endorsed by, or sponsored by Jio, Reliance, Airtel, BSNL, or any other provider named here. All provider names and trademarks belong to their respective owners. Use it only with lines and accounts you own or are authorised to use.

## Works with JioFiber, AirFiber, Airtel, BSNL & any SIP

| Provider | How you connect |
| :--- | :--- |
| **JioFiber / AirFiber** | Auto router discovery on your Wi-Fi, then permanent OTP registration or temporary no-OTP mode |
| **Airtel** | Guided account setup from the Accounts screen |
| **BSNL** | Guided account setup from the Accounts screen |
| **Any generic SIP provider** | Add the SIP account manually with your own server details |

## Why VersCall
- **Native Android Telecom integration** — real VoIP calling account, default-dialer options, system shortcuts.
- **Rust health doctor** — native Rust core, live health score, full scan, automatic reconnect.
- **Liquid-glass design** — six live glass themes with dark/light preview.
- **Private by design** — 4-digit App Lock, credentials stay on your device.

## Download & Install
| Build | Direct download |
| :--- | :--- |
| arm64-v8a (most modern phones) | [VersCall-v1.0.0-arm64-v8a.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-arm64-v8a.apk) |
| Universal | [VersCall-v1.0.0-universal.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-universal.apk) |
| armeabi-v7a | [VersCall-v1.0.0-armeabi-v7a.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-armeabi-v7a.apk) |
| x86 | [VersCall-v1.0.0-x86.apk](https://github.com/07essi/VersCall/releases/download/v1.0.0/VersCall-v1.0.0-x86.apk) |

1. Download the APK for your phone (arm64-v8a for most modern devices, or Universal if unsure).
2. Install it, open VersCall, pick a glass theme, and set your App Lock.
3. Connect your line from Accounts — JioFiber/AirFiber auto-discovery, or Airtel, BSNL, or a manual SIP account.

Full demo video with sound: [verscall-demo-user-final.mp4](verscall-demo-user-final.mp4)

## Screenshots

| Welcome & App Lock | Health Doctor | Native VoIP |
| :---: | :---: | :---: |
| <img src="assets/screenshots/01-welcome-glass-applock.png" alt="Welcome, glass themes and App Lock" width="240"> | <img src="assets/screenshots/02-doctor-overview.png" alt="Rust Health Doctor overview" width="240"> | <img src="assets/screenshots/03-system-native-voip.png" alt="System native VoIP calling" width="240"> |
| **Accounts** | **Connect JioFiber** | **About** |
| <img src="assets/screenshots/04-accounts.png" alt="Accounts" width="240"> | <img src="assets/screenshots/05-connect-jiofiber.png" alt="Connect JioFiber" width="240"> | <img src="assets/screenshots/07-about-07essi.png" alt="About VersCall by 07essi" width="240"> |

## Features
- **Dialer, recents, and contacts** — smart dialling, call history filters, contact quick actions.
- **Providers and accounts** — clean account management with live status dots.
- **Connect JioFiber / AirFiber** — auto router discovery; permanent OTP or temporary no-OTP registration.
- **Health Doctor** — native Rust diagnostics, live health score, full scan, smart auto-reconnect.
- **Native Telecom** — Android calling-account registration and default-dialer support.
- **Glass themes** — six liquid-glass palettes with instant dark/light switching.
- **App Lock** — 4-digit PIN protection.

## How provisioning works
1. **Discovery** — on JioFiber/AirFiber Wi-Fi, VersCall finds the router and reads provisioned line details.
2. **Registration** — permanent mode with one OTP, or temporary no-OTP mode with automatic renewal.
3. **Calling account** — the line registers with Android Telecom like a native phone line.
4. **Health checks** — the Rust doctor probes the line and reconnects automatically.

For Airtel, BSNL, or any other SIP provider, add the account from the Accounts screen.

## FAQ
**Is VersCall an official Jio/Airtel/BSNL app?** No, it is an independent community project.
**Which APK should I download?** arm64-v8a for most modern phones, Universal if unsure.
**Do I need OTP for JioFiber?** Only for permanent registration; temporary no-OTP mode renews automatically.
**Where are my credentials stored?** On your device.

## Permissions
Microphone and phone/call access for calls, contacts for dialer actions, notifications for incoming calls, and local-network access to discover your router.

## License
VersCall is released under the MIT License — see [LICENSE](LICENSE). Provider names describe compatibility only; trademarks belong to their owners.

## Credits
VersCall is created and maintained by Sanchit Sharma (@07essi).

Built with help from Claude (Anthropic) and Alya.
