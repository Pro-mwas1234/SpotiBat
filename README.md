<div align="center">
  <img src="website/icon.png" alt="SpotiBat" width="120" style="margin-bottom: 8px;"/>

  <h1>SpotiBat</h1>
</div>

# SpotiBat

SpotiBat is an Android music player. This is the new SpotiBat, built on the
YumaPlayer code base (GPL-3.0) with the SpotiBat name, icon and colors.

- App ID: `com.mwask.bat`
- Version: 2.3.1 (version code 32)
- Minimum Android: 8.0 (API 26)
- Target Android: 17 (API 37)
- License: GPL-3.0

## Features

- Spotify library, playlists and liked songs as a music source
- YouTube Music / InnerTube streaming
- Lossless (FLAC) downloads and offline library
- Dual-deck player with gapless playback, crossfade and automix
- Synchronized lyrics from several providers
- Local files, equalizer, widgets, Android Auto
- Last.fm, ListenBrainz, Discord Rich Presence

## Build

You need JDK 21 and the Android SDK (platform 37, NDK 28.2, CMake 3.22.1).
Set the SDK path in `local.properties`:

```
sdk.dir=C:/Android/android-sdk
```

Then build the FOSS debug APK:

```
./gradlew assembleFossMobileUniversalDebug
```

The APK is written to
`app/build/outputs/apk/fossMobileUniversal/debug/app-foss-mobile-universal-debug.apk`.

## Credits and license

SpotiBat is GPL-3.0. It is based on YumaPlayer by MuwMix, which is based on
ArchiveTune by Rukamori and other projects. All original copyright notices are
kept in the source files. See `LICENSE` and `PRIVACY.md`.
