package dev.ehab.umbra.domain

import kotlin.math.sqrt

enum class Level { WAITING, TILTED, SETTLING, STEADY }

/** Compare each sample with the start of the hold so a slow roll also resets it. */
class LevelTracker {
    private var reference: Acceleration? = null
    private var sinceMs = 0L
    private var lastMs: Long? = null

    fun accept(x: Float, y: Float, z: Float, timeMs: Long) {
        val sample = Acceleration(x, y, z)
        val baseline = reference
        if (!sample.isFaceUp) {
            reference = null
        } else if (baseline == null || !fresh(timeMs) || sample.distanceTo(baseline) > 0.75f) {
            reference = sample
            sinceMs = timeMs
        }
        lastMs = timeMs
    }

    fun status(nowMs: Long): Level = when {
        !fresh(nowMs) -> Level.WAITING
        reference == null -> Level.TILTED
        nowMs - sinceMs < 1_500L -> Level.SETTLING
        else -> Level.STEADY
    }

    private fun fresh(nowMs: Long) = lastMs?.let { nowMs - it in 0..500L } == true

    private data class Acceleration(val x: Float, val y: Float, val z: Float) {
        private val magnitude = sqrt(x * x + y * y + z * z)
        val isFaceUp = magnitude in 8.8f..10.8f && z / magnitude >= 0.96f

        fun distanceTo(other: Acceleration): Float {
            val dx = x - other.x
            val dy = y - other.y
            val dz = z - other.z
            return sqrt(dx * dx + dy * dy + dz * dz)
        }
    }
}
