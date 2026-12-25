# NowShowing TV

A film and series discovery app for Android TV and Google TV, by Ismail Hossain.

**Current version: 1.6.0-rc.7 · Android version code 16006** · [Download](https://github.com/smile-plzz/NowShowing-Stream-android-app-TV/releases) · [What's new](docs/releases/v1.6.0-rc.7.md) · [How to install](docs/INSTALLATION.md)

**Updating from an earlier version?** Export your library first. The [release notes](docs/releases/v1.6.0-rc.7.md#installing-over-an-earlier-version) explain why and how.

## What it does

- **Home** opens on a featured title, then the titles you were watching and curated shelves.
- **Discover** browses about 6,600 films and series by collection, genre, language, country and year. It works from an index inside the app, so filtering uses no requests.
- **Moods** suggests titles for how you feel, and says why each one matches.
- **Search** takes typed or spoken titles, with type and year filters.
- **Watchlist and history** stay on the TV. Hold OK on any poster for quick actions. Export and import them in Settings.
- **Your own media.** Add Jellyfin servers in Settings, under Playback. Films and episodes play with resume, audio and subtitle choice and automatic next episode. Some public domain films play from the Internet Archive.
- **Web players.** Other titles open in third-party web players, controlled with a pointer. NowShowing does not host or control them.

Everything works with a remote. Press Left to open the navigation rail, and Back to return to where you were.

## Good to know

- Web players do not report progress, so resume and automatic next episode work only for your own media and public domain films.
- Blocking removes many adverts and pop-ups in web players, but not all.
- Details come from OMDb with a shared demo key that has a daily limit. Add your own free key in Settings, under Privacy & Metadata.
- Lists are curated. They are not live popularity rankings.

More in [known limitations](docs/KNOWN_LIMITATIONS.md) and [privacy and blocking](docs/PRIVACY_AND_BLOCKING.md).

## Downloads

| File | Use |
|---|---|
| `-release.apk` | NowShowing TV. Choose this one. |
| `-debug.apk` | NowShowing Preview, a separate app with its own data, for trying a version side by side. It is slower. |

## Build

JDK 21 and Android SDK 35. The app runs on Android 8.0 (API 26) and later.

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
python -m unittest discover -s scripts -p "test_*.py"
```

Kotlin, Jetpack Compose, Media3, Retrofit, OkHttp, Coil and SQLite.

## Documentation

- [Architecture](docs/ARCHITECTURE.md) · [Design and decisions behind 1.6](docs/NOWSHOWING_REFACTOR_HANDOFF.md) · [Web playback](docs/WEB_PLAYBACK.md)
- [Remote controls](docs/REMOTE_NAVIGATION.md) · [Troubleshooting](docs/TROUBLESHOOTING.md) · [App health reports](docs/APP_HEALTH.md)
- [Editing the online catalogue](docs/CLOUD_CATALOG.md) · [Signing and publishing](docs/RELEASE_SIGNING.md) · [Checks on a real TV](docs/TV_ACCEPTANCE.md)
- [Archive](docs/archive/README.md) of earlier plans
