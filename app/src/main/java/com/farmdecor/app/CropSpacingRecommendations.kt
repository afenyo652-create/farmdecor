package com.farmdecor.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Traceable planting-spacing guidance. A recommendation is exposed only where the
 * cited source supports it; unsupported crops are intentionally left blank.
 */
data class CropSpacingRecommendation(
    val cropKey: String,
    val rowSpacingCm: Int,
    val withinRowMinimumCm: Int,
    val withinRowMaximumCm: Int,
    val sourceLabel: String,
    val sourceUrl: String,
    val note: String
)

object CropSpacingRecommendations {
    const val MAIZE_MOFA_SOURCE =
        "https://mofa.gov.gh/site/images/pdf/production_guides/GUIDE_TO_MAIZE_PRODUCTION.pdf"

    private val maize = CropSpacingRecommendation(
        cropKey = "maize",
        rowSpacingCm = 75,
        withinRowMinimumCm = 25,
        withinRowMaximumCm = 45,
        sourceLabel = "Ghana Ministry of Food and Agriculture, Maize Production Guide (2020), Table 1: Plant spacing.",
        sourceUrl = MAIZE_MOFA_SOURCE,
        note = "The guide gives a range within the row. Confirm the exact distance for the variety and local conditions with an agricultural extension officer."
    )

    fun forCrop(cropKey: String): CropSpacingRecommendation? =
        when (cropKey) {
            "maize" -> maize
            else -> null
        }
}

@Composable
fun CropSpacingGuidance(cropKey: String) {
    val recommendation = CropSpacingRecommendations.forCrop(cropKey) ?: return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text("Recommended planting spacing", style = MaterialTheme.typography.titleSmall)
        Text("Between rows: ${recommendation.rowSpacingCm} cm")
        Text(
            "Within a row: ${recommendation.withinRowMinimumCm}–${recommendation.withinRowMaximumCm} cm"
        )
        Text(
            recommendation.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Source: ${recommendation.sourceLabel} ${recommendation.sourceUrl}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
