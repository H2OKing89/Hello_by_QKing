# Scripts

| Script | What it does |
| --- | --- |
| `bump-version.sh <major\|minor\|patch\|X.Y.Z>` | Raises the version, moves the changelog, commits and tags. `--push` sends the branch, never the tag. `--force` accepts an empty changelog |
| `bump-version.ps1` | The same for Windows PowerShell, with `-Push` and `-Force` |
| `release.sh` | Builds, checks and publishes the signed app. Only GitLab runs it, for a `vX.Y.Z` tag |
| `setup-android-ci.sh` | Puts the Android SDK into `$ANDROID_HOME`. For GitLab, and for a computer without Android Studio |

When to use them is in the [release guide](../docs/RELEASE_GUIDE.md).
