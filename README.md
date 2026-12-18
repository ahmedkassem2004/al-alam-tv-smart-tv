# Al Alam TV Mobile

Standalone Android phone edition of Al Alam TV, built with Jetpack Compose
Material 3 and LibVLC. It includes a touch-first channel list, text and voice
search, country and category filters, favorites, sports, a programme guide,
and touch controls for switching channels during full-screen playback. The
home screen keeps the selected stream above the filters and compact channel
list, with Al Alam's red-and-dark palette. This edition does not ask for the
first-use PIN and can be installed alongside the Google TV app.

## Build

From this folder on Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

If Gradle cannot find the Android SDK, open this folder in Android Studio once
or set `ANDROID_HOME` to your SDK directory.

Debug APKs are written to `app\build\outputs\apk\debug`, one for each
supported CPU architecture (`arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`).
Choose the APK that matches the device; `arm64-v8a` is standard for most
current phones and Android TV devices.
