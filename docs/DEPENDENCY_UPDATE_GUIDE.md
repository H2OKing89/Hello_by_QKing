# Dependency Update Guide

Renovate runs in GitLab once a week and opens merge requests for libraries, plugins and the images of the pipeline. It merges nothing by itself. Never update on the day of a release.

Versions are in `gradle/libs.versions.toml`, the images in `.gitlab-ci.yml`. Compose libraries get theirs from the Compose BOM and have none of their own.

## Updating Libraries

1. Read what changed, not only the title.
2. Several updates can share one branch, with one commit each, so that a single one can be taken back. Do not mix them with other changes.
3. Run both lines from `CLAUDE.md`, "Before You Finish", after each one.
4. Run all [device tests](TROUBLESHOOTING.md#device-tests), also those of the shrunk build, before merging AndroidX, Compose, Kotlin, navigation, DataStore or test libraries.
5. Write into `CHANGELOG.md` only what a user can notice.

If an update breaks something, take back that one commit. Do not change the app to hide a fault nobody understands.

## Updating Gradle

Renovate cannot do this, because the checksum has to change with the version. Take the SHA-256 of the `-bin.zip` from <https://gradle.org/release-checksums/> and run this twice, the second time with the new Gradle:

```bash
./gradlew wrapper --gradle-version X.Y.Z --distribution-type bin --gradle-distribution-sha256-sum <checksum>
```

## What Belongs Together

- **Kotlin, the Android Gradle Plugin, Gradle and Java.** Look at the [compatibility table](https://developer.android.com/build/releases/gradle-plugin) first. GitLab uses Java 21. The app itself stays at bytecode level 11.
- **Compose** may need a newer Android SDK. Then `compileSdk` in `app/build.gradle.kts`, the platform in `scripts/setup-android-ci.sh` and the cache name in `.gitlab-ci.yml` change together. `minSdk` and `targetSdk` stay.
- **Robolectric:** `robolectricAndroid10` and `robolectricAndroid15` in `libs.versions.toml` may need another value. The failed test names the file it looked for.
- **AndroidX Test:** `androidx.test.services:test-services` needs the version of `androidx.test.services:storage` that the test runner brings:

  ```bash
  ./gradlew :app:dependencyInsight --dependency androidx.test.services:storage \
    --configuration debugAndroidTestRuntimeClasspath --single-path
  ```

- **Protobuf:** never use a field number again for something else. `StoredSettingsTest` has to pass.
