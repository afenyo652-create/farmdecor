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
    val rowSpacingMinimumCm: Int,
    val rowSpacingMaximumCm: Int,
    val withinRowMinimumCm: Int,
    val withinRowMaximumCm: Int,
    val sourceLabel: String,
    val sourceUrl: String,
    val note: String
) {
    /** Backward-compatible lower bound for callers that expect a single row spacing. */
    val rowSpacingCm: Int get() = rowSpacingMinimumCm
}

object CropSpacingRecommendations {
    const val MAIZE_MOFA_SOURCE =
        "https://mofa.gov.gh/site/images/pdf/production_guides/GUIDE_TO_MAIZE_PRODUCTION.pdf"
    const val TOMATO_MOFA_SOURCE =
        "https://www.mofa.gov.gh/site/images/pdf/production_guides/TOMATO_Production_Guide.pdf"

    private val recommendations = listOf(
        CropSpacingRecommendation(
            cropKey = "maize",
            rowSpacingMinimumCm = 75,
            rowSpacingMaximumCm = 75,
            withinRowMinimumCm = 25,
            withinRowMaximumCm = 45,
            sourceLabel = "Ghana Ministry of Food and Agriculture, Maize Production Guide (2020), Table 1: Plant spacing.",
            sourceUrl = MAIZE_MOFA_SOURCE,
            note = "The guide gives a range within the row. Confirm the exact distance for the variety and local conditions with an agricultural extension officer."
        ),
        CropSpacingRecommendation(
            cropKey = "tomato",
            rowSpacingMinimumCm = 60,
            rowSpacingMaximumCm = 100,
            withinRowMinimumCm = 50,
            withinRowMaximumCm = 50,
            sourceLabel = "Ghana Ministry of Food and Agriculture, Tomato Production Guide (2020), Transplanting.",
            sourceUrl = TOMATO_MOFA_SOURCE,
            note = "The guide specifies 60 × 50 cm for dry-season, determinate or semi-determinate production, and 100 × 50 cm for rainy-season, indeterminate production. The estimate shows the range across both systems; use the spacing that matches your production conditions."
        )
    )

    fun forCrop(cropKey: String): CropSpacingRecommendation? =
        recommendations.firstOrNull { it.cropKey == cropKey }
}

@Composable
fun CropSpacingGuidance(cropKey: String) {
    val recommendation = CropSpacingRecommendations.forCrop(cropKey) ?: return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text("Recommended planting spacing", style = MaterialTheme.typography.titleSmall)
        val rowSpacing = if (recommendation.rowSpacingMinimumCm == recommendation.rowSpacingMaximumCm) {
            "${recommendation.rowSpacingMinimumCm} cm"
        } else {
            "${recommendation.rowSpacingMinimumCm}–${recommendation.rowSpacingMaximumCm} cm"
        }
        val withinSpacing = if (recommendation.withinRowMinimumCm == recommendation.withinRowMaximumCm) {
            "${recommendation.withinRowMinimumCm} cm"
        } else {
            "${recommendation.withinRowMinimumCm}–${recommendation.withinRowMaximumCm} cm"
        }
        Text("Between rows: $rowSpacing")
        Text("Within a row: $withinSpacing")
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
