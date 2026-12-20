package dev.ehab.umbra.domain

import dev.ehab.umbra.domain.VolumeKey.DOWN
import dev.ehab.umbra.domain.VolumeKey.UP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GesturesTest {
    private val open = Shadow().observe(false, 0)
    private val near = open.observe(true, 100)

    @Test fun mustStartUncoveredAndEndUncovered() {
        assertFalse(Shadow().observe(true, 0).observe(false, 1000).ready(1000))
        assertFalse(near.ready(1000))
        assertTrue(near.observe(false, 1000).ready(1000))
    }

    @Test fun coverDurationHasInclusiveBounds() {
        for (duration in listOf(299L, 300L, 3000L, 3001L)) {
            val end = 100 + duration
            assertEquals(duration in 300L..3000L, near.observe(false, end).ready(end))
        }
    }

    @Test fun duplicateSensorEventsDoNotRestartTheCover() {
        assertTrue(near.observe(true, 950).observe(false, 1000).ready(1000))
    }

    @Test fun repeatingTheFirstKeyRestartsThePattern() {
        val trial = KeySequence().press(UP, 0).press(UP, 500)
        assertEquals(1, trial.progress(500))
        assertTrue(trial.press(DOWN, 1000).press(UP, 1500).ready(1500))
    }

    @Test fun slowOrIncorrectSequenceCannotPass() {
        val firstTwo = KeySequence().press(UP, 0).press(DOWN, 500)
        assertTrue(firstTwo.press(UP, 4000).ready(4000))
        assertFalse(firstTwo.press(UP, 4001).ready(4001))
        assertEquals(0, firstTwo.press(DOWN, 1000).progress(1000))
        assertEquals(0, firstTwo.progress(4001))
    }

    @Test fun allGeneratedPatternsCanBeCompletedAndRetriedAfterExpiry() {
        repeat(50) {
            val keys = KeySequence.random()
            assertEquals(2, keys.pattern.toSet().size)
            val done = keys.pattern.foldIndexed(keys) { index, state, key ->
                state.press(key, index * 500L)
            }
            assertTrue(done.ready(91_000))
            assertFalse(done.ready(91_001))
            assertEquals(1, done.press(keys.pattern.first(), 91_002).progress(91_002))
        }
    }

    @Test fun shadowExpiresEvenWithoutFurtherSensorEvents() {
        val done = near.observe(false, 1000)
        assertTrue(done.ready(91_000))
        assertFalse(done.ready(91_001))
    }
}
