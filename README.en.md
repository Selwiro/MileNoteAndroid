# MileNote

![Release](https://img.shields.io/github/v/release/Selwiro/MileNoteAndroid?include_prereleases&label=release&color=55758b)
![Downloads](https://img.shields.io/github/downloads/Selwiro/MileNoteAndroid/total?label=downloads&color=55758b)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285F4?logo=jetpackcompose&logoColor=white)

[简体中文](README.md) · **English**

![MileNote: Android car companion interface preview](https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/img/readme-cover-en.webp)

MileNote is an **open-source, native, local-first Android companion for your car**. It supports multiple vehicles, daily expense records, fuel and energy analysis, service planning and running-cost statistics.

No account is needed, and your data is stored on your phone by default — it never depends on a developer server. To sync between devices, you can connect your own WebDAV storage and optionally enable encrypted upload.

[Official website](https://selwiro.github.io/MileNoteAndroid/en/) · [User guide (Chinese)](https://selwiro.github.io/MileNoteAndroid/manual/) · [Issues](https://github.com/Selwiro/MileNoteAndroid/issues)

## Features

- **Expense tracking**: Record fuel, charging, parking, insurance, repairs, maintenance and other costs; review the cost breakdown, spending trends and running cost per kilometer.
- **Energy analysis**: Use fueling and charging records to calculate average fuel and electricity consumption and costs, and review changes over time.
- **Service management**: Set service plans, track due items by date or mileage, schedule the next service when one is completed, and keep a service and repair history.
- **Vehicle reports**: View monthly, yearly and all-time reports with costs, mileage and energy use; save or share images, and open the year in review from the yearly report.
- **Receipt recognition**: Scan fuel receipts and fuel-pump displays on-device to help fill in the amount paid, fuel volume, unit price and date; review and edit before saving.
- **Multi-vehicle management**: Manage multiple fuel, plug-in hybrid and electric vehicles, with separate books and separate expense, energy and service statistics.
- **Data management**: Import Bear, Qianji and CSV data; export expenses to CSV / Excel; create and restore full backups; and sync over your own WebDAV.

## Install and updates

[<img src="https://selwiro.github.io/MileNoteAndroid/assets/img/get-it-on-github.png?v=20261225" alt="Get it on GitHub" height="56">](https://github.com/Selwiro/MileNoteAndroid/releases/latest) [<img src="https://selwiro.github.io/MileNoteAndroid/assets/img/obtainium-badge.png" alt="Get it on Obtainium" height="56">](obtainium://app/%7B%22id%22%3A%22com.milenote.android%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FSelwiro%2FMileNoteAndroid%22%2C%22author%22%3A%22Selwiro%22%2C%22name%22%3A%22%E9%87%8C%E7%A8%8B%E5%BF%97%20MileNote%22%7D)

## Development

You need JDK 17+ and Android SDK 37. After cloning, open the repository root in Android Studio or run:

```bash
git clone https://github.com/Selwiro/MileNoteAndroid.git
cd MileNoteAndroid
./gradlew :domain:test :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

See [docs/development.md](docs/development.md) for the build environment, mirrors, release signing and release process; project conventions are in [AGENTS.md](AGENTS.md).

## Feedback and contributing

Report bugs and share ideas in [Issues](https://github.com/Selwiro/MileNoteAndroid/issues). For bugs, include the app version (Me → About), phone model and Android version, steps to reproduce and what actually happens, plus screenshots if useful. Do not upload real data, receipts or screenshots containing personal information; use synthetic data for demos and tests.

For larger changes, discuss the approach in an issue first. Pull requests must carry [Developer Certificate of Origin](https://developercertificate.org/) sign-off (`git commit -s`, adding `Signed-off-by: Your Name <you@example.com>` to the commit message, certifying you have the right to submit the contribution under Apache-2.0) and must pass the tests and build above. Use `type(scope): summary` for commit messages. Never commit real data, receipts, signing keys, passwords or build artifacts.

## License

This repository is licensed under the [Apache License 2.0](LICENSE); copyright notices are in [NOTICE](NOTICE). You may read, modify, build and redistribute it, including for free, provided you keep the copyright and license notices and comply with Apache-2.0.

## Acknowledgements

The full list is in [docs/credits.md](docs/credits.md). Runtime dependencies shipped in the APK and their full license texts are listed in the app under Settings → About → Open-source licenses; the generated component list is in [third-party-notices.txt](app/src/main/assets/licenses/third-party-notices.txt).

## Sponsor

Feed the author some tokens.

<img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/donate/wechat.png" width="200" alt="WeChat reward QR code">
