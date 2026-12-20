package dev.ehab.umbra.domain

const val GESTURE_LIFETIME_MS = 90_000L

/** Require an observed far → near → far transition, including on binary sensors. */
data class Shadow(
    val covered: Boolean? = null,
    val startMs: Long? = null,
    val completedMs: Long? = null,
) {
    fun ready(nowMs: Long) = completedMs != null && nowMs - completedMs in 0..GESTURE_LIFETIME_MS

    fun observe(near: Boolean, timeMs: Long): Shadow {
        if (near == covered) return this
        val start = if (near && covered == false) timeMs else null
        val completed = when {
            !near && startMs != null && timeMs - startMs in 300L..3_000L -> timeMs
            ready(timeMs) -> completedMs
            else -> null
        }
        return Shadow(near, start, completed)
    }
}

/** A wrong press can be the first press of the next attempt. */
data class KeySequence(
    val pattern: List<VolumeKey> = listOf(VolumeKey.UP, VolumeKey.DOWN, VolumeKey.UP),
    val count: Int = 0,
    val startedMs: Long? = null,
    val completedMs: Long? = null,
) {
    fun ready(nowMs: Long) = completedMs != null && nowMs - completedMs in 0..GESTURE_LIFETIME_MS

    fun progress(nowMs: Long): Int = when {
        ready(nowMs) -> pattern.size
        completedMs != null || startedMs == null || nowMs - startedMs !in 0..4_000L -> 0
        else -> count
    }

    fun press(key: VolumeKey, nowMs: Long): KeySequence {
        if (ready(nowMs)) return this
        val current = progress(nowMs)
        val next = when (key) {
            pattern[current] -> current + 1
            pattern.first() -> 1
            else -> 0
        }
        return copy(
            count = next,
            startedMs = if (next <= 1) nowMs else startedMs,
            completedMs = if (next == pattern.size) nowMs else null,
        )
    }

    companion object {
        fun random(): KeySequence {
            val first = VolumeKey.entries.random()
            val opposite = if (first == VolumeKey.UP) VolumeKey.DOWN else VolumeKey.UP
            return KeySequence(listOf(first, opposite, VolumeKey.entries.random()))
        }
    }
}
