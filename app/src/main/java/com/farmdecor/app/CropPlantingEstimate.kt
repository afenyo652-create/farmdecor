package com.farmdecor.app

import kotlin.math.floor
import kotlin.math.roundToLong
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
        require(recommendation.rowSpacingMinimumCm > 0 &&
            recommendation.rowSpacingMaximumCm >= recommendation.rowSpacingMinimumCm &&
            recommendation.withinRowMinimumCm > 0 &&
            recommendation.withinRowMaximumCm >= recommendation.withinRowMinimumCm) {
            "Planting spacing recommendation is invalid."
        }
        val closestRowMetres = recommendation.rowSpacingMinimumCm / 100.0
        val widestRowMetres = recommendation.rowSpacingMaximumCm / 100.0
        val closestWithinRowMetres = recommendation.withinRowMinimumCm / 100.0
        val widestWithinRowMetres = recommendation.withinRowMaximumCm / 100.0
        val minimum = floor(cultivatedAreaSquareMetres / (widestRowMetres * widestWithinRowMetres)).toInt()
        val maximum = floor(cultivatedAreaSquareMetres / (closestRowMetres * closestWithinRowMetres)).toInt()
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


/** Extrapolates a field stand count from a measured sample; this is an estimate, not a full-field count. */
data class CropStandCountEstimate(
    val estimatedPlantsInCultivatedArea: Long,
    val estimatedPlantsPerHectare: Long
)

object CropStandCountCalculator {
    fun estimate(
        cultivatedAreaSquareMetres: Double,
        plantsCounted: Int,
        sampleAreaSquareMetres: Double
    ): CropStandCountEstimate {
        require(cultivatedAreaSquareMetres.isFinite() && cultivatedAreaSquareMetres > 0.0)
        require(plantsCounted >= 0)
        require(sampleAreaSquareMetres.isFinite() && sampleAreaSquareMetres > 0.0 &&
            sampleAreaSquareMetres <= cultivatedAreaSquareMetres)
        val densityPerSquareMetre = plantsCounted.toDouble() / sampleAreaSquareMetres
        val total = densityPerSquareMetre * cultivatedAreaSquareMetres
        val perHectare = densityPerSquareMetre * 10_000.0
        require(total.isFinite() && perHectare.isFinite() && total <= Long.MAX_VALUE && perHectare <= Long.MAX_VALUE)
        return CropStandCountEstimate(total.roundToLong(), perHectare.roundToLong())
    }
}

@androidx.compose.runtime.Composable
fun CropStandCountEstimateView(cultivatedAreaText: String, plantsText: String, sampleAreaText: String) {
    val cultivatedArea = cultivatedAreaText.toDoubleOrNull()
    val plants = plantsText.toIntOrNull()
    val sampleArea = sampleAreaText.toDoubleOrNull()
    if (cultivatedArea == null || plants == null || sampleArea == null ||
        !cultivatedArea.isFinite() || !sampleArea.isFinite() || cultivatedArea <= 0.0 ||
        plants < 0 || sampleArea <= 0.0 || sampleArea > cultivatedArea) return
    val estimate = runCatching { CropStandCountCalculator.estimate(cultivatedArea, plants, sampleArea) }.getOrNull() ?: return
    androidx.compose.foundation.layout.Column(
        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp)
    ) {
        androidx.compose.material3.Text("Estimated field plant population", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
        androidx.compose.material3.Text("%,d plants across the cultivated area".format(java.util.Locale.US, estimate.estimatedPlantsInCultivatedArea))
        androidx.compose.material3.Text("%,d plants per hectare".format(java.util.Locale.US, estimate.estimatedPlantsPerHectare))
        androidx.compose.material3.Text(
            "This projects the sample count across the cultivated area. It is only as representative as the sample locations; count several typical sections and avoid paths, borders and unusually bare or dense patches.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
