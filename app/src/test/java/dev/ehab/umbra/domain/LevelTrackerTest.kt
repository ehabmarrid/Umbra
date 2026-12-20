package dev.ehab.umbra.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelTrackerTest {
    private val tracker = LevelTracker()

    @Test fun flatStillPhoneNeedsFullInterval() {
        assertEquals(Level.WAITING, tracker.status(0))
        for (t in 0L..1500L step 100) {
            tracker.accept(0.1f, 0.1f, 9.81f, t)
            assertEquals(if (t < 1500) Level.SETTLING else Level.STEADY, tracker.status(t))
        }
    }

    @Test fun faceDownUprightAndFreeFallCannotPass() {
        for (z in listOf(-9.8f, 0f, 20f, Float.NaN)) {
            tracker.accept(0f, 0f, z, 100)
            assertEquals(Level.TILTED, tracker.status(100))
        }
        tracker.accept(0f, 9.8f, 0f, 300)
        assertEquals(Level.TILTED, tracker.status(300))
    }

    @Test fun slowDriftResetsTheHold() {
        for (t in 0L..1500L step 100) tracker.accept(t / 1000f, 0f, 9.8f, t)
        assertEquals(Level.SETTLING, tracker.status(1500))
    }

    @Test fun missingSamplesInvalidateACompletedHold() {
        for (t in 0L..1500L step 100) tracker.accept(0f, 0f, 9.8f, t)
        assertEquals(Level.WAITING, tracker.status(2001))
        tracker.accept(0f, 0f, 9.8f, 2010)
        assertEquals(Level.SETTLING, tracker.status(2010))
    }
}
