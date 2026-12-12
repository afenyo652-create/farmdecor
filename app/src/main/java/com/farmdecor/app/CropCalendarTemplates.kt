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


    const val JUTE_SOURCE = "https://plantuse.plantnet.org/en/Corchorus_olitorius_%28PROTA%29"
    private const val JUTE_SOURCE_LABEL = "Source: PROTA, Corchorus olitorius (jute mallow) production and harvesting guidance."

    /**
     * Repeated-leaf-harvest calendar for transplanted jute.
     * The crop cycle planting date must be the field transplanting date, not nursery sowing.
     * PROTA gives first cutting 4–6 weeks after transplanting, then every 2–3 weeks,
     * with 2–8 cuttings depending on crop performance.
     */
    fun juteTasks(
        cycle: CropProductionCycle,
        plotName: String,
        activityId: Long? = null
    ): List<FarmTask> {
        require(cycle.cropKey == "jute") { "This calendar is currently available for jute only." }
        require(cycle.plantedAt > 0L) { "Set the field planting or transplanting date before creating the crop calendar." }

        fun dueAt(daysAfterTransplanting: Int): Long =
            Calendar.getInstance().apply {
                timeInMillis = cycle.plantedAt
                add(Calendar.DAY_OF_YEAR, daysAfterTransplanting)
            }.timeInMillis

        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title,
            category = "Crop production",
            dueDate = dueAt(day),
            activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Jute · Plot: $plotName\\nSuggested timing: $timing\\n$guidance\\n$JUTE_SOURCE_LABEL\\n$JUTE_SOURCE\\nCalendar template: PROTA jute repeated leaf harvest"
                .take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return buildList {
            add(task(
                "Check jute establishment",
                7,
                "About one week after field transplanting; inspect rather than assume establishment.",
                "Check seedling survival, soil moisture and gaps. Replace failed seedlings where practical. Keep the bed adequately moist and well drained."
            ))
            add(task(
                "First jute leaf harvest",
                42,
                "Start checking from 4 weeks; the first cutting is commonly 4–6 weeks after transplanting.",
                "Harvest shoots about 20–30 cm long, cutting around 10–20 cm above ground so side shoots can regrow. Record the actual harvest date and quantity. If plants are not ready, postpone this task."
            ))
            for (cut in 2..8) {
                val day = 42 + (cut - 1) * 14
                add(task(
                    "Jute leaf harvest $cut",
                    day,
                    "Suggested follow-up check every 2 weeks after the first cutting; PROTA gives a 2–3 week interval.",
                    "Check regrowth and harvest only when shoots are suitable. The number of cuttings depends on crop vigour, variety, water, fertility and pest pressure; skip later cuttings if the stand is no longer productive. Record actual quantity."
                ))
            }
        }
    }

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
