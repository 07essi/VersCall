# Changelog

## v1.0.0 — 2026-12-29
- Initial public release of **VersCall** (`com.vers.call`, `versionCode 1`, Android 9–16 / API 28–36) by **Sanchit Sharma (@07essi)** (`https://github.com/07essi`), with engineering assistance from **Gemini (Google)**.
- Full Android (Kotlin `2.3.20`, Jetpack Compose, Material 3 `1.3.1`, PJSIP) and native Rust core (`verscall-core 0.1.0`) source code published alongside `.github/workflows/release.yml` for automated Debug & Signed Release CI builds.
- `183` passing JVM unit tests (`./gradlew testDebugUnitTest`, excluding live-router `RouterHttpTest.kt`).
- Per-ABI + universal debug APKs published on GitHub Releases with `SHA256SUMS.txt`:
  - `VersCall-v1.0.0-arm64-v8a.apk` (`65.8 MiB`)
  - `VersCall-v1.0.0-universal.apk` (`74.7 MiB`)
  - `VersCall-v1.0.0-armeabi-v7a.apk` (`65.2 MiB`)
  - `VersCall-v1.0.0-x86.apk` (`66.3 MiB`)
- Expressive Material 3 + Liquid-Glass UI with 6 live palettes (`Green`, `Blue`, `Purple`, `Coral`, `Pink`, `Teal`), Light/Dark toggle, optional refraction shader, and static DotGrid stage (`0.0%` idle CPU).
- First-launch setup flow combining display name, **Choose your Glass**, **App Lock** (4-digit salted SHA-256 PIN), and inline JioFiber / AirFiber / Airtel / BSNL / SIP setup.
- Organized **Doctor & Settings** hub (`All` | `Health` | `Calling` | `System`) with TCP latency probes, ITU-T E-model MOS scoring, auto-reconnect, **Calling Accounts**, **Default Dialer**, **Battery**, **Notifications**, and **App Info & Perms** shortcuts.
- Optional **Remote Landline Gateway** (HTTP REST API `:8088` + mDNS `_verscall._tcp`).
- Redesigned **Accounts**, **Account Editor**, and **Connect JioFiber / AirFiber** screens with automatic router-account deduplication.
- Custom emerald liquid-glass adaptive, round, monochrome, and legacy launcher icons.
- Removed unused `REQUEST_INSTALL_PACKAGES` permission.
- Updated `README.md`, `index.html` (`https://07essi.github.io/VersCall/`), package metadata, release notes, and credits.
