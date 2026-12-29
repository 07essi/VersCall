# Changelog

## v1.0.0 — 2026-12-29
- Initial release by **07essi** (`https://github.com/07essi`).
- Full Android + Rust (`verscall-core 0.1.0`) source code included alongside `.github/workflows/release.yml` for automated Debug & Signed Release CI builds.
- Per-ABI + universal debug APKs (`arm64-v8a`, `armeabi-v7a`, `x86`, `universal`) with `SHA256SUMS.txt`.
- Expressive Material 3 + Liquid Glass UI with 6 live palettes (`Green`, `Blue`, `Purple`, `Coral`, `Pink`, `Teal`), Light/Dark toggle, and static DotGrid stage (`0.0%` idle CPU).
- First-launch popup combining Name, **Choose your Glass**, **App Lock** (4-digit SHA-256 PIN), and inline JioFiber/AirFiber/Airtel/BSNL/SIP setup.
- Organized **Doctor & Settings** hub (`All` | `Health` | `Calling` | `System`) with **Calling Accounts**, **Default Dialer**, **Battery**, **Notifications**, and **App Info & Perms** shortcuts.
- Redesigned **Accounts**, **Account Editor**, and **Connect JioFiber / AirFiber** screens with automatic router-account deduplication.
- Custom emerald liquid-glass adaptive, round, and legacy launcher icons.
- Removed unused `REQUEST_INSTALL_PACKAGES` permission.
