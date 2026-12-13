package com.farmdecor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropSuitabilityProfilesTest {
    @Test
    fun supportedProfilesUseTheGhanaNationalSoilClassReference() {
        assertEquals(
            listOf("S1", "S1b", "S3", "S3a", "S3b", "S3c", "N1b"),
            CropSuitabilityProfiles.forCrop("maize")?.referenceClasses
        )
        assertEquals(
            listOf("S1a", "S3a", "N1a", "N1d"),
            CropSuitabilityProfiles.forCrop("rice")?.referenceClasses
        )
        assertTrue(CropSuitabilityProfiles.SOURCE_URL.contains("mofa.gov.gh") ||
            CropSuitabilityProfiles.SOURCE_URL.contains("srid.mofa.gov.gh"))
    }

    @Test
    fun unsupportedCropsDoNotReceiveInventedSoilClassRatings() {
        assertNull(CropSuitabilityProfiles.forCrop("jute"))
        assertNull(CropSuitabilityProfiles.forCrop("beans"))
        assertFalse("jute" in CropSuitabilityProfiles.supportedCropKeys())
    }

    @Test
    fun vegetableProfileClearlyGroupsRatherThanPretendsToBeCropSpecific() {
        val tomato = CropSuitabilityProfiles.forCrop("tomato")
        val pepper = CropSuitabilityProfiles.forCrop("pepper")
        assertNotNull(tomato)
        assertTrue(tomato?.explanation?.contains("as a group") == true)
        assertTrue(pepper?.referenceClasses?.contains("N1b") == true)
        assertTrue("pepper" in CropSuitabilityProfiles.supportedCropKeys())
        assertTrue(pepper?.explanation?.contains("specifically mentions pepper") == true)
    }
}
