package com.farmdecor.app

import kotlin.math.floor

/** Approximate number of planting stations from cultivated area and sourced spacing. */
data class CropPlantingStationEstimate(
    val minimumStations: Int,
    val maximumStations: Int
)

object CropPlantingEstimateCalculator {
    fun estimateStations(
        cultivatedAreaSquareMetres: Double,
        recommendation: CropSpacingRecommendation
    ): CropPlantingStationEstimate {
        require(cultivatedAreaSquareMetres.isFinite() && cultivatedAreaSquareMetres > 0.0) {
            "Cultivated area must be greater than zero."
        }
        require(recommendation.rowSpacingCm > 0 &&
            recommendation.withinRowMinimumCm > 0 &&
            recommendation.withinRowMaximumCm >= recommendation.withinRowMinimumCm) {
            "Planting spacing recommendation is invalid."
        }
        val rowMetres = recommendation.rowSpacingCm / 100.0
        val closestWithinRowMetres = recommendation.withinRowMinimumCm / 100.0
        val widestWithinRowMetres = recommendation.withinRowMaximumCm / 100.0
        val minimum = floor(cultivatedAreaSquareMetres / (rowMetres * widestWithinRowMetres)).toInt()
        val maximum = floor(cultivatedAreaSquareMetres / (rowMetres * closestWithinRowMetres)).toInt()
        return CropPlantingStationEstimate(minimum, maximum)
    }
}
