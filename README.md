# GraveWave

Native Android audio-effects control panel built with Kotlin and Jetpack Compose.

## Features
- 10-band equalizer UI and Phonk, Funk, Trap, Hip-Hop, Rock and Flat presets.
- Bass Boost and Virtualizer controls.
- Dark neon interface with an animated spectrum.
- Shortcut to Android notification-listener settings for media-session access.
- GitHub Actions workflow that builds and uploads a debug APK.

## Compatibility
Uses Android's platform Equalizer, BassBoost and Virtualizer APIs on audio session 0. Vendors may restrict global effects; some devices only permit effects attached to a playback session. This app does not bypass Android security and cannot guarantee processing of every app, including Spotify.

## Build
`gradle assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`. Download the artifact from a successful **Android Debug APK** workflow run.