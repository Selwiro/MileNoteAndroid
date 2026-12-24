# MileNote

![Release](https://img.shields.io/github/v/release/Selwiro/MileNoteAndroid?include_prereleases&label=release&color=55758b)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285F4?logo=jetpackcompose&logoColor=white)

[简体中文](README.md) · **English**

MileNote is an **open-source, native, local-first Android companion for your car**. It supports multiple vehicles, daily expense records, fuel and energy analysis, service planning and running-cost statistics.

No account is needed, and your data is stored on your phone by default — it never depends on a developer server. To sync between devices, you can connect your own WebDAV storage and optionally enable encrypted upload (off by default).

Refuelling, charging, parking, insurance, repairs and scheduled maintenance all live in one place, with charts that show how each car is used and where the money goes over time.

[**Website & download**](https://selwiro.github.io/MileNoteAndroid/en/) · [**User guide (Chinese)**](https://selwiro.github.io/MileNoteAndroid/manual/) · [Issues](https://github.com/Selwiro/MileNoteAndroid/issues)

## Install and updates

Download the APK from the [website](https://selwiro.github.io/MileNoteAndroid/en/) or [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases). To receive new versions automatically, subscribe to this repository with [Obtainium](https://obtainium.imranr.dev/):

[<img src="https://selwiro.github.io/MileNoteAndroid/assets/img/obtainium-badge.png" alt="Get it on Obtainium" height="48">](obtainium://app/%7B%22id%22%3A%22com.milenote.android%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FSelwiro%2FMileNoteAndroid%22%2C%22author%22%3A%22Selwiro%22%2C%22name%22%3A%22%E9%87%8C%E7%A8%8B%E5%BF%97%20MileNote%22%7D)

1. Install [Obtainium](https://obtainium.imranr.dev/) first — it is a separate open-source updater, not part of MileNote.
2. Tap the badge above, or open Obtainium and tap **Add** at the bottom right. Paste `https://github.com/Selwiro/MileNoteAndroid`.
3. Confirm. Obtainium follows GitHub Releases (stable releases only by default); Android checks that the downloaded APK is signed by the same key before updating.

Obtainium is optional: manual APK downloads and the in-app "Check for updates" (under **Me → About**) keep working as before.

## Screenshots

Screenshots come from the built-in demo data (all data is synthetic). The interface keeps evolving — see the [website](https://selwiro.github.io/MileNoteAndroid/en/#screenshots) for the latest screens.

| Overview | Add entry | Vehicle report | Service |
|:---:|:---:|:---:|:---:|
| <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens-en/dashboard.webp" width="180" alt="Overview"> | <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens-en/editor.webp" width="180" alt="Add entry"> | <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens-en/report.webp" width="180" alt="Vehicle report"> | <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens-en/maintenance.webp" width="180" alt="Service"> |

## User guide

The complete user guide is currently available in Simplified Chinese: [MileNote user guide](https://selwiro.github.io/MileNoteAndroid/manual/). It covers setup, daily records, fuel and energy, service, reports, importing, backups, WebDAV sync, data checks and privacy.

## Roadmap

**1.2.0 is out** (2026-12-23, vc 113) — year-in-review journal, city-level fuel prices, Chinese user guide entry, refreshed icons and one-tap odometer adoption, plus regression fixes.

**Release plan:**

- **1.0.0:** the first stable release (shipped 2026-11-20) — multi-vehicle management, energy analysis, service plans, the vehicle report, the data check, folder backups and two-device sync.
- **1.0.1:** OCR unit-price and derived-amount fixes (shipped 2026-11-24).
- **1.1.0:** Bear XLSX multi-sheet import, target vehicle, multi-sheet sessions and per-category row editing (shipped 2026-12-01).
- **1.2.0:** year-in-review journal, city-level fuel prices, Chinese user guide entry, icon refresh and one-tap odometer adoption (shipped 2026-12-23).
- **Next 1.x:** complex-header imports, custom date reports, quick odometer updates and vehicle to-dos; fixes and small improvements ship as patch releases.
- Version numbers follow Semantic Versioning (SemVer).

Feature requests are welcome in [GitHub Issues](https://github.com/Selwiro/MileNoteAndroid/issues). A feature that hasn't been scheduled is not part of the roadmap yet.

What actually shipped is listed in [Releases](https://github.com/Selwiro/MileNoteAndroid/releases).

---

## Developer guide

The rest of this document is for people who want to build the app, study the code or contribute.

### Tech stack

MileNote is written in Kotlin and uses the native Android stack.

| Technology | Purpose |
|---|---|
| Kotlin | Primary language |
| Jetpack Compose | Declarative UI |
| Material 3 Expressive | Components and theming |
| Compose Navigation | Navigation |
| DataStore | App settings persistence |
| JSON snapshot | Data storage |
| Tesseract4Android | On-device Chinese/English text recognition (Apache-2.0, tessdata_fast models bundled) |
| OkHttp | WebDAV networking |
| Android Keystore | Secure storage of connection passwords |

The architecture is a single Activity with Compose Navigation. Business calculations and data models live in a standalone pure-Kotlin domain module, which keeps them testable and reusable.

### Project structure

```text
MileNoteAndroid/
├── app/                  # Android app module
│   └── src/test/         # App unit tests
├── domain/               # Pure Kotlin domain module
│   └── src/test/         # Domain unit tests
├── gradle/               # Gradle Wrapper configuration
├── docs/manual/          # Chinese user manual source (MkDocs)
├── build.sh              # Release build and archiving
├── dev-gradle.sh         # Development build helper
├── AGENTS.md             # Project conventions
├── README.md             # Chinese README
└── README.en.md          # English README
```

Module responsibilities:

- **`app/`:** Compose UI, ViewModels, data I/O, OCR, file import/export, WebDAV and Android platform integration.
- **`domain/`:** data models, the full-tank and full-charge methods, service plans, statistics, backup merging, import parsing and other domain logic.
- **`app/src/test/`:** app unit tests.
- **`domain/src/test/`:** domain JVM unit tests.

### Build environment

The project requires JDK 17 or later, Android SDK Platform 37 and Build-Tools 36.0.0 (the AGP 9.5.0 default).

Gradle comes from the repository's wrapper and is downloaded on the first build, so no global Gradle installation is needed.

These versions are known to build and pass tests together:

| Component | Version |
|---|---|
| Gradle | 9.6.0 |
| Android Gradle Plugin | 9.5.0 |
| Kotlin | 2.4.21 |
| Compose BOM | 2026.09.00 |
| Material 3 | 1.5.0-beta02 |
| compileSdk / targetSdk | 37 / 36 |
| minSdk | 26 |

Prefer this combination, and verify builds and tests before upgrading dependencies.

### Getting the source

```bash
git clone https://github.com/Selwiro/MileNoteAndroid.git
cd MileNoteAndroid
```

You can open the repository root directly in Android Studio.

For command-line builds, point `ANDROID_HOME` at the Android SDK, or let Android Studio generate `local.properties`.

### Building a debug APK

```bash
./gradlew :app:assembleDebug
```

The output is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Running tests

```bash
./gradlew :domain:test :app:testDebugUnitTest
```

The suite currently contains **543 domain unit tests** and **454 app unit tests**.

### Building a release APK

```bash
./build.sh release
```

The script runs a release build with R8, archives the output to the repository's `dist/` directory and writes a `.sha256` checksum file alongside it.

Change the archive location with an environment variable:

```bash
MILENOTE_OUT_DIR=/path/to/output ./build.sh release
```

### Build mirrors

On networks in mainland China, use the Aliyun mirror configuration:

```bash
export MILENOTE_ALIYUN=1
```

If the Gradle Wrapper distribution downloads slowly, change `distributionUrl` in `gradle/wrapper/gradle-wrapper.properties` to a mirror, for example:

```text
https://mirrors.cloud.tencent.com/gradle/gradle-9.6.0-bin.zip
```

When using third-party mirrors, verify the file's source and integrity yourself.

### Release signing

Release signing is optional. Without a signing key the build still completes, but the output is `app-release-unsigned.apk`.

To sign, prepare your own key and configure it here:

```text
keystore/keystore.properties
```

with:

```properties
storePassword=...
keyAlias=...
keyPassword=...
```

You can also supply the passwords through environment variables:

- `MILENOTE_STORE_PASSWORD`
- `MILENOTE_KEY_PASSWORD`

Signing keys, passwords and related sensitive files must never be committed to Git.

### Versions and releases

The project iterates on `main` and marks releases with `vX.Y.Z` Git tags.

Each release tag maps to a GitHub Release containing the APK and a SHA-256 checksum.


Release notes and install files are maintained in [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases).

## Feedback and contributing

Bug reports, suggestions and pull requests are all welcome.

### Reporting issues

Open an issue in [Issues](https://github.com/Selwiro/MileNoteAndroid/issues). A good bug report includes:

- The app version (Settings → About).
- Your phone model and Android version.
- Steps to reproduce and what actually happens.
- Screenshots or error messages where useful.

Please protect your privacy; don't upload real data or receipts containing personal information.

### Contributing code

For larger changes, discuss the approach in an issue first.

Before submitting a pull request, run at least:

```bash
./gradlew :domain:test :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Project conventions are documented in [AGENTS.md](AGENTS.md), including the data format, permissions, tests and release rules.

Commit messages use:

```text
type(scope): summary
```

Use synthetic data for all demo and test data. Never commit real data, receipts, signing keys, passwords or build artifacts.

## Acknowledgements

This app would not run without the open-source projects, public data and reference material below. Thanks to all maintainers and contributors.

### Core runtime libraries

| Project | License | Purpose |
|---|---|---|
| [Kotlin](https://kotlinlang.org/) / [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) / [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | Apache-2.0 | Language, coroutines and JSON serialization |
| [AndroidX](https://developer.android.com/jetpack/androidx) (Core / Activity / Lifecycle / Navigation / DataStore / SplashScreen) | Apache-2.0 | App fundamentals, navigation, settings storage, splash screen |
| [Jetpack Compose](https://developer.android.com/jetpack/compose) (UI / Foundation / Material 3) | Apache-2.0 | Declarative UI and Material 3 Expressive theming |
| [Material Icons](https://fonts.google.com/icons) | Apache-2.0 | UI icons |
| [Coil 3](https://coil-kt.github.io/coil/) | Apache-2.0 | Image loading and caching (vehicle images) |
| [OkHttp](https://square.github.io/okhttp/) / [Okio](https://square.github.io/okio/) | Apache-2.0 | Networking (WebDAV, update checks, fuel prices) |

### OCR and text recognition

| Project | License | Purpose |
|---|---|---|
| [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) | Apache-2.0 | Tesseract wrapper for Android (JNI) |
| [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) | Apache-2.0 | Chinese/English text recognition engine |
| [Leptonica](https://github.com/DanBloomberg/leptonica) | BSD-2-Clause | Image processing (Tesseract dependency) |
| libjpeg / libpng | IJG License / libpng License | Image codecs bundled with Tesseract4Android |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) | Apache-2.0 | Bundled `chi_sim` / `eng` language models |

The seven-segment display decoder for fuel-pump screens is our own geometric implementation based on the public a–g segment layout; it does not use a third-party OCR model or code.

### Development, build and test

| Project | License | Purpose |
|---|---|---|
| [Gradle](https://gradle.org/) / [Android Gradle Plugin](https://developer.android.com/build) | Apache-2.0 | Build system |
| Kotlin Gradle Plugin / Compose Compiler / Serialization Plugin | Apache-2.0 | Compilation and code generation |
| [OpenJDK](https://openjdk.org/) | GPLv2 + Classpath Exception | Build/runtime JDK |
| [JUnit 4](https://junit.org/junit4/) | Eclipse Public License 1.0 | Unit tests |
| [kotlinx-coroutines-test](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 | Coroutine tests |
| [Android SDK / Build Tools](https://developer.android.com/studio) | Android SDK License (proprietary) | Android platform and build tools |

### Data and information services

| Source | License / nature | Purpose |
|---|---|---|
| [wangzhaolong616-byte/oil-price](https://github.com/wangzhaolong616-byte/oil-price) | MIT | Primary dataset: province prices + adjustment direction (public static JSON) |
| [ZhangHowie/oilpulse-cn](https://github.com/ZhangHowie/oilpulse-cn) | MIT | Fallback dataset: province price snapshots |
| Sinopec Sales fuel-price query platform (`cx.sinopecsales.com`) | Official public web endpoint (undocumented) | Per-province price zones (city → zone mapped locally; only the numeric province id is sent) |
| [immoke/china-oil-ics](https://github.com/immoke/china-oil-ics) | Public calendar data | Adjustment-window calendar (derived from the State Council holiday schedule), used only for the "next price change" date |
| ~~[fanzbus/oil-price](https://github.com/fanzbus/oil-price)~~ | MIT (discontinued) | Former city-level price and forecast source; repository and account both returned 404 on 2026-12-21, removed from the default priority list |
| [jsDelivr](https://www.jsdelivr.com/) | CDN service | Serves the public static data above (requests carry no parameters) |
| vvhan / oioweb / tenapi public APIs | Free public APIs (terms per site) | Last-resort fuel price lookup (province name only) |
| Upstream public fuel-price sites of those datasets (e.g. qiyoujiage, Eastmoney) | Public data | Price origin of the datasets; the app only reads price numbers and adjustment direction |
| [NDRC](https://www.ndrc.gov.cn/) refined-oil pricing mechanism and adjustment notices | Official public information | Reference for adjustment windows and rules (official notices prevail) |
| Android system Geocoder | System service | Turns coarse coordinates into province/city names (coordinates are not stored) |

### References and standards

- The official [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) text.
- [Developer Certificate of Origin (DCO) 1.1](https://developercertificate.org/) for external contributions.
- [Material Design](https://m3.material.io/) / Material 3 Expressive guidelines for UI and motion.
- [Android developer documentation](https://developer.android.com/docs) for Compose, DataStore, networking and platform APIs.

### Product and design references

The following apps informed the feature design and page layout (only information architecture and interaction ideas were referenced; no code, icons or assets were used):

- [Xiaoxiong Youhao](https://www.xiaoxiongyouhao.com/app_download): information architecture for fuel-consumption statistics and vehicle expense tracking.
- [CarNote](https://github.com/Kaiyuan/CarNote): structure and record organisation of a vehicle-log app.
- [iCar](https://apps.apple.com/cn/app/icar-%E8%BD%A6%E8%BE%86%E8%AE%B0%E5%BD%95%E5%8A%A9%E6%89%8B-%E8%AE%B0%E6%B2%B9%E8%80%97-%E8%AE%B0%E4%BF%9D%E5%85%BB-%E8%AE%B0%E6%94%AF%E5%87%BA-%E4%BF%9D%E5%85%BB%E8%AE%A1%E6%97%B6/id6532600650): iOS-side interaction reference for vehicle records, fuel consumption and maintenance.

### Full dependency list

Settings → About → Open-source licenses in the app lists every runtime dependency shipped in the APK (currently 183 artifacts) with full license texts; this section only covers direct projects and data sources. The generated component list lives in [app/src/main/assets/licenses/third-party-notices.txt](app/src/main/assets/licenses/third-party-notices.txt).

## License and contributions

- **Source license**: this repository is licensed under the [Apache License 2.0](LICENSE); copyright notices are in [NOTICE](NOTICE). You may read, modify, build and redistribute it, including for free, provided you keep the copyright and license notices and comply with Apache-2.0.
- **External contributions (DCO)**: Pull Requests are welcome, but every commit must carry a Developer Certificate of Origin sign-off (`git commit -s`, i.e. a `Signed-off-by:` line) certifying you have the right to submit it under Apache-2.0. Please open an issue first and make sure the tests and build pass.

## Links

- [Website & download](https://selwiro.github.io/MileNoteAndroid/en/)
- [Chinese site](https://selwiro.github.io/MileNoteAndroid/)
- [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases)
- [Issues](https://github.com/Selwiro/MileNoteAndroid/issues)

Website pages and screenshots live in the `gh-pages` branch; the Android source lives on `main`.

## Sponsor

Feed the author some tokens.

<img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/donate/wechat.png" width="200" alt="WeChat reward QR code">
