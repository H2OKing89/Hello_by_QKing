# Troubleshooting Guide

## Build Setup

GitLab builds with Java 21 and the Android SDK named in `scripts/setup-android-ci.sh`. How to set both up is in the [README](../README.md#option-b-build-from-source), and what to run before a change is finished in `CLAUDE.md`.

If Gradle uses the wrong Java, `./gradlew --version` shows which one, and `JAVA_HOME` decides it.

Use `./gradlew --warning-mode all <task>` when Gradle reports deprecations. The current protobuf toolchain may emit Gradle 10 compatibility warnings; identify the plugin or dependency source before changing build scripts.

## Proto DataStore and Generated Sources

Gradle generates the Proto classes again by itself after a change to `proto/src/main/proto/user_preferences.proto`. Only when the generated code looks wrong, try a clean build:

```bash
./gradlew clean :proto:build :app:assembleDebug
```

Keep field numbers stable. Add removed field numbers to `reserved`; reusing them can misinterpret persisted user data. `StoredSettingsTest` opens settings files that released versions saved. If it fails, correct the schema, never the files: the ones on the phones stay as they are.

## Device Tests

The tests in `app/src/sharedTest` also run with the unit tests on a simulated Android. [The action bar tests](../app/src/test/java/com/kingpaging/qwelcome/ui/CustomerIntakeActionBarTest.kt) use Robolectric's native graphics on Android 10 and 15 to measure fonts at layout boundaries. Run them on the phone too. The keyboard and font measurements can differ across devices.

The others need a phone or an emulator. GitLab compiles them but does not run them, so somebody has to start them: all of them before every release, and the matching class after a change to a screen, to navigation or to saved data. They run in the debug or smoke app, which is removed afterwards together with everything it had saved. The real app beside it is not touched.

Always select one phone. Otherwise Gradle can run the tests on every connected device. List the devices first.

```bash
adb devices -l
```

In the shell commands below, replace `DEVICE_SERIAL` with the first column for the dev phone. Check that Gradle lists only that phone. With Android Gradle Plugin 9.5.3, `--serial` can fail in `getFilteredDevices` with an `UnsupportedOperationException` before the first test. Set `ANDROID_SERIAL` on the command instead.

Run the full debug suite.

```bash
ANDROID_SERIAL=DEVICE_SERIAL ./gradlew :app:connectedDebugAndroidTest
```

Then test the shrunk build.

```bash
ANDROID_SERIAL=DEVICE_SERIAL ./gradlew :app:connectedSmokeAndroidTest -PtestBuildType=smoke \
  -Pandroid.testInstrumentationRunnerArguments.class=com.kingpaging.qwelcome.smoke.ReleaseSmokeTest,com.kingpaging.qwelcome.navigation.DestinationViewModelScopeTest,com.kingpaging.qwelcome.data.QrCodeImageServiceTest
```

For a single class, add its name to the first command, for example `-Pandroid.testInstrumentationRunnerArguments.class=com.kingpaging.qwelcome.ui.templates.TemplateEditorScreenTest`. When many tests in one run fail on a Samsung phone, run the failed classes again one by one before you look for a fault in the app.

Keep the on-screen keyboard enabled for device tests. Several layout checks need it. [CustomerIntakePasteTest](../app/src/sharedTest/kotlin/com/kingpaging/qwelcome/ui/CustomerIntakePasteTest.kt) supplies its own input through the focused field’s Android input connection. Its test window uses [FLAG_ALT_FOCUSABLE_IM](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_ALT_FOCUSABLE_IM) so the installed keyboard cannot change those words at the same time.

The report is in `app/build/reports/androidTests/connected/`.

Connected tests install `androidx.test.services:test-services` temporarily through the `androidTestUtil` configuration. AGP's Unified Test Platform grants this package `MANAGE_EXTERNAL_STORAGE` during setup and removes the utility APK during cleanup. Keep its version aligned with the `androidx.test.services:storage` version resolved by AndroidX Test Runner. If the dependency is removed or mismatched, physical-device runs can print `No UID for androidx.test.services in user 0` before otherwise successful tests.

## Installation and Signing Problems

Debug and smoke builds have their own IDs (`com.kingpaging.qwelcome.debug` and `com.kingpaging.qwelcome.smoke`), so they install beside the real app and never replace it or its data.

An `INSTALL_FAILED_UPDATE_INCOMPATIBLE` error means the installed copy of the same build was signed with a different certificate. Use the same signing key for an update. For a development-only reinstall, uninstall the debug package first; this deletes the debug build's local data. Debug builds made before 24 December 2026 still use the release ID `com.kingpaging.qwelcome` and block the real app: export a full backup in that build, run `adb uninstall com.kingpaging.qwelcome`, then install the release and import the backup. Screen capture protection is not part of the backup, so switch it on again in Settings if it was on.

```bash
adb uninstall com.kingpaging.qwelcome.debug
adb install app/build/outputs/apk/debug/app-debug.apk
```

For local release builds, configure either the repository-root `qwelcome-release.keystore` or `KEYSTORE_FILE`, plus these environment variables:

- `KEYSTORE_PASSWORD`
- `KEY_ALIAS` (defaults to `qwelcome`)
- `KEY_PASSWORD`

Problems with a release are in the [release guide](RELEASE_GUIDE.md#common-pitfalls).
