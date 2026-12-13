package com.farmdecor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CropSpacingRecommendationsTest {
    @Test
    fun maizeUsesGhanaMofaSpacingRangeAndSource() {
        val recommendation = CropSpacingRecommendations.forCrop("maize")

        requireNotNull(recommendation)
        assertEquals(75, recommendation.rowSpacingCm)
        assertEquals(25, recommendation.withinRowMinimumCm)
        assertEquals(45, recommendation.withinRowMaximumCm)
        assertEquals(CropSpacingRecommendations.MAIZE_MOFA_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun tomatoUsesGhanaMofaSeasonAndGrowthHabitSpacingRange() {
        val recommendation = CropSpacingRecommendations.forCrop("tomato")

        requireNotNull(recommendation)
        assertEquals(60, recommendation.rowSpacingMinimumCm)
        assertEquals(100, recommendation.rowSpacingMaximumCm)
        assertEquals(50, recommendation.withinRowMinimumCm)
        assertEquals(50, recommendation.withinRowMaximumCm)
        assertEquals(CropSpacingRecommendations.TOMATO_MOFA_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun unsupportedCropsDoNotReceiveInventedSpacing() {
        assertNull(CropSpacingRecommendations.forCrop("rice"))
        assertNull(CropSpacingRecommendations.forCrop("jute"))
        assertNull(CropSpacingRecommendations.forCrop("cassava"))
    }
}
