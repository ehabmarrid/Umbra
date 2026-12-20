# Umbra · Product and technical specification

[Overview](../README.md) · [Verification guide](TESTING.md) · [Demo](media/umbra-demo.mp4)

## Objective

A visitor wants to enter an observatory during an eclipse. The phone must report suitable conditions, the visitor must perform two deliberate actions, and the code must reflect the current hour and battery level. The login screen should tell the visitor which checks pass and how to complete the rest.

**Acceptance rule** — All six checks must pass together when the user taps **Unlock** or presses **Done** on the keyboard. Missing data never counts as a pass. The thresholds below are design choices for this exercise.

## User flow

1. Launch into a single screen with a progress indicator, five device signals, a masked numeric field and an unlock button. No system dialog appears on launch.
2. Open the location row to read the explanation. **Check permission** queries the current state. **Allow location** initiates a system request. Each other row opens instructions for its signal.
3. Watch the indicators update as conditions change. A checkmark and a text description convey progress in addition to color. Timed actions display the remaining seconds.
4. Submit. An incorrect code prompts the user to check the hour and battery. When the code matches but another check fails, the pending rows identify the missing conditions.
5. Success clears the code and stops sampling. **Lock again** or Back returns to the challenge. Leaving the app resets the attempt.

## Six admission rules

### 01 · Precise location

Require an active location service, precise foreground permission and a fix aged 0–60 seconds with a positive horizontal accuracy radius no greater than 75 m. Permission alone cannot establish measurement quality. Android defines the [accuracy radius](https://developer.android.com/reference/android/location/Location#getAccuracy()) as an estimate at the 68th percentile.

[PositionReader](../app/src/main/java/dev/ehab/umbra/device/PositionReader.kt) checks enabled GPS and network providers, plus the fused provider from API 31 when available. It takes the latest valid reading per provider and chooses the smallest uncertainty radius among fresh readings. A cached reading must pass the same age test as a new one. This lets a student demonstrate the app anywhere without storing a destination or a route. See [LocationManager](https://developer.android.com/reference/android/location/LocationManager).

### 02 · Ambient light

Accept a finite [light sensor](https://developer.android.com/develop/sensors-and-location/sensors/sensors_environment) reading from 0 through 80 lux. Zero is valid darkness. A missing, negative or non-finite value fails. If the room brightens beyond the limit, the next sensor update removes the pass.

### 03 · Shadow gesture

The user creates a brief eclipse by covering and uncovering the sensor. The recognizer needs **far → near → far**. A distance below the smaller of 5 cm and the sensor’s maximum range counts as near. This also accommodates [binary proximity sensors](https://developer.android.com/develop/sensors-and-location/sensors/sensors_position#sensors-pos-prox).

A cover lasting 300–3,000 ms, inclusive, earns a 90-second pass after release. Repeated identical events do not restart the timer. If the sensor is covered at launch, expose it first, then perform a complete gesture.

### 04 · Volume sequence

Each new attempt selects three presses. The first two keys always differ, so repeating a single key cannot complete the challenge. Read the arrows from left to right in both languages.

The four-second window starts with the first correct press. A wrong key resets the sequence and counts as a new first press if it matches the first arrow. [Key repeats](https://developer.android.com/reference/android/view/KeyEvent#getRepeatCount()) from a long press are ignored. While this check is pending, the login screen consumes volume presses. After success, the keys resume normal operation for the 90-second validity period.

### 05 · Face up and steady

The [accelerometer](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion#sensors-motion-accel) includes gravity. [LevelTracker](../app/src/main/java/dev/ehab/umbra/domain/LevelTracker.kt) uses the acceleration vector to distinguish a phone lying face up from a phone held upright, face down or in free fall.

- The vector magnitude must be 8.8–10.8 m/s². Its Z component divided by the magnitude must be at least 0.96.
- The vector may move at most 0.75 m/s² from the start of the hold. Comparing against that starting vector catches slow drift.
- The hold must last at least 1.5 seconds. A gap over 500 ms between samples breaks continuity and prevents a single reading from satisfying the rule.

### 06 · Changing access code

Take the local hour from `LocalTime.now().hour`. Read the [battery level and scale](https://developer.android.com/training/monitoring-device-state/battery-monitoring) from Android’s sticky battery broadcast. Compute the integer percentage as `100 × level / scale` after validating the range and a positive scale.

Concatenate the two-digit hour and the percentage, padding single-digit values with a leading zero. Preserve all three digits at 100%. This produces a four- or five-digit code. The field masks the digits by default and has an explicit reveal control.

| Local time | Battery | Accepted code |
|---|---|---|
| 09:30 | 7% | `0907` |
| 17:29 | 73% | `1773` |
| 00:05 | 100% | `00100` |

## Permission decisions

The [course location example](https://github.com/guy-4444/Class25B-Ands-1/blob/HEAD/app/src/main/java/com/guyi/class25b_ands_1/Activity_Location.java) separates service availability from user consent. Umbra also checks fix quality. All sampling takes place while the login activity is in the foreground.

| State | Response |
|---|---|
| First visit | Explain why the check needs a precise fix. The user may close the sheet, check the status or request access. |
| Denied, rationale available | Explain what failed and offer **Try again**. Wait for a tap. |
| Denied, system no longer offers a normal request | Offer **App settings**. Never open settings automatically. |
| Approximate only | Explain the precision threshold and offer a system upgrade request. If declined, keep approximate access and offer settings. |
| One-time grant | Recheck the system grant when the activity resumes and again on submit. |
| Location services disabled | With precise permission granted, offer the device’s location settings. |
| Missing provider, old fix or weak accuracy | Keep the gate closed and show availability, search status or the accuracy reading. |
| Missing sensor or failed registration | Identify the unavailable signal. Other checks remain usable, but admission stays blocked. |

[LocationPermission](../app/src/main/java/dev/ehab/umbra/device/LocationPermission.kt) queries Android for the actual grant. The rationale flag can be false before the first request, so the app also remembers whether a previous refusal ended without a rationale. Android can stop displaying the prompt after repeated denials. The app does not depend on a fixed denial count. See [Android’s permission denial guidance](https://developer.android.com/topic/performance/issues/permissions).

On Android 12 and later the user can grant approximate access even when precise access is requested. Both the initial request and the upgrade request send `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION` together, following [Google’s runtime location guidance](https://developer.android.com/develop/sensors-and-location/location/permissions/runtime#upgrade-to-precise). Downgrading precision in settings can restart the process.

## Architecture and lifecycle

```mermaid
flowchart LR
    OS["Android APIs"] --> Device["DeviceSensors and PositionReader"]
    Activity["MainActivity"] -->|permissions and keys| VM["LockViewModel"]
    Device -->|readings| VM
    VM -->|snapshot| Domain["Signals, Gestures and LevelTracker"]
    Domain -->|passed checks| VM
    VM -->|StateFlow| UI["Compose"]
    UI -->|actions| Activity
```

- [MainActivity](../app/src/main/java/dev/ehab/umbra/MainActivity.kt) handles permission dialogs, links to settings, key events and lifecycle callbacks.
- [LockViewModel](../app/src/main/java/dev/ehab/umbra/LockViewModel.kt) updates the snapshot about every 200 ms and reads the battery about once per second. Submission rechecks permission, location services, the clock, battery, gesture deadlines and the latest sensor readings.
- Elapsed time since boot drives the time windows. Changing the wall clock affects the code only. Pausing unregisters listeners and clears sensor measurements. Stopping resets the entire attempt.
- Sensors use `SENSOR_DELAY_UI`, well below the threshold for a [high sampling rate permission](https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview#sensors-rate-limiting).

## Privacy and limits

Two local preference flags can persist to guide the permission UI after refusals. The app keeps no history of codes, sensor readings or coordinates. Location callbacks discard coordinates and pass only measurement time and accuracy to the rules. No background service runs and the app has no internet permission.

The exercise makes its rules visible and gives immediate feedback. A person controlling the phone or emulator can reproduce the required conditions. A successful attempt demonstrates device context and provides no proof of the visitor’s identity.
