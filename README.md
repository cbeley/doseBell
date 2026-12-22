# DoseBell

A clean, minimalist, open-source Android prescription reminder app. No ads, no accounts, no tracking, no mood diaries — just reliable reminders that stay pinned until you confirm you took your dose.

## Features

- **Simple prescription setup**: Enter a prescription name, optional amount/dosage (e.g., `300 mg` or leave blank), and frequency (`Daily`, multiple times per day, `Specific days`, or `Every X hours`).
- **Optional NIH RxTerms autocomplete**: Powered by the free, keyless [NIH NLM ClinicalTables RxTerms v3 API](https://clinicaltables.nlm.nih.gov/apidoc/rxterms/v3/doc.html) for drug names and quick-tap strength chips — with full manual entry and a Settings toggle for 100% offline use.
- **Persistent notifications built for modern Android (Android 14+)**:
  - **Anti-swipe re-pinning**: Uses `setOngoing(true)` + a `deleteIntent` receiver so accidentally swiping a notification away while unlocked silently re-pins it until you explicitly confirm or snooze.
  - **Fast Mode (default)**: Direct **Taken** and **Snooze** buttons right in the notification shade, with an 8-second **Undo** option.
  - **Slide-to-Confirm Mode (optional)**: Switch in Settings to require a deliberate horizontal slide on a lock-screen confirmation card so sleepy taps never clear a dose accidentally.
  - **Periodic gentle nag**: Configurable repeat chime (`Off`, `10m`, `15m`, `30m`) until confirmed.
  - **Doze & reboot resilient**: Uses `AlarmManager.setAlarmClock()` plus a `BOOT_COMPLETED` / `TIMEZONE_CHANGED` rescheduler.
- **Zero tracking**: DoseBell does not store intake history, adherence charts, analytics, or cloud data. Everything lives locally on your device.

## Installing

Download the latest APK from the [Releases](https://github.com/cbeley/doseBell/releases) page and install it on Android 8.0+ (API 26+).

## Building Locally

Requires JDK 17+ and the Android SDK (API 35).

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions Releases & Signing

- **CI (`.github/workflows/ci.yml`)**: Runs unit tests and uploads a debug APK artifact on every push and PR to `main`.
- **Release (`.github/workflows/release.yml`)**: Triggered when pushing a version tag (`git tag v0.1.0 && git push origin v0.1.0`) or manually from the **Actions** tab.
  - Out of the box, release APKs build cleanly and attach `DoseBell-vX.Y.Z.apk` + `SHA256SUMS.txt` to a GitHub Release.
  - To sign releases with your own permanent Android release keystore, add four repository secrets in **Settings → Secrets and variables → Actions**:
    - `KEYSTORE_BASE64` (`base64 -w0 release.jks`)
    - `KEYSTORE_PASSWORD`
    - `KEY_ALIAS`
    - `KEY_PASSWORD`

## License

MIT License — see [LICENSE](LICENSE).
