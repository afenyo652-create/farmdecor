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
 * Crop-to-soil-class references transcribed from MoFA Agriculture in Ghana:
 * Facts & Figures (2024), Appendix 12, sourced to CSIR-Soil Research Institute.
 *
 * These are national mapped soil classes, NOT texture-based rules. The app does not
 * know a plot's mapped class from a farmer's visual soil description, so this data
 * must never be turned into a plot pass/fail score.
 */
data class CropSuitabilityProfile(
    val cropKeys: Set<String>,
    val referenceClasses: List<String>,
    val explanation: String
)

object CropSuitabilityProfiles {
    const val SOURCE_URL =
        "https://srid.mofa.gov.gh/sites/default/files/2025-12/AGRICULTURE%20IN%20GHANA%20%28Facts%20%26%20Figures%29%202024.pdf"
    const val SOIL_MANAGEMENT_SOURCE_URL =
        "https://mofa.gov.gh/site/images/pdf/production_guides/Manual_on_Soil_Nutrient_Management.pdf"

    private val profiles = listOf(
        CropSuitabilityProfile(
            setOf("maize"),
            listOf("S1", "S1b", "S3", "S3a", "S3b", "S3c", "N1b"),
            "The national reference lists maize across several soil classes, including some imperfectly or poorly drained classes where irrigation or field management is relevant. The class description and local conditions matter."
        ),
        CropSuitabilityProfile(
            setOf("rice"),
            listOf("S1a", "S3a", "N1a", "N1d"),
            "The reference includes rice on medium to moderately heavy soils and identifies some poorly drained classes for rice, including paddy rice. This does not mean every wet or waterlogged plot is suitable; rice ecology, water control and local advice matter."
        ),
        CropSuitabilityProfile(
            setOf("cassava"),
            listOf("S1", "S3", "S3c", "S4a", "N1b"),
            "The reference lists cassava across several classes, including some gravelly or shallow soils for hand cultivation. Soil depth, stones, slope and erosion risk still matter."
        ),
        CropSuitabilityProfile(
            setOf("yam"),
            listOf("S1", "S1b"),
            "The national reference includes yam in the S1 and savanna-transition S1b groups. It does not establish suitability from texture alone."
        ),
        CropSuitabilityProfile(
            setOf("cocoyam"),
            listOf("S1", "S1a"),
            "The national reference includes cocoyam in both the S1 and S1a groups."
        ),
        CropSuitabilityProfile(
            setOf("plantain"),
            listOf("S1"),
            "The national reference includes plantain in the S1 group."
        ),
        CropSuitabilityProfile(
            setOf("banana"),
            listOf("S1a"),
            "The national reference includes banana in the S1a group, described as non-gravelly medium to moderately heavy textured soils."
        ),
        CropSuitabilityProfile(
            setOf("groundnut"),
            listOf("S1b", "S4b"),
            "The national reference includes groundnut in the savanna-transition S1b group and notes sandy areas within S4b may be used for groundnut."
        ),
        CropSuitabilityProfile(
            setOf("tomato", "okra", "garden_egg", "onion"),
            listOf("S1a", "S3", "S3a", "N1a"),
            "The reference lists vegetables as a group in these soil classes. It does not provide a separate class rating for this particular vegetable, so variety, drainage, water management and local conditions need further assessment."
        )
    )

    private val pepperProfile = CropSuitabilityProfile(setOf("pepper"), listOf("S1a", "S3", "S3a", "N1a", "N1b"), "The national reference lists vegetables as a group in several classes and specifically mentions pepper as a possible crop on N1b terrace-derived alluvial soils. N1b has rounded pebbles and limits on mechanized cultivation; this is not a blanket recommendation for every pepper plot.")

    fun forCrop(cropKey: String): CropSuitabilityProfile? =
        profiles.firstOrNull { cropKey in it.cropKeys } ?: pepperProfile.takeIf { cropKey in it.cropKeys }

    fun supportedCropKeys(): Set<String> = profiles.flatMap { it.cropKeys }.toSet() + pepperProfile.cropKeys
}

/**
 * The available plot observations are not equivalent to a CSIR mapped soil class.
 * Until a plot has a verified mapped class (and the other locally relevant evidence),
 * FarmDecor must not return a suitable/unsuitable verdict from visual observations.
 */
enum class CropSuitabilityAssessmentStatus {
    CROP_REFERENCE_UNAVAILABLE,
    PLOT_NOT_SELECTED,
    INSUFFICIENT_INFORMATION
}

data class CropSuitabilityAssessment(
    val status: CropSuitabilityAssessmentStatus,
    val message: String
)

object CropSuitabilityAssessmentEngine {
    fun assess(cropKey: String, plot: LandPlot?): CropSuitabilityAssessment {
        if (CropSuitabilityProfiles.forCrop(cropKey) == null) {
            return CropSuitabilityAssessment(
                CropSuitabilityAssessmentStatus.CROP_REFERENCE_UNAVAILABLE,
                "No verified Ghana soil-class reference is available for this crop yet."
            )
        }
        if (plot == null) {
            return CropSuitabilityAssessment(
                CropSuitabilityAssessmentStatus.PLOT_NOT_SELECTED,
                "Select a plot to review its recorded growing conditions."
            )
        }
        return CropSuitabilityAssessment(
            CropSuitabilityAssessmentStatus.INSUFFICIENT_INFORMATION,
            "Not enough verified information to assess this plot. The recorded soil texture and other observations cannot identify its CSIR mapped soil class."
        )
    }
}

@Composable
fun CropSuitabilityProfileCard(cropKey: String, plot: LandPlot?) {
    val profile = CropSuitabilityProfiles.forCrop(cropKey)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text("Ghana soil suitability reference", style = MaterialTheme.typography.titleSmall)
        if (profile == null) {
            Text(
                "A crop-specific soil-class reference has not yet been added for this crop. FarmDecor will not guess its soil requirements.",
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text("National soil classes mentioned: ${profile.referenceClasses.joinToString()}", style = MaterialTheme.typography.bodyMedium)
            Text(profile.explanation, style = MaterialTheme.typography.bodySmall)
        }
        val assessment = CropSuitabilityAssessmentEngine.assess(cropKey, plot)
        Text(
            when (assessment.status) {
                CropSuitabilityAssessmentStatus.CROP_REFERENCE_UNAVAILABLE -> "Plot assessment: Not available"
                CropSuitabilityAssessmentStatus.PLOT_NOT_SELECTED -> "Plot assessment: Select a plot"
                CropSuitabilityAssessmentStatus.INSUFFICIENT_INFORMATION -> "Plot assessment: Not enough information"
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(assessment.message, style = MaterialTheme.typography.bodySmall)
        if (plot != null) {
            val recorded = listOf(
                plot.soilTexture.takeIf { it != "UNKNOWN" }?.let { "Soil texture: ${it.lowercase()}" },
                plot.drainage.takeIf { it != "UNKNOWN" }?.let { "Drainage: ${it.lowercase().replace('_', ' ')}" },
                plot.waterAvailability.takeIf { it != "UNKNOWN" }?.let { "Water: ${it.lowercase().replace('_', ' ')}" },
                plot.sunlight.takeIf { it != "UNKNOWN" }?.let { "Sunlight: ${it.lowercase()}" }
            ).filterNotNull()
            Text("Recorded for ${plot.name}", style = MaterialTheme.typography.labelLarge)
            Text(
                if (recorded.isEmpty()) "No growing conditions recorded for this plot yet."
                else recorded.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Text(
            "This is a national reference, not a diagnosis of this plot. A mapped soil class cannot be inferred from the soil texture selected above. Soil depth, slope, fertility, pH, rainfall and water control may change the decision. Seek local extension advice or soil testing where needed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Sources: MoFA, Agriculture in Ghana: Facts & Figures (2024), Appendix 12 (CSIR-Soil Research Institute); MoFA/CSIR, Extension Manual on Soil Nutrient Management (2018).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(CropSuitabilityProfiles.SOURCE_URL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(CropSuitabilityProfiles.SOIL_MANAGEMENT_SOURCE_URL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}
