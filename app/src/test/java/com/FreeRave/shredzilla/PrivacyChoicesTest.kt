package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.pro.AdConsent
import com.FreeRave.shredzilla.services.Diagnostics
import com.FreeRave.shredzilla.services.HealthAccess
import com.FreeRave.shredzilla.services.HealthData
import com.FreeRave.shredzilla.services.PrivacyRegion
import com.google.android.gms.ads.AgeRestrictedTreatment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyChoicesTest {
    @Test fun europeanCountriesAreAskedFirst() {
        listOf("DE", "FR", "IE", "NO", "IS", "LI", "GB", "CH").forEach {
            assertTrue(it, PrivacyRegion.anyAsksFirst(listOf(it)))
        }
    }

    @Test fun networkCountriesComeInLowerCase() = assertTrue(PrivacyRegion.anyAsksFirst(listOf("de")))

    @Test fun oneMatchIsEnough() = assertTrue(PrivacyRegion.anyAsksFirst(listOf("eg", "", null, "FR")))

    @Test fun otherOrUnknownCountriesAreNotAsked() {
        assertFalse(PrivacyRegion.anyAsksFirst(listOf("eg", "US", "RU", "TR")))
        assertFalse(PrivacyRegion.anyAsksFirst(listOf(null, "", "001")))
    }

    @Test fun silenceIsNeverAYesWherePeopleMustBeAsked() {
        assertFalse(Diagnostics.shares(choice = null, mustAskFirst = true))
        assertTrue(Diagnostics.shares(choice = null, mustAskFirst = false))
    }

    @Test fun anAnswerWinsEverywhere() {
        listOf(true, false).forEach { region ->
            assertTrue(Diagnostics.shares(choice = true, mustAskFirst = region))
            assertFalse(Diagnostics.shares(choice = false, mustAskFirst = region))
        }
    }

    @Test fun adsMatchTheUsersAge() {
        assertEquals(AgeRestrictedTreatment.CHILD, AdConsent.treatmentFor(13))
        assertEquals(AgeRestrictedTreatment.CHILD, AdConsent.treatmentFor(15))
        assertEquals(AgeRestrictedTreatment.TEEN, AdConsent.treatmentFor(16))
        assertEquals(AgeRestrictedTreatment.TEEN, AdConsent.treatmentFor(17))
        assertEquals(AgeRestrictedTreatment.UNSPECIFIED, AdConsent.treatmentFor(18))
        assertEquals(AgeRestrictedTreatment.UNSPECIFIED, AdConsent.treatmentFor(null))
    }

    @Test fun onlyKnownAgesUnder16CountAsTooYoung() {
        assertTrue(AdConsent.isUnderAgeOfConsent(15))
        assertFalse(AdConsent.isUnderAgeOfConsent(16))
        assertFalse(AdConsent.isUnderAgeOfConsent(null))
    }

    @Test fun bodyDataNeedsAYesWherePeopleMustBeAsked() {
        assertEquals(HealthAccess.ASK, HealthData.access(choice = null, mustAskFirst = true, age = 30))
        assertEquals(HealthAccess.ASK, HealthData.access(choice = null, mustAskFirst = true, age = null))
        assertEquals(HealthAccess.ALLOWED, HealthData.access(choice = true, mustAskFirst = true, age = 16))
        assertEquals(HealthAccess.REFUSED, HealthData.access(choice = false, mustAskFirst = true, age = 30))
    }

    @Test fun nobodyUnder16IsAskedAboutBodyData() {
        listOf(null, true, false).forEach { choice ->
            assertEquals(HealthAccess.TOO_YOUNG, HealthData.access(choice, mustAskFirst = true, age = 15))
        }
    }

    @Test fun elsewhereBodyDataWorksUntilSomeoneSaysNo() {
        assertEquals(HealthAccess.ALLOWED, HealthData.access(choice = null, mustAskFirst = false, age = 14))
        assertEquals(HealthAccess.ALLOWED, HealthData.access(choice = null, mustAskFirst = false, age = null))
        assertEquals(HealthAccess.REFUSED, HealthData.access(choice = false, mustAskFirst = false, age = 30))
    }
}
