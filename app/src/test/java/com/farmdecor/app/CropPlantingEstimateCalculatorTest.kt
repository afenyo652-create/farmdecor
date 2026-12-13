package com.farmdecor.app

import org.junit.Assert.assertEquals
import org.junit.Test

class CropPlantingEstimateCalculatorTest {
    private val maize = CropSpacingRecommendations.forCrop("maize")!!

    @Test
    fun estimatesMaizePlantingStationsAcrossSourcedSpacingRange() {
        val estimate = CropPlantingEstimateCalculator.estimateStations(100.0, maize)
        assertEquals(296, estimate.minimumStations)
        assertEquals(533, estimate.maximumStations)
    }

    @Test
    fun estimatesTomatoStationsAcrossBothMofaSpacingSystems() {
        val tomato = CropSpacingRecommendations.forCrop("tomato")!!
        val estimate = CropPlantingEstimateCalculator.estimateStations(100.0, tomato)
        assertEquals(200, estimate.minimumStations)
        assertEquals(333, estimate.maximumStations)
    }

    @Test
    fun estimatesGardenEggStationsAcrossSourcedWithinRowRange() {
        val recommendation = CropSpacingRecommendations.forCrop("garden_egg")!!
        val estimate = CropPlantingEstimateCalculator.estimateStations(100.0, recommendation)
        assertEquals(277, estimate.minimumStations)
        assertEquals(370, estimate.maximumStations)
    }

    @Test
    fun estimatesPlantainStationsUsingSquareSpacing() {
        val recommendation = CropSpacingRecommendations.forCrop("plantain")!!
        val estimate = CropPlantingEstimateCalculator.estimateStations(900.0, recommendation)
        assertEquals(100, estimate.minimumStations)
        assertEquals(100, estimate.maximumStations)
    }

    @Test
    fun estimatesCassavaStationsUsingGuideAverageSpacing() {
        val recommendation = CropSpacingRecommendations.forCrop("cassava")!!
        val estimate = CropPlantingEstimateCalculator.estimateStations(100.0, recommendation)
        assertEquals(100, estimate.minimumStations)
        assertEquals(100, estimate.maximumStations)
    }

    @Test
    fun estimatesBeansAcrossCowpeaGrowthHabitSpacingRange() {
        val recommendation = CropSpacingRecommendations.forCrop("beans")!!
        val estimate = CropPlantingEstimateCalculator.estimateStations(100.0, recommendation)
        assertEquals(266, estimate.minimumStations)
        assertEquals(1000, estimate.maximumStations)
    }

    @Test
    fun estimatesJuteMallowStationsAcrossGhanaLeafProductionSpacingRange() {
        val recommendation = CropSpacingRecommendations.forCrop("jute")!!
        val estimate = CropPlantingEstimateCalculator.estimateStations(100.0, recommendation)
        assertEquals(1333, estimate.minimumStations)
        assertEquals(3333, estimate.maximumStations)
    }

    @Test
    fun estimatesGroundnutAcrossNorthernGhanaVarietySpacingRange() {
        val recommendation = CropSpacingRecommendations.forCrop("groundnut")!!
        val estimate = CropPlantingEstimateCalculator.estimateStations(100.0, recommendation)
        assertEquals(1111, estimate.minimumStations)
        assertEquals(1333, estimate.maximumStations)
    }

    @Test
    fun scalesStationEstimateWithCultivatedArea() {
        val oneHectare = CropPlantingEstimateCalculator.estimateStations(10_000.0, maize)
        assertEquals(29_629, oneHectare.minimumStations)
        assertEquals(53_333, oneHectare.maximumStations)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroArea() {
        CropPlantingEstimateCalculator.estimateStations(0.0, maize)
    }
}


class CropStandCountCalculatorTest {
    @org.junit.Test
    fun extrapolatesSampleCountToCultivatedAreaAndHectare() {
        val estimate = CropStandCountCalculator.estimate(
            cultivatedAreaSquareMetres = 100.0,
            plantsCounted = 24,
            sampleAreaSquareMetres = 10.0
        )
        org.junit.Assert.assertEquals(240L, estimate.estimatedPlantsInCultivatedArea)
        org.junit.Assert.assertEquals(24_000L, estimate.estimatedPlantsPerHectare)
    }

    @org.junit.Test
    fun supportsZeroPlantsInSample() {
        val estimate = CropStandCountCalculator.estimate(100.0, 0, 10.0)
        org.junit.Assert.assertEquals(0L, estimate.estimatedPlantsInCultivatedArea)
    }

    @org.junit.Test(expected = IllegalArgumentException::class)
    fun rejectsSampleLargerThanCultivatedArea() {
        CropStandCountCalculator.estimate(10.0, 5, 11.0)
    }
}
