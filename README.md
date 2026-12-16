# Vintage Typewriter Keyboard Android project

This project packages the supplied Kotlin sources into a native Android Input Method Editor (IME).

## Build APK
1. Open this folder in Android Studio (Giraffe or newer; Android Studio with Android Gradle Plugin 8.7.3 support recommended).
2. Allow Gradle sync and install Android SDK Platform 35 if prompted.
3. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

## Install and enable
Install the APK, open the app, tap **Enable keyboard**, enable Vintage Typewriter Keyboard in Android settings, then tap **Select as default keyboard**.

Microphone permission is requested from the launcher app for voice typing. Speech recognition availability and language support depend on the Android device and installed recognition services.

## Notes
The handwriting toolbar button is currently a placeholder toast in the supplied source; it does not implement handwriting recognition. Sticker and emoji controls insert basic symbols/text. The source's Hindi keyboard is a simple character layout, not a full transliteration/IME composition engine.
