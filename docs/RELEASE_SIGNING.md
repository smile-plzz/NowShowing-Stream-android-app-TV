# Release signing and publishing

## The key

Releases from 1.6.0-rc.7 are signed with one permanent key, so each one installs over the one before it. That covers both NowShowing TV and Preview. The certificate's SHA-256 fingerprint is:

`95:FF:78:CC:65:B0:4A:40:8C:37:A6:73:64:E8:1E:0F:98:02:04:13:C8:45:59:9A:9C:73:31:24:5F:BF:6C:E9`

Earlier releases each used a throwaway development key. Moving from one of them needs a single fresh install; the [rc.7 notes](releases/v1.6.0-rc.7.md#installing-over-an-earlier-version) say how to keep the library.

The key and its password are kept outside this repository. Back both up: without them no future version can update an installed app. Never put them in an issue, a pull request, release notes or a commit.

## Version numbers

In `app/build.gradle.kts`, raise `versionCode` for every release and set `versionName`. Add `docs/releases/v<versionName>.md`. A name with a hyphen, such as `1.6.0-rc.7`, is published as a pre-release. Published versions are never replaced.

## Publishing from a computer that has the key

Start from a clean checkout of the commit on `main` to release, with JDK 21, Android SDK 35 and the GitHub CLI signed in. Set these variables:

| Variable | Value |
|---|---|
| `RELEASE_KEYSTORE_PATH` | Path of the key file |
| `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | From the key's properties file |
| `ANDROID_HOME` | Path of the Android SDK |
| `GITHUB_SHA` | Output of `git rev-parse HEAD` |
| `SIGNING_MODE` | `permanent` |

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
python scripts/package_release.py
python scripts/publish_release.py
```

The first script checks both APKs and writes checksums, certificates and `build-info.json` to `dist/`. The second checks them again and publishes the release.

## Publishing from GitHub Actions

Add four repository secrets under Settings, Secrets and variables, Actions: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Then run **Build and Release Android TV** on `main` with **publish** selected, or push a commit to `main` with `[publish]` in its message.

Without the secrets the workflow signs with a development key. **Do not publish such a build**: it could not install over a permanent-key release. Pull request builds never use the key.
