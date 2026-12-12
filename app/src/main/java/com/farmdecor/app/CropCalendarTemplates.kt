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

    const val RICE_SOURCE = "https://mofa.gov.gh/site/images/pdf/production_guides/RICE_Production_Guide.pdf"
    const val RICE_4R_SOURCE = "https://www.apni.net/wp-content/uploads/2024/06/4R-Rice-Cropping-Guide-N-Ghana.pdf"
    private const val RICE_SOURCE_LABEL = "Sources: Ghana MoFA Rice Production Guide; 4R Rice Cropping Guide for Northern Ghana."

    enum class RiceEstablishment { DIRECT_SEEDING, TRANSPLANTING }

    /**
     * Rice tasks are anchored to the field establishment date:
     * direct-seeded = field sowing date; transplanted = field transplanting date.
     * Nursery activities are deliberately not mixed into the transplanted field calendar.
     */
    fun riceTasks(
        cycle: CropProductionCycle,
        plotName: String,
        activityId: Long? = null,
        method: RiceEstablishment
    ): List<FarmTask> {
        require(cycle.cropKey == "rice") { "This calendar is currently available for rice only." }
        require(cycle.plantedAt > 0L) { "Set the field sowing or transplanting date before creating the rice calendar." }

        fun dueAt(days: Int): Long =
            Calendar.getInstance().apply {
                timeInMillis = cycle.plantedAt
                add(Calendar.DAY_OF_YEAR, days)
            }.timeInMillis

        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title,
            category = "Crop production",
            dueDate = dueAt(day),
            activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Rice · Plot: $plotName\\nEstablishment: ${if (method == RiceEstablishment.DIRECT_SEEDING) "Direct seeding" else "Transplanting"}\\nSuggested timing: $timing\\n$guidance\\n$RICE_SOURCE_LABEL\\n$RICE_SOURCE\\n$RICE_4R_SOURCE\\nCalendar template: Ghana rice ${method.name.lowercase().replace('_', ' ')}"
                .take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return if (method == RiceEstablishment.DIRECT_SEEDING) {
            listOf(
                task("Check rice field establishment", 7,
                    "About one week after direct seeding; inspect the stand and water conditions.",
                    "Check germination, gaps, weeds and water conditions appropriate to the rice ecology. Establishment varies with seed quality, moisture and field conditions."),
                task("Check first rice nutrient application", 14,
                    "MoFA describes the first application about one week after direct seeding; the 4R guide places basal application within 2–3 weeks after planting.",
                    "Use a soil test and local extension advice to confirm fertiliser type and rate. This reminder does not prescribe a quantity."),
                task("First rice weed-control check", 18,
                    "Around 2–3 weeks after direct seeding.",
                    "Inspect weed pressure and control weeds early using a method suitable for the field and planting system. Avoid damaging rice seedlings."),
                task("Check rice top-dressing stage", 45,
                    "The MoFA guide places the second application around 5–6 weeks after seedling emergence; the 4R guide gives 6–7 weeks after direct seeding.",
                    "Check crop stage and field condition first. Confirm nutrient type and rate with soil-test results or an agricultural extension officer; do not apply automatically.")
            )
        } else {
            listOf(
                task("Check transplanted rice establishment", 7,
                    "About one week after field transplanting.",
                    "Check seedling survival, missing hills, water depth and transplant shock. The MoFA guide describes transplanting young seedlings about 14–21 days after nursery sowing; nursery sowing is not the date used by this field calendar."),
                task("Check first rice nutrient application", 5,
                    "The 4R Northern Ghana guide gives 3–7 days after transplanting for basal application; MoFA gives 2–3 weeks.",
                    "Guidance differs by production context. Confirm the locally appropriate timing, fertiliser type and rate with an extension officer or soil test. This is an inspection reminder, not an automatic application."),
                task("First rice weed-control check", 18,
                    "Inspect weeds during the first 2–3 weeks after transplanting.",
                    "Check between rows and within hills. Use a weed-control approach suited to the planting arrangement and water management."),
                task("Check rice top-dressing stage", 28,
                    "The 4R Northern Ghana guide gives 3–4 weeks after transplanting.",
                    "Check crop stage and field condition first. Confirm nutrient type and rate with soil-test results or an agricultural extension officer; do not apply automatically.")
            )
        }
    }


    const val TOMATO_SOURCE = "https://www.mofa.gov.gh/site/images/pdf/production_guides/TOMATO_Production_Guide.pdf"
    private const val TOMATO_SOURCE_LABEL = "Source: Ghana Ministry of Food and Agriculture, Tomato Production Guide (2020)."

    /**
     * Tomato field calendar anchored to the date seedlings are transplanted into the plot.
     * MoFA gives harvest maturity as 60–85 days after seedlings are set out, depending on variety.
     * Tasks are inspection prompts; harvest readiness must be judged from fruit condition.
     */
    fun tomatoTasks(
        cycle: CropProductionCycle,
        plotName: String,
        activityId: Long? = null
    ): List<FarmTask> {
        require(cycle.cropKey == "tomato") { "This calendar is currently available for tomato only." }
        require(cycle.plantedAt > 0L) { "Set the field transplanting date before creating the tomato calendar." }

        fun dueAt(days: Int): Long =
            Calendar.getInstance().apply {
                timeInMillis = cycle.plantedAt
                add(Calendar.DAY_OF_YEAR, days)
            }.timeInMillis

        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title,
            category = "Crop production",
            dueDate = dueAt(day),
            activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Tomato · Plot: $plotName\\nSuggested timing: $timing\\n$guidance\\n$TOMATO_SOURCE_LABEL\\n$TOMATO_SOURCE\\nCalendar template: Ghana MoFA tomato field calendar"
                .take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return listOf(
            task("Check tomato transplant establishment", 7,
                "About one week after field transplanting.",
                "Check seedling survival, wilting, gaps and soil moisture. Maintain good drainage; tomato is sensitive to waterlogged soil."),
            task("Begin weekly tomato pest and disease scouting", 14,
                "Start monitoring from the seedling stage and continue at least weekly.",
                "Inspect lower leaves, stems and growing points for aphids, whiteflies, leaf mines, wilting and unusual spots. Record symptoms and use Grow Assistant for assessment when needed. Do not apply pesticides solely because this reminder appears."),
            task("Check tomato weed control", 21,
                "Inspect the field regularly during early growth; MoFA recommends timely, frequent shallow weeding.",
                "Remove weeds while avoiding damage to tomato roots. Keep the field clean throughout the season and maintain drainage."),
            task("Check tomato staking or plant support", 28,
                "Inspect plant growth and install or adjust supports before developing fruit rests on the soil.",
                "MoFA describes staking or caging to keep developing fruits off the ground. Choose a support system suited to the variety and growth habit."),
            task("Inspect tomato flowering and fruit development", 45,
                "Check crop development as flowering and fruit set progress; timing varies with variety and conditions.",
                "Look for fruit set, fruit damage, cracking, wilting and pest or disease symptoms. Keep water supply as consistent as practical and avoid waterlogging."),
            task("Begin checking tomato harvest readiness", 60,
                "MoFA gives 60–85 days from field transplanting to ripening, depending on variety.",
                "This is the start of the harvest inspection window, not a guaranteed harvest date. Check fruit colour and firmness; harvest at breaker or fully ripe firm stage according to the market."),
            task("Continue tomato harvest-readiness checks", 70,
                "Continue inspecting fruit during the 60–85 day maturity window.",
                "Once fruits begin turning red, inspect daily and pick those that are fully red and firm, but not hard. Record each actual harvest date and quantity."),
            task("Continue tomato harvest-readiness checks", 80,
                "Continue inspecting fruit during the 60–85 day maturity window.",
                "Harvest maturity varies by variety. Check fruit condition rather than relying on the calendar date; handle carefully and keep harvested fruit shaded."),
            task("Review tomato harvest maturity", 85,
                "End of the MoFA's typical 60–85 day ripening window; later varieties or conditions may take longer.",
                "If fruit is not ready, do not force harvest or mark the crop failed. Continue field inspections and record actual harvests as they occur.")
        )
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
