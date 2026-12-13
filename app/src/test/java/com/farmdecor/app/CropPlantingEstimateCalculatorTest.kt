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
