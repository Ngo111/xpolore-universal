<div align="center">

# xpolore universal

**Explore your files. Convert formats. Manage your apps.**

A simple Android utility that brings everyday file and app tools together in one place.

[Features](#features) · [Install](#install) · [Build](#build-from-source) · [Contribute](#contributing)

[![Build APK](https://github.com/Ngo111/xpolore-universal/actions/workflows/build-apk.yml/badge.svg)](https://github.com/Ngo111/xpolore-universal/actions/workflows/build-apk.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)

</div>

## Features

- **Browse files:** navigate device storage, search by filename, open files with another app, and delete files or folders.
- **Convert images:** save supported images as PNG, JPG, or WEBP.
- **Save or archive files:** package a selected file as ZIP, or save supported text-file contents as `.txt`.
- **Manage apps:** search user-installed apps, see package names and APK sizes, and open Android's uninstall confirmation.
- **Designed for Android:** a Jetpack Compose interface with light and dark themes.

Conversions run on your device. The app does not upload your files.

## Install

Download the latest successful debug build from [GitHub Actions](https://github.com/Ngo111/xpolore-universal/actions/workflows/build-apk.yml):

1. Open the latest successful **Build xpolore universal APK** run.
2. Download the `xpolore-universal-apk` artifact.
3. Extract the APK and install it on an Android device.

Android may ask you to allow installation from your browser or file manager. The app requires Android 8.0 (API 26) or later. This is a debug build; install only if you trust the source.

## Storage access

To browse and manage files across shared device storage, use the in-app **Grant Permission** button to open Android's **All files access** settings and enable access for xpolore universal. You can change this later in Android Settings. Without this access, browsing, deleting, and conversions that read or write shared files may not work.

## Build from source

Requirements: Android Studio or a local Android SDK with Android 14 (API 34), and JDK 17.

```bash
git clone https://github.com/Ngo111/xpolore-universal.git
cd xpolore-universal
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. You can also open the project in Android Studio and build the `app` configuration.

## Contributing

Ideas, bug reports, and pull requests are welcome.

- [Report a bug or request a feature](https://github.com/Ngo111/xpolore-universal/issues/new).
- For code changes, open a pull request against `main` and describe what changed and how you tested it.
- Before submitting, run `./gradlew assembleDebug` and include any relevant build or device details.

Please keep changes focused and avoid including private data, signing keys, or generated build files.

## Technology

Kotlin · Jetpack Compose · Material 3 · Gradle

## License

No license has been added yet. Until the project owner chooses one, the source is not granted an open-source reuse license.
