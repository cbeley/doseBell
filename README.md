<p align="center">
  <img src="docs/logo.png" alt="DoseBell Logo" width="128" height="128" />
</p>

<h1 align="center">DoseBell</h1>

<p align="center">
  <strong>A clean, ad-free, open-source Android prescription reminder app that works great on your phone and Pixel Watch.</strong>
</p>

<p align="center">
  <a href="https://github.com/cbeley/doseBell/actions/workflows/ci.yml"><img src="https://github.com/cbeley/doseBell/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <a href="https://github.com/cbeley/doseBell/releases"><img src="https://img.shields.io/github/v/release/cbeley/doseBell?color=0F766E&label=Release" alt="Latest Release" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0F766E.svg" alt="MIT License" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-0F766E.svg" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Wear%20OS-Pixel%20Watch%20Ready-0F766E.svg" alt="Wear OS Ready" />
</p>

---

## Why DoseBell?

Most medication reminder apps start simple and slowly fill up with ads, accounts, paywalls, mood diaries, and health-tracking clutter. **DoseBell** does one job cleanly and reliably:

1. Tell it your prescription, an optional dosage/amount, and when you take it.
2. When it's time, it alerts your **Android phone** and **Pixel Watch / Wear OS watch** and stays pinned until you explicitly confirm **Taken** or **Snooze**.
3. **Zero tracking.** No intake logs, no adherence charts, no cloud sync, no accounts, no analytics, and no ads.

---

## Screenshots

### Phone & Pixel Watch Alerts

<p align="center">
  <img src="docs/screenshots/watch_and_alert.png" alt="DoseBell Android Lock Screen and Pixel Watch Wear OS Notification" width="760" />
</p>

### App Screens

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/home_due.png" alt="DoseBell Home Screen with Due Now Card" width="240" /><br />
      <strong>Home &amp; Due Now</strong><br />
      <sub>Clean daily schedule with prominent Due Now card and one-tap confirmation.</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/add_autocomplete.png" alt="Add Prescription with NIH RxTerms Autocomplete" width="240" /><br />
      <strong>Quick Add + RxTerms</strong><br />
      <sub>Optional NIH drug autocomplete &amp; strength chips, or plain manual entry.</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/settings.png" alt="DoseBell Reminder Settings" width="240" /><br />
      <strong>Flexible Safeguards</strong><br />
      <sub>Fast Mode or Slide-to-Confirm, Wear OS alerts, anti-swipe re-pinning, and nag interval.</sub>
    </td>
  </tr>
</table>

---

## What It Does

* **Fast Prescription Setup**: Add a prescription name (e.g., `Allopurinol`), an **optional** amount (`300 mg`, `1 tablet`, or leave blank), and your schedule:
  * **Daily** (once, twice, or up to 6 times per day)
  * **Specific days of the week** (e.g., `Mon, Wed, Fri`)
  * **Every X hours** (`4h`, `6h`, `8h`, `12h`)
* **Free Keyless Drug Autocomplete (Optional)**: Queries the public [NIH NLM ClinicalTables RxTerms v3 API](https://clinicaltables.nlm.nih.gov/apidoc/rxterms/v3/doc.html) as you type and surfaces common strengths/forms as one-tap optional chips. Typing any custom text always works, and you can toggle autocomplete off in Settings for 100% offline use.
* **First-Class Pixel Watch & Wear OS Experience**:
  * Bridges reminder alerts directly to your paired smartwatch with DoseBell's icon and native wrist **Taken** and **Snooze** buttons — even if your phone is set to Slide-to-Confirm mode.
  * Confirming or snoozing on your watch immediately clears both your watch and phone.
  * Periodic nag reminders trigger a fresh haptic buzz on your wrist until confirmed.
* **Built Not to Miss (or Accidentally Dismiss)**:
  * **Fast Mode (default)**: Tap **Taken** or **Snooze** directly in the notification shade or on your watch, with an 8-second **Undo** option.
  * **Slide-to-Confirm Mode (optional)**: Switch in Settings to require a deliberate horizontal slide on a lock-screen confirmation card so sleepy taps never clear a dose by mistake.
  * **Anti-Swipe Re-Pinning (Android 14+)**: Accidentally swiping away an unconfirmed notification or hitting *Clear All* triggers a recovery receiver that silently re-pins the reminder on your phone until you confirm or snooze.
  * **Periodic Gentle Nag**: Re-alerts every `10`, `15`, or `30` minutes (or `Off`) until you confirm.
  * **Doze & Reboot Resilient**: Uses `AlarmManager.setAlarmClock()` to bypass Doze battery throttling, plus automatic rescheduling after device restarts or timezone changes.

---

## Installing

1. Grab the latest `DoseBell-vX.Y.Z.apk` from the [**Releases**](https://github.com/cbeley/doseBell/releases) page.
2. Open the APK on your Android phone (Android 8.0+ / API 26+) and install it.
3. Grant **Notifications** and **Exact Alarms** when prompted so reminders fire right on time.
4. *(Pixel Watch users)* In the **Google Pixel Watch** app on your phone, go to **Notifications → From phone apps** and make sure **DoseBell** is toggled on. You can test your watch immediately via any prescription card's **⋮ → Test reminder now** menu!

---

## Building Locally

Requires JDK 17+ and Android SDK (API 35).

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

---

## GitHub Actions CI & Releases

* **CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml))**: Runs JVM unit tests and uploads a debug APK artifact on every push and pull request to `main`.
* **Releases ([`.github/workflows/release.yml`](.github/workflows/release.yml))**: Automatically tests, builds a minified APK, computes `SHA256SUMS.txt`, and publishes a GitHub Release whenever you push a `v*` tag (e.g. `git tag v0.2.0 && git push origin v0.2.0`) or run the workflow manually from the **Actions** tab.
* **Optional Release Keystore Signing**: To sign releases with your own permanent Android keystore, add these four repository secrets under **Settings → Secrets and variables → Actions**:
  * `KEYSTORE_BASE64` (`base64 -w0 release.jks`)
  * `KEYSTORE_PASSWORD`
  * `KEY_ALIAS`
  * `KEY_PASSWORD`

---

## License

MIT License — see [LICENSE](LICENSE).
