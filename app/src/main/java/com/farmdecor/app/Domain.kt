package com.farmdecor.app
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone
import java.util.Locale

/** SET = a physical recount: the counted quantity replaces the running stock. */
enum class StockEffect { ADD, REMOVE, SET, NONE }
data class Template(val id: String, val label: String, val kind: RecordKind, val unit: String = "", val effect: StockEffect = StockEffect.NONE, val isLoss: Boolean = false)

private fun t(id: String, l: String, k: RecordKind, u: String = "", e: StockEffect = StockEffect.NONE, loss: Boolean = false) = Template(id, l, k, u, e, loss)
private val EXP = RecordKind.EXPENSE; private val INC = RecordKind.INCOME; private val PRO = RecordKind.PRODUCTION
private val STK = RecordKind.STOCK; private val EVT = RecordKind.EVENT
private val ADD = StockEffect.ADD; private val REM = StockEffect.REMOVE; private val HOME = RecordKind.HOME_USE; private val SETE = StockEffect.SET

// Template IDs are permanent. Labels may be reworded, IDs must not change.
private val BASE: Map<ActivityType, List<Template>> = mapOf(
    ActivityType.POULTRY to listOf(t("poultry_bought", "Birds purchased/hatched", STK, "birds", ADD), t("poultry_died", "Birds died", EVT, "birds", REM, true),
        t("poultry_sold", "Birds sold", INC, "birds", REM), t("poultry_eggs", "Eggs collected", PRO, "eggs"), t("poultry_eggs_sold", "Eggs sold", INC, "eggs"),
        t("poultry_feed", "Feed purchase", EXP, "bags"), t("poultry_med", "Vaccine/medication", EXP), t("poultry_other", "Other expense", EXP),
        t("poultry_home", "Birds eaten/used at home", HOME, "birds", REM), t("poultry_eggs_home", "Eggs eaten at home", HOME, "eggs"), t("poultry_count", "Stock count (recount)", EVT, "birds", SETE)),
    ActivityType.CROPS to listOf(t("crop_land", "Land preparation", EXP), t("crop_seed", "Seeds/seedlings", EXP), t("crop_fert", "Fertiliser/chemicals", EXP),
        t("crop_labour", "Labour", EXP), t("crop_plant", "Planting (add cost if any)", EXP), t("crop_harvest", "Harvest", PRO, "kg"), t("crop_sold", "Produce sold", INC, "kg"), t("crop_home", "Harvest used at home", HOME, "kg")),
    ActivityType.GARDEN to listOf(t("garden_seed", "Seeds/seedlings", EXP), t("garden_compost", "Compost/fertiliser", EXP), t("garden_plant", "Planting (add cost if any)", EXP),
        t("garden_harvest", "Harvest", PRO, "kg"), t("garden_sold", "Produce sold", INC, "kg"), t("garden_home", "Harvest used at home", HOME, "kg")),
    ActivityType.LIVESTOCK to listOf(t("live_bought", "Animals purchased/born", STK, "animals", ADD), t("live_died", "Animals died", EVT, "animals", REM, true),
        t("live_sold", "Animals sold", INC, "animals", REM), t("live_feed", "Feed", EXP), t("live_vet", "Veterinary", EXP), t("live_other", "Other expense", EXP),
        t("live_home", "Animals eaten/used at home", HOME, "animals", REM), t("live_count", "Stock count (recount)", EVT, "animals", SETE)),
    ActivityType.FISH to listOf(t("fish_stocked", "Fingerlings stocked", STK, "fish", ADD), t("fish_died", "Fish died", EVT, "fish", REM, true),
        t("fish_sold", "Fish harvested and sold", INC, "fish", REM), t("fish_feed", "Feed", EXP, "bags"), t("fish_water", "Water management", EVT), t("fish_other", "Other expense", EXP),
        t("fish_home", "Fish eaten at home", HOME, "fish", REM), t("fish_count", "Stock count (recount)", EVT, "fish", SETE)))

/** Costs every kind of farm has. "Your own labour" is an estimate, not cash, so reports show it separately. */
private val COMMON = listOf(t("common_housing", "Housing/shelter/pond building", EXP), t("common_equipment", "Equipment and tools", EXP),
    t("common_labour", "Paid labour", EXP), t("common_own_labour", "Your own labour (estimated value)", EXP))
val TEMPLATES: Map<ActivityType, List<Template>> = ActivityType.entries.associateWith { (BASE[it] ?: listOf(t("other_income", "Sales income", INC))) + COMMON }
private val BY_ID = TEMPLATES.values.flatten().associateBy { it.id }
fun templatesFor(t: ActivityType) = TEMPLATES[t].orEmpty()
fun templateById(id: String?) = id?.let { BY_ID[it] }
fun hasStock(t: ActivityType) = templatesFor(t).any { it.effect != StockEffect.NONE }
fun defaultBatchName(t: ActivityType) = if (t == ActivityType.CROPS || t == ActivityType.GARDEN) "Season 1" else "Batch 1"
fun batchWord(t: ActivityType) = if (t == ActivityType.CROPS || t == ActivityType.GARDEN) "Season" else "Batch"

/** Same-day entries keep the order they were entered (by id); earlier days always come first. Used by stock maths and by backups. */
val RECORD_ORDER: Comparator<FarmRecord> = compareBy({ it.date / 86_400_000L }, { it.id })

data class StockResult(val count: Double, val unrecorded: Double)
/** Running stock in date order. A recount replaces the running figure; the gap is reported as unrecorded (positive = missing, negative = extra found). */
fun stockResult(r: List<FarmRecord>): StockResult {
    var run = 0.0; var gap = 0.0
    for (x in r.sortedWith(RECORD_ORDER)) when (templateById(x.templateId)?.takeIf { it.kind == x.kind }?.effect) {
        StockEffect.ADD -> run += x.quantity
        StockEffect.REMOVE -> run -= x.quantity
        StockEffect.SET -> { gap += run - x.quantity; run = x.quantity }
        else -> {} }
    return StockResult(run, gap)
}
fun stockCount(r: List<FarmRecord>) = stockResult(r).count
fun homeUsed(r: List<FarmRecord>) = r.filter { it.kind == RecordKind.HOME_USE }.groupBy { it.label to it.unit }
    .map { (k, v) -> "${k.first}: ${fmt(v.sumOf { it.quantity })} ${k.second}".trim() }
fun lossCount(r: List<FarmRecord>) = r.filter { record -> templateById(record.templateId)?.let { template -> template.kind == record.kind && template.isLoss } == true }.sumOf { it.quantity }
fun produced(r: List<FarmRecord>) = r.filter { it.kind == RecordKind.PRODUCTION }.groupBy { it.label to it.unit }
    .map { (k, v) -> "${k.first}: ${fmt(v.sumOf { it.quantity })} ${k.second}".trim() }
/** Money out = Expense records plus the cost on Stock records (e.g. buying birds). */
fun spent(r: List<FarmRecord>) = r.filter { it.kind == RecordKind.EXPENSE || it.kind == RecordKind.STOCK }.sumOf { it.amountPesewas }
fun earned(r: List<FarmRecord>) = r.filter { it.kind == RecordKind.INCOME }.sumOf { it.amountPesewas }

/** Always "GH₵ 12,500.00": fixed format whatever language the phone uses, computed from whole pesewas (no floating point). */
fun money(p: Long) = "GH₵ " + String.format(Locale.US, "%,.2f", BigDecimal.valueOf(p, 2))
fun plainMoney(p: Long) = String.format(Locale.US, "%.2f", BigDecimal.valueOf(p, 2))
/** Pesewas are integral: reject fractions smaller than one pesewa rather than silently rounding them. */
fun toPesewas(s: String): Long? = runCatching {
    val value = BigDecimal(s.trim())
    require(value.signum() >= 0)
    value.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact()
}.getOrNull()
/** Parse a calendar date strictly and return local noon, avoiding lenient rollover and midnight timezone edges. */
fun parseIsoDateAtNoon(value: String): Long? {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val input = value.trim()
    if (!input.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) return null
    val position = ParsePosition(0)
    val parsed = formatter.parse(input, position) ?: return null
    if (position.index != input.length) return null
    return parsed.time + 12L * 60L * 60L * 1000L
}
/**
 * Calculate the next occurrence of a recurring task without allowing month-end dates
 * to overflow into the following month (for example, 31 January -> 28/29 February).
 * The task's local time-of-day is preserved.
 */
fun nextRecurringDueDate(dueDate: Long, repeatRule: String): Long? {
    val calendar = Calendar.getInstance().apply { timeInMillis = dueDate }
    when (repeatRule) {
        "DAILY" -> calendar.add(Calendar.DAY_OF_YEAR, 1)
        "WEEKLY" -> calendar.add(Calendar.DAY_OF_YEAR, 7)
        "MONTHLY" -> {
            val originalDay = calendar.get(Calendar.DAY_OF_MONTH)
            calendar.set(Calendar.DAY_OF_MONTH, 1)
            calendar.add(Calendar.MONTH, 1)
            calendar.set(Calendar.DAY_OF_MONTH, minOf(originalDay, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        "NONE" -> return null
        else -> return null
    }
    return calendar.timeInMillis
}

fun fmt(d: Double) = when {
    !d.isFinite() -> "—"
    d % 1.0 == 0.0 && d >= Long.MIN_VALUE.toDouble() && d <= Long.MAX_VALUE.toDouble() -> d.toLong().toString()
    else -> String.format(Locale.US, "%.1f", d)
}
fun plain(d: Double) = if (!d.isFinite()) "" else if (d % 1.0 == 0.0 && d >= Long.MIN_VALUE.toDouble() && d <= Long.MAX_VALUE.toDouble()) d.toLong().toString() else d.toString()

fun ownLabour(r: List<FarmRecord>) = r.filter { it.templateId == "common_own_labour" }.sumOf { it.amountPesewas }

/** Stable chronological order: completion changes presentation, never a task's position. */
fun taskListOrder(tasks: List<FarmTask>): List<FarmTask> =
    tasks.sortedWith(compareBy<FarmTask> { it.dueDate }.thenBy { it.id })

/** True when an identical, unfinished task already exists. Stops double taps and repeated saves creating copies. */
fun isDuplicateTask(existing: List<FarmTask>, t: FarmTask) = existing.any { (t.id == 0L || it.id != t.id) && !it.completed && it.title == t.title && it.dueDate == t.dueDate &&
    it.category == t.category && it.activityId == t.activityId && it.productionUnitId == t.productionUnitId && it.repeatRule == t.repeatRule &&
    it.cropProductionCycleId == t.cropProductionCycleId }

/** Next whole hour from now: a sensible default time for a new task. */
fun defaultDueMillis(now: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
    timeInMillis = now; add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
fun hourOf(ms: Long) = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.HOUR_OF_DAY)
fun minuteOf(ms: Long) = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.MINUTE)
/** The date picker works in UTC midnight; these convert to and from the phone's local day, keeping the time of day. */
fun localDateToPickerMillis(ms: Long): Long { val c = Calendar.getInstance().apply { timeInMillis = ms }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)) }.timeInMillis }
fun withPickedDate(due: Long, pickerUtcMillis: Long): Long { val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pickerUtcMillis }
    return Calendar.getInstance().apply { timeInMillis = due; set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH)) }.timeInMillis }
fun withPickedTime(due: Long, hour: Int, minute: Int): Long = Calendar.getInstance().apply { timeInMillis = due; set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

/** Stock can only be used up to what is on hand, and the amount must be a real positive number. */
fun canUseStock(onHand: Double, qty: Double?) = qty != null && qty.isFinite() && qty > 0.0 && qty <= onHand
