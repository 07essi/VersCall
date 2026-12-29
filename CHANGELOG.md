# Changelog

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
