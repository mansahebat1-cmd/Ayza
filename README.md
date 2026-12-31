# Ayza Native Android

Ayza is being migrated to a fully native Android application using Kotlin, Jetpack Compose and AndroidX Media3. The native app does not load HTML, JavaScript, Capacitor or a WebView at runtime.

## Native modules

- Jetpack Compose interface and navigation
- Media3 ExoPlayer and MediaSessionService playback
- Offline audio catalog and bundled tracks
- Offline lyrics and song information
- Local favorites, playlists, playback history and notes
- Native queue management, shuffle, repeat, playback speed and bass boost
- Ambient audio modes and sleep timer
- Native album artwork and Android share-sheet song cards

## Build

GitHub Actions builds a debug APK with:

`gradle --no-daemon assembleDebug`

The build workflow fetches lyric and album-art metadata before packaging the APK. The resulting artifact is named `Ayza-Native-APK`.

This branch is a native migration branch. It must not be treated as feature-complete until the full original feature set and device behavior have been regression-tested.
