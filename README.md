<p align="center">
  <a href="docs/media/umbra-demo.mp4"><img src="docs/media/umbra.svg" alt="Umbra — watch the 61-second Android demo" width="100%"></a>
</p>

# Umbra · The eclipse lock

Dim the lights, cast a short shadow over the phone and enter the observatory. **Umbra** is an Android login challenge built with Kotlin and Jetpack Compose. Six conditions must hold at the moment you tap **Unlock**. A correct code in a bright room still leaves the door locked.

**[Watch the demo · 01:01](docs/media/umbra-demo.mp4)** &nbsp; / &nbsp; [Read the specification](docs/SPEC.md) &nbsp; / &nbsp; [Reproduce the tests](docs/TESTING.md)

<p align="center">
  <img src="docs/media/partial.webp" alt="Three checks passed with the volume sequence still pending" width="23%">
  <img src="docs/media/blocked.webp" alt="Wrong code rejected with five checks complete" width="23%">
  <img src="docs/media/ready.webp" alt="All six signals matched with code 1773" width="23%">
  <img src="docs/media/success.webp" alt="Access granted with an option to lock again" width="23%">
</p>

## How to unlock

Start with location to give the phone time to find a good fix. Tap any signal for instructions or open **?** for the code rule. The progress bar updates as readings change.

| Signal | What to do | Android input |
|---|---|---|
| 01 · Precise location | Enable location services and allow precise access. Wait for a fix no older than 60 seconds with a reported accuracy of 75 m or better. | `LocationManager` |
| 02 · Low light | Keep the ambient light at or below 80 lux. | `TYPE_LIGHT` |
| 03 · Shadow gesture | Start uncovered. Cover the sensor near the earpiece for 0.3–3 seconds, then lift your hand. | `TYPE_PROXIMITY` |
| 04 · Volume sequence | Follow the three arrows from left to right within four seconds. A new attempt draws a fresh sequence. | `KeyEvent` |
| 05 · Steady surface | Lay the phone flat, screen up. Keep it steady for 1.5 seconds and leave it there while unlocking. | `TYPE_ACCELEROMETER` |
| 06 · Access code | Enter the two-digit local hour in 24-hour time followed by the battery percentage. | `LocalTime` and `ACTION_BATTERY_CHANGED` |

**Example** — At 17:29 with 73% battery, enter `1773`. At 09:30 with 7% battery, enter `0907`. A full battery at that same hour gives `09100`. If either input changes, update the code.

The shadow gesture and volume sequence each last **90 seconds**. Tap **Unlock** when the counter reaches **6 / 6**. Leaving the app or tapping **Lock again** resets the attempt. The next attempt can immediately pass any live checks that still hold.

## Demo highlights

| Time | What happens |
|---|---|
| 00:04 | Check permission, deny the first request and retry from the explanation. |
| 00:16 | Grant precise access. A 100 m reading fails before a 5 m fix passes. |
| 00:22 | Dim the light, cover and uncover the sensor, enter the volume sequence and lay the phone flat. |
| 00:42 | Try a wrong code with five signals matched, correct it and enter the observatory. |
| 00:58 | Lock again. The gesture, key sequence and code reset. |

The English demo uses an actual screen recording from a Pixel 9 emulator on API 37. The emulator supplies sensor and location inputs through the same Android APIs the app uses on a phone.

## Run locally

Open the project root in Android Studio with **JDK 21** and **Android SDK 36**. Sync Gradle and run the `app` module on Android 9 (API 28) or newer. To finish the challenge, the device needs a light sensor, proximity sensor, accelerometer, volume keys and an active location provider.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use `gradlew.bat` on Windows. The app needs no API key or backend. It supports English and Hebrew, including [right-to-left layout](docs/media/hebrew.webp). Android 13 and later also offer per-app language selection.

## Permissions and privacy

The [manifest](app/src/main/AndroidManifest.xml) declares `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION`. Umbra requests both [in one system dialog](https://developer.android.com/develop/sensors-and-location/location/permissions/runtime) after the user taps **Allow location**. Approximate access opens an optional upgrade path.

Only the accuracy estimate and age of a fix affect entry. The app never persists or transmits coordinates. It requests no internet, background location, camera or microphone access.

## Code map

| Area | Responsibility |
|---|---|
| [Domain](app/src/main/java/dev/ehab/umbra/domain) | Pure Kotlin admission rules, timed gestures and stability tracking |
| [Device](app/src/main/java/dev/ehab/umbra/device) | Android sensors, location providers and permission state |
| [LockViewModel](app/src/main/java/dev/ehab/umbra/LockViewModel.kt) | Attempt lifecycle, live snapshots and the final check on submit |
| [UI](app/src/main/java/dev/ehab/umbra/ui) | Compose login screen, signal indicators, guidance and success screen |
| [Unit tests](app/src/test/java/dev/ehab/umbra/domain) | 20 tests covering each independent gate, threshold values and timeouts |

**Security scope** — This course exercise demonstrates context-based admission. Device readings can be observed or simulated, so passing the challenge does not prove identity. Keep sensitive data behind a production authentication system.
