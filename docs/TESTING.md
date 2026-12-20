# Verification and demo guide

[Overview](../README.md) · [Specification](SPEC.md) · [Watch the demo](media/umbra-demo.mp4)

## Tested environment

| Component | Version |
|---|---|
| Android Gradle plugin / Gradle | 9.0.1 / 9.2.0 |
| Build runtime | JDK 21 bundled with Android Studio |
| Minimum / compile / target SDK | 28 / 36 / 36 |
| Runtime test device | Pixel 9 emulator, API 37 |

The emulator exposed light, proximity and accelerometer sensors, volume key events and location providers. Testing used the app’s regular Android input paths. No physical phone was tested.

## Build and unit tests

```sh
./gradlew clean assembleDebug testDebugUnitTest lintDebug
```

On macOS, if the terminal uses a different JDK, this command selects the Android Studio runtime for a single build.

```sh
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew testDebugUnitTest lintDebug assembleDebug
```

| Suite | Tests | Coverage |
|---|---|---|
| [SignalsTest](../app/src/test/java/dev/ehab/umbra/domain/SignalsTest.kt) | 9 | Missing data, removing each gate individually, fix age, permissions, light, time and battery limits |
| [GesturesTest](../app/src/test/java/dev/ehab/umbra/domain/GesturesTest.kt) | 7 | Initial cover, gesture duration, duplicate events, key order and expiration |
| [LevelTrackerTest](../app/src/test/java/dev/ehab/umbra/domain/LevelTrackerTest.kt) | 4 | Hold duration, invalid orientation, slow drift and stale samples |

**Result** — All 20 tests passed on a clean build. Android Lint reported zero errors and six version-update warnings for Gradle and dependencies. The local reports are in `app/build/reports/tests/testDebugUnitTest/index.html` and `app/build/reports/lint-results-debug.html`.

## Reproduce the demo

Start an Android phone emulator in Android Studio. The commands below assume a single connected test emulator. If multiple devices are present, use `adb devices` and replace `adb` with `adb -s emulator-XXXX` for the selected emulator. The [emulator console reference](https://developer.android.com/studio/run/emulator-console) describes the sensor and location commands.

### Prepare the emulator

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb emu sensor status
adb emu sensor set light 228
adb emu sensor set proximity 8
adb emu sensor set acceleration 0:9.78:0.81
adb shell dumpsys battery set level 73
adb shell am start -n dev.ehab.umbra/.MainActivity
```

### 1. Check permission and obtain a fix

Open **Precise location** and tap **Check permission**. On a fresh install, request access, deny it once, tap **Try again** and choose **Precise** and **While using the app**. If access is already granted, proceed to the fix.

Send a sample point, longitude first. Wait for an accuracy of 75 m or better and close the sheet.

```sh
adb emu geo fix 34.8101 32.1123
```

### 2. Dim the light

```sh
adb emu sensor set light 26
```

### 3. Cover and uncover the proximity sensor

The values below worked on the tested emulator. Keep the sensor covered for about one second.

```sh
adb emu sensor set proximity 0
sleep 1
adb emu sensor set proximity 8
```

### 4. Enter the volume sequence

Read the arrows on the current screen. Use the emulator’s volume buttons or send the corresponding key events. The following example matches **down, up, down** in the recording. Your sequence can differ.

```sh
adb shell input keyevent KEYCODE_VOLUME_DOWN KEYCODE_VOLUME_UP KEYCODE_VOLUME_DOWN
```

### 5. Hold the device flat

Simulate a face-up device and wait for the steady indicator. The second command prints the emulator’s current hour in 24-hour time.

```sh
adb emu sensor set acceleration 0:0:9.81
adb shell date +%H
```

### 6. Test failure, success and reset

With five signals complete, enter `0000` and tap **Unlock**. The screen should stay locked. Append `73` to the two-digit hour from the previous step and enter that code. Repeat any expired gestures.

Tap **Unlock**, then **Lock again**. The code and both gestures should reset. Location, light and stability can pass again immediately once fresh readings arrive.

### Restore the emulator

Return battery reporting to the emulator. Restore any sensor values you changed in Extended Controls.

```sh
adb shell dumpsys battery reset
```

## Acceptance checklist

| Scenario | Expected result |
|---|---|
| Tap **Check permission** on a fresh install | Display the current status without opening a system request. |
| Deny twice | Explain the first refusal. Offer settings if the system suppresses further requests. |
| Grant only approximate access and decline the upgrade | Keep the approximate grant and block admission. |
| Choose **Only this time** | Accept a valid fix while Android still grants precise access. |
| Disable location services with precise access granted | Remove the pass and offer system location settings. |
| Report 100 m accuracy, then 5 m | Only the second reading qualifies. |
| Increase light from 80 to 81 lux | The light check returns to pending. |
| Change the hour or battery after typing | Reject the previously matching code. |
| Submit with any one gate missing | Keep the screen locked and identify the missing condition. |
| Go Home after success and reopen the app | Return to the login screen with an empty code. |
| Switch to Hebrew | Mirror the interface while keeping the key sequence left to right. |

**Additional emulator run** — With one-time location permission and a full battery, a five-digit code gave 6/6. Changing the battery to 99% immediately before submission dropped the count to 5/6 and blocked entry. Returning to 100% during the same hour allowed entry. Reopening after Home showed an empty field and reset both gestures.

Sensor sensitivity, proximity sensor placement and indoor location accuracy can vary on physical hardware.
