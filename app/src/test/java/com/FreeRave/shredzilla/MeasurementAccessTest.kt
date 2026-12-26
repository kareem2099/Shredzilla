package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.data.TrainingHistoryStore
import com.FreeRave.shredzilla.models.BodyMeasurement
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.11.0 hid body measurements outside Europe: loading the account took back the permission just given. */
class MeasurementAccessTest {
    private val store = TrainingHistoryStore { error("no database in this test") }
    private val entry = BodyMeasurement(takenAtMillis = 100, valuesCm = mapOf("waist" to 80.0))

    @Test fun `outside Europe loading the account keeps body data on`() {
        store.healthAllowed = true // the screen allows it first
        assertTrue(store.switchTo("a")) // then the account loads
        assertTrue(store.healthAllowed)
    }

    @Test fun `in Europe body data stays off until it's allowed after loading`() {
        store.switchTo("a")
        assertFalse(store.healthAllowed)
        store.healthAllowed = true
        assertFalse(store.switchTo("a")) // the same account again changes nothing
        assertTrue(store.healthAllowed)
    }

    @Test fun `signing out turns body data off`() {
        store.switchTo("a")
        store.healthAllowed = true
        store.reset()
        assertFalse(store.healthAllowed)
    }

    @Test fun `a measurement that can't be saved says so`() {
        store.switchTo("a")
        assertFalse(store.saveMeasurement(entry))
    }
}
