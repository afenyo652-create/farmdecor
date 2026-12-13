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
    const val GARDEN_EGG_GHANA_CURRICULUM_SOURCE =
        "https://curriculumresources.edu.gh/wp-content/uploads/2025/09/Agriculture-TM.pdf"
    const val PLANTAIN_GHANA_GUIDE_SOURCE =
        "https://s24.q4cdn.com/382246808/files/doc_downloads/operations_projects/africa/documents/AILAP%E2%80%93AhafoSouthProjectAnnex11a_1_0.pdf"
    const val CASSAVA_GHANA_GUIDE_SOURCE = PLANTAIN_GHANA_GUIDE_SOURCE
    const val BEANS_IITA_SOURCE =
        "https://cgspace.cgiar.org/server/api/core/bitstreams/bed4f4a6-896c-40a9-8839-3baf3ce1f00d/content"
    const val GROUNDNUT_NORTHERN_GHANA_SOURCE =
        "https://www.apni.net/wp-content/uploads/2023/06/4R-Groundnut-Guide-N-Ghana.pdf"
    const val JUTE_MALLOW_GHANA_SOURCE =
        "https://www.hortifresh.org/wp-content/uploads/CatalogueIndigenousVeg_2021_online.pdf"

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
        ),
        CropSpacingRecommendation(
            cropKey = "garden_egg",
            rowSpacingMinimumCm = 60,
            rowSpacingMaximumCm = 60,
            withinRowMinimumCm = 45,
            withinRowMaximumCm = 60,
            sourceLabel = "Ghana Ministry of Education, Agriculture Teacher Manual for Senior High Schools, Year Two (2025), Garden eggs.",
            sourceUrl = GARDEN_EGG_GHANA_CURRICULUM_SOURCE,
            note = "The Ghana curriculum manual describes nursery raising followed by transplanting, with 60 cm between rows and 45–60 cm between plants in a row. Actual spacing may vary by cultivar and production system."
        ),
        CropSpacingRecommendation(
            cropKey = "plantain",
            rowSpacingMinimumCm = 300,
            rowSpacingMaximumCm = 300,
            withinRowMinimumCm = 300,
            withinRowMaximumCm = 300,
            sourceLabel = "Ahafo South Project Agricultural Improvement and Land Access Programme, Plantain Production Guide.",
            sourceUrl = PLANTAIN_GHANA_GUIDE_SOURCE,
            note = "The Ghana plantain guide gives 3 m × 3 m spacing for the recommended plantain types. This estimate is for that square planting layout; adjust for cultivar and farm design with local extension advice."
        ),
        CropSpacingRecommendation(
            cropKey = "cassava",
            rowSpacingMinimumCm = 100,
            rowSpacingMaximumCm = 100,
            withinRowMinimumCm = 100,
            withinRowMaximumCm = 100,
            sourceLabel = "Ahafo South Project Agricultural Improvement and Land Access Programme, Cassava Production Guide (2006), Planting and Spacing.",
            sourceUrl = CASSAVA_GHANA_GUIDE_SOURCE,
            note = "The guide gives an average spacing of 1 m × 1 m for cassava. This is a basic sole-crop estimate; intercropping, variety and branching habit can require different spacing."
        ),
        CropSpacingRecommendation(
            cropKey = "beans",
            rowSpacingMinimumCm = 50,
            rowSpacingMaximumCm = 75,
            withinRowMinimumCm = 20,
            withinRowMaximumCm = 50,
            sourceLabel = "IITA, Guide to Cowpea Production in West Africa (2018), Sowing and spacing for cowpea.",
            sourceUrl = BEANS_IITA_SOURCE,
            note = "FarmDecor's Beans crop is cowpea (black-eyed peas). The guide gives different combinations by growth habit: erect 50 × 20 cm, semi-erect 75 × 25–30 cm, and prostrate 75 × 40–50 cm. This estimate spans those systems; choose the spacing for the actual variety and whether it is sole-cropped or intercropped."
        ),
        CropSpacingRecommendation(
            cropKey = "jute",
            rowSpacingMinimumCm = 30,
            rowSpacingMaximumCm = 50,
            withinRowMinimumCm = 10,
            withinRowMaximumCm = 15,
            sourceLabel = "University for Development Studies and HortiFresh, Catalogue of Selected Indigenous Vegetables in Ghana (2020), Jute mallow.",
            sourceUrl = JUTE_MALLOW_GHANA_SOURCE,
            note = "For jute mallow grown for leaves, the Ghana catalogue describes direct sowing in lines 30–50 cm apart, with 10–15 cm between plants in a row. Transplanting is less reliable; the estimate does not apply to fibre-jute production."
        ),
        CropSpacingRecommendation(
            cropKey = "groundnut",
            rowSpacingMinimumCm = 50,
            rowSpacingMaximumCm = 60,
            withinRowMinimumCm = 15,
            withinRowMaximumCm = 15,
            sourceLabel = "African Plant Nutrition Institute and CSIR-Savanna Agricultural Research Institute, 4R Groundnut Cropping Guide for Northern Ghana (2023).",
            sourceUrl = GROUNDNUT_NORTHERN_GHANA_SOURCE,
            note = "The Northern Ghana guide gives 50 cm between rows for erect varieties and 60 cm for spreading varieties, with 15 cm between planting holes. Select the row spacing that matches the variety."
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
