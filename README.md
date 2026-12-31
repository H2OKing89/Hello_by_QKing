# Hello by QKing

Called Q Welcome up to version 2.7.3. The Android package ID (`com.kingpaging.qwelcome`) and the signing key stay the same, so installed copies keep updating. The GitHub repository was called `QWelcome` until December 2026.

A modern Android app for fiber internet technicians to quickly send professional Wi-Fi welcome messages to new customers.

![Android](https://img.shields.io/badge/Android-29%2B-green?logo=android)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material3-purple)
![License](https://img.shields.io/badge/License-MIT-yellow)

## Features

- **Quick Message Generation** — Fill in customer details and instantly generate a welcome message
- **Multiple Send Options** — Text message, QR code or Share sheet
- **QR Code Generation** — Generate Wi-Fi QR codes customers can scan to connect
- **54 Themes** — Nine previews and 45 more under Settings → Appearance → More themes, all with light and dark modes
- **Custom Templates** — Create and manage multiple message templates
- **Import/Export** — Backup and share templates between devices
- **Privacy-Focused** — The form is kept in memory only. It is cleared after 10 minutes without activity (30 while the QR code is open), at the latest when the app is opened again. If Android closed the app in the background, the form comes back within these 10 minutes. Details leave the form only in the message you send or share and in the QR sign you save, share or print. For sharing, the app saves a picture of the sign in its own cache, with the Wi-Fi name and password on it. It is deleted once it is a day old, when the app starts anew or the next sign is shared. The app sends no crash reports or usage data
- **Input Validation** — Real-time validation with helpful error messages

## Requirements

- Android 10 or newer
- ~10 MB storage

## Installation

### Option A: Download APK

1. Go to [Releases](https://github.com/H2OKing89/Hello_by_QKing/releases)
2. Download the APK from the latest release
3. Open the file. If Android asks, allow your browser or file app to install unknown apps, then go back
4. Tap **Install**

### Option B: Build from Source

**With Android Studio:** clone `https://github.com/H2OKing89/Hello_by_QKing.git`, open the folder and run the app. Android Studio brings Java and the Android SDK.

**Without it**, on Linux with `git`, `curl`, `unzip` and a JDK 21:

```bash
git clone https://github.com/H2OKing89/Hello_by_QKing.git
cd Hello_by_QKing

# Puts the Android SDK into this folder
export ANDROID_HOME="$HOME/android-sdk"
bash scripts/setup-android-ci.sh

./gradlew :app:assembleDebug
```

The app is then in `app/build/outputs/apk/debug/app-debug.apk`. It installs beside the real app.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose with Material 3
- **Architecture:** MVVM with StateFlow
- **Storage:** Proto DataStore
- **Navigation:** Navigation Compose
- **QR Generation:** QRose library
- **Updates:** GitHub Releases in-app updater
- **Oldest Android:** 10 (API 29)

## Project Structure

```text
app/src/main/java/com/kingpaging/qwelcome/
├── data/           # Data models, repository, DataStore
├── di/             # Dependency injection (CompositionLocal providers)
├── navigation/     # Navigator abstraction for intents
├── ui/             # Compose screens and components
│   ├── components/ # Reusable UI components
│   ├── theme/      # Colors, typography, theming
│   ├── settings/   # Settings screen
│   ├── templates/  # Template management
│   ├── export/     # Export functionality
│   └── import_pkg/ # Import functionality
├── util/           # Utility classes (QR, phone formatting, etc.)
└── viewmodel/      # ViewModels for each screen
```

## Development

The code is developed on a private GitLab server and copied to [GitHub](https://github.com/H2OKing89/Hello_by_QKing), where the releases are, because installed apps look for updates there.

- [CLAUDE.md](CLAUDE.md): the rules, and what to run before a change is finished
- [Architecture](docs/ARCHITECTURE.md), also what the app leaves out on purpose
- [Design system](docs/DESIGN_SYSTEM.md)
- [Troubleshooting and device tests](docs/TROUBLESHOOTING.md)
- [Library updates](docs/DEPENDENCY_UPDATE_GUIDE.md)
- [GitLab pipeline](docs/GITLAB_CI.md)
- [Releases](docs/RELEASE_GUIDE.md)

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Acknowledgments

- [QRose](https://github.com/alexzhirkevich/qrose) for QR code generation
- Jetpack Compose team for the amazing UI toolkit
