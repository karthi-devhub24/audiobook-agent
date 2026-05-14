# Audiobook Agent — Android App

## Requirements

| Tool | Version |
|------|---------|
| Android Studio | Hedgehog (2023.1.1) or newer |
| JDK | 17 (bundled with Android Studio) |
| Android SDK | API 34 |
| Device / Emulator | Android 8.0+ (API 26+) |

---

## Option A — Run in Android Studio (easiest)

1. **Open the project**
   - Launch Android Studio
   - Choose **Open** → select the `audiobook-mobile-app/` folder
   - Wait for Gradle sync to finish (first sync downloads dependencies, takes 2–5 min)

2. **Connect a device or start an emulator**
   - **Physical device**: enable *Developer Options → USB Debugging*, plug in via USB
   - **Emulator**: open *Device Manager* → *Create Device* → choose a Pixel profile with API 34

3. **Run**
   - Click the green ▶ **Run** button (or press `Shift+F10`)
   - The app installs and launches automatically

---

## Option B — Build APK from terminal

```bash
cd "/Users/karthikeyan/Desktop/audiobook agent/audiobook-mobile-app"

# Debug APK (for sideloading / testing)
./gradlew assembleDebug

# APK output location:
# app/build/outputs/apk/debug/app-debug.apk
```

### Install the APK on a connected device

```bash
# Install via adb (device must be connected with USB Debugging on)
adb install app/build/outputs/apk/debug/app-debug.apk

# Or if adb is not in PATH, use the one bundled with Android Studio:
~/Library/Android/sdk/platform-tools/adb install app/build/outputs/apk/debug/app-debug.apk
```

### Transfer APK manually (no USB debugging required)

1. Copy `app-debug.apk` to the device (via cable, Google Drive, AirDrop, etc.)
2. On the device: *Settings → Install unknown apps* → allow for your file manager
3. Open the APK file to install

---

## Option C — Run on emulator from terminal

```bash
# List available emulators
~/Library/Android/sdk/emulator/emulator -list-avds

# Start one (replace Pixel_6_API_34 with your AVD name)
~/Library/Android/sdk/emulator/emulator -avd Pixel_6_API_34 &

# Wait until emulator boots, then install
./gradlew installDebug
```

---

## First-time setup tips

- If Gradle sync fails with a **JDK error**: go to *File → Project Structure → SDK Location* and set the JDK to the one bundled with Android Studio (`/Applications/Android Studio.app/Contents/jbr`)
- If the build fails with **"SDK location not found"**: open `local.properties` and add `sdk.dir=/Users/<your-username>/Library/Android/sdk`
- The app requires **internet access** to scrape novel chapters (handled natively — no CORS proxy needed on Android)
- TTS voices come from the device's installed Android TTS engine (Google TTS recommended)

---

## App package

`com.aivar.audiobookagent`
