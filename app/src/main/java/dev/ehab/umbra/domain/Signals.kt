package dev.ehab.umbra.domain

enum class Gate { LOCATION, LIGHT, SHADOW, KEYS, LEVEL, CODE }
enum class SensorKind { LIGHT, PROXIMITY, ACCELEROMETER }
enum class VolumeKey { UP, DOWN }
enum class Access { UNASKED, DENIED, SETTINGS, APPROXIMATE, APPROXIMATE_SETTINGS, PRECISE }

data class Fix(val accuracyMeters: Float, val timeMs: Long) {
    fun usableAt(nowMs: Long) = accuracyMeters > 0f && accuracyMeters <= MAX_METERS &&
        nowMs - timeMs in 0..MAX_AGE_MS

    companion object {
        const val MAX_METERS = 75
        const val MAX_AGE_MS = 60_000L
    }
}

data class Position(
    val access: Access = Access.UNASKED,
    val enabled: Boolean = false,
    val fix: Fix? = null,
    val unavailable: Boolean = false,
) {
    fun ready(nowMs: Long) = access == Access.PRECISE && enabled && !unavailable &&
        fix?.usableAt(nowMs) == true
}

/** A single foreground attempt. All durations use elapsed realtime, never wall time. */
data class Signals(
    val position: Position = Position(),
    val missing: Set<SensorKind> = emptySet(),
    val lux: Float? = null,
    val shadow: Shadow = Shadow(),
    val keys: KeySequence = KeySequence(),
    val level: Level = Level.WAITING,
    val battery: Int? = null,
    val hour: Int = 0,
    val code: String = "",
    val nowMs: Long = 0,
) {
    val passed: Set<Gate> = buildSet {
        if (position.ready(nowMs)) add(Gate.LOCATION)
        if (SensorKind.LIGHT !in missing && lux != null && lux in 0f..MAX_LUX.toFloat()) {
            add(Gate.LIGHT)
        }
        if (SensorKind.PROXIMITY !in missing && shadow.ready(nowMs)) add(Gate.SHADOW)
        if (keys.ready(nowMs)) add(Gate.KEYS)
        if (SensorKind.ACCELEROMETER !in missing && level == Level.STEADY) add(Gate.LEVEL)
        if (battery != null && battery in 0..100 && hour in 0..23) {
            val expected = hour.toString().padStart(2, '0') + battery.toString().padStart(2, '0')
            if (code == expected) add(Gate.CODE)
        }
    }

    val canUnlock: Boolean get() = passed.size == Gate.entries.size

    companion object {
        const val MAX_LUX = 80
    }
}
