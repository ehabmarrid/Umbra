package dev.ehab.umbra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalsTest {
    private val now = 120_000L
    private val position = Position(Access.PRECISE, enabled = true, fix = Fix(75f, now - 60_000))
    private val good = Signals(
        position = position, lux = 80f,
        shadow = Shadow().observe(false, 0).observe(true, now - 1_000).observe(false, now),
        keys = KeySequence().press(VolumeKey.UP, now - 2_000)
            .press(VolumeKey.DOWN, now - 1_000).press(VolumeKey.UP, now),
        level = Level.STEADY, battery = 7, hour = 9, code = "0907", nowMs = now,
    )

    @Test fun noReadingsMeansNoAccess() {
        assertTrue(Signals().passed.isEmpty())
    }

    @Test fun exactLimitsPassTogether() {
        assertTrue(good.canUnlock)
        assertEquals(Gate.entries.toSet(), good.passed)
    }

    @Test fun removingAnyOneGateBlocksAdmission() {
        val cases = mapOf(
            Gate.LOCATION to good.copy(position = Position()),
            Gate.LIGHT to good.copy(lux = 81f),
            Gate.SHADOW to good.copy(shadow = Shadow()),
            Gate.KEYS to good.copy(keys = KeySequence()),
            Gate.LEVEL to good.copy(level = Level.SETTLING),
            Gate.CODE to good.copy(code = "0908"),
        )
        assertEquals(Gate.entries.toSet(), cases.keys)
        cases.forEach { (gate, signals) ->
            assertFalse(signals.canUnlock)
            assertEquals(good.passed - gate, signals.passed)
        }
    }

    @Test fun permissionAloneOrOnlyApproximateIsInsufficient() {
        for (access in Access.entries - Access.PRECISE) {
            assertFalse(good.copy(position = position.copy(access = access)).canUnlock)
        }
        assertFalse(position.copy(enabled = false).ready(now))
        assertFalse(position.copy(unavailable = true).ready(now))
        assertFalse(position.copy(fix = null).ready(now))
    }

    @Test fun oldFutureAndInaccurateFixesFail() {
        assertFalse(position.ready(now + 1))
        assertFalse(Fix(1f, now + 1).usableAt(now))
        for (invalid in listOf(0f, -1f, Float.NaN, 75.1f, Float.POSITIVE_INFINITY)) {
            assertFalse(Fix(invalid, now).usableAt(now))
        }
    }

    @Test fun missingSensorsFailEvenWithPreviouslyValidReadings() {
        for (kind in SensorKind.entries) {
            assertFalse(good.copy(missing = setOf(kind)).canUnlock)
        }
    }

    @Test fun zeroLuxIsDifferentFromMissingOrInvalidLight() {
        assertTrue(good.copy(lux = 0f).canUnlock)
        for (invalid in listOf(null, -1f, Float.NaN, 80.01f)) {
            assertFalse(good.copy(lux = invalid).canUnlock)
        }
    }

    @Test fun codeHandlesMidnightAndAFullBattery() {
        assertTrue(good.copy(hour = 0, battery = 100, code = "00100").canUnlock)
        assertTrue(good.copy(hour = 23, battery = 0, code = "2300").canUnlock)
        assertFalse(good.copy(code = "97").canUnlock)
        assertFalse(good.copy(battery = null).canUnlock)
        assertFalse(good.copy(battery = 101, code = "09101").canUnlock)
    }

    @Test fun batteryOrHourChangeInvalidatesPreviousCode() {
        assertFalse(good.copy(battery = 8).canUnlock)
        assertFalse(good.copy(hour = 10).canUnlock)
    }
}
