# Ultra Player

**Ultra Player** is a fast, modern, offline Android video and music player built with Kotlin, Jetpack Compose, Material 3, and Media3 ExoPlayer.

It automatically scans your internal storage and SD card to organize videos and audio files into folders—with automatic video thumbnails, dual player interfaces, gesture controls, subtitles, playlists, and themes.

## Download APK

You can download the latest installable Android APK directly from the **Releases** section of this repository:

1. Open the **Releases** tab on this GitHub repository.
2. Under **Ultra Player Latest APK**, download `UltraPlayer.apk`.
3. Install `UltraPlayer.apk` on your Android device (Android 7.0 / API 24 or higher).

## Key Features

- **Offline Video & Music Library:** Automatic MediaStore scanning across internal storage and SD cards with folder grouping, unwatched (`NEW`) badges, search, and sorting.
- **Dual Video Player Interfaces:** Switch between the **Classic Player Interface** and the **Premium Cinematic Interface** from settings, with your preference saved automatically.
- **Rich Playback Controls & Gestures:** Single tap to toggle controls, double tap to seek/play-pause, vertical swipes for brightness and volume, pinch to zoom, long press for 2x speed, horizontal seek, screen lock, speed control, repeat, A-B repeat, sleep timer, aspect ratio, screenshots, and Picture-in-Picture (PiP).
- **Audio Player & Queue:** Dedicated music player with mini player bar, album artwork, playback queue, equalizer, playlists, favorites, and playback history.
- **Format & Codec Support:** Powered by Media3 ExoPlayer with extended FFmpeg decoder support (`nextlib-media3ext`), audio tracks, and subtitle controls.
- **Automatic Video Thumbnails:** Fast background thumbnail extraction and disk caching, plus automatic frame capture after playback for unsupported codecs.
- **Themes & Privacy:** Multiple visual themes, customizable player appearance, and a private folder lock/hide option for videos.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose & Material 3
- **Media Playback:** AndroidX Media3 (ExoPlayer, MediaSession, UI, Extractor) + `nextlib-media3ext`
- **Local Storage:** Room Database & DataStore Preferences
- **Image Loading:** Coil
- **Min SDK:** 24 (Android 7.0) | **Target / Compile SDK:** 37

## Automated APK Builds

This repository includes a GitHub Actions workflow (`.github/workflows/build-apk.yml`) that builds `UltraPlayer.apk` automatically on every push to `main`/`master` (or manually via the **Actions** tab) and publishes it to **Releases** under the `latest` tag.

### Build Locally

```bash
./gradlew :app:assembleDebug
```

The debug APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
