package com.farmdecor.app

import java.util.Calendar

/**
 * Sourced, editable task suggestions for Ghanaian crop production.
 *
 * The first template is maize-specific and follows the Ghana MoFA Maize Production Guide (2020).
 * Dates are reminders to inspect or act within a documented window, not guarantees of crop stage.
 */
object CropCalendarTemplates {
    const val MAIZE_SOURCE = "https://mofa.gov.gh/site/images/pdf/production_guides/GUIDE_TO_MAIZE_PRODUCTION.pdf"
    private const val SOURCE_LABEL = "Source: Ghana Ministry of Food and Agriculture, Maize Production Guide (2020)."

    fun maizeTasks(
        cycle: CropProductionCycle,
        plotName: String,
        activityId: Long? = null
    ): List<FarmTask> {
        require(cycle.cropKey == "maize") { "This calendar is currently available for maize only." }
        require(cycle.plantedAt > 0L) { "Set a planting date before creating the crop calendar." }

        fun dueAt(daysAfterPlanting: Int): Long =
            Calendar.getInstance().apply {
                timeInMillis = cycle.plantedAt
                add(Calendar.DAY_OF_YEAR, daysAfterPlanting)
            }.timeInMillis

        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title,
            category = "Crop production",
            dueDate = dueAt(day),
            activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Maize · Plot: $plotName\nSuggested timing: $timing\n$guidance\n$SOURCE_LABEL\n$MAIZE_SOURCE\nCalendar template: Ghana MoFA maize calendar"
                .take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return listOf(
            task(
                "Check maize emergence",
                8,
                "About 7–8 days after planting, when moisture and temperature are suitable.",
                "Check for an even stand and gaps. Replant missing stands where appropriate. Emergence timing varies with field conditions."
            ),
            task(
                "First nutrient application",
                14,
                "The guide gives 10–14 days after planting; this reminder is set at the end of that window.",
                "Confirm the correct fertiliser type and rate for this field with a soil test or local agricultural extension officer. Do not treat this reminder as a fertiliser-rate recommendation."
            ),
            task(
                "Begin Fall Armyworm monitoring",
                15,
                "About one week after germination; this date is estimated from the guide's 7–8 day emergence period.",
                "Inspect leaves and the plant whorl for window-pane holes, ragged feeding and frass. Use integrated pest management and seek local advice before applying any pesticide."
            ),
            task(
                "First hand weeding",
                30,
                "The guide recommends the first hand weeding at 25–35 days after planting.",
                "Remove weeds early to reduce competition. Adjust the exact day to weed pressure, soil moisture and field conditions."
            ),
            task(
                "Assess maize maturity and harvest readiness",
                90,
                "Begin checking from around 90 days; the guide gives approximately 90–115 days to physiological maturity depending on variety.",
                "This is an inspection reminder, not an automatic harvest date. Check physiological maturity, grain condition and the weather before harvesting. Record the actual harvest date and quantity in the crop cycle."
            )
        )
    }
}
