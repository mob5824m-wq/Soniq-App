# AGENT.md — Soniq App

Instructions for AI coding agents working in `/home/mob5824/Soniq-App`.

## Architecture

- **`:soniq-base` (`com.soniq.base`)**: Vendored, strictly provider-agnostic
  framework library. Must NEVER contain YouTube, Google, Apple Podcasts, or any
  service-specific code, API endpoints, UI strings, resource names, or defaults.
  Library resources stay prefixed `soniq_`, intent actions stay
  `com.soniq.base.action.*`.
- **`:app` (`com.soniq.app`)**: YT Music-themed application module implementing
  `MusicProvider` (`YouTubeMusicProvider`), `SoniqApp` (`SoniqMusicApp`),
  `MusicActivity` (`MainActivity`), deep links (`YouTubeLinkParser`), branded
  widgets (`YTMusicWidgetProvider`, `YTMusicCompactWidgetProvider`), and
  Android Auto (`AppMediaBrowserService`).

## Non-Negotiable Rules

1. **Zero runtime dependencies**: Framework APIs only (`MediaPlayer`,
   `MediaSession`, `Notification.MediaStyle`, `AudioFocusRequest`, `MediaStore`,
   `SharedPreferences`, `org.json`, `HttpURLConnection`). No AndroidX, Kotlin,
   Compose, ExoPlayer, OkHttp, or Gson. Only `junit:junit:4.13.2` in
   `testImplementation`.
2. **No bundled binaries** beyond `gradle/wrapper/gradle-wrapper.jar`.
3. **No account, no bypass**: Public InnerTube and public podcast endpoints
   (Apple iTunes Search/Lookup/Top Chart + HTTPS RSS/Atom `<enclosure>` feeds)
   only. Never add cookies, OAuth, PO tokens, bot-check solving, JS signature
   deciphering, or sign-in prompts. `usesCleartextTraffic="false"` in
   `app/src/main/AndroidManifest.xml`.
4. **Thread discipline**: Network, disk, artwork decoding, and XML/JSON parsing
   run off the main thread (`ExecutorService`). `MediaPlayer`, views, `Toast`,
   and service state updates run on the main thread.
5. **Foreground service & API 26+ compliance**: `PlaybackService` retains
   `foregroundServiceType="mediaPlayback"`, notification channel creation before
   `startForeground`, immutable `PendingIntent`s (`getForegroundService` for
   widget/background transport actions), `AudioFocusRequest`, and
   `PlaybackPosition` position reporting.
6. **Tag-derived versioning**: Root `build.gradle.kts` derives `soniqVersion`
   from `vX.Y.Z` git tags and `soniqGithubRepo` from `GITHUB_REPOSITORY` or
   `git remote get-url origin`. Keep `CHANGELOG.md` updated under `## [Unreleased]`.

## Verification Commands

```bash
./gradlew :soniq-base:testDebugUnitTest :app:testDebugUnitTest :soniq-base:assembleDebug :app:assembleDebug :app:assembleRelease --no-daemon --no-build-cache --max-workers=2 -Dorg.gradle.parallel=false -Dorg.gradle.jvmargs="-Xmx768m -Dfile.encoding=UTF-8"
python3 -m unittest discover -s scripts/tests -v
python3 scripts/compile-check.py
```
