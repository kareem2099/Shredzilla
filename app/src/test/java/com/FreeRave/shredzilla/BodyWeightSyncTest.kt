package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.models.BodyMeasurement
import com.FreeRave.shredzilla.models.bodyWeightAfterDelete
import com.FreeRave.shredzilla.models.bodyWeightAfterSave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyWeightSyncTest {
    private fun m(id: String, at: Long, kg: Double?) = BodyMeasurement(id = id, takenAtMillis = at, valuesCm = emptyMap(), bodyWeightKg = kg)
    private val history = listOf(m("a", 100, 80.0), m("b", 200, 78.5), m("c", 300, null))

    @Test fun `a new newest weight goes to About you`() {
        assertEquals(77.0, bodyWeightAfterSave(history, m("", 400, 77.0))!!, 0.0)
    }

    @Test fun `editing an older entry keeps the newest weight`() {
        assertNull(bodyWeightAfterSave(history, m("a", 100, 81.0)))
    }

    @Test fun `editing the newest weighted entry updates it`() {
        assertEquals(78.0, bodyWeightAfterSave(history, m("b", 200, 78.0))!!, 0.0)
    }

    @Test fun `an entry without a weight changes nothing`() {
        assertNull(bodyWeightAfterSave(history, m("", 400, null)))
    }

    @Test fun `deleting the newest weight falls back to the one before`() {
        assertEquals(80.0, bodyWeightAfterDelete(history, history[1])!!, 0.0)
        assertNull(bodyWeightAfterDelete(history, history[0]))
        assertNull(bodyWeightAfterDelete(listOf(m("x", 1, 70.0)), m("x", 1, 70.0)))
    }
}
