# Changelog

## v1.0.4 — 2026-12-31
Privacy, `GlassScope` rendering fixes, unified theming & WCAG contrast, `Doctor & Settings` polish, and refreshed editorial website (`versionCode 5`).

### Privacy & Permissions
- **Removed `MANAGE_EXTERNAL_STORAGE` (All files access):** Android 10+ call recordings now save directly to `Music/JioCall` via Scoped Storage `MediaStore`, with legacy storage permissions capped (`WRITE_EXTERNAL_STORAGE maxSdkVersion=29`, `READ_EXTERNAL_STORAGE maxSdkVersion=32`). Startup All-files permission prompt removed.
- **SIP Log Redaction (`PjsipBackend.kt`):** Lowered PJSIP log level from `5` to `3` and redacted `Authorization`, `Proxy-Authorization`, `WWW-Authenticate`, `P-Preferred-Identity`, and SIP user numbers from logcat output.

### Rendering, Performance & UI Fixes
- **Static `GlassScope` Backdrop Cache + Content Refresh (`GlassBackdrop.kt`, `GlassScope.kt`, `GlassScopeNode.kt`, `GlassElementNode.kt`):** Stopped re-recording the full dot-grid backdrop on every animation frame while automatically forcing a single refresh whenever glass elements attach/detach or lack a `contentLayer` (fixing a blank floating nav bar after returning from `Accounts`).
- **Smoother Navigation Bar (`VersGlassKit.kt`, `MainActivity.kt`):** Removed `mutableStateOf` bounds reads from composition, tightened FAB expansion spring, snapped near-zero merge radius to `0.dp`, disabled ambient dot animation, and aligned the nav accent to `MaterialTheme.colorScheme.primary`.
- **Unified Theme & Contrast (`Theme.kt`, `Components.kt`, `RecentsScreen.kt`, `ContactsScreen.kt`, `DialerScreen.kt`):** Replaced hardcoded olive-green colors with active `MaterialTheme.colorScheme` roles, raised card/keypad alpha (`0.97`/`0.98` and `0.96`/`0.97`) to stop dots bleeding through, bumped action buttons to `44.dp`, and switched `onPrimary` to exact WCAG contrast comparison (`#061A17` vs white).
- **`GlassStudioSheet` & `Doctor & Settings` (`GlassStudioSheet.kt`, `HealthDoctorScreen.kt`):** Enabled full-height `skipPartiallyExpanded = true` sheet matching active surface/backdrop colors (`Contacts` label), removed duplicate quick-hub row, split inline save banners per card, hid the dead `Manage` button on Android 10+ `Recording Folder`, made `Codec order` single-line, and refreshed live permission/gateway status on `ON_RESUME`.

### Website & Docs (`index.html`, `README.md`)
- Rebuilt `index.html` as a clean daylight/dark editorial product page with subtle `MaterialGlass` top pill nav, mobile bottom dock, `Light app | Dark app` screenshot switcher, live Rust-style number formatter strip, animated `0 → 100` Health Doctor ring, filmstrip controls, and verified `v1.0.4` SHA-256 download ledger.
- Added `.nojekyll` for direct static GitHub Pages deployment.

## v1.0.3 — 2026-12-31
Rust Core v0.2.0, zero-lag 10-digit dialer fix, organized 4-tab Settings, and animated website update (`versionCode 4`).

### Performance & Rust Core (`verscall-core 0.2.0`)
- **Modularized Native Rust Core (`native/verscall-rust/src/`):** Split into `phone.rs`, `contact_index.rs`, `dialplan.rs`, and `diagnostics.rs` (pure `std` + `jni`, cross-compiled with `cargo-ndk` into `arm64-v8a` `383K`, `armeabi-v7a` `281K`, and `x86` `417K`).
- **Fixed Long-Number Dialer Lag (`UiModels.kt`, `PhoneUtils.kt`, `DialerScreen.kt`):**
  - Removed the catastrophic O(N) `libphonenumber` linear fallback inside `ContactLookupIndex.resolveContact()` that ran twice per contact on every keystroke once a number reached 6+ digits without an exact bucket match.
  - Replaced with strictly O(1) Rust exact + 7-digit suffix hash maps (and matching Kotlin fallback buckets).
  - Replaced synchronous `PhoneUtils.formatForDisplay()` in `GlassKeypadDeck` with Rust `formatAsYouTypeFast()` (`9000123456` -> `90001 23456` in microseconds) and added smooth font scaling (`28sp` -> `24sp` -> `20sp` -> `17sp`).
  - Added `RwLock<ContactIndex>` inverted T9/digit index in Rust with rarest-digit pruning; 10-digit progressive search + resolve + format across `10,005` contacts benchmarks at **1.43 ms total** in release tests.
  - Deferred `SculptedDialKey` and hero button press scales into `graphicsLayer` so spring animations no longer recompose buttons per frame.
- **Wired Existing & New Rust Modules:** Connected `CallQuality.kt` (`calculateMos`), `AutoReconnectManager.kt` (`classifyErrorJson`, `backoffMs`), `ErrorDoctor.kt` (`classifyErrorJson`, `tcpProbeMs`), `JioRouter.kt` (`jioIdentityJson`), `DialPlan.kt` (`formatDialPlan`), `PhoneUtils.kt`, and `AppViewModel.kt` (`syncToRust = true`).

### Settings & Bug Fixes
- **Critical Data-Loss Fix (`SettingsScreen.kt`):** Replaced `AppSettings(...)` in `buildSettings()` with `settings.copy(...)` so toggling or saving in legacy Settings never wipes `profileName`, `glass*`, `appLock*`, `gateway*`, `telecomEnabled`, `syncSystemCallLog`, `autoReconnect`, `onboardingDone`, or `speedDialNumbers`.
- **Reorganized `Doctor & Settings` (`HealthDoctorScreen.kt`):** Replaced the overcrowded `All | Health | Calling | System` layout with 4 focused tabs: **`Doctor`**, **`Calls`**, **`Network`**, and **`App`**.
  - Added **live `ON_RESUME` permission status rows** for `Music/JioCall` call recording folder, Battery optimization exemption, and Android 14+ Lock-screen full-screen call alerts.
  - Added **This Device** card (name + Rust-computed router MAC) under `Network`.
  - Fixed Call Forwarding toggle validation and codec presets (`AMR-WB/16000/1 ...` / `PCMA/8000/1 ...`).

### Website (`index.html`)
- Added GPU-composited animations (scroll progress bar, staggered reveals, floating ambient glows, animated KPI counters, cursor tilt on hero phones, pipeline flow pulses, bar charts, toast notifications, animated lightbox/FAQ).
- Added **Rust Core & O(1) Lookup** deep-dive, **Interactive 4-Tab Settings Map**, and upgraded the **Live Dialer Lab** with instant formatting, T9 contact suggestions, and simulated timing badge.

## v1.0.2 — 2026-12-30
In-call performance patch (`versionCode 3`, `184` passing JVM unit tests).

### Fixed
- **In-Call Screen Recompositions (`CallScreen.kt`, PR #6):** Deferred `driftPrimaryState`, `driftSecondaryState`, and `heroPulseState` reads from composable root delegation into `drawBehind` and `Canvas`, stopping 60–120fps full-tree recompositions during active and ringing audio calls with no visual change.

## v1.0.1 — 2026-12-30
Performance & responsiveness release fixing dialer typing lag and app-wide rendering overhead (`versionCode 2`, `184` passing JVM unit tests).

### Fixed & Improved
- **Zero-lag Dialer Smart Search (`UiModels.kt`, `DialerScreen.kt`):**
  - Precomputed T9 word prefixes, digit-only keys, formatted display numbers, and guaranteed-unique `LazyColumn` keys inside `ContactLookupIndex` (built on `Dispatchers.Default`), replacing synchronous per-keypress `SmartDial.search()` calls that invoked `libphonenumber` and allocated unused `AnnotatedString`s on the main thread.
  - Added early-exit `ContactLookupIndex.searchDial(query, limit)` and async `Dispatchers.Default` filtering for large contact lists (`> 400`).
  - Made `ContactLookupIndex.precomputedMatchesLight` / `precomputedMatchesDark` lazy to eliminate redundant background work on contact syncs.
  - Fixed duplicate-contact crash risk in `QuickContactsPane` by using unique precomputed keys and `contentType`.
  - Fixed `pasteFromClipboard()` to guard empty clipboard items and use `extractDialableFromClipboard()` (preserving `tel:` stripping and SIP URIs).
  - Memoized dialpad key callbacks and shapes, removed unnecessary `combinedClickable` long-press detection from keys without long-press actions (`2`–`9`, `*`, `#`), and tightened press springs (`dampingRatio = 0.72f`, `stiffness = 880f`) for crisp rapid dialing.
- **App-wide Rendering & Startup Performance (`MainActivity.kt`, `VersGlassKit.kt`, `dev.supergooey.materialglass`):**
  - Decoupled `GlassScope` from `Scaffold` / `HorizontalPager` so the floating navigation bar keeps full AGSL liquid-glass refraction over the dot-grid backdrop without re-recording the entire screen or re-running the chained blur+refraction shader on every dialpad tap and list scroll.
  - Skipped composing `GlassScope` during full-screen audio/video calls to free GPU offscreen layers.
  - Changed `HorizontalPager` `beyondViewportPageCount` from `3` to `0` so offscreen tabs stop consuming CPU/recomposition on launch and `HealthDoctorScreen` only runs its network scan when opened.
  - Batched `VersAmbientBackdrop` and `VersDotGridBackdrop` dot rendering with `drawWithCache` + a single `drawPoints` call instead of ~800 per-frame `drawCircle` calls.
  - Cached uniform arrays and `RenderEffect` instances in `GlassBatchRenderer` / `GlassShader` / `GlassBackdrop`, and skipped redundant `GlassScope.invalidate()` calls in `GlassElementNode.onGloballyPositioned()` when layout bounds are unchanged.
- **Scroll, List & In-Call DTMF Polish (`ContactAvatar.kt`, `RecentsScreen.kt`, `ContactsScreen.kt`, `ToneGenerator.kt`, `SipEngine.kt`):**
  - Memoized `AvatarCache` lookups in `ContactAvatar` per `uriKey`.
  - Removed wasted initial synchronous list filtering for large Recents/Contacts lists (`> 400`).
  - Moved local DTMF `android.media.ToneGenerator` allocation/playback off the main thread and out of `SipEngine.lock` onto a dedicated daemon executor.
- **Tests:** Added `UiIndexTest.searchDialMatchesT9VariantsAndGeneratesUniqueKeys` covering duplicate keys, T9 prefix hits, trunk/country variants, limit capping, and bare `+` ordering (`184/184` passing).

## v1.0.0 — 2026-12-29
- Initial public release of **VersCall** (`com.vers.call`, `versionCode 1`, Android 9–16 / API 28–36) by **Sanchit Sharma (@07essi)** (`https://github.com/07essi`).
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
