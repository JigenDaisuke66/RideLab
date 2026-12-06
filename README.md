<div align="center">

<img src="docs/assets/banner.jpg" alt="RideLab Banner" width="100%" />

# RideLab

**Free, open-source, offline-first indoor cycling computer for Android.**

Watch movies or YouTube while training with a floating HUD · BLE ERG control · 1 Hz background recording · Multi-track telemetry · Optional local AI coach

[![Download APK](https://img.shields.io/badge/Download-Latest%20APK-35D0BA?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JigenDaisuke66/RideLab/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=for-the-badge)](LICENSE)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin + Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://developer.android.com/compose)

[English](README.md) · [简体中文](README.zh-CN.md) · [繁體中文](docs/i18n/README.zh-TW.md) · [日本語](docs/i18n/README.ja.md) · [Español](docs/i18n/README.es.md) · [Português (Brasil)](docs/i18n/README.pt-BR.md) · [Français](docs/i18n/README.fr.md)

</div>

---

## Why RideLab?

Tired of paying monthly subscriptions just to hold a steady ERG wattage while watching YouTube, Netflix, or Bilibili on your indoor trainer?

**RideLab** turns your Android phone into a clean, reliable indoor cycling dashboard with **zero accounts, zero cloud lock-in, and zero subscriptions**. All ride samples, analytics, and backups stay strictly on your device.

<div align="center">
  <img src="docs/assets/showcase.jpg" alt="RideLab UI Showcase" width="100%" />
  <sub><i>Interface concept showcase — live power zone dashboard, floating capsule HUD over video, and multi-track ride history detail.</i></sub>
</div>

---

## Key Features

- **⚡ Live Power Zone Dashboard** — Real-time power, heart rate, cadence, elapsed time, dynamic 7-zone glow & indicator bar, plus 5-minute live telemetry charts.
- **🪟 Floating Capsule HUD (Picture-in-Picture style)** — Semi-transparent draggable overlay showing timer, power bars (colored by FTP zone), HR, and cadence while you watch videos or browse other apps. Supports collapse mode, proportional scaling, and transparency tuning.
- **🎛️ Safe Manual ERG, Zwift `.zwo` Import & Structured Workouts** — Direct watt entry, ±5 W quick steps, explicit **Apply** confirmation, per-trainer target memory (never auto-dispatched on reconnect), built-in courses, **Zwift `.zwo` file import** (with intensity profile previews, estimated TSS, target cadence & timed `<textevent>` coach cues), and FTP Ramp Tests.
- **🔋 Rock-Solid Background Recording** — Foreground service owns BLE connections and ~1 Hz Room database recording so you lose zero data when switching apps, rotating, or locking the screen.
- **📊 Interactive Post-Ride Analytics** — Hero workout summary (NP / TSS / IF / kcal with food equivalents), **multi-channel overlay chart** (compare Power + HR + Cadence on one shared time axis with scrubbing HUD & FTP reference line), stacked Power/Cadence zone bars, and interactive **PDC curve + Best Efforts / PR tracking**.
- **🤖 Optional Local-First AI Coach** — Explicitly user-triggered, read-only SQLite analysis using your own API key (OpenAI, Anthropic, Gemini, DeepSeek, Qwen, Kimi, Ollama, LM Studio, or custom endpoints). Zero automatic uploads; zero trainer/write access.
- **📦 Full Data Ownership** — Export single rides as `.csv`, bulk export all rides as `.zip`, or create/restore full `.ridelab` backups locally.
- **🎨 Customizable & Multilingual** — 5 accent palettes, Light / Dark / System theme modes, and 7 built-in languages.

---

## Quick Start

1. **Install**: Download the latest APK from [**Releases**](https://github.com/JigenDaisuke66/RideLab/releases) (requires **Android 12 / API 31+** with Bluetooth LE), or build from source in Android Studio.
2. **Connect**: Grant Nearby Devices / Bluetooth permissions and pair your smart trainer and heart-rate monitor independently from Home.
3. **Ride**: Tap **Start Ride** (grant notification permission to keep background recording reliable). Set ERG targets manually or pick a workout from the Workout Library.
4. **Watch While Training**: Enable the **Floating HUD** from the Ride toolbar (requires *Display over other apps* permission) and switch to any video app.

---

## Device Compatibility

RideLab discovers capabilities from actual GATT services and characteristics rather than guessing by device name. Power measurement and ERG control are treated as independent capabilities.

| Device / Protocol | Supported Behavior | Verification Status |
| --- | --- | --- |
| **ThinkRider X2 MAX** | Cycling Power + FE-C over BLE ERG (50–2000 W) + automatic structured workouts | Physically verified primary trainer |
| **Standard FTMS Trainers** | Indoor Bike Data + manual ERG (when features, control point, and valid power range exist) | Protocol & unit-tested; hardware reports welcome |
| **Other FE-C over BLE Trainers** | Conservative 50–200 W manual ERG when full FEC1/FEC2/FEC3 layout is discovered | Unverified hardware; auto workouts disabled |
| **Cycling Power Meters** | Standard power & crank cadence measurement | Measurement only (no ERG assumed) |
| **BLE Heart Rate Sensors** | Standard Heart Rate Service (`0x180D`), UINT8/UINT16 BPM | Verified running simultaneously with trainer |

> For detailed capability rules, safety boundaries, and how to test new trainer models, see [docs/TRAINER_COMPATIBILITY.md](docs/TRAINER_COMPATIBILITY.md).

---

## Export & Backup Formats

| Format | Purpose | Importable Back? |
| --- | --- | --- |
| Single `.csv` | Inspect one ride’s 1 Hz samples in Excel / Sheets / Python | No |
| Bulk CSV `.zip` | `summary.csv` + per-ride CSVs for all finished sessions | No |
| `.ridelab` Archive | Full compressed & checksummed ride backup (including historical FTP & weight snapshots) | **Yes** (merges without overwriting active rides) |

---

## Building from Source

```bash
git clone https://github.com/JigenDaisuke66/RideLab.git
cd RideLab
```

Open in Android Studio (JDK 21 recommended) and run `app` on a physical Android 12+ device for BLE testing.

Run unit tests and compilation checks:

```bash
# macOS / Linux
./gradlew :app:testDebugUnitTest :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin

# Windows PowerShell
.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin
```

### Project Structure

```text
app/src/main/java/com/isaac/ridelab/
├── ble/          Native Android BLE scanner, FTMS, FE-C, Cycling Power & HR clients
├── service/      RideRecordingService (BLE ownership, 1 Hz Room recording, overlay)
├── workout/      Structured workouts & FTP Ramp Test controller
├── data/         Room database, repositories & preference stores
├── analytics/    Pure Kotlin NP/IF/TSS, power zones, PDC, PR & calorie calculators
├── ai/           Optional read-only AI coach (SQL guard, multi-provider adapters)
├── export/       CSV, ZIP & .ridelab backup/restore
├── locale/       7-language runtime localization policy
└── ui/           Jetpack Compose screens, ViewModels, charts, themes & HUD capsule
```

---

## Documentation & Contributing

- Architecture & Docs: [Project Overview](docs/PROJECT.md) · [UI Architecture](docs/UI_ARCHITECTURE.md) · [AI Analysis Privacy & Design](docs/AI_ANALYSIS.md) · [Trainer Compatibility](docs/TRAINER_COMPATIBILITY.md) · [Roadmap](docs/ROADMAP.md)
- Verification Logs: [docs/verification/](docs/verification/)

Hardware compatibility reports, bug reports, and pull requests are very welcome! When opening a device issue in [Issues](https://github.com/JigenDaisuke66/RideLab/issues), please include your phone model, Android version, trainer model/firmware, and relevant `RideLabGatt` / `RideLabWorkout` / `RideLabOverlay` logs.

---

## License

Released under the [MIT License](LICENSE).

<div align="center">
  If RideLab makes your indoor trainer sessions more enjoyable, consider giving it a ⭐ on GitHub!
</div>
