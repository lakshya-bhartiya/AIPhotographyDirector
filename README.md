# AI Photography Director v0.1

## Files
- `MainActivity.kt`: theme, home screen, switching between screens
- `CameraScreen.kt`: permission, CameraX preview, flip, capture, saving
- `app/build.gradle.kts`: SDK levels and libraries

## How it works
The app asks for CAMERA permission at runtime. `LifecycleCameraController` ties the camera to the screen's lifecycle. Photos go to `Pictures/AIPhotographyDirector` through MediaStore (no storage permission needed on Android 10+). Nothing is uploaded.

## Build (Windows PowerShell)
1. Open this folder in Android Studio and let Gradle sync (creates `local.properties`). Decline upgrade prompts for now.
2. In the Studio terminal:

       $env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
       .\gradlew.bat clean assembleDebug

3. APK: `app\build\outputs\apk\debug\app-debug.apk`

## Run on your phone
Enable Developer options (tap Build number 7 times), turn on USB debugging, connect, press Run. If Samsung blocks it, turn off Auto Blocker.

## Test by hand
Allow and deny permission; flip cameras; capture with each; check Gallery; press Back; lock and unlock.

## Not implemented yet
Onboarding, settings, lenses, zoom, flash, focus, exposure, video, pose detection, scene recognition, planning, photo review, in-app gallery, Room, unit tests.
