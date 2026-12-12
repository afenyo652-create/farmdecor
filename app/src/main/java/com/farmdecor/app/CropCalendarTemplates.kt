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


    const val PEPPER_SOURCE = "https://mofa.gov.gh/site/images/pdf/production_guides/Pepper_Production.pdf"
    private const val PEPPER_SOURCE_LABEL = "Source: Ghana Ministry of Food and Agriculture, Pepper Production Guide."

    /**
     * Pepper field calendar anchored to field transplanting, not nursery sowing.
     * MoFA: first harvest 6–8 weeks after transplanting; second harvest 10–14 days later;
     * subsequent harvests weekly. Picking may continue beyond six months where crop health allows.
     */
    fun pepperTasks(
        cycle: CropProductionCycle,
        plotName: String,
        activityId: Long? = null
    ): List<FarmTask> {
        require(cycle.cropKey == "pepper") { "This calendar is currently available for pepper only." }
        require(cycle.plantedAt > 0L) { "Set the field transplanting date before creating the pepper calendar." }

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
            notes = "Crop: Pepper · Plot: $plotName\\nSuggested timing: $timing\\n$guidance\\n$PEPPER_SOURCE_LABEL\\n$PEPPER_SOURCE\\nCalendar template: Ghana MoFA pepper field calendar"
                .take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return listOf(
            task("Check pepper transplant establishment", 7,
                "About one week after field transplanting.",
                "Check seedling survival, wilting and gaps. Keep soil moisture adequate while seedlings establish and avoid waterlogging."),
            task("Begin frequent pepper pest and disease scouting", 8,
                "Start at seedling stage and continue frequent checks throughout the crop.",
                "Inspect lower leaf surfaces, stems, shoots and growing points for aphids, curling, honeydew and other unusual symptoms. MoFA advises checking for aphids at least three times a week. Record symptoms and use Grow Assistant for assessment; do not spray solely because this reminder appears."),
            task("Check pepper nutrition and crop growth", 14,
                "Review crop growth around two weeks after transplanting.",
                "Inspect plant vigour, leaf colour and field conditions. Use soil-test results and local extension advice to decide whether any nutrient application is needed. This reminder does not prescribe fertiliser type or rate."),
            task("First pepper weed-control check", 21,
                "MoFA recommends weeding 2–3 weeks after transplanting.",
                "Remove weeds while avoiding root damage. Earth up around stems where appropriate and maintain drainage."),
            task("Check pepper staking and flowering", 35,
                "Inspect plant support as growth and fruit load increase; check flowering as it develops.",
                "Stake plants where needed to prevent lodging, especially when carrying heavy fruit. Maintain adequate moisture during flowering and fruit development."),
            task("Repeat pepper weed-control check", 42,
                "Repeat about three weeks after the first weeding, or sooner if weed pressure requires it.",
                "Inspect weed pressure and repeat timely control as needed. Mulching may help conserve moisture and suppress weeds."),
            task("Begin checking pepper harvest readiness", 42,
                "MoFA gives first harvest at about 6–8 weeks after transplanting.",
                "Harvest red-ripe or green fruits according to market demand and variety. Check fruit maturity rather than relying only on this date. Record the actual harvest date and quantity."),
            task("Second pepper harvest check", 54,
                "The second picking is commonly 10–14 days after the first harvest.",
                "Pick market-ready fruits carefully by snapping the stalk. Remove damaged or fallen fruit and record quantity and quality."),
            task("Continue weekly pepper harvest checks", 63,
                "After the second picking, MoFA recommends weekly harvests while the crop remains productive.",
                "Inspect for market-ready fruits and harvest according to buyer preference. Continue weekly checks; yields may decline after about the 11th week, but harvest can continue beyond six months if crop health permits. Record each actual picking.")
        )
    }


    const val ONION_SOURCE = "https://mofa.gov.gh/site/images/pdf/production_guides/onion_production_guide.pdf"
    private const val ONION_SOURCE_LABEL = "Source: Ghana Ministry of Food and Agriculture, Onion Production Guide."

    /**
     * Bulb onion field calendar anchored to transplanting into the production plot.
     * MoFA gives bulb maturity at 80–105 days after transplanting. Dates are inspection prompts.
     */
    fun onionTasks(
        cycle: CropProductionCycle,
        plotName: String,
        activityId: Long? = null
    ): List<FarmTask> {
        require(cycle.cropKey == "onion") { "This calendar is currently available for onion only." }
        require(cycle.plantedAt > 0L) { "Set the field transplanting date before creating the onion calendar." }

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
            notes = "Crop: Onion · Plot: $plotName\\nSuggested timing: $timing\\n$guidance\\n$ONION_SOURCE_LABEL\\n$ONION_SOURCE\\nCalendar template: Ghana MoFA onion bulb production"
                .take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return listOf(
            task("Check onion transplant establishment", 7,
                "About one week after field transplanting.",
                "Check seedling survival, upright growth, gaps and soil moisture. Irrigate after transplanting and maintain adequate moisture until seedlings establish, while avoiding waterlogging."),
            task("Begin onion pest and disease scouting", 10,
                "Start early and continue regular inspections throughout the crop.",
                "Inspect older leaves and leaf bases for thrips: silvery spots or patches and small black excreta dots. Check for unusual leaf spots, tip dieback and rotting. Record symptoms and use Grow Assistant for assessment; do not apply pesticides solely because this reminder appears."),
            task("First onion weed-control check", 21,
                "MoFA recommends weeding 2–3 weeks after transplanting.",
                "Remove weeds carefully because onion roots are shallow. Hoe shallowly to avoid root damage and earth up gently around stems where appropriate."),
            task("Repeat onion weed-control check", 42,
                "Repeat about three weeks after the first weeding, or sooner when weed pressure requires it.",
                "Inspect the whole bed and remove competing weeds without damaging shallow roots. Mulching may help suppress weeds."),
            task("Third onion weed and bulb-development check", 63,
                "Repeat weeding about every three weeks as necessary; inspect bulb development.",
                "Check whether bulbs are beginning to swell and whether the crop has adequate, even moisture. Avoid deep hoeing and avoid waterlogging."),
            task("Inspect onion bulb enlargement", 70,
                "Inspect bulb development as the crop approaches the expected maturity window.",
                "Check bulb size, neck development, leaf condition and soil moisture. Maintain moisture during bulb enlargement, but avoid excessive irrigation and waterlogging."),
            task("Begin checking onion harvest maturity", 80,
                "MoFA gives typical bulb maturity at 80–105 days after transplanting.",
                "Look for mature tops beginning to topple from the neck while leaves are still green, followed by yellowing. This is an inspection reminder, not a fixed harvest date. Lift a sample carefully to assess bulb maturity."),
            task("Continue onion harvest-readiness checks", 92,
                "Continue inspecting within the 80–105 day maturity window.",
                "Harvest when bulbs are mature and tops have begun to fall; avoid waiting until foliage is completely dry. Lift bulbs carefully to prevent skin damage. If not mature, continue monitoring."),
            task("Review onion harvest maturity and curing", 105,
                "End of MoFA's typical 80–105 day maturity window; variety and conditions may extend it.",
                "Do not force harvest if bulbs are immature. Once harvested, dry bulbs in the sun for about one week as described by MoFA, protecting them from damage and excessive wetting. Record actual harvest date and quantity.")
        )
    }


    const val CASSAVA_SOURCE = "https://www.accessagriculture.org/sites/default/files/2026-01/Potentially%20Important%20Food%20Plants%20of%20Ghana_English.pdf"
    const val CASSAVA_VARIETY_SOURCE = "https://www.csir.org.gh/images/new/csir_media/forms/newsletter/crop%20varieties%20released%20and%20registered%20in%20ghana.pdf"
    private const val CASSAVA_SOURCE_LABEL = "Sources: Potentially Important Food Plants of Ghana; CSIR Ghana released and registered crop varieties."

    /** Cassava calendar anchored to planting stem cuttings. Harvest reminders are maturity inspections only. */
    fun cassavaTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "cassava") { "This calendar is currently available for cassava only." }
        require(cycle.plantedAt > 0L) { "Set the cassava stem-cutting planting date before creating the crop calendar." }

        fun dueAt(days: Int): Long = Calendar.getInstance().apply {
            timeInMillis = cycle.plantedAt
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis

        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title,
            category = "Crop production",
            dueDate = dueAt(day),
            activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Cassava · Plot: $plotName · Variety: ${cycle.varietyName.ifBlank { "Not recorded" }}\\nSuggested timing: $timing\\n$guidance\\n$CASSAVA_SOURCE_LABEL\\n$CASSAVA_SOURCE\\n$CASSAVA_VARIETY_SOURCE\\nCalendar template: Ghana cassava field and maturity checks".take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return listOf(
            task("Check cassava cutting establishment", 7, "About one week after planting stem cuttings.",
                "Check that cuttings remain in place and are sprouting. Inspect gaps, soil moisture and drainage. Replace failed cuttings where practical using healthy planting material."),
            task("First cassava weed-control check", 21, "Begin early weed control during the first 2–3 weeks after planting.",
                "Inspect the whole plot and control weeds before they compete strongly with young cassava. Avoid damaging emerging shoots and roots."),
            task("Review cassava early weed control", 56, "The critical weed-control period is approximately 2–8 weeks after planting.",
                "Check whether the crop canopy is establishing and whether weeds remain competitive. Continue controlling weeds as needed; do not assume the field is weed-free after this reminder."),
            task("Inspect cassava stand and crop health", 90, "Around three months after planting; inspect growth rather than assume a fixed stage.",
                "Check plant survival, canopy development, nutrient stress, waterlogging and symptoms of cassava pests or diseases. Record unusual symptoms and use Grow Assistant for assessment."),
            task("Review cassava variety and possible harvest window", 180, "Six-month review only. Some early varieties may be approaching harvest, while many varieties require longer.",
                "Check the recorded variety's official maturity information and the intended market or processing use. Inspect sample plants only where appropriate; do not harvest solely because this reminder is due."),
            task("Inspect cassava root development and maturity", 270, "Nine-month review. Published Ghana guidance includes varieties harvested around 6–9 months, while others take 10–15 months or longer.",
                "Check variety-specific maturity, root size, soil cracking around the base and stem maturity. Dig a sample plant carefully if needed and assess root quality. Leave immature crops growing."),
            task("Review cassava harvest readiness", 365, "Twelve-month review, not a universal harvest deadline. Some CSIR varieties are listed at 12–15 months.",
                "Confirm the variety's expected maturity and buyer or processing requirements. Harvest only when roots meet the intended use and quality. Cassava roots deteriorate quickly after lifting, so coordinate harvesting with transport, processing or sale and record actual quantity.")
        )
    }


    const val PLANTAIN_SOURCE = "https://s24.q4cdn.com/382246808/files/doc_downloads/operations_projects/africa/documents/AILAP%E2%80%93AhafoSouthProjectAnnex11a_1_0.pdf"
    const val PLANTAIN_MANAGEMENT_SOURCE = "https://cgspace.cgiar.org/server/api/core/bitstreams/ba5d6485-8826-440f-a466-86f31c05ee0f/content"
    const val PLANTAIN_RESEARCH_SOURCE = "https://cspace.csirgh.com/items/show/141"
    private const val PLANTAIN_SOURCE_LABEL = "Sources: Ghana AILAP Plantain Production Guide; CTA/PRO-AGRO Improved Plantain Production; CSIR-CRI plantain weeding study."

    /**
     * Plantain calendar anchored to the date healthy suckers are planted in the field.
     * Ghana guidance gives a broad 12–18 month maturity range, so harvest reminders are inspections.
     */
    fun plantainTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "plantain") { "This calendar is currently available for plantain only." }
        require(cycle.plantedAt > 0L) { "Set the date plantain suckers were planted in the field before creating the crop calendar." }

        fun dueAt(days: Int): Long = Calendar.getInstance().apply {
            timeInMillis = cycle.plantedAt
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis

        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title,
            category = "Crop production",
            dueDate = dueAt(day),
            activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Plantain · Plot: $plotName · Variety: ${cycle.varietyName.ifBlank { "Not recorded" }}\\nSuggested timing: $timing\\n$guidance\\n$PLANTAIN_SOURCE_LABEL\\n$PLANTAIN_SOURCE\\n$PLANTAIN_MANAGEMENT_SOURCE\\n$PLANTAIN_RESEARCH_SOURCE\\nCalendar template: Ghana plantain field calendar".take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return listOf(
            task("Check plantain sucker establishment", 7,
                "About one week after planting healthy suckers.",
                "Check that suckers remain upright and are establishing. Inspect soil moisture, drainage, wind exposure and gaps. Use healthy planting material and replace failed stands where practical."),
            task("First plantain weed-control check", 28,
                "Keep the field as weed-free as practical during the first four weeks after planting.",
                "Remove competing weeds while avoiding damage to plantain roots and the corm. CSIR-CRI research found early weed control important for false-horn plantain; adjust the method to field conditions."),
            task("Review plantain weed control and stand survival", 60,
                "Around two months after planting.",
                "Check survival and replant dead stands where practical. Inspect weed pressure and maintain a clean field. Keep soil around the plant well drained."),
            task("Repeat plantain weed and mulch inspection", 84,
                "Continue regular weed control through the first six months; inspect at roughly three-month intervals after early establishment.",
                "Remove weeds before they compete strongly. Retain suitable plant residues as mulch where disease and pest sanitation allow; keep the base clear of rotting debris."),
            task("Check plantain desuckering and leaf sanitation", 168,
                "Review sucker numbers and plant condition during the first six months.",
                "During early shooting, retain only one or two healthy, well-positioned suckers as appropriate and remove excess suckers. Remove old, dead leaves; do not cut healthy green leaves needed for bunch development."),
            task("Inspect plantain stand, pests and support needs", 270,
                "Around nine months after planting; inspect actual crop development.",
                "Check for leaf spots, yellowing, lodging, wind damage and weevil or nematode symptoms. Record symptoms and use Grow Assistant for assessment. Keep the field clean and support plants when bunches begin to develop."),
            task("Begin checking plantain flowering and bunch development", 365,
                "Ghana's AILAP guide gives a broad 12–18 month maturity range depending on variety; begin checking crop stage around the 12-month point.",
                "Inspect for flowering and bunch formation. Record the actual flowering date in a farm activity or custom task because harvest timing depends on variety and bunch development, not this calendar date."),
            task("Review plantain harvest readiness", 450,
                "Continue maturity inspections within the Ghana guide's broad 12–18 month range.",
                "Check bunch development and fruit shape. Ghana guidance notes that full fingers are harvested and sharp, angular edges indicate immaturity. Do not harvest solely because this reminder is due; record actual harvest date and bunch weight."),
            task("Review plantain maturity and harvest readiness", 540,
                "End of the broad 12–18 month maturity range; some varieties or field conditions may take longer.",
                "Inspect the bunch carefully. Look for full, rounded fingers and reduced sharpness of the fruit edges; variety affects maturity. If the bunch is still immature, continue monitoring and record the actual harvest when ready.")
        )
    }


    const val BANANA_GHANA_SOURCE = "https://www.accessagriculture.org/sites/default/files/2026-01/Potentially%20Important%20Food%20Plants%20of%20Ghana_English.pdf"
    const val BANANA_MANAGEMENT_SOURCE = "https://www.fao.org/fileadmin/templates/banana/documents/Docs_Resources_2015/TR4/Africa_Manual_M09-19-low-res.pdf"
    private const val BANANA_SOURCE_LABEL = "Sources: Food Plant Solutions, Potentially Important Food Plants of Ghana (2025); FiBL African Organic Agriculture Training Manual, Banana module."

    /**
     * Banana field calendar anchored to the date clean suckers or tissue-culture plantlets
     * are planted in the field. Ghana guidance gives a wide 6–18 month maturity range;
     * the later tasks are crop-stage inspections, not guaranteed harvest dates.
     */
    fun bananaTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "banana") { "This calendar is currently available for banana only." }
        require(cycle.plantedAt > 0L) { "Set the date banana suckers or plantlets were planted in the field before creating the crop calendar." }

        fun dueAt(days: Int): Long = Calendar.getInstance().apply {
            timeInMillis = cycle.plantedAt
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis

        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title,
            category = "Crop production",
            dueDate = dueAt(day),
            activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Banana · Plot: $plotName · Variety: ${cycle.varietyName.ifBlank { "Not recorded" }}\\nSuggested timing: $timing\\n$guidance\\n$BANANA_SOURCE_LABEL\\n$BANANA_GHANA_SOURCE\\n$BANANA_MANAGEMENT_SOURCE\\nCalendar template: Ghana banana field calendar".take(2000),
            reminderEnabled = true,
            cropProductionCycleId = cycle.id
        )

        return listOf(
            task("Check banana establishment", 7,
                "About one week after field planting.",
                "Check that clean suckers or plantlets are upright and establishing. Inspect soil moisture, drainage and missing plants. Banana should be planted into a well-prepared, well-drained site; avoid moving planting material from diseased fields."),
            task("First banana weed-control and moisture check", 30,
                "During the first month; keep the young stand free from strong weed competition.",
                "Remove competing weeds carefully because banana roots are shallow. Check soil moisture and maintain mulch or suitable ground cover, keeping mulch and debris away from the stool to avoid creating hiding places for banana weevils."),
            task("Review banana sucker management", 60,
                "Inspect sucker development during early establishment.",
                "Select a manageable follower group appropriate to the variety and production system. FiBL guidance describes maintaining mother, daughter and granddaughter stages and removing excess young suckers; avoid damaging retained plants."),
            task("Inspect banana leaf health and field sanitation", 90,
                "Continue regular inspections during establishment.",
                "Remove only naturally senescent or diseased leaves and sheaths; retain healthy green leaves needed for bunch development. Check for leaf spots, unusual yellowing, weevil damage and signs of toppling. Record symptoms and use Grow Assistant for assessment."),
            task("Review banana weed control, mulch and soil moisture", 180,
                "Around six months after planting; continue weed control through the first year.",
                "Inspect weed pressure, soil moisture, mulch cover and drainage. Avoid deep hoeing or tillage that can damage the shallow, spreading banana roots. Keep mulch away from the stool."),
            task("Check banana stool density and sucker selection", 270,
                "Around nine months after planting; repeat as the stool develops.",
                "Remove unwanted excess suckers while preserving the selected follower plants. Check that neighbouring mats are not becoming overcrowded and that old leaves and sheaths are managed hygienically."),
            task("Inspect banana flowering and bunch development", 365,
                "Ghana's food-plant guide gives 6–18 months to maturity depending on variety and altitude; inspect crop stage rather than assuming a one-year harvest.",
                "Look for flowering and bunch formation. If a bunch has formed, inspect support needs and follow local extension guidance on male-bud removal where appropriate. Record the actual flowering date as a farm activity; harvest timing depends on variety and fruit development."),
            task("Review banana harvest readiness", 450,
                "Continue maturity inspections within the Ghana guide's broad 6–18 month range.",
                "Inspect fruit size and shape. FiBL notes that fruit edges become less pronounced and fingers become more rounded as they approach maturity. Cooking bananas are generally harvested green; choose harvest stage for the variety and market. Do not harvest solely because this reminder is due."),
            task("Review banana maturity and harvest readiness", 540,
                "End of the broad 6–18 month maturity range; some cultivars and growing conditions may take longer.",
                "If fruit remains angular or the bunch is still developing, continue monitoring rather than forcing harvest. When harvesting, prevent bunches from striking the ground and keep harvested bunches shaded with good ventilation. Record actual harvest date, bunch weight and quality.")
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

    const val OKRA_GHANA_SOURCE = "https://www.accessagriculture.org/sites/default/files/2026-01/Potentially%20Important%20Food%20Plants%20of%20Ghana_English.pdf"
    private const val OKRA_SOURCE_LABEL = "Source: Food Plant Solutions, Potentially Important Food Plants of Ghana (2025)."

    /** Okra calendar anchored to direct field sowing; harvest checks are repeated because pods must be picked regularly. */
    fun okraTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "okra") { "This calendar is currently available for okra only." }
        require(cycle.plantedAt > 0L) { "Set the okra field sowing date before creating the crop calendar." }
        fun dueAt(day: Int) = Calendar.getInstance().apply { timeInMillis = cycle.plantedAt; add(Calendar.DAY_OF_YEAR, day) }.timeInMillis
        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title, category = "Crop production", dueDate = dueAt(day), activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Okra · Plot: $plotName\\nSuggested timing: $timing\\n$guidance\\n$OKRA_SOURCE_LABEL\\n$OKRA_GHANA_SOURCE\\nCalendar template: Ghana okra sowing and repeated pod harvest checks".take(2000),
            reminderEnabled = true, cropProductionCycleId = cycle.id
        )
        return listOf(
            task("Check okra emergence", 7, "Inspect during the first week after sowing; emergence depends on seed and moisture.",
                "Check for an even stand and gaps. Maintain suitable moisture without waterlogging. Thin crowded stations carefully where multiple seedlings emerge."),
            task("First okra weed-control check", 21, "Inspect early weed competition around 3 weeks after sowing.",
                "Remove weeds while plants are small. Avoid damaging okra roots and stems."),
            task("Inspect okra flowering and plant health", 42, "Check crop development from about six weeks after sowing.",
                "Inspect flowering, leaf condition and pest damage. Record symptoms and use Grow Assistant for a plant-health assessment where needed."),
            task("Check first okra pod harvest readiness", 56, "Food Plant Solutions reports first harvest commonly around 8–10 weeks after sowing; actual timing varies.",
                "Inspect pods and harvest when young and tender. Do not rely on the reminder date alone; check pod size and tenderness.")
        ) + listOf(63, 70, 77, 84, 91, 98).mapIndexed { index, day ->
            task("Okra pod harvest check ${index + 2}", day,
                "Continue regular picking; the Ghana guide reports pod harvests can continue for 1–2 months.",
                "Pick suitable young pods regularly. Leaving mature pods on the plant can reduce the development of new pods. Record actual harvest dates and quantities.")
        }
    }

    const val GARDEN_EGG_GHANA_SOURCE = "https://stma.gov.gh/EU/documents/NEW-MANUAL.pdf"
    const val GARDEN_EGG_EDUCATION_SOURCE = "https://curriculumresources.edu.gh/wp-content/uploads/2025/09/Agriculture-TM.pdf"
    private const val GARDEN_EGG_SOURCE_LABEL = "Sources: Sekondi-Takoradi Metropolitan Assembly backyard production manual; Ghana Ministry of Education Agriculture Teacher Manual (2025)."

    /** Garden egg calendar anchored to field transplanting, not nursery sowing. */
    fun gardenEggTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "garden_egg") { "This calendar is currently available for garden egg only." }
        require(cycle.plantedAt > 0L) { "Set the garden egg field transplanting date before creating the crop calendar." }
        fun dueAt(day: Int) = Calendar.getInstance().apply { timeInMillis = cycle.plantedAt; add(Calendar.DAY_OF_YEAR, day) }.timeInMillis
        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title, category = "Crop production", dueDate = dueAt(day), activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Garden egg · Plot: $plotName\\nSuggested timing: $timing\\n$guidance\\n$GARDEN_EGG_SOURCE_LABEL\\n$GARDEN_EGG_GHANA_SOURCE\\n$GARDEN_EGG_EDUCATION_SOURCE\\nCalendar template: Ghana garden egg transplant and harvest checks".take(2000),
            reminderEnabled = true, cropProductionCycleId = cycle.id
        )
        return listOf(
            task("Check garden egg transplant establishment", 7, "About one week after transplanting.",
                "Check seedling survival, wilting, soil moisture and missing plants. Replace failed seedlings where practical."),
            task("First garden egg weed-control check", 14, "Inspect early weed competition during the first two weeks.",
                "Remove weeds carefully without disturbing crop roots. Maintain suitable soil moisture and drainage."),
            task("Inspect garden egg plant health and flowering", 28, "Inspect crop growth during the first month after transplanting.",
                "Check leaves, stems and flowers for pest or disease symptoms. Watch for aphids, whiteflies, fruit borers and wilt; record symptoms and seek local extension advice."),
            task("Check garden egg fruit development", 42, "Inspect fruit set and plant condition from around six weeks after transplanting.",
                "Check that plants are setting fruit and monitor fruit damage. Avoid harvesting immature fruit before it reaches the desired size."),
            task("First garden egg harvest readiness check", 60, "The STMA manual gives about two months after transplanting; the Ghana education manual gives a broader 70–90 day range.",
                "Harvest firm fruits that have reached the desired size. Do not wait until fruits become overripe. Use the plant and fruit condition rather than the reminder date alone."),
            task("Garden egg harvest check", 74, "Continue checking through the 70–90 day range and thereafter while the plants remain productive.",
                "Harvest suitable fruits by hand using clean scissors or shears. Handle gently to avoid bruising and record actual quantities."),
            task("Review garden egg harvest and plant health", 88, "Within the later part of the Ghana Ministry of Education's 70–90 day first-harvest range.",
                "Continue picking suitable fruits regularly while plants remain productive. Inspect for pest, disease and declining plant vigour; do not stop harvesting solely because this reminder is due.")
        )
    }

    const val COWPEA_GHANA_SOURCE = "https://api.hub.ifdc.org/server/api/core/bitstreams/d715fc18-2451-4587-802c-23cfe0d44eee/content"
    const val COWPEA_SARI_SOURCE = "https://csirsavannah.wordpress.com/2012/12/04/production-guide-on-cowpea-vigna-unguiculata-l-walp/"
    private const val COWPEA_SOURCE_LABEL = "Sources: IFDC/CORAF Ghana cowpea agro-input package (2021); CSIR-SARI cowpea production guide."

    /** Cowpea (black-eyed peas) field calendar; variety-dependent checks reflect Ghana guidance. */
    fun cowpeaTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "beans") { "This calendar is currently available for beans (cowpea) only." }
        require(cycle.plantedAt > 0L) { "Set the cowpea sowing date before creating the crop calendar." }
        fun dueAt(day: Int) = Calendar.getInstance().apply { timeInMillis = cycle.plantedAt; add(Calendar.DAY_OF_YEAR, day) }.timeInMillis
        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title, category = "Crop production", dueDate = dueAt(day), activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Beans (cowpea / black-eyed peas) · Plot: $plotName · Variety: ${cycle.varietyName.ifBlank { "Not recorded" }}\\nSuggested timing: $timing\\n$guidance\\n$COWPEA_SOURCE_LABEL\\n$COWPEA_GHANA_SOURCE\\n$COWPEA_SARI_SOURCE\\nCalendar template: Ghana cowpea field establishment and maturity checks".take(2000),
            reminderEnabled = true, cropProductionCycleId = cycle.id
        )
        return listOf(
            task("Check cowpea emergence", 7, "About one week after sowing.", "Check emergence, gaps and seedling damage. Keep the field free of early weed competition."),
            task("Thin cowpea plants", 14, "Around two weeks after planting.", "Ghana cowpea guidance describes sowing several seeds per stand and thinning to the recommended stand. Follow the spacing and stand recommendation for the variety and seed package being used."),
            task("First cowpea weed-control check", 21, "Inspect early weed pressure during establishment.", "Remove weeds while small. Avoid damaging shallow roots or the crop stand."),
            task("Inspect cowpea growth and flowering", 35, "Check crop development; flowering time varies with variety and day length.", "Inspect plant vigour, flowering and signs of aphids, thrips, pod borers or other pests. Photosensitive varieties may flower differently when planted outside their suitable season."),
            task("Check cowpea pod development", 45, "Inspect pods and pest pressure as the crop develops.", "Check pod set and damage. Use locally approved integrated pest-management advice where intervention is needed."),
            task("First cowpea grain maturity check", 60, "Early Ghana varieties may approach maturity from about 60–67 days.", "Check representative plants and pods. Do not harvest solely because this reminder is due; maturity depends on variety and field conditions."),
            task("Recheck cowpea harvest readiness", 67, "The Ghana Apaagbala package lists about 64–67 days; CSIR-SARI trial varieties have also matured around 61–68 days.", "Check pod colour and dryness across the field. Harvest when the crop is mature and conditions are suitably dry; separate immature or wet pods for further drying."),
            task("Review cowpea drying and safe storage", 75, "Use this later check for varieties or conditions that mature beyond the early window.", "Dry harvested pods and grain thoroughly on a clean surface. Store dry grain in clean, insect-resistant airtight or hermetic storage and inspect regularly for bruchids.")
        )
    }

    const val GROUNDNUT_4R_SOURCE = "https://www.apni.net/wp-content/uploads/2023/06/4R-Groundnut-Guide-N-Ghana.pdf"
    const val GROUNDNUT_CSIR_SOURCE = "https://sari.csir.org.gh/index.php/crop-varieties/"
    private const val GROUNDNUT_SOURCE_LABEL = "Sources: APNI/CSIR-SARI 4R Groundnut Cropping Guide for Northern Ghana (2023); CSIR-SARI crop variety information."

    /** Groundnut calendar anchored to field sowing; maturity checks do not assume one variety. */
    fun groundnutTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "groundnut") { "This calendar is currently available for groundnut only." }
        require(cycle.plantedAt > 0L) { "Set the groundnut field sowing date before creating the crop calendar." }
        fun dueAt(day: Int) = Calendar.getInstance().apply { timeInMillis = cycle.plantedAt; add(Calendar.DAY_OF_YEAR, day) }.timeInMillis
        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title, category = "Crop production", dueDate = dueAt(day), activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Groundnut · Plot: $plotName · Variety: ${cycle.varietyName.ifBlank { "Not recorded" }}\\nSuggested timing: $timing\\n$guidance\\n$GROUNDNUT_SOURCE_LABEL\\n$GROUNDNUT_4R_SOURCE\\n$GROUNDNUT_CSIR_SOURCE\\nCalendar template: Ghana groundnut field management and maturity checks".take(2000),
            reminderEnabled = true, cropProductionCycleId = cycle.id
        )
        return listOf(
            task("Check groundnut emergence", 7, "Inspect during the first week after sowing.",
                "Check plant emergence and gaps. Inspect for seedling damage from birds, rodents or poor seed establishment."),
            task("First groundnut weed-control check", 21, "The 4R Northern Ghana guide recommends the first weeding at about 3 weeks after planting.",
                "Remove weeds before flowering. Avoid covering young plants with soil and protect the crop stand."),
            task("Second groundnut weed-control and stand check", 42, "The 4R guide recommends another weeding at around 6 weeks after planting.",
                "Check weed pressure and plant vigour. As flowering and pegging begin, avoid hoeing close to plants because this can damage developing pegs and pods."),
            task("Inspect groundnut flowering and pegging", 49, "Inspect flowering and early pegging around this stage; timing varies by variety and conditions.",
                "Avoid disturbing flowers and soil around the plant base. Check that pegs can enter loose soil and inspect for pests."),
            task("Review groundnut pest and disease pressure", 60, "Continue weekly field monitoring through crop development.",
                "Inspect for aphids, leaf miner, termites, leaf spots and rosette symptoms. Remove and safely manage affected plants where appropriate; seek local extension advice for treatment."),
            task("Check groundnut maturity", 90, "Some Northern Ghana varieties mature around 90 days; others take about 110–120 days.",
                "Randomly dig a few plants and inspect pods. Do not use leaf yellowing alone as the maturity test. If most pods are not mature, wait and check again."),
            task("Recheck groundnut pod maturity", 110, "The 4R guide lists varieties with maturity around 110 days as well as earlier types.",
                "Crack sample pods and inspect the inside walls. Harvest only when most sampled pods show maturity; avoid harvesting too early or too late."),
            task("Final groundnut maturity and harvest readiness check", 120, "The 4R guide lists some varieties at about 120 days; weather and variety affect maturity.",
                "Use sample pod inspection rather than the calendar alone. Harvest during a suitable dry period, lift plants carefully, remove soil from pods and dry on a clean raised surface or tarpaulin to reduce contamination risk.")
        )
    }

    const val YAM_GHANA_SOURCE = "https://www.accessagriculture.org/sites/default/files/2026-01/Potentially%20Important%20Food%20Plants%20of%20Ghana_English.pdf"
    const val YAM_STMA_SOURCE = "https://stma.gov.gh/EU/documents/NEW-MANUAL.pdf"
    private const val YAM_SOURCE_LABEL = "Sources: Food Plant Solutions, Potentially Important Food Plants of Ghana (2025); Sekondi-Takoradi Metropolitan Assembly backyard production manual."

    /** Yam calendar anchored to planting setts in the field; maturity is an inspection window, not a fixed date. */
    fun yamTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "yam") { "This calendar is currently available for yam only." }
        require(cycle.plantedAt > 0L) { "Set the yam sett planting date before creating the crop calendar." }
        fun dueAt(day: Int) = Calendar.getInstance().apply { timeInMillis = cycle.plantedAt; add(Calendar.DAY_OF_YEAR, day) }.timeInMillis
        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title, category = "Crop production", dueDate = dueAt(day), activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Yam · Plot: $plotName · Variety: ${cycle.varietyName.ifBlank { "Not recorded" }}\\nSuggested timing: $timing\\n$guidance\\n$YAM_SOURCE_LABEL\\n$YAM_GHANA_SOURCE\\n$YAM_STMA_SOURCE\\nCalendar template: Ghana yam field and maturity checks".take(2000),
            reminderEnabled = true, cropProductionCycleId = cycle.id
        )
        return listOf(
            task("Check yam sett establishment", 7, "Inspect about one week after planting.",
                "Check emergence, soil moisture and drainage. Replace failed planting stations where practical. Avoid waterlogging."),
            task("Inspect yam vine growth and staking", 30, "Check vine establishment during the first month.",
                "Provide a strong support stake where the variety needs climbing support. Guide vines carefully and avoid damaging growing points."),
            task("Check yam weed pressure and mound condition", 60, "Inspect weeds and soil cover during early vine growth.",
                "Control weeds without exposing tubers. Maintain loose, well-drained soil and repair mound or ridge erosion where needed."),
            task("Review yam canopy and plant health", 90, "Inspect crop growth and leaf health during active vegetative growth.",
                "Look for leaf spots, unusual yellowing, wilting and pest damage. Record symptoms and seek local extension advice."),
            task("Begin yam maturity inspection in early-maturing areas", 150, "The Ghana food-plant guide reports maturity from about five months on the coast to 9–10 months at higher altitudes for greater yam.",
                "Check variety identity and local growing conditions before deciding to harvest. Inspect tubers carefully where practical; do not assume every yam variety is ready at five months."),
            task("Review yam vine senescence and crop condition", 210, "Use crop stage and local variety knowledge; maturity varies by species, altitude and season.",
                "Observe vine and leaf condition, but do not use yellowing alone as proof of maturity. Check for disease or stress before deciding whether to harvest."),
            task("Begin yam maturity inspection", 270, "The Ghana food-plant guide reports a broad maturity range of about 5–10 months for greater yam, depending on conditions.",
                "Inspect a small sample only where practical and confirm maturity with local variety guidance. Do not harvest the whole crop just because this reminder is due."),
            task("Reassess yam maturity and harvest readiness", 300, "Continue checking within the broad 5–10 month range and follow local extension guidance.",
                "Harvest when the variety and tuber condition indicate maturity. Handle tubers carefully to avoid cuts and bruising; record actual harvest date and quantity.")
        )
    }

    const val COCOYAM_GHANA_SOURCE = "https://www.accessagriculture.org/sites/default/files/2026-01/Potentially%20Important%20Food%20Plants%20of%20Ghana_English.pdf"
    const val COCOYAM_CSIR_SOURCE = "https://www.csir.org.gh/images/new/csir_media/forms/newsletter/crop%20varieties%20released%20and%20registered%20in%20ghana.pdf"
    private const val COCOYAM_SOURCE_LABEL = "Sources: Food Plant Solutions, Potentially Important Food Plants of Ghana (2025); CSIR crop varieties released and registered in Ghana."

    /** Cocoyam calendar anchored to planting corms, cormels or viable corm sections. */
    fun cocoyamTasks(cycle: CropProductionCycle, plotName: String, activityId: Long? = null): List<FarmTask> {
        require(cycle.cropKey == "cocoyam") { "This calendar is currently available for cocoyam only." }
        require(cycle.plantedAt > 0L) { "Set the cocoyam planting date before creating the crop calendar." }
        fun dueAt(day: Int) = Calendar.getInstance().apply { timeInMillis = cycle.plantedAt; add(Calendar.DAY_OF_YEAR, day) }.timeInMillis
        fun task(title: String, day: Int, timing: String, guidance: String) = FarmTask(
            title = title, category = "Crop production", dueDate = dueAt(day), activityId = activityId,
            productionUnitId = cycle.productionUnitId,
            notes = "Crop: Cocoyam · Plot: $plotName · Variety: ${cycle.varietyName.ifBlank { "Not recorded" }}\\nSuggested timing: $timing\\n$guidance\\n$COCOYAM_SOURCE_LABEL\\n$COCOYAM_GHANA_SOURCE\\n$COCOYAM_CSIR_SOURCE\\nCalendar template: Ghana cocoyam field and maturity checks".take(2000),
            reminderEnabled = true, cropProductionCycleId = cycle.id
        )
        return listOf(
            task("Check cocoyam planting establishment", 7, "Inspect about one week after planting.",
                "Check sprouting, soil moisture and drainage. Replace failed planting stations where practical."),
            task("Inspect cocoyam weed pressure", 30, "Check early weed competition during the first month.",
                "Remove weeds carefully. Weed control is important, especially while the canopy is still developing."),
            task("Review cocoyam leaf health and soil moisture", 60, "Inspect crop condition during active leaf growth.",
                "Check leaf health, moisture and drainage. Cocoyam prefers moist, well-drained soil; avoid prolonged waterlogging."),
            task("Check cocoyam canopy and corm development", 90, "Inspect stand development around three months after planting.",
                "Check plant vigour, competition and signs of root or corm rot. Keep the field clean and avoid injuring the corms."),
            task("Review cocoyam weed control and crop health", 180, "Continue periodic inspections through the growing season.",
                "Maintain weed control and suitable soil moisture. Inspect for disease symptoms and seek local extension advice where plants decline."),
            task("Begin cocoyam maturity inspection", 270, "Food Plant Solutions reports a crop duration of about nine months; some crops may be left until 12 months.",
                "Inspect plant condition and cormel development. Harvest selectively only where practical; the guide notes that cormels can be removed while the main stem is covered again."),
            task("Review cocoyam cormel development", 300, "Continue checking around the nine-to-twelve-month period.",
                "Assess cormel size and market or household requirements. Do not treat the reminder date as a fixed harvest instruction."),
            task("Review cocoyam maturity and harvest readiness", 365, "Food Plant Solutions describes about nine months to one year; some CSIR-released Ghana varieties are listed at 12–15 months.",
                "Confirm maturity from crop condition and the specific variety. Harvest carefully to avoid damaging cormels; store in dry, cool, well-ventilated conditions."),
            task("Reassess later-maturing cocoyam varieties", 450, "Some CSIR-released Ghana cocoyam varieties are listed at 12–15 months.",
                "Use variety-specific guidance and inspect cormel development before harvesting. Do not treat this reminder as a fixed harvest date.")
        )
    }

}
