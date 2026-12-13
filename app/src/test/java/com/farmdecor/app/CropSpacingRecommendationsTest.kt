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
    fun gardenEggUsesGhanaCurriculumSpacing() {
        val recommendation = CropSpacingRecommendations.forCrop("garden_egg")
        requireNotNull(recommendation)
        assertEquals(60, recommendation.rowSpacingMinimumCm)
        assertEquals(45, recommendation.withinRowMinimumCm)
        assertEquals(60, recommendation.withinRowMaximumCm)
        assertEquals(CropSpacingRecommendations.GARDEN_EGG_GHANA_CURRICULUM_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun plantainUsesGhanaGuideSquareSpacing() {
        val recommendation = CropSpacingRecommendations.forCrop("plantain")
        requireNotNull(recommendation)
        assertEquals(300, recommendation.rowSpacingMinimumCm)
        assertEquals(300, recommendation.withinRowMinimumCm)
        assertEquals(CropSpacingRecommendations.PLANTAIN_GHANA_GUIDE_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun cassavaUsesGhanaGuideAverageSpacing() {
        val recommendation = CropSpacingRecommendations.forCrop("cassava")
        requireNotNull(recommendation)
        assertEquals(100, recommendation.rowSpacingMinimumCm)
        assertEquals(100, recommendation.withinRowMinimumCm)
        assertEquals(CropSpacingRecommendations.CASSAVA_GHANA_GUIDE_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun beansUsesCowpeaGrowthHabitSpacingRange() {
        val recommendation = CropSpacingRecommendations.forCrop("beans")
        requireNotNull(recommendation)
        assertEquals(50, recommendation.rowSpacingMinimumCm)
        assertEquals(75, recommendation.rowSpacingMaximumCm)
        assertEquals(20, recommendation.withinRowMinimumCm)
        assertEquals(50, recommendation.withinRowMaximumCm)
        assertEquals(CropSpacingRecommendations.BEANS_IITA_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun juteMallowUsesGhanaCatalogueLeafProductionSpacing() {
        val recommendation = CropSpacingRecommendations.forCrop("jute")
        requireNotNull(recommendation)
        assertEquals(30, recommendation.rowSpacingMinimumCm)
        assertEquals(50, recommendation.rowSpacingMaximumCm)
        assertEquals(10, recommendation.withinRowMinimumCm)
        assertEquals(15, recommendation.withinRowMaximumCm)
        assertEquals(CropSpacingRecommendations.JUTE_MALLOW_GHANA_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun groundnutUsesNorthernGhanaVarietySpacing() {
        val recommendation = CropSpacingRecommendations.forCrop("groundnut")
        requireNotNull(recommendation)
        assertEquals(50, recommendation.rowSpacingMinimumCm)
        assertEquals(60, recommendation.rowSpacingMaximumCm)
        assertEquals(15, recommendation.withinRowMinimumCm)
        assertEquals(CropSpacingRecommendations.GROUNDNUT_NORTHERN_GHANA_SOURCE, recommendation.sourceUrl)
    }

    @Test
    fun unsupportedCropsDoNotReceiveInventedSpacing() {
        assertNull(CropSpacingRecommendations.forCrop("rice"))
        assertNull(CropSpacingRecommendations.forCrop("banana"))
    }
}
