# Release Guide

This is the only list of steps. The owner says when a version is made, and only the owner publishes it.

## Before a Release

- Everything that belongs in it is merged into `master`.
- `CHANGELOG.md` has it under `## [Unreleased]`, grouped by `Added`, `Changed`, `Removed` and `Fixed`, as `- **Title** - Description`. Only what a user can notice: this text is on the page where the app is downloaded. Compare with `git log $(git describe --tags --abbrev=0 --match 'v*')..HEAD --oneline`.
- The kind of version: `patch` for corrections, `minor` for something new, `major` for a new start.

## Making a Release

1. Start a branch from the newest `master`, raise the version and send the branch. The script changes `version.properties` and `CHANGELOG.md`, commits them and makes a tag that stays on your computer.

   ```bash
   git switch master && git pull && git fetch --tags
   git switch -c release/vX.Y.Z
   scripts/bump-version.sh <major|minor|patch>
   git push -u origin HEAD
   ```

2. Test this commit on a phone. GitLab does not run the device tests.
   - Both commands from [Device Tests](TROUBLESHOOTING.md#device-tests), the second one for the shrunk build.
   - Fill the form with made-up details. With screen capture protection on, verify that Recents and the inactive split-screen pane hide them. Turn protection off and verify that the details can remain visible in both views.
   - Look at the changed screens in dark and light mode.
   - Only if the start or stop code in `MainActivity.kt` changed: open the QR code of a filled form, tap **Share** and leave Android's share page open. Go to the home screen and come back through the app switcher after 31 minutes. No old details show behind the share page.
3. Open the merge request `release: vX.Y.Z` with the changelog of the version and the results of step 2: phone, Android version, what happened. Wait for the pipeline and the review, then merge.
4. Tag the merged `master`. The tag from step 1 points to the branch, so it is made again.

   ```bash
   git switch master && git pull
   git tag -d vX.Y.Z; git tag -a vX.Y.Z -m "Release vX.Y.Z"
   git push origin vX.Y.Z
   ```

   GitLab runs the checks and then the `release` job. It stops if the tag is not on `master`, does not match `version.properties` or has no changelog, or if the app is not signed with the key of all earlier versions. The signed app and `mapping-vX.Y.Z.txt.gz` are kept as artifacts of the job. Nobody has the app yet.
5. Download the app from the `release` job and install it by cable over the previous version: `adb -s <serial> install -r Hello-by-QKing-vX.Y.Z.apk`. The profile and the templates are still there. Write into the release merge request which phone it was and what happened. Without that nobody publishes.
6. **Owner:** press play on the `publish` job. It waits until the tag is on GitHub, writes the release with the changelog as a draft, adds the app and then makes it public, so phones never find a release without the app. A failed job can be run again. It never replaces a published version and refuses one that is older than the latest.
7. **Owner:** on another phone that still has the previous version, open **Settings → About & updates**, tap **Check for updates** and follow the steps. The app does not look by itself. The first time, Android asks once to allow installing from this app. Google Play Protect may ask to scan it: tap **Scan app**, then **Install**. A newer Samsung phone may refuse with a note about **Auto Blocker**; switch it off under **Settings → Security and privacy** for the update and on again afterwards. If `GitHubAppUpdater.kt` changed, also try it on Android 10, and once with flight mode switched on during the download.

If the update through the app fails, tap **Release notes and download** there and install the app by hand.

## If a Version Is Bad

First stop more phones from taking it:

1. On GitHub open the release, click the pencil (**Edit**), tick **Set as a pre-release** and click **Update release**. Phones then see the version before it as the latest one. <https://github.com/H2OKing89/Hello_by_QKing/releases/latest> has to show that version.
2. A phone that has already downloaded the bad version keeps offering it. Do not tap **Install update** there; wait for the correction.
3. A phone that has it installed gets the correction as a normal update. Only if it cannot wait: export a backup to a new file, uninstall the app, install the older one from GitHub, import the file and set the switches under **Settings → Privacy & protection** again, because the backup does not contain them. Android does not install an older version over a newer one.
4. Never delete the tag, the release or its app. The correction gets a new version number.

Then correct it on a branch from `master` and make a `patch` release with the list above.

## Reading a Crash

The app sends no crash reports; the text comes from `adb logcat -b crash`. The release build shortens the names in the code, and `mapping-vX.Y.Z.txt.gz` from the `release` job turns them back: unpack it with `gunzip`, then run `retrace mapping-vX.Y.Z.txt crash.txt`. `retrace` is in `cmdline-tools/latest/bin` of the Android SDK.

## Release Secrets

Set these in GitLab under **Settings → CI/CD → Variables**, each with the environment scope `release`, **Protected** and **Masked and hidden**. The tag pattern `v*` has to be a protected tag, otherwise the job does not receive them.

| Variable | Value |
| ---------- | ------- |
| `KEYSTORE_BASE64` | The release keystore: `base64 -w0 qwelcome-release.keystore` |
| `KEYSTORE_PASSWORD` | Password of the keystore |
| `KEY_PASSWORD` | Password of the key `qwelcome` in it |
| `GITHUB_RELEASE_TOKEN` | A fine-grained GitHub token for the repository `Hello_by_QKing` only, with **Contents: Read and write**. Write its end date into [GitLab CI](GITLAB_CI.md#expires) |

Never replace the keystore. Phones refuse an update that is signed with another key, and the job stops if it is.

## Common Pitfalls

| Problem | What to do |
| --------- | ----- |
| `No content under [Unreleased]` | Write the changelog first, then run the script again. |
| The tag was sent too early, or the `release` job failed because of the tagged commit | In this order: stop a running `publish` job of this tag, and do not start one. Look on GitHub: if the version is already published, leave both tags alone and release the correction as a new version. If it is not published, correct `master` first. Delete the tag in GitLab under **Code → Tags** (a protected tag cannot be deleted with `git push`), and on GitHub too if it is there, because GitLab never moves or deletes a tag there. Then do step 4 again. Never use `git push --follow-tags`: it sends the tag along. |
| The `release` job says CI/CD variables are missing | A variable is not set, or the tag is not protected. See [Release Secrets](#release-secrets). |
| `release` or `publish` says `GitHub did not answer as expected`, but the token is fine | The GitHub repository was renamed. Browsers and installed apps are sent on to the new name, this script is not. On `master`, write the new name into `GITHUB_REPOSITORY` in `scripts/release.sh`, `GITHUB_API_URL` in `UpdateChecker.kt` and `LATEST_RELEASE_URI` in `SettingsRoute.kt`. A tag that is already sent still runs the old script, so tag again as described above. Never create another repository with an old name such as `QWelcome`: GitHub then stops sending on, and installed apps find no more updates. |
