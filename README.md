<p align="center">
  <img src="docs/logo.svg" width="120" height="120" alt="Soniq App Logo" />
</p>

# Soniq App

**Soniq App** is a YT Music-themed Android music and podcast player built on
[**Soniq Base Android**](https://github.com/mob5824m-wq/Soniq-Base-Android) (`:soniq-base`).
It uses the public YouTube Music (InnerTube) catalogue and public podcasts
(Apple Podcasts search/top-chart directory + HTTPS RSS 2.0 / Atom feeds) with
no sign-in, no account, and zero runtime third-party dependencies.

![Android](https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white)
![Target](https://img.shields.io/badge/targetSdk-35-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Dependencies](https://img.shields.io/badge/runtime%20dependencies-0-4C1)

## Features

- **YT Music Theme & Controls** — OLED dark canvas (`#030303`), elevated surfaces
  (`#141414` / `#212121`), crimson red accent (`#FF0033`), secondary blue (`#3EA6FF`),
  consistent typography (`Theme.customizeTypography`), tinted scrubber & progress bars,
  and a `2dp` mini-player progress hairline.
- **Public YouTube Music Catalogue** — Search songs, artists, albums, and playlists,
  browse artist/album/playlist details, load quick picks, start track-seeded radio
  mixes (`/youtubei/v1/next`), and open shared `youtu.be` / `music.youtube.com` /
  `youtube.com` deep links.
- **Podcasts & Direct RSS Feeds** — Dedicated Podcasts tab with Apple Podcasts
  discovery, `FILTER_PODCASTS` search, direct `https://` RSS/Atom feed subscription,
  per-episode resume positions, ±15 s / ±30 s skip controls, and offline episode
  downloads.
- **Branded Home-Screen Widgets** — Full (`4×1`) and compact (`2×1`) YT Music-styled
  widgets with artwork, Prev / Play-Pause / Next transport controls, and live updates
  via `SoniqWidgetProvider.Observer` with cold-start session restoration.
- **Android Auto / Automotive** — `AppMediaBrowserService` exposes Liked songs,
  Recently played, Downloads, Playlists, Podcasts, Quick picks, and Top podcasts.
- **Playback & Offline** — Foreground `mediaPlayback` service, `MediaSession`
  transport, crossfade, gapless playback, equalizer presets, sleep timer, Wi-Fi-only
  gating, synced lyrics (`lrclib.net`), ListenBrainz scrobbling & Year in Review, and
  mandatory GitHub Releases auto-updates.

## Repository Structure

- `:soniq-base` (`soniq-base/`) — Vendored, strictly provider-agnostic Android
  framework library (`com.soniq.base`).
- `:app` (`app/`) — YT Music-themed application module (`com.soniq.app`).
- `scripts/` — `compile-check.py` and `release.py` (with unit tests in `scripts/tests/`).
- `.github/workflows/` — `build.yml` (CI) and `release.yml` (signed/verified APK & GitHub Release).

## Build & Verify

```bash
# Debug + R8 Release APK + Library AAR
./gradlew :soniq-base:assembleDebug :app:assembleDebug :app:assembleRelease

# JVM unit tests
./gradlew :soniq-base:testDebugUnitTest :app:testDebugUnitTest

# Release automation unit tests
python3 -m unittest discover -s scripts/tests -v

# Fast android.jar-only compile check
ANDROID_HOME=/path/to/android-sdk python3 scripts/compile-check.py
```

### Releases

Module versions are derived automatically from `vX.Y.Z` git tags in root
`build.gradle.kts` (`0.0.0-SNAPSHOT` when untagged).

```bash
python3 scripts/release.py 0.1.0          # dry run
python3 scripts/release.py 0.1.0 --yes    # commit CHANGELOG.md, tag v0.1.0, push
```

Configure `SONIQ_KEYSTORE_BASE64`, `SONIQ_KEYSTORE_PASSWORD`, `SONIQ_KEY_ALIAS`,
and `SONIQ_KEY_PASSWORD` secrets in GitHub Actions so release APKs keep a persistent
signing identity for mandatory in-app updates.

## License

MIT License — see [`LICENSE`](LICENSE). Built on
[Soniq Base Android](https://github.com/mob5824m-wq/Soniq-Base-Android) (MIT).
