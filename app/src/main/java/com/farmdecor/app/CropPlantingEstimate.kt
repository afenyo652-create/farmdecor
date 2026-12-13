package com.farmdecor.app

import kotlin.math.floor
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp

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

@androidx.compose.runtime.Composable
fun CropPlantingStationEstimateView(cropKey: String, cultivatedAreaText: String) {
    val recommendation = CropSpacingRecommendations.forCrop(cropKey) ?: return
    val area = cultivatedAreaText.toDoubleOrNull()
    if (area == null || !area.isFinite() || area <= 0.0) return
    val estimate = CropPlantingEstimateCalculator.estimateStations(area, recommendation)
    androidx.compose.foundation.layout.Column(
        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp)
    ) {
        androidx.compose.material3.Text("Estimated planting stations", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
        androidx.compose.material3.Text("%,d–%,d positions".format(java.util.Locale.US, estimate.minimumStations, estimate.maximumStations))
        androidx.compose.material3.Text(
            "This is an area-based estimate using the recommended spacing range. It assumes the full cultivated area can be planted and does not account for paths, borders, irregular field layout, seed germination or plants surviving after thinning. It is not a count of established plants.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
