# Contributing to VersCall

Thanks for checking out **VersCall** (`com.vers.call`)! Bug reports, documentation fixes, provider compatibility notes, and pull requests are all welcome.

## Ways to Help

- **Questions & setup help:** Start a thread in [GitHub Discussions](https://github.com/07essi/VersCall/discussions).
- **Bug reports & feature requests:** Open an issue in [GitHub Issues](https://github.com/07essi/VersCall/issues) using the bug report template.
- **Code & docs PRs:** Fork the repo, create a short-lived branch, and open a pull request against `main`.

## Local Setup

Requirements: **JDK 21**, **Android SDK 36**, and Gradle via `./gradlew`. Prebuilt `libpjsua2.so` and `libverscall_core.so` binaries for `arm64-v8a`, `armeabi-v7a`, and `x86` are already included in `app/src/main/jniLibs/`.

```bash
git clone https://github.com/07essi/VersCall.git
cd VersCall
chmod +x gradlew

# Run unit tests (183 JVM tests; excludes live-router RouterHttpTest.kt)
./gradlew testDebugUnitTest

# Build per-ABI + universal debug APKs
./gradlew assembleDebug
```

If you modify the optional Rust core under `native/verscall-rust/`, install Rust with the Android NDK (`cargo-ndk`) and rebuild for `arm64-v8a`, `armeabi-v7a`, and `x86` (`i686-linux-android`).

## Pull Request Checklist

- Keep changes focused on one fix or feature.
- Do **not** commit phone numbers, contacts, router IPs, serial numbers, MAC addresses, SIP credentials, `local.properties`, `.env`, or signing keystores.
- Blur personal details before attaching screenshots or logs.
- Run `./gradlew testDebugUnitTest` and verify UI changes in both **Light** and **Dark** themes when applicable.
- Note that internal Kotlin/JNI package names (`com.pp.jiocall`) must stay unchanged to preserve existing `libpjsua2.so` and `libverscall_core.so` symbol bindings.

## License

By contributing, you agree that your contributions will be licensed under the repository's [MIT License](LICENSE).
